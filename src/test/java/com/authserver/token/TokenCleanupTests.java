package com.authserver.token;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.support.IntegrationTest;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** NFR-18 Dọn phiên, token và link hết hạn quá 30 ngày. */
class TokenCleanupTests extends IntegrationTest {

  @Autowired private TokenCleanupService cleanup;

  private int count(String table) {
    return jdbc.sql("SELECT count(*) FROM " + table).query(Integer.class).single();
  }

  @Test
  void deletesOnlyWhatExpiredMoreThan30DaysAgo() {
    var tokens = signUp("an@example.com");
    api.refresh(tokens); // hai refresh token, token cũ trỏ tới token mới

    clock.advance(Duration.ofDays(29));
    cleanup.deleteExpired();
    assertThat(count("refresh_tokens")).isEqualTo(2);
    assertThat(count("one_time_tokens")).isEqualTo(1);

    clock.advance(Duration.ofDays(9)); // ngày 38: token hết hạn ngày 7, link hết hạn ngày 1
    cleanup.deleteExpired();
    assertThat(count("refresh_tokens")).isZero();
    assertThat(count("one_time_tokens")).isZero();
    assertThat(count("sessions")).isEqualTo(1); // phiên hết hạn ngày 30, chưa đủ lâu

    clock.advance(Duration.ofDays(23)); // ngày 61
    cleanup.deleteExpired();
    assertThat(count("sessions")).isZero();
    assertThat(count("users")).isEqualTo(1);
  }
}
