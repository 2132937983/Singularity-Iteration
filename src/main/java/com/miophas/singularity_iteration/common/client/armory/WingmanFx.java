// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanMode;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.field.FieldGlow;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.flight.FlightLight;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import com.miophas.singularity_iteration.common.armory.SlashBladeCombat;
import com.miophas.singularity_iteration.common.armory.WingmanHold;
import com.miophas.singularity_iteration.common.armory.WingmanTension;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Wingman effects (0.1.9.1), drawn after the particles with additive light.
 *
 * <ul>
 *   <li><b>Lock-on.</b> When a Wingman takes a target, a scan laser runs from its visor to the
 *       target and a scan ring sweeps the target from the feet to the head. While the lock holds,
 *       a hologram marker stays on the target: three rotating corner brackets that snap in from
 *       twice their size, a diamond above the head and a ground ring with ticks, in the colour of
 *       the Wingman's mode (automatic red, called back cyan), and a faint
 *       tether with a travelling pulse.</li>
 *   <li><b>Muzzle flash, thruster boost.</b> {@link WingmanBurstFx}.</li>
 *   <li><b>Flight.</b> {@link FlightLight}, as for a player.</li>
 *   <li><b>Slash arcs.</b> A melee or blade swing draws a crescent across the front of the suit.</li>
 * </ul>
 * Client option {@code suit_visuals.wingman_fx}; flashes follow the reduced-flashes option.
 */
public final class WingmanFx {
    private WingmanFx() {}

    private static final class State {
        int shots = Integer.MIN_VALUE, boosts = Integer.MIN_VALUE, target = -1;
        int lockTick = -1000;
        Vec3 prevVel = Vec3.ZERO, accel = Vec3.ZERO;
        int seen;
    }

    private static final Int2ObjectOpenHashMap<State> STATES = ClientState.perLevel(new Int2ObjectOpenHashMap<>());

    private static final List<WingmanEntity> NEAR = ClientState.perLevel(new ArrayList<>());
    private static long nearAt = Long.MIN_VALUE;

    static {
        ClientState.onLevelEnd(() -> { nearAt = Long.MIN_VALUE; });
    }

    /** 0.1.11.317 (T10): the targets that got a marker this frame. */
    private static final it.unimi.dsi.fastutil.ints.IntOpenHashSet MARKED = ClientState.perLevel(new it.unimi.dsi.fastutil.ints.IntOpenHashSet());

    /** 0.1.11.298: the Wingmen within 96 blocks of the player, found once a tick for this and {@link WingmanDeployFx}. */
    public static List<WingmanEntity> near(Minecraft mc) {
        long now = mc.level.getGameTime();
        if (now != nearAt) {
            nearAt = now;
            NEAR.clear();
            NEAR.addAll(mc.level.getEntitiesOfClass(WingmanEntity.class, mc.player.getBoundingBox().inflate(96)));
        }
        return NEAR;
    }
    private static int ticks;

    /** Client tick: reads the synced counters, starts effects, spawns the particle parts. */
    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused() || !mc.level.tickRateManager().runsNormally()) return;   // nothing moves: nothing to add
        ticks++;
        if (!FcsClientConfig.wingmanFx()) return;
        for (WingmanEntity w : near(mc)) {
            State s = STATES.computeIfAbsent(w.getId(), k -> new State());
            s.seen = ticks;
            if (s.shots != Integer.MIN_VALUE && w.shotCount() != s.shots) {
                WingmanBurstFx.counted(w, w.shotCount() - s.shots);
            }
            if (s.boosts != Integer.MIN_VALUE && w.boostCount() != s.boosts) {
                WingmanBurstFx.boost(w);
            }
            if (w.lockedTargetId() != s.target) {
                s.target = w.lockedTargetId();
                if (s.target >= 0) s.lockTick = ticks;
            }
            s.shots = w.shotCount();
            s.boosts = w.boostCount();
            Vec3 v = w.getDeltaMovement();
            s.accel = s.accel.scale(0.6).add(v.subtract(s.prevVel).scale(0.4));
            s.prevVel = v;
            fly(w, s);
            WingmanWear.tick(w);
        }
        STATES.int2ObjectEntrySet().removeIf(e -> ticks - e.getValue().seen > 40);
    }

    /** 0.1.11.444: its flight makes the same waves as that of its owner ({@link FlightLight}); on low power they flicker. */
    private static void fly(WingmanEntity w, State s) {
        Vec3 moved = w.position().subtract(w.xo, w.yo, w.zo);
        double speed = moved.length();
        // 0.1.11.450: nothing burns on one that falls or hangs on a line, and a worn thruster gives less and cuts out
        float thrust = w.anim.thrust(1);
        boolean off = w.lowPower() && WingmanTension.flickerOff(w.tickCount, w.getId()), flying = !w.landed() && !w.onFoot() && !w.anim.dead();
        float hover = flying ? Mth.clamp(1F - (float) speed / 0.35F, 0F, 1F) : 0;
        float brake = speed < 0.4 ? 0 : (float) Mth.clamp(-s.accel.dot(moved) / speed * 5, 0, 1);
        double yaw = Math.toRadians(w.yBodyRot), roll = Math.toRadians(w.anim.lean(1)[1]);
        Vec3 right = new Vec3(-Math.cos(yaw) * Math.cos(roll), -Math.sin(roll), -Math.sin(yaw) * Math.cos(roll));
        FlightLight.wingman(w, flying, off, hover, brake, right, WingmanHeat.glow(w) * thrust, w.anim.graviton());
    }

    /** Muzzle point: the end of the barrel as it is drawn (0.1.11.434), else a point before the right hand, along the look. */
    public static Vec3 muzzle(WingmanEntity w, float partial) {
        WingmanMotion.Barrel barrel = WingmanMotion.barrel(w, partial);
        if (barrel != null) return barrel.end();
        Vec3 look = w.getViewVector(partial);
        double yaw = Math.toRadians(Mth.lerp(partial, w.yBodyRotO, w.yBodyRot));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        return w.getPosition(partial).add(0, 1.3, 0).add(right.scale(0.36)).add(look.scale(0.85));
    }

    static float[] modeColour(WingmanMode mode) {
        return switch (mode) {
            case AUTO -> new float[]{1.0F, 0.32F, 0.22F};
            case CLOSE -> new float[]{0.3F, 0.9F, 1.0F};
        };
    }

    /** The world pass. */
    public static void render(WorldFxEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || STATES.isEmpty() || !FcsClientConfig.wingmanFx()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float now = ticks + partial;
        Vec3 cam = event.getCamera().getPosition();
        Vector3f left = event.getCamera().getLeftVector(), up = event.getCamera().getUpVector();
        float flash = FcsClientConfig.flashScale();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = FieldGlow.of(buffers);
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = pose.last().pose();
        MARKED.clear();
        for (var entry : STATES.int2ObjectEntrySet()) {
            Entity e = mc.level.getEntity(entry.getIntKey());
            if (!(e instanceof WingmanEntity w) || !w.isAlive()) continue;
            State s = entry.getValue();
            float[] col = modeColour(w.mode());
            Vec3 pos = w.getPosition(partial);
            // lock-on: scan laser, sweep ring, hologram marker, tether
            Entity t = s.target >= 0 ? mc.level.getEntity(s.target) : null;
            // 0.1.11.309 (audit U7): another player's Wingman shows only the short lock flash, not the lasting tether and marker
            boolean mine = mc.player != null && mc.player.getUUID().equals(w.syncedOwner());
            if (t instanceof LivingEntity target && target.isAlive() && (mine || now - s.lockTick < 14)) {
                float lockAge = now - s.lockTick;
                Vec3 eye = pos.add(0, 1.55, 0);
                Vec3 tc = target.getPosition(partial).add(0, target.getBbHeight() * 0.55, 0);
                if (lockAge < 14) {
                    float a = (1 - lockAge / 14F) * flash;
                    FxDraw.beam(vc, m, eye, tc, cam, 0.035F, col[0], col[1], col[2], 0.9F * a, 0.9F * a);
                    // the scan ring climbs the target
                    float k = Mth.clamp(lockAge / 10F, 0, 1);
                    Vec3 ringAt = target.getPosition(partial).add(0, target.getBbHeight() * k, 0);
                    FxDraw.ring(vc, m, ringAt, new Vec3(0, 1, 0), target.getBbWidth() * 0.75F, 0.12F, col[0], col[1], col[2], 0.9F * a, 28);
                } else if (mine) {
                    // subtle tether with a pulse running to the target (0.1.11.318, T6: brighter as the fight heats up)
                    FxDraw.line(vc, m, eye, tc, cam, 0.010F, col[0], col[1], col[2], 0.09F * WingmanHeat.glow(w));
                    float u = (now * 0.06F) % 1F;
                    Vec3 dot = eye.add(tc.subtract(eye).scale(u));
                    FxDraw.disc(vc, m, dot, tc.subtract(eye), 0.07F, col[0], col[1], col[2], 0.42F, 8);
                }
                // 0.1.11.317 (T10): one marker per target, however many of your Wingmen lock it
                if (mine && MARKED.add(target.getId())) marker(vc, m, target, tc, cam, left, up, col, lockAge, now, partial, WingmanHeat.glow(w));
            }
            WingmanLines.render(vc, m, w, cam, now, partial, flash);
            // the arc of a slash
            float swing = swingOf(w, partial);
            if (swing > 0.02F && !isRanged(w)) slashLight(vc, w, pos.subtract(cam), Math.toRadians(Mth.lerp(partial, w.yBodyRotO, w.yBodyRot)), swing);
        }
        FieldGlow.end(buffers);
        pose.popPose();
    }

    /** How far a slash of a SlashBlade is across; the other strikes draw no arc (0.1.11.428: {@link WingmanStrikeFx}). */
    static float swingOf(WingmanEntity w, float partial) {
        if (w.anim.sinceAction(partial) < w.action().length) return 0;
        return SlashBladeCombat.isBlade(w.getMainHandItem()) ? w.getAttackAnim(partial) : 0;
    }

    /** Weapon-specific {outerR, outerG, outerB, coreR, coreG, coreB} slash palette. */
    static float[] slashPalette(WingmanEntity w) {
        var weapon = w.getMainHandItem();
        if (SlashBladeCombat.isBlade(weapon)) {
            return new float[]{1.0F, 0.45F, 0.72F, 1.0F, 0.94F, 0.98F};
        }
        String path = BuiltInRegistries.ITEM.getKey(weapon.getItem()).getPath();
        if (path.contains("quantum")) {
            return new float[]{0.72F, 0.42F, 1.0F, 1.0F, 0.95F, 1.0F};
        }
        if (path.contains("nano")) {
            return new float[]{0.20F, 1.0F, 0.62F, 0.85F, 1.0F, 0.95F};
        }
        if (path.contains("fire") || path.contains("flame") || path.contains("blaze")) {
            return new float[]{1.0F, 0.42F, 0.14F, 1.0F, 0.94F, 0.60F};
        }
        return new float[]{0.36F, 0.90F, 1.0F, 1.0F, 1.0F, 1.0F};
    }

    /** Dual-layer weapon-colored slash arc whose plane tilts/reverses with the active 3-hit melee combo. */
    private static void slashLight(VertexConsumer vc, WingmanEntity w, Vec3 pos, double yaw, float swing) {
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 centre = pos.add(0, 1.15, 0);
        Matrix4f id = new Matrix4f();
        float[] pal = slashPalette(w);
        int combo = (w.slashData() >> 2) % 3;
        boolean reverse = combo == 1;
        boolean cleave = combo == 2;
        double outerR = cleave ? 1.85 : 1.72;
        double innerR = cleave ? 0.92 : 0.95;
        double coreInR = outerR - 0.22;
        int seg = 18;
        for (int i = 0; i < seg; i++) {
            float k0 = i / (float) seg, k1 = (i + 1F) / seg;
            if (k1 > swing) break;
            float behind = swing - k1;
            if (behind > 0.55F) continue;
            float a = 1 - behind / 0.55F;
            double a0 = Math.toRadians(reverse ? (85 - 170 * k0) : (-85 + 170 * k0));
            double a1 = Math.toRadians(reverse ? (85 - 170 * k1) : (-85 + 170 * k1));
            Vec3 d0, d1;
            if (cleave) {
                // Steep overhead cleave plane
                d0 = fwd.scale(Math.cos(a0)).add(0, -Math.sin(a0) * 0.92, 0).add(right.scale(Math.sin(a0) * 0.25));
                d1 = fwd.scale(Math.cos(a1)).add(0, -Math.sin(a1) * 0.92, 0).add(right.scale(Math.sin(a1) * 0.25));
            } else {
                double tilt = reverse ? 0.36 : -0.40;
                d0 = fwd.scale(Math.cos(a0)).add(right.scale(Math.sin(a0))).add(0, tilt * Math.sin(a0), 0);
                d1 = fwd.scale(Math.cos(a1)).add(right.scale(Math.sin(a1))).add(0, tilt * Math.sin(a1), 0);
            }
            // Outer energy ribbon
            FxDraw.vertex(vc, id, centre.add(d0.scale(innerR)), pal[0], pal[1], pal[2], 0F);
            FxDraw.vertex(vc, id, centre.add(d0.scale(outerR)), pal[0], pal[1], pal[2], 0.72F * a);
            FxDraw.vertex(vc, id, centre.add(d1.scale(outerR)), pal[0], pal[1], pal[2], 0.72F * a);
            FxDraw.vertex(vc, id, centre.add(d1.scale(innerR)), pal[0], pal[1], pal[2], 0F);
            // White-hot leading razor edge
            FxDraw.vertex(vc, id, centre.add(d0.scale(coreInR)), pal[3], pal[4], pal[5], 0.15F * a);
            FxDraw.vertex(vc, id, centre.add(d0.scale(outerR + 0.06)), pal[3], pal[4], pal[5], 0.95F * a);
            FxDraw.vertex(vc, id, centre.add(d1.scale(outerR + 0.06)), pal[3], pal[4], pal[5], 0.95F * a);
            FxDraw.vertex(vc, id, centre.add(d1.scale(coreInR)), pal[3], pal[4], pal[5], 0.15F * a);
        }
    }

    private static boolean isRanged(WingmanEntity w) {
        return WingmanHold.of(w.getMainHandItem()).ranged();
    }

    /** Hologram marker on a locked target. */
    private static void marker(VertexConsumer vc, Matrix4f m, LivingEntity target, Vec3 tc, Vec3 cam, Vector3f leftV, Vector3f upV,
                               float[] col, float lockAge, float now, float partial, float glow) {
        float size = Math.max(target.getBbWidth(), target.getBbHeight()) * 0.62F + 0.25F;
        float snap = lockAge < 6 ? 1 + (1 - lockAge / 6F) * 1.2F : 1;
        float alpha = lockAge < 6 ? 0.4F + 0.6F * (lockAge / 6F) : 0.55F + 0.15F * Mth.sin(now * 0.3F);
        // 0.1.11.318 (T6): the marker brightens and thickens with the fight's heat
        alpha = Math.min(1F, alpha * glow);
        float thick = 1 + (glow - 1) * 0.6F;
        Vec3 l = new Vec3(leftV.x(), leftV.y(), leftV.z()), u = new Vec3(upV.x(), upV.y(), upV.z());
        // three corner brackets at 120 degrees, turning in the camera plane
        float spin = now * 0.04F;
        for (int i = 0; i < 3; i++) {
            double a = spin + i * Math.PI * 2 / 3;
            Vec3 radial = l.scale(Math.cos(a)).add(u.scale(Math.sin(a)));
            Vec3 tangent = l.scale(-Math.sin(a)).add(u.scale(Math.cos(a)));
            Vec3 corner = tc.add(radial.scale(size * snap));
            Vec3 arm1 = corner.subtract(radial.scale(size * 0.32)).add(tangent.scale(size * 0.18));
            Vec3 arm2 = corner.subtract(radial.scale(size * 0.32)).subtract(tangent.scale(size * 0.18));
            FxDraw.line(vc, m, corner, arm1, cam, 0.03F * thick, col[0], col[1], col[2], alpha);
            FxDraw.line(vc, m, corner, arm2, cam, 0.03F * thick, col[0], col[1], col[2], alpha);
        }
        // diamond above the head
        Vec3 top = target.getPosition(partial).add(0, target.getBbHeight() + 0.45 + 0.08 * Mth.sin(now * 0.2F), 0);
        float d = 0.13F;
        Vec3 n = top.add(u.scale(d)), s = top.subtract(u.scale(d)), e = top.add(l.scale(d * 0.7)), w = top.subtract(l.scale(d * 0.7));
        FxDraw.line(vc, m, n, e, cam, 0.025F * thick, col[0], col[1], col[2], alpha);
        FxDraw.line(vc, m, e, s, cam, 0.025F * thick, col[0], col[1], col[2], alpha);
        FxDraw.line(vc, m, s, w, cam, 0.025F * thick, col[0], col[1], col[2], alpha);
        FxDraw.line(vc, m, w, n, cam, 0.025F * thick, col[0], col[1], col[2], alpha);
        // ground ring with ticks, turning the other way
        Vec3 foot = target.getPosition(partial).add(0, 0.04, 0);
        float rr = target.getBbWidth() * 0.85F + 0.2F;
        FxDraw.ring(vc, m, foot, new Vec3(0, 1, 0), rr, 0.06F * thick, col[0], col[1], col[2], alpha * 0.8F, 36);
        for (int i = 0; i < 6; i++) {
            double a = -spin * 1.5 + i * Math.PI / 3;
            Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
            FxDraw.line(vc, m, foot.add(dir.scale(rr + 0.05)), foot.add(dir.scale(rr + 0.3)), cam, 0.03F * thick, col[0], col[1], col[2], alpha);
        }
    }
}
