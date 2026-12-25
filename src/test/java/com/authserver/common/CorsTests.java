package com.authserver.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.support.IntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Trình duyệt chỉ cho các trang trong danh sách gọi API (threat model 3.3). */
class CorsTests extends IntegrationTest {

  @Test
  void configuredFrontendIsAllowedWithCookies() {
    var response = api.login("an@example.com", PASSWORD);
    assertThat(response.header("Access-Control-Allow-Origin")).isNull();

    var fromFrontend =
        api.post(
            "/api/v1/auth/login",
            Map.of("email", "an@example.com", "password", PASSWORD),
            "Origin",
            "http://localhost:3000");
    assertThat(fromFrontend.header("Access-Control-Allow-Origin"))
        .isEqualTo("http://localhost:3000");
    assertThat(fromFrontend.header("Access-Control-Allow-Credentials")).isEqualTo("true");
  }

  @Test
  void otherOriginIsRejectedBeforeReachingTheApplication() {
    var response =
        api.post(
            "/api/v1/auth/register",
            Map.of("email", "an@example.com", "password", PASSWORD),
            "Origin",
            "https://attacker.example");

    assertThat(response.status()).isEqualTo(403);
    assertThat(jdbc.sql("SELECT count(*) FROM users").query(Integer.class).single()).isZero();
  }
}
