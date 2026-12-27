package com.authserver;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.support.IntegrationTest;
import org.junit.jupiter.api.Test;

/**
 * Kiểm tra khung ứng dụng: khởi động được với PostgreSQL/Redis thật, health mở công khai, còn đường
 * dẫn chưa được thiết kế thì bị từ chối (đóng mặc định).
 */
class AuthServerApplicationTests extends IntegrationTest {

  @Test
  void healthIsPublicAndUp() {
    var response = api.get("/actuator/health");

    assertThat(response.status()).isEqualTo(200);
    assertThat(response.json().path("status").asString()).isEqualTo("UP");
    // show-details: never → không lộ tên thành phần bên trong
    assertThat(response.raw().body()).doesNotContain("db", "redis");
  }

  @Test
  void unknownPathIsDeniedByDefault() {
    assertThat(api.get("/api/v1/anything").status()).isIn(401, 403);
  }

  @Test
  void otherActuatorEndpointsAreNotExposed() {
    assertThat(api.get("/actuator/env").status()).isIn(401, 403, 404);
  }
}
