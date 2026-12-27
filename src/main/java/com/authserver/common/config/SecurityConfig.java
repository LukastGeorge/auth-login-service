package com.authserver.common.config;

import com.authserver.common.error.SecurityProblemHandler;
import com.authserver.common.web.RequestIdFilter;
import jakarta.servlet.DispatcherType;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatchers;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Cấu hình bảo mật.
 *
 * <p>Nguyên tắc "đóng mặc định": chỉ mở những đường dẫn đã có trong thiết kế; mọi đường dẫn khác bị
 * từ chối cho tới khi issue tương ứng mở nó ra một cách có chủ đích.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

  private static final int BCRYPT_COST = 12;

  /** Endpoint không dùng access token. */
  private static final RequestMatcher PUBLIC_AUTH =
      RequestMatchers.anyOf(
          post("/api/v1/auth/register"),
          post("/api/v1/auth/verify-email"),
          post("/api/v1/auth/resend-verification"),
          post("/api/v1/auth/login"),
          post("/api/v1/auth/refresh"),
          post("/api/v1/auth/logout"),
          post("/api/v1/auth/forgot-password"),
          post("/api/v1/auth/reset-password"));

  private static RequestMatcher post(String path) {
    return PathPatternRequestMatcher.pathPattern(HttpMethod.POST, path);
  }

  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http, SecurityProblemHandler problems, JwtAuthenticationConverter jwtConverter)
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
        .cors(Customizer.withDefaults())
        // Kiểm chữ ký và hạn của access token ở mỗi request, không truy vấn database (NFR-10)
        .oauth2ResourceServer(server ->
            server
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter))
                .bearerTokenResolver(bearerTokenResolver())
                .authenticationEntryPoint(problems)
                .accessDeniedHandler(problems))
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
                .requestMatchers(PUBLIC_AUTH)
                .permitAll()
                // Khoá công khai cho dịch vụ khác (US-18)
                .requestMatchers(HttpMethod.GET, "/.well-known/jwks.json")
                .permitAll()
                .requestMatchers("/api/v1/admin/**")
                .hasRole("ADMIN")
                // Cần access token hợp lệ, vai trò nào cũng được
                .requestMatchers("/api/v1/me", "/api/v1/me/**", "/api/v1/auth/logout-all")
                .authenticated()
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

  /**
   * Bỏ qua header Authorization ở endpoint công khai. Client thường gắn access token vào mọi
   * request; nếu không bỏ qua thì token hết hạn sẽ làm hỏng chính request đăng nhập lại.
   */
  private static BearerTokenResolver bearerTokenResolver() {
    var header = new DefaultBearerTokenResolver();
    return request -> PUBLIC_AUTH.matches(request) ? null : header.resolve(request);
  }

  /** Chỉ các trang trong danh sách được gọi API từ trình duyệt (threat model 3.3). */
  @Bean
  CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
    var cors = new CorsConfiguration();
    cors.setAllowedOrigins(properties.allowedOrigins());
    cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
    cors.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));
    cors.setExposedHeaders(List.of(RequestIdFilter.HEADER, HttpHeaders.RETRY_AFTER));
    cors.setAllowCredentials(true); // cho phép gửi kèm cookie refresh
    var source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/api/**", cors);
    return source;
  }
}
