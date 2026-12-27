package com.authserver.audit;

import com.authserver.common.web.ClientInfo;
import com.authserver.common.web.PageResponse;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Ghi và truy vấn nhật ký bảo mật (US-17). */
@Service
public class AuditService {

  private final AuditLogRepository logs;
  private final Clock clock;

  AuditService(AuditLogRepository logs, Clock clock) {
    this.logs = logs;
    this.clock = clock;
  }

  /**
   * Ghi một sự kiện trong transaction của chính thay đổi đó.
   *
   * <p>MANDATORY: thay đổi bị huỷ thì dòng nhật ký cũng mất, và ngược lại không có thay đổi nào
   * được lưu mà thiếu nhật ký. Gọi ngoài transaction là lỗi lập trình nên báo lỗi ngay.
   *
   * @param userId người bị tác động, null nếu không xác định được
   * @param details thông tin thêm; không được chứa mật khẩu, token hay email chưa che
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void record(
      AuditEventType type, UUID userId, ClientInfo client, Map<String, String> details) {
    logs.save(new AuditLog(type, userId, client, details, clock.instant()));
  }

  /** Như trên, khi không có gì để nói thêm. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void record(AuditEventType type, UUID userId, ClientInfo client) {
    record(type, userId, client, Map.of());
  }

  /** Mới nhất trước. */
  @Transactional(readOnly = true)
  PageResponse<AuditLogView> search(AuditLogFilter filter, int page, int size) {
    // Thêm id vì nhiều sự kiện có thể trùng thời điểm (sai lần thứ 5 ghi hai sự kiện liền nhau)
    var newestFirst = Sort.by(Sort.Direction.DESC, "createdAt", "id");
    return PageResponse.of(
        logs.findAll(filter.toSpecification(), PageRequest.of(page, size, newestFirst)),
        AuditLogView::of);
  }
}
