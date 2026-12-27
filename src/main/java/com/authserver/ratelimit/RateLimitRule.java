package com.authserver.ratelimit;

/** Các luật giới hạn tần suất (BR-06); con số nằm trong {@code app.rate-limit.rules}. */
public enum RateLimitRule {
  LOGIN_IP,
  REGISTER_IP,
  FORGOT_PASSWORD_IP,
  FORGOT_PASSWORD_EMAIL,
  RESEND_VERIFICATION_IP,
  RESEND_VERIFICATION_EMAIL
}
