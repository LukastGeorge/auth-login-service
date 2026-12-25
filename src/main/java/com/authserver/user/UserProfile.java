package com.authserver.user;

import java.time.Instant;
import java.util.UUID;

/** Thông tin tài khoản trả cho chính chủ (US-08). */
record UserProfile(UUID id, String email, Role role, boolean emailVerified, Instant createdAt) {

  static UserProfile of(User user) {
    return new UserProfile(
        user.getId(), user.getEmail(), user.getRole(), user.isEmailVerified(), user.getCreatedAt());
  }
}
