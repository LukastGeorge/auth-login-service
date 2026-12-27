package com.authserver.common.security;

import java.util.UUID;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Người đang gọi API, đọc từ access token đã kiểm chữ ký nên không phải hỏi database (NFR-10). */
public record CurrentUser(UUID id, UUID sessionId) {

  public static CurrentUser of(JwtAuthenticationToken authentication) {
    var jwt = authentication.getToken();
    return new CurrentUser(
        UUID.fromString(jwt.getSubject()), UUID.fromString(jwt.getClaimAsString("sid")));
  }
}
