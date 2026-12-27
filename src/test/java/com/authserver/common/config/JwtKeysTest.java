package com.authserver.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.platform.commons.util.ExceptionUtils;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ProtocolResolver;
import org.springframework.core.io.support.SpringFactoriesLoader;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

/** Nạp khoá ký JWT từ cấu hình và thay khoá không làm hỏng token đang dùng (ADR 0003). */
class JwtKeysTest {

  @EnableConfigurationProperties(JwtProperties.class)
  @Import(JwtConfig.class)
  static class Config {
    @Bean
    Clock clock() {
      return Clock.systemUTC();
    }
  }

  private final ApplicationContextRunner app =
      new ApplicationContextRunner()
          // Ứng dụng thật tự có bộ đọc "base64:"; ApplicationContextRunner thì phải thêm vào
          .withInitializer(context ->
              SpringFactoriesLoader.forDefaultResourceLocation()
                  .load(ProtocolResolver.class)
                  .forEach(context::addProtocolResolver))
          .withUserConfiguration(Config.class)
          .withPropertyValues("app.jwt.issuer=test", "app.jwt.access-token-ttl=15m");

  private static RSAKey newKey(int bits) throws Exception {
    return new RSAKeyGenerator(bits, true).generate();
  }

  /** Dạng {@code base64:...} như khi đặt bằng biến môi trường. */
  private static String pem(String type, Key key) {
    var body = Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(key.getEncoded());
    var pem = "-----BEGIN %s-----\n%s\n-----END %s-----\n".formatted(type, body, type);
    return "base64:" + Base64.getEncoder().encodeToString(pem.getBytes(StandardCharsets.UTF_8));
  }

  private static String sign(JwtEncoder encoder) {
    var now = Instant.now();
    var claims =
        JwtClaimsSet.builder()
            .issuer("test")
            .subject("an")
            .issuedAt(now)
            .expiresAt(now.plus(Duration.ofMinutes(5)))
            .build();
    var header = JwsHeader.with(SignatureAlgorithm.RS256).build();
    return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }

  @Test
  void missingKeyStopsStartup() {
    app.withPropertyValues("app.jwt.private-key=")
        .run(context ->
            assertThat(context)
                .hasFailed()
                .getFailure()
                .rootCause()
                .hasMessageContaining("Thiếu khoá ký JWT"));
  }

  @Test
  void configuredKeySignsAndVerifies() throws Exception {
    var key = newKey(2048);
    app.withPropertyValues("app.jwt.private-key=" + pem("PRIVATE KEY", key.toPrivateKey()))
        .run(context -> {
          var token = sign(context.getBean(JwtEncoder.class));
          var jwt = context.getBean(JwtDecoder.class).decode(token);
          assertThat(jwt.getHeaders()).containsEntry("kid", key.computeThumbprint().toString());
        });
  }

  @Test
  void tokenSignedBeforeRotationStaysValidAfterwards() throws Exception {
    var oldKey = newKey(2048);
    var newKey = newKey(2048);
    var oldToken = new String[1];
    app.withPropertyValues("app.jwt.private-key=" + pem("PRIVATE KEY", oldKey.toPrivateKey()))
        .run(context -> oldToken[0] = sign(context.getBean(JwtEncoder.class)));

    app.withPropertyValues(
            "app.jwt.private-key=" + pem("PRIVATE KEY", newKey.toPrivateKey()),
            "app.jwt.previous-public-keys=" + pem("PUBLIC KEY", oldKey.toPublicKey()))
        .run(context -> {
          var decoder = context.getBean(JwtDecoder.class);
          assertThat(decoder.decode(oldToken[0]).getSubject()).isEqualTo("an");
          var fresh = decoder.decode(sign(context.getBean(JwtEncoder.class)));
          assertThat(fresh.getHeaders())
              .containsEntry("kid", newKey.computeThumbprint().toString());
          var keys = context.getBean(JwtKeys.class).publicKeys().getKeys();
          assertThat(keys).hasSize(2).noneMatch(jwk -> jwk.isPrivate());
        });
  }

  @Test
  void weakKeyIsRejected() throws Exception {
    var weak = newKey(1024);
    app.withPropertyValues("app.jwt.private-key=" + pem("PRIVATE KEY", weak.toPrivateKey()))
        .run(context ->
            assertThat(context).hasFailed().getFailure().rootCause().hasMessageContaining("2048"));
  }

  @Test // Threat model 3.6: quên tiền tố "base64:" không được làm khoá riêng lọt vào log
  void unreadableKeyIsNotPrintedInError() throws Exception {
    var withoutPrefix =
        pem("PRIVATE KEY", newKey(2048).toPrivateKey()).substring("base64:".length());
    app.withPropertyValues("app.jwt.private-key=" + withoutPrefix)
        .run(context ->
            assertThat(context)
                .getFailure()
                .hasStackTraceContaining("Không đọc được khoá JWT")
                .extracting(ExceptionUtils::readStackTrace)
                .asString()
                .doesNotContain(withoutPrefix.substring(0, 60)));
  }
}
