package com.authserver.auth;

import com.authserver.token.IssuedTokens;
import java.time.Instant;

/**
 * Kết quả đăng nhập. Là giá trị trả về chứ không phải exception, để transaction luôn commit: nếu
 * ném exception thì lượt đếm sai mật khẩu bị rollback và kẻ tấn công đoán được mãi (thiết kế mục
 * 4.2).
 */
sealed interface LoginResult {

  record Success(IssuedTokens tokens) implements LoginResult {}

  /** Sai email hoặc sai mật khẩu; cố ý không phân biệt (AC-03.2). */
  record InvalidCredentials() implements LoginResult {}

  /** Đúng mật khẩu nhưng tài khoản bị khoá; {@code until} là null nếu do admin khoá. */
  record Locked(Instant until) implements LoginResult {}
}
