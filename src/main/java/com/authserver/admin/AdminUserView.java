package com.authserver.admin;

import com.authserver.user.AccountStatus;
import com.authserver.user.Role;
import com.authserver.user.User;
import java.time.Instant;
import java.util.UUID;

/** Người dùng trong mắt quản trị viên; không có gì liên quan tới mật khẩu hay token. */
record AdminUserView(
    UUID id,
    String email,
    Role role,
    AccountStatus status,
    boolean emailVerified,
    Instant lockedUntil,
    Instant createdAt) {

  static AdminUserView of(User user, Instant now) {
    var status = user.status(now);
    return new AdminUserView(
        user.getId(),
        user.getEmail(),
        user.getRole(),
        status,
        user.isEmailVerified(),
        status == AccountStatus.TEMP_LOCKED ? user.getLockedUntil() : null,
        user.getCreatedAt());
  }
}
