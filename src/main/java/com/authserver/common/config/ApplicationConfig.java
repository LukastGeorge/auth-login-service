package com.authserver.common.config;

import java.time.Clock;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Bean dùng chung không thuộc riêng tính năng nào. */
@Configuration
@EnableAsync
@EnableScheduling
public class ApplicationConfig {

  /**
   * Mọi chỗ cần "bây giờ" đều lấy từ đây (UTC, NFR-17), nên test tua thời gian được mà không phải
   * chờ.
   */
  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }

  /** Mang requestId sang luồng nền, để log gửi email vẫn truy được về request gốc (NFR-16). */
  @Bean
  TaskDecorator mdcTaskDecorator() {
    return task -> {
      var context = MDC.getCopyOfContextMap();
      return () -> {
        if (context != null) {
          MDC.setContextMap(context);
        }
        try {
          task.run();
        } finally {
          MDC.clear();
        }
      };
    };
  }
}
