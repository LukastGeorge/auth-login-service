package com.authserver.token;

import com.authserver.common.security.SecureTokens;
import java.time.Clock;
import java.util.Optional;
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
   * Phát mã mới và vô hiệu mọi mã cũ cùng mục đích, nên mỗi lúc chỉ có một link dùng được. Trả về
   * mã gốc để đặt vào link; mã gốc không được lưu ở đâu nên không lấy lại được.
   */
  // MANDATORY: mã phải được lưu cùng transaction với thay đổi của người dùng
  @Transactional(propagation = Propagation.MANDATORY)
  public String reissue(UUID userId, OneTimeTokenPurpose purpose) {
    var token = SecureTokens.generate();
    var now = clock.instant();
    tokens.invalidateAll(userId, purpose, now);
    tokens.save(
        new OneTimeToken(
            userId, purpose, SecureTokens.sha256(token), now, now.plus(properties.ttlOf(purpose))));
    return token;
  }

  /**
   * Dùng một mã. Trả về id người dùng, hoặc rỗng nếu mã sai, hết hạn, đã dùng, hay thuộc mục đích
   * khác. Nếu transaction của nơi gọi bị huỷ thì mã vẫn còn dùng được.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public Optional<UUID> consume(String token, OneTimeTokenPurpose purpose) {
    var now = clock.instant();
    return tokens
        .findByTokenHashAndPurpose(SecureTokens.sha256(token), purpose)
        .filter(found -> found.isUsable(now))
        .map(found -> {
          found.markUsed(now);
          return found.getUserId();
        });
  }
}
