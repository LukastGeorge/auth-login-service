package com.authserver.password;

import com.authserver.common.validation.ValidPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record ResetPasswordRequest(
    @NotBlank(message = "Thiếu mã") @Size(max = 128, message = "Mã dài tối đa 128 ký tự")
        String token,
    @ValidPassword String newPassword) {

  @Override
  public String toString() {
    return "ResetPasswordRequest[]";
  }
}
