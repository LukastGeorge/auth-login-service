package com.authserver.user;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Cửa vào duy nhất của gói user cho các gói khác. Email truyền vào phải đã chuẩn hoá (BR-01). */
@Service
public class UserService {

  private final UserRepository users;
  private final LockoutProperties lockout;
  private final Clock clock;

  UserService(UserRepository users, LockoutProperties lockout, Clock clock) {
    this.users = users;
    this.lockout = lockout;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public Optional<User> findByEmail(String email) {
    return users.findByEmail(email);
  }

  /**
   * Tạo người dùng vai trò USER, chưa xác minh email.
   *
   * @throws org.springframework.dao.DataIntegrityViolationException nếu email vừa được request khác
   *     tạo
   */
  @Transactional
  public User register(String email, String passwordHash) {
    // Flush ngay để vi phạm UNIQUE(email) lộ ra ở đây, không phải lúc commit
    return users.saveAndFlush(new User(email, passwordHash, Role.USER, false, clock.instant()));
  }

  @Transactional
  public void markEmailVerified(UUID userId) {
    users.getReferenceById(userId).markEmailVerified(clock.instant());
  }

  /**
   * Đọc và khoá dòng tới hết transaction, để các thay đổi trên cùng một người xếp hàng chờ nhau.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public User getForUpdate(UUID userId) {
    return users.findForUpdate(userId).orElseThrow();
  }

  @Transactional(readOnly = true)
  public User get(UUID userId) {
    return users.findById(userId).orElseThrow();
  }

  @Transactional
  public void changePassword(UUID userId, String passwordHash) {
    users.getReferenceById(userId).changePassword(passwordHash, clock.instant());
  }

  /** Đặt mật khẩu mới qua email: chủ email đã được xác nhận nên gỡ luôn khoá tạm (AC-09.2). */
  @Transactional
  public void resetPassword(UUID userId, String passwordHash) {
    var user = users.getReferenceById(userId);
    user.changePassword(passwordHash, clock.instant());
    user.clearTemporaryLock(clock.instant());
  }

  /**
   * Ghi một lần sai mật khẩu (US-11). Nơi gọi phải lấy {@code user} từ {@link #getForUpdate}.
   *
   * @return true nếu lần sai này làm tài khoản bị khoá tạm
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public boolean recordFailedLogin(User user) {
    var now = clock.instant();
    return user.recordFailedLogin(lockout.maxFailures(), now.plus(lockout.duration()), now);
  }

  /** Đăng nhập đúng thì bộ đếm về 0 (AC-11.3). */
  @Transactional(propagation = Propagation.MANDATORY)
  public void recordSuccessfulLogin(User user) {
    user.clearTemporaryLock(clock.instant());
  }
}
