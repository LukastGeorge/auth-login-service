package com.authserver.token;

import com.authserver.common.web.ClientInfo;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.net.InetAddress;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.UuidGenerator;

/** Phiên đăng nhập trên một thiết bị (BR-07). */
@Entity
@Table(name = "sessions")
@DynamicUpdate
class Session {

  @Id
  @GeneratedValue
  @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
  private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID userId;

  @Column(updatable = false, length = 512)
  private String userAgent;

  @Column(updatable = false)
  private InetAddress ip;

  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  @Column(nullable = false)
  private Instant lastUsedAt;

  @Column(nullable = false, updatable = false)
  private Instant expiresAt;

  private Instant revokedAt;

  @Enumerated(EnumType.STRING)
  @Column(length = 20)
  private RevokeReason revokeReason;

  protected Session() {
    // JPA cần constructor rỗng
  }

  Session(UUID userId, ClientInfo client, Instant now, Instant expiresAt) {
    this.userId = userId;
    this.userAgent = client.userAgent();
    this.ip = client.ip();
    this.createdAt = now;
    this.lastUsedAt = now;
    this.expiresAt = expiresAt;
  }

  UUID getId() {
    return id;
  }

  Instant getExpiresAt() {
    return expiresAt;
  }

  UUID getUserId() {
    return userId;
  }

  boolean isRevoked() {
    return revokedAt != null;
  }

  boolean isExpired(Instant now) {
    return !now.isBefore(expiresAt);
  }

  void markUsed(Instant now) {
    this.lastUsedAt = now;
  }

  void revoke(Instant now, RevokeReason reason) {
    this.revokedAt = now;
    this.revokeReason = reason;
  }

  String getUserAgent() {
    return userAgent;
  }

  InetAddress getIp() {
    return ip;
  }

  Instant getCreatedAt() {
    return createdAt;
  }

  Instant getLastUsedAt() {
    return lastUsedAt;
  }
}
