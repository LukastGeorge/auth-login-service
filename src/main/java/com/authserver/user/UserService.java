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
  private final Clock clock;

  UserService(UserRepository users, Clock clock) {
    this.users = users;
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
}
