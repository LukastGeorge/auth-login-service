package com.authserver.ratelimit;

import com.authserver.common.error.ApiException;
import com.authserver.common.error.ErrorCode;
import java.time.Clock;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;

/**
 * Đếm request theo cửa sổ cố định trong Redis, dùng chung giữa các instance (ADR 0005).
 *
 * <p>Redis hỏng thì cho qua và ghi cảnh báo (Q3): mất lớp chặn theo IP vẫn nhẹ hơn là không ai đăng
 * nhập được. Khoá tài khoản nằm trong PostgreSQL nên vẫn hoạt động.
 */
@Service
public class RateLimitService {

  private static final Logger log = LoggerFactory.getLogger(RateLimitService.class);

  private final StringRedisTemplate redis;
  private final RateLimitProperties properties;
  private final Clock clock;

  RateLimitService(StringRedisTemplate redis, RateLimitProperties properties, Clock clock) {
    this.redis = redis;
    this.properties = properties;
    this.clock = clock;
  }

  /**
   * Tính một lượt; vượt giới hạn thì ném lỗi 429 kèm {@code Retry-After}.
   *
   * @param subject IP hoặc bản băm của email; không đưa email dạng rõ vào Redis (NFR-03)
   */
  public void check(RateLimitRule rule, String subject) {
    var limit = properties.rules().get(rule);
    long windowSeconds = limit.window().toSeconds();
    long now = clock.instant().getEpochSecond();
    var key = "rl:%s:%s:%d".formatted(rule, subject, now / windowSeconds);
    if (increment(key, limit) > limit.max()) {
      var headers = new HttpHeaders();
      headers.set(HttpHeaders.RETRY_AFTER, String.valueOf(windowSeconds - now % windowSeconds));
      throw new ApiException(ErrorCode.TOO_MANY_REQUESTS, Map.of(), headers);
    }
  }

  private long increment(String key, RateLimitProperties.Limit limit) {
    try {
      Long count = redis.opsForValue().increment(key);
      if (count == null) {
        return 0;
      }
      if (count == 1) {
        redis.expire(key, limit.window());
      }
      return count;
    } catch (DataAccessException e) {
      log.warn("Redis lỗi, tạm bỏ qua giới hạn tần suất: {}", e.getClass().getSimpleName());
      return 0;
    }
  }
}
