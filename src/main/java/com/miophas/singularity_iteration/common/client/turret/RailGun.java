// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.turret;

import static com.miophas.singularity_iteration.common.client.turret.TurretLights.*;
import static com.miophas.singularity_iteration.common.client.turret.TurretMath.*;

import com.miophas.singularity_iteration.common.client.armory.BladeShake;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx.Pen;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxLodRules;
import com.miophas.singularity_iteration.common.client.render.GunImpactClient;
import com.miophas.singularity_iteration.common.item.tools.GunImpact;
import com.miophas.singularity_iteration.common.network.LaserTowerBeamPacket;
import java.util.Arrays;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.461: the rail gun (block id {@code laser_defense_tower}): {@link GunMotion} and the light it makes. */
final class RailGun extends Turret {
    private final GunMotion gun = new GunMotion();

    RailGun(ClientLevel level, BlockPos at) { super(level, at); }

    @Override
    void accept(LaserTowerBeamPacket packet) {
        switch (packet.kind()) {
            case LaserTowerBeamPacket.KIND_LOCK -> {
                gun.interval = packet.interval();
                plan = packet.targets();
                gun.lock(next());
            }
            case LaserTowerBeamPacket.KIND_AIM -> {
                gun.interval = packet.interval();
                plan = packet.targets();
            }
            case LaserTowerBeamPacket.KIND_FIRE -> {
                gun.interval = packet.interval();
                int[] ids = packet.targets();
                // the plan is what was fired at, until a newer one comes
                int[] now = packet.shot() == 0 ? ids : Arrays.copyOf(plan, Math.max(plan.length, packet.shot() + ids.length));
                if (packet.shot() == 0 && starts(plan, ids)) now = plan;
                else if (packet.shot() > 0) System.arraycopy(ids, 0, now, packet.shot(), ids.length);
                plan = now;
                for (int i = 0; i < ids.length; i++) fire(packet.shot() + i, ids[i], (packet.kills() >> i & 1) != 0);
            }
            default -> idle();
        }
    }

    private static boolean starts(int[] plan, int[] ids) {
        for (int i = 0; i < ids.length; i++) if (i >= plan.length || plan[i] != ids[i]) return false;
        return true;
    }

    @Override void idle() { gun.idle(); }

    /** From the gun to the one it will hit next; null when there is none. */
    @Nullable
    private Vec3 next() {
        int from = gun.beat() < 5 && gun.used < plan.length ? gun.used : 0;
        for (int i = 0; i < plan.length; i++) {
            Vec3 t = body(plan[(from + i) % plan.length]);
            if (t != null) return t.subtract(world(gun.eye()));
        }
        return null;
    }

    @Override void step(double dt) { gun.step(dt, next()); }

    @Override boolean closed() { return gun.open <= 0; }

    @Override void show(TurretMath.Parts out, boolean powered) { gun.show(out, powered); }

    private Vec3 muzzle() { return world(TurretMath.at(gun.top, 8, 12.5, 0.5)); }

    private void fire(int shot, int id, boolean kill) {
        Vec3 t = struck(id);
        if (t == null) return;
        gun.fire(shot, t.subtract(world(gun.eye())));
        Vec3 a = muzzle(), way = t.subtract(a).normalize();
        boolean big = shot == 0;
        double w = big ? 1.5 : 1;
        var wall = behind(level, t, way, 9);
        Vec3 b = wall == null ? t.add(way.scale(7)) : wall.getLocation();
        double seed = level.random.nextDouble() * 90;
        add(8, (pen, cam, age) -> {
            double q = age / 8, h = Math.max(0, 1 - age / 2.6);
            Vec3 p = a.subtract(cam), e = b.subtract(cam);
            torn(pen, p, e, w * (0.1 + 0.2 * outCubic(Math.min(1, q * 1.6))), w * (0.14 + 0.3 * outCubic(Math.min(1, q * 1.6))), (1 - q) * 1.1, 0.05 + q * 0.75, BLUE, seed);
            if (h > 0) thread(pen, p, e, 0.05 * w * (0.35 + 0.65 * h), Math.pow(h, 0.6), 0.2 * w, h * 0.5, BLUE);
            else ray(pen, Pen.LINE, p, 0.008, (1 - q) * 0.4, e, 0.008, (1 - q) * 0.55, HOT);      // the air it went through is still hot
        });
        // what the arc becomes at the muzzle: a tongue ahead and two aside, torn
        flames(level, a, way, big ? 5 : 3, 1.15 * w, 0.2, 0.17, BLUE, 3);
        Vec3 side = way.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() > 1.0E-4) for (int k = -1; k <= 1; k += 2) flames(level, a, side.normalize().scale(k).add(way.scale(0.35)), 2, 0.75 * w, 0.22, 0.12, BLUE, 3);
        sparks(level, a, way, 10, 0.5, 0.32, HOT, 9);
        flash(level, a, BLUE, (float) (0.9 * w), 2.6F, 3);
        // the target
        sparks(level, t, way.scale(-0.5).add(0, 0.35, 0), (int) (14 * w), 0.4, 0.5, HOT, 10);
        flames(level, t, way, 3, 0.9 * w, 0.4, 0.15, BLUE, 3.5);
        flash(level, t, BLUE, (float) (0.8 * w), 2.2F, 3);
        GunImpactClient.strike(level.getEntity(id), way, big ? GunImpact.HEAVY : GunImpact.MEDIUM, kill, 0x6BB8FF);
        if (wall != null) {
            WingmanStrikeFx.scorch(level, b, wall, big ? 1.25F : 0.85F, HOT, true);
            sparks(level, b, Vec3.atLowerCornerOf(wall.getDirection().getNormal()).scale(0.7), 8, 0.35, 0.5, HOT, 12);
        }
        BladeShake.add(a, big ? 0.5F : 0.25F, big ? 6 : 4);
    }

    @Override
    void draw(Pen pen, Vec3 cam, double now) {
        int tier = FxBudget.tier(corner);
        if (tier == FxLodRules.FAR || gun.open <= 0) return;
        double c = gun.charge(), hush = gun.hush(), heat = gun.heat;
        boolean loud = c > 0 && gun.beat() < 13.3;
        int flicker = (int) Math.floor(now * 2);
        if (gun.flash > 0) pen.glow(world(new Vec3(0.5, 9.1 / 16, 0.5)).subtract(cam), 0.72F, BLUE, (float) (0.3 * gun.flash * gun.flash), true);
        if (loud) {
            // an arc between the rails, bowed outward by its own field, that climbs faster and faster
            int n = tier == FxLodRules.NEAR ? 2 + (int) (c * 3) : 2;
            for (int i = 0; i < n; i++) {
                double climb = (now * (0.1 + c * 0.25) + i / (double) n) % 1, z = lerp(12, 0.9, climb * Math.min(1, c * 1.25 + 0.15)), x = i % 2 == 0 ? -1.5 : 1.5;
                Vec3 a = world(at(gun.top, 8 + x, 13.9, z + 1.2)), b = world(at(gun.bottom, 8 + x, 11.1, z + 1.2)), m = world(at(gun.top, 8 + x * (1.2 + c * 0.9), 12.3, z + 0.6 - c));
                bolt(pen, TurretMath.bolt(a, m, flicker * 7 + i, 0.3, 2), cam, 0.012 + 0.008 * c, 1, BLUE, false);
                bolt(pen, TurretMath.bolt(m, b, flicker * 7 + i + 1, 0.3, 2), cam, 0.012 + 0.008 * c, 1, BLUE, false);
            }
            if (c > 0.55 && tier == FxLodRules.NEAR) for (int i = 0; i < 3; i++) {     // and feels about before the muzzle
                if (hash(flicker, i, 5) >= (c - 0.5) * 1.7) continue;
                Vec3 a = world(at(gun.top, 8 + (i - 1) * 1.4, i % 2 == 0 ? 11 : 14, 1)),
                    b = world(at(gun.top, 8 + (hash(flicker, i, 1) - 0.5) * 9, 12.5 + (hash(flicker, i, 2) - 0.5) * 9, -2 - 6 * hash(flicker, i, 3) * c));
                bolt(pen, TurretMath.bolt(a, b, flicker * 11 + i, 0.25, 4), cam, 0.013, 1, BLUE, true);
            }
        }
        if (hush > 0) {     // silence: one hair of light lies between the rails, and waits
            Vec3 a = world(at(gun.top, 8, 12.3, 12)).subtract(cam), b = world(at(gun.top, 8, 12.3, lerp(11, 0.6, hush))).subtract(cam);
            thread(pen, a, b, 0.005 + 0.014 * hush * hush * hush, 0.35 + 0.65 * hush, 0.05 * hush, 0.5 * hush, BLUE);
        }
        if (heat > 0.08 && tier == FxLodRules.NEAR) for (int i = 0; i < 4; i++) {      // warm air over the rails
            double r = (now * 0.11 + i * 0.37) % 1;
            Vec3 s = world(at(gun.top, 8 + (i % 2 - 0.5) * 1.5, 14.6, 1.5 + i * 2.6)), m = s.add(Math.sin(now * 0.3 + i) * 0.03, 0.16 * r + 0.05, 0), e = s.add(Math.sin(now * 0.2 + i * 2) * 0.07, 0.42 * r + 0.1, 0);
            float k = (float) (heat * 0.3 * (1 - r));
            pen.strip(Pen.HALO | Pen.ADD, new Vec3[] {s.subtract(cam), m.subtract(cam), e.subtract(cam)}, new float[] {0.05F, 0.045F, 0.03F}, HOT, new float[] {k, k * 0.6F, 0});
        }
    }
}
