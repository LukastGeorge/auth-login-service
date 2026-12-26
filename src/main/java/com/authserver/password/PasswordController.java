package com.authserver.password;

import com.authserver.common.security.CurrentUser;
import com.authserver.common.security.SecureTokens;
import com.authserver.common.web.ClientInfo;
import com.authserver.ratelimit.RateLimitRule;
import com.authserver.ratelimit.RateLimitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Các endpoint về mật khẩu. */
@RestController
@RequestMapping("/api/v1")
class PasswordController {

  private final PasswordService passwords;
  private final RateLimitService rateLimits;

  PasswordController(PasswordService passwords, RateLimitService rateLimits) {
    this.passwords = passwords;
    this.rateLimits = rateLimits;
  }

  @PostMapping("/auth/forgot-password")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Tag(name = "auth")
  @Operation(
      summary = "Yêu cầu link đặt lại mật khẩu (US-09)",
      description = "Luôn trả 202, dù email có tồn tại hay không.")
  void forgot(@Valid @RequestBody ForgotPasswordRequest request) {
    rateLimits.check(RateLimitRule.FORGOT_PASSWORD_EMAIL, SecureTokens.sha256(request.email()));
    passwords.requestReset(request.email());
  }

  @PostMapping("/auth/reset-password")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Tag(name = "auth")
  @Operation(
      summary = "Đặt mật khẩu mới bằng mã trong link (US-09)",
      description = "Thành công thì mọi phiên bị thu hồi và khoá tạm được gỡ.")
  void reset(@Valid @RequestBody ResetPasswordRequest request, HttpServletRequest http) {
    passwords.reset(request.token(), request.newPassword(), ClientInfo.of(http));
  }

  @PostMapping("/me/change-password")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Tag(name = "me")
  @Operation(
      summary = "Đổi mật khẩu (US-10)",
      description = "Thu hồi mọi phiên khác, giữ phiên hiện tại.")
  void change(
      @Valid @RequestBody ChangePasswordRequest request,
      JwtAuthenticationToken authentication,
      HttpServletRequest http) {
    passwords.change(
        CurrentUser.of(authentication),
        request.currentPassword(),
        request.newPassword(),
        ClientInfo.of(http));
  }
}
