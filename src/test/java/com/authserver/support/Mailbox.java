package com.authserver.support;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;
import org.awaitility.Awaitility;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/** Thay SMTP trong test: giữ lại email đã gửi. Có thể giả lập máy chủ email bị hỏng. */
public class Mailbox extends JavaMailSenderImpl {

  private static final Pattern TOKEN = Pattern.compile("#token=(\\S+)");

  private final List<SimpleMailMessage> sent = new CopyOnWriteArrayList<>();
  private final ThreadPoolTaskExecutor executor;
  private volatile boolean broken;

  public Mailbox(ThreadPoolTaskExecutor executor) {
    this.executor = executor;
  }

  @Override
  public void send(SimpleMailMessage... messages) {
    if (broken) {
      throw new MailSendException("SMTP hỏng: 550 nguoi-nhan-bi-lo@example.com");
    }
    sent.addAll(List.of(messages));
  }

  public void breakDown() {
    broken = true;
  }

  /**
   * Email đã gửi tới một địa chỉ. Email gửi ở luồng nền nên phải chờ luồng nền làm xong hết việc;
   * nhờ vậy khẳng định "không có email nào" cũng đáng tin, không phải đoán thời gian chờ.
   */
  public List<SimpleMailMessage> sentTo(String email) {
    awaitIdle();
    return sent.stream().filter(m -> m.getTo() != null && email.equals(m.getTo()[0])).toList();
  }

  /** Mã trong link của email mới nhất gửi tới địa chỉ này. */
  public String latestToken(String email) {
    var matcher = TOKEN.matcher(String.valueOf(sentTo(email).getLast().getText()));
    if (!matcher.find()) {
      throw new AssertionError("Email mới nhất không có link chứa mã");
    }
    return matcher.group(1);
  }

  public void awaitIdle() {
    var pool = executor.getThreadPoolExecutor();
    Awaitility.await().until(() -> pool.getCompletedTaskCount() == pool.getTaskCount());
  }

  void clear() {
    awaitIdle();
    broken = false;
    sent.clear();
  }
}
