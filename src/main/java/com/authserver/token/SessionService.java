package com.authserver.token;

import com.authserver.common.security.SecureTokens;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Thu hồi phiên. Access token đã phát vẫn dùng được tới khi hết hạn, tối đa 15 phút (NFR-07). */
@Service
public class SessionService {

  private final SessionRepository sessions;
  private final RefreshTokenRepository refreshTokens;
  private final Clock clock;

  SessionService(SessionRepository sessions, RefreshTokenRepository refreshTokens, Clock clock) {
    this.sessions = sessions;
    this.refreshTokens = refreshTokens;
    this.clock = clock;
  }

  /** Đăng xuất phiên của refresh token này. Token lạ thì không làm gì. */
  @Transactional
  public void logout(String refreshToken) {
    refreshTokens
        .findByTokenHash(SecureTokens.sha256(refreshToken))
        .ifPresent(
            token -> sessions.revoke(token.getSessionId(), RevokeReason.LOGOUT, clock.instant()));
  }

  /** Thu hồi mọi phiên của một người. */
  @Transactional
  public void revokeAll(UUID userId, RevokeReason reason) {
    sessions.revokeAll(userId, reason, clock.instant());
  }
}
