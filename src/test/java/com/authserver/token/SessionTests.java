package com.authserver.token;

import static com.authserver.support.ApiClient.tokens;
import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.support.ApiClient.Response;
import com.authserver.support.ApiClient.Tokens;
import com.authserver.support.IntegrationTest;
import com.nimbusds.jwt.SignedJWT;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** US-07 Quản lý phiên. */
class SessionTests extends IntegrationTest {

  private static final String EMAIL = "an@example.com";

  private Tokens phone;
  private Tokens laptop;

  @BeforeEach
  void signInOnTwoDevices() {
    api.register(EMAIL, PASSWORD);
    phone = signInFrom("Dien-thoai");
    laptop = signInFrom("May-tinh");
  }

  private Tokens signInFrom(String userAgent) {
    return tokens(
        api.post(
            "/api/v1/auth/login",
            Map.of("email", EMAIL, "password", PASSWORD),
            "User-Agent",
            userAgent));
  }

  private static String sid(Tokens tokens) throws Exception {
    return SignedJWT.parse(tokens.access()).getJWTClaimsSet().getStringClaim("sid");
  }

  private Response revoke(String sessionId, Tokens caller) {
    return api.send("DELETE", "/api/v1/me/sessions/" + sessionId, null, caller.bearer());
  }

  @Test // AC-07.1
  void listShowsDevicesAndMarksCurrentOne() throws Exception {
    signUp("binh@example.com"); // phiên của người khác không được hiện

    var list = api.get("/api/v1/me/sessions", phone.bearer()).json();

    assertThat(list.size()).isEqualTo(2);
    assertThat(list.get(0).propertyNames())
        .containsExactlyInAnyOrder("id", "userAgent", "ip", "createdAt", "lastUsedAt", "current");
    assertThat(list.get(0).path("userAgent").asString()).isEqualTo("May-tinh"); // mới nhất trước
    assertThat(list.get(0).path("current").asBoolean()).isFalse();
    assertThat(list.get(1).path("id").asString()).isEqualTo(sid(phone));
    assertThat(list.get(1).path("current").asBoolean()).isTrue();
    assertThat(list.get(1).path("ip").asString()).isNotBlank();
  }

  @Test
  void listHidesRevokedAndIdleSessions() {
    api.post("/api/v1/auth/logout", null, laptop.cookie());
    assertThat(api.get("/api/v1/me/sessions", phone.bearer()).json().size()).isEqualTo(1);

    clock.advance(Duration.ofDays(8)); // refresh token của điện thoại đã hết hạn
    var fresh = signInFrom("May-moi");
    assertThat(api.get("/api/v1/me/sessions", fresh.bearer()).json().size()).isEqualTo(1);
  }

  @Test // AC-07.2
  void revokingOtherDeviceKeepsCurrentOne() throws Exception {
    assertThat(revoke(sid(laptop), phone).status()).isEqualTo(204);

    assertThat(api.refresh(laptop).status()).isEqualTo(401);
    assertThat(api.refresh(phone).status()).isEqualTo(200);
  }

  @Test // AC-07.3
  void otherUsersSessionLooksNonExistent() throws Exception {
    var stranger = signUp("binh@example.com");

    var response = revoke(sid(phone), stranger);

    assertThat(response.status()).isEqualTo(404);
    assertThat(response.code()).isEqualTo("NOT_FOUND");
    assertThat(revoke(UUID.randomUUID().toString(), stranger).code()).isEqualTo("NOT_FOUND");
    assertThat(api.refresh(phone).status()).isEqualTo(200);
  }

  @Test
  void malformedSessionIdIsValidationError() {
    var response = revoke("khong-phai-uuid", phone);

    assertThat(response.code()).isEqualTo("VALIDATION_ERROR");
    assertThat(response.json().at("/errors/0/field").asString()).isEqualTo("sessionId");
  }
}
