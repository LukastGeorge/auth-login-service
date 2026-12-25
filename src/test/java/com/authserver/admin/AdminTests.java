package com.authserver.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.support.ApiClient.Response;
import com.authserver.support.ApiClient.Tokens;
import com.authserver.support.IntegrationTest;
import com.nimbusds.jwt.SignedJWT;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** US-14 Xem người dùng, US-15 Khoá/mở khoá, US-16 Đổi vai trò. */
class AdminTests extends IntegrationTest {

  private static final String ADMIN = "admin@example.com";
  private static final String USER = "an@example.com";

  private Tokens admin;
  private Tokens user;

  @BeforeEach
  void signInBoth() {
    admin = signUpAdmin(ADMIN);
    user = signUp(USER);
  }

  private Response act(Tokens caller, String userId, String action) {
    return api.post("/api/v1/admin/users/" + userId + "/" + action, null, caller.bearer());
  }

  private Response changeRole(Tokens caller, String userId, String role) {
    return api.send(
        "PUT", "/api/v1/admin/users/" + userId + "/role", Map.of("role", role), caller.bearer());
  }

  private Response list(String query) {
    return api.get("/api/v1/admin/users" + query, admin.bearer());
  }

  private List<String> emails(String query) {
    var response = list(query);
    assertThat(response.status()).isEqualTo(200);
    return response
        .json()
        .path("content")
        .valueStream()
        .map(item -> item.path("email").asString())
        .toList();
  }

  @Test // AC-14.2: từng endpoint
  void userRoleIsForbiddenEverywhere() {
    var target = userId(ADMIN);

    assertThat(
            List.of(
                api.get("/api/v1/admin/users", user.bearer()),
                act(user, target, "lock"),
                act(user, target, "unlock"),
                changeRole(user, userId(USER), "ADMIN")))
        .allSatisfy(response -> {
          assertThat(response.status()).isEqualTo(403);
          assertThat(response.code()).isEqualTo("FORBIDDEN");
        });
    assertThat(api.get("/api/v1/admin/users").status()).isEqualTo(401);
  }

  @Test // AC-14.1
  void listIsPagedNewestFirstWithoutSensitiveFields() {
    signUp("binh@example.com");

    var first = list("?size=2").json();

    assertThat(first.propertyNames())
        .containsExactlyInAnyOrder("content", "page", "size", "totalElements", "totalPages");
    assertThat(first.path("totalElements").asInt()).isEqualTo(3);
    assertThat(first.path("totalPages").asInt()).isEqualTo(2);
    assertThat(first.at("/content/0").propertyNames())
        .containsExactlyInAnyOrder(
            "id", "email", "role", "status", "emailVerified", "lockedUntil", "createdAt");
    assertThat(emails("?size=2")).containsExactly("binh@example.com", USER);
    assertThat(emails("?size=2&page=1")).containsExactly(ADMIN);
  }

  @Test // AC-14.1
  void listFiltersByEmailRoleAndStatus() {
    signUp("a_b@example.com");
    signUp("temp@example.com");
    signUp("locked@example.com");
    jdbc.sql("UPDATE users SET email_verified = true WHERE email = ?").param(USER).update();
    jdbc.sql(
            "UPDATE users SET locked_until = now() + interval '5 minutes' WHERE email LIKE 'temp%'")
        .update();
    jdbc.sql("UPDATE users SET admin_locked_at = now() WHERE email LIKE 'locked%'").update();

    assertThat(emails("?email=AN@")).containsExactly(USER);
    assertThat(emails("?email=a_b")).containsExactly("a_b@example.com");
    assertThat(emails("?email=%25")).isEmpty(); // "%" là ký tự thường, không phải "mọi thứ"
    assertThat(emails("?role=ADMIN")).containsExactly(ADMIN);
    assertThat(emails("?status=ACTIVE")).containsExactly(USER);
    assertThat(emails("?status=TEMP_LOCKED")).containsExactly("temp@example.com");
    assertThat(emails("?status=ADMIN_LOCKED")).containsExactly("locked@example.com");
    assertThat(emails("?status=UNVERIFIED")).containsExactly("a_b@example.com", ADMIN);
    assertThat(emails("?status=UNVERIFIED&role=ADMIN&email=admin")).containsExactly(ADMIN);
  }

  @Test
  void invalidQueryParametersAreValidationErrors() {
    for (var query :
        List.of("page=-1", "page=99999999", "size=0", "size=101", "status=LA", "email=%00")) {
      var response = list("?" + query);

      assertThat(response.status()).as(query).isEqualTo(400);
      assertThat(response.json().at("/errors/0/field").asString())
          .isEqualTo(query.substring(0, query.indexOf('=')));
    }
  }

  @Test // AC-15.1
  void lockEndsSessionsAndBlocksLogin() {
    assertThat(act(admin, userId(USER), "lock").status()).isEqualTo(204);
    assertThat(act(admin, userId(USER), "lock").status()).isEqualTo(204); // gọi lại vẫn 204

    assertThat(api.refresh(user).status()).isEqualTo(401);
    assertThat(api.login(USER, PASSWORD).status()).isEqualTo(423);
    assertThat(
            jdbc.sql("SELECT revoke_reason FROM sessions WHERE revoked_at IS NOT NULL")
                .query(String.class)
                .single())
        .isEqualTo("ADMIN_LOCKED");
  }

  @Test // AC-15.2
  void unlockRestoresPreviousStatus() {
    act(admin, userId(USER), "lock");
    assertThat(act(admin, userId(USER), "unlock").status()).isEqualTo(204);
    assertThat(emails("?status=UNVERIFIED")).contains(USER);
    assertThat(api.login(USER, PASSWORD).status()).isEqualTo(200);

    jdbc.sql("UPDATE users SET email_verified = true, locked_until = now() + interval '1 hour'")
        .update();
    act(admin, userId(USER), "lock");
    act(admin, userId(USER), "unlock"); // gỡ cả khoá tạm
    assertThat(emails("?status=ACTIVE")).containsExactly(USER);
  }

  @Test // AC-15.3, AC-16.2
  void adminCannotLockOrDemoteSelf() {
    var self = userId(ADMIN);

    assertThat(act(admin, self, "lock").code()).isEqualTo("SELF_MODIFICATION");
    assertThat(changeRole(admin, self, "USER").status()).isEqualTo(409);
    assertThat(changeRole(admin, self, "ADMIN").status()).isEqualTo(204); // không đổi gì
    assertThat(api.refresh(admin).status()).isEqualTo(200);
  }

  @Test // AC-16.1
  void roleChangeRevokesSessionsSoNextTokenHasNewRole() throws Exception {
    assertThat(changeRole(admin, userId(USER), "ADMIN").status()).isEqualTo(204);

    assertThat(api.refresh(user).status()).isEqualTo(401);
    var claims = SignedJWT.parse(signIn(USER).access()).getJWTClaimsSet();
    assertThat(claims.getStringListClaim("roles")).containsExactly("ADMIN");
  }

  @Test
  void unknownUserOrRoleIsRejected() {
    assertThat(act(admin, UUID.randomUUID().toString(), "lock").code()).isEqualTo("NOT_FOUND");
    assertThat(changeRole(admin, userId(USER), "ROOT").code()).isEqualTo("VALIDATION_ERROR");
  }

  @Test // Token cũ còn ghi ADMIN, nhưng database nói không còn là admin
  void demotedAdminCannotActWithOldToken() {
    var second = signUpAdmin("admin2@example.com");
    changeRole(admin, userId("admin2@example.com"), "USER");

    assertThat(act(second, userId(USER), "lock").code()).isEqualTo("FORBIDDEN");
    assertThat(changeRole(second, userId(ADMIN), "USER").status()).isEqualTo(403);
  }

  @Test // AC-16.2: luôn còn ít nhất một admin
  void twoAdminsDemotingEachOtherLeaveOneAdmin() throws Exception {
    var second = signUpAdmin("admin2@example.com");
    var firstId = userId(ADMIN);
    var secondId = userId("admin2@example.com");
    try (var pool = Executors.newFixedThreadPool(2)) {
      var statuses =
          pool.invokeAll(
              List.<Callable<Integer>>of(
                  () -> changeRole(admin, secondId, "USER").status(),
                  () -> changeRole(second, firstId, "USER").status()));
      assertThat(List.of(statuses.get(0).get(), statuses.get(1).get()))
          .containsExactlyInAnyOrder(204, 403);
    }
    assertThat(
            jdbc.sql("SELECT count(*) FROM users WHERE role = 'ADMIN'")
                .query(Integer.class)
                .single())
        .isEqualTo(1);
  }
}
