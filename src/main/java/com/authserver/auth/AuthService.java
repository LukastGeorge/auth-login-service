package com.authserver.auth;

import com.authserver.common.error.ApiException;
import com.authserver.mail.MailService;
import com.authserver.token.OneTimeTokenPurpose;
import com.authserver.token.OneTimeTokenService;
import com.authserver.user.UserService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Đăng ký tài khoản (US-01). */
@Service
public class AuthService {

  private final UserService users;
  private final OneTimeTokenService oneTimeTokens;
  private final MailService mail;
  private final PasswordEncoder passwordEncoder;
  private final TransactionTemplate transaction;

  AuthService(
      UserService users,
      OneTimeTokenService oneTimeTokens,
      MailService mail,
      PasswordEncoder passwordEncoder,
      TransactionTemplate transaction) {
    this.users = users;
    this.oneTimeTokens = oneTimeTokens;
    this.mail = mail;
    this.passwordEncoder = passwordEncoder;
    this.transaction = transaction;
  }

  /**
   * Đăng ký. Nơi gọi không biết email đã tồn tại hay chưa: cả hai trường hợp đều kết thúc bình
   * thường (Q1, NFR-02).
   */
  public void register(String email, String password) {
    if (password.equalsIgnoreCase(email)) {
      throw ApiException.invalidField("password", "Mật khẩu không được trùng email");
    }
    // Băm TRƯỚC khi tra email, nên cả hai nhánh đều tốn đúng một lần bcrypt và thời gian phản hồi
    // không cho biết email có tồn tại (AC-01.5). Băm ngoài transaction để không giữ kết nối
    // database trong khoảng 0,25 giây chỉ tốn CPU.
    var passwordHash = passwordEncoder.encode(password);
    try {
      transaction.executeWithoutResult(status -> createOrWarn(email, passwordHash));
    } catch (DataIntegrityViolationException e) {
      // Hai request cùng email chạy đồng thời: request sau vi phạm UNIQUE, coi như email đã tồn tại
      mail.sendRegisterWarning(email);
    }
  }

  private void createOrWarn(String email, String passwordHash) {
    if (users.findByEmail(email).isPresent()) {
      mail.sendRegisterWarning(email);
      return;
    }
    var user = users.register(email, passwordHash);
    var token = oneTimeTokens.issue(user.getId(), OneTimeTokenPurpose.VERIFY_EMAIL);
    mail.sendEmailVerification(email, token);
  }
}
