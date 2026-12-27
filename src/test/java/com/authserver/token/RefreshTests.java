package com.authserver.token;

import static com.authserver.support.ApiClient.tokens;
import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.support.ApiClient.Response;
import com.authserver.support.ApiClient.Tokens;
import com.authserver.support.IntegrationTest;
import com.nimbusds.jwt.SignedJWT;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** US-04 Duy trì đăng nhập, US-05 Chặn token bị đánh cắp. */
class RefreshTests extends IntegrationTest {

  private Tokens first;

  @BeforeEach
  void signInFirst() {
    first = signUp("an@example.com");
  }

  private void assertRejected(Response response) {
    assertThat(response.status()).isEqualTo(401);
    assertThat(response.code()).isEqualTo("INVALID_REFRESH_TOKEN");
    assertThat(response.header("Set-Cookie"))
        .startsWith("refresh_token=;")
        .contains("Max-Age=0", "Path=/api/v1/auth");
  }

  private String revokeReason() {
    return jdbc.sql("SELECT revoke_reason FROM sessions")
        .query(String.class)
        .optional()
        .orElse(null);
  }

  @Test // AC-04.1
  void refreshRotatesTokenAndKeepsSession() throws Exception {
    var second = tokens(api.refresh(first));

    assertThat(second.refresh()).isNotEqualTo(first.refresh());
    assertThat(SignedJWT.parse(second.access()).getJWTClaimsSet().getStringClaim("sid"))
        .isEqualTo(SignedJWT.parse(first.access()).getJWTClaimsSet().getStringClaim("sid"));
    var third = tokens(api.refresh(second));
    assertThat(third.refresh()).isNotEqualTo(second.refresh());
    // Chuỗi thay thế được lưu lại để điều tra: R1 → R2 → R3
    var replaced =
        jdbc.sql(
                "SELECT count(*) FROM refresh_tokens WHERE used_at IS NOT NULL AND replaced_by_id IS NOT NULL")
            .query(Integer.class)
            .single();
    assertThat(replaced).isEqualTo(2);
  }

  @Test // AC-04.2
  void missingUnknownOrExpiredTokenIsRejected() {
    assertRejected(api.post("/api/v1/auth/refresh", null));
    assertRejected(api.refresh(new Tokens("", "khong-ton-tai")));
    clock.advance(Duration.ofDays(7).plusSeconds(1));
    assertRejected(api.refresh(first));
  }

  @Test // AC-04.3
  void lockedAccountCannotRefresh() {
    jdbc.sql("UPDATE users SET admin_locked_at = now()").update();
    assertRejected(api.refresh(first));

    jdbc.sql("UPDATE users SET admin_locked_at = NULL, locked_until = now() + interval '1 hour'")
        .update();
    assertRejected(api.refresh(first));
  }

  @Test // AC-04.4, BR-09
  void sessionEndsAfter30DaysEvenWhenRefreshedRegularly() {
    var current = first;
    for (int day = 6; day <= 24; day += 6) {
      clock.advance(Duration.ofDays(6));
      current = tokens(api.refresh(current));
    }
    var beyondSession =
        jdbc.sql(
                """
                SELECT count(*) FROM refresh_tokens t JOIN sessions s ON s.id = t.session_id
                WHERE t.expires_at > s.expires_at
                """)
            .query(Integer.class)
            .single();
    assertThat(beyondSession).isZero();

    clock.advance(Duration.ofDays(6).plusSeconds(1));
    assertRejected(api.refresh(current));
  }

  @Test // AC-04.4: kể cả khi refresh token còn hạn
  void expiredSessionRejectsUnexpiredRefreshToken() {
    jdbc.sql("UPDATE sessions SET expires_at = ?")
        .param(OffsetDateTime.now().minusSeconds(1))
        .update();

    assertRejected(api.refresh(first));
  }

  @Test // AC-05.1
  void reusingRotatedTokenRevokesWholeSession() {
    var second = tokens(api.refresh(first));

    assertRejected(api.refresh(first)); // kẻ gian (hoặc chủ thật) gửi lại R1

    assertRejected(api.refresh(second)); // R2 cũng không dùng được nữa
    assertThat(revokeReason()).isEqualTo("REUSE_DETECTED");
  }

  @Test
  void reuseDoesNotAffectOtherSessions() {
    var otherDevice = signIn("an@example.com");
    api.refresh(first);

    assertRejected(api.refresh(first));

    assertThat(api.refresh(otherDevice).status()).isEqualTo(200);
  }

  @Test // ADR 0004: khoá dòng, không bao giờ có hai token mới từ một token cũ
  void concurrentRefreshWithSameTokenSucceedsAtMostOnce() throws Exception {
    var succeeded = 0;
    try (var pool = Executors.newFixedThreadPool(6)) {
      Callable<Integer> call = () -> api.refresh(first).status();
      for (var status : pool.invokeAll(IntStream.range(0, 6).mapToObj(i -> call).toList())) {
        succeeded += status.get() == 200 ? 1 : 0;
      }
    }
    assertThat(succeeded).isEqualTo(1);
    assertThat(revokeReason()).isEqualTo("REUSE_DETECTED");
  }
}
