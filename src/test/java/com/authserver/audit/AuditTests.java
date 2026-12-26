package com.authserver.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.authserver.common.web.ClientInfo;
import com.authserver.support.ApiClient;
import com.authserver.support.ApiClient.Response;
import com.authserver.support.ApiClient.Tokens;
import com.authserver.support.IntegrationTest;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

/** US-17 Nhật ký bảo mật. */
class AuditTests extends IntegrationTest {

  private static final String EMAIL = "an@example.com";
  private static final String ADMIN = "admin@example.com";
  private static final String NEW_PASSWORD = "Mat-khau-moi-2";
  private static final String[] AGENT = {"User-Agent", "Firefox/200 (test)"};

  @Autowired private AuditService audit;
  @Autowired private TransactionTemplate transaction;

  /** Các sự kiện của một người, cũ nhất trước. */
  private List<String> events(String email) {
    return jdbc.sql(
            "SELECT event_type FROM audit_logs WHERE user_id = ?::uuid ORDER BY created_at, id")
        .param(userId(email))
        .query(String.class)
        .list();
  }

  private String details(String eventType, String key) {
    return jdbc.sql("SELECT details ->> ? FROM audit_logs WHERE event_type = ?")
        .param(key)
        .param(eventType)
        .query(String.class)
        .single();
  }

  private void clearLogs() {
    jdbc.sql("TRUNCATE audit_logs").update();
  }

  private Response search(Tokens admin, String query) {
    return api.get("/api/v1/admin/audit-logs" + query, admin.bearer());
  }

  private static List<String> types(Response response) {
    assertThat(response.status()).as(response.raw().body()).isEqualTo(200);
    return response
        .json()
        .path("content")
        .valueStream()
        .map(item -> item.path("eventType").asString())
        .toList();
  }

  @Test // AC-17.1: đăng ký, xác minh, đăng nhập, đổi và đặt lại mật khẩu
  void accountLifecycleIsRecorded() {
    api.register(EMAIL, PASSWORD);
    api.post("/api/v1/auth/verify-email", Map.of("token", mailbox.latestToken(EMAIL)));
    api.register(EMAIL, PASSWORD); // email đã tồn tại: không phải một lần đăng ký
    var tokens = signIn(EMAIL);
    api.post(
        "/api/v1/me/change-password",
        Map.of("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD),
        tokens.bearer());
    api.post("/api/v1/auth/forgot-password", Map.of("email", EMAIL));
    var reset =
        api.post(
            "/api/v1/auth/reset-password",
            Map.of("token", mailbox.latestToken(EMAIL), "newPassword", PASSWORD));

    assertThat(reset.status()).isEqualTo(204);
    assertThat(events(EMAIL))
        .containsExactly(
            "REGISTERED",
            "EMAIL_VERIFIED",
            "LOGIN_SUCCEEDED",
            "PASSWORD_CHANGED",
            "PASSWORD_RESET");
  }

  @Test // AC-17.1: thời điểm, IP, user-agent
  void eventCarriesTimeAndDevice() {
    api.register(EMAIL, PASSWORD);
    clearLogs();

    api.post("/api/v1/auth/login", Map.of("email", EMAIL, "password", PASSWORD), AGENT);

    var row =
        jdbc.sql("SELECT user_id::text, host(ip) AS ip, user_agent, created_at FROM audit_logs")
            .query()
            .singleRow();
    assertThat(row)
        .containsEntry("user_id", userId(EMAIL))
        .containsEntry("user_agent", "Firefox/200 (test)");
    assertThat(row.get("ip")).isIn("127.0.0.1", "::1");
    assertThat(row.get("created_at")).isNotNull();
  }

  @Test // AC-17.1: đăng nhập thất bại và khoá tạm
  void failedLoginsAndTemporaryLockAreRecorded() {
    api.register(EMAIL, PASSWORD);
    clearLogs();

    for (int i = 0; i < 5; i++) {
      api.login(EMAIL, "sai-mat-khau");
    }
    assertThat(api.login(EMAIL, PASSWORD).status()).isEqualTo(423);

    assertThat(events(EMAIL))
        .containsExactly(
            "LOGIN_FAILED",
            "LOGIN_FAILED",
            "LOGIN_FAILED",
            "LOGIN_FAILED",
            "LOGIN_FAILED",
            "ACCOUNT_TEMP_LOCKED",
            "LOGIN_FAILED");
    assertThat(
            jdbc.sql(
                    "SELECT details ->> 'reason' FROM audit_logs WHERE event_type = 'LOGIN_FAILED'"
                        + " ORDER BY id DESC LIMIT 2")
                .query(String.class)
                .list())
        .containsExactly("TEMP_LOCKED", "WRONG_PASSWORD");
  }

  @Test // Email không tồn tại: không có người dùng, chỉ giữ email đã che
  void unknownEmailIsRecordedMasked() {
    api.login("khong-co@example.com", PASSWORD);

    assertThat(details("LOGIN_FAILED", "reason")).isEqualTo("UNKNOWN_EMAIL");
    assertThat(details("LOGIN_FAILED", "email")).isEqualTo("k***@example.com");
    assertThat(
            jdbc.sql("SELECT count(*) FROM audit_logs WHERE user_id IS NULL")
                .query(Integer.class)
                .single())
        .isEqualTo(1);
  }

  @Test // AC-05.1
  void refreshTokenReuseIsRecordedOnce() {
    var first = signUp(EMAIL);
    api.refresh(first);
    clearLogs();

    api.refresh(first);
    api.refresh(first); // phiên đã bị thu hồi, không phát hiện thêm gì mới

    assertThat(events(EMAIL)).containsExactly("REFRESH_TOKEN_REUSE");
    assertThat(details("REFRESH_TOKEN_REUSE", "sessionId"))
        .isEqualTo(jdbc.sql("SELECT id::text FROM sessions").query(String.class).single());
  }

  @Test // AC-17.1: thao tác của admin, kèm người thao tác (threat model 3.5)
  void adminActionsRecordWhoDidIt() {
    var admin = signUpAdmin(ADMIN);
    signUp(EMAIL);
    var path = "/api/v1/admin/users/" + userId(EMAIL);
    clearLogs();

    for (var action : List.of("lock", "lock", "unlock", "unlock")) { // lặp lại thì không ghi thêm
      assertThat(api.post(path + "/" + action, null, admin.bearer()).status()).isEqualTo(204);
    }
    for (var role : List.of("ADMIN", "ADMIN")) {
      api.send("PUT", path + "/role", Map.of("role", role), admin.bearer());
    }

    assertThat(events(EMAIL))
        .containsExactly("ACCOUNT_ADMIN_LOCKED", "ACCOUNT_UNLOCKED", "ROLE_CHANGED");
    for (var type : events(EMAIL)) {
      assertThat(details(type, "adminId")).isEqualTo(userId(ADMIN));
    }
    assertThat(details("ROLE_CHANGED", "from")).isEqualTo("USER");
    assertThat(details("ROLE_CHANGED", "to")).isEqualTo("ADMIN");
  }

  @Test // AC-17.1: không chứa mật khẩu hay token
  void secretsNeverReachTheLog() {
    api.register(EMAIL, PASSWORD);
    var linkToken = mailbox.latestToken(EMAIL);
    api.post("/api/v1/auth/verify-email", Map.of("token", linkToken));
    api.login(EMAIL, "sai-mat-khau");
    var first = signIn(EMAIL);
    var second = ApiClient.tokens(api.refresh(first));
    api.refresh(first);

    var everything =
        String.join("\n", jdbc.sql("SELECT a::text FROM audit_logs a").query(String.class).list());

    assertThat(everything)
        .contains("REFRESH_TOKEN_REUSE")
        .doesNotContain(
            PASSWORD, "sai-mat-khau", linkToken, first.refresh(), second.refresh(), first.access())
        .doesNotContain(EMAIL);
  }

  @Test // Nhật ký và thay đổi cùng được lưu hoặc cùng bị huỷ
  void eventIsPartOfTheCallersTransaction() {
    var client = new ClientInfo(null, null);

    assertThatThrownBy(() -> audit.record(AuditEventType.LOGIN_FAILED, null, client))
        .isInstanceOf(IllegalTransactionStateException.class);
    transaction.executeWithoutResult(status -> {
      audit.record(AuditEventType.LOGIN_FAILED, null, client);
      status.setRollbackOnly();
    });

    assertThat(jdbc.sql("SELECT count(*) FROM audit_logs").query(Integer.class).single()).isZero();
  }

  @Test // AC-17.2: phân trang, mới nhất trước, đúng hợp đồng
  void searchIsPagedNewestFirst() {
    var admin = signUpAdmin(ADMIN);
    clearLogs();
    api.login("khong-co@example.com", PASSWORD);
    clock.advance(Duration.ofSeconds(1));
    signUp(EMAIL);

    var first = search(admin, "?size=2");

    assertThat(types(first)).containsExactly("LOGIN_SUCCEEDED", "REGISTERED");
    assertThat(first.json().path("totalElements").asInt()).isEqualTo(3);
    assertThat(first.json().path("totalPages").asInt()).isEqualTo(2);
    JsonNode item = first.json().at("/content/0");
    assertThat(item.propertyNames())
        .containsExactlyInAnyOrder(
            "id", "userId", "eventType", "ip", "userAgent", "details", "createdAt");
    assertThat(item.path("userId").asString()).isEqualTo(userId(EMAIL));
    assertThat(item.path("ip").asString()).isNotBlank();

    var last = search(admin, "?size=2&page=1");
    assertThat(types(last)).containsExactly("LOGIN_FAILED");
    assertThat(last.json().at("/content/0/userId").isNull()).isTrue();
    assertThat(last.json().at("/content/0/details/reason").asString()).isEqualTo("UNKNOWN_EMAIL");
  }

  @Test // AC-17.2: lọc theo người dùng, loại, khoảng thời gian
  void searchFilters() {
    var admin = signUpAdmin(ADMIN);
    clearLogs();
    signUp(EMAIL);
    clock.advance(Duration.ofMinutes(1));
    var boundary = clock.instant().truncatedTo(ChronoUnit.MILLIS);
    signIn(EMAIL);
    signIn(ADMIN);

    var an = "?userId=" + userId(EMAIL);
    assertThat(types(search(admin, an)))
        .containsExactly("LOGIN_SUCCEEDED", "LOGIN_SUCCEEDED", "REGISTERED");
    assertThat(types(search(admin, an + "&eventType=REGISTERED"))).containsExactly("REGISTERED");
    assertThat(types(search(admin, an + "&from=" + boundary))) // tính cả "from"
        .containsExactly("LOGIN_SUCCEEDED");
    assertThat(types(search(admin, "?to=" + boundary))) // không tính "to"
        .containsExactly("LOGIN_SUCCEEDED", "REGISTERED");
    assertThat(types(search(admin, "?userId=" + UUID.randomUUID()))).isEmpty();
  }

  @Test // AC-14.2
  void onlyAdminCanSearch() {
    var user = signUp(EMAIL);

    assertThat(search(user, "").code()).isEqualTo("FORBIDDEN");
    assertThat(api.get("/api/v1/admin/audit-logs").status()).isEqualTo(401);
  }

  @Test
  void invalidQueryParametersAreValidationErrors() {
    var admin = signUpAdmin(ADMIN);

    for (var query :
        List.of(
            "userId=1",
            "eventType=LA",
            "from=hom-qua",
            "from=-1000000000-01-01T00:00:00Z",
            "to=%2B1000000000-12-31T00:00:00Z",
            "page=-1",
            "size=101")) {
      var response = search(admin, "?" + query);

      assertThat(response.status()).as(query).isEqualTo(400);
      assertThat(response.json().at("/errors/0/field").asString())
          .isEqualTo(query.substring(0, query.indexOf('=')));
    }
  }
}
