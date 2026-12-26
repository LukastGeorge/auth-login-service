package com.authserver.password;

import com.authserver.audit.AuditEventType;
import com.authserver.audit.AuditService;
import com.authserver.common.error.ApiException;
import com.authserver.common.error.ErrorCode;
import com.authserver.common.security.CurrentUser;
import com.authserver.common.validation.PasswordPolicy;
import com.authserver.common.web.ClientInfo;
import com.authserver.mail.MailService;
import com.authserver.token.OneTimeTokenPurpose;
import com.authserver.token.OneTimeTokenService;
import com.authserver.token.RevokeReason;
import com.authserver.token.SessionService;
import com.authserver.user.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Quên, đặt lại và đổi mật khẩu (US-09, US-10). */
@Service
public class PasswordService {

  private static final String NEW_PASSWORD = "newPassword";

  private final UserService users;
  private final OneTimeTokenService oneTimeTokens;
  private final SessionService sessions;
  private final MailService mail;
  private final PasswordEncoder passwordEncoder;
  private final TransactionTemplate transaction;
  private final AuditService audit;

  PasswordService(
      UserService users,
      OneTimeTokenService oneTimeTokens,
      SessionService sessions,
      MailService mail,
      PasswordEncoder passwordEncoder,
      TransactionTemplate transaction,
      AuditService audit) {
    this.users = users;
    this.oneTimeTokens = oneTimeTokens;
    this.sessions = sessions;
    this.mail = mail;
    this.passwordEncoder = passwordEncoder;
    this.transaction = transaction;
    this.audit = audit;
  }

  /** Gửi link đặt lại nếu email tồn tại. Nơi gọi không biết được email có tồn tại hay không. */
  @Transactional
  public void requestReset(String email) {
    users
        .findByEmail(email)
        .ifPresent(user -> {
          var token = oneTimeTokens.reissue(user.getId(), OneTimeTokenPurpose.RESET_PASSWORD);
          mail.sendPasswordReset(email, token);
        });
  }

  /**
   * Đặt mật khẩu mới bằng mã trong link. Lỗi giữa chừng thì cả transaction bị huỷ, mã vẫn dùng lại
   * được.
   *
   * <p>Khác với đăng nhập, ở đây bcrypt chạy trong transaction, sau khi mã đã được xác nhận. Nếu
   * băm trước thì ai gửi mã bừa cũng làm server tốn CPU.
   */
  @Transactional
  public void reset(String token, String newPassword, ClientInfo client) {
    var userId =
        oneTimeTokens
            .consume(token, OneTimeTokenPurpose.RESET_PASSWORD)
            .orElseThrow(() -> new ApiException(ErrorCode.INVALID_OR_EXPIRED_TOKEN));
    var email = users.getForUpdate(userId).getEmail();
    PasswordPolicy.requireNotEmail(newPassword, email, NEW_PASSWORD);
    users.resetPassword(userId, passwordEncoder.encode(newPassword));
    // Kẻ đã chiếm được phiên nào cũng bị đẩy ra
    sessions.revokeAll(userId, RevokeReason.PASSWORD_RESET);
    audit.record(AuditEventType.PASSWORD_RESET, userId, client);
    mail.sendPasswordChanged(email);
  }

  /** Đổi mật khẩu khi đang đăng nhập; giữ phiên hiện tại, thu hồi các phiên khác (AC-10.1). */
  public void change(
      CurrentUser current, String currentPassword, String newPassword, ClientInfo client) {
    var user = users.get(current.id());
    var checkedHash = user.getPasswordHash();
    if (!passwordEncoder.matches(currentPassword, checkedHash)) {
      throw new ApiException(ErrorCode.WRONG_PASSWORD);
    }
    PasswordPolicy.requireNotEmail(newPassword, user.getEmail(), NEW_PASSWORD);
    var newHash = passwordEncoder.encode(newPassword);
    transaction.executeWithoutResult(status -> {
      // Mật khẩu vừa bị request khác đổi trong lúc bcrypt chạy: mật khẩu đã kiểm không còn đúng
      if (!users.getForUpdate(current.id()).getPasswordHash().equals(checkedHash)) {
        throw new ApiException(ErrorCode.WRONG_PASSWORD);
      }
      users.changePassword(current.id(), newHash);
      sessions.revokeOthers(current.id(), current.sessionId(), RevokeReason.PASSWORD_CHANGED);
      audit.record(AuditEventType.PASSWORD_CHANGED, current.id(), client);
      mail.sendPasswordChanged(user.getEmail());
    });
  }
}
