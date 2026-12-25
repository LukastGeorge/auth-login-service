package com.authserver.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.support.IntegrationTest;
import org.junit.jupiter.api.Test;

/** Mô hình lỗi chung (docs/03-design.md mục 3.4, NFR-06, NFR-16). */
class ErrorHandlingTests extends IntegrationTest {

  @Test
  void unknownPathReturnsProblemDetailWithRequestId() {
    var response = api.get("/api/v1/khong-co");

    assertThat(response.status()).isEqualTo(401);
    assertThat(response.header("Content-Type")).startsWith("application/problem+json");
    assertThat(response.code()).isEqualTo("UNAUTHORIZED");
    assertThat(response.json().path("instance").asString()).isEqualTo("/api/v1/khong-co");
    assertThat(response.json().path("requestId").asString())
        .isNotBlank()
        .isEqualTo(response.header("X-Request-Id"));
  }

  @Test
  void clientCannotChooseRequestId() {
    var response = api.get("/api/v1/khong-co", "X-Request-Id", "gia-mao");

    assertThat(response.header("X-Request-Id")).isNotEqualTo("gia-mao");
  }

  @Test
  void malformedJsonIsValidationErrorWithoutInternalDetails() {
    var response = api.post("/api/v1/auth/register", "{\"email\": ");

    assertThat(response.status()).isEqualTo(400);
    assertThat(response.code()).isEqualTo("VALIDATION_ERROR");
    assertThat(response.raw().body()).doesNotContainIgnoringCase("jackson", "exception");
  }

  @Test
  void errorPageCannotBeCalledDirectly() {
    assertThat(api.get("/error").status()).isEqualTo(401);
  }
}
