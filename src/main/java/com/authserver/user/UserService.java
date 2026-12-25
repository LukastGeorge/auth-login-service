package com.authserver.user;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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
    return findForUpdate(userId).orElseThrow();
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

  /** Như {@link #getForUpdate} nhưng cho phép không tìm thấy. */
  @Transactional(propagation = Propagation.MANDATORY)
  public Optional<User> findForUpdate(UUID userId) {
    return users.findForUpdate(userId);
  }

  /** Danh sách người dùng, mới tạo nhất trước. */
  @Transactional(readOnly = true)
  public Page<User> search(UserFilter filter, int page, int size) {
    // Thêm id để thứ tự luôn cố định, không lặp hay sót người khi lật trang
    var newestFirst = Sort.by(Sort.Direction.DESC, "createdAt", "id");
    return users.findAll(
        filter.toSpecification(clock.instant()), PageRequest.of(page, size, newestFirst));
  }

  /** Quản trị viên đầu tiên: email coi như đã xác minh (AC-13.1). */
  @Transactional
  public User createAdmin(String email, String passwordHash) {
    return users.saveAndFlush(new User(email, passwordHash, Role.ADMIN, true, clock.instant()));
  }

  // Các thao tác dưới đây nhận user lấy từ findForUpdate, tức là đang giữ khoá dòng

  @Transactional(propagation = Propagation.MANDATORY)
  public void lockByAdmin(User user) {
    user.lockByAdmin(clock.instant());
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void unlock(User user) {
    user.unlockByAdmin(clock.instant());
    user.clearTemporaryLock(clock.instant());
  }

  /** Trả về false nếu người này đã có sẵn vai trò đó. */
  @Transactional(propagation = Propagation.MANDATORY)
  public boolean changeRole(User user, Role role) {
    if (user.getRole() == role) {
      return false;
    }
    user.changeRole(role, clock.instant());
    return true;
  }
}
