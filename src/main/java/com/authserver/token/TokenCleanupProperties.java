package com.authserver.token;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Tác vụ dọn dữ liệu hết hạn (NFR-18).
 *
 * @param retention giữ lại bao lâu sau khi hết hạn, để còn điều tra khi có sự cố
 */
@Validated
@ConfigurationProperties("app.cleanup")
record TokenCleanupProperties(@NotNull Duration retention) {}
