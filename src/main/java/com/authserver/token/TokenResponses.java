package com.authserver.token;

import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;

/** Đưa token vào phản hồi HTTP: access token trong body, refresh token trong cookie (ADR 0004). */
public final class TokenResponses {

  public static final String COOKIE = "refresh_token";

  private TokenResponses() {}

  public static ResponseEntity<TokenResponse> issued(IssuedTokens tokens) {
    return ResponseEntity.ok()
        .header(
            HttpHeaders.SET_COOKIE, cookie(tokens.refreshToken(), tokens.refreshTtl()).toString())
        .cacheControl(CacheControl.noStore())
        .body(new TokenResponse(tokens.accessToken(), "Bearer", tokens.accessTtl().toSeconds()));
  }

  /** Bảo trình duyệt xoá cookie refresh. */
  static HttpHeaders clearCookie() {
    var headers = new HttpHeaders();
    headers.set(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString());
    return headers;
  }

  /**
   * HttpOnly: JavaScript không đọc được nên XSS không lấy cắp được. SameSite=Strict: trang khác
   * không gửi kèm được (chống CSRF). Path: chỉ gửi tới các endpoint auth.
   */
  private static ResponseCookie cookie(String value, Duration maxAge) {
    return ResponseCookie.from(COOKIE, value)
        .httpOnly(true)
        .secure(true)
        .sameSite("Strict")
        .path("/api/v1/auth")
        .maxAge(maxAge)
        .build();
  }
}
