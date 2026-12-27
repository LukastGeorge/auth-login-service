package com.authserver.admin;

import com.authserver.common.error.ApiException;
import com.authserver.common.error.ErrorCode;
import com.authserver.common.web.PageResponse;
import com.authserver.token.RevokeReason;
import com.authserver.token.SessionService;
import com.authserver.user.AccountStatus;
import com.authserver.user.Role;
import com.authserver.user.User;
import com.authserver.user.UserFilter;
import com.authserver.user.UserService;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Quản trị người dùng (US-14 → US-16). */
@Service
public class AdminService {

  private final UserService users;
  private final SessionService sessions;
  private final Clock clock;

  AdminService(UserService users, SessionService sessions, Clock clock) {
    this.users = users;
    this.sessions = sessions;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  PageResponse<AdminUserView> list(UserFilter filter, int page, int size) {
    var now = clock.instant();
    return PageResponse.of(users.search(filter, page, size), user -> AdminUserView.of(user, now));
  }

  /** Khoá tài khoản và đẩy người đó ra khỏi mọi thiết bị (US-15). */
  @Transactional
  public void lock(UUID adminId, UUID userId) {
    if (adminId.equals(userId)) {
      throw new ApiException(ErrorCode.SELF_MODIFICATION);
    }
    users.lockByAdmin(loadTarget(adminId, userId));
    sessions.revokeAll(userId, RevokeReason.ADMIN_LOCKED);
  }

  /** Gỡ cả khoá của admin lẫn khoá tạm (US-15). */
  @Transactional
  public void unlock(UUID adminId, UUID userId) {
    users.unlock(loadTarget(adminId, userId));
  }

  /** Đổi vai trò; phiên cũ bị thu hồi để token mới mang vai trò mới (US-16). */
  @Transactional
  public void changeRole(UUID adminId, UUID userId, Role role) {
    if (adminId.equals(userId) && role != Role.ADMIN) {
      throw new ApiException(ErrorCode.SELF_MODIFICATION);
    }
    if (users.changeRole(loadTarget(adminId, userId), role)) {
      sessions.revokeAll(userId, RevokeReason.ROLE_CHANGED);
    }
  }

  /**
   * Khoá dòng của cả admin lẫn người bị thao tác, và kiểm lại quyền admin trong database.
   *
   * <p>Access token của một admin vừa bị hạ quyền vẫn ghi ADMIN thêm tối đa 15 phút. Nếu chỉ tin
   * token, hai admin hạ quyền lẫn nhau cùng lúc thì hệ thống không còn admin nào (AC-16.2). Khoá
   * theo thứ tự id để hai thao tác ngược chiều không chờ nhau mãi (deadlock).
   */
  private User loadTarget(UUID adminId, UUID userId) {
    Optional<User> admin;
    Optional<User> target;
    if (adminId.compareTo(userId) <= 0) {
      admin = users.findForUpdate(adminId);
      target = users.findForUpdate(userId);
    } else {
      target = users.findForUpdate(userId);
      admin = users.findForUpdate(adminId);
    }
    admin
        .filter(user -> user.getRole() == Role.ADMIN)
        .filter(user -> user.status(clock.instant()) != AccountStatus.ADMIN_LOCKED)
        .orElseThrow(() -> new ApiException(ErrorCode.FORBIDDEN));
    return target.orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
  }
}
