package com.authserver.user;

/** Trạng thái tài khoản (BR-08), luôn suy ra từ dữ liệu chứ không lưu thành cột. */
public enum AccountStatus {
  UNVERIFIED,
  ACTIVE,
  TEMP_LOCKED,
  ADMIN_LOCKED
}
