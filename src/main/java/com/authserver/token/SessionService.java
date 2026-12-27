package com.authserver.token;

import com.authserver.common.security.SecureTokens;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Xem và thu hồi phiên. Access token đã phát vẫn dùng được tới khi hết hạn, tối đa 15 phút
 * (NFR-07).
 */
@Service
public class SessionService {

  private final SessionRepository sessions;
  private final RefreshTokenRepository refreshTokens;
  private final SessionProperties properties;
  private final Clock clock;

  SessionService(
      SessionRepository sessions,
      RefreshTokenRepository refreshTokens,
      SessionProperties properties,
      Clock clock) {
    this.sessions = sessions;
    this.refreshTokens = refreshTokens;
    this.properties = properties;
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

  /** Các phiên còn dùng được, mới dùng nhất ở trước. */
  @Transactional(readOnly = true)
  List<Session> listActive(UUID userId) {
    var now = clock.instant();
    return sessions.findActive(userId, now, now.minus(properties.refreshTokenTtl()));
  }

  /**
   * Thu hồi một phiên của chính người dùng; false nếu không có phiên đó hoặc nó thuộc người khác.
   */
  @Transactional
  public boolean revokeOwn(UUID userId, UUID sessionId) {
    return sessions.revokeOwn(sessionId, userId, RevokeReason.SESSION_REVOKED, clock.instant()) > 0;
  }

  /** Thu hồi mọi phiên trừ phiên {@code keepSessionId}. */
  @Transactional
  public void revokeOthers(UUID userId, UUID keepSessionId, RevokeReason reason) {
    sessions.revokeOthers(userId, keepSessionId, reason, clock.instant());
  }
}
