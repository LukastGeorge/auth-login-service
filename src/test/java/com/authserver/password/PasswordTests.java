package com.authserver.password;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.support.ApiClient.Response;
import com.authserver.support.ApiClient.Tokens;
import com.authserver.support.IntegrationTest;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** US-09 Quên và đặt lại mật khẩu, US-10 Đổi mật khẩu. */
class PasswordTests extends IntegrationTest {

  private static final String EMAIL = "an@example.com";
  private static final String NEW_PASSWORD = "Mat-khau-moi-2";

  private Tokens phone;
  private Tokens laptop;

  @BeforeEach
  void signInOnTwoDevices() {
    phone = signUp(EMAIL);
    laptop = signIn(EMAIL);
  }

  private Response forgot(String email) {
    return api.post("/api/v1/auth/forgot-password", Map.of("email", email));
  }

  private String requestResetToken() {
    forgot(EMAIL);
    return mailbox.latestToken(EMAIL);
  }

  private Response reset(String token, String newPassword) {
    return api.post(
        "/api/v1/auth/reset-password", Map.of("token", token, "newPassword", newPassword));
  }

  private Response change(Tokens caller, String current, String newPassword) {
    return api.post(
        "/api/v1/me/change-password",
        Map.of("currentPassword", current, "newPassword", newPassword),
        caller.bearer());
  }

  private String latestSubject() {
    return mailbox.sentTo(EMAIL).getLast().getSubject();
  }

  @Test // AC-09.1, NFR-02, NFR-19
  void forgotPasswordDoesNotRevealWhetherEmailExists() {
    var existing = forgot(" AN@example.com");
    var unknown = forgot("khong-co@example.com");

    assertThat(existing.status()).isEqualTo(202).isEqualTo(unknown.status());
    assertThat(existing.raw().body()).isEqualTo(unknown.raw().body());
    assertThat(mailbox.sentTo(EMAIL).getLast().getText())
        .contains("http://localhost:3000/reset-password#token=");
    assertThat(mailbox.sentTo("khong-co@example.com")).isEmpty();
  }

  @Test // AC-09.2
  void resetReplacesPasswordRevokesSessionsAndNotifiesOwner() {
    assertThat(reset(requestResetToken(), NEW_PASSWORD).status()).isEqualTo(204);

    assertThat(api.login(EMAIL, PASSWORD).status()).isEqualTo(401);
    assertThat(api.login(EMAIL, NEW_PASSWORD).status()).isEqualTo(200);
    assertThat(api.refresh(phone).status()).isEqualTo(401);
    assertThat(api.refresh(laptop).status()).isEqualTo(401);
    assertThat(latestSubject()).isEqualTo("Mật khẩu của bạn đã được đổi");
  }

  @Test // AC-09.2
  void resetClearsTemporaryLockButNotAdminLock() {
    jdbc.sql("UPDATE users SET locked_until = now() + interval '10 minutes'").update();
    reset(requestResetToken(), NEW_PASSWORD);
    assertThat(api.login(EMAIL, NEW_PASSWORD).status()).isEqualTo(200);

    jdbc.sql("UPDATE users SET admin_locked_at = now()").update();
    assertThat(reset(requestResetToken(), PASSWORD).status()).isEqualTo(204);
    assertThat(api.login(EMAIL, PASSWORD).status()).isEqualTo(423);
  }

  @Test // AC-09.3, BR-04
  void usedOrExpiredLinkIsRejected() {
    var token = requestResetToken();
    reset(token, NEW_PASSWORD);
    assertThat(reset(token, "Mat-khau-khac-3").code()).isEqualTo("INVALID_OR_EXPIRED_TOKEN");

    var expired = requestResetToken();
    clock.advance(Duration.ofMinutes(30).plusSeconds(1));
    assertThat(reset(expired, "Mat-khau-khac-3").code()).isEqualTo("INVALID_OR_EXPIRED_TOKEN");
    assertThat(api.login(EMAIL, NEW_PASSWORD).status()).isEqualTo(200);
  }

  @Test
  void requestingAgainInvalidatesOldLink() {
    var oldToken = requestResetToken();
    requestResetToken();

    assertThat(reset(oldToken, NEW_PASSWORD).code()).isEqualTo("INVALID_OR_EXPIRED_TOKEN");
  }

  @Test
  void emailVerificationLinkCannotResetPassword() {
    var verificationToken = mailbox.latestToken(EMAIL);

    assertThat(reset(verificationToken, NEW_PASSWORD).code()).isEqualTo("INVALID_OR_EXPIRED_TOKEN");
  }

  @Test // BR-02: mật khẩu mới không hợp lệ thì link vẫn dùng lại được
  void rejectedNewPasswordDoesNotConsumeLink() {
    var token = requestResetToken();

    for (var invalid : new String[] {"ngan", EMAIL}) {
      var response = reset(token, invalid);
      assertThat(response.code()).isEqualTo("VALIDATION_ERROR");
      assertThat(response.json().at("/errors/0/field").asString()).isEqualTo("newPassword");
    }
    assertThat(reset(token, NEW_PASSWORD).status()).isEqualTo(204);
  }

  @Test // AC-10.1
  void changeKeepsCurrentSessionAndRevokesOthers() {
    assertThat(change(phone, PASSWORD, NEW_PASSWORD).status()).isEqualTo(204);

    assertThat(api.refresh(phone).status()).isEqualTo(200);
    assertThat(api.refresh(laptop).status()).isEqualTo(401);
    assertThat(api.login(EMAIL, PASSWORD).status()).isEqualTo(401);
    assertThat(api.login(EMAIL, NEW_PASSWORD).status()).isEqualTo(200);
    assertThat(latestSubject()).isEqualTo("Mật khẩu của bạn đã được đổi");
  }

  @Test // AC-10.2
  void wrongCurrentPasswordChangesNothing() {
    var response = change(phone, "sai-mat-khau", NEW_PASSWORD);

    assertThat(response.status()).isEqualTo(400);
    assertThat(response.code()).isEqualTo("WRONG_PASSWORD");
    assertThat(api.login(EMAIL, PASSWORD).status()).isEqualTo(200);
    assertThat(api.refresh(laptop).status()).isEqualTo(200);
  }

  @Test
  void changeValidatesNewPasswordAndNeedsAccessToken() {
    assertThat(change(phone, PASSWORD, EMAIL).code()).isEqualTo("VALIDATION_ERROR");
    assertThat(change(phone, PASSWORD, "ngan").code()).isEqualTo("VALIDATION_ERROR");
    assertThat(api.post("/api/v1/me/change-password", Map.of()).status()).isEqualTo(401);
  }
}
