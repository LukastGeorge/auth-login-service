package com.authserver.common.error;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lỗi xảy ra ngoài controller (trong filter, trong Tomcat) được chuyển tới {@code /error}. Thay
 * trang mặc định của Spring Boot để các lỗi đó cũng theo RFC 9457.
 */
@Hidden // đường dẫn nội bộ, không phải API
@RestController
class ProblemErrorController implements ErrorController {

  @RequestMapping("/error")
  ResponseEntity<ProblemDetail> error(HttpServletRequest request) {
    // Không có mã lỗi nghĩa là ai đó gọi thẳng /error: coi như đường dẫn không tồn tại
    int status =
        request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) instanceof Integer code
            ? code
            : 404;
    return ResponseEntity.status(status).body(Problems.ofStatus(status, request));
  }
}
