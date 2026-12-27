package com.authserver.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Bean thay thế trong test tích hợp. Mọi thứ khác là cấu hình thật. */
@TestConfiguration(proxyBeanMethods = false)
public class TestBeans {

  @Bean
  @Primary
  TestClock testClock() {
    return new TestClock();
  }

  @Bean
  @Primary
  Mailbox mailbox(ThreadPoolTaskExecutor applicationTaskExecutor) {
    return new Mailbox(applicationTaskExecutor);
  }

  /** Cost 4 cho test chạy nhanh; cost 12 của bản thật được kiểm riêng ở PasswordEncoderTest. */
  @Bean
  @Primary
  PasswordEncoder fastPasswordEncoder() {
    return new BCryptPasswordEncoder(4);
  }
}
