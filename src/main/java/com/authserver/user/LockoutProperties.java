package com.authserver.user;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Khoá tạm khi đoán mật khẩu (BR-05).
 *
 * @param maxFailures số lần sai liên tiếp thì khoá
 * @param duration khoá trong bao lâu
 */
@Validated
@ConfigurationProperties("app.lockout")
record LockoutProperties(@Min(1) int maxFailures, @NotNull Duration duration) {}
