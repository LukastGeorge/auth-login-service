package com.authserver.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Các endpoint dưới {@code /api/v1/auth}. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "auth")
class AuthController {

  private final AuthService auth;
  private final EmailVerificationService emailVerification;

  AuthController(AuthService auth, EmailVerificationService emailVerification) {
    this.auth = auth;
    this.emailVerification = emailVerification;
  }

  @PostMapping("/register")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Operation(
      summary = "Đăng ký tài khoản (US-01)",
      description = "Luôn trả 202 nếu dữ liệu hợp lệ, kể cả khi email đã tồn tại.")
  void register(@Valid @RequestBody RegisterRequest request) {
    auth.register(request.email(), request.password());
  }

  @PostMapping("/verify-email")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Xác minh email bằng mã trong link (US-02)")
  void verifyEmail(@Valid @RequestBody TokenRequest request) {
    emailVerification.verify(request.token());
  }

  @PostMapping("/resend-verification")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Operation(summary = "Gửi lại email xác minh (US-02)", description = "Luôn trả 202.")
  void resendVerification(@Valid @RequestBody EmailRequest request) {
    emailVerification.resend(request.email());
  }
}
