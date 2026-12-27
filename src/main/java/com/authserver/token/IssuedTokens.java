package com.authserver.token;

import java.time.Duration;

/** Cặp token vừa phát. Chỉ tồn tại trong bộ nhớ, không bao giờ được lưu hay ghi log. */
public record IssuedTokens(
    String accessToken, Duration accessTtl, String refreshToken, Duration refreshTtl) {

  @Override
  public String toString() {
    return "IssuedTokens[]";
  }
}
