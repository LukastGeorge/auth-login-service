package com.authserver.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Cấu hình bảo mật khung (Sprint 0).
 *
 * <p>Nguyên tắc "đóng mặc định": chỉ mở những đường dẫn công khai đã có trong thiết kế; mọi đường
 * dẫn khác bị từ chối cho tới khi issue tương ứng mở nó ra một cách có chủ đích. Cấu hình JWT
 * (resource server) sẽ được thêm ở issue #3 (ADR 0003).
 */
@Configuration
public class SecurityConfig {

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http
        // API không dùng HTTP session: danh tính đến từ access token ở mỗi request (NFR-11)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth ->
            auth
                // Health check cho docker compose / load balancer (US-19); không lộ chi tiết (xem
                // application.yml)
                .requestMatchers("/actuator/health")
                .permitAll()
                // Tài liệu API (US-19)
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
                .permitAll()
                .anyRequest()
                .denyAll());
    return http.build();
  }
}
