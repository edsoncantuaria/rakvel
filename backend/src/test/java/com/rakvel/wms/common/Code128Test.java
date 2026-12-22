package com.rakvel.wms.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class Code128Test {

    @Test
    void encodesWithChecksumAndQuietZone() {
        int[] widths = Code128.encode("VOL-000001");
        // START B + 10 chars + checksum + STOP: 13 patterns × 6 elements = 78.
        assertThat(widths).hasSize(79);
        for (int w : widths) {
            assertThat(w).isBetween(1, 4);
        }
    }

    @Test
    void svgContainsTheValueAndZplUsesBcCommand() {
        String svg = Code128.svg("VOL-000001", 90, "#15181C");
        assertThat(svg).startsWith("<svg").contains("Code 128");

        String zpl = Code128.zpl("VOL-000001", "Warehouse", "Depositor · ORD-1");
        assertThat(zpl).contains("^BCN").contains("VOL-000001").contains("^XA").contains("^XZ");
        // Dangerous ZPL characters are stripped.
        String zpl2 = Code128.zpl("A^B~C", "t^t", "a~b");
        assertThat(zpl2).doesNotContain("A^B");
    }

    @Test
    void sameValueSameEncoding() {
        assertThat(Code128.encode("ABC")).isEqualTo(Code128.encode("ABC"));
        assertThat(Code128.encode("ABC")).isNotEqualTo(Code128.encode("ABD"));
    }
}
