package com.authserver.token;

/** Body khi đăng nhập/refresh. Refresh token chỉ nằm trong cookie, không có ở đây (ADR 0004). */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {

  @Override
  public String toString() {
    return "TokenResponse[]";
  }
}
