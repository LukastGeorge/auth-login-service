package com.authserver.common.error;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Lỗi 401/403 sinh ra trong filter của Spring Security, tức là trước khi tới controller nên {@link
 * GlobalExceptionHandler} không tự thấy. Lớp này chuyển chúng sang đó để mọi lỗi cùng một dạng.
 */
@Component
public class SecurityProblemHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

  private final HandlerExceptionResolver resolver;

  SecurityProblemHandler(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
    this.resolver = resolver;
  }

  /** Chưa đăng nhập, hoặc access token sai/hết hạn. */
  @Override
  public void commence(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException e) {
    var headers = new HttpHeaders();
    headers.set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
    resolver.resolveException(
        request, response, null, new ApiException(ErrorCode.UNAUTHORIZED, Map.of(), headers));
  }

  /** Đã đăng nhập nhưng không đủ quyền. */
  @Override
  public void handle(
      HttpServletRequest request, HttpServletResponse response, AccessDeniedException e) {
    resolver.resolveException(request, response, null, new ApiException(ErrorCode.FORBIDDEN));
  }
}
