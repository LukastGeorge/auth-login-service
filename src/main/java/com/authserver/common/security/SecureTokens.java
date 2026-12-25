package com.authserver.common.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Sinh mã ngẫu nhiên (link email, refresh token) và băm để lưu.
 *
 * <p>SHA-256 là đủ vì mã có 256 bit ngẫu nhiên, không thể dò. Mật khẩu thì khác: người đặt nên dễ
 * đoán, phải dùng bcrypt chậm (NFR-01).
 */
public final class SecureTokens {

  private static final int BYTES = 32;
  private static final SecureRandom RANDOM = new SecureRandom();

  private SecureTokens() {}

  /** Chuỗi ngẫu nhiên 256 bit, dạng base64url nên đặt được vào link và cookie. */
  public static String generate() {
    var bytes = new byte[BYTES];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /** SHA-256 dạng hex, 64 ký tự. */
  public static String sha256(String value) {
    try {
      var digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("JVM nào cũng phải có SHA-256", e);
    }
  }
}
