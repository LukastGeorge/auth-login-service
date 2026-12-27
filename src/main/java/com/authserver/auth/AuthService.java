package com.authserver.auth;

import com.authserver.audit.AuditEventType;
import com.authserver.audit.AuditService;
import com.authserver.common.validation.PasswordPolicy;
import com.authserver.common.web.ClientInfo;
import com.authserver.mail.MailService;
import com.authserver.user.UserService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Đăng ký tài khoản (US-01). */
@Service
public class AuthService {

  private final UserService users;
  private final EmailVerificationService emailVerification;
  private final MailService mail;
  private final PasswordEncoder passwordEncoder;
  private final TransactionTemplate transaction;
  private final AuditService audit;

  AuthService(
      UserService users,
      EmailVerificationService emailVerification,
      MailService mail,
      PasswordEncoder passwordEncoder,
      TransactionTemplate transaction,
      AuditService audit) {
    this.users = users;
    this.emailVerification = emailVerification;
    this.mail = mail;
    this.passwordEncoder = passwordEncoder;
    this.transaction = transaction;
    this.audit = audit;
  }

  /**
   * Đăng ký. Nơi gọi không biết email đã tồn tại hay chưa: cả hai trường hợp đều kết thúc bình
   * thường (Q1, NFR-02).
   */
  public void register(String email, String password, ClientInfo client) {
    PasswordPolicy.requireNotEmail(password, email, "password");
    // Băm TRƯỚC khi tra email, nên cả hai nhánh đều tốn đúng một lần bcrypt và thời gian phản hồi
    // không cho biết email có tồn tại (AC-01.5). Băm ngoài transaction để không giữ kết nối
    // database trong khoảng 0,25 giây chỉ tốn CPU.
    var passwordHash = passwordEncoder.encode(password);
    try {
      transaction.executeWithoutResult(status -> createOrWarn(email, passwordHash, client));
    } catch (DataIntegrityViolationException e) {
      // Hai request cùng email chạy đồng thời: request sau vi phạm UNIQUE, coi như email đã tồn tại
      mail.sendRegisterWarning(email);
    }
  }

  private void createOrWarn(String email, String passwordHash, ClientInfo client) {
    if (users.findByEmail(email).isPresent()) {
      mail.sendRegisterWarning(email);
      return;
    }
    var user = users.register(email, passwordHash);
    audit.record(AuditEventType.REGISTERED, user.getId(), client);
    emailVerification.sendLink(user);
  }
}
