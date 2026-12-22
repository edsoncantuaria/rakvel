package com.rakvel.wms.integration;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Outbound webhook signing: HMAC-SHA256 over "{timestamp}.{body}" with the
 * subscription secret, delivered as
 * X-Rakvel-Signature: sha256=&lt;hex&gt; plus X-Rakvel-Timestamp.
 */
public final class HmacService {

    private HmacService() {
    }

    public static String signature(String secret, String timestamp, String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String payload = timestamp + "." + body;
            return "sha256=" + HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static boolean verify(String secret, String timestamp, String body, String signatureHeader) {
        if (signatureHeader == null) return false;
        String expected = signature(secret, timestamp, body);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                signatureHeader.getBytes(StandardCharsets.UTF_8));
    }
}
