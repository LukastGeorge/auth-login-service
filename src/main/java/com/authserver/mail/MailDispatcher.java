package com.authserver.mail;

import com.authserver.common.security.EmailAddresses;
import com.authserver.common.security.SecureTokens;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Gửi email ở luồng nền.
 *
 * <ul>
 *   <li>Sau commit: transaction bị huỷ thì không có link nào được gửi đi.
 *   <li>Bất đồng bộ: thời gian phản hồi không phụ thuộc việc có gửi email hay không, nên không lộ
 *       email nào tồn tại (NFR-02).
 *   <li>Lỗi chỉ ghi log, không làm hỏng request chính (NFR-12).
 * </ul>
 */
@Component
class MailDispatcher {

  private static final Logger log = LoggerFactory.getLogger(MailDispatcher.class);

  private final JavaMailSender sender;
  private final StringRedisTemplate redis;
  private final MailProperties properties;

  MailDispatcher(JavaMailSender sender, StringRedisTemplate redis, MailProperties properties) {
    this.sender = sender;
    this.redis = redis;
    this.properties = properties;
  }

  // fallbackExecution: nơi gọi không có transaction thì gửi ngay
  @Async
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
  void on(MailRequest request) {
    try {
      switch (request) {
        case MailRequest.Message message -> send(message);
        case MailRequest.RegisterWarning warning -> sendWarningOncePerInterval(warning);
      }
    } catch (RuntimeException e) {
      // Không ghi e.getMessage(): thông báo của SMTP server thường chứa nguyên địa chỉ email
      // (NFR-03)
      log.error(
          "Không gửi được email tới {}: {}",
          EmailAddresses.mask(request.to()),
          e.getClass().getSimpleName());
    }
  }

  /**
   * Chặn việc lợi dụng đăng ký để dội thư vào hộp thư người khác (AC-01.6). Redis hỏng thì không
   * gửi: thiếu một thư cảnh báo ít hại hơn là gửi không giới hạn.
   */
  private void sendWarningOncePerInterval(MailRequest.RegisterWarning warning) {
    var key = "mail:register-warning:" + SecureTokens.sha256(warning.to());
    var first = redis.opsForValue().setIfAbsent(key, "1", properties.registerWarningInterval());
    if (Boolean.TRUE.equals(first)) {
      send(
          new MailRequest.Message(
              warning.to(),
              "Có người đăng ký bằng email của bạn",
              """
              Chào bạn,

              Vừa có người thử đăng ký tài khoản mới bằng địa chỉ email này, nhưng bạn đã có tài khoản.

              Nếu là bạn: hãy đăng nhập, hoặc dùng chức năng quên mật khẩu.
              Nếu không phải bạn: không cần làm gì, tài khoản của bạn không thay đổi.
              """));
    }
  }

  private void send(MailRequest.Message message) {
    var mail = new SimpleMailMessage();
    mail.setFrom(properties.from());
    mail.setTo(message.to());
    mail.setSubject(message.subject());
    mail.setText(message.body());
    sender.send(mail);
  }
}
