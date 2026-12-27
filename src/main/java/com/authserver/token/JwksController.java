package com.authserver.token;

import com.authserver.common.config.JwtKeys;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Duration;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Công bố khoá công khai để dịch vụ khác tự kiểm access token (US-18). */
@RestController
@Tag(name = "public")
class JwksController {

  private final Map<String, Object> publicKeys;

  JwksController(JwtKeys keys) {
    this.publicKeys = keys.publicKeys().toJSONObject();
  }

  @GetMapping("/.well-known/jwks.json")
  @Operation(summary = "Khoá công khai để kiểm access token (US-18)")
  ResponseEntity<Map<String, Object>> jwks() {
    // Cho lưu tạm 5 phút: giảm tải, mà khi thay khoá thì dịch vụ khác vẫn thấy khoá mới khá nhanh
    return ResponseEntity.ok()
        .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
        .body(publicKeys);
  }
}
