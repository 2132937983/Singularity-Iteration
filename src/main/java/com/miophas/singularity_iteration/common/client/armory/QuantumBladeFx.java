// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import net.minecraft.client.renderer.rendertype.RenderTypes;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.blade.BladeFxPacket;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import com.miophas.singularity_iteration.common.armory.blade.EchoLight;
import com.miophas.singularity_iteration.common.armory.blade.PathShare;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.split.EntitySplits;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The quantum blade's effects. 0.1.11.241 (R3), the cut of all paths:
 * <ul>
 *   <li>eight echoes of the wielder (recorded as they are drawn, with armour and blade, {@code EntitySplits#outline}) run out
 *       along many paths and stand round the targets, each turned to its own;</li>
 *   <li>the waves of the nine paths interfere on the ground ({@link InterferenceField}): the fringes drift, then lock with
 *       their bright spots at the targets; they are draped over the blocks;</li>
 *   <li>all nine cut at once, but the cuts stay faint lines; the echoes run back;</li>
 *   <li>on the click every line is real: they flare, splinters fly, the light sinks away ({@code EntityShatters} takes the
 *       killed, {@link BladeScreen} the wielder's screen).</li>
 * </ul>
 * And the double ring where a phantom cut lands.
 */
final class QuantumBladeFx {
    private QuantumBladeFx() {}

    private static final float WR = 0.93F, WG = 0.99F, WB = 1.00F;
    private static final float CR = 0.25F, CG = 0.86F, CB = 1.00F;
    private static final float VR = 0.55F, VG = 0.40F, VB = 1.00F;
    private static final float[] CYAN = {CR, CG, CB}, VIOLET = {VR, VG, VB}, CORE = {WR, WG, WB}, DEEP = {0.03F, 0.30F, 0.62F};
    /** Ticks from the paths opening. */
    private static final float CUT = CollabBlade.PATHS_CUT_TICK - CollabBlade.PATHS_OPEN_TICK,
        SHEATHE = CollabBlade.PATHS_SHEATHE_TICK - CollabBlade.PATHS_OPEN_TICK, CLICK = CollabBlade.PATHS_CLICK_TICK - CollabBlade.PATHS_OPEN_TICK;
    private static final float REAL = 13, SPLINTERS = 18, PULSE = 8;
    private static final int PIXELS = 160, SLOTS = 3, OWN = PathShare.CUTS - 1;
    /** At most this many faces are drawn for the echoes; a heavy model gets fewer of them. 0.1.11.245: from 14000,
     * enough for all eight in the quantum suit (2247 faces each) with the new quantum blade. */
    private static final int MAX_FACES = 18_000;
    /** 0.1.11.245: the echoes drawn last (the capture scene logs them: a blade with too many faces would lose some). */
    private static String lastEchoes = "none";

    static String lastEchoes() { return lastEchoes; }

    /** A target, where it was last seen, and its size. */
    private static final class Goal {
        final int id;
        Vec3 feet;
        float width = 0.6F, height = 1.8F;

        Goal(int id, Vec3 feet) {
            this.id = id;
            this.feet = feet;
        }

        Vec3 middle() { return feet.add(0, height * 0.55, 0); }
    }

    /** One of the nine: its target, the how-manieth of how many of that target, and where it stands. */
    private record Path(int index, int target, int nth, int count) {}

    private static final class Cast {
        final int user;
        final Vec3 at;
        final List<Goal> goals = new ArrayList<>();
        final List<Path> paths = new ArrayList<>();
        final float start;
        Fringes fringes;
        /** This frame's echo: the wielder's faces. */
        List<float[]> echo = List.of();

        Cast(int user, Vec3 at, float start) {
            this.user = user;
            this.at = at;
            this.start = start;
        }
    }

    /** The interference on the ground: its picture and the block tops it lies on (x, y, z of each). */
    private static final class Fringes {
        final InterferenceField field;
        final float[] light = new float[PIXELS * PIXELS];
        final float x0, z0, side;
        final List<float[]> tops = new ArrayList<>();
        final int slot;
        float fade = 1;

        Fringes(InterferenceField field, float x0, float z0, float side, int slot) {
            this.field = field;
            this.x0 = x0;
            this.z0 = z0;
            this.side = side;
            this.slot = slot;
        }
    }

    /** A cut that has become real. */
    private record Real(Vec3 from, Vec3 to, boolean violet) {}
    private record Burst(int user, float start, long seed, List<Real> cuts, List<Vec3> hit, Fringes fringes) {}
    private record Echo(Vec3 pos, float start, float life) {}

    private static final List<Cast> CASTS = new ArrayList<>();
    private static final List<Burst> BURSTS = new ArrayList<>();
    private static final List<Echo> ECHOES = new ArrayList<>();
    private static final DynamicTexture[] PICTURES = new DynamicTexture[SLOTS];

    static void accept(BladeFxPacket p, float now) {
        Minecraft mc = Minecraft.getInstance();
        int[] ids = p.entityIds();
        if (mc.level == null) return;
        switch (p.kind()) {
            case BladeFxPacket.QUANTUM_CAST -> {
                if (ids.length == 0) return;
                CASTS.removeIf(c -> c.user == ids[0]);
                CASTS.add(cast(mc, p, ids, now));
            }
            case BladeFxPacket.QUANTUM_CLICK -> {
                if (ids.length == 0) return;
                Fringes fringes = null;
                for (Cast c : CASTS) if (c.user == ids[0]) fringes = c.fringes;
                CASTS.removeIf(c -> c.user == ids[0]);
                burst(mc, p, ids, now, fringes);
            }
            case BladeFxPacket.QUANTUM_ECHO -> ECHOES.add(new Echo(p.pos(), now, 5.5F));
            default -> {}
        }
    }

    // ------------------------------------------------------------------ the paths

    private static Cast cast(Minecraft mc, BladeFxPacket p, int[] ids, float now) {
        Cast c = new Cast(ids[0], p.pos(), now);
        for (int i = 1; i < ids.length && i <= PathShare.CUTS; i++) {
            Entity e = mc.level.getEntity(ids[i]);
            if (e != null) c.goals.add(new Goal(ids[i], e.position()));
        }
        if (c.goals.isEmpty()) {   // nobody there: the paths meet a little ahead
            Vec3 flat = new Vec3(p.dir().x, 0, p.dir().z);
            c.goals.add(new Goal(-1, p.pos().add((flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize()).scale(4.5))));
        }
        follow(mc, c, 1);
        int[] target = PathShare.assign(c.goals.size());
        int[] seen = new int[c.goals.size()];
        for (int i = 0; i < target.length; i++) c.paths.add(new Path(i, target[i], seen[target[i]]++, PathShare.share(c.goals.size(), target[i])));
        c.fringes = fringes(mc, c);
        return c;
    }

    /** Where the targets are now. */
    private static void follow(Minecraft mc, Cast c, float partial) {
        for (Goal g : c.goals) {
            Entity e = g.id < 0 || mc.level == null ? null : mc.level.getEntity(g.id);
            if (e == null) continue;
            g.feet = e.getPosition(partial);
            g.width = e.getBbWidth();
            g.height = e.getBbHeight();
        }
    }

    /** Where a path's echo stands; the wielder's own stays where they are. */
    private static Vec3 stand(Cast c, Path p) {
        if (p.index == OWN) return c.at;
        Goal g = c.goals.get(p.target);
        double a = PathShare.angle(p.target, p.nth, p.count), r = PathShare.distance(p.count, g.width);
        return g.feet.add(Math.cos(a) * r, 0, Math.sin(a) * r);
    }

    /** The line of a cut through a target, the same for its faint and its real form. */
    private static Vec3[] line(Vec3 middle, float width, int cut, int target, int nth, int count) {
        double az = PathShare.angle(target, nth, count) + 1.2 + (BladeFxRenderer.hash(cut * 31L + 3) - 0.5) * 0.6;
        double el = (BladeFxRenderer.hash(cut * 53L + 11) - 0.5) * 1.25;
        Vec3 d = new Vec3(Math.cos(az) * Math.cos(el), Math.sin(el), Math.sin(az) * Math.cos(el));
        double l = (count >= 6 ? 3.0 : count >= 3 ? 2.3 : 1.8) + width * 0.5;
        Vec3 at = middle.add(0, (BladeFxRenderer.hash(cut * 17L + 5) - 0.5) * 0.4, 0);
        return new Vec3[]{at.subtract(d.scale(l)), at.add(d.scale(l))};
    }

    // ------------------------------------------------------------------ the interference on the ground

    private static Fringes fringes(Minecraft mc, Cast c) {
        boolean[] used = new boolean[SLOTS];
        for (Cast o : CASTS) if (o.fringes != null) used[o.fringes.slot] = true;
        for (Burst b : BURSTS) if (b.fringes != null) used[b.fringes.slot] = true;
        int slot = 0;
        while (slot < SLOTS && used[slot]) slot++;
        if (slot == SLOTS) return null;
        int n = c.goals.size();
        float reach = n == 1 ? 6.5F : 4;
        float[] tx = new float[n], tz = new float[n], x = new float[PathShare.CUTS], z = new float[PathShare.CUTS];
        int[] group = new int[PathShare.CUTS];
        // relative to the wielder: far from the world's middle a float has too few digits for a wave
        double ox = Math.floor(c.at.x), oz = Math.floor(c.at.z);
        float minX = Float.MAX_VALUE, minZ = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            tx[i] = (float) (c.goals.get(i).feet.x - ox);
            tz[i] = (float) (c.goals.get(i).feet.z - oz);
            minX = Math.min(minX, tx[i] - reach);
            maxX = Math.max(maxX, tx[i] + reach);
            minZ = Math.min(minZ, tz[i] - reach);
            maxZ = Math.max(maxZ, tz[i] + reach);
        }
        for (Path p : c.paths) {
            Vec3 s = stand(c, p);
            x[p.index] = (float) (s.x - ox);
            z[p.index] = (float) (s.z - oz);
            group[p.index] = p.target;
        }
        float side = Math.min(24, Mth.ceil(Math.max(maxX - minX, maxZ - minZ)) + 1);
        float x0 = Mth.floor((minX + maxX - side) / 2), z0 = Mth.floor((minZ + maxZ - side) / 2);
        Fringes f = new Fringes(new InterferenceField(x, z, group, tx, tz, reach), (float) (x0 + ox), (float) (z0 + oz), side, slot);
        f.field.prepare(PIXELS, x0, z0, side);
        int base = Mth.floor(c.goals.get(0).feet.y + 0.01);
        for (int bx = 0; bx < side; bx++)
            for (int bz = 0; bz < side; bz++) {
                float px = x0 + bx + 0.5F, pz = z0 + bz + 0.5F, near = Float.MAX_VALUE;
                for (int i = 0; i < n; i++) near = Math.min(near, (px - tx[i]) * (px - tx[i]) + (pz - tz[i]) * (pz - tz[i]));
                if (near > (reach + 0.8F) * (reach + 0.8F)) continue;
                double top = top(mc.level, (int) (f.x0 + bx), base, (int) (f.z0 + bz));
                if (!Double.isNaN(top)) f.tops.add(new float[]{f.x0 + bx, (float) top, f.z0 + bz});
            }
        if (PICTURES[slot] == null) {
            PICTURES[slot] = new DynamicTexture("siteration:quantum_blade_fx/" + slot, PIXELS, PIXELS, true);
            mc.getTextureManager().register(picture(slot), PICTURES[slot]);
        }
        paint(f, 0, 0);
        return f;
    }

    private static Identifier picture(int slot) {
        return Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "dynamic/blade_fringes_" + slot);
    }

    /** The height of the ground in a column, from 2 blocks above {@code base} to 3 below; NaN when there is none. */
    private static double top(Level level, int x, int base, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = base + 2; y >= base - 3; y--) {
            var shape = level.getBlockState(at.set(x, y, z)).getCollisionShape(level, at);
            if (shape.isEmpty()) continue;
            return level.getBlockState(at.set(x, y + 1, z)).isSolidRender() ? Double.NaN : y + shape.max(Direction.Axis.Y);
        }
        return Double.NaN;
    }

    private static void paint(Fringes f, float lock, float time) {
        NativeImage image = PICTURES[f.slot].getPixels();
        if (image == null) return;
        f.field.fill(f.light, lock, time);
        for (int i = 0; i < f.light.length; i++) image.setPixelABGR(i % PIXELS, i / PIXELS, InterferenceField.colour(f.light[i]));
        PICTURES[f.slot].upload();
    }

    private static float lock(float age) { return smooth((age - CUT + 2) / 8); }

    /** Draws the fringes on the ground; after the blended passes, into its own buffer. */
    static void renderFringes(MultiBufferSource.BufferSource buffers, Matrix4f m, float now) {
        for (Cast c : CASTS) {
            float age = now - c.start;
            if (c.fringes != null) fringes(buffers, m, c.fringes, smooth(age / 5) * (0.55F + 0.45F * lock(age)) * Mth.clamp((CLICK + 4 - age) / 3, 0, 1));
        }
        for (Burst b : BURSTS) {
            float t = (now - b.start) / REAL;
            if (b.fringes != null && t < 1) fringes(buffers, m, b.fringes, (1 - t) * (1 - t));
        }
    }

    private static void fringes(MultiBufferSource.BufferSource buffers, Matrix4f m, Fringes f, float light) {
        if (light <= 0.02F || f.tops.isEmpty()) return;
        RenderType type = RenderTypes.eyes(picture(f.slot));
        VertexConsumer vc = buffers.getBuffer(type);
        int k = Math.round(255 * Math.min(1, light));
        for (float[] t : f.tops) {
            float u0 = (t[0] - f.x0) / f.side, v0 = (t[2] - f.z0) / f.side, d = 1 / f.side, y = t[1] + 0.02F;
            ground(vc, m, t[0], y, t[2], u0, v0, k);
            ground(vc, m, t[0], y, t[2] + 1, u0, v0 + d, k);
            ground(vc, m, t[0] + 1, y, t[2] + 1, u0 + d, v0 + d, k);
            ground(vc, m, t[0] + 1, y, t[2], u0 + d, v0, k);
        }
        buffers.endBatch(type);
    }

    private static void ground(VertexConsumer vc, Matrix4f m, float x, float y, float z, float u, float v, int k) {
        vc.addVertex(m, x, y, z).setColor(k, k, k, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    // ------------------------------------------------------------------ the own screen

    /** How doubled the own screen is (0..1): while the own paths are open. */
    static float split(float now) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return 0;
        for (Cast c : CASTS) {
            float age = now - c.start;
            if (c.user == mc.player.getId() && age >= 0) return smooth((age - 1) / 6) * Mth.clamp((CLICK + 1 - age) / 2, 0, 1);
        }
        return 0;
    }

    /** The flash (0..1) as the own paths become one. */
    static float pulse(float now) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return 0;
        for (Burst b : BURSTS)
            if (b.user == mc.player.getId() && !b.hit.isEmpty()) {
                float t = Mth.clamp((now - b.start) / PULSE, 0, 1);
                return (1 - t) * (1 - t);
            }
        return 0;
    }

    // ------------------------------------------------------------------ life

    static boolean isEmpty() {
        return CASTS.isEmpty() && BURSTS.isEmpty() && ECHOES.isEmpty();
    }

    static void clear() {
        CASTS.clear();
        BURSTS.clear();
        ECHOES.clear();
    }

    static void prune(int ticks) {
        CASTS.removeIf(c -> ticks - c.start > CLICK + 4);
        BURSTS.removeIf(b -> ticks - b.start > SPLINTERS + 1);
        ECHOES.removeIf(e -> ticks - e.start > e.life + 1);
        for (Cast c : CASTS) {
            float age = ticks - c.start, lock = lock(age);
            // once locked the picture stays as it is
            if (c.fringes != null && (lock < 1 || lock(age - 1) < 1)) paint(c.fringes, lock, age);
        }
    }

    /** Once a frame, before anything is drawn: where the targets are, and the echoes' shape. */
    static void prepare(float now, float partial) {
        Minecraft mc = Minecraft.getInstance();
        for (Cast c : CASTS) {
            follow(mc, c, partial);
            Entity user = mc.level == null ? null : mc.level.getEntity(c.user);
            c.echo = user != null && presence(now - c.start) > 0.02F ? EntitySplits.outline(user, partial) : List.of();
        }
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** How strongly the echoes show. */
    private static float presence(float age) {
        return smooth(age / 3) * (1 - smooth((age - CLICK + 1.5F) / 1.5F));
    }

    /** How far out on their paths they are: out before the cut, back while the blade is sheathed. */
    private static float out(float age) {
        float go = 1 - Mth.clamp(age / (CUT - 1.5F), 0, 1), back = Mth.clamp((age - SHEATHE) / (CLICK - SHEATHE), 0, 1);
        return (1 - go * go * go) * (1 - back * back * back);
    }

    // ------------------------------------------------------------------ drawing

    /** A deep blue under the echoes and the cuts, which light alone would not show against a bright sky. */
    static void renderTranslucent(VertexConsumer vc, Matrix4f m, Vec3 cam, float now, float partial) {
        for (Cast c : CASTS) {
            float age = now - c.start;
            echoes(vc, m, cam, c, age, partial, now, false);
            if (age >= CUT) for (Path p : c.paths) faint(vc, m, cam, c, p, age, false);
        }
        for (Burst b : BURSTS) {
            float t = (now - b.start) / REAL;
            if (t < 0 || t > 1) continue;
            for (Real r : b.cuts) taper(vc, m, cam, r.from, r.to, 0.16F * (1 - t), DEEP, 0.7F * (1 - t) * (1 - t));
        }
    }

    static void renderGlow(VertexConsumer vc, Matrix4f m, Vec3 cam, Vector3f camLeft, Vector3f camUp, float now, float partial, boolean reduced) {
        for (Cast c : CASTS) {
            float age = now - c.start;
            if (age < 0) continue;
            ways(vc, m, cam, c, age, partial);
            echoes(vc, m, cam, c, age, partial, now, true);
            if (age < CUT) continue;
            for (Path p : c.paths) {
                faint(vc, m, cam, c, p, age, true);
                sweep(vc, m, c, p, age - CUT, partial);
            }
        }
        for (Burst b : BURSTS) burst(vc, m, cam, camLeft, camUp, b, now - b.start, reduced);
        for (Echo e : ECHOES) {
            float age = now - e.start;
            if (age >= 0 && age <= e.life) drawEcho(vc, m, e, age);
        }
    }

    private static Vec3 wielder(Cast c, float partial) {
        Minecraft mc = Minecraft.getInstance();
        Entity user = mc.level == null ? null : mc.level.getEntity(c.user);
        return user == null ? c.at : user.getPosition(partial);
    }

    private static Vec3 where(Cast c, Path p, float age, Vec3 wielder) {
        return wielder.lerp(stand(c, p), out(age));
    }

    /** The way an echo looks: at its target. */
    private static Vec3 facing(Cast c, Path p) {
        Vec3 d = c.goals.get(p.target).feet.subtract(stand(c, p));
        return new Vec3(d.x, 0, d.z).normalize();
    }

    private static void echoes(VertexConsumer vc, Matrix4f m, Vec3 cam, Cast c, float age, float partial, float now, boolean glow) {
        float shown = presence(age);
        if (shown <= 0.02F || c.echo.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        float yaw = mc.level != null && mc.level.getEntity(c.user) instanceof LivingEntity user
            ? Mth.rotLerp(partial, user.yBodyRotO, user.yBodyRot) * Mth.DEG_TO_RAD : 0;
        Vec3 wielder = wielder(c, partial);
        int echoes = Mth.clamp(MAX_FACES / c.echo.size(), 2, OWN);
        float cut = glow ? Mth.clamp(1 - Math.abs(age - CUT - 1) / 3, 0, 1) : 0, light = EchoLight.scale(EchoLight.area(c.echo));
        lastEchoes = echoes + " echoes of " + c.echo.size() + " faces, light " + light;
        for (Path p : c.paths) {
            if (p.index >= echoes) continue;
            Vec3 at = where(c, p, age, wielder), look = facing(c, p);
            // from the body's own yaw to the echo's, as it leaves
            float to = (float) Math.atan2(-look.x, look.z), turn = Mth.wrapDegrees((to - yaw) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD * smooth(out(age) * 1.5F);
            float cos = Mth.cos(-turn), sin = Mth.sin(-turn);
            double ex = cam.x - at.x, ey = cam.y - at.y, ez = cam.z - at.z;
            for (float[] f : c.echo) {
                int n = f.length / 3;
                float[] v = new float[f.length];
                for (int i = 0; i < f.length; i += 3) {
                    v[i] = f[i] * cos + f[i + 2] * sin;
                    v[i + 1] = f[i + 1];
                    v[i + 2] = -f[i] * sin + f[i + 2] * cos;
                }
                float ax = v[3] - v[0], ay = v[4] - v[1], az = v[5] - v[2], bx = v[6] - v[0], by = v[7] - v[1], bz = v[8] - v[2];
                double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, nl = Math.sqrt(nx * nx + ny * ny + nz * nz);
                if (nl < 1.0E-7) continue;
                double vx = ex - v[0], vy = ey - v[1], vz = ez - v[2], vl = Math.sqrt(vx * vx + vy * vy + vz * vz);
                float rim = 1 - (float) (Math.abs(nx * vx + ny * vy + nz * vz) / (nl * Math.max(vl, 1.0E-4)));
                rim = (float) Math.pow(Mth.clamp(rim, 0, 1), 1.6);
                for (int i = 0; i < 4; i++) {
                    int o = Math.min(i, n - 1) * 3;
                    float band = 0.5F + 0.5F * Mth.sin(v[o + 1] * 17 + now * 0.5F + p.index), hue = 0.5F + 0.5F * Mth.sin((v[o] + v[o + 2]) * 9 - now * 0.7F + p.index * 2);
                    float alpha = glow ? shown * (0.022F + 0.06F * band * hue + 0.24F * rim + 0.07F * cut) * light : shown * (0.08F + 0.26F * rim) * light;
                    float[] far = glow ? VIOLET : DEEP, near = glow ? CYAN : DEEP;
                    vc.addVertex(m, (float) (at.x + v[o]), (float) (at.y + v[o + 1]), (float) (at.z + v[o + 2])).setColor(
                        Mth.lerp(hue, far[0], near[0]), Mth.lerp(hue, far[1], near[1]), Mth.lerp(hue, far[2], near[2]), Mth.clamp(alpha, 0, 1));
                }
            }
        }
    }

    /** The many ways to each echo: thin lines that wander, longer as it goes, drawn in as it comes back. */
    private static void ways(VertexConsumer vc, Matrix4f m, Vec3 cam, Cast c, float age, float partial) {
        float shown = presence(age);
        if (shown <= 0.02F) return;
        Vec3 from = wielder(c, partial).add(0, 1.1, 0);
        float reach = out(age);
        int parts = 14;
        for (Path p : c.paths) {
            Vec3 to = p.index == OWN ? c.goals.get(p.target).middle() : stand(c, p).add(0, 1.1, 0);
            Vec3 d = to.subtract(from);
            if (d.lengthSqr() < 0.04) continue;
            Vec3 side = new Vec3(-d.z, 0, d.x).normalize();
            for (int w = 0; w < 3; w++) {
                long s = p.index * 101L + w * 17L;
                double wide = (BladeFxRenderer.hash(s) - 0.5) * 2.4, high = (BladeFxRenderer.hash(s + 1) - 0.35) * 1.5;
                Vec3 last = from;
                for (int i = 1; i <= parts; i++) {
                    float u = i / (float) parts;
                    if (u > reach + 0.02F) break;
                    double bow = Math.sin(Math.PI * u);
                    Vec3 at = from.add(d.scale(u)).add(side.scale(bow * (wide + 0.2 * Math.sin(u * (7 + 3 * w) + p.index + age * 0.12))))
                        .add(0, bow * (high + 0.1 * Math.cos(u * (9 + 2 * w) + w - age * 0.1)), 0);
                    float far = (float) at.distanceTo(cam), head = (float) Math.exp(-(reach - u) * 9), width = Math.max(0.006F, 0.0013F * far);
                    float clear = Mth.clamp((far - 1.6F) / 3, 0, 1);   // not across the own eyes
                    float[] rgb = w == 2 ? VIOLET : CYAN;
                    FxDraw.line(vc, m, last, at, cam, width * (1 + head), rgb[0], rgb[1], rgb[2], shown * clear * (0.30F + 0.6F * head));
                    last = at;
                }
            }
        }
    }

    /** A cut that is only possible: a faint line. */
    private static void faint(VertexConsumer vc, Matrix4f m, Vec3 cam, Cast c, Path p, float age, boolean glow) {
        Goal g = c.goals.get(p.target);
        Vec3[] l = line(g.middle(), g.width, p.index, p.target, p.nth, p.count);
        float born = Mth.clamp((age - CUT) / 1.2F, 0, 1), fresh = Mth.clamp(1 - (age - CUT) / 3, 0, 1);
        float waver = (1 - lock(age)) * 0.12F * Mth.sin(age * 1.7F + p.index * 2);
        float alpha = (0.34F + 0.5F * fresh + waver) * Mth.clamp((CLICK + 2 - age) / 2, 0, 1);
        Vec3 to = l[0].lerp(l[1], born);
        if (glow) taper(vc, m, cam, l[0], to, 0.05F, p.index % 3 == 2 ? VIOLET : CYAN, alpha);
        else taper(vc, m, cam, l[0], to, 0.035F, DEEP, alpha);
    }

    /** The light of the nine blades. */
    private static void sweep(VertexConsumer vc, Matrix4f m, Cast c, Path p, float age, float partial) {
        if (age < 0 || age > 5) return;
        Vec3 look = p.index == OWN && wielderEntity(c) instanceof LivingEntity user ? Vec3.directionFromRotation(0, user.yBodyRot) : facing(c, p);
        Vec3 at = (p.index == OWN ? wielder(c, partial) : stand(c, p)).add(0, 1.15, 0);
        double roll = p.index == OWN ? -0.75 : (BladeFxRenderer.hash(p.index * 7L + 2) - 0.5) * 1.9;
        Vec3 right = new Vec3(-look.z, 0, look.x);
        Vec3 across = right.scale(Math.cos(roll)).add(0, -Math.sin(roll), 0);
        float t = age / 5, own = p.index == OWN ? 1 : 0.6F;
        SlashLight.crescent(vc, m, at, look, across, -1.6F, 1.5F, p.index == OWN ? 2.6F : 1.9F, p.index == OWN ? 0.8F : 0.5F,
            Mth.clamp(age / 0.9F + 0.15F, 0, 1), Mth.clamp((t - 0.25F) / 0.75F, 0, 1), (1 - t * t) * own,
            p.index % 3 == 2 ? VIOLET : CYAN, CORE, p.index * 977L + 5);
    }

    private static Entity wielderEntity(Cast c) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? null : mc.level.getEntity(c.user);
    }

    /** A line that narrows to both ends, wide enough to be seen at every distance. */
    private static void taper(VertexConsumer vc, Matrix4f m, Vec3 cam, Vec3 from, Vec3 to, float width, float[] rgb, float alpha) {
        if (alpha <= 0.01F || from.distanceToSqr(to) < 1.0E-4) return;
        int parts = 8;
        for (int i = 0; i < parts; i++) {
            Vec3 a = from.lerp(to, i / (double) parts), b = from.lerp(to, (i + 1) / (double) parts);
            float k = (float) Math.pow(Mth.sin(Mth.PI * (i + 0.5F) / parts), 0.6);
            FxDraw.line(vc, m, a, b, cam, Math.max(width * k, 0.0012F * (float) a.distanceTo(cam)), rgb[0], rgb[1], rgb[2], Mth.clamp(alpha * (0.4F + 0.6F * k), 0, 1));
        }
    }

    // ------------------------------------------------------------------ the click

    private static void burst(Minecraft mc, BladeFxPacket p, int[] ids, float now, Fringes fringes) {
        List<Integer> order = new ArrayList<>();   // the targets, in the order of their first cut
        for (int i = 1; i < ids.length; i++) if (!order.contains(ids[i])) order.add(ids[i]);
        List<Real> cuts = new ArrayList<>();
        List<Vec3> hit = new ArrayList<>();
        for (int t = 0; t < order.size(); t++) {
            int id = order.get(t), count = 0, nth = 0;
            for (int i = 1; i < ids.length; i++) if (ids[i] == id) count++;
            Entity e = mc.level.getEntity(id);
            if (e == null) continue;
            Vec3 middle = e.position().add(0, e.getBbHeight() * 0.55, 0);
            hit.add(middle);
            for (int i = 1; i < ids.length; i++) {
                if (ids[i] != id) continue;
                Vec3[] l = line(middle, e.getBbWidth(), i - 1, t, nth++, count);
                cuts.add(new Real(l[0], l[1], (i - 1) % 3 == 2));
            }
        }
        BURSTS.add(new Burst(ids[0], now, ids[0] * 7919L + Float.floatToIntBits(now), cuts, hit, fringes));
        if (!hit.isEmpty()) BladeShake.add(hit.get(0), (p.flags() & BladeFxPacket.FLAG_SUPER) != 0 ? 2.4F : 1.7F, 11);
    }

    private static void burst(VertexConsumer vc, Matrix4f m, Vec3 cam, Vector3f camLeft, Vector3f camUp, Burst b, float age, boolean reduced) {
        if (age < 0) return;
        BladeFxRenderer.sheathGlint(vc, m, camLeft, camUp, b.user, age, CORE, reduced);
        float scale = reduced ? 0.5F : 1;
        if (age < REAL) {
            float t = age / REAL, light = (1 - t) * (1 - t);
            double grow = 0.9 * (1 - Math.pow(1 - Mth.clamp(age / 6, 0, 1), 3));
            for (Real r : b.cuts) {
                Vec3 d = r.to.subtract(r.from).normalize().scale(grow), from = r.from.subtract(d), to = r.to.add(d);
                taper(vc, m, cam, from, to, 0.34F * (1 - t), r.violet ? VIOLET : CYAN, 0.42F * light * scale);
                taper(vc, m, cam, from, to, 0.10F * (1 - t) + 0.01F, CYAN, 0.9F * light * scale);
                taper(vc, m, cam, from, to, 0.04F * (1 - t) + 0.006F, CORE, light);
            }
        }
        for (int h = 0; h < b.hit.size(); h++) {
            Vec3 at = b.hit.get(h);
            float share = b.cuts.size() / (float) Math.max(1, b.hit.size());   // the fewer targets, the brighter
            if (age < 6) {
                float k = 1 - age / 6;
                FxDraw.star(vc, m, at, camLeft, camUp, (0.6F + 0.22F * share) * (0.5F + 0.5F * k), CR, CG, CB, k * k * 0.9F * scale);
                FxDraw.ring(vc, m, at, cam.subtract(at), 0.3F + (0.14F + 0.035F * share) * age, 0.07F * k, CR, CG, CB, k * 0.7F * scale, 28);
            }
            int splinters = Math.round(10 + 5 * share);
            for (int i = 0; i < splinters; i++) {
                long s = b.seed + h * 1009L + i * 71L;
                float life = 6 + BladeFxRenderer.hash(s) * (SPLINTERS - 7);
                if (age > life) continue;
                float az = BladeFxRenderer.hash(s + 1) * Mth.TWO_PI, el = (BladeFxRenderer.hash(s + 2) - 0.5F) * 2.6F, speed = 0.12F + 0.3F * BladeFxRenderer.hash(s + 3);
                Vec3 way = new Vec3(Mth.cos(az) * Mth.cos(el), Mth.sin(el), Mth.sin(az) * Mth.cos(el));
                Vec3 head = at.add(way.scale(way(speed, age))), tail = at.add(way.scale(way(speed, Math.max(0, age - 1.3F))));
                float left = 1 - age / life;
                float[] rgb = i % 4 == 0 ? VIOLET : CYAN;
                FxDraw.line(vc, m, tail, head, cam, 0.016F + 0.02F * left, rgb[0], rgb[1], rgb[2], left * 0.95F);
            }
        }
    }

    private static double way(float speed, float t) { return speed * (1 - Math.exp(-0.14 * t)) / 0.14; }

    // ------------------------------------------------------------------ a phantom cut

    private static void drawEcho(VertexConsumer vc, Matrix4f m, Echo e, float age) {
        float t = age / e.life, alpha = (1 - t) * (1 - t);
        if (alpha <= 0.02F) return;
        Vec3 up = new Vec3(0, 1, 0);
        float r = 0.45F + 0.55F * t;
        FxDraw.ring(vc, m, e.pos.add(0, 0.08, 0), up, r, 0.04F, CR, CG, CB, alpha * 0.85F, 20);
        FxDraw.ring(vc, m, e.pos.add(0, -0.08, 0), up, r * 0.82F, 0.03F, WR, WG, WB, alpha * 0.75F, 20);
    }
}
