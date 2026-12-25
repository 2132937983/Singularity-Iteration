// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

import com.miophas.singularity_iteration.common.util.Quantity;
import static com.miophas.singularity_iteration.common.client.hud.HudInk.PI;
import static com.miophas.singularity_iteration.common.client.hud.HudInk.TAU;

import java.util.List;

/**
 * The squad (0.1.11.444): one ring for each Wingman with its number inside. The ring is its health, the short arcs over it the shots it
 * can still stop, the ones under it its rank; beside it what it does, and why. A ring that breaks up is a Wingman that is lost.
 */
public final class Roster {
    private Roster() {}

    /** One Wingman. */
    public static final class Card {
        public String number = "1";
        /** The colour of its mode, and of what it does. */
        public int rgb = HudInk.REST, orderRgb = HudInk.REST;
        /** 0..1: health, and what it was before the last hits. */
        public float health = 1, ghost;
        public int rank, kills, shield, shieldMax;
        /** What it does; how far it is; how long it lasts. */
        public String order = "", distance = "", left = "";
        public int leftRgb = HudInk.DIM;
        /** Why it does that, or does not strike (0.1.11.445). */
        public String why = "";
        public int whyRgb = HudInk.DIM;
        public boolean selected, down, help;
        /** It cannot take orders: in repair, or far away. */
        public boolean away;
        /** 1..0 after a hit, after a kill. */
        public float hurt, kill;
    }

    /** The common blow: 0..1 charged; {@code text} what it will be or how long it takes. */
    public record Finisher(Object name, String text, float charge, boolean ready) { }

    public record Boss(String name, float health) { }

    public static final float WIDTH = 116;
    private static final float FULL = 20, COMPACT = 14, SIZE = 5.3F;
    private static final int GOLD = 0xFFD15A;

    /**
     * How the squad carries itself (0.1.11.445), over its rings: fronts that run ahead when it presses, two that meet in an even fight,
     * a shell round a point when it covers its owner, a shell that gives way on one side when it brings them out, a point in a quiet ring.
     * Returns the y below it.
     */
    public static float posture(HudInk ink, float x, float y, int posture, String text, boolean calm) {
        float mx = x + 9, my = y + 4, run = calm ? 0.5F : ink.time * 0.9F % 1;
        int rgb = posture == 3 ? HudInk.RED : posture == 2 ? HudInk.AMBER : posture == 4 ? HudInk.DIM : HudInk.BLUE;
        switch (posture) {
            case 0 -> {
                for (int k = 0; k < 3; k++) {
                    float at = (k + run) / 3, l = mx - 5 + at * 8;
                    front(ink, l, my, 1, rgb, 0.95F * (float) Math.sin(at * PI));
                }
            }
            case 1 -> {
                front(ink, mx - 3, my, 1, rgb, 0.9F);
                front(ink, mx + 3, my, -1, HudInk.REST, 0.9F);
            }
            case 2 -> {
                ink.dot(mx, my, 0.9F, HudInk.REST, 0.95F);
                ink.arc(mx, my, 3.6F, -1.1F, 1.1F, 1.1F, rgb, 0.95F);
                ink.arc(mx, my, 3.6F, PI - 1.1F, PI + 1.1F, 1.1F, rgb, 0.95F);
            }
            case 3 -> {
                ink.dot(mx - run * 2.5F, my, 0.9F, HudInk.REST, 0.95F);
                ink.arc(mx, my, 3.6F, 0.35F, PI - 0.35F, 1.2F, rgb, 0.95F);
            }
            default -> {
                ink.dot(mx, my, 0.7F, rgb, 0.8F);
                ink.circle(mx, my, 3.2F, 0.7F, rgb, 0.45F);
            }
        }
        ink.text(fit(ink, text, SIZE, WIDTH - 28), x + 21, my - ink.height(SIZE) / 2, SIZE, 0, rgb == HudInk.BLUE ? HudInk.REST : rgb, 0.9F);
        return y + 11;
    }

    private static void front(HudInk ink, float x, float y, int way, int rgb, float alpha) {
        ink.line(x - way * 1.3F, y - 2.6F, x + way * 1.3F, y, 1, rgb, alpha);
        ink.line(x + way * 1.3F, y, x - way * 1.3F, y + 2.6F, 1, rgb, alpha);
    }

    /** @param bottom nothing is drawn below; @return the y below the last row */
    public static float draw(HudInk ink, float x, float y, float bottom, List<Card> cards, Finisher finisher, Boss boss, boolean calm) {
        float rest = (finisher == null ? 0 : 16) + (boss == null ? 0 : 16);
        boolean compact = y + cards.size() * FULL + rest > bottom;
        float step = compact ? COMPACT : FULL;
        for (int i = 0; i < cards.size(); i++) {
            if (y + step + rest > bottom && i < cards.size() - 1) {   // still too many: how many more there are
                ink.text("+" + (cards.size() - i), x + 9, y, SIZE, 0.5F, HudInk.DIM, 0.9F);
                y += 9;
                break;
            }
            card(ink, x, y, compact, cards.get(i), calm);
            y += step;
        }
        float tall = ink.height(SIZE);
        if (finisher != null) {
            float beat = finisher.ready && !calm ? 0.78F + 0.22F * (float) Math.sin(ink.time * 6) : 1, my = y + 7;
            int rgb = finisher.ready ? GOLD : HudInk.BLUE;
            ink.circle(x + 9, my, 6, 0.7F, rgb, 0.28F);
            ink.arc(x + 9, my, 6, 0, TAU * Math.min(1, finisher.charge), 1.5F, rgb, 0.95F * beat);
            HudIcon.VOLLEY.draw(ink, x + 9, my, 0.62F, rgb, 0.95F * beat);
            float wide = ink.width(finisher.text, SIZE);
            if (ink.width(finisher.name, SIZE) + wide + 26 < WIDTH) {
                ink.text(finisher.name, x + 20, my - tall / 2, SIZE, 0, HudInk.REST, 0.9F);
                ink.text(finisher.text, x + WIDTH - 5, my - tall / 2, SIZE, 1, rgb, 0.95F * beat);
            } else ink.text(fit(ink, finisher.text, SIZE, WIDTH - 24), x + 20, my - tall / 2, SIZE, 0, rgb, 0.95F * beat);   // the sign has said its name
            y += 16;
        }
        if (boss != null) {
            String percent = Quantity.percent(boss.health);
            ink.text(fit(ink, boss.name, SIZE, WIDTH - 26), x + 3, y, SIZE, 0, HudInk.RED, 0.95F);
            ink.digits(percent, x + WIDTH - 5, y + tall / 2 - 2.8F, 5.6F, 1, HudInk.REST, 0.95F);
            ink.band(x + 3, y + tall + 3, x + WIDTH - 5, y + tall + 3, 1.4F, HudInk.WAVE, boss.health, boss.health, 1, 0, HudInk.RED, 0.95F);
            y += 16;
        }
        return y;
    }

    private static void card(HudInk ink, float x, float y, boolean compact, Card c, boolean calm) {
        float r = compact ? 5 : 6.4F, mx = x + 9, my = y + r + 2, beat = (c.down || c.help) && !calm ? 0.75F + 0.25F * (float) Math.sin(ink.time * (c.down ? 5 : 9)) : 1;
        int life = c.down || c.health < 0.35F ? HudInk.RED : c.health < 0.65F ? HudInk.AMBER : HudInk.REST;
        ink.push();
        ink.soften(mx - r * 0.7F, my - r * 0.7F, r * 1.4F, r * 1.4F, 0.45F);
        if (c.down) {   // broken in three, and they drift
            for (int k = 0; k < 3; k++) {
                float a = k * TAU / 3 + ink.time * 0.4F;
                ink.arc(mx + (float) Math.sin(a + 0.6F) * 1.2F, my - (float) Math.cos(a + 0.6F) * 1.2F, r, a, a + 1.2F, 1.4F, HudInk.RED, 0.9F * beat);
            }
        } else {
            ink.circle(mx, my, r, 0.7F, life, 0.35F);
            if (c.ghost > c.health) ink.arc(mx, my, r, TAU * c.health, TAU * c.ghost, 1.5F, 0xFFFFFF, 0.8F);
            if (!c.away) ink.arc(mx, my, r, 0, TAU * c.health, 1.6F, life, 0.95F * beat);
        }
        if (c.hurt > 0) ink.circle(mx, my, r + 3 * (1 - c.hurt), 1.6F, HudInk.RED, c.hurt);
        if (c.kill > 0) ink.circle(mx, my, r + 9 * (1 - c.kill), 1.8F * c.kill, c.rgb, c.kill);
        ink.digits(c.number, mx, my - r * 0.52F, r * 1.04F, 0.5F, c.rgb, c.away ? 0.6F : 0.98F);
        if (!compact) {
            for (int k = 0; k < c.shieldMax; k++) {
                float a = (k - (c.shieldMax - 1) * 0.5F) * 0.5F;
                ink.arc(mx, my, r + 2.4F, a - 0.19F, a + 0.19F, 1.1F, HudInk.BLUE, k < c.shield ? 0.95F : 0.22F);
            }
            for (int k = 0; k < c.rank; k++) {
                float a = PI + (k - (c.rank - 1) * 0.5F) * 0.42F;
                ink.arc(mx, my, r + 2.4F, a - 0.13F, a + 0.13F, 1.3F, GOLD, 0.95F);
            }
        }
        if (c.selected) ink.corners(x, y, WIDTH + 2, (compact ? COMPACT : FULL) - 1.5F, 4, 1, HudInk.BLUE, 0.85F);
        float tall = ink.height(SIZE), l = x + 21, at = compact ? my - tall / 2 : y + 1, wide = c.distance.isEmpty() ? 0 : ink.digits(c.distance, 5.4F);
        ink.text(fit(ink, c.order, SIZE, WIDTH - 28 - wide), l, at, SIZE, 0, c.orderRgb, 0.95F);
        if (wide > 0) ink.digits(c.distance, x + WIDTH - 5, at + tall / 2 - 2.7F, 5.4F, 1, HudInk.REST, 0.95F);
        if (!compact) {
            float low = at + tall + 0.5F, from = l;
            if (c.kills > 0) {
                String kills = "\u00d7" + c.kills;
                ink.text(kills, l, low, 4.8F, 0, HudInk.DIM, 0.85F);
                from += ink.width(kills, 4.8F) + 4;
            }
            float left = c.left.isEmpty() ? 0 : ink.width(c.left, 4.8F) + 4, room = x + WIDTH - 5 - left - from;
            if (!c.left.isEmpty()) ink.text(c.left, x + WIDTH - 5, low, 4.8F, 1, c.leftRgb, 0.9F);
            if (!c.why.isEmpty() && room > 12) ink.text(fit(ink, c.why, 4.8F, room), from, low, 4.8F, 0, c.whyRgb, 0.88F);
        }
        ink.pop();
    }

    /** A long translation gives way to what stands beside it. */
    static String fit(HudInk ink, String text, float size, float width) {
        if (ink.width(text, size) <= width) return text;
        int n = text.length();
        while (n > 1 && ink.width(text.substring(0, n) + "\u2026", size) > width) n--;
        return text.substring(0, n) + "\u2026";
    }

    /** A Wingman in the world: an open ring, or a hollow one where it was seen last; {@code label} fades when it is near. */
    public static void sign(HudInk ink, String label, String distance, int rgb, boolean seen, float labelAlpha) {
        if (seen) for (int k = 0; k < 4; k++) ink.arc(0, 0, 5, k * PI / 2 + 0.38F, (k + 1) * PI / 2 - 0.38F, 1.1F, rgb, 0.85F);
        else for (int k = 0; k < 4; k++) {
            float s = (float) Math.sin(k * PI / 2) * 5, c = (float) -Math.cos(k * PI / 2) * 5;
            ink.line(s, c, -c, s, 0.9F, rgb, 0.75F, 2.4F, 0.6F, 0);
        }
        float x = ink.digits(label, 9, -2.8F, 5.6F, 0, rgb, labelAlpha);
        ink.digits(distance, x + 4, -2.5F, 5, 0, HudInk.REST, labelAlpha);
    }
}
