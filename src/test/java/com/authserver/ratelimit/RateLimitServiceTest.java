package com.authserver.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;

@ExtendWith(OutputCaptureExtension.class)
class RateLimitServiceTest {

  @Test // AC-12.3 (Q3)
  void redisFailureLetsRequestThroughWithWarning(CapturedOutput output) {
    var redis = mock(StringRedisTemplate.class);
    when(redis.opsForValue()).thenThrow(new RedisConnectionFailureException("Redis hỏng"));
    var rules =
        Arrays.stream(RateLimitRule.values())
            .collect(
                Collectors.toMap(
                    rule -> rule, rule -> new RateLimitProperties.Limit(1, Duration.ofMinutes(1))));
    var service = new RateLimitService(redis, new RateLimitProperties(rules), Clock.systemUTC());

    for (int i = 0; i < 3; i++) {
      assertThatCode(() -> service.check(RateLimitRule.LOGIN_IP, "127.0.0.1"))
          .doesNotThrowAnyException();
    }
    assertThat(output.getAll()).contains("Redis lỗi, tạm bỏ qua giới hạn tần suất");
  }

  @Test
  void missingRuleStopsStartup() {
    assertThatThrownBy(() -> new RateLimitProperties(java.util.Map.of()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("LOGIN_IP");
  }
}
