package com.authserver.admin;

import com.authserver.common.security.CurrentUser;
import com.authserver.common.web.ClientInfo;
import com.authserver.common.web.PageResponse;
import com.authserver.user.AccountStatus;
import com.authserver.user.Role;
import com.authserver.user.UserFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * API quản trị. Vai trò được kiểm hai lớp: theo URL trong SecurityConfig và bằng
 * {@code @PreAuthorize} ở đây, để sửa nhầm một chỗ vẫn còn chỗ kia chặn (threat model 3.5).
 */
@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "admin")
class AdminController {

  private final AdminService admin;

  AdminController(AdminService admin) {
    this.admin = admin;
  }

  @GetMapping
  @Operation(summary = "Danh sách người dùng, mới nhất trước (US-14)")
  PageResponse<AdminUserView> list(
      @RequestParam(required = false)
          @Size(max = 254, message = "Dài tối đa 254 ký tự")
          @Pattern(regexp = "\\P{Cntrl}*", message = "Chứa ký tự không hợp lệ")
          String email,
      @RequestParam(required = false) AccountStatus status,
      @RequestParam(required = false) Role role,
      @RequestParam(defaultValue = "0")
          @Min(value = 0, message = "Số trang từ 0")
          @Max(value = 1_000_000, message = "Số trang quá lớn")
          int page,
      @RequestParam(defaultValue = "20")
          @Min(value = 1, message = "Mỗi trang từ 1 tới 100")
          @Max(value = 100, message = "Mỗi trang từ 1 tới 100")
          int size) {
    return admin.list(new UserFilter(email, status, role), page, size);
  }

  @PostMapping("/{userId}/lock")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(
      summary = "Khoá tài khoản (US-15)",
      description = "Thu hồi mọi phiên của người bị khoá. Gọi lại vẫn trả 204.")
  void lock(
      @PathVariable UUID userId, JwtAuthenticationToken authentication, HttpServletRequest http) {
    admin.lock(CurrentUser.of(authentication).id(), userId, ClientInfo.of(http));
  }

  @PostMapping("/{userId}/unlock")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(
      summary = "Mở khoá tài khoản (US-15)",
      description = "Gỡ cả khoá của admin lẫn khoá tạm. Gọi lại vẫn trả 204.")
  void unlock(
      @PathVariable UUID userId, JwtAuthenticationToken authentication, HttpServletRequest http) {
    admin.unlock(CurrentUser.of(authentication).id(), userId, ClientInfo.of(http));
  }

  @PutMapping("/{userId}/role")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Đổi vai trò (US-16)", description = "Thu hồi mọi phiên của người được đổi.")
  void changeRole(
      @PathVariable UUID userId,
      @Valid @RequestBody ChangeRoleRequest request,
      JwtAuthenticationToken authentication,
      HttpServletRequest http) {
    admin.changeRole(
        CurrentUser.of(authentication).id(), userId, request.role(), ClientInfo.of(http));
  }
}
