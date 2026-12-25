package com.authserver.token;

import jakarta.persistence.LockModeType;
import java.time.Instant;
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
}
