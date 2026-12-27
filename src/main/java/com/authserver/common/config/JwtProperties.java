package com.authserver.common.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.core.io.Resource;
import org.springframework.validation.annotation.Validated;

/**
 * Cấu hình access token (ADR 0003).
 *
 * @param issuer claim {@code iss}
 * @param accessTokenTtl thời hạn access token (BR-03)
 * @param privateKey khoá riêng RSA dạng PEM PKCS#8: {@code file:/run/secrets/jwt.pem} hoặc {@code
 *     base64:...}
 * @param previousPublicKeys khoá công khai cũ (PEM), còn được chấp nhận trong lúc thay khoá
 * @param allowGeneratedKey cho phép tự sinh khoá khi không cấu hình; chỉ dùng khi chạy thử
 */
@Validated
@ConfigurationProperties("app.jwt")
public record JwtProperties(
    @NotBlank String issuer,
    @NotNull Duration accessTokenTtl,
    Resource privateKey,
    @DefaultValue List<Resource> previousPublicKeys,
    boolean allowGeneratedKey) {}
