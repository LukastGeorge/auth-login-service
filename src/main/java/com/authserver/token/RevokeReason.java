package com.authserver.token;

/** Vì sao một phiên bị thu hồi. */
public enum RevokeReason {
  LOGOUT,
  LOGOUT_ALL,
  SESSION_REVOKED,
  PASSWORD_CHANGED,
  PASSWORD_RESET,
  ADMIN_LOCKED,
  ROLE_CHANGED,
  REUSE_DETECTED
}
