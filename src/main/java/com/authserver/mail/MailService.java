package com.authserver.mail;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Soạn email cho các tính năng khác. Chỉ phát sự kiện rồi trả về ngay; việc gửi do {@link
 * MailDispatcher} làm ở luồng nền, sau khi transaction commit.
 */
@Service
public class MailService {

  private static final DateTimeFormatter TIME =
      DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM/yyyy 'UTC'").withZone(ZoneOffset.UTC);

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

  /** Link đặt lại mật khẩu (US-09). */
  public void sendPasswordReset(String to, String token) {
    events.publishEvent(
        new MailRequest.Message(
            to,
            "Đặt lại mật khẩu",
            """
            Chào bạn,

            Mở liên kết sau để đặt mật khẩu mới. Liên kết dùng được một lần trong 30 phút:

            %s

            Nếu bạn không yêu cầu, hãy bỏ qua thư này; mật khẩu của bạn không thay đổi.
            """
                .formatted(link("/reset-password", token))));
  }

  /**
   * Báo mật khẩu vừa đổi, để chủ tài khoản kịp phản ứng nếu không phải họ làm (AC-09.2, AC-10.1).
   */
  public void sendPasswordChanged(String to) {
    events.publishEvent(
        new MailRequest.Message(
            to,
            "Mật khẩu của bạn đã được đổi",
            """
            Chào bạn,

            Mật khẩu tài khoản của bạn vừa được đổi và các thiết bị khác đã bị đăng xuất.

            Nếu không phải bạn làm, hãy dùng chức năng quên mật khẩu để lấy lại tài khoản ngay.
            """));
  }

  /** Báo tài khoản vừa bị khoá tạm vì sai mật khẩu nhiều lần (AC-11.1). */
  public void sendAccountLocked(String to, Instant until) {
    events.publishEvent(
        new MailRequest.Message(
            to,
            "Tài khoản của bạn tạm thời bị khoá",
            """
            Chào bạn,

            Có người nhập sai mật khẩu của bạn nhiều lần liên tiếp nên tài khoản tạm khoá tới %s.

            Nếu là bạn: chờ hết giờ khoá, hoặc dùng chức năng quên mật khẩu để mở ngay.
            Nếu không phải bạn: hãy đổi sang một mật khẩu mạnh chưa dùng ở nơi khác.
            """
                .formatted(TIME.format(until))));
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
