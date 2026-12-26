package com.authserver.token;

import com.authserver.common.error.ApiException;
import com.authserver.common.error.ErrorCode;
import com.authserver.common.security.CurrentUser;
import com.authserver.common.web.ClientInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Các endpoint làm việc với cookie refresh. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "auth")
class TokenController {

  private final TokenService tokens;
  private final SessionService sessions;

  TokenController(TokenService tokens, SessionService sessions) {
    this.tokens = tokens;
    this.sessions = sessions;
  }

  @PostMapping("/refresh")
  @Operation(
      summary = "Đổi refresh token lấy cặp token mới (US-04, US-05)",
      description = "Đọc refresh token từ cookie. Gửi lại token đã dùng thì cả phiên bị thu hồi.")
  ResponseEntity<TokenResponse> refresh(
      @Parameter(hidden = true) @CookieValue(TokenResponses.COOKIE) Optional<String> cookie,
      HttpServletRequest http) {
    // Mọi lý do đều trả cùng một lỗi; lý do thật chỉ nằm trong log (thiết kế mục 3.4)
    return cookie
        .flatMap(token -> tokens.refresh(token, ClientInfo.of(http)))
        .map(TokenResponses::issued)
        .orElseThrow(() ->
            new ApiException(
                ErrorCode.INVALID_REFRESH_TOKEN, Map.of(), TokenResponses.clearCookie()));
  }

  @PostMapping("/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT) // chỉ để Swagger ghi đúng 204
  @Operation(
      summary = "Đăng xuất phiên hiện tại (US-06)",
      description = "Dựa vào cookie, không cần access token. Luôn trả 204 và xoá cookie.")
  ResponseEntity<Void> logout(
      @Parameter(hidden = true) @CookieValue(TokenResponses.COOKIE) Optional<String> cookie) {
    cookie.ifPresent(sessions::logout);
    return loggedOut();
  }

  @PostMapping("/logout-all")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Đăng xuất khỏi mọi thiết bị (US-06)")
  ResponseEntity<Void> logoutAll(JwtAuthenticationToken authentication) {
    sessions.revokeAll(CurrentUser.of(authentication).id(), RevokeReason.LOGOUT_ALL);
    return loggedOut();
  }

  private static ResponseEntity<Void> loggedOut() {
    return ResponseEntity.noContent().headers(TokenResponses.clearCookie()).build();
  }
}
