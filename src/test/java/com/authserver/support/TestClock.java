package com.authserver.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Đồng hồ tua được, để kiểm "sau 15 phút", "sau 24 giờ" mà không phải chờ. */
public class TestClock extends Clock {

  private volatile Duration offset = Duration.ZERO;

  public void advance(Duration duration) {
    offset = offset.plus(duration);
  }

  public void reset() {
    offset = Duration.ZERO;
  }

  @Override
  public Instant instant() {
    return Instant.now().plus(offset);
  }

  @Override
  public ZoneId getZone() {
    return ZoneOffset.UTC;
  }

  @Override
  public Clock withZone(ZoneId zone) {
    throw new UnsupportedOperationException();
  }

  /** Nhảy tới đầu cửa sổ kế tiếp, để test giới hạn tần suất không rơi vào ranh giới hai cửa sổ. */
  public void alignTo(Duration window) {
    long seconds = window.toSeconds();
    advance(Duration.ofSeconds(seconds - instant().getEpochSecond() % seconds));
  }
}
