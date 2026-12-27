package com.authserver.token;

import com.authserver.common.error.ApiException;
import com.authserver.common.error.ErrorCode;
import com.authserver.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Các thiết bị đang đăng nhập của chính mình (US-07). */
@RestController
@RequestMapping("/api/v1/me/sessions")
@Tag(name = "me")
class SessionController {

  private final SessionService sessions;

  SessionController(SessionService sessions) {
    this.sessions = sessions;
  }

  @GetMapping
  @Operation(summary = "Danh sách phiên đang hoạt động (US-07)")
  List<SessionView> list(JwtAuthenticationToken authentication) {
    var user = CurrentUser.of(authentication);
    return sessions.listActive(user.id()).stream()
        .map(session -> SessionView.of(session, user.sessionId()))
        .toList();
  }

  @DeleteMapping("/{sessionId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(
      summary = "Thu hồi một phiên của mình (US-07)",
      description = "Phiên của người khác trả 404, không xác nhận là nó tồn tại.")
  void revoke(@PathVariable UUID sessionId, JwtAuthenticationToken authentication) {
    if (!sessions.revokeOwn(CurrentUser.of(authentication).id(), sessionId)) {
      throw new ApiException(ErrorCode.NOT_FOUND);
    }
  }
}
