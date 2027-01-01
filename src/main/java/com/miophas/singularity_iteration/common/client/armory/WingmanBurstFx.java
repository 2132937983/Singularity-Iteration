// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.WingmanBursts;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanMode;
import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.armory.WingmanHold;
import com.miophas.singularity_iteration.common.armory.WingmanRig;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx.Pen;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.item.tools.AbstractEnergyGun;
import com.miophas.singularity_iteration.common.item.tools.WeaponChargeFx;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.436: the light of a Wingman's boosts and shots, with the pen of {@link WingmanStrikeFx} and by the same rule: nothing is a
 * picture laid over the fight, each piece is a trace of what happened and lies in the world. It took the place of a ring round the
 * waist and of a ball of light over the gun.
 *
 * <ul>
 *   <li><b>A boost.</b> Torn flames burst out of the soles and the ports of the back against its direction, with a few arcs; a thin hot
 *       line stays on the real path of each port, cools and tears from where it set off. The colour is that of the light trail. The
 *       legs and the ground are lit; near the ground its dust is blown back.</li>
 *   <li><b>A shot.</b> At the end of the barrel as it is drawn: torn flames, no two alike, a thin hot line, sparks, all in the gun's own
 *       colour; a strong gun also vents to its sides. The gun and the chest are lit. The barrel glows under sustained fire and cools.
 *       One shot is one flash: the flash other shooters have ({@code WeaponChargeFxClient}) is not drawn for a Wingman.</li>
 *   <li><b>An arrow, a trident.</b> No fire: the string trembles, and a thread of air follows it.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class WingmanBurstFx {
    private WingmanBurstFx() {}

    private static final float[] WHITE = {1, 1, 1};
    /** Farther than this from the eye the small things are left out. */
    private static final double NEAR = 40;

    /** The ports: the soles, then the two on the back of the shoulders. */
    private static final int PORTS = 4;

    /** Where the ports were at {@code at}. */
    private record Step(float at, Vec3[] ports) { }

    private record Shot(float at, int seed, float power, float[] rgb) { }

    /** A light on the Wingman itself, for {@link WingmanStrikeFx}: where, how strong, how far it reaches. */
    record Light(Vec3 at, float power, float reach, float[] rgb) { }

    /** What one Wingman's boost and gun leave. */
    private static final class Burst {
        final ArrayDeque<Shot> shots = new ArrayDeque<>();
        final List<Step> path = new ArrayList<>();
        WingmanBursts.Barrel barrel = new WingmanBursts.Barrel();
        Item gun;
        float boostAt = Float.NEGATIVE_INFINITY, looseAt = Float.NEGATIVE_INFINITY;
        Vec3 dir = Vec3.ZERO, ground;
        int seed;
        Light light;
    }

    private static final EntityState<Burst> BURSTS = EntityState.perLife();
    private static final List<AbstractArrow> ARROWS = ClientState.perLevel(new ArrayList<>());

    // ---- what happens

    private static float now(WingmanEntity w, float partial) { return w.tickCount + partial; }

    /** The counter of boosts went up. */
    static void boost(WingmanEntity w) {
        Burst b = BURSTS.getOrCreate(w, Burst::new);
        Vec3 v = w.getDeltaMovement();
        b.dir = v.lengthSqr() > 1.0E-4 ? v.normalize() : w.getViewVector(1).scale(-1);
        b.boostAt = now(w, 0);
        b.seed++;
        b.path.clear();
        b.ground = null;
    }

    /** The gun's message about a shot: it comes together with the bolt. */
    public static void shot(WingmanEntity w, float power, int colour) {
        if (!WingmanBursts.flashes(WingmanHold.of(w.getMainHandItem()))) return;
        float now = now(w, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        Burst b = gun(w);
        b.barrel.told(now);
        fire(b, now, power, colour);
    }

    /** The counter of shots went up by {@code more}: a gun that told nothing of it (an entangled volley, another mod's gun) flashes too. */
    static void counted(WingmanEntity w, int more) {
        ItemStack stack = w.getMainHandItem();
        if (!WingmanBursts.flashes(WingmanHold.of(stack))) return;
        Burst b = gun(w);
        if (b.barrel.untold(now(w, 0), more) <= 0) return;
        if (stack.getItem() instanceof AbstractEnergyGun gun) fire(b, now(w, 0), WeaponChargeFx.power(gun.getEnergyPerShot()), gun.spec().color());
        else fire(b, now(w, 0), 0.5F, 0xFFB45A);
    }

    private static Burst gun(WingmanEntity w) {
        Burst b = BURSTS.getOrCreate(w, Burst::new);
        Item gun = w.getMainHandItem().getItem();
        if (b.gun != gun) {
            b.gun = gun;
            b.barrel = new WingmanBursts.Barrel();
            b.shots.clear();
        }
        return b;
    }

    private static void fire(Burst b, float now, float power, int colour) {
        b.barrel.fired(now, power);
        b.shots.addLast(new Shot(now, ++b.seed, power, GunFlash.flame(colour)));
        while (b.shots.size() > 8) b.shots.removeFirst();
    }

    /** An arrow or a trident of a Wingman is in the world: it has just left the string or the hand. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide || !(event.getEntity() instanceof AbstractArrow arrow) || !(arrow.getOwner() instanceof WingmanEntity w) || arrow.tickCount > 1) return;
        if (ARROWS.size() < 64) ARROWS.add(arrow);
        BURSTS.getOrCreate(w, Burst::new).looseAt = now(w, 0);
    }

    static void tick() { ARROWS.removeIf(a -> a.isRemoved() || a.tickCount > 6); }

    // ---- the light on the Wingman

    /** Keeps the path of the ports up to this frame and finds the light on the Wingman, before anything is drawn. */
    static void follow(WingmanEntity w, float partial) {
        Burst b = BURSTS.get(w);
        if (b == null) return;
        b.light = null;
        float now = now(w, partial), age = now - b.boostAt;
        if (age >= 0 && age <= WingmanBursts.PATH + 1 && (b.path.isEmpty() || now - b.path.getLast().at >= 0.07F)) {
            Vec3[] ports = ports(w, partial);
            if (ports != null) {
                if (b.path.isEmpty()) ground(w, b, ports);
                b.path.add(new Step(now, ports));
            }
        }
        if (age >= 0 && age < WingmanBursts.LIT && !b.path.isEmpty()) {
            Vec3[] p = b.path.getLast().ports;
            b.light = new Light(p[0].lerp(p[1], 0.5).subtract(b.dir.scale(0.22)), 1.9F * glow(age, 1, 0.6F), 0.95F, GunFlash.bright(trail(w), 0.55F + 0.45F * Math.min(1, age / 2)));
        }
        while (!b.shots.isEmpty() && now - b.shots.peekFirst().at > 9) b.shots.removeFirst();
        Shot s = b.shots.peekLast();
        if (s == null || !FcsClientConfig.muzzleFlash()) return;
        float power = (0.7F + 0.95F * s.power) * glow(now - s.at, 0.6F, 0.95F);
        if (power < 0.05F || b.light != null && b.light.power > power) return;
        WingmanMotion.Barrel barrel = WingmanMotion.barrel(w, partial);
        if (barrel != null) b.light = new Light(barrel.end().add(barrel.way().scale(0.1)).add(0, 0.05, 0), power, 0.6F + 0.35F * s.power, GunFlash.bright(s.rgb, 0.7F));
    }

    /** 1 for {@code full} ticks, then falling by {@code rate}. */
    private static float glow(float age, float full, float rate) { return age < full ? 1 : (float) Math.exp((full - age) * rate); }

    /** The light on {@code w} in this frame, or null. */
    @Nullable
    static Light light(WingmanEntity w) {
        Burst b = BURSTS.get(w);
        return b == null ? null : b.light;
    }

    private static float[] trail(WingmanEntity w) { return FieldFrame.shiftColor(w.mode() == WingmanMode.AUTO ? -0.35F : 0.35F); }

    /** Where the ports are, as drawn; null when something else draws the Wingman. */
    @Nullable
    private static Vec3[] ports(WingmanEntity w, float partial) {
        Vec3 at = w.getPosition(partial);
        Matrix4f frame = WingmanRenderer.frame(w, partial, at);
        if (frame == null) return null;
        WingmanRig.Part[] parts = WingmanMotion.parts(w, partial);
        Vec3[] out = new Vec3[PORTS];
        for (int i = 0; i < PORTS; i++) {
            WingmanRig.Part p = parts[i == 0 ? WingmanRig.RIGHT_LEG : i == 1 ? WingmanRig.LEFT_LEG : WingmanRig.BODY];
            Vector3f v = new Vector3f(i < 2 ? 0 : i == 2 ? -4 : 4, i < 2 ? 12.4F : 2, i < 2 ? 0 : 3);
            new Matrix4f(frame).scale(1 / 16F).translate(p.x(), p.y(), p.z()).rotateZYX(p.zRot(), p.yRot(), p.xRot()).transformPosition(v);
            out[i] = at.add(v.x, v.y, v.z);
        }
        return out;
    }

    /** What lies under the soles as the boost sets off: it is lit, and its dust is blown back. */
    private static void ground(WingmanEntity w, Burst b, Vec3[] ports) {
        Vec3 soles = ports[0].lerp(ports[1], 0.5);
        b.ground = WingmanStrikeFx.ground(w.level(), soles.add(0, 0.5, 0), 2.9);
        if (b.ground == null) return;
        float near = (float) Mth.clamp(2.4 - (soles.y - b.ground.y), 0, 1);
        Vec3 back = b.dir.multiply(-1, 0, -1);
        if (near > 0.05F && back.lengthSqr() > 0.01) WingmanRubble.gust(w.level(), b.ground, back.normalize(), near, trail(w), w.getRandom());
    }

    // ---- drawing

    static void draw(Pen pen, List<WingmanEntity> near, float partial, Vec3 cam) {
        for (WingmanEntity w : near) {
            Burst b = w.isAlive() ? BURSTS.get(w) : null;
            if (b == null) continue;
            float now = now(w, partial);
            boolean close = w.distanceToSqr(cam) < NEAR * NEAR;
            if (now - b.boostAt < WingmanBursts.PATH + WingmanBursts.COOLS && !b.path.isEmpty()) boost(pen, w, b, now, cam, close);
            if (FcsClientConfig.muzzleFlash() && WingmanBursts.flashes(WingmanHold.of(w.getMainHandItem()))) gun(pen, w, b, now, partial, cam, close);
            if (close && now - b.looseAt < 7) string(pen, w, now - b.looseAt, partial, cam);
        }
        for (AbstractArrow a : ARROWS) air(pen, a, partial, cam);
    }

    /** A point of a strip of light. */
    private record P(Vec3 at, float w, float[] c, float a) { }

    private static void strip(Pen pen, int kind, List<P> ps, float wide, float strong) {
        for (int i = 0; i + 1 < ps.size(); i++) {
            P p = ps.get(i), q = ps.get(i + 1);
            pen.line(kind, p.at, p.w * wide, p.c, p.a * strong, q.at, q.w * wide, q.c, q.a * strong, null);
        }
    }

    private static void boost(Pen pen, WingmanEntity w, Burst b, float now, Vec3 cam, boolean close) {
        float age = now - b.boostAt;
        float[] rgb = trail(w);
        Vec3[] first = b.path.getFirst().ports, last = b.path.getLast().ports;
        // the way of each port, hot where it set off, cooling and torn from there
        List<List<P>> ways = new ArrayList<>();
        List<float[]> ages = new ArrayList<>();
        for (int k = 0; k < PORTS; k++) {
            List<P> way = new ArrayList<>();
            for (Step s : b.path) {
                float q = s.at - b.boostAt, g = (now - s.at) / WingmanBursts.COOLS * (1.12F - 0.12F * q / WingmanBursts.PATH), z = (1 - Mth.square(Math.min(1, q / WingmanBursts.PATH))) * (k < 2 ? 1 : 0.7F);
                if (g >= 1) continue;
                way.add(new P(s.ports[k].subtract(cam), (0.042F * (float) Math.pow(1 - g, 1.3) + 0.002F) * z, Pen.heat(rgb, g), Math.min(1, (1 - g) * 1.6F) * Math.min(1, z * 2)));
                if (k == 0) ages.add(new float[]{g, q});
            }
            strip(pen, Pen.HALO | Pen.ADD, way.stream().map(p -> new P(p.at, p.w, rgb, p.a * p.a)).toList(), 5.5F, 0.5F);
            strip(pen, Pen.LINE, way, 1, 1);
            ways.add(way);
        }
        for (int k = 0; k < 2; k++)
            for (int j = 0; j + 1 < ages.size(); j++) {
                P p = ways.get(k).get(j), p1 = ways.get(k).get(j + 1);
                float[] g = ages.get(j), g1 = ages.get(j + 1);
                pen.veil(p.at, p.at.lerp(ways.get(k + 2).get(j).at, 0.62 * (1 - 0.4 * g[0])), Math.min(1, g[0] * 1.1F + 0.12F), veil(g), g[1] * 1.05F + k * 5,
                    p1.at, p1.at.lerp(ways.get(k + 2).get(j + 1).at, 0.62 * (1 - 0.4 * g1[0])), Math.min(1, g1[0] * 1.1F + 0.12F), veil(g1), g1[1] * 1.05F + k * 5, rgb);
            }
        Vec3 back = b.dir.scale(-1);
        Vec3[] xy = GunFlash.across(back);
        if (age < 3) {   // the flames out of the ports
            RandomSource r = GunFlash.random(b.seed * 31 + 7);
            float left = 1 - age / 3;
            for (int k = 0; k < PORTS; k++) {
                boolean sole = k < 2;
                Vec3 from = first[k].lerp(last[k], Math.min(0.75, age * 0.3)).subtract(cam);
                for (int q = 0; q < (sole ? 4 : 2); q++) {
                    float wide = q == 0 ? 0.12F : 0.55F;
                    Vec3 d = GunFlash.aside(back, xy, (r.nextFloat() - 0.5) * wide * 2, (r.nextFloat() - 0.5) * wide * 2 - (sole ? 0.12 : 0));
                    float l = (sole ? 1.05F : 0.5F) * (q == 0 ? 1.25F : 0.45F + 0.6F * r.nextFloat()) * Math.min(1, 0.45F + age * 0.9F);
                    pen.flame(from, d, l, (sole ? 0.12F : 0.06F) * (1 - 0.4F * age / 3), rgb, Math.min(1, left * 1.9F), 0.02F + 0.95F * (float) Math.pow(age / 3, 1.3), b.seed * 3 + k * 5 + q,
                        xy[0].scale((r.nextFloat() - 0.5) * 0.35));
                }
            }
        }
        if (age < 1.8F) for (int k = 0; k < 2; k++) {
            Vec3 at = last[k].subtract(cam);
            pen.glow(at.subtract(at.normalize().scale(0.05)), 0.15F * (1 - age * 0.3F), Pen.mix(WHITE, rgb, age / 1.8F), 0.9F * (1 - age / 1.8F), false);
        }
        if (b.ground != null) {
            float far = (float) (first[0].lerp(first[1], 0.5).y - b.ground.y);
            pen.glow(b.ground.add(0, 0.015, 0).subtract(cam), 1.5F, rgb, 0.55F * glow(age, 1, 0.6F) * Mth.clamp(1.25F - far * 0.5F, 0, 1), true);
        }
        if (!close) return;
        if (age < 3.4F) {   // arcs, a new set every two thirds of a tick
            RandomSource r = GunFlash.random(b.seed * 50 + (int) (age * 1.5F) + 3);
            float left = 1 - age / 3.4F;
            for (int k = 0; k < PORTS; k++)
                for (int q = 0; q < (k < 2 ? 3 : 1); q++) {
                    Vec3 d = GunFlash.aside(back, xy, (r.nextFloat() - 0.5) * 1.7, (r.nextFloat() - 0.5) * 1.7);
                    float l = (0.6F + r.nextFloat()) * (k < 2 ? 1 : 0.6F) * (0.55F + 0.45F * Math.min(1, age * 2));
                    Vec3 fork = arc(pen, first[k].subtract(cam), d, l, r, 0.014F * (0.5F + 0.5F * left), rgb, Math.min(1, left * 1.7F));
                    if (r.nextFloat() < 0.55F) arc(pen, fork, GunFlash.aside(d, xy, (r.nextFloat() - 0.5) * 2.4, (r.nextFloat() - 0.5) * 2.4), l * 0.45F, r, 0.007F, rgb, left);
                }
        }
        if (age < 9) for (int k = 0; k < 2; k++)
            GunFlash.sparks(pen, first[k].subtract(cam), back, xy, 9, age, 0.22F, 0.3F, rgb, b.seed * 2 + k, b.ground == null ? -1000 : (float) (b.ground.y - cam.y), 1);
    }

    private static float veil(float[] g) { return 0.8F * (float) Math.pow(1 - g[0], 0.8) * Mth.clamp((1 - g[1] / WingmanBursts.PATH) * 1.6F, 0, 1); }

    /** A jagged arc; returns a point on it where it may fork. */
    private static Vec3 arc(Pen pen, Vec3 from, Vec3 d, float length, RandomSource r, float wide, float[] rgb, float a) {
        Vec3[] xy = GunFlash.across(d);
        List<P> ps = new ArrayList<>(List.of(new P(from, wide, WHITE, a)));
        for (int i = 1; i <= 5; i++) {
            float u = i / 5F, off = (i < 5 ? 0.4F : 0.2F) * length;
            ps.add(new P(from.add(d.scale(length * u)).add(xy[0].scale((r.nextFloat() - 0.5) * off)).add(xy[1].scale((r.nextFloat() - 0.5) * off)), wide * (1 - u * 0.8F),
                Pen.mix(WHITE, rgb, u), a * (1 - u * 0.55F)));
        }
        strip(pen, Pen.LINE, ps, 1, 1);
        strip(pen, Pen.HALO | Pen.ADD, ps.stream().map(p -> new P(p.at, p.w, rgb, p.a)).toList(), 6, 0.4F);
        return ps.get(2).at;
    }

    private static void gun(Pen pen, WingmanEntity w, Burst b, float now, float partial, Vec3 cam, boolean close) {
        if (b.gun != w.getMainHandItem().getItem()) return;
        float heat = close ? b.barrel.heat(now) : 0;
        if (b.shots.isEmpty() && heat < 0.03F) return;
        WingmanMotion.Barrel barrel = WingmanMotion.barrel(w, partial);
        if (barrel == null) return;
        Vec3 end = barrel.end().subtract(cam), way = barrel.way();
        Vec3[] xy = GunFlash.across(way);
        for (Shot s : b.shots) GunFlash.shot(pen, s.seed, s.power, s.rgb, now - s.at, end, way, 1, close);
        if (heat < 0.03F) return;
        // the barrel glows, its end the most, on the side the eye sees
        Vec3 eye = end.scale(-1), out = eye.subtract(way.scale(eye.dot(way))).normalize().scale(barrel.thick() + 0.012);
        List<P> ps = new ArrayList<>();
        for (int i = 0; i <= 6; i++) {
            float u = i / 6F, k = Mth.clamp(heat * 1.3F - (1 - u) * 1.05F, 0, 0.82F);
            ps.add(new P(end.add(way.scale((u - 1) * 0.4)).add(out), Math.min(0.045F, barrel.thick() * 0.8F), k > 0.75F ? Pen.mix(ORANGE, PALE, (k - 0.75F) * 4)
                : Pen.mix(DULL, ORANGE, k / 0.75F), 0.8F * Math.min(1, k * 1.8F)));
        }
        strip(pen, Pen.HALO | Pen.ADD, ps.stream().map(p -> new P(p.at, p.w, ORANGE, p.a)).toList(), 2.7F, 0.35F);
        strip(pen, Pen.LINE | Pen.ADD, ps, 1, 1);
        Shot last = b.shots.peekLast();
        if (last == null && !pen.plain) vapour(pen, w, end, way, heat, now, partial);
    }

    private static final float[] DULL = {0.35F, 0.03F, 0.01F}, ORANGE = {1, 0.42F, 0.1F}, PALE = {1, 0.86F, 0.6F};

    /** When it has stopped firing, a hot barrel gives off a little vapour. */
    private static void vapour(Pen pen, WingmanEntity w, Vec3 end, Vec3 way, float heat, float now, float partial) {
        float bright = bright(w.level(), w.blockPosition(), partial);
        float[] c = {0.92F * bright, 0.93F * bright, 0.94F * bright};
        for (int i = 0; i < 5; i++) {
            float t = now / 14 + i * 0.2F, u = t - Mth.floor(t);
            RandomSource r = GunFlash.random(Mth.floor(t) * 5 + i);
            pen.dust(end.add(way.scale(-0.12 * r.nextFloat())).add(Mth.sin(u * 5 + i) * 0.05 * u, 0.55 * u * (1.3 - 0.3 * u), Mth.cos(u * 4 + i * 2) * 0.05 * u), 0.04F + 0.1F * u, c, c,
                0.34F * Math.min(1, heat * 1.6F) * (1 - u) * Math.min(1, u * 7), 0.15F + 0.8F * u, i * 3, (float) end.y - 1);
        }
    }

    /** 0..1: how light it is there. */
    private static float bright(Level level, BlockPos at, float partial) {
        int light = LevelRenderer.getLightColor(level, at);
        return 0.14F + 0.86F * Math.max(LightTexture.block(light), LightTexture.sky(light) * ((ClientLevel) level).getSkyDarken(partial)) / 15;
    }

    /** The string trembles after the arrow has left it. */
    private static void string(Pen pen, WingmanEntity w, float age, float partial, Vec3 cam) {
        if (WingmanHold.of(w.getMainHandItem()) != WingmanHold.BOW) return;
        Vec3[] s = WingmanMotion.string(w, partial);
        if (s == null) return;
        float off = Mth.sin(age * 4.4F + 0.6F) * 0.13F * (float) Math.exp(-age * 0.34F), bright = bright(w.level(), w.blockPosition(), partial), a = 0.75F * (1 - age / 7);
        float[] c = {0.86F * bright, 0.86F * bright, 0.82F * bright};
        for (int side = -1; side <= 1; side += 2) {
            Vec3 last = null;
            for (int i = 0; i <= 8; i++) {
                Vec3 p = s[0].lerp(s[1], i / 8.0).add(s[2].scale(side * off * Mth.sin(i / 8F * Mth.PI))).subtract(cam);
                p = p.subtract(p.normalize().scale(0.04));   // out of the thickness of the picture
                if (last != null) pen.line(Pen.LINE, last, 0.011F, c, side < 0 ? a * 0.4F : a, p, 0.011F, c, side < 0 ? a * 0.4F : a, null);
                last = p;
            }
        }
    }

    /** A thread of air behind an arrow or a trident that has just been let go. */
    private static void air(Pen pen, AbstractArrow a, float partial, Vec3 cam) {
        float age = a.tickCount + partial, fast = (float) a.getDeltaMovement().length();
        if (age <= 0.8F || age >= 6 || fast < 0.3F || a.isRemoved()) return;
        Vec3 back = a.getDeltaMovement().scale(-1 / fast), at = a.getPosition(partial).subtract(cam);
        float k = 1 - age / 6, l = Math.min(2.6F, fast * (age - 0.8F)), bright = 0.3F + 0.7F * bright(a.level(), a.blockPosition(), partial);
        float[] c = {bright, bright, bright};
        List<P> ps = new ArrayList<>();
        for (int i = 0; i <= 7; i++) {
            float u = i / 7F;
            ps.add(new P(at.add(back.scale(0.3 + l * u)).add(0, Mth.sin(u * l * 3) * 0.012 * u, 0), 0.012F * (1 - u) + 0.002F, c, 0.42F * k * (1 - u)));
        }
        strip(pen, Pen.HALO, ps, 1, 1);
        strip(pen, Pen.LINE, ps, 0.35F, 1.3F);
    }
}
