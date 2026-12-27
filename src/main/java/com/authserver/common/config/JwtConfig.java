package com.authserver.common.config;

import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.SecurityContext;
import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

/** Ký và kiểm access token bằng RS256 (ADR 0003). */
@Configuration
class JwtConfig {

  @Bean
  JwtKeys jwtKeys(JwtProperties properties) {
    return JwtKeys.load(properties);
  }

  @Bean
  JwtEncoder jwtEncoder(JwtKeys keys) {
    var encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(keys.all()));
    // Trong lúc thay khoá có nhiều khoá RS256; luôn ký bằng khoá hiện tại
    encoder.setJwkSelector(candidates ->
        candidates.stream()
            .filter(key -> keys.signingKeyId().equals(key.getKeyID()))
            .findFirst()
            .orElseThrow());
    return encoder;
  }

  @Bean
  JwtDecoder jwtDecoder(JwtKeys keys, JwtProperties properties, Clock clock) {
    // Chỉ chấp nhận RS256, không tin header "alg" của token. Nếu tin, kẻ tấn công đổi alg thành
    // "none"
    // hoặc "HS256" (dùng khoá công khai làm khoá bí mật) là tự tạo được token (AC-18.2).
    var decoder =
        NimbusJwtDecoder.withJwkSource(new ImmutableJWKSet<SecurityContext>(keys.publicKeys()))
            .jwsAlgorithm(SignatureAlgorithm.RS256)
            .build();
    // Mặc định Spring cho lệch 60 giây; ở đây nơi ký và nơi kiểm là một nên không cần
    var timestamps = new JwtTimestampValidator(Duration.ZERO);
    timestamps.setClock(clock);
    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(
            timestamps, new JwtIssuerValidator(properties.issuer())));
    return decoder;
  }

  /** Claim {@code roles: ["ADMIN"]} thành quyền {@code ROLE_ADMIN} của Spring Security. */
  @Bean
  JwtAuthenticationConverter jwtAuthenticationConverter() {
    var authorities = new JwtGrantedAuthoritiesConverter();
    authorities.setAuthoritiesClaimName("roles");
    authorities.setAuthorityPrefix("ROLE_");
    var converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(authorities);
    return converter;
  }
}
