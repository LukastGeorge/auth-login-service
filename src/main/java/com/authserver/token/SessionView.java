package com.authserver.token;

import java.net.InetAddress;
import java.time.Instant;
import java.util.UUID;

/**
 * Một phiên trong danh sách thiết bị (US-07).
 *
 * @param current phiên đang gọi API này
 */
record SessionView(
    UUID id, String userAgent, String ip, Instant createdAt, Instant lastUsedAt, boolean current) {

  static SessionView of(Session session, UUID currentSessionId) {
    InetAddress ip = session.getIp();
    return new SessionView(
        session.getId(),
        session.getUserAgent(),
        ip == null ? null : ip.getHostAddress(),
        session.getCreatedAt(),
        session.getLastUsedAt(),
        session.getId().equals(currentSessionId));
  }
}
