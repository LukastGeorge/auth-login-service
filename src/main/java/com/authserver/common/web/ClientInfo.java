package com.authserver.common.web;

import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;

/**
 * Thiết bị gửi request, để hiện trong danh sách phiên và nhật ký bảo mật.
 *
 * <p>IP lấy từ kết nối thật. Header {@code X-Forwarded-For} chỉ được tin khi người vận hành bật
 * {@code server.forward-headers-strategy}, vì client nào cũng tự đặt được header này.
 */
public record ClientInfo(InetAddress ip, String userAgent) {

  private static final int MAX_USER_AGENT = 512;

  public static ClientInfo of(HttpServletRequest request) {
    var userAgent = request.getHeader("User-Agent");
    if (userAgent != null && userAgent.length() > MAX_USER_AGENT) {
      userAgent = userAgent.substring(0, MAX_USER_AGENT);
    }
    return new ClientInfo(parse(request.getRemoteAddr()), userAgent);
  }

  private static InetAddress parse(String address) {
    try {
      // ofLiteral không bao giờ tra DNS. Bỏ phần "%eth0" của IPv6 vì PostgreSQL INET không nhận
      return InetAddress.ofLiteral(address.replaceFirst("%.*$", ""));
    } catch (IllegalArgumentException e) {
      return null;
    }
  }
}
