package com.authserver.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.authserver.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

/** US-13 Quản trị viên đầu tiên. */
class BootstrapAdminTests extends IntegrationTest {

  @Autowired private UserService users;
  @Autowired private PasswordEncoder passwordEncoder;

  private void start(String email, String password) {
    new BootstrapAdmin(new BootstrapAdminProperties(email, password), users, passwordEncoder)
        .run(null);
  }

  private int userCount() {
    return jdbc.sql("SELECT count(*) FROM users").query(Integer.class).single();
  }

  @Test // AC-13.1
  void createsActiveAdmin() {
    start(" Admin@Example.com ", PASSWORD);

    assertThat(jdbc.sql("SELECT * FROM users").query().singleRow())
        .containsEntry("email", "admin@example.com")
        .containsEntry("role", "ADMIN")
        .containsEntry("email_verified", true);
    var tokens = signIn("admin@example.com");
    assertThat(api.get("/api/v1/admin/users", tokens.bearer()).status()).isEqualTo(200);
  }

  @Test // AC-13.2
  void doesNothingWhenNotConfiguredOrAlreadyExists() {
    start("", "");
    start(null, null);
    assertThat(userCount()).isZero();

    start("admin@example.com", PASSWORD);
    start("admin@example.com", "Mat-khau-khac"); // khởi động lại không ghi đè mật khẩu
    assertThat(userCount()).isEqualTo(1);
    assertThat(api.login("admin@example.com", PASSWORD).status()).isEqualTo(200);
  }

  @Test
  void weakPasswordStopsStartupWithoutPrintingIt() {
    assertThatThrownBy(() -> start("admin@example.com", "ngan123"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ADMIN_PASSWORD")
        .hasMessageNotContaining("ngan123");
    assertThat(userCount()).isZero();
  }
}
