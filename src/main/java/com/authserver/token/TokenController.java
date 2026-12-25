package com.authserver.token;

import com.authserver.common.error.ApiException;
import com.authserver.common.error.ErrorCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Các endpoint làm việc với cookie refresh. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "auth")
class TokenController {

  private final TokenService tokens;

  TokenController(TokenService tokens) {
    this.tokens = tokens;
  }

  @PostMapping("/refresh")
  @Operation(
      summary = "Đổi refresh token lấy cặp token mới (US-04, US-05)",
      description = "Đọc refresh token từ cookie. Gửi lại token đã dùng thì cả phiên bị thu hồi.")
  ResponseEntity<TokenResponse> refresh(
      @Parameter(hidden = true) @CookieValue(TokenResponses.COOKIE) Optional<String> cookie) {
    // Mọi lý do đều trả cùng một lỗi; lý do thật chỉ nằm trong log (thiết kế mục 3.4)
    return cookie
        .flatMap(tokens::refresh)
        .map(TokenResponses::issued)
        .orElseThrow(() ->
            new ApiException(
                ErrorCode.INVALID_REFRESH_TOKEN, Map.of(), TokenResponses.clearCookie()));
  }
}
