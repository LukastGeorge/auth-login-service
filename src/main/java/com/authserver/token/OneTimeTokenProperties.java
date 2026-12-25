package com.authserver.token;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Thời hạn của link trong email (BR-04). */
@Validated
@ConfigurationProperties("app.one-time-token")
record OneTimeTokenProperties(
    @NotNull Duration verifyEmailTtl, @NotNull Duration resetPasswordTtl) {

  Duration ttlOf(OneTimeTokenPurpose purpose) {
    return switch (purpose) {
      case VERIFY_EMAIL -> verifyEmailTtl;
      case RESET_PASSWORD -> resetPasswordTtl;
    };
  }
}
