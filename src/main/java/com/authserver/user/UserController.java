package com.authserver.user;

import com.authserver.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Tài khoản của người đang đăng nhập. */
@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "me")
class UserController {

  private final UserService users;

  UserController(UserService users) {
    this.users = users;
  }

  @GetMapping
  @Operation(summary = "Thông tin tài khoản (US-08)")
  UserProfile me(JwtAuthenticationToken authentication) {
    return UserProfile.of(users.get(CurrentUser.of(authentication).id()));
  }
}
