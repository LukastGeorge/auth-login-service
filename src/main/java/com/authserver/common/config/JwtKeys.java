package com.authserver.common.config;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.security.converter.RsaKeyConverters;

/**
 * Bộ khoá JWT: một khoá riêng để ký, cộng các khoá công khai cũ để kiểm token đã phát trước khi
 * thay khoá.
 *
 * <p>{@code kid} là dấu vân tay của khoá (RFC 7638), nên không phải đặt tay và không thể trùng.
 */
public final class JwtKeys {

  private static final Logger log = LoggerFactory.getLogger(JwtKeys.class);
  private static final int MIN_BITS = 2048;

  private final RSAKey signingKey;
  private final JWKSet all;

  private JwtKeys(RSAKey signingKey, List<JWK> previous) {
    this.signingKey = signingKey;
    var keys = new ArrayList<JWK>(List.of(signingKey));
    keys.addAll(previous);
    this.all = new JWKSet(keys);
  }

  static JwtKeys load(JwtProperties properties) {
    var previous =
        properties.previousPublicKeys().stream()
            .map(pem -> (JWK) toJwk(read(pem, RsaKeyConverters.x509()::convert), null))
            .toList();
    if (properties.privateKey() != null) {
      var key = (RSAPrivateCrtKey) read(properties.privateKey(), RsaKeyConverters.pkcs8()::convert);
      return new JwtKeys(toJwk(publicKeyOf(key), key), previous);
    }
    if (!properties.allowGeneratedKey()) {
      // Không âm thầm tự sinh khoá: nhiều instance sẽ có khoá khác nhau và từ chối token của nhau
      throw new IllegalStateException(
          "Thiếu khoá ký JWT. Đặt JWT_PRIVATE_KEY, hoặc JWT_ALLOW_GENERATED_KEY=true nếu chỉ chạy thử.");
    }
    log.warn(
        "Dùng khoá ký JWT tự sinh: khởi động lại là access token cũ mất hiệu lực. Chỉ dùng khi chạy thử.");
    return new JwtKeys(generate(), previous);
  }

  String signingKeyId() {
    return signingKey.getKeyID();
  }

  JWKSet all() {
    return all;
  }

  /** Chỉ phần công khai, an toàn để công bố. */
  public JWKSet publicKeys() {
    return all.toPublicJWKSet();
  }

  private static RSAKey generate() {
    try {
      var generator = KeyPairGenerator.getInstance("RSA");
      generator.initialize(MIN_BITS);
      var pair = generator.generateKeyPair();
      return toJwk((RSAPublicKey) pair.getPublic(), (RSAPrivateCrtKey) pair.getPrivate());
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  private static RSAPublicKey publicKeyOf(RSAPrivateCrtKey key) {
    try {
      var spec = new RSAPublicKeySpec(key.getModulus(), key.getPublicExponent());
      return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(spec);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  private static RSAKey toJwk(RSAPublicKey publicKey, RSAPrivateCrtKey privateKey) {
    if (publicKey.getModulus().bitLength() < MIN_BITS) {
      throw new IllegalStateException("Khoá JWT phải từ " + MIN_BITS + " bit trở lên");
    }
    try {
      var builder =
          new RSAKey.Builder(publicKey)
              .keyUse(KeyUse.SIGNATURE)
              .algorithm(JWSAlgorithm.RS256)
              .keyIDFromThumbprint();
      return (privateKey == null ? builder : builder.privateKey(privateKey)).build();
    } catch (JOSEException e) {
      throw new IllegalStateException(e);
    }
  }

  private static <T> T read(
      Resource pem, java.util.function.Function<java.io.InputStream, T> converter) {
    try (var input = pem.getInputStream()) {
      return converter.apply(input);
    } catch (IOException | RuntimeException e) {
      // Không kèm lỗi gốc: thông báo của nó chứa nguyên giá trị cấu hình. Quên tiền tố "base64:" là
      // khoá
      // riêng bị in ra log (threat model 3.6).
      throw new IllegalStateException(
          "Không đọc được khoá JWT ("
              + e.getClass().getSimpleName()
              + "). Cần PEM dạng \"file:/đường/dẫn\" hoặc \"base64:<nội dung>\".");
    }
  }
}
