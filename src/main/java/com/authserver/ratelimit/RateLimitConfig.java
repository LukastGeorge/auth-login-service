package com.authserver.ratelimit;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Gắn {@link RateLimitFilter} vào filter chain. Spring Security tự áp dụng mọi bean {@code
 * Customizer<HttpSecurity>}, nên gói common không phải biết tới gói này (ADR 0006).
 */
@Configuration
class RateLimitConfig {

  @Bean
  Customizer<HttpSecurity> rateLimitCustomizer(
      RateLimitService rateLimits,
      @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
    // Sau CORS và header bảo mật (để phản hồi 429 cũng có), trước khi kiểm access token
    return http ->
        http.addFilterBefore(
            new RateLimitFilter(rateLimits, resolver), BearerTokenAuthenticationFilter.class);
  }
}
