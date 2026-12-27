package com.authserver.user;

import java.time.Instant;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/** Điều kiện lọc danh sách người dùng (AC-14.1); trường null nghĩa là không lọc. */
public record UserFilter(String emailContains, AccountStatus status, Role role) {

  Specification<User> toSpecification(Instant now) {
    return Specification.allOf(emailSpec(), statusSpec(now), roleSpec());
  }

  private Specification<User> emailSpec() {
    if (emailContains == null || emailContains.isBlank()) {
      return Specification.unrestricted();
    }
    // Escape ký tự đại diện của LIKE: tìm "a_b" là tìm đúng dấu gạch dưới, không phải ký tự bất kỳ
    var escaped =
        emailContains
            .strip()
            .toLowerCase(Locale.ROOT)
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_");
    return (user, query, cb) -> cb.like(user.get("email"), "%" + escaped + "%", '\\');
  }

  private Specification<User> roleSpec() {
    return role == null
        ? Specification.unrestricted()
        : (user, query, cb) -> cb.equal(user.get("role"), role);
  }

  /**
   * Viết lại {@link User#status} dưới dạng điều kiện SQL, vì trạng thái không được lưu thành cột.
   */
  private Specification<User> statusSpec(Instant now) {
    if (status == null) {
      return Specification.unrestricted();
    }
    return (user, query, cb) -> {
      var adminLocked = cb.isNotNull(user.get("adminLockedAt"));
      if (status == AccountStatus.ADMIN_LOCKED) {
        return adminLocked;
      }
      var lockedUntil = user.<Instant>get("lockedUntil");
      if (status == AccountStatus.TEMP_LOCKED) {
        return cb.and(cb.not(adminLocked), cb.greaterThan(lockedUntil, now));
      }
      var notTempLocked = cb.or(cb.isNull(lockedUntil), cb.lessThanOrEqualTo(lockedUntil, now));
      return cb.and(
          cb.not(adminLocked),
          notTempLocked,
          cb.equal(user.get("emailVerified"), status == AccountStatus.ACTIVE));
    };
  }
}
