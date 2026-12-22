package com.rakvel.wms.common;

import java.util.ArrayList;
import java.util.List;

/**
 * Code 128 (subset B) encoder producing bar module widths for SVG rendering
 * and ZPL labels. Pure Java, no external dependency.
 */
public final class Code128 {

    private Code128() {
    }

    // Code 128B: 106 patterns, each as 6 element widths (bars/spaces alternate starting with bar).
    private static final String[] PATTERNS = {
            "212222", "222122", "222221", "121223", "121322", "131222", "122213", "122312", "132212", "221213",
            "221312", "231212", "112232", "122132", "122231", "113222", "123122", "123221", "223211", "221132",
            "221231", "213212", "223112", "312131", "311222", "321122", "321221", "312212", "322112", "322211",
            "212123", "212321", "232121", "111323", "131123", "131321", "112313", "132113", "132311", "211313",
            "231113", "231311", "112133", "112331", "132131", "113123", "113321", "133121", "313121", "211331",
            "231131", "213113", "213311", "213131", "311123", "311321", "331121", "312113", "312311", "332111",
            "314111", "221411", "431111", "111224", "111422", "121124", "121421", "141122", "141221", "112214",
            "112412", "122114", "122411", "142112", "142211", "241211", "221114", "413111", "241112", "134111",
            "111242", "121142", "121241", "114212", "124112", "124211", "411212", "421112", "421211", "212141",
            "214121", "412121", "111143", "111341", "131141", "114113", "114311", "411113", "411311", "113141",
            "114131", "311141", "411131", "211412", "211214", "211232", "2331112"
    };

    private static final int START_B = 104;
    private static final int STOP = 106;

    /** Encodes the value into element widths (bar, space, bar, space…). */
    public static int[] encode(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Code 128 value required");
        }
        List<Integer> codes = new ArrayList<>();
        codes.add(START_B);
        int checksum = START_B;
        int position = 1;
        for (char c : value.toCharArray()) {
            int code = c - 32; // Code B: ASCII 32..126 -> 0..94
            if (code < 0 || code > 94) {
                throw new IllegalArgumentException("Character not encodable in Code 128B: " + c);
            }
            codes.add(code);
            checksum += code * position;
            position++;
        }
        codes.add(checksum % 103);
        codes.add(STOP);
        List<Integer> widths = new ArrayList<>();
        for (int code : codes) {
            for (char w : PATTERNS[code].toCharArray()) {
                widths.add(w - '0');
            }
        }
        return widths.stream().mapToInt(Integer::intValue).toArray();
    }

    /** SVG path for the barcode: quiet zone 10 modules, 1 unit = module width. */
    public static String svg(String value, int height, String color) {
        int[] widths = encode(value);
        StringBuilder path = new StringBuilder();
        int x = 0;
        boolean bar = true;
        for (int w : widths) {
            if (bar && w > 0) {
                path.append("M").append(x).append(",0h").append(w).append("v").append(height)
                        .append("h-").append(w).append('z');
            }
            x += w;
            bar = !bar;
        }
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"-10 0 " + (x + 20) + " " + height
                + "\" preserveAspectRatio=\"xMidYMid meet\" role=\"img\" aria-label=\"Code 128\">"
                + "<rect x=\"-10\" y=\"0\" width=\"" + (x + 20) + "\" height=\"" + height
                + "\" fill=\"#FFFFFF\"/>"
                + "<path d=\"" + path + "\" fill=\"" + color + "\"/></svg>";
    }

    /** ZPL II snippet with a Code 128 barcode (^BCN) for label printers. */
    public static String zpl(String value, String titleLine, String addressLine) {
        String safe = value == null ? "" : value.replace("^", "").replace("~", "");
        String safeTitle = titleLine == null ? "" : titleLine.replace("^", "").replace("~", "");
        String safeAddress = addressLine == null ? "" : addressLine.replace("^", "").replace("~", "");
        return String.join("\n",
                "^XA",
                "^CI28",
                "^PW609",
                "^LL0406",
                "^LH10,10",
                "^FO0,10^A0N,26,26^FD" + safeTitle + "^FS",
                "^FO0,44^A0N,30,30^FD" + safeAddress + "^FS",
                "^FO0,90^BY2,3,90^BCN,100,Y,N,N^FD" + safe + "^FS",
                "^FO0,210^A0N,24,24^FD" + safe + "^FS",
                "^XZ");
    }
}
