package com.authserver.auth;

import com.authserver.common.error.ApiException;
import com.authserver.common.error.ErrorCode;
import com.authserver.mail.MailService;
import com.authserver.token.OneTimeTokenPurpose;
import com.authserver.token.OneTimeTokenService;
import com.authserver.user.AccountStatus;
import com.authserver.user.User;
import com.authserver.user.UserService;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Xác minh email và gửi lại link (US-02). */
@Service
public class EmailVerificationService {

  private final UserService users;
  private final OneTimeTokenService oneTimeTokens;
  private final MailService mail;
  private final Clock clock;

  EmailVerificationService(
      UserService users, OneTimeTokenService oneTimeTokens, MailService mail, Clock clock) {
    this.users = users;
    this.oneTimeTokens = oneTimeTokens;
    this.mail = mail;
    this.clock = clock;
  }

  /** Gửi link mới; mọi link cũ của người này hết hiệu lực. */
  @Transactional(propagation = Propagation.MANDATORY)
  void sendLink(User user) {
    var token = oneTimeTokens.reissue(user.getId(), OneTimeTokenPurpose.VERIFY_EMAIL);
    mail.sendEmailVerification(user.getEmail(), token);
  }

  /** Dùng mã trong link để xác minh email. */
  @Transactional
  public void verify(String token) {
    var userId =
        oneTimeTokens
            .consume(token, OneTimeTokenPurpose.VERIFY_EMAIL)
            .orElseThrow(() -> new ApiException(ErrorCode.INVALID_OR_EXPIRED_TOKEN));
    users.markEmailVerified(userId);
  }

  /** Gửi lại link. Không báo cho nơi gọi biết email có tồn tại hay không (AC-02.3). */
  @Transactional
  public void resend(String email) {
    users
        .findByEmail(email)
        .filter(user -> user.status(clock.instant()) == AccountStatus.UNVERIFIED)
        .ifPresent(this::sendLink);
  }
}
