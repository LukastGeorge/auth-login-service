package com.authserver.common.error;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;

/**
 * Lỗi nghiệp vụ có mã trong hợp đồng API; {@link GlobalExceptionHandler} đổi thành ProblemDetail.
 *
 * <p>Lưu ý: ném exception trong {@code @Transactional} sẽ rollback. Luồng nào phải lưu dữ liệu rồi
 * mới báo lỗi (đếm số lần sai mật khẩu, thu hồi phiên bị dùng lại) thì service trả kết quả,
 * controller mới ném exception này (docs/03-design.md mục 4.2).
 */
public class ApiException extends RuntimeException {

  private final ErrorCode code;
  private final transient Map<String, Object> properties;
  private final transient HttpHeaders headers;

  public ApiException(ErrorCode code) {
    this(code, Map.of(), new HttpHeaders());
  }

  public ApiException(ErrorCode code, Map<String, Object> properties, HttpHeaders headers) {
    super(code.name());
    this.code = code;
    this.properties = properties;
    this.headers = headers;
  }

  /** Lỗi 400 chỉ rõ một trường, cho quy tắc mà Bean Validation trên DTO không tự kiểm được. */
  public static ApiException invalidField(String field, String message) {
    return new ApiException(
        ErrorCode.VALIDATION_ERROR,
        Map.of("errors", List.of(new FieldProblem(field, message))),
        new HttpHeaders());
  }

  public ErrorCode code() {
    return code;
  }

  public Map<String, Object> properties() {
    return properties;
  }

  public HttpHeaders headers() {
    return headers;
  }
}
