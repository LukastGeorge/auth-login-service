package com.authserver.token;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Thời hạn phiên đăng nhập.
 *
 * @param refreshTokenTtl hạn của mỗi refresh token (BR-03)
 * @param absoluteTtl hạn tuyệt đối của phiên tính từ lúc đăng nhập (BR-09)
 */
@Validated
@ConfigurationProperties("app.session")
record SessionProperties(@NotNull Duration refreshTokenTtl, @NotNull Duration absoluteTtl) {}
