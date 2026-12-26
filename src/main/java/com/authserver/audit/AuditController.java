package com.authserver.audit;

import com.authserver.common.error.ApiException;
import com.authserver.common.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Tra cứu nhật ký bảo mật. Vai trò được kiểm hai lớp như API quản trị (threat model 3.5). */
@RestController
@RequestMapping("/api/v1/admin/audit-logs")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "admin")
class AuditController {

  // PostgreSQL không lưu được mọi giá trị của Instant; ngoài khoảng này câu truy vấn sẽ lỗi 500
  private static final Instant MIN_TIME = Instant.parse("0001-01-01T00:00:00Z");
  private static final Instant MAX_TIME = Instant.parse("9999-12-31T23:59:59Z");

  private final AuditService audit;

  AuditController(AuditService audit) {
    this.audit = audit;
  }

  @GetMapping
  @Operation(
      summary = "Nhật ký bảo mật, mới nhất trước (US-17)",
      description = "Khoảng thời gian tính cả `from`, không tính `to` (ISO-8601 UTC).")
  PageResponse<AuditLogView> list(
      @RequestParam(required = false) UUID userId,
      @RequestParam(required = false) AuditEventType eventType,
      @RequestParam(required = false) Instant from,
      @RequestParam(required = false) Instant to,
      @RequestParam(defaultValue = "0")
          @Min(value = 0, message = "Số trang từ 0")
          @Max(value = 1_000_000, message = "Số trang quá lớn")
          int page,
      @RequestParam(defaultValue = "20")
          @Min(value = 1, message = "Mỗi trang từ 1 tới 100")
          @Max(value = 100, message = "Mỗi trang từ 1 tới 100")
          int size) {
    requireStorable("from", from);
    requireStorable("to", to);
    return audit.search(new AuditLogFilter(userId, eventType, from, to), page, size);
  }

  private static void requireStorable(String field, Instant time) {
    if (time != null && (time.isBefore(MIN_TIME) || time.isAfter(MAX_TIME))) {
      throw ApiException.invalidField(field, "Thời điểm nằm ngoài khoảng cho phép");
    }
  }
}
