package com.authserver.password;

import com.authserver.common.validation.ValidPassword;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

record ChangePasswordRequest(
    @NotEmpty(message = "Mật khẩu hiện tại không được để trống")
        @Size(max = 128, message = "Mật khẩu dài tối đa 128 ký tự")
        String currentPassword,
    @ValidPassword String newPassword) {

  @Override
  public String toString() {
    return "ChangePasswordRequest[]";
  }
}
