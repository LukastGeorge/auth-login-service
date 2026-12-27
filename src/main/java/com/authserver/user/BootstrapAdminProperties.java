package com.authserver.user;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Tài khoản quản trị tạo lúc khởi động lần đầu (US-13); để trống thì không tạo. */
@ConfigurationProperties("app.bootstrap-admin")
record BootstrapAdminProperties(String email, String password) {

  boolean isConfigured() {
    return email != null && !email.isBlank();
  }

  @Override
  public String toString() {
    return "BootstrapAdminProperties[]";
  }
}
