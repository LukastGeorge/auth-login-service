package com.authserver.auth;

import com.authserver.common.security.EmailAddresses;
import com.authserver.common.validation.ValidPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dữ liệu đăng ký. Không có trường vai trò: gửi kèm {@code role} sẽ bị từ chối như trường lạ. */
record RegisterRequest(
    @NotBlank(message = "Email không được để trống")
        @Email(message = "Email không đúng định dạng")
        @Size(max = 254, message = "Email dài tối đa 254 ký tự")
        String email,
    @ValidPassword String password) {

  RegisterRequest {
    email = EmailAddresses.normalize(email);
  }

  /** record mặc định in mọi trường; che mật khẩu để không lọt vào log (AC-01.4). */
  @Override
  public String toString() {
    return "RegisterRequest[]";
  }
}
