// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanRig;
import com.miophas.singularity_iteration.common.armory.WingmanTow;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 0.1.11.450: the line between two suits, drawn from the hand that holds it to what hangs on it, or to the one that is given charge. A
 * thin hot thread: it rings when it takes the weight and grows still; under it a torn, nearly invisible curtain blows out behind the
 * flight. Charge runs along it as short bright pieces, towards the one that gets it. Who pulls whom is seen without a word on the visor.
 */
final class WingmanLines {
    private WingmanLines() {}

    private static final int PIECES = 10;
    private static final float[] THREAD = {0.72F, 0.90F, 1.0F}, CHARGE = {1.0F, 0.86F, 0.62F};

    private static final class Line {
        int with = -1;
        float since;
    }

    private static final EntityState<Line> LINES = EntityState.perLife();

    static void render(VertexConsumer vc, Matrix4f m, WingmanEntity w, Vec3 cam, float now, float partial, float flash) {
        int does = w.tow.does();
        if (does != WingmanTow.HOLDS && does != WingmanTow.FEEDS) {
            Line old = LINES.get(w);
            if (old != null) old.with = -1;
            return;
        }
        Entity other = w.level().getEntity(w.tow.with());
        if (other == null || other.distanceToSqr(w) > 12 * 12) return;
        Line line = LINES.getOrCreate(w, Line::new);
        if (line.with != other.getId()) { line.with = other.getId(); line.since = now; }
        float age = now - line.since;
        boolean left = w.getMainArm() == HumanoidArm.LEFT, feeds = does == WingmanTow.FEEDS;
        // the load is on the weapon's arm, charge goes over from the other
        Vec3 from = WingmanMotion.on(w, partial, left != feeds ? WingmanRig.LEFT_ARM : WingmanRig.RIGHT_ARM, 0, 9.5F, 0);
        Vec3 to = other instanceof WingmanEntity v ? feeds ? WingmanWear.core(v, partial) : WingmanMotion.on(v, partial, WingmanRig.BODY, 0, 2.5F, 2.4F)
            : other.getPosition(partial).add(0, other.getBbHeight() * 0.62, 0);
        if (from == null || to == null) return;
        Vec3 way = to.subtract(from), across = FxDraw.perp(way);
        double length = way.length();
        if (length < 0.05) return;
        // it flies out to them, then it rings
        float out = Mth.clamp(age / 3, 0, 1), ring = feeds ? 0.012F : 0.09F * (float) Math.exp(-age / 9);
        Vec3 drift = w.getDeltaMovement().scale(-0.5).add(0, -0.12, 0);
        if (drift.lengthSqr() > 0.2) drift = drift.normalize().scale(0.45);
        float[] c = feeds ? CHARGE : THREAD;
        Vec3 last = from;
        float lastTorn = 0;
        for (int i = 1; i <= PIECES; i++) {
            float u = i / (float) PIECES * out, bow = Mth.sin(u * Mth.PI);
            Vec3 at = from.add(way.scale(u)).add(across.scale(bow * ring * Mth.sin(age * 2.6F))).add(0, -0.05 * bow * (feeds ? 1 : 0.3), 0);
            FxDraw.line(vc, m, last, at, cam, 0.013F, 1, 1, 1, 0.85F);
            FxDraw.beam(vc, m, last, at, cam, 0.030F, c[0], c[1], c[2], 0.32F, 0.32F);
            float torn = torn(w.getId() + i * 31, now) * bow;
            if (torn + lastTorn > 0.05F) {
                Vec3 a = last.add(drift.scale(0.5 + lastTorn)), b = at.add(drift.scale(0.5 + torn));
                FxDraw.vertex(vc, m, last, c[0], c[1], c[2], 0.13F * lastTorn);
                FxDraw.vertex(vc, m, at, c[0], c[1], c[2], 0.13F * torn);
                FxDraw.vertex(vc, m, b, c[0], c[1], c[2], 0);
                FxDraw.vertex(vc, m, a, c[0], c[1], c[2], 0);
            }
            last = at;
            lastTorn = torn;
        }
        if (feeds) for (int i = 0; i < 3; i++) {
            float u = (now * 0.055F + i / 3F) % 1, bright = Mth.sin(u * Mth.PI) * out;
            Vec3 a = from.add(way.scale(u)), b = from.add(way.scale(Math.min(1, u + 0.10F)));
            FxDraw.beam(vc, m, a, b, cam, 0.06F, c[0], c[1], c[2], 0.05F, 0.8F * bright * Math.min(1, flash + 0.3F));
        }
    }

    /** 0 to 1: how much of the curtain is there, here and now; most of it is not. */
    private static float torn(int seed, float now) {
        float a = Mth.sin(seed * 1.7F + now * 0.13F) + 0.7F * Mth.sin(seed * 0.61F - now * 0.09F) + 0.4F * Mth.sin(seed * 3.1F + now * 0.31F);
        return Mth.clamp(a * 0.7F, 0, 1);
    }
}
