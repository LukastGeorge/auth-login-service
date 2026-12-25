package com.authserver.token;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface OneTimeTokenRepository extends JpaRepository<OneTimeToken, UUID> {

  /**
   * Khoá dòng (SELECT … FOR UPDATE): hai request dùng cùng một mã thì chỉ một request thành công.
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<OneTimeToken> findByTokenHashAndPurpose(String tokenHash, OneTimeTokenPurpose purpose);

  @Modifying(flushAutomatically = true, clearAutomatically = false)
  @Query(
      """
      UPDATE OneTimeToken t SET t.usedAt = :now
      WHERE t.userId = :userId AND t.purpose = :purpose AND t.usedAt IS NULL
      """)
  void invalidateAll(UUID userId, OneTimeTokenPurpose purpose, Instant now);

  @Modifying
  @Query("DELETE FROM OneTimeToken t WHERE t.expiresAt < :cutoff")
  int deleteExpiredBefore(Instant cutoff);
}
