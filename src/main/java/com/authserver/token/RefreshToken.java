package com.authserver.token;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

/** Refresh token của một phiên; database chỉ giữ bản băm (ADR 0004). */
@Entity
@Table(name = "refresh_tokens")
class RefreshToken {

  @Id
  @GeneratedValue
  @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
  private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID sessionId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(nullable = false, updatable = false, length = 64)
  private String tokenHash;

  @Column(nullable = false, updatable = false)
  private Instant expiresAt;

  private Instant usedAt;
  private UUID replacedById;

  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  protected RefreshToken() {
    // JPA cần constructor rỗng
  }

  RefreshToken(UUID sessionId, String tokenHash, Instant now, Instant expiresAt) {
    this.sessionId = sessionId;
    this.tokenHash = tokenHash;
    this.createdAt = now;
    this.expiresAt = expiresAt;
  }

  UUID getId() {
    return id;
  }

  UUID getSessionId() {
    return sessionId;
  }

  boolean isExpired(Instant now) {
    return !now.isBefore(expiresAt);
  }

  boolean isUsed() {
    return usedAt != null;
  }

  void markUsed(Instant now, UUID replacedById) {
    this.usedAt = now;
    this.replacedById = replacedById;
  }
}
