package com.authserver.audit;

/** Các sự kiện bảo mật được ghi lại (AC-17.1); khớp với CHECK trong V4 và openapi.yaml. */
public enum AuditEventType {
  REGISTERED,
  EMAIL_VERIFIED,
  LOGIN_SUCCEEDED,
  LOGIN_FAILED,
  ACCOUNT_TEMP_LOCKED,
  ACCOUNT_ADMIN_LOCKED,
  ACCOUNT_UNLOCKED,
  PASSWORD_RESET,
  PASSWORD_CHANGED,
  REFRESH_TOKEN_REUSE,
  ROLE_CHANGED
}
