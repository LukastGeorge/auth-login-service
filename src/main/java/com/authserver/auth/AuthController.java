package com.authserver.auth;

import com.authserver.common.error.ApiException;
import com.authserver.common.error.ErrorCode;
import com.authserver.common.security.SecureTokens;
import com.authserver.common.web.ClientInfo;
import com.authserver.ratelimit.RateLimitRule;
import com.authserver.ratelimit.RateLimitService;
import com.authserver.token.TokenResponse;
import com.authserver.token.TokenResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
  private final LoginService login;
  private final RateLimitService rateLimits;

  AuthController(
      AuthService auth,
      EmailVerificationService emailVerification,
      LoginService login,
      RateLimitService rateLimits) {
    this.auth = auth;
    this.emailVerification = emailVerification;
    this.login = login;
    this.rateLimits = rateLimits;
  }

  @PostMapping("/register")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Operation(
      summary = "Đăng ký tài khoản (US-01)",
      description = "Luôn trả 202 nếu dữ liệu hợp lệ, kể cả khi email đã tồn tại.")
  void register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
    auth.register(request.email(), request.password(), ClientInfo.of(http));
  }

  @PostMapping("/verify-email")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Xác minh email bằng mã trong link (US-02)")
  void verifyEmail(@Valid @RequestBody TokenRequest request, HttpServletRequest http) {
    emailVerification.verify(request.token(), ClientInfo.of(http));
  }

  @PostMapping("/resend-verification")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Operation(summary = "Gửi lại email xác minh (US-02)", description = "Luôn trả 202.")
  void resendVerification(@Valid @RequestBody EmailRequest request) {
    rateLimits.check(RateLimitRule.RESEND_VERIFICATION_EMAIL, SecureTokens.sha256(request.email()));
    emailVerification.resend(request.email());
  }

  @PostMapping("/login")
  @Operation(
      summary = "Đăng nhập bằng email và mật khẩu (US-03)",
      description = "Access token trong body, refresh token trong cookie HttpOnly.")
  ResponseEntity<TokenResponse> login(
      @Valid @RequestBody LoginRequest request, HttpServletRequest http) {
    return switch (login.login(request.email(), request.password(), ClientInfo.of(http))) {
      case LoginResult.Success success -> TokenResponses.issued(success.tokens());
      case LoginResult.InvalidCredentials ignored ->
          throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
      case LoginResult.Locked locked ->
          throw new ApiException(
              ErrorCode.ACCOUNT_LOCKED,
              locked.until() == null ? Map.of() : Map.of("lockedUntil", locked.until()),
              new HttpHeaders());
    };
  }
}
