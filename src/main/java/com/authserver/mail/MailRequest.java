package com.authserver.mail;

/** Yêu cầu gửi email, phát ra như một sự kiện và chỉ được xử lý sau khi transaction commit. */
sealed interface MailRequest {

  String to();

  /** Thư thường. */
  record Message(String to, String subject, String body) implements MailRequest {

    /** Nội dung có mã dùng một lần nên không được lọt vào log (NFR-03). */
    @Override
    public String toString() {
      return "Message[subject=" + subject + "]";
    }
  }

  /** Thư cảnh báo "có người đăng ký bằng email của bạn", bị giới hạn số lần gửi. */
  record RegisterWarning(String to) implements MailRequest {

    @Override
    public String toString() {
      return "RegisterWarning[]";
    }
  }
}
