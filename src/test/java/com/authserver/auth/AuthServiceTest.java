package com.authserver.auth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.authserver.audit.AuditService;
import com.authserver.common.web.ClientInfo;
import com.authserver.mail.MailService;
import com.authserver.user.User;
import com.authserver.user.UserService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * AC-01.5: thời gian đăng ký không cho biết email đã tồn tại. Gần như toàn bộ thời gian là một lần
 * bcrypt, nên đếm số lần băm thay vì đo giây: đo giây trên máy CI lúc đúng lúc sai.
 */
class AuthServiceTest {

  private static final String EMAIL = "an@example.com";
  private static final String PASSWORD = "Mat-khau-1";

  private final UserService users = mock(UserService.class);
  private final PasswordEncoder encoder = mock(PasswordEncoder.class);
  private final MailService mail = mock(MailService.class);
  private final AuthService auth =
      new AuthService(
          users,
          mock(EmailVerificationService.class),
          mail,
          encoder,
          new TransactionTemplate(mock(PlatformTransactionManager.class)),
          mock(AuditService.class));

  private void register() {
    when(encoder.encode(PASSWORD)).thenReturn("hash");
    auth.register(EMAIL, PASSWORD, new ClientInfo(null, null));
  }

  @Test
  void newEmailCostsOneHash() {
    when(users.findByEmail(EMAIL)).thenReturn(Optional.empty());
    when(users.register(EMAIL, "hash")).thenReturn(mock(User.class));

    register();

    verify(encoder, times(1)).encode(any());
    verify(users).register(EMAIL, "hash");
  }

  @Test
  void existingEmailAlsoCostsOneHash() {
    when(users.findByEmail(EMAIL)).thenReturn(Optional.of(mock(User.class)));

    register();

    verify(encoder, times(1)).encode(any());
    verify(users, never()).register(anyString(), anyString());
    verify(mail).sendRegisterWarning(EMAIL);
  }
}
