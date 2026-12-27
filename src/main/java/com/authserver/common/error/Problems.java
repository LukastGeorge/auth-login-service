package com.authserver.common.error;

import com.authserver.common.web.RequestIdFilter;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.http.ProblemDetail;

/** Dựng ProblemDetail (RFC 9457) thống nhất cho controller, filter bảo mật và trang lỗi. */
final class Problems {

  private Problems() {}

  static ProblemDetail of(ErrorCode code, HttpServletRequest request) {
    return build(code, code.status().value(), request);
  }

  /** Lỗi chỉ biết HTTP status (404, 405, 415...): chọn mã gần nhất trong hợp đồng. */
  static ProblemDetail ofStatus(int status, HttpServletRequest request) {
    var code =
        switch (status) {
          case 401 -> ErrorCode.UNAUTHORIZED;
          case 403 -> ErrorCode.FORBIDDEN;
          case 404 -> ErrorCode.NOT_FOUND;
          default -> status >= 500 ? ErrorCode.INTERNAL_ERROR : ErrorCode.VALIDATION_ERROR;
        };
    return build(code, status, request);
  }

  private static ProblemDetail build(ErrorCode code, int status, HttpServletRequest request) {
    var problem = ProblemDetail.forStatus(status);
    problem.setDetail(code.detail());
    // Ở trang lỗi (/error), đường dẫn client thật sự gọi nằm trong thuộc tính này
    var original = (String) request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
    problem.setInstance(URI.create(original != null ? original : request.getRequestURI()));
    problem.setProperty("code", code.name());
    problem.setProperty("requestId", RequestIdFilter.currentId(request));
    return problem;
  }
}
