package com.authserver.support;

import com.authserver.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Lớp cha của test tích hợp: ứng dụng chạy thật trên một cổng ngẫu nhiên, với PostgreSQL và Redis
 * thật.
 *
 * <p>Mọi test dùng chung một ứng dụng (Spring giữ lại giữa các lớp) nên chỉ khởi động một lần; đổi
 * lại dữ liệu phải được dọn trước mỗi test.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "app.jwt.allow-generated-key=true")
@Import({TestcontainersConfiguration.class, TestBeans.class})
public abstract class IntegrationTest {

  protected static final String PASSWORD = "Mat-khau-1";

  @Autowired protected JdbcClient jdbc;
  @Autowired protected TestClock clock;
  @Autowired protected Mailbox mailbox;
  @Autowired protected StringRedisTemplate redis;
  protected ApiClient api;

  @Value("${local.server.port}")
  private int port;

  @BeforeEach
  void resetState() {
    mailbox.clear();
    clock.reset();
    jdbc.sql("TRUNCATE users CASCADE").update();
    redis.execute(
        connection -> {
          connection.serverCommands().flushDb();
          return null;
        },
        true);
    api = new ApiClient(port);
  }

  /** Đăng ký và đăng nhập một người dùng mới. */
  protected ApiClient.Tokens signUp(String email) {
    api.register(email, PASSWORD);
    return signIn(email);
  }

  protected ApiClient.Tokens signIn(String email) {
    return ApiClient.tokens(api.login(email, PASSWORD));
  }

  /** Đăng ký một người dùng, nâng lên ADMIN rồi đăng nhập. */
  protected ApiClient.Tokens signUpAdmin(String email) {
    api.register(email, PASSWORD);
    jdbc.sql("UPDATE users SET role = 'ADMIN' WHERE email = ?").param(email).update();
    return signIn(email);
  }

  protected String userId(String email) {
    return jdbc.sql("SELECT id FROM users WHERE email = ?")
        .param(email)
        .query(String.class)
        .single();
  }
}
