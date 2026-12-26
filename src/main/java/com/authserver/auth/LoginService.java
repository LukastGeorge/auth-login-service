package com.authserver.auth;

import com.authserver.audit.AuditEventType;
import com.authserver.audit.AuditService;
import com.authserver.common.security.EmailAddresses;
import com.authserver.common.security.SecureTokens;
import com.authserver.common.web.ClientInfo;
import com.authserver.mail.MailService;
import com.authserver.token.TokenService;
import com.authserver.user.AccountStatus;
import com.authserver.user.User;
import com.authserver.user.UserService;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Đăng nhập bằng email và mật khẩu (US-03) và khoá tạm khi đoán sai nhiều lần (US-11). */
@Service
class LoginService {

  private static final String WRONG_PASSWORD = "WRONG_PASSWORD";

  private final UserService users;
  private final TokenService tokens;
  private final MailService mail;
  private final PasswordEncoder passwordEncoder;
  private final TransactionTemplate transaction;
  private final AuditService audit;
  private final Clock clock;

  /** Bản băm của một chuỗi ngẫu nhiên, để email không tồn tại cũng tốn một lần bcrypt. */
  private final String dummyHash;

  LoginService(
      UserService users,
      TokenService tokens,
      MailService mail,
      PasswordEncoder passwordEncoder,
      TransactionTemplate transaction,
      AuditService audit,
      Clock clock) {
    this.users = users;
    this.tokens = tokens;
    this.mail = mail;
    this.passwordEncoder = passwordEncoder;
    this.transaction = transaction;
    this.audit = audit;
    this.clock = clock;
    this.dummyHash = passwordEncoder.encode(SecureTokens.generate());
  }

  LoginResult login(String email, String password, ClientInfo client) {
    var found = users.findByEmail(email);
    if (found.isEmpty()) {
      // Vẫn chạy bcrypt: nếu trả lời ngay thì thời gian phản hồi cho biết email không tồn tại
      // (AC-03.2)
      passwordEncoder.matches(password, dummyHash);
      // Chỉ ghi email đã che: người dùng hay gõ nhầm, và nhật ký không phải nơi giữ dữ liệu cá nhân
      var details = Map.of("reason", "UNKNOWN_EMAIL", "email", EmailAddresses.mask(email));
      transaction.executeWithoutResult(
          status -> audit.record(AuditEventType.LOGIN_FAILED, null, client, details));
      return new LoginResult.InvalidCredentials();
    }
    // So mật khẩu ngoài transaction, để không giữ kết nối database trong lúc bcrypt tốn CPU
    var user = found.get();
    var checkedHash = user.getPasswordHash();
    var matches = passwordEncoder.matches(password, checkedHash);
    return transaction.execute(status -> complete(user.getId(), checkedHash, matches, client));
  }

  private LoginResult complete(
      UUID userId, String checkedHash, boolean matches, ClientInfo client) {
    // Khoá dòng rồi đọc lại: trong lúc bcrypt chạy, mật khẩu có thể vừa được đặt lại. Không kiểm
    // lại thì
    // người biết mật khẩu cũ vẫn mở được phiên mới ngay sau khi chủ tài khoản đã thu hồi mọi phiên.
    var user = users.getForUpdate(userId);
    if (!matches) {
      recordFailure(user, client);
      return new LoginResult.InvalidCredentials();
    }
    if (!user.getPasswordHash().equals(checkedHash)) {
      loginFailed(user, client, WRONG_PASSWORD);
      return new LoginResult.InvalidCredentials();
    }
    var accountStatus = user.status(clock.instant());
    return switch (accountStatus) {
      // Chỉ người biết đúng mật khẩu mới thấy tài khoản bị khoá, nên không dò được email (TQ1)
      case ADMIN_LOCKED, TEMP_LOCKED -> {
        loginFailed(user, client, accountStatus.name());
        yield new LoginResult.Locked(
            accountStatus == AccountStatus.TEMP_LOCKED ? user.getLockedUntil() : null);
      }
      case ACTIVE, UNVERIFIED -> {
        users.recordSuccessfulLogin(user);
        var issued = tokens.openSession(user, client);
        audit.record(AuditEventType.LOGIN_SUCCEEDED, user.getId(), client);
        yield new LoginResult.Success(issued);
      }
    };
  }

  private void recordFailure(User user, ClientInfo client) {
    loginFailed(user, client, WRONG_PASSWORD);
    // Đang khoá thì không đếm: nếu đếm, kẻ tấn công kéo dài được thời gian khoá mãi mãi (AC-03.4)
    if (!user.isLocked(clock.instant()) && users.recordFailedLogin(user)) {
      audit.record(AuditEventType.ACCOUNT_TEMP_LOCKED, user.getId(), client);
      mail.sendAccountLocked(user.getEmail(), user.getLockedUntil());
    }
  }

  private void loginFailed(User user, ClientInfo client, String reason) {
    audit.record(AuditEventType.LOGIN_FAILED, user.getId(), client, Map.of("reason", reason));
  }
}
