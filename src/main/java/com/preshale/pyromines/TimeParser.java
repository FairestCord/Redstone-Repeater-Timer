package com.preshale.pyromines;

import java.util.Locale;

/** "40" / "40t" = ticks, "2s" = seconds, "1m" = minutes. Returns -1 if invalid. */
public final class TimeParser {
    private TimeParser() {}

    public static int parse(String raw, int max) {
        if (raw == null) return -1;
        String s = raw.trim().toLowerCase(Locale.ROOT).replace(" ", "");
        if (s.isEmpty()) return -1;
        double mult = 1;
        char last = s.charAt(s.length() - 1);
        if (last == 't') s = s.substring(0, s.length() - 1);
        else if (last == 's') { mult = 20; s = s.substring(0, s.length() - 1); }
        else if (last == 'm') { mult = 1200; s = s.substring(0, s.length() - 1); }
        double v;
        try {
            v = Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return -1;
        }
        if (Double.isNaN(v) || Double.isInfinite(v)) return -1;
        long ticks = Math.round(v * mult);
        if (ticks < 1 || ticks > max) return -1;
        return (int) ticks;
    }

    public static String format(int ticks) {
        if (ticks % 20 == 0) return (ticks / 20) + "s";
        return ticks + "t";
    }
}
