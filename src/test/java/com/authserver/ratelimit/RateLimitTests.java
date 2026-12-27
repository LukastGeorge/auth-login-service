package com.authserver.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.support.ApiClient.Response;
import com.authserver.support.IntegrationTest;
import java.time.Duration;
import java.util.Map;
import java.util.function.IntFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** US-12 Giới hạn tần suất (BR-06). */
class RateLimitTests extends IntegrationTest {

  @BeforeEach
  void startAtWindowBoundary() {
    clock.alignTo(Duration.ofHours(1));
  }

  private Response postEmail(String path, String email) {
    return api.post("/api/v1/auth/" + path, Map.of("email", email));
  }

  private static void assertLimited(Response response, long maxRetryAfter) {
    assertThat(response.status()).isEqualTo(429);
    assertThat(response.code()).isEqualTo("TOO_MANY_REQUESTS");
    assertThat(Long.parseLong(response.header("Retry-After"))).isBetween(1L, maxRetryAfter);
  }

  /** {@code allowed} lần đầu được xử lý, lần kế tiếp bị chặn. */
  private static void assertAllows(int allowed, long maxRetryAfter, IntFunction<Response> call) {
    for (int i = 0; i < allowed; i++) {
      assertThat(call.apply(i).status()).isNotEqualTo(429);
    }
    assertLimited(call.apply(allowed), maxRetryAfter);
  }

  @Test // AC-12.1
  void loginAllows20PerMinutePerIp() {
    assertAllows(20, 60, i -> api.login("user" + i + "@example.com", "sai-mat-khau"));

    clock.advance(Duration.ofMinutes(1));
    assertThat(api.login("an@example.com", "sai-mat-khau").status()).isEqualTo(401);
  }

  @Test // AC-12.2
  void registerAllows5PerHourPerIp() {
    assertAllows(5, 3600, i -> api.register("user" + i + "@example.com", PASSWORD));
    assertThat(jdbc.sql("SELECT count(*) FROM users").query(Integer.class).single()).isEqualTo(5);
  }

  @Test // AC-12.2
  void forgotPasswordAllows3PerEmailAnd10PerIp() {
    assertAllows(3, 3600, i -> postEmail("forgot-password", "an@example.com"));
    // Đã gọi 4 lần từ IP này; còn 6 lần cho các email khác
    assertAllows(6, 3600, i -> postEmail("forgot-password", "user" + i + "@example.com"));
  }

  @Test // AC-12.2
  void resendVerificationAllows3PerEmailAnd10PerIp() {
    assertAllows(3, 3600, i -> postEmail("resend-verification", "an@example.com"));
    assertAllows(6, 3600, i -> postEmail("resend-verification", "user" + i + "@example.com"));
  }

  @Test // Client tự đặt X-Forwarded-For không né được giới hạn
  void forgedForwardedHeaderDoesNotBypassLimit() {
    assertAllows(
        20,
        60,
        i ->
            api.post(
                "/api/v1/auth/login",
                Map.of("email", "an@example.com", "password", "sai-mat-khau"),
                "X-Forwarded-For",
                "10.0.0." + i));
  }

  @Test // NFR-03, thiết kế mục 2.5
  void redisNeverHoldsPlainEmailAndCountersExpire() {
    postEmail("forgot-password", "an@example.com");

    var keys = redis.keys("rl:*");
    assertThat(keys).hasSize(2).noneMatch(key -> key.contains("example.com"));
    assertThat(keys).allSatisfy(key -> assertThat(redis.getExpire(key)).isBetween(1L, 3600L));
  }
}
