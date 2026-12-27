package com.authserver.auth;

import com.authserver.common.security.EmailAddresses;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/**
 * Dữ liệu đăng nhập. Mật khẩu chỉ kiểm rỗng và quá dài: báo lỗi theo quy tắc BR-02 ở đây sẽ mách
 * cho kẻ dò mật khẩu biết quy tắc, còn chuỗi rất dài thì làm tốn CPU.
 */
record LoginRequest(
    @NotBlank(message = "Email không được để trống")
        @Email(message = "Email không đúng định dạng")
        @Size(max = 254, message = "Email dài tối đa 254 ký tự")
        String email,
    @NotEmpty(message = "Mật khẩu không được để trống")
        @Size(max = 128, message = "Mật khẩu dài tối đa 128 ký tự")
        String password) {

  LoginRequest {
    email = EmailAddresses.normalize(email);
  }

  @Override
  public String toString() {
    return "LoginRequest[]";
  }
}
