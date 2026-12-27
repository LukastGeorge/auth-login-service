package com.authserver.token;

import com.authserver.audit.AuditEventType;
import com.authserver.audit.AuditService;
import com.authserver.common.config.JwtProperties;
import com.authserver.common.security.SecureTokens;
import com.authserver.common.web.ClientInfo;
import com.authserver.user.User;
import com.authserver.user.UserService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Mở phiên, phát token và xoay vòng refresh token (ADR 0003, 0004). */
@Service
public class TokenService {

  private static final Logger log = LoggerFactory.getLogger(TokenService.class);

  private final SessionRepository sessions;
  private final RefreshTokenRepository refreshTokens;
  private final AccessTokenIssuer accessTokens;
  private final UserService users;
  private final JwtProperties jwtProperties;
  private final SessionProperties properties;
  private final AuditService audit;
  private final Clock clock;

  TokenService(
      SessionRepository sessions,
      RefreshTokenRepository refreshTokens,
      AccessTokenIssuer accessTokens,
      UserService users,
      JwtProperties jwtProperties,
      SessionProperties properties,
      AuditService audit,
      Clock clock) {
    this.sessions = sessions;
    this.refreshTokens = refreshTokens;
    this.accessTokens = accessTokens;
    this.users = users;
    this.jwtProperties = jwtProperties;
    this.properties = properties;
    this.audit = audit;
    this.clock = clock;
  }

  /** Mở phiên mới sau khi đăng nhập thành công. */
  @Transactional(propagation = Propagation.MANDATORY)
  public IssuedTokens openSession(User user, ClientInfo client) {
    var now = clock.instant();
    var session =
        sessions.save(new Session(user.getId(), client, now, now.plus(properties.absoluteTtl())));
    return issue(user, session, SecureTokens.generate(), now).tokens();
  }

  /**
   * Đổi refresh token lấy cặp mới (US-04). Rỗng nghĩa là phải đăng nhập lại.
   *
   * <p>Trả về rỗng thay vì ném exception, để việc thu hồi phiên khi phát hiện dùng lại được commit
   * (cùng lý do với đăng nhập sai, thiết kế mục 4.2).
   */
  @Transactional
  public Optional<IssuedTokens> refresh(String rawToken, ClientInfo client) {
    var now = clock.instant();
    var found = refreshTokens.findForUpdate(SecureTokens.sha256(rawToken));
    if (found.isEmpty() || found.get().isExpired(now)) {
      return Optional.empty();
    }
    var token = found.get();
    var session = sessions.findForUpdate(token.getSessionId()).orElseThrow();
    if (session.isRevoked() || session.isExpired(now)) {
      return Optional.empty();
    }
    if (token.isUsed()) {
      // Token đã đổi rồi mà còn được gửi lại: có hai người cùng giữ nó, một trong hai là kẻ gian.
      // Không
      // biết ai thật nên thu hồi cả phiên; chủ thật chỉ phải đăng nhập lại (US-05).
      session.revoke(now, RevokeReason.REUSE_DETECTED);
      audit.record(
          AuditEventType.REFRESH_TOKEN_REUSE,
          session.getUserId(),
          client,
          Map.of("sessionId", session.getId().toString()));
      log.warn("Refresh token bị dùng lại, đã thu hồi phiên {}", session.getId());
      return Optional.empty();
    }
    var user = users.get(session.getUserId());
    if (user.isLocked(now)) {
      return Optional.empty();
    }
    var issued = issue(user, session, SecureTokens.generate(), now);
    token.markUsed(now, issued.refreshTokenId());
    session.markUsed(now);
    return Optional.of(issued.tokens());
  }

  private record Issued(IssuedTokens tokens, UUID refreshTokenId) {}

  private Issued issue(User user, Session session, String rawToken, Instant now) {
    // Không bao giờ vượt quá hạn tuyệt đối của phiên (BR-09)
    var expiresAt = earlier(now.plus(properties.refreshTokenTtl()), session.getExpiresAt());
    // Flush ngay: token cũ sắp trỏ khoá ngoại replaced_by_id tới dòng này
    var refreshToken =
        refreshTokens.saveAndFlush(
            new RefreshToken(session.getId(), SecureTokens.sha256(rawToken), now, expiresAt));
    var tokens =
        new IssuedTokens(
            accessTokens.issue(user, session.getId()),
            jwtProperties.accessTokenTtl(),
            rawToken,
            Duration.between(now, expiresAt));
    return new Issued(tokens, refreshToken.getId());
  }

  private static Instant earlier(Instant a, Instant b) {
    return a.isBefore(b) ? a : b;
  }
}
