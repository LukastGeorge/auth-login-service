package com.authserver.token;

import com.authserver.common.config.JwtProperties;
import com.authserver.common.security.SecureTokens;
import com.authserver.common.web.ClientInfo;
import com.authserver.user.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Mở phiên và phát token (ADR 0003, 0004). */
@Service
public class TokenService {

  private final SessionRepository sessions;
  private final RefreshTokenRepository refreshTokens;
  private final AccessTokenIssuer accessTokens;
  private final JwtProperties jwtProperties;
  private final SessionProperties properties;
  private final Clock clock;

  TokenService(
      SessionRepository sessions,
      RefreshTokenRepository refreshTokens,
      AccessTokenIssuer accessTokens,
      JwtProperties jwtProperties,
      SessionProperties properties,
      Clock clock) {
    this.sessions = sessions;
    this.refreshTokens = refreshTokens;
    this.accessTokens = accessTokens;
    this.jwtProperties = jwtProperties;
    this.properties = properties;
    this.clock = clock;
  }

  /** Mở phiên mới sau khi đăng nhập thành công. */
  @Transactional(propagation = Propagation.MANDATORY)
  public IssuedTokens openSession(User user, ClientInfo client) {
    var now = clock.instant();
    var session =
        sessions.save(new Session(user.getId(), client, now, now.plus(properties.absoluteTtl())));
    return issue(user, session, now);
  }

  private IssuedTokens issue(User user, Session session, Instant now) {
    var rawToken = SecureTokens.generate();
    // Không bao giờ vượt quá hạn tuyệt đối của phiên (BR-09)
    var expiresAt = earlier(now.plus(properties.refreshTokenTtl()), session.getExpiresAt());
    refreshTokens.save(
        new RefreshToken(session.getId(), SecureTokens.sha256(rawToken), now, expiresAt));
    return new IssuedTokens(
        accessTokens.issue(user, session.getId()),
        jwtProperties.accessTokenTtl(),
        rawToken,
        Duration.between(now, expiresAt));
  }

  private static Instant earlier(Instant a, Instant b) {
    return a.isBefore(b) ? a : b;
  }
}
