// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.flight;

import static com.miophas.singularity_iteration.common.client.suit.flight.LocalFlight.FLIGHT;

import com.miophas.singularity_iteration.common.client.suit.AsciiHud;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import com.miophas.singularity_iteration.common.client.suit.FcsProjection;
import com.miophas.singularity_iteration.common.client.suit.VisorHudPrimitives;
import com.miophas.singularity_iteration.common.suit.ManeuverMode;
import com.miophas.singularity_iteration.common.suit.ManeuverRules;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The flight part of the visor (0.1.7.34; its own class since 0.1.11.421): boresight and flight path, terrain warning, autopilot
 * guide, mode line, and the two arcs with speed and altitude. After 3 s without motion only the mode line stays.
 */
@SuppressWarnings("null")
public final class FlightHud {
    private FlightHud() {}

    private static final int MAGENTA = 0xFF5AE8;
    private static final long FOLD_MS = 3000, BREACH_MS = 450, SLIPSTREAM_MS = 550;
    /** Wall-clock times: the last motion in flight, and the own events that flash at the edge of the first-person view. */
    private static long movingAt, breachAt, slipstreamAt;

    static void flashBreach() { breachAt = System.currentTimeMillis(); }
    static void flashSlipstream() { slipstreamAt = System.currentTimeMillis(); }

    /** What all parts use in one frame. @param vs vertical speed in blocks per second; @param color of the flight stage */
    private record Frame(GuiGraphics g, LocalPlayer player, int w, int h, float cx, float cy, float partial, long now,
                         int primary, int color, double speed, float throttle, double vs, FrameCore core, ManeuverRules.Stage stage) {
        double phase() { return ManeuverRules.phaseIndex(speed); }
        boolean fast() { return stage == ManeuverRules.Stage.PHASE_BREACH || stage == ManeuverRules.Stage.METRIC_SLIPSTREAM; }
        boolean graviton() { return core == FrameCore.GRAVITON; }
        void line(float x0, float y0, float x1, float y1, float width, int color, float alpha) {
            VisorHudPrimitives.opticalLine(g, x0, y0, x1, y1, width, color, alpha);
        }
        void text(String text, float x, float y, int color, float scale) { AsciiHud.text(g, text, x, y, color, scale); }
    }

    public static void render(GuiGraphics g, int w, int h, int primary, float partial) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        FrameCore core = FrameCores.core(player.getItemBySlot(EquipmentSlot.CHEST));
        double speed = FLIGHT.speed(partial), vs = (player.getY() - player.yo) * 20;
        float throttle = FLIGHT.throttle(partial);
        var stage = ManeuverRules.stage(speed, throttle, core == FrameCore.GRAVITON, FLIGHT.slipstream(), Flyers.supersonic(player));
        int color = switch (stage) {
            case METRIC_SLIPSTREAM -> MAGENTA;
            case PHASE_BREACH -> VisorHudPrimitives.AMBER;
            default -> core == FrameCore.GRAVITON ? VisorHudPrimitives.GOLD : primary;
        };
        long now = System.currentTimeMillis();
        var f = new Frame(g, player, w, h, w / 2F, h / 2F, partial, now, primary, color, speed, throttle, vs, core, stage);
        if (throttle > 0 || FLIGHT.slipBlend() > 0.02F || FLIGHT.autopilot() || kmh(speed) > 3 || Math.abs(vs) > 1) movingAt = now;
        boolean folded = now - movingAt > FOLD_MS;
        if (LocalFlight.firstPerson()) {
            if (FLIGHT.autopilot()) guide(f);
            boresight(f);
            flightPath(f);
            if (!folded) horizon(f);
            terrain(f);
            if (FcsClientConfig.vaporEffects()) {
                edgeFlash(f, (now - breachAt) / (float) BREACH_MS, 0.9F, 10F, 6F, 1.5F, 0xEAF6FF, 0.10F, 0xF4FBFF, 0.45F);
                edgeFlash(f, (now - slipstreamAt) / (float) SLIPSTREAM_MS, 0.84F, 12F, 7F, 1.6F, MAGENTA, 0.14F, 0x78EEFF, 0.50F);
                streaks(f);
            }
        }
        modeLine(f);
        if (folded) return;
        float radius = Math.min(w * 0.21F, 92F);
        speedArc(f, radius);
        energyArc(f, radius);
        cards(f, radius);
    }

    private static double kmh(double speed) { return speed * 20 * 3.6; }

    /** The path the autopilot will fly, as chevrons in the world. */
    private static void guide(Frame f) {
        Vec3 heading = FLIGHT.heading();
        double guideY = FLIGHT.guideAltitude();
        float[] prevPt = null;
        double[] dists = {14.0, 28.0, 44.0, 64.0};
        for (int i = 0; i < dists.length; i++) {
            Vec3 wp = new Vec3(f.player.getX() + heading.x * dists[i],
                Mth.lerp(Math.min(1.0, dists[i] / 28.0), f.player.getEyeY() - 0.35, guideY),
                f.player.getZ() + heading.z * dists[i]);
            float[] pt = FcsProjection.project(wp);
            if (pt == null) continue;
            float px = Mth.clamp(pt[0], 24, f.w - 24), py = Mth.clamp(pt[1], 24, f.h - 24);
            float aSeg = 0.78F - i * 0.14F;
            if (prevPt != null) {
                f.line(prevPt[0], prevPt[1], px, py, 1.0F, VisorHudPrimitives.CYAN, aSeg);
            }
            float ch = 5.5F - i * 0.9F;
            f.line(px - ch * 1.4F, py + ch * 0.55F, px, py - ch * 0.45F, 1.0F, VisorHudPrimitives.CYAN, aSeg);
            f.line(px, py - ch * 0.45F, px + ch * 1.4F, py + ch * 0.55F, 1.0F, VisorHudPrimitives.CYAN, aSeg);
            prevPt = new float[]{px, py};
        }
    }

    /** The nose. */
    private static void boresight(Frame f) {
        f.line(f.cx - 10, f.cy, f.cx - 4, f.cy, 1.2F, VisorHudPrimitives.WHITE, 0.92F);
        f.line(f.cx + 4, f.cy, f.cx + 10, f.cy, 1.2F, VisorHudPrimitives.WHITE, 0.92F);
        f.line(f.cx - 4, f.cy, f.cx - 2, f.cy + 3, 1.2F, VisorHudPrimitives.WHITE, 0.92F);
        f.line(f.cx + 4, f.cy, f.cx + 2, f.cy + 3, 1.2F, VisorHudPrimitives.WHITE, 0.92F);
    }

    /** Where the flyer really goes. */
    private static void flightPath(Frame f) {
        Vec3 velocity = FLIGHT.velocity();
        if (velocity.lengthSqr() <= 1.0E-3) return;
        Vec3 eye = f.player.getEyePosition(f.partial);
        float[] fpm = FcsProjection.project(eye.add(velocity.normalize().scale(40)));
        if (fpm != null) {
            float x = Mth.clamp(fpm[0], 30, f.w - 30), y = Mth.clamp(fpm[1], 30, f.h - 30);
            VisorHudPrimitives.opticalArc(f.g, x, y, 4.5F, 0F, (float) (Math.PI * 2), 1.2F, f.color, 0.92F);
            f.line(x - 11, y, x - 4.5F, y, 1.1F, f.color, 0.90F);
            f.line(x + 4.5F, y, x + 11, y, 1.1F, f.color, 0.90F);
            f.line(x, y - 4.5F, x, y - 8.5F, 1.1F, f.color, 0.90F);
        }
    }

    /** Two short wings that tilt with the bank. */
    private static void horizon(Frame f) {
        float rollRad = (float) Math.toRadians(-LocalFlight.roll());
        float cr = (float) Math.cos(rollRad), sr = (float) Math.sin(rollRad);
        for (int side : new int[]{-1, 1}) {
            float x0 = f.cx + side * 36F * cr, y0 = f.cy + side * 36F * sr;
            float x1 = f.cx + side * 54F * cr, y1 = f.cy + side * 54F * sr;
            f.line(x0, y0, x1, y1, 0.9F, f.color, 0.55F);
            f.line(x0, y0, x0 - 3.5F * sr, y0 + 3.5F * cr, 0.9F, f.color, 0.55F);
        }
    }

    /** Ground too near for this speed; red and pulsing: pull up. */
    private static void terrain(Frame f) {
        int warn = FLIGHT.slamming() ? 0 : ManeuverRules.terrainWarning(LocalFlight.altitude(), f.speed, f.vs / 20);
        if (warn <= 0) return;
        float pulse = warn == 2 ? (0.55F + 0.45F * Math.abs((float) Math.sin(f.now * 0.014))) : 0.85F;
        int wCol = warn == 2 ? VisorHudPrimitives.RED : VisorHudPrimitives.AMBER;
        float wy = f.cy + 20F;
        f.line(f.cx - 14F, wy + 5F, f.cx, wy, 1.3F, wCol, pulse);
        f.line(f.cx, wy, f.cx + 14F, wy + 5F, 1.3F, wCol, pulse);
        AsciiHud.centred(f.g, warn == 2 ? "hud.mio_icif.flight.pull_up" : "hud.mio_icif.flight.terrain",
            f.cx, wy + 7F, FcsDraw.argb(wCol, pulse), 0.58F);
    }

    /** A ring that closes in from the corners. @param age 0..1 */
    private static void edgeFlash(Frame f, float age, float end, float wide, float inset, float thin, int glow, float glowAlpha, int line, float lineAlpha) {
        if (age < 0 || age >= 1) return;
        float left = (1 - age) * (1 - age), r = Mth.lerp(1 - left, (float) Math.hypot(f.cx, f.cy), Math.min(f.cx, f.cy) * end);
        FcsDraw.circle(f.g, f.cx, f.cy, r, wide, FcsDraw.argb(glow, glowAlpha * left));
        FcsDraw.circle(f.g, f.cx, f.cy, r - inset, thin, FcsDraw.argb(line, lineAlpha * left));
    }

    /** Streaks at both sides near and past the barrier. */
    private static void streaks(Frame f) {
        float slip = FLIGHT.slipBlend();
        if (f.phase() < 0.80 && slip <= 0.05F) return;
        float str = Mth.clamp(Math.max((float) ((f.phase() - 0.80) / 0.35), slip), 0F, 1F);
        int streakCol = slip > 0.25F ? 0xF5B8FF : 0xDCEEFF;
        float r0 = Math.min(f.w, f.h) * 0.42F, r1 = Math.min(f.w, f.h) * (0.54F + 0.05F * slip);
        for (int side : new int[]{-1, 1}) {
            for (int k = 0; k < 5; k++) {
                double ang = Math.toRadians(-28 + k * 14);
                float x0 = f.cx + side * (float) Math.cos(ang) * r0, y0 = f.cy + (float) Math.sin(ang) * r0 * 0.72F;
                float x1 = f.cx + side * (float) Math.cos(ang) * r1, y1 = f.cy + (float) Math.sin(ang) * r1 * 0.72F;
                f.line(x0, y0, x1, y1, 1.0F + 0.4F * slip, streakCol, 0.44F * str);
            }
        }
    }

    /** Heading, mode and what holds the flight. */
    private static void modeLine(Frame f) {
        String modeKey = f.graviton() ? "graviton" : f.stage.hudKey;
        float yaw = Mth.wrapDegrees(f.player.getViewYRot(f.partial) + 180F);
        int hdg = Math.round(Math.floorMod((int) yaw, 360));
        var brow = Component.literal(String.format(Locale.ROOT, "%03d°  |  ", hdg))
            .append(Component.translatable("hud.mio_icif.flight.mode." + modeKey));
        if (f.fast()) brow.append(Component.literal(String.format(Locale.ROOT, " \u03A6 %.2f \u25B2", f.phase())));
        if (FLIGHT.autopilot()) brow.append(Component.literal("  |  ")).append(Component.translatable("hud.mio_icif.flight.autopilot"));
        else if (FLIGHT.locked()) brow.append(Component.literal("  |  ")).append(Component.translatable("hud.mio_icif.flight.slock"));
        if (FLIGHT.chunkBuffered()) brow.append(Component.literal("  |  ")).append(Component.translatable("hud.mio_icif.flight.buffer"));
        VisorHudPrimitives.topBrowPill(f.g, f.cx, 7F, f.w, brow, f.color, 0.95F);
    }

    /** Left: throttle, or the speed in the slipstream, with a notch at the barrier. */
    private static void speedArc(Frame f, float radius) {
        float slip = FLIGHT.slipBlend();
        float aL0 = (float) Math.toRadians(235), aL1 = (float) Math.toRadians(305);
        VisorHudPrimitives.opticalArc(f.g, f.cx, f.cy, radius, aL0, aL1, 2.2F, f.color, 0.22F);
        float arcFill = FLIGHT.slipstream() ? Mth.clamp((float) (f.speed / ManeuverRules.SLIPSTREAM_TOP_SPEED), 0F, 1F) : Mth.clamp(f.throttle, 0F, 1F);
        if (arcFill > 0.01F) {
            VisorHudPrimitives.opticalArc(f.g, f.cx, f.cy, radius, aL0, Mth.lerp(arcFill, aL0, aL1), 2.2F, f.color, 0.92F);
        }
        // Phase Breach notch on left arc
        double topForNotch = ManeuverRules.topSpeed(f.graviton(), f.core == FrameCore.PROPULSION, FLIGHT.slipstream());
        float breachFrac = Mth.clamp((float) (ManeuverRules.PHASE_BREACH_SPEED / Math.max(0.1, topForNotch)), 0.1F, 1.0F);
        float shockAng = Mth.lerp(breachFrac, aL0, aL1);
        f.line(
            f.cx + (float) Math.sin(shockAng) * (radius - 4F), f.cy - (float) Math.cos(shockAng) * (radius - 4F),
            f.cx + (float) Math.sin(shockAng) * (radius + 4F), f.cy - (float) Math.cos(shockAng) * (radius + 4F),
            1.1F, VisorHudPrimitives.AMBER, 0.85F);

        if (slip > 0.05F) {
            VisorHudPrimitives.curvedWave(f.g, f.cx, f.cy + 38F, f.cx - 44F, f.cx + 44F, 4.5F, 44F,
                1.6F * slip, 22F, (f.now % 100_000L) * 0.018F, 0.15F, MAGENTA, 0.72F * slip, 20);
        }
    }

    /** Right: the energy of the chestplate. */
    private static void energyArc(Frame f, float radius) {
        ItemStack chest = f.player.getItemBySlot(EquipmentSlot.CHEST);
        long e = SuitModules.energy(chest), max = chest.getItem() instanceof AbstractElectricArmor a ? a.getMaxEnergy(chest) : 1;
        float euFrac = Mth.clamp((float) ((double) e / Math.max(1L, max)), 0F, 1F);
        float aR0 = (float) Math.toRadians(125), aR1 = (float) Math.toRadians(55);
        VisorHudPrimitives.opticalArc(f.g, f.cx, f.cy, radius, aR1, aR0, 2.2F, f.primary, 0.22F);
        if (euFrac > 0.01F) {
            VisorHudPrimitives.opticalArc(f.g, f.cx, f.cy, radius, Mth.lerp(euFrac, aR0, aR1), aR0, 2.2F, f.primary, 0.90F);
        }
    }

    /** Speed, g-load and phase; altitude, clearance, climb and energy use. */
    private static void cards(Frame f, float radius) {
        float gLoad = FLIGHT.gLoad();
        double altitude = LocalFlight.altitude();
        float sc = 0.62F, big = 1.42F;
        float cardW = 64F, cardH = 35F;
        float lx0 = Math.max(8F, f.cx - radius - 8F - cardW), rx0 = Math.min(f.w - 8F - cardW, f.cx + radius + 8F);
        float cardY = f.cy - cardH / 2F;

        int gCol = gLoad >= 6.5F ? VisorHudPrimitives.RED : gLoad >= 3.5F ? VisorHudPrimitives.AMBER : AsciiHud.DIM;
        VisorHudPrimitives.glassCard(f.g, lx0, cardY, cardW, cardH, f.color, 0.55F, 0.56F);
        f.text(Component.translatable("hud.mio_icif.flight.speed").getString(), lx0 + 4F, cardY + 3F, AsciiHud.DIM, sc);
        f.text(String.format(Locale.ROOT, "%.1fG", gLoad), lx0 + cardW - 22F, cardY + 3F, gCol, 0.56F);
        f.text(String.format(Locale.ROOT, "%.0f", kmh(f.speed)), lx0 + 4F, cardY + 11F, VisorHudPrimitives.WHITE, big);
        f.text(String.format(Locale.ROOT, "\u03A6 %.2f · M %.2f", f.phase(), ManeuverMode.mach(f.speed)),
            lx0 + 4F, cardY + 26F, f.fast() ? f.color : f.primary, 0.52F);

        String raltStr = altitude >= 127.5 ? "R>128m" : String.format(Locale.ROOT, "R %.0fm", altitude);
        int raltCol = altitude < 10.0 && f.speed > 1.2 ? VisorHudPrimitives.AMBER : AsciiHud.DIM;
        VisorHudPrimitives.glassCard(f.g, rx0, cardY, cardW, cardH, f.primary, 0.55F, 0.56F);
        f.text(Component.translatable("hud.mio_icif.flight.alt").getString(), rx0 + 4F, cardY + 3F, AsciiHud.DIM, sc);
        f.text(raltStr, rx0 + cardW - 28F, cardY + 3F, raltCol, 0.54F);
        f.text(String.format(Locale.ROOT, "%.0f", f.player.getY()), rx0 + 4F, cardY + 11F, VisorHudPrimitives.WHITE, big);
        String vsStr = String.format(Locale.ROOT, "%s%.0f · %.0f EU/t", f.vs < -0.5 ? "\u2193" : f.vs > 0.5 ? "\u2191" : "=",
            Math.abs(f.vs), ManeuverMode.costPerTick(f.speed));
        f.text(vsStr, rx0 + 4F, cardY + 26F, f.vs < -15 ? VisorHudPrimitives.RED : f.primary, 0.50F);
    }
}
