package com.authserver.token;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SessionRepository extends JpaRepository<Session, UUID> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT s FROM Session s WHERE s.id = :id")
  Optional<Session> findForUpdate(UUID id);

  // "revokedAt IS NULL": phiên đã thu hồi thì giữ nguyên thời điểm và lý do ban đầu

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      """
      UPDATE Session s SET s.revokedAt = :now, s.revokeReason = :reason
      WHERE s.id = :id AND s.revokedAt IS NULL
      """)
  int revoke(UUID id, RevokeReason reason, Instant now);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      """
      UPDATE Session s SET s.revokedAt = :now, s.revokeReason = :reason
      WHERE s.userId = :userId AND s.revokedAt IS NULL
      """)
  int revokeAll(UUID userId, RevokeReason reason, Instant now);

  /** Điều kiện userId chặn việc thu hồi phiên của người khác bằng cách đoán id (AC-07.3). */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      """
      UPDATE Session s SET s.revokedAt = :now, s.revokeReason = :reason
      WHERE s.id = :id AND s.userId = :userId AND s.revokedAt IS NULL
      """)
  int revokeOwn(UUID id, UUID userId, RevokeReason reason, Instant now);

  /**
   * Phiên còn dùng được: chưa thu hồi, chưa quá hạn tuyệt đối, và refresh token cuối cùng còn hạn
   * (lần dùng cuối sau mốc {@code idleCutoff}).
   */
  @Query(
      """
      SELECT s FROM Session s
      WHERE s.userId = :userId AND s.revokedAt IS NULL
        AND s.expiresAt > :now AND s.lastUsedAt > :idleCutoff
      ORDER BY s.lastUsedAt DESC, s.id DESC
      """)
  List<Session> findActive(UUID userId, Instant now, Instant idleCutoff);

  @Modifying
  @Query("DELETE FROM Session s WHERE s.expiresAt < :cutoff OR s.revokedAt < :cutoff")
  int deleteEndedBefore(Instant cutoff);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      """
      UPDATE Session s SET s.revokedAt = :now, s.revokeReason = :reason
      WHERE s.userId = :userId AND s.id <> :keepId AND s.revokedAt IS NULL
      """)
  int revokeOthers(UUID userId, UUID keepId, RevokeReason reason, Instant now);
}
