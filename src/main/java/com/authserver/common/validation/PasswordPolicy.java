package com.authserver.common.validation;

import com.authserver.common.error.ApiException;

/** Phần của BR-02 cần biết email, nên không kiểm được bằng {@link ValidPassword} trên DTO. */
public final class PasswordPolicy {

  private PasswordPolicy() {}

  /** Ném lỗi 400 chỉ vào {@code field} nếu mật khẩu trùng email. */
  public static void requireNotEmail(String password, String email, String field) {
    if (password.equalsIgnoreCase(email)) {
      throw ApiException.invalidField(field, "Mật khẩu không được trùng email");
    }
  }
}
