package com.authserver.mail;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Cấu hình email.
 *
 * @param from địa chỉ người gửi
 * @param frontendUrl gốc của mọi link trong email; luôn lấy từ cấu hình, không lấy từ request
 *     (NFR-19)
 * @param registerWarningInterval mỗi email chỉ nhận một thư cảnh báo đăng ký trong khoảng này
 *     (AC-01.6)
 */
@Validated
@ConfigurationProperties("app.mail")
record MailProperties(
    @NotBlank String from, @NotNull URI frontendUrl, @NotNull Duration registerWarningInterval) {}
