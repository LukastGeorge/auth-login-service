package com.authserver.ratelimit;

import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Giới hạn của từng luật. Thiếu luật nào thì ứng dụng không khởi động. */
@ConfigurationProperties("app.rate-limit")
record RateLimitProperties(Map<RateLimitRule, Limit> rules) {

  /** Tối đa {@code max} lần trong mỗi cửa sổ {@code window}. */
  record Limit(int max, Duration window) {

    Limit {
      if (max < 1 || window == null || window.toSeconds() < 1) {
        throw new IllegalArgumentException("Giới hạn tần suất không hợp lệ");
      }
    }
  }

  RateLimitProperties {
    for (var rule : RateLimitRule.values()) {
      if (rules == null || !rules.containsKey(rule)) {
        throw new IllegalArgumentException("Thiếu cấu hình app.rate-limit.rules cho " + rule);
      }
    }
  }
}
