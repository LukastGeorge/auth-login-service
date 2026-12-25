package com.authserver.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.common.security.SecureTokens;
import com.authserver.support.ApiClient;
import com.authserver.support.IntegrationTest;
import com.nimbusds.jwt.SignedJWT;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** US-03 Đăng nhập. */
@ExtendWith(OutputCaptureExtension.class)
class LoginTests extends IntegrationTest {

  private static final String EMAIL = "an@example.com";

  @BeforeEach
  void registerUser() {
    api.register(EMAIL, PASSWORD);
  }

  private void setUserColumn(String column, Instant value) {
    jdbc.sql("UPDATE users SET " + column + " = ?")
        .param(OffsetDateTime.ofInstant(value, ZoneOffset.UTC))
        .update();
  }

  @Test // AC-03.1, AC-03.3 (chưa xác minh email vẫn đăng nhập được)
  void correctPasswordReturnsAccessTokenAndHttpOnlyCookie() {
    var response = api.login(" AN@example.com", PASSWORD);

    assertThat(response.status()).isEqualTo(200);
    assertThat(response.json().path("tokenType").asString()).isEqualTo("Bearer");
    assertThat(response.json().path("expiresIn").asInt()).isEqualTo(900);
    assertThat(response.header("Cache-Control")).isEqualTo("no-store");
    assertThat(response.header("Set-Cookie"))
        .startsWith("refresh_token=")
        .contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api/v1/auth", "Max-Age=604800");
    // ADR 0004: refresh token không bao giờ nằm trong body
    assertThat(response.raw().body()).doesNotContain(ApiClient.tokens(response).refresh());
  }

  @Test // ADR 0003
  void accessTokenCarriesExpectedClaims() throws Exception {
    var claims = SignedJWT.parse(signIn(EMAIL).access()).getJWTClaimsSet();

    var user = jdbc.sql("SELECT id FROM users").query(String.class).single();
    var session = jdbc.sql("SELECT id FROM sessions").query(String.class).single();
    assertThat(claims.getSubject()).isEqualTo(user);
    assertThat(claims.getStringClaim("sid")).isEqualTo(session);
    assertThat(claims.getStringListClaim("roles")).containsExactly("USER");
    assertThat(claims.getIssuer()).isEqualTo("http://localhost:8080");
    assertThat(claims.getJWTID()).isNotBlank();
    assertThat(claims.getExpirationTime().getTime() - claims.getIssueTime().getTime())
        .isEqualTo(Duration.ofMinutes(15).toMillis());
  }

  @Test // NFR-01, BR-09
  void sessionStoresDeviceAndOnlyHashOfRefreshToken() {
    var tokens =
        ApiClient.tokens(
            api.post(
                "/api/v1/auth/login",
                Map.of("email", EMAIL, "password", PASSWORD),
                "User-Agent",
                "Thiet-bi-thu"));

    var session =
        jdbc.sql(
                """
                SELECT user_agent, host(ip) AS ip,
                       extract(epoch FROM expires_at - created_at)::int AS ttl
                FROM sessions
                """)
            .query()
            .singleRow();
    assertThat(session)
        .containsEntry("user_agent", "Thiet-bi-thu")
        .containsEntry("ttl", (int) Duration.ofDays(30).toSeconds());
    assertThat(session.get("ip")).isIn("127.0.0.1", "::1");
    assertThat(jdbc.sql("SELECT token_hash FROM refresh_tokens").query(String.class).single())
        .isEqualTo(SecureTokens.sha256(tokens.refresh()));
  }

  @Test // AC-03.2, NFR-02
  void wrongPasswordAndUnknownEmailLookTheSame() {
    var wrongPassword = api.login(EMAIL, "sai-mat-khau");
    var unknownEmail = api.login("khong-co@example.com", PASSWORD);

    for (var response : new ApiClient.Response[] {wrongPassword, unknownEmail}) {
      assertThat(response.status()).isEqualTo(401);
      assertThat(response.code()).isEqualTo("INVALID_CREDENTIALS");
      assertThat(response.json().path("detail").asString())
          .isEqualTo("Email hoặc mật khẩu không đúng");
      assertThat(response.header("Set-Cookie")).isNull();
    }
  }

  @Test // AC-03.4, TQ1
  void temporarilyLockedAccountIsRevealedOnlyToWhoeverKnowsThePassword() {
    setUserColumn("locked_until", clock.instant().plusSeconds(600));

    var correct = api.login(EMAIL, PASSWORD);
    assertThat(correct.status()).isEqualTo(423);
    assertThat(correct.code()).isEqualTo("ACCOUNT_LOCKED");
    assertThat(Instant.parse(correct.json().path("lockedUntil").asString()))
        .isAfter(clock.instant());
    assertThat(api.login(EMAIL, "sai-mat-khau").code()).isEqualTo("INVALID_CREDENTIALS");
  }

  @Test // AC-03.4
  void adminLockedAccountHasNoUnlockTime() {
    setUserColumn("admin_locked_at", clock.instant());

    var response = api.login(EMAIL, PASSWORD);

    assertThat(response.status()).isEqualTo(423);
    assertThat(response.json().has("lockedUntil")).isFalse();
  }

  @Test
  void invalidInputDoesNotRevealPasswordRules() {
    assertThat(api.login(EMAIL, "ngan").code()).isEqualTo("INVALID_CREDENTIALS");
    assertThat(api.login(EMAIL, "").code()).isEqualTo("VALIDATION_ERROR");
    assertThat(api.login(EMAIL, "x".repeat(129)).code()).isEqualTo("VALIDATION_ERROR");
    assertThat(api.login(EMAIL, "x".repeat(128)).code()).isEqualTo("INVALID_CREDENTIALS");
  }

  @Test // Client gắn access token hết hạn vào mọi request vẫn đăng nhập lại được
  void staleAuthorizationHeaderDoesNotBreakLogin() {
    var response =
        api.post(
            "/api/v1/auth/login",
            Map.of("email", EMAIL, "password", PASSWORD),
            "Authorization",
            "Bearer khong.hop.le");

    assertThat(response.status()).isEqualTo(200);
  }

  @Test // NFR-03
  void tokensNeverReachLog(CapturedOutput output) {
    var tokens = signIn(EMAIL);

    assertThat(output.getAll())
        .doesNotContain(tokens.access())
        .doesNotContain(tokens.refresh())
        .doesNotContain(PASSWORD);
  }
}
