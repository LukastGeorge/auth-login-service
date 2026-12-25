package com.authserver.ratelimit;

import com.authserver.common.error.ApiException;
import com.authserver.common.web.ClientInfo;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Giới hạn theo IP. Là filter để chặn trước khi đọc body và chạy bcrypt. Giới hạn theo email thì
 * controller gọi {@link RateLimitService}, vì phải đọc body mới biết email.
 */
class RateLimitFilter extends OncePerRequestFilter {

  private static final Map<String, RateLimitRule> RULES =
      Map.of(
          "/api/v1/auth/login", RateLimitRule.LOGIN_IP,
          "/api/v1/auth/register", RateLimitRule.REGISTER_IP,
          "/api/v1/auth/forgot-password", RateLimitRule.FORGOT_PASSWORD_IP,
          "/api/v1/auth/resend-verification", RateLimitRule.RESEND_VERIFICATION_IP);

  private final RateLimitService rateLimits;
  private final HandlerExceptionResolver resolver;

  RateLimitFilter(RateLimitService rateLimits, HandlerExceptionResolver resolver) {
    this.rateLimits = rateLimits;
    this.resolver = resolver;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !"POST".equals(request.getMethod()) || !RULES.containsKey(request.getServletPath());
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    var ip = ClientInfo.of(request).ip();
    try {
      rateLimits.check(
          RULES.get(request.getServletPath()), ip == null ? "unknown" : ip.getHostAddress());
    } catch (ApiException e) {
      resolver.resolveException(request, response, null, e);
      return;
    }
    chain.doFilter(request, response);
  }
}
