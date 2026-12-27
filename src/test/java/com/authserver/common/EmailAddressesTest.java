package com.authserver.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.authserver.common.security.EmailAddresses;
import org.junit.jupiter.api.Test;

class EmailAddressesTest {

  @Test // BR-01
  void normalizeStripsAndLowercases() {
    assertThat(EmailAddresses.normalize("  An@Example.COM\t")).isEqualTo("an@example.com");
    assertThat(EmailAddresses.normalize(null)).isNull();
  }

  @Test // NFR-03
  void maskKeepsOnlyFirstCharacterAndDomain() {
    assertThat(EmailAddresses.mask("nguyen@gmail.com")).isEqualTo("n***@gmail.com");
    assertThat(EmailAddresses.mask("khong-hop-le")).isEqualTo("***");
  }
}
