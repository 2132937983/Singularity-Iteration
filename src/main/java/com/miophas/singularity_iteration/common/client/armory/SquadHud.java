// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanTargeting;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets.Unit;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanIntent;
import com.miophas.singularity_iteration.common.armory.WingmanMode;
import com.miophas.singularity_iteration.common.armory.WingmanOrder;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import com.miophas.singularity_iteration.common.client.suit.FcsProjection;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets;
import com.miophas.singularity_iteration.common.armory.WingmanRole;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;

/**
 * Squad HUD of the quantum command (0.1.10.2), while the command link works and the owner has
 * Wingmen (client option {@code squad_hud}).
 *
 * <ul>
 *   <li><b>Squad panel</b> (left): one row per Wingman — name in its mode colour, mode, order with the
 *       distance to the order point, a health bar, the distance to the owner; "UNLOADED" or "OTHER
 *       DIM" when it cannot take orders. The header shows the data link and the quantum recall
 *       cooldown. The selected Wingman (command wheel, holo table) is marked.</li>
 *   <li><b>Edge markers</b>: a Wingman out of view gets a chevron at the screen edge pointing to it,
 *       with its name and distance; one in view gets a small bracket.</li>
 * </ul>
 */
public final class SquadHud {
    private SquadHud() {}

    /** 0.1.11.40 (U-4): every text of the HUD comes from the language files (before: English abbreviations). */
    private static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    /** Cuts {@code text} to {@code width} GUI pixels at {@code scale} (a long translation must not run into the next column). */
    private static String fit(String text, float width, float scale) {
        if (FcsDraw.width(text, scale) <= width) return text;
        String t = text;
        while (t.length() > 1 && FcsDraw.width(t + ".", scale) > width) t = t.substring(0, t.length() - 1);
        return t + ".";
    }

    /** 0.1.11.302: the tick of each Wingman's last kill (by squad id), for the flash of its card. */
    private static final Map<UUID, Float> KILL_FLASH = ClientState.perSession(new HashMap<>());
    /** Ticks a card flashes after a kill. */
    static final float KILL_FLASH_TICKS = 12;

    /** 0.1.11.302 ({@code WingmanImpactFx}): the Wingman with entity id {@code entityId} killed something; its card flashes. */
    static void onKill(int entityId) {
        for (Unit u : SquadClient.units()) if (u.entityId() == entityId) KILL_FLASH.put(u.id(), SquadClient.ticks + 0F);
        if (KILL_FLASH.size() > 32) KILL_FLASH.clear();
    }

    /** 0.1.11.304 (C5): the health each Wingman showed after its last hit and when ({@code {health, tick}}), by squad id. */
    private static final Map<UUID, float[]> LIVE = ClientState.perSession(new HashMap<>());
    /** 0.1.11.304 (C5): the health a Wingman had before its hits (the bar that drains after them) and the last hit ({@code {health, tick}}). */
    private static final Map<UUID, float[]> CHIP = ClientState.perSession(new HashMap<>());
    /** Ticks a card flashes red after a hit; ticks the lost health stays before it drains, and how fast it drains (per tick). */
    static final float HURT_FLASH_TICKS = 8, CHIP_HOLD = 8, CHIP_DRAIN = 0.03F;

    /** 0.1.11.304 (C5): the Wingman with entity id {@code entityId} was hit and has {@code health} (0 to 1) left. */
    static void onHurt(int entityId, float health) {
        for (Unit u : SquadClient.units()) {
            if (u.entityId() != entityId) continue;
            float before = shownHealth(u, SquadClient.ticks);
            float[] chip = CHIP.get(u.id());
            float from = chip != null && chip[0] > before && SquadClient.ticks - chip[1] < CHIP_HOLD + 30 ? chip[0] : before;
            CHIP.put(u.id(), new float[]{from, SquadClient.ticks});
            LIVE.put(u.id(), new float[]{health, SquadClient.ticks});
        }
        if (LIVE.size() > 32) { LIVE.clear(); CHIP.clear(); }
    }

    /**
     * The health a card shows: the last hit's until the next squad view after it (the view comes every 10 ticks, later on
     * a slow server; 0.1.11.309, audit U10: it was 12 ticks, so the bar jumped back and the drain replayed), else the view's.
     */
    static float shownHealth(Unit u, float t) {
        float hp = Mth.clamp(u.health(), 0, 1);
        float[] live = LIVE.get(u.id());
        return live != null && t - live[1] < 60 && SquadClient.receivedAt() <= live[1] ? Math.min(hp, live[0]) : hp;
    }

    /** 0.1.11.305 (A2): the colour of a role on the squad card. */
    static int roleColor(WingmanRole role) {
        return switch (role) {
            case VANGUARD -> 0xFF8A4C;
            case FLANKER -> 0xC79BFF;
            case SUPPRESSOR -> 0xFFD25C;
            case GUARD -> 0x6FE6FF;
        };
    }

    /** 0.1.11.309 (audit U1): the bottom of the squad panel last drawn (GUI pixels), or -1; the callouts go under it. */
    static int panelBottom = -1;
    /** The panel's left edge and width (the callouts go to its right when they do not fit under it). */
    static final int PANEL_X = 10, PANEL_Y = 26, PANEL_W = 128;
    /** Card heights and the gap: full (two lines), compact (one line, 0.1.11.309 audit U2: when the full ones do not fit). */
    static final int CARD_H = 15, COMPACT_H = 9, GAP = 2;
    /** GUI pixels kept free above the bottom of the screen (the hotbar and the visor). */
    static final int BOTTOM_ROOM = 64;
    /** 0.1.11.309 (audit U6): within this many blocks a Wingman's in-view label fades (it stood on the mobs it fought). */
    static final double NEAR_LABEL = 12;

    public static void render(GuiGraphics g, DeltaTracker delta) {
        panelBottom = -1;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || !FcsClientConfig.squadHud() || !FcsClientConfig.hudEnabled()) return;
        List<Unit> units = SquadClient.units();
        if (!SquadClient.commander() || units.isEmpty() || mc.screen instanceof CommandWheelScreen) return;
        float partial = delta.getGameTimeDeltaPartialTick(false);
        float t = SquadClient.ticks + partial;
        int w = g.guiWidth(), h = g.guiHeight();
        panel(g, player, units, h, t, partial);
        edgeMarkers(g, player, units, w, h, t, partial);
    }

    /** 0.1.11.309 (audit U2): true when the full cards of {@code n} Wingmen do not fit above the hotbar. */
    static boolean compact(int n, int guiHeight) {
        return PANEL_Y + 13 + n * (CARD_H + GAP) + 26 > guiHeight - BOTTOM_ROOM;   // 0.1.11.311: the finisher strip and the boss card
    }

    /** 0.1.11.309 (audit U13): the texts of a card, made once a tick (they were translated and formatted every frame). */
    private record Texts(String label, String order, int orderCol, String dist, String left, String where) { }
    private static final Map<UUID, Texts> TEXTS = ClientState.perSession(new HashMap<>());
    private static int textsTick = Integer.MIN_VALUE;

    private static Texts texts(Unit u, LocalPlayer player, float partial) {
        if (textsTick != SquadClient.ticks) { TEXTS.clear(); textsTick = SquadClient.ticks; }
        return TEXTS.computeIfAbsent(u.id(), id -> {
            String where = u.where() != 0 ? SquadClient.whereText(u) : "";
            WingmanOrder o = SquadClient.order(u);
            Vec3 at = SquadClient.position(u, partial);
            WingmanRole role = WingmanRole.byId(u.role());
            WingmanIntent intent = WingmanIntent.byId(u.intent());
            String order = switch (o) {
                case NONE -> u.state() == WingmanEntity.DOWNED ? tr("gui.mio_icif.wingman.order.down")
                    : u.state() == WingmanEntity.RETURNING ? tr("gui.mio_icif.wingman.order.rtb")
                    : u.retreating() ? tr("gui.mio_icif.wingman.order.retreat")   // 0.1.11.310 (audit P4)
                    : u.departing() ? tr("gui.mio_icif.wingman.order.departing")   // 0.1.11.312 (audit P13)
                    : intentText(u, intent);   // 0.1.11.427: what it does and why (it was its role; the colour still is)
                case FOCUS -> tr(o.key());
                default -> {
                    Vec3 p = SquadClient.orderPoint(u);
                    double d = p == null ? 0 : at.distanceTo(p);
                    yield d > 6 ? String.format(Locale.ROOT, "%s %.0fm", tr(o.key()), d) : tr(o.key());
                }
            };
            if (u.holdFire()) order += " \u00b7 " + tr("gui.mio_icif.wingman.order.hold_fire");   // 0.1.11.310: cease fire
            float[] oc = CommandFx.orderColor(o);
            int orderCol = (u.retreating() || intent == WingmanIntent.WITHDRAW) && o == WingmanOrder.NONE ? 0xFFB333 : u.state() == WingmanEntity.DOWNED ? 0xFF5A4C : o == WingmanOrder.NONE && role != null && u.state() == WingmanEntity.ACTIVE
                ? roleColor(role) : o == WingmanOrder.NONE ? 0x9AA8B0 : ((int) (oc[0] * 255) << 16 | (int) (oc[1] * 255) << 8 | (int) (oc[2] * 255));
            return new Texts(SquadClient.label(u), order, orderCol, String.format(Locale.ROOT, "%.0fm", at.distanceTo(player.position())),
                SquadClient.enduranceText(u.endurance()), where);
        });
    }

    /** 0.1.11.427: the few words of an intent, with the name of the mob it is about when the client knows it. */
    private static String intentText(Unit u, WingmanIntent intent) {
        if (!intent.named()) return tr(intent.key());
        var level = Minecraft.getInstance().level;
        var mob = level == null || u.targetId() < 0 ? null : level.getEntity(u.targetId());
        return mob == null ? tr(intent.key() + ".plain") : tr(intent.key(), mob.getName());
    }

    private static void panel(GuiGraphics g, LocalPlayer player, List<Unit> units, int h, float t, float partial) {
        // Visor-aligned compact tactical cards in upper-left (clear of bottom curved Quantum/Nano Visor HUD)
        int x = PANEL_X, y = PANEL_Y, pw = PANEL_W;
        boolean compact = compact(units.size(), h);
        int cardH = compact ? COMPACT_H : CARD_H;
        float flash = FcsClientConfig.flashScale();
        boolean steady = flash < 0.5F;   // 0.1.11.309 (audit U9): reduced flashes: no pulsing, a steady mark
        // Header strip
        g.fill(x, y, x + pw, y + 11, 0x8006101A);
        g.fill(x, y, x + pw, y + 1, FcsDraw.argb(0x5CEBFF, 0.75F));
        FcsDraw.text(g, tr("gui.mio_icif.command.squad"), x + 4, y + 3, FcsDraw.argb(0xDFFBFF, 0.92F), 0.50F);
        int cd = SquadClient.recallCooldown();
        if (cd > 0) {
            FcsDraw.textRight(g, tr("gui.mio_icif.command.hud.recall_cd", (cd + 19) / 20), x + pw - 4, y + 3,
                FcsDraw.argb(0x9B7CFF, 0.9F), 0.45F);
        } else if (SquadClient.datalink()) {
            float pulse = steady ? 1F : 0.65F + 0.35F * Mth.sin(t * 0.18F);
            g.fill(x + pw - 7, y + 4, x + pw - 4, y + 7, FcsDraw.argb(0x6FF3D6, pulse));
        }
        int ry = y + 13;
        int limit = h - BOTTOM_ROOM;
        Unit selected = SquadClient.selectedUnit();
        for (int i = 0; i < units.size(); i++) {
            Unit u = units.get(i);
            if (ry + cardH > limit && i < units.size() - 1) {
                // still too many: the rest as a count
                FcsDraw.text(g, "+" + (units.size() - i), x + 5, ry + 1, FcsDraw.argb(0xDFFBFF, 0.8F), 0.5F);
                ry += 9;
                break;
            }
            Texts tx = texts(u, player, partial);
            boolean sel = selected != null && selected.id().equals(u.id());
            boolean repair = u.where() == WingmanCommandPackets.WHERE_REPAIR;
            int col = repair ? 0x7A8088 : u.mode() >= 0 ? CommandWheelScreen.modeColor(u.mode()) : 0x8A96A0;
            // Card glass background + stance color left accent bar
            g.fill(x, ry, x + pw, ry + cardH, repair ? 0x80140A0A : sel ? 0x980A1D2B : 0x70050E17);
            g.fill(x, ry, x + 2, ry + cardH, FcsDraw.argb(repair ? 0xB04A3C : col, sel ? 1.0F : 0.85F));
            if (sel) {
                g.fill(x + 2, ry, x + pw, ry + 1, FcsDraw.argb(0x5CEBFF, 0.65F));
                g.fill(x + 2, ry + cardH - 1, x + pw, ry + cardH, FcsDraw.argb(0x5CEBFF, 0.65F));
            }
            // Top line: callsign + order badge + distance
            FcsDraw.text(g, tx.label(), x + 5, ry + 2, FcsDraw.argb(col, 1F), 0.55F);
            // 0.1.11.312 (audit P12): the veteran rank, gold bars after the callsign
            for (int k = 0; k < u.rank(); k++) g.fill(x + 15 + k * 2, ry + 2, x + 16 + k * 2, ry + 6, FcsDraw.argb(0xFFC94D, 0.95F));
            if (u.where() != 0) {
                // 0.1.11.309 (audit U4): shot down, the card stays with the repair time; unloaded or away as before
                FcsDraw.text(g, fit(tx.where(), 92, 0.48F), x + 24, ry + (compact ? 2 : 4), FcsDraw.argb(repair ? 0xFF7A5C : 0xFF9F4D, 0.92F), 0.48F);
                ry += cardH + GAP;
                continue;
            }
            FcsDraw.text(g, fit(tx.order(), compact ? 54 : 62, 0.48F), x + 24, ry + 2, FcsDraw.argb(tx.orderCol(), 0.92F), 0.48F);
            FcsDraw.textRight(g, tx.dist(), x + pw - 4, ry + 2, FcsDraw.argb(0xDFFBFF, 0.72F), 0.45F);
            // 0.1.11.302: a kill flashes the card
            Float killAt = KILL_FLASH.get(u.id());
            if (killAt != null && t - killAt < KILL_FLASH_TICKS) {
                float k = 1 - (t - killAt) / KILL_FLASH_TICKS;
                g.fill(x + 2, ry, x + pw, ry + cardH, FcsDraw.argb(col, 0.35F * k * k * flash));
            }
            // 0.1.11.304 (C5): a hit flashes the card red; under the help line it pulses red; shot down it stays red
            float hp = shownHealth(u, t);
            float[] live = LIVE.get(u.id());
            if (live != null && t - live[1] < HURT_FLASH_TICKS) {
                float k = 1 - (t - live[1]) / HURT_FLASH_TICKS;
                g.fill(x + 2, ry, x + pw, ry + cardH, FcsDraw.argb(0xFF3B30, 0.32F * k * flash));
            }
            if (u.state() == WingmanEntity.DOWNED) {
                g.fill(x + 2, ry, x + pw, ry + cardH, FcsDraw.argb(0xFF3B30, steady ? 0.22F : 0.18F + 0.12F * Mth.sin(t * 0.5F)));
            } else if (hp < WingmanTargeting.HELP_AT) {
                float pulse = steady ? 1F : 0.5F + 0.5F * Mth.sin(t * 0.4F);
                g.fill(x, ry, x + 2, ry + cardH, FcsDraw.argb(0xFF3B30, 0.6F + 0.4F * pulse));
                g.fill(x + 2, ry + cardH - 1, x + pw, ry + cardH, FcsDraw.argb(0xFF3B30, 0.35F + 0.4F * pulse));
            }
            // Bottom line (full cards): thin HP bar + kills (0.1.11.302) + endurance readout; compact: the bar along the bottom
            int bx = x + 5, bw = compact ? pw - 7 : 66, by = compact ? ry + cardH - 2 : ry + 10, bh = compact ? 1 : 2;
            if (!compact && u.kills() > 0) FcsDraw.text(g, "×" + u.kills(), bx + bw + 3, ry + 9, FcsDraw.argb(col, 0.95F), 0.44F);
            g.fill(bx, by, bx + bw, by + bh, 0x60000000);
            float[] chip = CHIP.get(u.id());
            if (chip != null) {
                float since = t - chip[1];
                float c = chip[0] - Math.max(0, since - CHIP_HOLD) * CHIP_DRAIN;
                if (c > hp) g.fill(bx + (int) (bw * hp), by, bx + (int) (bw * Math.min(1, c)), by + bh, FcsDraw.argb(0xFFF4E0, 0.85F));
                else if (since > CHIP_HOLD) CHIP.remove(u.id());
            }
            g.fill(bx, by, bx + (int) (bw * hp), by + bh, FcsDraw.argb(hp < 0.35F ? 0xFF5A4C : 0x5CFF9A, 0.92F));
            // 0.1.11.304 (C4): intercept charges, small marks under the bar; 0.1.11.309 (audit U3): the guard's too
            if (!compact && u.shieldMax() > 0) {   // 0.1.11.427: every Wingman stops projectiles
                for (int k = 0; k < u.shieldMax(); k++)
                    g.fill(bx + k * 5, ry + 13, bx + k * 5 + 3, ry + 14, k < u.shieldLeft() ? FcsDraw.argb(0x6FE6FF, 0.9F) : 0x40FFFFFF);
            }
            if (!compact && !tx.left().isEmpty()) FcsDraw.textRight(g, fit(tx.left(), 32, 0.44F), x + pw - 4, ry + 9,
                FcsDraw.argb(SquadClient.enduranceColor(u.endurance()), 0.88F), 0.44F);
            ry += cardH + GAP;
        }
        ry = finisher(g, x, ry, pw, t, steady);
        ry = boss(g, x, ry, pw);
        panelBottom = ry;
    }

    /** 0.1.11.311 (P8): the squad finisher strip: its charge, then the style it takes next (or the cooldown), and "auto". */
    private static int finisher(GuiGraphics g, int x, int y, int pw, float t, boolean steady) {
        var f = SquadClient.finisher();
        if (SquadClient.units().size() < 2 && f.charge() == 0) return y;
        boolean full = f.charge() >= 100 && f.cooldown() == 0;
        g.fill(x, y, x + pw, y + 11, 0x70050E17);
        // 0.1.11.318 (T6): full, the strip glows gold (it rings a chord as it fills, WingmanHeat)
        int fullColour = 0xFFD15A;
        if (full) g.fill(x, y, x + pw, y + 11, FcsDraw.argb(fullColour, steady ? 0.12F : 0.08F + 0.08F * Mth.sin(t * 0.3F)));
        g.fill(x, y, x + 2, y + 11, FcsDraw.argb(full ? fullColour : 0x9B7CFF, 0.9F));
        String label = tr("gui.mio_icif.finisher.name");
        String right = f.cooldown() > 0 ? tr("gui.mio_icif.finisher.cooldown", f.cooldown())
            : full && f.next() >= 0 ? tr("gui.mio_icif.finisher.style." + STYLES[f.next()])
            : full ? tr("gui.mio_icif.finisher.ready") : f.charge() + "%";
        if (f.auto()) right = tr("gui.mio_icif.finisher.auto") + " " + right;
        FcsDraw.text(g, label, x + 5, y + 2, FcsDraw.argb(0xDFFBFF, 0.92F), 0.48F);
        FcsDraw.textRight(g, fit(right, 70, 0.45F), x + pw - 4, y + 2, FcsDraw.argb(full ? 0xFFE7A8 : 0xB9A8FF, 0.92F), 0.45F);
        int bx = x + 5, bw = pw - 9;
        g.fill(bx, y + 9, bx + bw, y + 10, 0x60000000);
        float pulse = full && !steady ? 0.7F + 0.3F * Mth.sin(t * 0.3F) : 0.95F;
        g.fill(bx, y + 9, bx + (int) (bw * Math.min(100, f.charge()) / 100F), y + 10, FcsDraw.argb(full ? fullColour : 0x9B7CFF, pulse));
        return y + 11 + GAP;
    }

    static final String[] STYLES = {"sync", "ring", "relay"};

    /** 0.1.11.311 (P9): the boss of the fight: its name and health. */
    private static int boss(GuiGraphics g, int x, int y, int pw) {
        int id = SquadClient.finisher().bossId();
        Minecraft mc = Minecraft.getInstance();
        if (id < 0 || mc.level == null || !(mc.level.getEntity(id) instanceof LivingEntity boss)) return y;
        float hp = Mth.clamp(boss.getHealth() / Math.max(1, boss.getMaxHealth()), 0, 1);
        g.fill(x, y, x + pw, y + 13, 0x80140A0A);
        g.fill(x, y, x + 2, y + 13, FcsDraw.argb(0xFF5A4C, 0.95F));
        FcsDraw.text(g, fit(tr("gui.mio_icif.finisher.boss") + " " + boss.getName().getString(), 92, 0.48F), x + 5, y + 2, FcsDraw.argb(0xFFB3A6, 0.95F), 0.48F);
        FcsDraw.textRight(g, Math.round(hp * 100) + "%", x + pw - 4, y + 2, FcsDraw.argb(0xFFDFDA, 0.85F), 0.45F);
        g.fill(x + 5, y + 10, x + pw - 4, y + 11, 0x60000000);
        g.fill(x + 5, y + 10, x + 5 + (int) ((pw - 9) * hp), y + 11, FcsDraw.argb(0xFF3B30, 0.92F));
        return y + 13 + GAP;
    }

    /** 0.1.11.309 (audit U6): the marker colour of a Wingman: red when shot down, hit just now, or calling for help (pulsing). */
    private static int markerColor(Unit u, int col, float t) {
        float flash = FcsClientConfig.flashScale();
        if (u.state() == WingmanEntity.DOWNED) return 0xFF3B30;
        float[] live = LIVE.get(u.id());
        float k = live != null && t - live[1] < HURT_FLASH_TICKS ? (1 - (t - live[1]) / HURT_FLASH_TICKS) * flash : 0;
        if (shownHealth(u, t) < WingmanTargeting.HELP_AT)
            k = Math.max(k, flash < 0.5F ? 0.7F : 0.5F + 0.5F * Mth.sin(t * 0.4F));
        return k <= 0 ? col : lerpRgb(col, 0xFF3B30, Mth.clamp(k, 0, 1));
    }

    private static int lerpRgb(int a, int b, float k) {
        int r = (int) Mth.lerp(k, a >> 16 & 0xFF, b >> 16 & 0xFF), gg = (int) Mth.lerp(k, a >> 8 & 0xFF, b >> 8 & 0xFF), bb = (int) Mth.lerp(k, a & 0xFF, b & 0xFF);
        return r << 16 | gg << 8 | bb;
    }

    private static void edgeMarkers(GuiGraphics g, LocalPlayer player, List<Unit> units, int w, int h, float t, float partial) {
        float margin = 18;
        for (Unit u : units) {
            boolean unloaded = u.where() == WingmanCommandPackets.WHERE_UNLOADED;
            if (u.where() != 0 && !unloaded) continue;
            Vec3 at = (unloaded ? new Vec3(u.x(), u.y(), u.z()) : SquadClient.position(u, partial)).add(0, 1.0, 0);
            double dist = at.distanceTo(player.getEyePosition(partial));
            if (dist < 3) continue;
            int base = unloaded ? 0x8A96A0 : u.mode() >= 0 && u.mode() < WingmanMode.VALUES.length ? CommandWheelScreen.modeColor(u.mode()) : 0x8A96A0;
            int col = unloaded ? base : markerColor(u, base, t);
            float[] p = FcsProjection.project(at);
            String label = unloaded ? String.format(Locale.ROOT, "%s %s %.0fm", SquadClient.label(u), SquadClient.whereText(u), dist)
                : String.format(Locale.ROOT, "%s %.0fm", SquadClient.label(u), dist);
            if (p != null && p[0] > margin && p[0] < w - margin && p[1] > margin && p[1] < h - margin) {
                float s = 5;
                if (unloaded) {
                    // 0.1.11.309 (audit U5): a hollow diamond at the last known place
                    FcsDraw.line(g, p[0], p[1] - s, p[0] + s, p[1], 1F, FcsDraw.argb(col, 0.75F));
                    FcsDraw.line(g, p[0] + s, p[1], p[0], p[1] + s, 1F, FcsDraw.argb(col, 0.75F));
                    FcsDraw.line(g, p[0], p[1] + s, p[0] - s, p[1], 1F, FcsDraw.argb(col, 0.75F));
                    FcsDraw.line(g, p[0] - s, p[1], p[0], p[1] - s, 1F, FcsDraw.argb(col, 0.75F));
                } else {
                    FcsDraw.brackets(g, p[0] - s, p[1] - s, s * 2, s * 2, 3, 1F, FcsDraw.argb(col, 0.8F));
                }
                // 0.1.11.309 (audit U6): near ones (in the fight round the owner) keep a faint label
                float la = dist < NEAR_LABEL && !unloaded ? 0.28F : 0.8F;
                FcsDraw.text(g, label, p[0] + s + 2, p[1] - 3, FcsDraw.argb(col, la), 0.45F);
                continue;
            }
            // off screen: a chevron on the edge ellipse, pointing to the Wingman (hollow for an unloaded one)
            float b = FcsProjection.bearing(at.x, at.y, at.z);
            float rx = w / 2F - margin, ry = h / 2F - margin;
            float ex = w / 2F + (float) Math.sin(b) * rx, ey = h / 2F - (float) Math.cos(b) * ry;
            float sx = (float) Math.sin(b), sy = -(float) Math.cos(b);
            float px = -sy, py = sx;
            float pulse = FcsClientConfig.flashScale() < 0.5F ? 0.85F : 0.65F + 0.35F * Mth.sin(t * 0.25F + u.entityId());
            float ax = ex + sx * 6, ay = ey + sy * 6, bx1 = ex - sx * 2 + px * 5, by1 = ey - sy * 2 + py * 5, bx2 = ex - sx * 2 - px * 5, by2 = ey - sy * 2 - py * 5;
            if (unloaded) {
                int c = FcsDraw.argb(col, 0.75F);
                FcsDraw.line(g, ax, ay, bx1, by1, 1F, c);
                FcsDraw.line(g, bx1, by1, bx2, by2, 1F, c);
                FcsDraw.line(g, bx2, by2, ax, ay, 1F, c);
            } else {
                FcsDraw.triangle(g, ax, ay, bx1, by1, bx2, by2, FcsDraw.argb(col, 0.85F * pulse));
            }
            FcsDraw.textCentered(g, label, ex - sx * 12, ey - sy * 12 - 3, FcsDraw.argb(col, 0.8F), 0.45F);
        }
    }
}
