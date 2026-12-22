package com.rakvel.wms.master;

import com.rakvel.wms.common.ApiException;

/**
 * GTIN check-digit validation for EAN-8, EAN-12 (UPC-A), EAN-13 and GTIN-14.
 */
public final class EanValidator {

    private EanValidator() {
    }

    public static boolean isValid(String value) {
        if (value == null || value.isBlank()) return false;
        String digits = value.trim();
        if (!digits.matches("\\d{8}|\\d{12}|\\d{13}|\\d{14}")) return false;
        int sum = 0;
        int checkPos = digits.length() - 1;
        // Weights alternate 3,1 counting from the right; rightmost is the check digit.
        for (int i = 0; i < checkPos; i++) {
            int digit = digits.charAt(i) - '0';
            int weight = ((checkPos - i) % 2 == 1) ? 3 : 1;
            sum += digit * weight;
        }
        int expected = (10 - (sum % 10)) % 10;
        return expected == digits.charAt(checkPos) - '0';
    }

    public static void requireValid(String value, String field) {
        if (!isValid(value)) {
            throw ApiException.badRequest("invalid_ean",
                    field + " does not pass the GTIN check digit");
        }
    }
}
