package com.authserver.token;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.support.IntegrationTest;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** US-06 Đăng xuất. */
class LogoutTests extends IntegrationTest {

  private static final String EMAIL = "an@example.com";

  @Test // AC-06.1
  void logoutRevokesOnlyCurrentSessionAndClearsCookie() {
    var phone = signUp(EMAIL);
    var laptop = signIn(EMAIL);

    var response = api.post("/api/v1/auth/logout", null, phone.cookie());

    assertThat(response.status()).isEqualTo(204);
    assertThat(response.header("Set-Cookie")).startsWith("refresh_token=;").contains("Max-Age=0");
    assertThat(api.refresh(phone).status()).isEqualTo(401);
    assertThat(api.refresh(laptop).status()).isEqualTo(200);
  }

  @Test // Idempotent (thiết kế mục 3.2)
  void logoutAlwaysReturns204() {
    var tokens = signUp(EMAIL);

    assertThat(api.post("/api/v1/auth/logout", null, tokens.cookie()).status()).isEqualTo(204);
    assertThat(api.post("/api/v1/auth/logout", null, tokens.cookie()).status()).isEqualTo(204);
    assertThat(api.post("/api/v1/auth/logout", null).status()).isEqualTo(204);
    assertThat(api.post("/api/v1/auth/logout", null, "Cookie", "refresh_token=la").status())
        .isEqualTo(204);
  }

  @Test // AC-06.2
  void logoutAllRevokesEverySessionOfThatUserOnly() {
    var other = signUp("binh@example.com");
    var sessions = Stream.of(signUp(EMAIL), signIn(EMAIL), signIn(EMAIL)).toList();

    var response = api.post("/api/v1/auth/logout-all", null, sessions.getFirst().bearer());

    assertThat(response.status()).isEqualTo(204);
    assertThat(response.header("Set-Cookie")).startsWith("refresh_token=;");
    assertThat(sessions).allSatisfy(s -> assertThat(api.refresh(s).status()).isEqualTo(401));
    assertThat(api.refresh(other).status()).isEqualTo(200);
  }

  @Test
  void logoutAllNeedsAccessToken() {
    var tokens = signUp(EMAIL);

    assertThat(api.post("/api/v1/auth/logout-all", null, tokens.cookie()).status()).isEqualTo(401);
  }
}
