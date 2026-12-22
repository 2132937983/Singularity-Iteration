// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.flight;

import static com.miophas.singularity_iteration.common.client.suit.flight.LocalFlight.FLIGHT;

import com.miophas.singularity_iteration.common.client.hud.FlightRing;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.FcsProjection;
import com.miophas.singularity_iteration.common.suit.ManeuverMode;
import com.miophas.singularity_iteration.common.suit.ManeuverRules;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;

/** Reads the own flight into the {@link FlightRing} (0.1.11.444). After three seconds without motion the ring rests. */
@SuppressWarnings("null")
public final class FlightHud {
    private FlightHud() {}

    private static final long FOLD_MS = 3000;
    private static final FlightRing.State RING = new FlightRing.State();
    /** Wall-clock times: the last motion in flight, and the own events. */
    private static long movingAt, breachAt, slipstreamAt;
    /** Blocks flown, and the speed a moment ago. */
    private static float way, slower;
    static { ClientState.onSessionEnd(() -> { movingAt = breachAt = slipstreamAt = 0; way = slower = 0; }); }

    static void flashBreach() { breachAt = System.currentTimeMillis(); }
    static void flashSlipstream() { slipstreamAt = System.currentTimeMillis(); }

    /** It hovers and nothing is asked of it. */
    public static boolean still() { return System.currentTimeMillis() - movingAt > FOLD_MS; }

    /** Speed at the rim of the view: near the barrier and past it. */
    public static void rim(HudInk ink, Visor.Frame f) {
        if (!f.firstPerson || !FcsClientConfig.motionFx()) return;
        long now = System.currentTimeMillis();
        double phase = ManeuverRules.phaseIndex(FLIGHT.speed(f.partial));
        float slip = FLIGHT.slipBlend(), fast = Mth.clamp(Math.max((float) (phase - 0.8) / 0.5F, slip), 0, 1), soft = Math.min(1, FcsClientConfig.flashScale());
        if (fast > 0.02F) ink.rim(HudInk.RIM_STREAKS, HudInk.WAVE, 0, HudInk.PI, 0.6F + 0.4F * slip, 1, ink.time, 0.4F + 0.6F * fast, slip > 0.3F ? HudInk.BLUE : HudInk.REST, 0.55F * fast * (0.4F + 0.6F * soft));
        for (long at : new long[]{breachAt, slipstreamAt}) {
            float age = (now - at) / 1000F;
            if (age < 0.6F) ink.rim(HudInk.RIM_WAVE, HudInk.WAVE, 0, HudInk.PI, 0.55F, 1, age, 0.2F + 4 * age, HudInk.REST, 0.8F * (1 - age / 0.6F) * soft);
        }
    }

    /** Reads the flight, once a picture before anything of it is drawn. */
    public static void read(Visor.Frame f) {
        LocalPlayer player = f.player;
        FlightRing.State s = RING;
        FrameCore core = FrameCores.core(player.getItemBySlot(EquipmentSlot.CHEST));
        boolean graviton = core == FrameCore.GRAVITON;
        double speed = FLIGHT.speed(f.partial), climb = (player.getY() - player.yo) * 20;
        float throttle = FLIGHT.throttle(f.partial), slip = FLIGHT.slipBlend();
        long now = System.currentTimeMillis();
        s.kmh = (float) (speed * 20 * 3.6);
        if (throttle > 0 || slip > 0.02F || FLIGHT.autopilot() || s.kmh > 3 || Math.abs(climb) > 1) movingAt = now;
        s.core = graviton ? FlightRing.WELL : core == FrameCore.PROPULSION ? FlightRing.THRUST : FlightRing.PLAIN;
        // the scale widens with the slipstream instead of jumping
        double top = Mth.lerp(slip, ManeuverRules.topSpeed(graviton, core == FrameCore.PROPULSION, false), ManeuverRules.SLIPSTREAM_TOP_SPEED);
        s.share = Mth.clamp((float) (speed / top), 0, 1);
        s.barrier = Mth.clamp((float) (ManeuverRules.PHASE_BREACH_SPEED / top), 0.1F, 1);
        s.phase = (float) ManeuverRules.phaseIndex(speed);
        s.slip = slip;
        s.throttle = Mth.clamp(throttle, 0, 1);
        slower += ((float) speed - slower) * (1 - (float) Math.exp(-3 * f.seconds));
        s.gain = Mth.clamp(((float) speed - slower) * 3.2F, -1, 1);
        way = (way + (float) speed * 20 * f.seconds) % 8192;
        s.way = way;
        s.load = FLIGHT.gLoad();
        s.height = (float) Mth.lerp(f.partial, player.yo, player.getY());
        double ground = LocalFlight.altitude();
        s.ground = ground >= 127.5 ? 128 : (float) ground;
        s.climb = (float) climb;
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        long energy = SuitModules.energy(chest), max = chest.getItem() instanceof AbstractElectricArmor a ? a.getMaxEnergy(chest) : 1;
        double cost = ManeuverMode.costPerTick(speed);
        s.energy = Mth.clamp((float) (energy / (double) Math.max(1, max)), 0, 1);
        s.lasts = cost <= 0 ? -1 : (float) Math.min(1.0E6, energy / cost / 20);
        s.heading = Mth.wrapDegrees(player.getViewYRot(f.partial) + 180);
        for (int i = 0; i < 4; i++) s.winds[i] = WINDS[i];
        var stage = ManeuverRules.stage(speed, throttle, graviton, FLIGHT.slipstream(), Flyers.supersonic(player));
        s.mode = Component.translatable("hud.mio_icif.flight.mode." + (graviton ? "graviton" : stage.hudKey));
        Component hold = FLIGHT.autopilot() ? word("autopilot") : FLIGHT.locked() ? word("slock") : null;
        if (FLIGHT.chunkBuffered()) hold = hold == null ? word("buffer") : hold.copy().append(" \u00b7 ").append(word("buffer"));
        s.hold = hold;
        s.inside = f.firstPerson;
        s.terrain = f.firstPerson && !FLIGHT.slamming() ? ManeuverRules.terrainWarning(ground, speed, climb / 20) : 0;
        s.terrainWord = s.terrain == 0 ? null : word(s.terrain == 2 ? "pull_up" : "terrain");
        s.sinceBreach = (now - breachAt) / 1000F;
        s.sinceSlip = (now - slipstreamAt) / 1000F;
        s.pathX = s.horizonX0 = Float.NaN;
        s.way_ = NOWHERE;
        if (f.firstPerson) inWorld(f, s);
    }

    /** What of it stands on the world. */
    public static void world(HudInk ink, Visor.Frame f) { FlightRing.world(ink, RING, f.cx, f.cy); }

    /** Returns the radius of the ring in units: what else has a direction goes round it. */
    public static float draw(HudInk ink, Visor.Frame f, float dim) {
        FlightRing.draw(ink, RING, f.cx, f.cy, dim, f.calm);
        return Mth.lerp(dim, FlightRing.base(f.view) * 0.83F, FlightRing.radius(f.view, RING));
    }

    /** Where the words over the ring begin: messages end above. */
    public static float top(HudInk ink, Visor.Frame f) { return f.cy - FlightRing.radius(f.view, RING) - 13 - ink.height(5.5F) * (RING.hold == null ? 1 : 2.2F); }

    private static final Component[] WINDS = {Component.translatable("hud.mio_icif.holo.n"), Component.translatable("hud.mio_icif.holo.e"),
        Component.translatable("hud.mio_icif.holo.s"), Component.translatable("hud.mio_icif.holo.w")};
    private static final float[] NOWHERE = {};
    private static final double[] AHEAD = {14, 28, 44, 64};

    private static Component word(String key) { return Component.translatable("hud.mio_icif.flight." + key); }

    private static void inWorld(Visor.Frame f, FlightRing.State s) {
        Vec3 eye = f.player.getEyePosition(f.partial), velocity = FLIGHT.velocity();
        if (velocity.lengthSqr() > 1.0E-3) {   // where the flyer really goes
            float[] p = FcsProjection.project(eye.add(velocity.normalize().scale(40)));
            if (p != null) {
                s.pathX = p[0];
                s.pathY = p[1];
            }
        }
        double yaw = Math.toRadians(f.player.getViewYRot(f.partial));
        float[] a = FcsProjection.project(eye.add(-Math.sin(yaw - 0.3) * 200, 0, Math.cos(yaw - 0.3) * 200)), b = FcsProjection.project(eye.add(-Math.sin(yaw + 0.3) * 200, 0, Math.cos(yaw + 0.3) * 200));
        if (a != null && b != null) {
            s.horizonX0 = a[0];
            s.horizonY0 = a[1];
            s.horizonX1 = b[0];
            s.horizonY1 = b[1];
        }
        if (!FLIGHT.autopilot()) return;
        Vec3 heading = FLIGHT.heading();
        s.way_ = new float[AHEAD.length * 2];
        for (int i = 0; i < AHEAD.length; i++) {
            float[] p = FcsProjection.project(eye.x + heading.x * AHEAD[i], Mth.lerp(Math.min(1, AHEAD[i] / 28), eye.y - 0.35, FLIGHT.guideAltitude()), eye.z + heading.z * AHEAD[i]);
            s.way_[i * 2] = p == null ? Float.NaN : p[0];
            s.way_[i * 2 + 1] = p == null ? 0 : p[1];
        }
    }
}
