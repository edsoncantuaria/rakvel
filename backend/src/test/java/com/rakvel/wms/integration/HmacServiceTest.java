package com.rakvel.wms.integration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HmacServiceTest {

    @Test
    void signatureVerifiesAndTampersFail() {
        String secret = "whsec_test123";
        String timestamp = "1766000000";
        String body = "{\"event\":\"asn.received\",\"data\":{\"asnNumber\":\"ASN-1\"}}";

        String signature = HmacService.signature(secret, timestamp, body);
        assertThat(signature).startsWith("sha256=");
        assertThat(signature).hasSize("sha256=".length() + 64);

        assertThat(HmacService.verify(secret, timestamp, body, signature)).isTrue();
        // Different body → invalid.
        assertThat(HmacService.verify(secret, timestamp, body + " ", signature)).isFalse();
        // Different timestamp → invalid.
        assertThat(HmacService.verify(secret, "1766000001", body, signature)).isFalse();
        // Different secret → invalid.
        assertThat(HmacService.verify("whsec_other", timestamp, body, signature)).isFalse();
        // Missing header → invalid.
        assertThat(HmacService.verify(secret, timestamp, body, null)).isFalse();
    }
}
