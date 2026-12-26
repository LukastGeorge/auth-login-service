package com.authserver.audit;

import com.authserver.common.web.ClientInfo;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.net.InetAddress;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Một dòng nhật ký. {@code @Immutable}: Hibernate không bao giờ sinh câu UPDATE cho bảng này. */
@Entity
@Table(name = "audit_logs")
@Immutable
class AuditLog {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private UUID userId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private AuditEventType eventType;

  private InetAddress ip;

  @Column(length = 512)
  private String userAgent;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false)
  private Map<String, String> details;

  @Column(nullable = false)
  private Instant createdAt;

  protected AuditLog() {
    // JPA cần constructor rỗng
  }

  AuditLog(
      AuditEventType eventType,
      UUID userId,
      ClientInfo client,
      Map<String, String> details,
      Instant now) {
    this.eventType = eventType;
    this.userId = userId;
    this.ip = client.ip();
    this.userAgent = client.userAgent();
    this.details = details;
    this.createdAt = now;
  }

  Long getId() {
    return id;
  }

  UUID getUserId() {
    return userId;
  }

  AuditEventType getEventType() {
    return eventType;
  }

  InetAddress getIp() {
    return ip;
  }

  String getUserAgent() {
    return userAgent;
  }

  Map<String, String> getDetails() {
    return details;
  }

  Instant getCreatedAt() {
    return createdAt;
  }
}
