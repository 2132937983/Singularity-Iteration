// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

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

/**
 * 0.1.11.288: the own shield points on screen ({@link com.miophas.singularity_iteration.common.suit.SuitShield}).
 * <ul>
 *   <li>The shield row: ten hexes above the armour bar (each a tenth of the pool), in the deflector blue; red and
 *       flickering below {@link ShieldFxRules#LOW}; empty red outlines while the shield is down.</li>
 *   <li>A hit: a patch of hex cells on the screen edge the hit came from, with a ring running out of it.</li>
 *   <li>The break: hex shards fly out from the screen rim, the rim glows red, "Shield down".</li>
 *   <li>The refill start: a band of hex cells runs in from the screen rim, "Shield recharging".</li>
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
            if (trend < 0 && !SuitSensorData.shieldBooting()) rechargeAt = ms;
            trend = 1;
        }
        if (now >= max - 0.01F) wasBroken = false;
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
        // hits on the own shield: a patch on the side they came from
        for (SuitSensorData.Hit hit : SuitSensorData.shieldHits()) {
            if (hit.entityId() != player.getId()) continue;
            float age = (ms - hit.startMs()) / 50F;                               // ticks
            if (age > ShieldFxRules.PATCH_TICKS) continue;
            patch(g, w, h, side(player, new Vec3(hit.dx(), hit.dy(), hit.dz())), age, hit.charge() < ShieldFxRules.LOW ? ShieldFxRules.RED : primary);
        }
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

    private static void patch(GuiGraphics g, int w, int h, char side, float age, int rgb) {
        float sx = side == 'L' ? 0 : side == 'R' ? w : w / 2F;
        float sy = side == 'F' ? 0 : side == 'B' ? h : h * 0.45F;
        float rad = h * (side == 'F' || side == 'B' ? 0.55F : 0.6F);
        float k = 1 - age / ShieldFxRules.PATCH_TICKS;
        float front = age * h / 30F;
        hexField(g, w, h, rgb, (x, y) -> {
            float dy = (y - sy) * (side == 'F' || side == 'B' ? 1.4F : 1F);
            float d = (float) Math.sqrt((x - sx) * (x - sx) + dy * dy);
            float ring = Math.abs(d - front) < 10 ? 0.6F : 0F;
            return (Mth.clamp((1 - d / rad) * 1.2F, 0, 1) * 0.9F + ring) * k;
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
        float r = ShieldFxRules.CELL;
        float dx = r * 1.5F, dy = r * (float) Math.sqrt(3);
        int cols = (int) (w / dx) + 2, rows = (int) (h / dy) + 2;
        for (int c = 0; c < cols; c++) {
            float x = c * dx;
            for (int rr = 0; rr < rows; rr++) {
                float y = rr * dy + ((c & 1) == 1 ? dy / 2 : 0);
                float a = field.at(x, y);
                if (a < 0.03F) continue;
                hexOutline(g, x, y, r - 0.6F, 0, 0.8F, FcsDraw.argb(rgb, Math.min(1, a) * 0.8F));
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

    /** Clears the remembered events (logout). */
    static void clear() {
        breakAt = rechargeAt = -100_000;
        trend = 0;
        wasBroken = false;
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
