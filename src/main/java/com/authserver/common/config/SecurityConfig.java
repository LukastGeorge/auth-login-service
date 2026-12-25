package com.authserver.common.config;

import com.authserver.common.error.SecurityProblemHandler;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Cấu hình bảo mật.
 *
 * <p>Nguyên tắc "đóng mặc định": chỉ mở những đường dẫn đã có trong thiết kế; mọi đường dẫn khác bị
 * từ chối cho tới khi issue tương ứng mở nó ra một cách có chủ đích. Cấu hình JWT (resource server)
 * sẽ được thêm cùng tính năng đăng nhập (ADR 0003).
 */
@Configuration
public class SecurityConfig {

  private static final int BCRYPT_COST = 12;

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityProblemHandler problems)
      throws Exception {
    http
        // API không dùng HTTP session: danh tính đến từ access token ở mỗi request (NFR-11)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        // CSRF chỉ xảy ra khi trình duyệt tự gửi kèm danh tính. API nhận danh tính từ header
        // Authorization (trình duyệt không tự gửi); riêng cookie refresh có SameSite=Strict (ADR
        // 0004).
        // Ngoài /api vẫn giữ bảo vệ CSRF mặc định.
        .csrf(csrf -> csrf.ignoringRequestMatchers("/api/**"))
        .exceptionHandling(
            errors -> errors.authenticationEntryPoint(problems).accessDeniedHandler(problems))
        .authorizeHttpRequests(auth ->
            auth
                // Chuyển tiếp nội bộ tới trang lỗi; request từ ngoài gọi /error vẫn bị chặn
                .dispatcherTypeMatchers(DispatcherType.ERROR)
                .permitAll()
                // Health check cho docker compose / load balancer (US-19); không lộ chi tiết (xem
                // application.yml)
                .requestMatchers("/actuator/health")
                .permitAll()
                // Tài liệu API (US-19)
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
                .permitAll()
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/v1/auth/register",
                    "/api/v1/auth/verify-email",
                    "/api/v1/auth/resend-verification")
                .permitAll()
                .anyRequest()
                .denyAll());
    return http.build();
  }

  /**
   * bcrypt cost 12 (NFR-01): khoảng 0,2–0,3 giây mỗi lần băm, đủ chậm để dò mật khẩu rất tốn kém.
   */
  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder(BCRYPT_COST);
  }
}
