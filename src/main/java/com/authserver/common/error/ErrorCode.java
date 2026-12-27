package com.authserver.common.error;

import org.springframework.http.HttpStatus;

/**
 * Mã lỗi ổn định trong hợp đồng API (docs/03-design.md mục 3.4). Client dựa vào mã, không dựa vào
 * câu chữ.
 */
public enum ErrorCode {
  VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ"),
  INVALID_OR_EXPIRED_TOKEN(HttpStatus.BAD_REQUEST, "Liên kết không hợp lệ hoặc đã hết hạn"),
  WRONG_PASSWORD(HttpStatus.BAD_REQUEST, "Mật khẩu hiện tại không đúng"),
  INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không đúng"),
  UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Cần đăng nhập để dùng chức năng này"),
  INVALID_REFRESH_TOKEN(
      HttpStatus.UNAUTHORIZED, "Phiên đăng nhập không còn hiệu lực, hãy đăng nhập lại"),
  FORBIDDEN(HttpStatus.FORBIDDEN, "Không đủ quyền"),
  NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy"),
  SELF_MODIFICATION(HttpStatus.CONFLICT, "Không được khoá hoặc hạ quyền chính mình"),
  ACCOUNT_LOCKED(HttpStatus.LOCKED, "Tài khoản đang bị khoá"),
  TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "Quá nhiều yêu cầu, hãy thử lại sau"),
  INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Có lỗi xảy ra phía máy chủ");

  private final HttpStatus status;
  private final String detail;

  ErrorCode(HttpStatus status, String detail) {
    this.status = status;
    this.detail = detail;
  }

  public HttpStatus status() {
    return status;
  }

  public String detail() {
    return detail;
  }
}
