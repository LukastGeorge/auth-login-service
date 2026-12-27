package com.authserver.common.security;

import java.util.Locale;

/** Xử lý địa chỉ email dùng chung: chuẩn hoá (BR-01) và che khi ghi log (NFR-03). */
public final class EmailAddresses {

  private EmailAddresses() {}

  /**
   * Cắt khoảng trắng và chuyển chữ thường, để {@code An@X.com} và {@code an@x.com} là một tài
   * khoản.
   */
  public static String normalize(String email) {
    // Locale.ROOT: kết quả không phụ thuộc ngôn ngữ của máy (tiếng Thổ đổi "I" thành "ı")
    return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
  }

  /** {@code nguyen@gmail.com} → {@code n***@gmail.com}. */
  public static String mask(String email) {
    int at = email.lastIndexOf('@');
    return at < 1 ? "***" : email.charAt(0) + "***" + email.substring(at);
  }
}
