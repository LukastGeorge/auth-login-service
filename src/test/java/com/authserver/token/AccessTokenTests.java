package com.authserver.token;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.support.IntegrationTest;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** US-18 và các đòn giả mạo access token (AC-18.2, threat model 3.2). */
class AccessTokenTests extends IntegrationTest {

  /** Đường dẫn không tồn tại: token hợp lệ nhận 403, token không hợp lệ nhận 401. */
  private static final String PROBE = "/api/v1/khong-co";

  private String token;
  private RSAKey publicKey;

  @BeforeEach
  void signInAndFetchKey() throws Exception {
    token = signUp("an@example.com").access();
    publicKey =
        JWKSet.parse(api.get("/.well-known/jwks.json").raw().body())
            .getKeys()
            .getFirst()
            .toRSAKey();
  }

  private int statusWith(String accessToken) {
    return api.get(PROBE, "Authorization", "Bearer " + accessToken).status();
  }

  /** Các claim của token thật, nhưng tự nâng quyền lên ADMIN. */
  private JWTClaimsSet adminClaims() throws Exception {
    return new JWTClaimsSet.Builder(SignedJWT.parse(token).getJWTClaimsSet())
        .claim("roles", List.of("ADMIN"))
        .build();
  }

  @Test // AC-18.1
  void otherServiceCanVerifyTokenWithPublishedKey() throws Exception {
    var jwt = SignedJWT.parse(token);
    JWSVerifier verifier = new RSASSAVerifier(publicKey);

    assertThat(jwt.getHeader().getKeyID()).isEqualTo(publicKey.getKeyID());
    assertThat(jwt.verify(verifier)).isTrue();
  }

  @Test
  void jwksExposesOnlyPublicPart() {
    var response = api.get("/.well-known/jwks.json");

    assertThat(response.status()).isEqualTo(200);
    assertThat(response.json().at("/keys/0").propertyNames())
        .containsExactlyInAnyOrder("kty", "kid", "use", "alg", "n", "e");
  }

  @Test
  void genuineTokenIsAccepted() {
    assertThat(statusWith(token)).isEqualTo(403);
  }

  @Test
  void tokenExpiresAfter15Minutes() {
    clock.advance(Duration.ofMinutes(14));
    assertThat(statusWith(token)).isEqualTo(403);
    clock.advance(Duration.ofMinutes(1).plusSeconds(1));
    var response = api.get(PROBE, "Authorization", "Bearer " + token);
    assertThat(response.status()).isEqualTo(401);
    assertThat(response.code()).isEqualTo("UNAUTHORIZED");
    assertThat(response.header("WWW-Authenticate")).isEqualTo("Bearer");
  }

  @Test // AC-18.2
  void unsignedTokenIsRejected() throws Exception {
    assertThat(statusWith(new PlainJWT(adminClaims()).serialize())).isEqualTo(401);
  }

  @Test // AC-18.2: dùng khoá công khai (ai cũng có) làm khoá bí mật HS256
  void tokenSignedWithPublicKeyAsHmacSecretIsRejected() throws Exception {
    for (var secret :
        List.of(
            publicKey.toRSAPublicKey().getEncoded(),
            publicKey.toPublicJWK().toJSONString().getBytes())) {
      var header = new JWSHeader.Builder(JWSAlgorithm.HS256).keyID(publicKey.getKeyID()).build();
      var forged = new SignedJWT(header, adminClaims());
      forged.sign(new MACSigner(secret));

      assertThat(statusWith(forged.serialize())).isEqualTo(401);
    }
  }

  @Test // AC-18.2
  void tamperedPayloadIsRejected() throws Exception {
    var parts = token.split("\\.");
    var payload = adminClaims().toPayload().toBase64URL();

    assertThat(statusWith(parts[0] + "." + payload + "." + parts[2])).isEqualTo(401);
  }

  @Test
  void tokenSignedByAnotherKeyIsRejected() throws Exception {
    var attackerKey = new RSAKeyGenerator(2048).generate();
    var header = new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(publicKey.getKeyID()).build();
    var forged = new SignedJWT(header, adminClaims());
    forged.sign(new RSASSASigner(attackerKey));

    assertThat(statusWith(forged.serialize())).isEqualTo(401);
  }
}
