package com.rakvel.wms.common;

import java.security.SecureRandom;

/**
 * Human-readable, sequential-looking code generators (ASN-260001, ORD-260001…).
 */
public final class Ids {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private Ids() {
    }

    public static String random(String prefix, int length) {
        StringBuilder sb = new StringBuilder(prefix);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    public static String numeric(String prefix, long value) {
        return prefix + value;
    }

    /** WH-style prefix + zero-padded sequence, e.g. ORD-000123. */
    public static String padded(String prefix, long value, int digits) {
        return prefix + String.format("%0" + digits + "d", value);
    }
}
