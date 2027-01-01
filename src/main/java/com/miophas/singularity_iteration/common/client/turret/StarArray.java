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
import com.miophas.singularity_iteration.common.client.turret.StarMotion.Crystal;
import com.miophas.singularity_iteration.common.item.tools.GunImpact;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.network.LaserTowerBeamPacket;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** 0.1.11.461: the array of ten crystals (block id {@code sky_patrol_laser_tower}): {@link StarMotion} and the light it makes. */
final class StarArray extends Turret {
    private final StarMotion star;

    StarArray(ClientLevel level, BlockPos at) {
        super(level, at);
        var state = level.getBlockState(at);
        star = new StarMotion(state.hasProperty(StandardMachineBlock.FACING) ? Math.toRadians(state.getValue(StandardMachineBlock.FACING).toYRot() + 180) : 0);
    }

    @Override
    void accept(LaserTowerBeamPacket packet) {
        star.interval = packet.interval();
        switch (packet.kind()) {
            case LaserTowerBeamPacket.KIND_LOCK -> {
                plan = packet.targets();
                room();
                star.lock();
            }
            case LaserTowerBeamPacket.KIND_AIM -> plan = packet.targets();
            case LaserTowerBeamPacket.KIND_FIRE -> {
                plan = packet.targets();
                if (star.closed()) room();
                fire(packet.kills());
            }
            default -> idle();
        }
    }

    /** How far the ring may spread: to the ceiling and the walls. */
    private void room() {
        Vec3 top = world(new Vec3(0.5, 1.02, 0.5));
        var ceiling = behind(level, top, new Vec3(0, 1, 0), 2);
        double above = level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty() ? ceiling == null ? 3 : ceiling.getLocation().y - corner.y : 1, around = 2;
        Vec3 middle = world(new Vec3(0.5, Math.clamp(above - 0.45, 1.05, 1.75), 0.5));
        for (int i = 0; i < 10; i++) {
            double a = Math.TAU * i / 10;
            var wall = behind(level, middle, new Vec3(Math.sin(a), 0, Math.cos(a)), 2);
            if (wall != null) around = Math.min(around, wall.getLocation().distanceTo(middle));
        }
        star.room(above, around);
    }

    @Override void idle() { star.idle(); }

    private Vec3[] aims() {
        List<Vec3> out = new ArrayList<>(plan.length);
        for (int id : plan) {
            Vec3 t = body(id);
            if (t != null) out.add(t.subtract(corner));
        }
        return out.toArray(Vec3[]::new);
    }

    @Override void step(double dt) { star.step(dt, aims()); }

    @Override boolean closed() { return star.closed(); }

    @Override void show(TurretMath.Parts out, boolean powered) { star.show(out, powered); }

    private void fire(int kills) {
        int n = plan.length;
        List<Vec3> aims = new ArrayList<>();
        List<Integer> who = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Vec3 t = struck(plan[i]);
            if (t == null) continue;
            aims.add(t.subtract(corner));
            who.add(i);
        }
        if (aims.isEmpty()) return;
        star.fire(aims.toArray(Vec3[]::new));
        for (int k = 0; k < aims.size(); k++) {
            Vec3 t = world(aims.get(k)), middle = Vec3.ZERO;
            List<Crystal> of = new ArrayList<>();
            for (Crystal c : star.crystals) if (c.i % aims.size() == k) of.add(c);
            for (Crystal c : of) {
                Vec3 from = world(c.tip()), way = t.subtract(from).normalize();
                middle = middle.add(from.scale(1.0 / of.size()));
                double seed = level.random.nextDouble() * 50;
                add(6, (pen, cam, age) -> {
                    double q = age / 6, h = Math.max(0, 1 - age / 2.8);
                    // the beam goes back with its crystal, never ahead of it
                    Vec3 a = from.add(way.scale(Math.min(0, world(c.tip()).subtract(from).dot(way)))).subtract(cam), b = t.subtract(cam);
                    torn(pen, a, b, 0.05 + 0.05 * q, 0.06 + 0.07 * q, (1 - q) * 0.6, 0.1 + q * 0.85, VIOLET, seed);
                    if (h > 0) thread(pen, a, b, 0.022 * (0.4 + 0.6 * h), Math.pow(h, 0.5), 0.085, h * 0.55, VIOLET);
                });
                if (FxBudget.tier(corner) == FxLodRules.NEAR) flames(level, from, way, 1, 0.4, 0.1, 0.08, PALE, 2);
            }
            Vec3 way = t.subtract(middle).normalize();
            boolean many = of.size() >= 5;
            var wall = many ? behind(level, t, way, 5) : null;
            if (many) {     // ten beams in one point go through it
                Vec3 end = wall == null ? t.add(way.scale(3.4)) : wall.getLocation();
                double seed = level.random.nextDouble() * 50;
                add(7, (pen, cam, age) -> {
                    double q = age / 7, h = Math.max(0, 1 - age / 3.4);
                    Vec3 a = t.subtract(cam), b = end.subtract(cam);
                    torn(pen, a, b, 0.1 + 0.25 * q, 0.16 + 0.5 * q, (1 - q) * 0.95, 0.05 + q * 0.9, VIOLET, seed);
                    if (h > 0) thread(pen, a, b, 0.06 * (0.3 + 0.7 * h), Math.pow(h, 0.5), 0.24, h * 0.6, VIOLET);
                });
                if (wall != null) WingmanStrikeFx.scorch(level, end, wall, 1.3F, new float[] {0.75F, 0.4F, 1}, true);
            }
            flash(level, t, VIOLET, many ? 1.6F : 0.8F, many ? 2.8F : 1.8F, many ? 4 : 3);
            sparks(level, t, way.scale(-0.35), many ? 30 : 8, many ? 0.48 : 0.32, 0.55, new float[] {0.8F, 0.6F, 1}, 9);
            flames(level, t, way, many ? 7 : 2, many ? 1.3 : 0.5, 0.6, 0.13, new float[] {0.75F, 0.55F, 1}, 3.5);
            int i = who.get(k);
            GunImpactClient.strike(level.getEntity(plan[i]), way, many ? GunImpact.HEAVY : GunImpact.LIGHT, (kills >> i & 1) != 0, 0xB98CFF);
        }
        flash(level, world(new Vec3(0.5, 1.2, 0.5)), VIOLET, 0.9F, 2.4F, 2.5);
        BladeShake.add(corner, aims.size() < 3 ? 0.5F : 0.2F, 5);
    }

    @Override
    void draw(Pen pen, Vec3 cam, double now) {
        int tier = FxBudget.tier(corner);
        if (tier == FxLodRules.FAR || star.closed()) return;
        double q = star.beat(), power = star.power();
        for (Crystal c : star.crystals) {
            if (c.out <= 1) continue;
            Vec3 a = world(c.tail()).subtract(cam), b = world(c.tip()).subtract(cam);
            ray(pen, Pen.HALO | Pen.ADD, a, 0.06, 0.45 * power, b, 0.06, 0.45 * power, VIOLET);
        }
        if (star.open < 10 || star.quiet > 3 || q < 5 || q > 14) return;
        double gone = 1 - span(q, 13, 13.8);
        Vec3[] aims = aims();
        for (Crystal c : star.crystals) {
            if (c.lock > 0 && aims.length > 0) {       // a hair of light runs out to the one it will hit
                Vec3 a = world(c.tip()), t = world(aims[c.i % aims.length]), b = a.lerp(t, outCubic(c.lock));
                thread(pen, a.subtract(cam), b.subtract(cam), 0.0065, 0.75 * gone, 0.03, 0.14 * gone, VIOLET);
            }
            double r = span(q, 6 + c.i * 0.5, 7.4 + c.i * 0.5);
            if (r > 0) {        // and from crystal to crystal, until the ring is closed
                Vec3 a = world(c.at), b = a.lerp(world(star.crystals[(c.i + 1) % StarMotion.CRYSTALS].at), r);
                ray(pen, Pen.LINE, a.subtract(cam), 0.006, 0.6 * gone, b.subtract(cam), 0.006, 0.6 * gone, PALE);
            }
        }
    }
}
