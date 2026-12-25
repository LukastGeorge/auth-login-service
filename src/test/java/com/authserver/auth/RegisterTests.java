package com.authserver.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.authserver.common.security.SecureTokens;
import com.authserver.support.IntegrationTest;
import com.authserver.user.UserService;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;

/** US-01 Đăng ký. */
@ExtendWith(OutputCaptureExtension.class)
class RegisterTests extends IntegrationTest {

  private static final String EMAIL = "an.nguyen@example.com";

  @Autowired private UserService users;

  private int userCount() {
    return jdbc.sql("SELECT count(*) FROM users").query(Integer.class).single();
  }

  @Test // AC-01.1
  void newEmailCreatesUnverifiedUserAndSendsVerificationLink() {
    var response = api.register("  An.Nguyen@Example.com ", PASSWORD);

    assertThat(response.status()).isEqualTo(202);
    assertThat(response.raw().body()).isEmpty();
    var user = jdbc.sql("SELECT * FROM users").query().singleRow();
    assertThat(user) // BR-01: email đã chuẩn hoá
        .containsEntry("email", EMAIL)
        .containsEntry("role", "USER")
        .containsEntry("email_verified", false);
    assertThat(mailbox.sentTo(EMAIL)).hasSize(1);
    assertThat(mailbox.sentTo(EMAIL).getFirst().getText())
        .contains("http://localhost:3000/verify-email#token=");
  }

  @Test // NFR-01, BR-04
  void onlyHashOfVerificationTokenIsStored() {
    api.register(EMAIL, PASSWORD);

    var token = mailbox.latestToken(EMAIL);
    var row = jdbc.sql("SELECT * FROM one_time_tokens").query().singleRow();
    assertThat(row)
        .containsEntry("purpose", "VERIFY_EMAIL")
        .containsEntry("token_hash", SecureTokens.sha256(token));
    var ttl =
        jdbc.sql("SELECT extract(epoch FROM expires_at - created_at)::int FROM one_time_tokens")
            .query(Integer.class)
            .single();
    assertThat(ttl).isEqualTo((int) Duration.ofHours(24).toSeconds());
  }

  @ParameterizedTest // AC-01.2, BR-02
  @ValueSource(
      strings = {
        "1234567", // 7 ký tự
        "12345678901234567890123456789012345678901234567890123456789012345", // 65 ký tự
        "ắắắắắắắắắắắắắắắắắắắắắắắắắ", // 25 ký tự nhưng 75 byte
        "AN.nguyen@example.com" // trùng email
      })
  void invalidPasswordIsRejected(String password) {
    var response = api.register(EMAIL, password);

    assertThat(response.status()).isEqualTo(400);
    assertThat(response.header("Content-Type")).startsWith("application/problem+json");
    assertThat(response.code()).isEqualTo("VALIDATION_ERROR");
    assertThat(response.json().at("/errors/0/field").asString()).isEqualTo("password");
    assertThat(userCount()).isZero();
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "khong-phai-email", "a@b@c.com"})
  void invalidEmailIsRejected(String email) {
    var response = api.register(email, PASSWORD);

    assertThat(response.status()).isEqualTo(400);
    assertThat(response.json().at("/errors/0/field").asString()).isEqualTo("email");
  }

  @Test // AC-01.3
  void existingEmailGetsIdenticalResponseAndWarningMail() {
    var first = api.register(EMAIL, PASSWORD);
    var second = api.register(EMAIL, "Mat-khau-khac");

    assertThat(second.status()).isEqualTo(first.status());
    assertThat(second.raw().body()).isEqualTo(first.raw().body());
    assertThat(second.raw().headers().map().keySet())
        .isEqualTo(first.raw().headers().map().keySet());
    assertThat(userCount()).isEqualTo(1);
    assertThat(mailbox.sentTo(EMAIL))
        .extracting(m -> m.getSubject())
        .containsExactly("Xác minh địa chỉ email", "Có người đăng ký bằng email của bạn");
  }

  @Test // AC-01.6
  void repeatedRegistrationsSendAtMostOneWarning() {
    IntStream.range(0, 4).forEach(i -> api.register(EMAIL, PASSWORD));

    assertThat(mailbox.sentTo(EMAIL)).hasSize(2); // 1 thư xác minh + 1 thư cảnh báo
    var ttl = redis.getExpire("mail:register-warning:" + SecureTokens.sha256(EMAIL));
    assertThat(ttl).isBetween(3500L, 3600L);
  }

  @Test
  void concurrentRegistrationsOfSameEmailCreateOneUser() throws Exception {
    try (var pool = Executors.newFixedThreadPool(5)) {
      Callable<Integer> call = () -> api.register(EMAIL, PASSWORD).status();
      var statuses = pool.invokeAll(IntStream.range(0, 5).mapToObj(i -> call).toList());
      for (var status : statuses) {
        assertThat(status.get()).isEqualTo(202);
      }
    }
    assertThat(userCount()).isEqualTo(1);
  }

  @Test // AC-01.4, NFR-03
  void passwordAndTokenAndEmailNeverReachDatabaseOrLogInClear(CapturedOutput output) {
    api.register(EMAIL, PASSWORD);
    mailbox.breakDown();
    api.register("binh@example.com", PASSWORD);
    mailbox.awaitIdle();

    var hash = jdbc.sql("SELECT password_hash FROM users WHERE email = ?").param(EMAIL);
    assertThat(hash.query(String.class).single()).startsWith("$2a$").doesNotContain(PASSWORD);
    assertThat(output.getAll())
        .contains("Không gửi được email tới b***@example.com")
        .doesNotContain(PASSWORD)
        .doesNotContain("binh@example.com")
        .doesNotContain("nguoi-nhan-bi-lo")
        .doesNotContain("#token=");
  }

  @Test // NFR-03: Hibernate tự ghi log lỗi SQL, và thông báo gốc của PostgreSQL có chứa email
  void duplicateEmailErrorFromDatabaseDoesNotExposeEmail(CapturedOutput output) {
    users.register(EMAIL, "hash");

    assertThatThrownBy(() -> users.register(EMAIL, "hash"))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageNotContaining(EMAIL);
    assertThat(output.getAll()).contains("uq_users_email").doesNotContain(EMAIL);
  }

  @Test // NFR-12
  void brokenMailServerDoesNotFailRegistration() {
    mailbox.breakDown();

    assertThat(api.register(EMAIL, PASSWORD).status()).isEqualTo(202);
    assertThat(userCount()).isEqualTo(1);
  }

  @Test // Threat model 3.1: mass assignment
  void unknownFieldIsRejected() {
    var response =
        api.post(
            "/api/v1/auth/register", Map.of("email", EMAIL, "password", PASSWORD, "role", "ADMIN"));

    assertThat(response.status()).isEqualTo(400);
    assertThat(response.json().at("/errors/0/field").asString()).isEqualTo("role");
    assertThat(userCount()).isZero();
  }

  @Test // NFR-19
  void linkIgnoresForgedHostHeader() {
    api.post(
        "/api/v1/auth/register",
        Map.of("email", EMAIL, "password", PASSWORD),
        "X-Forwarded-Host",
        "attacker.example",
        "Forwarded",
        "host=attacker.example");

    assertThat(mailbox.sentTo(EMAIL).getFirst().getText())
        .contains("http://localhost:3000/")
        .doesNotContain("attacker");
  }
}
