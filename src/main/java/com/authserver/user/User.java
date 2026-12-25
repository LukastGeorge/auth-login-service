package com.authserver.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.UuidGenerator;

/**
 * Người dùng. Không bao giờ trả thẳng ra API (ADR 0006): API dùng DTO riêng, không có passwordHash.
 *
 * <p>{@code @DynamicUpdate}: UPDATE chỉ ghi cột đã đổi. Mặc định Hibernate ghi lại mọi cột, nên hai
 * request cùng lúc có thể ghi đè dữ liệu cũ lên nhau (ví dụ mất lượt đếm sai mật khẩu).
 */
@Entity
@Table(name = "users")
@DynamicUpdate
public class User {

  @Id
  @GeneratedValue
  @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
  private UUID id;

  @Column(nullable = false, updatable = false, length = 254)
  private String email;

  @Column(nullable = false, length = 60)
  private String passwordHash;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private Role role;

  private boolean emailVerified;
  private int failedLoginCount;
  private Instant lockedUntil;
  private Instant adminLockedAt;

  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  @Column(nullable = false)
  private Instant updatedAt;

  protected User() {
    // JPA cần constructor rỗng
  }

  User(String email, String passwordHash, Role role, boolean emailVerified, Instant now) {
    this.email = email;
    this.passwordHash = passwordHash;
    this.role = role;
    this.emailVerified = emailVerified;
    this.createdAt = now;
    this.updatedAt = now;
  }

  /** Trạng thái tại một thời điểm; thứ tự ưu tiên theo BR-08. */
  public AccountStatus status(Instant now) {
    if (adminLockedAt != null) {
      return AccountStatus.ADMIN_LOCKED;
    }
    if (lockedUntil != null && now.isBefore(lockedUntil)) {
      return AccountStatus.TEMP_LOCKED;
    }
    return emailVerified ? AccountStatus.ACTIVE : AccountStatus.UNVERIFIED;
  }

  /** Đang bị khoá, dù là khoá tạm hay do admin. */
  public boolean isLocked(Instant now) {
    var status = status(now);
    return status == AccountStatus.TEMP_LOCKED || status == AccountStatus.ADMIN_LOCKED;
  }

  void lockByAdmin(Instant now) {
    if (adminLockedAt == null) {
      this.adminLockedAt = now;
      this.updatedAt = now;
    }
  }

  void unlockByAdmin(Instant now) {
    if (adminLockedAt != null) {
      this.adminLockedAt = null;
      this.updatedAt = now;
    }
  }

  void changeRole(Role role, Instant now) {
    this.role = role;
    this.updatedAt = now;
  }

  void markEmailVerified(Instant now) {
    this.emailVerified = true;
    this.updatedAt = now;
  }

  void changePassword(String passwordHash, Instant now) {
    this.passwordHash = passwordHash;
    this.updatedAt = now;
  }

  /**
   * Ghi một lần sai mật khẩu; đủ số lần thì khoá tạm và đếm lại từ 0, để hết khoá người dùng có lại
   * đủ lượt thử. Chỉ gọi khi đang giữ khoá dòng, nếu không các request đồng thời sẽ đếm thiếu.
   *
   * @return true nếu lần sai này làm tài khoản bị khoá
   */
  boolean recordFailedLogin(int maxFailures, Instant lockUntil, Instant now) {
    this.updatedAt = now;
    this.failedLoginCount++;
    if (failedLoginCount < maxFailures) {
      return false;
    }
    this.failedLoginCount = 0;
    this.lockedUntil = lockUntil;
    return true;
  }

  /** Gỡ khoá tạm và đếm lại từ đầu; không đụng tới khoá của admin. */
  void clearTemporaryLock(Instant now) {
    if (failedLoginCount == 0 && lockedUntil == null) {
      return; // đăng nhập bình thường: không tốn một câu UPDATE
    }
    this.failedLoginCount = 0;
    this.lockedUntil = null;
    this.updatedAt = now;
  }

  public UUID getId() {
    return id;
  }

  public String getEmail() {
    return email;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public Role getRole() {
    return role;
  }

  public Instant getLockedUntil() {
    return lockedUntil;
  }

  public boolean isEmailVerified() {
    return emailVerified;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
