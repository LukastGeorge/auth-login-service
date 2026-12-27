package com.authserver.audit;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/**
 * Điều kiện lọc nhật ký (AC-17.2); trường null nghĩa là không lọc.
 *
 * @param from tính cả thời điểm này
 * @param to không tính thời điểm này, nên hai khoảng liền nhau không trùng sự kiện nào
 */
record AuditLogFilter(UUID userId, AuditEventType eventType, Instant from, Instant to) {

  Specification<AuditLog> toSpecification() {
    return Specification.allOf(
        equal("userId", userId),
        equal("eventType", eventType),
        from == null
            ? Specification.unrestricted()
            : (log, query, cb) -> cb.greaterThanOrEqualTo(log.get("createdAt"), from),
        to == null
            ? Specification.unrestricted()
            : (log, query, cb) -> cb.lessThan(log.get("createdAt"), to));
  }

  private static Specification<AuditLog> equal(String field, Object value) {
    return value == null
        ? Specification.unrestricted()
        : (log, query, cb) -> cb.equal(log.get(field), value);
  }
}
