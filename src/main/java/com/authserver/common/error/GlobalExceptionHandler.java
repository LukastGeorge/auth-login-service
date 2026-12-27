package com.authserver.common.error;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.databind.DatabindException;

/**
 * Nơi duy nhất đổi exception thành phản hồi lỗi (docs/03-design.md mục 3.4). Lớp cha lo các lỗi của
 * Spring MVC (sai method, thiếu body...); lớp này thêm {@code code}, {@code requestId} và danh sách
 * trường sai.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler
  ResponseEntity<ProblemDetail> handleApi(ApiException e, HttpServletRequest request) {
    var problem = Problems.of(e.code(), request);
    e.properties().forEach(problem::setProperty);
    return ResponseEntity.status(e.code().status()).headers(e.headers()).body(problem);
  }

  /** {@code @PreAuthorize} từ chối: phải bắt riêng, nếu không sẽ rơi vào nhánh lỗi 500 bên dưới. */
  @ExceptionHandler
  ResponseEntity<ProblemDetail> handleDenied(AccessDeniedException e, HttpServletRequest request) {
    return ResponseEntity.status(ErrorCode.FORBIDDEN.status())
        .body(Problems.of(ErrorCode.FORBIDDEN, request));
  }

  /** Lỗi không lường trước: chi tiết chỉ nằm trong log, client chỉ nhận requestId (NFR-06). */
  @ExceptionHandler
  ResponseEntity<ProblemDetail> handleUnexpected(Exception e, HttpServletRequest request) {
    log.error("Lỗi không lường trước", e);
    return ResponseEntity.internalServerError()
        .body(Problems.of(ErrorCode.INTERNAL_ERROR, request));
  }

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException e,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    var fields =
        e.getBindingResult().getFieldErrors().stream()
            .map(error -> new FieldProblem(error.getField(), error.getDefaultMessage()))
            .toList();
    return validationError(fields, e, headers, status, request);
  }

  /** JSON hỏng, sai kiểu, hoặc có trường lạ (chặn mass assignment như gửi kèm {@code role}). */
  @Override
  protected ResponseEntity<Object> handleHttpMessageNotReadable(
      HttpMessageNotReadableException e,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    List<FieldProblem> fields = List.of();
    if (e.getCause() instanceof DatabindException cause && !cause.getPath().isEmpty()) {
      var field = cause.getPath().getLast().getPropertyName();
      if (field != null) {
        fields = List.of(new FieldProblem(field, "Trường không được hỗ trợ hoặc sai kiểu dữ liệu"));
      }
    }
    return validationError(fields, e, headers, status, request);
  }

  /** Tham số trên URL (page, size, email...) vi phạm quy tắc. */
  @Override
  protected ResponseEntity<Object> handleHandlerMethodValidationException(
      HandlerMethodValidationException e,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    var fields =
        e.getParameterValidationResults().stream()
            .flatMap(result ->
                result.getResolvableErrors().stream()
                    .map(error ->
                        new FieldProblem(
                            result.getMethodParameter().getParameterName(),
                            error.getDefaultMessage())))
            .toList();
    return validationError(fields, e, headers, status, request);
  }

  @ExceptionHandler
  ResponseEntity<Object> handleTypeMismatch(
      MethodArgumentTypeMismatchException e, WebRequest request) {
    return validationError(
        List.of(new FieldProblem(e.getName(), "Sai kiểu dữ liệu")),
        e,
        new HttpHeaders(),
        ErrorCode.VALIDATION_ERROR.status(),
        request);
  }

  private ResponseEntity<Object> validationError(
      List<FieldProblem> fields,
      Exception e,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    var problem = Problems.of(ErrorCode.VALIDATION_ERROR, servletRequest(request));
    problem.setProperty("errors", fields);
    return handleExceptionInternal(e, problem, headers, status, request);
  }

  /**
   * Mọi lỗi của Spring MVC đi qua đây; lỗi nào chưa có {@code code} thì dựng lại cho đúng hợp đồng.
   */
  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception e, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    var hasCode =
        body instanceof ProblemDetail problem
            && problem.getProperties() != null
            && problem.getProperties().containsKey("code");
    var result = hasCode ? body : Problems.ofStatus(status.value(), servletRequest(request));
    return super.handleExceptionInternal(e, result, headers, status, request);
  }

  private static HttpServletRequest servletRequest(WebRequest request) {
    return ((ServletWebRequest) request).getRequest();
  }
}
