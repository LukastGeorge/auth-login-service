package com.authserver.token;

import com.authserver.common.security.SecureTokens;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Mã dùng một lần cho link xác minh email và đặt lại mật khẩu. */
@Service
public class OneTimeTokenService {

  private final OneTimeTokenRepository tokens;
  private final OneTimeTokenProperties properties;
  private final Clock clock;

  OneTimeTokenService(
      OneTimeTokenRepository tokens, OneTimeTokenProperties properties, Clock clock) {
    this.tokens = tokens;
    this.properties = properties;
    this.clock = clock;
  }

  /**
   * Phát mã mới. Trả về mã gốc để đặt vào link; mã gốc không được lưu ở đâu nên không lấy lại được.
   */
  // MANDATORY: mã phải được lưu cùng transaction với thay đổi của người dùng
  @Transactional(propagation = Propagation.MANDATORY)
  public String issue(UUID userId, OneTimeTokenPurpose purpose) {
    var token = SecureTokens.generate();
    var now = clock.instant();
    tokens.save(
        new OneTimeToken(
            userId, purpose, SecureTokens.sha256(token), now, now.plus(properties.ttlOf(purpose))));
    return token;
  }
}
