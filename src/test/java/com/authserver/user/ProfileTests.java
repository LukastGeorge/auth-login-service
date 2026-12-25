package com.authserver.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.support.IntegrationTest;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** US-08 Xem thông tin tài khoản. */
class ProfileTests extends IntegrationTest {

  @Test // AC-08.1, NFR-17
  void returnsOwnProfileWithoutSensitiveFields() {
    var tokens = signUp("an@example.com");

    var response = api.get("/api/v1/me", tokens.bearer());

    assertThat(response.status()).isEqualTo(200);
    var json = response.json();
    assertThat(json.propertyNames())
        .containsExactlyInAnyOrder("id", "email", "role", "emailVerified", "createdAt");
    assertThat(json.path("email").asString()).isEqualTo("an@example.com");
    assertThat(json.path("role").asString()).isEqualTo("USER");
    assertThat(json.path("emailVerified").asBoolean()).isFalse();
    var createdAt = json.path("createdAt").asString();
    assertThat(createdAt).endsWith("Z"); // ISO-8601, UTC
    assertThat(Instant.parse(createdAt)).isBetween(Instant.now().minusSeconds(60), Instant.now());
  }

  @Test // AC-08.2
  void missingOrExpiredTokenIsUnauthorized() {
    var tokens = signUp("an@example.com");

    assertThat(api.get("/api/v1/me").code()).isEqualTo("UNAUTHORIZED");
    clock.advance(Duration.ofMinutes(16));
    assertThat(api.get("/api/v1/me", tokens.bearer()).code()).isEqualTo("UNAUTHORIZED");
  }
}
