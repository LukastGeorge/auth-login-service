package com.authserver.audit;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Một dòng nhật ký trả cho admin. */
record AuditLogView(
    long id,
    UUID userId,
    AuditEventType eventType,
    String ip,
    String userAgent,
    Map<String, String> details,
    Instant createdAt) {

  static AuditLogView of(AuditLog log) {
    return new AuditLogView(
        log.getId(),
        log.getUserId(),
        log.getEventType(),
        log.getIp() == null ? null : log.getIp().getHostAddress(),
        log.getUserAgent(),
        log.getDetails(),
        log.getCreatedAt());
  }
}
