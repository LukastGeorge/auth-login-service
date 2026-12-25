package com.authserver.mail;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Soạn email cho các tính năng khác. Chỉ phát sự kiện rồi trả về ngay; việc gửi do {@link
 * MailDispatcher} làm ở luồng nền, sau khi transaction commit.
 */
@Service
public class MailService {

  private final ApplicationEventPublisher events;
  private final MailProperties properties;

  MailService(ApplicationEventPublisher events, MailProperties properties) {
    this.events = events;
    this.properties = properties;
  }

  /** Link xác minh email (US-01, US-02). */
  public void sendEmailVerification(String to, String token) {
    events.publishEvent(
        new MailRequest.Message(
            to,
            "Xác minh địa chỉ email",
            """
            Chào bạn,

            Mở liên kết sau để xác minh địa chỉ email. Liên kết dùng được một lần trong 24 giờ:

            %s

            Nếu bạn không đăng ký tài khoản, hãy bỏ qua thư này.
            """
                .formatted(link("/verify-email", token))));
  }

  /** Báo cho chủ email biết có người đăng ký lại bằng email của họ (AC-01.3). */
  public void sendRegisterWarning(String to) {
    events.publishEvent(new MailRequest.RegisterWarning(to));
  }

  /**
   * Mã nằm sau dấu {@code #}: trình duyệt không gửi phần này lên server và không đưa vào header
   * {@code Referer}, nên mã không lọt vào log của bên thứ ba (NFR-19).
   */
  private String link(String path, String token) {
    var base = properties.frontendUrl().toString().replaceAll("/+$", "");
    return base + path + "#token=" + token;
  }
}
