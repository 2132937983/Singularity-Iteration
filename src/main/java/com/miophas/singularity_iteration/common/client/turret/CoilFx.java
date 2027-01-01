// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.turret;

import static com.miophas.singularity_iteration.common.client.turret.TurretLights.*;
import static com.miophas.singularity_iteration.common.client.turret.TurretMath.*;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_tesla;
import com.miophas.singularity_iteration.common.client.armory.BladeShake;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx.Pen;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxLodRules;
import com.miophas.singularity_iteration.common.client.render.GunImpactClient;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.item.tools.GunImpact;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.network.CoilStrikePacket;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.461: what a working Tesla coil shows. Short streamers feel about its ring and grow while the charge gathers; they die at once, the
 * ring lights up and sparks stand on the heads of those it will strike; then the bolts come down, each flickering several times along the
 * same channel, as a discharge does. With nobody near, only a few faint streamers.
 *
 * <p>The server strikes every {@link mio_icif_tesla#WORK_INTERVAL} ticks and says so; between the strikes this counts for itself.
 */
final class CoilFx {
    private CoilFx() {}

    /** The ring (pixels): its height, and how far out its rim is. How bright a channel is, tick by tick. */
    private static final double RING = 14, RIM = 6.6;
    private static final double[] FLICKER = {1, 0.3, 0.9, 0.18, 0.6, 0.12, 0.05};
    private static final double SEEN = 48;

    private record Streamer(Vec3 from, Vec3 to, double start, double life, int seed) { }

    private static final class Coil {
        final BlockPos at;
        final Vec3 middle;
        double start = Turrets.now(), struck = -99, heard = -99;
        List<LivingEntity> near = List.of();
        final List<Streamer> streamers = new ArrayList<>();

        Coil(BlockPos at) {
            this.at = at;
            middle = Vec3.atBottomCenterOf(at);
        }

        /** Ticks since the last strike was due. */
        double beat(double now) { return ((now - start) % mio_icif_tesla.WORK_INTERVAL + mio_icif_tesla.WORK_INTERVAL) % mio_icif_tesla.WORK_INTERVAL; }

        /** A place on the rim of the ring towards {@code way}, {@code y} pixels high. */
        Vec3 rim(Vec3 way, double y) {
            double l = Math.max(1.0E-4, Math.hypot(way.x, way.z));
            return middle.add(way.x / l * RIM / 16, y / 16, way.z / l * RIM / 16);
        }
    }

    private static final Long2ObjectOpenHashMap<Coil> COILS = ClientState.perLevel(new Long2ObjectOpenHashMap<>());

    /** A working coil is in sight. */
    static void see(mio_icif_tesla coil) {
        if (coil.getBlockState().getValue(StandardMachineBlock.ACTIVE)) COILS.computeIfAbsent(coil.getBlockPos().asLong(), k -> new Coil(coil.getBlockPos().immutable()));
    }

    static void hear(CoilStrikePacket packet) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Coil coil = COILS.computeIfAbsent(packet.pos().asLong(), k -> new Coil(packet.pos().immutable()));
        coil.start = Turrets.now() - packet.timer();
        coil.heard = Turrets.now();
        if (packet.targets().length == 0) return;
        coil.struck = Turrets.now();
        coil.streamers.clear();
        int tier = FxBudget.tier(coil.middle);
        for (int i = 0; i < packet.targets().length; i++) {
            Entity e = level.getEntity(packet.targets()[i]);
            if (e != null) strike(level, coil, e, (packet.firsts() >> i & 1) != 0, (packet.kills() >> i & 1) != 0, tier);
        }
        Vec3 ring = coil.middle.add(0, 0.95, 0);
        flash(level, ring, ARC, 1.3F, 3, 4);
        sparks(level, ring, new Vec3(0, 0.5, 0), 10, 0.25, 0.7, PALE, 10);
        BladeShake.add(ring, 0.3F, 5);
    }

    private static void strike(ClientLevel level, Coil coil, Entity e, boolean first, boolean kill, int tier) {
        RandomSource r = level.random;
        Vec3 t = e.position().add(0, e.getBbHeight() * 0.8, 0), from = t.subtract(coil.middle), a = coil.rim(from, RING - 0.6 + 1.5 * r.nextDouble());
        int seed = r.nextInt(1_000_000), deep = tier == FxLodRules.NEAR ? 6 : tier == FxLodRules.MID ? 5 : 4;
        double w = first ? 1.35 : 0.9;
        Vec3[] channel = TurretMath.bolt(a, t, seed, 0.11, deep);
        List<Vec3[]> branches = new ArrayList<>();
        for (int i = 0; tier < FxLodRules.FAR && i < (first ? 5 : 3); i++) {
            int k = channel.length / 10 + r.nextInt(channel.length * 3 / 4);
            Vec3 way = channel[Math.min(channel.length - 1, k + 4)].subtract(channel[k]).normalize().add(r.nextDouble() * 1.6 - 0.8, r.nextDouble() * 1.2 - 0.7, r.nextDouble() * 1.6 - 0.8).normalize();
            branches.add(TurretMath.bolt(channel[k], channel[k].add(way.scale(a.distanceTo(t) * (0.1 + 0.18 * r.nextDouble()))), seed + i * 31, 0.2, 4));
        }
        add(6, (pen, cam, age) -> {
            int beat = (int) age;
            double k = FLICKER[Math.min(6, beat)] * (1 - age / 6 * 0.3), off = beat % 2 == 0 ? 0 : 0.05;
            // the same channel each time: the hot air in it rises a little and drifts
            Vec3[] now = moved(channel, (i, p) -> {
                double free = Math.sin(i / (double) (channel.length - 1) * Math.PI);
                return p.add((hash(seed, i, beat * 3 + 1) - 0.5) * off, age * 0.018 * free, (hash(seed, i, beat * 3 + 2) - 0.5) * off);
            });
            bolt(pen, now, cam, 0.026 * w, k, ARC, false);
            for (Vec3[] branch : branches) bolt(pen, branch, cam, 0.014, k, ARC, true);
        });
        sparks(level, t, new Vec3(0, 0.35, 0), first ? 16 : 9, 0.3, 0.6, PALE, 11);
        flash(level, t, ARC, first ? 1.3F : 0.9F, 2, 4);
        GunImpactClient.shock(e, first ? 8 : 6);
        GunImpactClient.strike(e, Turret.flat(from), first ? GunImpact.MEDIUM : GunImpact.LIGHT, kill, 0x8C9CFF);
        if (!first || tier == FxLodRules.FAR) return;
        var ground = behind(level, e.position().add(0, 0.4, 0), new Vec3(0, -1, 0), 1.5);      // the current goes on into the ground
        if (ground != null) WingmanStrikeFx.scorch(level, ground.getLocation(), ground, 0.75F, new float[] {0.5F, 0.55F, 1}, false);
    }

    /** Whom the coil can hurt: it does not gather its charge for a creative player or an armour stand. */
    private static boolean strikes(LivingEntity e) {
        return e.isAlive() && !e.isSpectator() && !e.isInvulnerable() && !(e instanceof ArmorStand) && !(e instanceof Player p && p.getAbilities().invulnerable)
            && !mio_icif_tesla.spares(e);
    }

    static void tick(ClientLevel level, double now) {
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        RandomSource r = level.random;
        for (var all = COILS.values().iterator(); all.hasNext(); ) {
            Coil coil = all.next();
            var state = level.getBlockState(coil.at);
            double distance = coil.middle.distanceTo(eye);
            // the word that it starts comes a moment before the block shows it
            if (!(level.getBlockEntity(coil.at) instanceof mio_icif_tesla) || !state.getValue(StandardMachineBlock.ACTIVE) && now - coil.heard > 5 || distance > SEEN * 2) {
                all.remove();
                continue;
            }
            coil.streamers.removeIf(s -> now - s.start > s.life);
            if (distance > SEEN) continue;
            if ((Turrets.ticks() + coil.at.hashCode()) % 5 == 0)
                coil.near = level.getEntitiesOfClass(LivingEntity.class, mio_icif_tesla.reach(coil.at), CoilFx::strikes);
            double beat = coil.beat(now), c = coil.near.isEmpty() ? 0.12 : beat > 7 && beat < 17 ? span(beat, 7, 16) : -1;
            if (c < 0) continue;
            for (double n = 0.5 + c * 5; n > 0; n--) {
                if (r.nextDouble() >= n) continue;
                double a = r.nextDouble() * Math.TAU, b = a + r.nextDouble() - 0.5;
                Vec3 from = coil.rim(new Vec3(Math.sin(a), 0, Math.cos(a)), 13 + 2.4 * r.nextDouble());
                Vec3 way = new Vec3(Math.sin(b), r.nextDouble() * 1.25 - 0.35, Math.cos(b)).normalize();
                coil.streamers.add(new Streamer(from, from.add(way.scale((0.16 + c * 0.75) * (0.5 + 0.6 * r.nextDouble()))), now + r.nextDouble() * 0.9, 0.9 + 1.1 * r.nextDouble(), r.nextInt(1_000_000)));
            }
        }
    }

    static void draw(Pen pen, Vec3 cam, double now, float partial) {
        for (Coil coil : COILS.values()) {
            if (coil.middle.distanceTo(cam) > SEEN) continue;
            for (Streamer s : coil.streamers) {
                double k = 1 - (now - s.start) / s.life;
                if (k > 0 && k <= 1) bolt(pen, TurretMath.bolt(s.from, s.to, s.seed + (int) Math.floor(now * 1.5), 0.28, 4), cam, 0.01, k, ARC, true);
            }
            double beat = coil.beat(now), hush = coil.near.isEmpty() ? 0 : span(beat, 17, 20), hot = Math.exp(-(now - coil.struck) * 0.28), glow = Math.max(hot, hush * hush * 0.55);
            if (glow > 0.02) ring(pen, coil, cam, hush, glow);
            if (hush <= 0) continue;
            int flicker = (int) Math.floor(now * 2);
            for (LivingEntity e : coil.near) {
                if (!e.isAlive() || e == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType().isFirstPerson()
                    || hash(flicker, e.getId(), 0) >= 0.35 + hush * 0.6) continue;
                Vec3 a = e.getPosition(partial).add(0, e.getBbHeight() + 0.02, 0), b = a.add((hash(flicker, e.getId(), 1) - 0.5) * 0.25, 0.12 + 0.22 * hush, (hash(flicker, e.getId(), 2) - 0.5) * 0.25);
                bolt(pen, TurretMath.bolt(a, b, flicker + e.getId(), 0.35, 3), cam, 0.008, 0.9, ARC, false);
            }
        }
    }

    /** The light on the ring: a thread along its rim before the strike, a glow after it. */
    private static void ring(Pen pen, Coil coil, Vec3 cam, double hush, double glow) {
        int n = 24;
        Vec3[] p = new Vec3[n + 1];
        float[] w = new float[n + 1], a = new float[n + 1], h = new float[n + 1], v = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            double t = Math.TAU * i / n;
            p[i] = coil.middle.add(Math.sin(t) * (RIM + 0.2) / 16, RING / 16, Math.cos(t) * (RIM + 0.2) / 16).subtract(cam);
            w[i] = (float) (0.004 + 0.01 * hush);
            a[i] = (float) hush;
            h[i] = (float) (0.05 + 0.1 * glow);
            v[i] = (float) (0.6 * glow);
        }
        pen.strip(Pen.HALO | Pen.ADD, p, h, ARC, v);
        if (hush > 0.02) pen.strip(Pen.LINE, p, w, ICE, a);
    }
}
