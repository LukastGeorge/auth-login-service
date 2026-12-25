package com.authserver.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Gắn mã truy vết cho mỗi request (NFR-16): có trong mọi dòng log (qua MDC), trong header {@code
 * X-Request-Id} và trong phản hồi lỗi.
 *
 * <p>Mã luôn do server sinh, không nhận từ client: client tự đặt được mã thì có thể làm nhiễu log.
 * Chạy trước cả Spring Security để lỗi 401/403 cũng có mã.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

  public static final String HEADER = "X-Request-Id";
  private static final String KEY = "requestId";

  /** Lấy mã của request hiện tại. */
  public static String currentId(HttpServletRequest request) {
    return (String) request.getAttribute(KEY);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    var id = UUID.randomUUID().toString();
    request.setAttribute(KEY, id);
    response.setHeader(HEADER, id);
    MDC.put(KEY, id);
    try {
      chain.doFilter(request, response);
    } finally {
      MDC.remove(KEY);
    }
  }
}
