package com.authserver.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.support.ApiClient.Response;
import com.authserver.support.IntegrationTest;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** US-02 Xác minh email. */
class EmailVerificationTests extends IntegrationTest {

  private static final String EMAIL = "an@example.com";

  @BeforeEach
  void registerUser() {
    api.register(EMAIL, PASSWORD);
  }

  private Response verify(String token) {
    return api.post("/api/v1/auth/verify-email", Map.of("token", token));
  }

  private Response resend(String email) {
    return api.post("/api/v1/auth/resend-verification", Map.of("email", email));
  }

  private boolean verified() {
    return jdbc.sql("SELECT email_verified FROM users").query(Boolean.class).single();
  }

  @Test // AC-02.1
  void validLinkActivatesAccount() {
    assertThat(verify(mailbox.latestToken(EMAIL)).status()).isEqualTo(204);
    assertThat(verified()).isTrue();
  }

  @Test // AC-02.2
  void usedLinkIsRejected() {
    var token = mailbox.latestToken(EMAIL);
    verify(token);

    var again = verify(token);

    assertThat(again.status()).isEqualTo(400);
    assertThat(again.code()).isEqualTo("INVALID_OR_EXPIRED_TOKEN");
    assertThat(again.json().path("detail").asString())
        .isEqualTo("Liên kết không hợp lệ hoặc đã hết hạn");
  }

  @Test // AC-02.2
  void linkExpiresAfter24Hours() {
    var token = mailbox.latestToken(EMAIL);
    clock.advance(Duration.ofHours(24).plusSeconds(1));

    assertThat(verify(token).code()).isEqualTo("INVALID_OR_EXPIRED_TOKEN");
    assertThat(verified()).isFalse();
  }

  @Test
  void unknownTokenIsRejected() {
    assertThat(verify("khong-ton-tai").code()).isEqualTo("INVALID_OR_EXPIRED_TOKEN");
    assertThat(verify("").code()).isEqualTo("VALIDATION_ERROR");
  }

  @Test
  void tokenIssuedForAnotherPurposeIsRejected() {
    var token = mailbox.latestToken(EMAIL);
    jdbc.sql("UPDATE one_time_tokens SET purpose = 'RESET_PASSWORD'").update();

    assertThat(verify(token).code()).isEqualTo("INVALID_OR_EXPIRED_TOKEN");
  }

  @Test
  void sameLinkUsedConcurrentlySucceedsOnce() throws Exception {
    var token = mailbox.latestToken(EMAIL);
    var succeeded = 0;
    try (var pool = Executors.newFixedThreadPool(6)) {
      Callable<Integer> call = () -> verify(token).status();
      for (var status : pool.invokeAll(IntStream.range(0, 6).mapToObj(i -> call).toList())) {
        succeeded += status.get() == 204 ? 1 : 0;
      }
    }
    assertThat(succeeded).isEqualTo(1);
  }

  @Test // AC-02.3
  void resendInvalidatesOldLink() {
    var oldToken = mailbox.latestToken(EMAIL);

    assertThat(resend(" AN@example.com").status()).isEqualTo(202);

    var newToken = mailbox.latestToken(EMAIL);
    assertThat(newToken).isNotEqualTo(oldToken);
    assertThat(verify(oldToken).status()).isEqualTo(400);
    assertThat(verify(newToken).status()).isEqualTo(204);
  }

  @Test // AC-02.3, NFR-02
  void resendDoesNotRevealWhetherEmailExistsOrIsVerified() {
    verify(mailbox.latestToken(EMAIL));

    var verifiedUser = resend(EMAIL);
    var unknown = resend("khong-co@example.com");

    assertThat(verifiedUser.status()).isEqualTo(202).isEqualTo(unknown.status());
    assertThat(verifiedUser.raw().body()).isEqualTo(unknown.raw().body());
    assertThat(mailbox.sentTo(EMAIL)).hasSize(1); // chỉ có thư lúc đăng ký
    assertThat(mailbox.sentTo("khong-co@example.com")).isEmpty();
  }
}
