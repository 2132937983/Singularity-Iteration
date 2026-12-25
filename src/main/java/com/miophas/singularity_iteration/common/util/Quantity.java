// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.util;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.OptionalLong;

/**
 * 0.1.11.446: how the mod writes and reads numbers. All screens, tooltips, Jade lines and messages use this class, thus
 * one amount has one form in all places. docs/dev/nexus/units.md gives the rules.
 *
 * <ul>
 * <li>Numbers below 10,000 are in full with a comma between thousands. Larger numbers have three figures and a prefix:
 *     k, M, G, T, P, E (also for coins, because B is the bucket). The exact amount belongs in the tooltip.</li>
 * <li>A point is the decimal sign in all languages. Trailing zeros go: 32, not 32.0.</li>
 * <li>A percentage goes down, not up: 100% is full, 0% is empty, and what is between them does not say so.</li>
 * <li>A time below one minute is "45 s", then "4:40", then "1:02:05", then "3 d 4 h".</li>
 * </ul>
 * This class knows no Minecraft classes, thus the unit tests can use it.
 */
public final class Quantity {
    private Quantity() {}

    private static final String PREFIXES = "kMGTPE";
    /** Numbers below this are in full in the short form. */
    public static final long GROUPED = 10_000;
    /** The sign for a time without an end. */
    public static final String ENDLESS = "∞";

    // ------------------------------------------------------------------ amounts

    /** 1,234,567 */
    public static String exact(long v) { return String.format(Locale.ROOT, "%,d", v); }

    /** The number with at most {@code decimals} decimals: 1,234.5; without trailing zeros. */
    public static String exact(double v, int decimals) {
        if (!Double.isFinite(v)) return v > 0 ? ENDLESS : v < 0 ? "-" + ENDLESS : "—";
        String text = trimmed(String.format(Locale.ROOT, "%,." + Math.max(0, decimals) + "f", v));
        return text.equals("-0") ? "0" : text;
    }

    /** 9,999, 12.3k, 4.56M, 789G. */
    public static String compact(long v) { return compact(v, GROUPED); }

    /** As {@link #compact(long)}, but in full while the size is below {@code groupedBelow} (a place with room for it). */
    public static String compact(long v, long groupedBelow) {
        long size = v == Long.MIN_VALUE ? Long.MAX_VALUE : Math.abs(v);
        return size < Math.max(1000L, groupedBelow) ? exact(v) : (v < 0 ? "-" : "") + scaled(size, 3);
    }

    /** As {@link #compact(long)} for a number with a fraction: 0.05, 9.75, 32.5, 512, 12.3k. */
    public static String compact(double v) {
        double size = Math.abs(v);
        if (!Double.isFinite(v) || size == 0) return exact(v, 0);
        if (size < 0.005) return v < 0 ? "-<0.01" : "<0.01";
        if (size >= GROUPED - 0.5) return (v < 0 ? "-" : "") + scaled(size, 3);
        return exact(v, size < 9.995 ? 2 : size < 99.95 ? 1 : 0);
    }

    /** As {@link #compact(long)} with one more figure (844.8k, 2.062M), for prices that the player compares. */
    public static String precise(long v) {
        long size = v == Long.MIN_VALUE ? Long.MAX_VALUE : Math.abs(v);
        return size < GROUPED ? exact(v) : (v < 0 ? "-" : "") + scaled(size, 4);
    }

    /** {@code size} (1000 or more) with a prefix and {@code figures} figures. */
    private static String scaled(double size, int figures) {
        int u = -1;
        double limit = 1000 - 0.5 * Math.pow(10, 3 - figures);   // 999.5 with three figures: 999,500 is 1M, not 1000k
        while (size >= limit && u < PREFIXES.length() - 1) { size /= 1000; u++; }
        int whole = size >= 100 - 0.5 * Math.pow(10, 2 - figures) ? 3 : size >= 10 - 0.5 * Math.pow(10, 1 - figures) ? 2 : 1;
        return trimmed(String.format(Locale.ROOT, "%." + Math.max(0, figures - whole) + "f", size)) + (u < 0 ? "" : PREFIXES.charAt(u));
    }

    private static String trimmed(String text) {
        if (text.indexOf('.') < 0) return text;
        int end = text.length();
        while (text.charAt(end - 1) == '0') end--;
        return text.substring(0, text.charAt(end - 1) == '.' ? end - 1 : end);
    }

    /** "12.3k / 40k EU" */
    public static String of(long part, long whole, String unit) { return compact(part) + " / " + compact(whole) + " " + unit; }

    /** "12,345 / 40,000 EU" */
    public static String exactOf(long part, long whole, String unit) { return exact(part) + " / " + exact(whole) + " " + unit; }

    /** "+12.3k", "-450", "0" */
    public static String signed(double v) { return (v > 0 ? "+" : "") + compact(v); }

    /** An amount of fluid: "9,000 mB", from 10,000 mB "12.5 B". */
    public static String fluid(long mb) {
        return Math.abs(mb) < GROUPED ? exact(mb) + " mB" : compact(mb / 1000.0) + " B";
    }

    // ------------------------------------------------------------------ shares

    /** The share (0..1) in whole per cent: "<1%" for a little, 100% only when it is all. */
    public static String percent(double share) {
        if (!Double.isFinite(share)) return "—";
        if (share > 0 && share < 0.01) return "<1%";
        // the small addend: 0.07 * 100 is 7.000000000000001, but 0.29 * 100 is 28.999999999999996
        return (long) Math.floor(share * 100 + 1e-9) + "%";
    }

    public static String percent(long part, long whole) {
        if (whole <= 0) return "0%";
        if (part >= whole) return percent(part / (double) whole);
        return percent(Math.min(part / (double) whole, 0.999));
    }

    /** The share with at most {@code decimals} decimals, for chances and prices: 12.5%. */
    public static String finePercent(double share, int decimals) { return exact(share * 100, decimals) + "%"; }

    // ------------------------------------------------------------------ time

    /** "0.4 s", "45 s", "4:40", "1:02:05", "3 d 4 h"; {@link #ENDLESS} for a time that has no end. */
    public static String duration(double seconds) {
        if (!Double.isFinite(seconds) || seconds < 0) return ENDLESS;
        if (seconds < 9.95) return exact(seconds, seconds < 0.095 ? 2 : 1) + " s";
        long s = Math.round(seconds);
        if (s < 60) return s + " s";
        if (s < 3600) return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
        if (s < 86400) return String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
        long days = s / 86400, hours = s / 3600 % 24;
        return days >= 1000 ? compact(days) + " d" : hours == 0 ? days + " d" : days + " d " + hours + " h";
    }

    /** The time of {@code ticks} ticks at 20 ticks a second ({@link #duration}). */
    public static String ticks(double ticks) { return duration(ticks / 20); }

    // ------------------------------------------------------------------ input

    /**
     * What the player typed: "12000", "12,000", "12 000", "1.5M", "3k". A prefix can be in lower case, m is M (there are no
     * thousandths of an EU). Empty for text that is not a number and for a number that does not fit in a long.
     */
    public static OptionalLong parse(String text) {
        if (text == null) return OptionalLong.empty();
        String s = text.replaceAll("[\\s,_'\u00a0\u202f]", "");
        if (s.isEmpty()) return OptionalLong.empty();
        int power = "kmgtpe".indexOf(Character.toLowerCase(s.charAt(s.length() - 1))) + 1;
        if (power > 0) s = s.substring(0, s.length() - 1);
        if (!s.matches("[+-]?(\\d{1,30}(\\.\\d{0,30})?|\\.\\d{1,30})")) return OptionalLong.empty();
        BigInteger v = new BigDecimal(s).scaleByPowerOfTen(3 * power).setScale(0, RoundingMode.HALF_UP).toBigInteger();
        return v.bitLength() > 63 ? OptionalLong.empty() : OptionalLong.of(v.longValue());
    }

    /** Whether {@code text} can become a number that {@link #parse} reads (a filter for a text field). */
    public static boolean typing(String text) { return text.matches("[+-]?[\\d\\s,_']{0,30}\\.?\\d{0,18}[kmgtpeKMGTPE]?"); }
}
