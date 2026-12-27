package com.authserver.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body chỉ có mã lấy từ link trong email. */
record TokenRequest(
    @NotBlank(message = "Thiếu mã") @Size(max = 128, message = "Mã dài tối đa 128 ký tự")
        String token) {

  @Override
  public String toString() {
    return "TokenRequest[]";
  }
}
