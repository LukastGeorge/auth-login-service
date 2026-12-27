package com.authserver.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.support.IntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** US-11 Khoá tạm khi đoán mật khẩu. */
class LockoutTests extends IntegrationTest {

  private static final String EMAIL = "an@example.com";
  private static final String WRONG = "sai-mat-khau";

  @BeforeEach
  void registerUser() {
    clock.alignTo(Duration.ofMinutes(1)); // để không chạm giới hạn 20 lần/phút/IP
    api.register(EMAIL, PASSWORD);
  }

  private void failTimes(int times) {
    for (int i = 0; i < times; i++) {
      assertThat(api.login(EMAIL, WRONG).code()).isEqualTo("INVALID_CREDENTIALS");
    }
  }

  private int failedCount() {
    return jdbc.sql("SELECT failed_login_count FROM users").query(Integer.class).single();
  }

  @Test // AC-11.1; bộ đếm được commit dù phản hồi là lỗi (thiết kế mục 4.2)
  void fifthFailureLocksAccountAndWarnsOwner() {
    failTimes(4);
    assertThat(failedCount()).isEqualTo(4);
    failTimes(1);

    var sixth = api.login(EMAIL, PASSWORD);

    assertThat(sixth.status()).isEqualTo(423);
    assertThat(Instant.parse(sixth.json().path("lockedUntil").asString()))
        .isBetween(clock.instant().plusSeconds(840), clock.instant().plusSeconds(900));
    assertThat(mailbox.sentTo(EMAIL).getLast().getSubject())
        .isEqualTo("Tài khoản của bạn tạm thời bị khoá");
  }

  @Test // AC-03.4, AC-11.1: sai trong lúc khoá vẫn 401, không đếm, không kéo dài thời gian khoá
  void failuresWhileLockedAreNotCounted() {
    failTimes(5);
    var until = jdbc.sql("SELECT locked_until FROM users").query(Instant.class).single();

    failTimes(6);

    assertThat(failedCount()).isZero();
    assertThat(jdbc.sql("SELECT locked_until FROM users").query(Instant.class).single())
        .isEqualTo(until);
  }

  @Test // AC-11.2
  void lockEndsAfter15Minutes() {
    failTimes(5);
    clock.advance(Duration.ofMinutes(15).plusSeconds(1));

    assertThat(api.login(EMAIL, PASSWORD).status()).isEqualTo(200);
    assertThat(failedCount()).isZero();
  }

  @Test
  void userGetsFullSetOfAttemptsAfterLockEnds() {
    failTimes(5);
    clock.advance(Duration.ofMinutes(15).plusSeconds(1));
    failTimes(4);

    assertThat(api.login(EMAIL, PASSWORD).status()).isEqualTo(200);
  }

  @Test // AC-11.3
  void successResetsCounter() {
    failTimes(3);
    assertThat(api.login(EMAIL, PASSWORD).status()).isEqualTo(200);
    assertThat(failedCount()).isZero();
  }

  @Test
  void concurrentFailuresAreAllCounted() throws Exception {
    try (var pool = Executors.newFixedThreadPool(4)) {
      Callable<Integer> call = () -> api.login(EMAIL, WRONG).status();
      for (var status : pool.invokeAll(IntStream.range(0, 4).mapToObj(i -> call).toList())) {
        assertThat(status.get()).isEqualTo(401);
      }
    }
    assertThat(failedCount()).isEqualTo(4);
  }
}
