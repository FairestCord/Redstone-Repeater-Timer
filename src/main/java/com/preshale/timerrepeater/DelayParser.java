package com.preshale.timerrepeater;

import java.util.Locale;

/** Turns "40", "40t", "2s", "1.5m", "1h" into ticks. Returns -1 if invalid. */
public final class DelayParser {
    private DelayParser() {}

    public static int parse(String raw) {
        if (raw == null) return -1;
        String s = raw.trim().toLowerCase(Locale.ROOT).replace(" ", "");
        if (s.isEmpty()) return -1;
        double multiplier = 1; // ticks
        char last = s.charAt(s.length() - 1);
        switch (last) {
            case 't' -> s = s.substring(0, s.length() - 1);
            case 's' -> { multiplier = 20; s = s.substring(0, s.length() - 1); }
            case 'm' -> { multiplier = 20 * 60; s = s.substring(0, s.length() - 1); }
            case 'h' -> { multiplier = 20 * 60 * 60; s = s.substring(0, s.length() - 1); }
            default -> { }
        }
        double value;
        try {
            value = Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return -1;
        }
        if (Double.isNaN(value) || Double.isInfinite(value)) return -1;
        double ticks = Math.round(value * multiplier);
        if (ticks < 1 || ticks > Integer.MAX_VALUE) return -1;
        return (int) ticks;
    }

    /** e.g. 1250 -> "1 min 2.5 s", 1 -> "0.05 s" */
    public static String describe(int ticks) {
        long h = ticks / 72000L;
        long m = (ticks / 1200L) % 60;
        int restTicks = ticks % 1200;           // ticks inside the current minute
        StringBuilder sb = new StringBuilder();
        if (h > 0) sb.append(h).append(" h ");
        if (m > 0) sb.append(m).append(" min ");
        if (restTicks > 0 || sb.length() == 0) {
            long hundredths = restTicks * 5L;   // 1 tick = 0.05 s
            String sec = String.valueOf(hundredths / 100);
            long frac = hundredths % 100;
            if (frac != 0) sec += frac % 10 == 0 ? "." + (frac / 10) : String.format(".%02d", frac);
            sb.append(sec).append(" s");
        }
        return sb.toString().trim();
    }
}
