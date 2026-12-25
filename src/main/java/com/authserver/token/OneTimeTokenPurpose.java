package com.authserver.token;

/** Mã trong link email dùng để làm gì; mã của việc này không dùng được cho việc kia. */
public enum OneTimeTokenPurpose {
  VERIFY_EMAIL,
  RESET_PASSWORD
}
