package com.authserver.user;

import com.authserver.common.security.EmailAddresses;
import com.authserver.common.validation.ValidPassword;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Tạo quản trị viên đầu tiên từ biến môi trường (US-13). Email đã tồn tại thì không làm gì, nên
 * không ghi đè mật khẩu mà admin đã đổi.
 */
@Component
class BootstrapAdmin implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(BootstrapAdmin.class);

  private final BootstrapAdminProperties properties;
  private final UserService users;
  private final PasswordEncoder passwordEncoder;

  BootstrapAdmin(
      BootstrapAdminProperties properties, UserService users, PasswordEncoder passwordEncoder) {
    this.properties = properties;
    this.users = users;
    this.passwordEncoder = passwordEncoder;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (!properties.isConfigured()) {
      return;
    }
    var email = EmailAddresses.normalize(properties.email());
    if (users.findByEmail(email).isPresent()) {
      return;
    }
    var password = properties.password();
    if (!new ValidPassword.Validator().isValid(password, null)
        || password.equalsIgnoreCase(email)) {
      throw new IllegalStateException(
          "ADMIN_PASSWORD không hợp lệ: cần 8–64 ký tự, tối đa 72 byte và không trùng email");
    }
    try {
      users.createAdmin(email, passwordEncoder.encode(password));
      log.info("Đã tạo quản trị viên đầu tiên {}", EmailAddresses.mask(email));
    } catch (DataIntegrityViolationException e) {
      log.info("Quản trị viên đầu tiên vừa được instance khác tạo");
    }
  }
}
