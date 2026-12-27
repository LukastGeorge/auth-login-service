package com.authserver.token;

import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Xoá phiên, refresh token và link đã hết hạn từ lâu (NFR-18).
 *
 * <p>Nhiều instance cùng chạy tác vụ này cũng không sao: câu DELETE chạy lại chỉ là không còn gì để
 * xoá.
 */
@Service
public class TokenCleanupService {

  private static final Logger log = LoggerFactory.getLogger(TokenCleanupService.class);

  private final SessionRepository sessions;
  private final RefreshTokenRepository refreshTokens;
  private final OneTimeTokenRepository oneTimeTokens;
  private final TokenCleanupProperties properties;
  private final Clock clock;

  TokenCleanupService(
      SessionRepository sessions,
      RefreshTokenRepository refreshTokens,
      OneTimeTokenRepository oneTimeTokens,
      TokenCleanupProperties properties,
      Clock clock) {
    this.sessions = sessions;
    this.refreshTokens = refreshTokens;
    this.oneTimeTokens = oneTimeTokens;
    this.properties = properties;
    this.clock = clock;
  }

  @Scheduled(cron = "${app.cleanup.cron}", zone = "UTC")
  @Transactional
  public void deleteExpired() {
    var cutoff = clock.instant().minus(properties.retention());
    int sessionCount = sessions.deleteEndedBefore(cutoff); // refresh token bị xoá theo (CASCADE)
    int refreshCount = refreshTokens.deleteExpiredBefore(cutoff);
    int linkCount = oneTimeTokens.deleteExpiredBefore(cutoff);
    log.info(
        "Đã dọn {} phiên, {} refresh token, {} link hết hạn",
        sessionCount,
        refreshCount,
        linkCount);
  }
}
