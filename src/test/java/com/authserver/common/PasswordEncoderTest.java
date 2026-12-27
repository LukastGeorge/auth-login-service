package com.authserver.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.common.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/** NFR-01: test tích hợp dùng bcrypt cost thấp, nên cost của bản thật phải được kiểm riêng. */
class PasswordEncoderTest {

  @Test
  void productionEncoderUsesBcryptCost12() {
    PasswordEncoder encoder =
        ReflectionTestUtils.invokeMethod(new SecurityConfig(), "passwordEncoder");

    assertThat(encoder.encode("Mat-khau-1")).startsWith("$2a$12$").hasSize(60);
  }
}
