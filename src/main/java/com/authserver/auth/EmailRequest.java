package com.authserver.auth;

import com.authserver.common.security.EmailAddresses;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body chỉ có email. */
record EmailRequest(
    @NotBlank(message = "Email không được để trống")
        @Email(message = "Email không đúng định dạng")
        @Size(max = 254, message = "Email dài tối đa 254 ký tự")
        String email) {

  EmailRequest {
    email = EmailAddresses.normalize(email);
  }

  @Override
  public String toString() {
    return "EmailRequest[]";
  }
}
