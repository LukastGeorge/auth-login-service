package com.authserver.auth;

import com.authserver.common.security.SecureTokens;
import com.authserver.common.web.ClientInfo;
import com.authserver.mail.MailService;
import com.authserver.token.TokenService;
import com.authserver.user.User;
import com.authserver.user.UserService;
import java.time.Clock;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Đăng nhập bằng email và mật khẩu (US-03) và khoá tạm khi đoán sai nhiều lần (US-11). */
@Service
class LoginService {

  private final UserService users;
  private final TokenService tokens;
  private final MailService mail;
  private final PasswordEncoder passwordEncoder;
  private final TransactionTemplate transaction;
  private final Clock clock;

  /** Bản băm của một chuỗi ngẫu nhiên, để email không tồn tại cũng tốn một lần bcrypt. */
  private final String dummyHash;

  LoginService(
      UserService users,
      TokenService tokens,
      MailService mail,
      PasswordEncoder passwordEncoder,
      TransactionTemplate transaction,
      Clock clock) {
    this.users = users;
    this.tokens = tokens;
    this.mail = mail;
    this.passwordEncoder = passwordEncoder;
    this.transaction = transaction;
    this.clock = clock;
    this.dummyHash = passwordEncoder.encode(SecureTokens.generate());
  }

  LoginResult login(String email, String password, ClientInfo client) {
    var found = users.findByEmail(email);
    if (found.isEmpty()) {
      // Vẫn chạy bcrypt: nếu trả lời ngay thì thời gian phản hồi cho biết email không tồn tại
      // (AC-03.2)
      passwordEncoder.matches(password, dummyHash);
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
      recordFailure(user);
      return new LoginResult.InvalidCredentials();
    }
    if (!user.getPasswordHash().equals(checkedHash)) {
      return new LoginResult.InvalidCredentials();
    }
    return switch (user.status(clock.instant())) {
      // Chỉ người biết đúng mật khẩu mới thấy tài khoản bị khoá, nên không dò được email (TQ1)
      case ADMIN_LOCKED -> new LoginResult.Locked(null);
      case TEMP_LOCKED -> new LoginResult.Locked(user.getLockedUntil());
      case ACTIVE, UNVERIFIED -> {
        users.recordSuccessfulLogin(user);
        yield new LoginResult.Success(tokens.openSession(user, client));
      }
    };
  }

  private void recordFailure(User user) {
    // Đang khoá thì không đếm: nếu đếm, kẻ tấn công kéo dài được thời gian khoá mãi mãi (AC-03.4)
    if (!user.isLocked(clock.instant()) && users.recordFailedLogin(user)) {
      mail.sendAccountLocked(user.getEmail(), user.getLockedUntil());
    }
  }
}
