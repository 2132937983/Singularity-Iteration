// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * 0.1.11.288: the own shield points on screen ({@link com.miophas.singularity_iteration.common.suit.SuitShield}).
 * <ul>
 *   <li>The shield row: ten hexes above the armour bar (each a tenth of the pool), in the deflector blue; red and
 *       flickering below {@link ShieldFxRules#LOW}; empty red outlines while the shield is down.</li>
 *   <li>A hit: a patch of hex cells on the screen edge the hit came from, with a ring running out of it.</li>
 *   <li>The break: hex shards fly out from the screen rim, the rim glows red, "Shield down".</li>
 *   <li>The refill start: a band of hex cells runs in from the screen rim, "Shield recharging".</li>
 *   <li>0.1.11.333: a low beacon rise as the refill starts, a light amethyst chime when it is full (own only; the break
 *       sound is {@code GridTelemetryFx#shieldBreak}, heard by the players near).</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class ShieldHud {
    private ShieldHud() {}

    /** Wall time (ms) of the last break and of the last refill start; the direction of the last change (-1, 0, 1). */
    private static long breakAt = -100_000, rechargeAt = -100_000;
    private static int trend;
    private static boolean wasBroken;

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.ARMOR_LEVEL, ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "shield_row"),
            ShieldHud::renderRow);
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "shield_fx"),
            ShieldHud::renderFx);
        SuitSensorData.SHIELD_HOOK = ShieldHud::onState;
    }

    /** A new shield state arrived (network thread work runs on the main thread). */
    private static void onState() {
        float now = SuitSensorData.shieldPoints(), before = SuitSensorData.shieldPrevPoints();
        int max = SuitSensorData.shieldMax();
        long ms = System.currentTimeMillis();
        if (max <= 0) {
            trend = 0;
            wasBroken = false;
            return;
        }
        if (now < before - 0.01F) {
            if (now <= 0.01F && before > 0.01F) {
                breakAt = ms;
                wasBroken = true;
            }
            trend = -1;
        } else if (now > before + 0.01F) {
            if (trend < 0 && !SuitSensorData.shieldBooting()) {
                rechargeAt = ms;
                if (Minecraft.getInstance().player != null) QuantumFx.shield(Minecraft.getInstance().player, true);
                // 0.1.11.333: a low beacon rise as the refill starts (own only)
                play(SoundEvents.BEACON_ACTIVATE, 0.9F, 0.28F);
            }
            trend = 1;
        }
        // 0.1.11.333: a light amethyst chime when it is full again
        if (now >= max - 0.01F && before < max - 0.01F) play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 0.55F);
        if (now >= max - 0.01F) wasBroken = false;
    }

    private static void play(SoundEvent sound, float pitch, float volume) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    /** True while the shield row shows (an online deflector, a mode that takes damage, the HUD not hidden). */
    static boolean shown(Minecraft mc) {
        return SuitSensorData.shieldMax() > 0 && mc.player != null && !mc.options.hideGui && mc.gameMode != null && mc.gameMode.canHurtPlayer();
    }

    // ------------------------------------------------------------------ shield row

    private static void renderRow(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!shown(mc)) return;
        int x0 = g.guiWidth() / 2 - 91, y = g.guiHeight() - mc.gui.leftHeight;
        float points = SuitSensorData.shieldPoints();
        int max = SuitSensorData.shieldMax();
        float share = points / max;
        long ms = System.currentTimeMillis();
        boolean down = points <= 0.01F;
        boolean low = !down && share < ShieldFxRules.LOW;
        float flicker = low ? ((ms / 160) % 2 == 0 ? 1F : 0.55F) : down ? ((ms / 400) % 2 == 0 ? 0.9F : 0.4F) : 1F;
        float per = max / 10F;
        for (int i = 0; i < 10; i++) {
            float fill = Mth.clamp((points - i * per) / per, 0, 1);
            hex(g, x0 + i * 8, y, fill, low || down ? ShieldFxRules.RED : ShieldFxRules.BLUE, down, flicker);
        }
        mc.gui.leftHeight += 10;
    }

    /** A 9 × 9 slot: a 9 × 7 hex, its inside filled from the left by {@code fill}. */
    private static void hex(GuiGraphics g, int x, int y, float fill, int rgb, boolean down, float alpha) {
        int top = y + 1;
        int edge = down ? FcsDraw.argb(ShieldFxRules.RED, 0.8F * alpha) : 0xFF101820;
        // outline
        g.fill(x + 2, top, x + 7, top + 1, edge);
        g.fill(x + 2, top + 6, x + 7, top + 7, edge);
        g.fill(x + 1, top + 1, x + 2, top + 2, edge);
        g.fill(x + 7, top + 1, x + 8, top + 2, edge);
        g.fill(x + 1, top + 5, x + 2, top + 6, edge);
        g.fill(x + 7, top + 5, x + 8, top + 6, edge);
        g.fill(x, top + 2, x + 1, top + 5, edge);
        g.fill(x + 8, top + 2, x + 9, top + 5, edge);
        // inside: empty first, then the filled columns
        int empty = 0xC0203040;
        row(g, x + 2, x + 7, top + 1, empty);
        for (int r = 2; r <= 4; r++) row(g, x + 1, x + 8, top + r, empty);
        row(g, x + 2, x + 7, top + 5, empty);
        if (fill <= 0) return;
        int cut = x + 1 + Math.round(fill * 7);
        int body = FcsDraw.argb(rgb, alpha), light = FcsDraw.argb(lighten(rgb), alpha);
        row(g, x + 2, Math.min(x + 7, cut), top + 1, light);
        for (int r = 2; r <= 4; r++) row(g, x + 1, Math.min(x + 8, cut), top + r, body);
        row(g, x + 2, Math.min(x + 7, cut), top + 5, FcsDraw.argb(darken(rgb), alpha));
    }

    private static void row(GuiGraphics g, int x1, int x2, int y, int argb) {
        if (x2 > x1) g.fill(x1, y, x2, y + 1, argb);
    }

    private static int lighten(int rgb) {
        int r = (rgb >> 16) & 255, gr = (rgb >> 8) & 255, b = rgb & 255;
        return ((r + 255) / 2) << 16 | ((gr + 255) / 2) << 8 | (b + 255) / 2;
    }

    private static int darken(int rgb) {
        int r = (rgb >> 16) & 255, gr = (rgb >> 8) & 255, b = rgb & 255;
        return (r * 2 / 3) << 16 | (gr * 2 / 3) << 8 | b * 2 / 3;
    }

    // ------------------------------------------------------------------ screen effects

    private static void renderFx(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()) return;
        int w = g.guiWidth(), h = g.guiHeight();
        long ms = System.currentTimeMillis();
        int primary = ShieldFxRules.BLUE;
        // hits on the own shield: a patch on the side they came from. 0.1.11.299 (D3): the newest MAX_PATCHES of them in one
        // field (each hit laid the whole screen of cells again)
        int n = 0;
        for (SuitSensorData.Hit hit : SuitSensorData.shieldHits()) {
            if (hit.entityId() != player.getId()) continue;
            float age = (ms - hit.startMs()) / 50F;                               // ticks
            if (age > ShieldFxRules.PATCH_TICKS) continue;
            int at = n < MAX_PATCHES ? n++ : older(n, age);
            if (at < 0) continue;
            Patch p = PATCHES[at];
            p.set(side(player, new Vec3(hit.dx(), hit.dy(), hit.dz())), age, hit.charge() < ShieldFxRules.LOW ? ShieldFxRules.RED : primary, w, h);
        }
        if (n > 0) patches(g, w, h, n);
        float sinceBreak = (ms - breakAt) / 50F;
        if (sinceBreak >= 0 && sinceBreak < ShieldFxRules.BREAK_TEXT_TICKS) shatter(g, w, h, sinceBreak);
        float sinceRecharge = (ms - rechargeAt) / 50F;
        if (sinceRecharge >= 0 && sinceRecharge < ShieldFxRules.RECHARGE_TICKS && SuitSensorData.shieldMax() > 0) sweep(g, w, h, sinceRecharge, primary);
    }

    /** 'L', 'R', 'F' or 'B': where the hit came from, seen from the own view. */
    static char side(LocalPlayer player, Vec3 dir) {
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        double rx = -Mth.cos(yaw), rz = -Mth.sin(yaw);
        double z = dir.x * fx + dir.z * fz, x = dir.x * rx + dir.z * rz;
        return ShieldFxRules.side(x, z);
    }

    /** 0.1.11.299: hits shown at once at most; more are the newest. */
    static final int MAX_PATCHES = 4;
    private static final Patch[] PATCHES = {new Patch(), new Patch(), new Patch(), new Patch()};

    /** One hit's patch: where on the screen it starts, how far its ring has run, how faded it is. */
    private static final class Patch {
        float sx, sy, rad, k, front, squash, age;
        int rgb;

        void set(char side, float age, int rgb, int w, int h) {
            sx = side == 'L' ? 0 : side == 'R' ? w : w / 2F;
            sy = side == 'F' ? 0 : side == 'B' ? h : h * 0.45F;
            rad = h * (side == 'F' || side == 'B' ? 0.55F : 0.6F);
            squash = side == 'F' || side == 'B' ? 1.4F : 1F;
            k = 1 - age / ShieldFxRules.PATCH_TICKS;
            front = age * h / 30F;
            this.age = age;
            this.rgb = rgb;
        }

        float at(float x, float y) {
            float dy = (y - sy) * squash;
            float d = (float) Math.sqrt((x - sx) * (x - sx) + dy * dy);
            float ring = Math.abs(d - front) < 10 ? 0.6F : 0F;
            return (Mth.clamp((1 - d / rad) * 1.2F, 0, 1) * 0.9F + ring) * k;
        }
    }

    /** The slot of the oldest patch kept if it is older than {@code age}; -1 when all are newer. */
    private static int older(int n, float age) {
        int at = -1;
        float most = age;
        for (int i = 0; i < n; i++) if (PATCHES[i].age > most) { most = PATCHES[i].age; at = i; }
        return at;
    }

    /** The patches in one field: each cell as bright as all of them together, in the colour of the brightest. */
    private static void patches(GuiGraphics g, int w, int h, int n) {
        hexCells(g, w, h, (x, y) -> {
            float sum = 0, best = 0;
            int rgb = 0;
            for (int i = 0; i < n; i++) {
                float a = PATCHES[i].at(x, y);
                sum += a;
                if (a > best) { best = a; rgb = PATCHES[i].rgb; }
            }
            return sum < 0.03F ? 0 : FcsDraw.argb(rgb, Math.min(1, sum) * 0.8F);
        });
    }

    private static void shatter(GuiGraphics g, int w, int h, float age) {
        if (age < ShieldFxRules.BREAK_TICKS) {
            float k = age / ShieldFxRules.BREAK_TICKS;
            // red rim: bands from the edge inwards
            int t = Math.max(1, h / 90);
            for (int i = 0; i < 16; i++) {
                float a = 0.26F * (1 - k) * (1 - i / 16F) * (1 - i / 16F);
                int c = FcsDraw.argb(0xFF2828, a), b = i * t;
                g.fill(0, b, w, b + t, c);
                g.fill(0, h - b - t, w, h - b, c);
                g.fill(b, b + t, b + t, h - b - t, c);
                g.fill(w - b - t, b + t, w - b, h - b - t, c);
            }
            // shards: hex outlines from the rim, outwards and falling
            for (int i = 0; i < 40; i++) {
                float j = ((i * 7919) % 97) / 97F, j2 = ((i * 104729) % 89) / 89F;     // fixed scatter per shard
                double ang = (i + j * 0.8) / 40.0 * Math.PI * 2;
                float rad = 0.32F + 0.14F * j2, speed = 2.5F + 4F * j;
                float x = (float) (w / 2F + Math.cos(ang) * w * rad + Math.cos(ang) * age * speed);
                float y = (float) (h / 2F + Math.sin(ang) * h * rad + Math.sin(ang) * age * speed + age * age * 0.12F);
                hexOutline(g, x, y, 6 * (1 - k * 0.5F), age * 0.3F + i, 1.3F, FcsDraw.argb(0xE6F6FF, 1 - k));
                hexOutline(g, x, y, 4 * (1 - k * 0.5F), age * 0.3F + i, 1F, FcsDraw.argb(ShieldFxRules.BLUE, 1 - k));
            }
        }
        float a = 1 - age / ShieldFxRules.BREAK_TEXT_TICKS;
        FcsDraw.textCentered(g, Component.translatable("hud.mio_icif.shield.down").getString(), w / 2F, h / 2F + 22,
            FcsDraw.argb(ShieldFxRules.RED, a), 1F);
    }

    private static void sweep(GuiGraphics g, int w, int h, float age, int rgb) {
        float u = age / 10F, fade = 1 - age / ShieldFxRules.RECHARGE_TICKS;
        hexField(g, w, h, rgb, (x, y) -> {
            float d = Math.min(Math.min(x, y), Math.min(w - x, h - y));
            return Mth.clamp(1 - Math.abs(d - u * 30) / 10, 0, 1) * fade;
        });
        FcsDraw.textCentered(g, Component.translatable("hud.mio_icif.shield.recharging").getString(), w / 2F, h / 2F + 22,
            FcsDraw.argb(rgb, 0.9F * fade), 1F);
    }

    interface Field { float at(float x, float y); }

    /** Flat-top hex cells over the screen; each cell drawn with the alpha {@code field} gives at its centre. */
    private static void hexField(GuiGraphics g, int w, int h, int rgb, Field field) {
        hexCells(g, w, h, (x, y) -> {
            float a = field.at(x, y);
            return a < 0.03F ? 0 : FcsDraw.argb(rgb, Math.min(1, a) * 0.8F);
        });
    }

    interface Cell { int argb(float x, float y); }

    /**
     * Flat-top hex cells over the screen, each in the colour {@code cell} gives at its centre (0: none). 0.1.11.299 (D3): the
     * cells are at least as large on the screen as at GUI scale 3 (at GUI scale 1 there were nine times as many).
     */
    private static void hexCells(GuiGraphics g, int w, int h, Cell cell) {
        double scale = Minecraft.getInstance().getWindow().getGuiScale();
        float r = ShieldFxRules.CELL * (float) Math.max(1, ShieldFxRules.CELL_SCALE / Math.max(1, scale));
        float line = 0.8F * (float) Math.max(1, ShieldFxRules.CELL_SCALE / Math.max(1, scale));
        float dx = r * 1.5F, dy = r * (float) Math.sqrt(3);
        int cols = (int) (w / dx) + 2, rows = (int) (h / dy) + 2;
        for (int c = 0; c < cols; c++) {
            float x = c * dx;
            for (int rr = 0; rr < rows; rr++) {
                float y = rr * dy + ((c & 1) == 1 ? dy / 2 : 0);
                int argb = cell.argb(x, y);
                if (argb != 0) hexOutline(g, x, y, r - 0.6F, 0, line, argb);
            }
        }
    }

    private static void hexOutline(GuiGraphics g, float cx, float cy, float r, float rot, float width, int argb) {
        float px = cx + r * Mth.cos(rot), py = cy + r * Mth.sin(rot);
        for (int k = 1; k <= 6; k++) {
            float ang = rot + k * Mth.PI / 3;
            float nx = cx + r * Mth.cos(ang), ny = cy + r * Mth.sin(ang);
            FcsDraw.line(g, px, py, nx, ny, width, argb);
            px = nx;
            py = ny;
        }
    }

    static {
        ClientState.onSessionEnd(() -> { breakAt = rechargeAt = -100_000; trend = 0; wasBroken = false; });
    }

    /** True while the own shield is down and not yet full again. */
    static boolean broken() {
        return wasBroken;
    }

    /** The deflector colour (the module colour). */
    static int blue() {
        return SuitModuleType.DEFLECTOR.color();
    }
}
