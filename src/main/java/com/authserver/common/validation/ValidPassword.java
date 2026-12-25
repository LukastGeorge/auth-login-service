package com.authserver.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

/**
 * Quy tắc mật khẩu BR-02 khi đặt mật khẩu mới: 8–64 ký tự và tối đa 72 byte UTF-8.
 *
 * <p>Giới hạn byte là vì bcrypt chỉ đọc 72 byte đầu: chữ có dấu tốn 2–3 byte nên 64 ký tự vẫn có
 * thể vượt. Phần "không trùng email" kiểm ở service, vì DTO đặt lại mật khẩu không có email.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidPassword.Validator.class)
public @interface ValidPassword {

  String message() default "Mật khẩu phải có từ 8 đến 64 ký tự và không quá 72 byte";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  /** Bộ kiểm cho {@link ValidPassword}. */
  class Validator implements ConstraintValidator<ValidPassword, String> {

    private static final int MIN_CHARS = 8;
    private static final int MAX_CHARS = 64;
    private static final int MAX_BYTES = 72;

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
      if (password == null) {
        return false;
      }
      int chars = password.codePointCount(0, password.length());
      return chars >= MIN_CHARS
          && chars <= MAX_CHARS
          && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
  }
}
