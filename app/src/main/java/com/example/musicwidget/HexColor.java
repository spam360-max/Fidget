package com.example.musicwidget;

/** HEX color text. Plain Java, no Android classes. */
class HexColor {
    /** Accepts RGB or RRGGBB, with or without #. Returns an opaque color, or null. */
    static Integer parse(String text) {
        String s = text.trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (!s.matches("[0-9a-fA-F]{3}|[0-9a-fA-F]{6}")) return null;
        if (s.length() == 3)
            s = "" + s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1)
                + s.charAt(2) + s.charAt(2);
        return 0xFF000000 | Integer.parseInt(s, 16);
    }

    static String format(int color) { return String.format("#%06X", color & 0xFFFFFF); }
}
