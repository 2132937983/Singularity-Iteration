// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.WingmanCombat;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanImpact;
import com.miophas.singularity_iteration.common.armory.WingmanMoves;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.RenderTypeTextures;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.split.EntitySplits;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.428: the light of the strikes of {@link WingmanMoves}. Nothing here is a picture laid over the fight; each piece is a
 * trace of the blow and lies in the world:
 *
 * <ul>
 *   <li><b>The edge.</b> It heats up while the strike gathers (0.1.11.429: before a heavy blow and a slam light runs into it, faster
 *       and faster, and is still for a moment); then a hair of light stays on the very path the edge takes (the
 *       pose is asked for it, many times a frame), with a thin veil behind it that tears away.</li>
 *   <li><b>The blow.</b> A blade leaves a glowing cut on its target, an axe or a mace cracks, both cooling from white to the
 *       weapon's colour to nothing; sparks fly on along the blow, fall and bounce. The target is thrown back in one jolt and
 *       held there for the hit-stop.</li>
 *   <li><b>The surroundings.</b> For two ticks the blow lights the bodies near it, face by face, and the ground.</li>
 *   <li><b>The ground.</b> A heavy blow and a slam crack it. 0.1.11.429: the cracks cool from their ends to the middle, embers rise
 *       from them, and what the ground is made of is thrown up ({@link WingmanRubble}).</li>
 * </ul>
 * 0.1.11.436: {@link WingmanBurstFx} draws its boosts and shots with the same pen, in the same pass. 0.1.11.461: the turrets use the pen,
 * the cracks ({@link #scorch}) and the light on bodies ({@link #flash}) too; those show also when the Wingmen's effects are off.
 *
 * All of it nearly stands still in the hit-stop. With a shader pack the lines are drawn in plain light, and the marks on bodies
 * are left out. Client option {@code suit_visuals.wingman_fx}; the brightness follows the reduced-flashes option.
 */
public final class WingmanStrikeFx {
    private WingmanStrikeFx() {}

    /** How fast this light ages in a hit-stop. */
    private static final float SLOW = 0.22F;
    /** Ticks the path of an edge glows, blocks of path at most, and the ticks between two points of it. */
    private static final float TRAIL = 4.25F, REACH = 7.2F, STEP = 0.03F;
    /** Ticks a mark on a body lasts (of a cut; of a heavy blow), and a crack in the ground (of a heavy blow; of a slam). */
    private static final float MARK = 20, DEEP_MARK = 30, CRACK = 32, SLAM_CRACK = 44;
    private static final float[] WHITE = {1, 1, 1};

    /** A point of the edge's path: its end, a point nearer the hand, and the light's age when it was there. */
    private record Point(Vec3 tip, Vec3 grip, float clock, float[] rgb, boolean first) { }

    /** What a Wingman's weapon leaves, from frame to frame. */
    private static final class Edge {
        final ArrayDeque<Point> path = new ArrayDeque<>();
        float clock, seen = Float.NaN, x;
        int action = Integer.MIN_VALUE, struck = Integer.MIN_VALUE;
        Matrix4f frame;
        Vec3 origin;
    }

    private static final EntityState<Edge> EDGES = EntityState.perLife();

    private record Spark(Vec3 speed, float life, float size, boolean glows) { }

    /** A blow on a target: where, which way out of the body and along the blow, relative to the target as it stood. */
    private static final class Blow {
        final Entity victim;
        final Vec3 at;
        final Vector3f local, out, along;
        final float start, yaw, size, floor;
        final int stop, weight;
        final boolean blunt;
        final float[] rgb;
        final Vec3 throwTo;
        final List<Spark> sparks = new ArrayList<>();

        Blow(Entity victim, Vec3 at, Vector3f out, Vector3f along, Vec3 throwTo, float start, int stop, WingmanMoves.Move move, boolean blunt, float[] rgb, float floor) {
            this.victim = victim;
            this.at = at;
            this.yaw = yaw(victim, 1);
            this.local = at.subtract(victim.position()).toVector3f();
            this.out = out;
            this.along = along;
            this.throwTo = throwTo;
            this.start = start;
            this.stop = stop;
            this.weight = move.weight;
            this.blunt = blunt;
            this.rgb = rgb;
            this.floor = floor;
            this.size = Mth.clamp(victim.getBbHeight() * (blunt ? 0.5F : 0.36F), 0.35F, 1.6F) * (weight == 1 ? 0.85F : 1);
        }

        float age(float now) { return now - start; }

        float clock(float now) { return WingmanStrikeFx.clock(age(now), stop); }

        float mark() { return weight > 1 ? DEEP_MARK : MARK; }
    }

    /** A spark that rises from a crack: where, when, for how long, its size and its sway. */
    private record Ember(Vec3 at, float born, float life, float size, float sway) { }

    /** Cracks in the ground: rays of points on it. */
    private record Crack(List<Vec3[]> rays, List<Ember> embers, float start, int stop, boolean slam, float[] rgb, Vec3 middle, Vec3 up, boolean cold) {
        Crack(List<Vec3[]> rays, List<Ember> embers, float start, int stop, boolean slam, float[] rgb, Vec3 middle) { this(rays, embers, start, stop, slam, rgb, middle, new Vec3(0, 1, 0), false); }

        float clock(float now) { return WingmanStrikeFx.clock(now - start, stop); }

        float life() { return slam ? SLAM_CRACK : CRACK; }

        float size() { return slam ? 1.9F : 1; }
    }

    /** The age of the light of a blow {@code t} ticks ago that stops for {@code stop} ticks: it nearly stands still in the hit-stop. */
    static float clock(float t, int stop) { return t < stop ? t * SLOW : t - stop * (1 - SLOW); }

    /** How strongly the cracks of a blow still glow at {@code age}, 1..0. */
    static float glowing(float age, boolean slam) { return age < 0 ? 0 : (float) Math.pow(Mth.clamp(1 - age / (0.62F * (slam ? SLAM_CRACK : CRACK)), 0, 1), 1.5); }

    private static final List<Blow> BLOWS = ClientState.perLevel(new ArrayList<>());
    private static final List<Crack> CRACKS = ClientState.perLevel(new ArrayList<>());
    private static int ticks;

    /** 0.1.11.461: a light that flares up at a place and is gone after {@code life} ticks. */
    private record Flash(Vec3 at, float power, float reach, float[] rgb, float start, float life) {
        float shine(float now) { float u = Mth.clamp((now - start) / life, 0, 1); return power * (1 - u) * (1 - u); }
    }

    private static final List<Flash> FLASHES = ClientState.perLevel(new ArrayList<>());
    /** Cracks at most, and how many of them the turrets may fill. */
    private static final int MOST_CRACKS = 24;

    /** For {@code life} ticks a light at {@code at} falls on the bodies near it. */
    public static void flash(Vec3 at, float power, float reach, float[] rgb, float life) {
        if (FLASHES.size() > 24) FLASHES.remove(0);
        FLASHES.add(new Flash(at, power, reach, rgb, ticks, life));
    }

    /**
     * A shot goes into a block: cracks that glow and cool, sparks that rise from them, and with {@code blocks} a little of what it is made of.
     * A place that has just been hit does not crack again.
     */
    public static void scorch(Level level, Vec3 on, net.minecraft.world.phys.BlockHitResult hit, float size, float[] rgb, boolean blocks) {
        if (Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(on) > 64 * 64) return;
        var state = level.getBlockState(hit.getBlockPos());
        if (state.getRenderShape() == RenderShape.INVISIBLE) return;
        for (Crack c : CRACKS) if (c.middle.distanceToSqr(on) < 0.5 && c.clock(ticks) < 12) return;
        Vec3 out = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        RandomSource r = level.getRandom();
        List<Vec3[]> rays = rays(level, on, out, r, size);
        List<Ember> embers = new ArrayList<>();
        for (int i = 0; !rays.isEmpty() && i < 7; i++) {
            Vec3[] ray = rays.get(r.nextInt(rays.size()));
            float along = (0.1F + 0.6F * r.nextFloat()) * (ray.length - 1);
            embers.add(new Ember(ray[(int) along].lerp(ray[(int) along + 1], along % 1), 1 + r.nextFloat() * 0.5F * CRACK, 10 + 10 * r.nextFloat(), r.nextFloat(), r.nextFloat() * 6));
        }
        if (CRACKS.size() >= MOST_CRACKS) CRACKS.remove(0);
        if (!rays.isEmpty()) CRACKS.add(new Crack(rays, embers, ticks, 0, false, rgb, on, out, false));
        boolean dusty = lightShader != null && !IrisCompat.shaderPackInUse(), up = out.y > 0.5;
        if (blocks && up) WingmanRubble.strike(level, on, hit.getBlockPos(), state, false, ticks, 0, rgb, dusty, r);
        var block = new BlockParticleOption(ParticleTypes.BLOCK, state);
        for (int i = 0; i < (blocks && up ? 3 : 6); i++)
            level.addParticle(block, on.x + out.x * 0.08, on.y + out.y * 0.08, on.z + out.z * 0.08, out.x * 0.2 + r.nextGaussian() * 0.1, 0.12 + 0.15 * r.nextFloat(), out.z * 0.2 + r.nextGaussian() * 0.1);
    }

    private static ShaderInstance lightShader, surfaceShader;

    /** The shaders, for {@link SiRenderTypes}. */
    public static ShaderInstance lightShader() { return lightShader; }

    public static ShaderInstance surfaceShader() { return surfaceShader; }

    // ---- what happens

    /** A blow of {@code w} landed on {@code victim}: true when it is one of these strikes (and is shown here). */
    static boolean hit(WingmanEntity w, @Nullable Entity victim, byte kind, int stop, Vec3 at) {
        WingmanMoves.Move move = kind == WingmanImpact.SLAM ? WingmanMoves.SLAM_IMPACT
            : kind == WingmanImpact.STRIKE || kind == WingmanImpact.HEAVY ? w.action().move : null;
        if (move == null || victim == null || kind != WingmanImpact.SLAM && move == WingmanMoves.SLAM_FALL) return false;
        if (move.weight > 1) BladeShake.add(at, move.weight == 2 ? 0.35F : move.weight == 3 ? 0.8F : 1.3F, 3 + move.weight + stop / 2);
        if (!FcsClientConfig.wingmanFx()) return true;
        float yaw = w.yBodyRot * Mth.DEG_TO_RAD;
        boolean left = w.getMainArm() == HumanoidArm.LEFT;
        // the way the edge goes as it lands, from the strike itself; on the side of the target the blow came from
        Vector3f tip = WingmanMotion.tip(w), a = WingmanMoves.weapon(move, move.hit - 0.4F, left, tip), b = WingmanMoves.weapon(move, move.hit + 0.02F, left, tip);
        Vector3f along = new Vector3f(a.x - b.x, a.y - b.y, b.z - a.z).rotateY(Mth.PI - yaw);
        Vec3 flat = w.position().subtract(victim.position()).multiply(1, 0, 1);
        Vector3f out = (flat.lengthSqr() < 1.0E-4 ? new Vec3(Mth.sin(yaw), 0, -Mth.cos(yaw)) : flat.normalize()).toVector3f();
        Vector3f fly = along.lengthSquared() < 1.0E-6F ? new Vector3f(0, -1, 0) : new Vector3f(along).normalize();
        along = new Vector3f(fly).fma(-fly.dot(out), out);
        if (along.lengthSquared() < 0.01F) along.set(0, -1, 0);
        along.normalize();
        boolean blunt = move.weight > 2 || move == WingmanMoves.KICK || WingmanCombat.heftOf(w.getMainHandItem()) != WingmanCombat.Heft.BLADE;
        if (blunt) along.negate();   // the cracks are drawn with the blow running down
        Vec3 away = new Vec3(-out.x, 0, -out.z), side = new Vec3(away.z, 0, -away.x);
        side = side.scale(Math.signum(side.x * fly.x + side.z * fly.z));   // the way the cut goes
        Vec3 ground = ground(w.level(), at, 3);
        Blow blow = new Blow(victim, at, out, along, away.scale(move.pushAway).add(side.scale(move.pushSide * 0.5)), ticks, stop, move, blunt,
            Arrays.copyOf(WingmanFx.slashPalette(w), 3), ground == null ? -1000 : (float) (ground.y - at.y));
        RandomSource r = w.getRandom();
        int sparks = switch (move.weight) { case 1 -> 9; case 2 -> 22; case 3 -> 46; default -> 54; };
        for (int i = 0; i < sparks; i++) {
            float fast = r.nextFloat(), power = move.weight == 1 ? 0.7F : 1;
            Vec3 v = new Vec3(fly.x, fly.y, fly.z).scale(0.1 + 0.25 * fast).add((r.nextFloat() - 0.5) * 0.8, (r.nextFloat() - 0.25) * 0.8, (r.nextFloat() - 0.5) * 0.8)
                .add(out.x * 0.2, 0.14, out.z * 0.2);
            blow.sparks.add(new Spark(v.scale((0.55 + 0.6 * fast) * power), 5 + 7 * r.nextFloat(), r.nextFloat(), r.nextFloat() > 0.7F));
        }
        BLOWS.removeIf(o -> o.victim == victim && BLOWS.size() > 12);
        if (BLOWS.size() > 40) BLOWS.remove(0);
        BLOWS.add(blow);
        return true;
    }

    /** The head of a heavy weapon, or a slam, reaches the ground. */
    private static void strikeGround(WingmanEntity w, WingmanMoves.Move move, float partial) {
        if (!FcsClientConfig.wingmanFx()) return;
        Vec3 from = w.getPosition(partial);
        Matrix4f frame = WingmanRenderer.frame(w, partial, from);
        if (frame == null) return;
        boolean slam = move == WingmanMoves.SLAM_IMPACT;
        Vector3f tip = frame.transformPosition(WingmanMoves.weapon(move, slam ? 0 : move.cutTo(), w.getMainArm() == HumanoidArm.LEFT, WingmanMotion.tip(w)).div(16));
        Vec3 at = from.add(tip.x, 0.6, tip.z), hit = ground(w.level(), at, slam ? 2.2 : 1.4);
        if (hit == null) return;
        BlockPos on = BlockPos.containing(hit.add(0, -0.05, 0));
        var state = w.level().getBlockState(on);
        RandomSource r = w.getRandom();
        float size = slam ? 1.9F : 1;
        List<Vec3[]> rays = new ArrayList<>();
        int n = slam ? 11 : 8;
        for (int i = 0; i < n; i++) {
            float turn = Mth.TWO_PI * i / n + r.nextFloat() * 0.5F, step = (0.45F + 0.75F * r.nextFloat()) * size / 4;
            List<Vec3> ray = new ArrayList<>(List.of(hit));
            for (int j = 0; j < 4; j++) {
                float a = turn + (r.nextFloat() - 0.5F) * 0.9F;
                Vec3 last = ray.get(j), next = ground(w.level(), last.add(Mth.cos(a) * step, 0.55, Mth.sin(a) * step), 1.1);
                if (next == null || Math.abs(next.y - last.y) > 0.01) break;   // it ends at a step
                ray.add(next);
            }
            if (ray.size() > 1) rays.add(ray.toArray(Vec3[]::new));
        }
        if (CRACKS.size() >= MOST_CRACKS) CRACKS.remove(0);
        float[] rgb = Arrays.copyOf(WingmanFx.slashPalette(w), 3);
        List<Ember> embers = new ArrayList<>();
        for (int i = 0; !rays.isEmpty() && i < (slam ? 22 : 11); i++) {
            Vec3[] ray = rays.get(r.nextInt(rays.size()));
            float along = (0.15F + 0.75F * r.nextFloat()) * (ray.length - 1);
            embers.add(new Ember(ray[(int) along].lerp(ray[(int) along + 1], along % 1), 2 + r.nextFloat() * 0.5F * (slam ? SLAM_CRACK : CRACK), 12 + 12 * r.nextFloat(),
                r.nextFloat(), r.nextFloat() * 6));
        }
        int stop = slam ? move.stop : 0;
        CRACKS.add(new Crack(rays, embers, ticks + partial, stop, slam, rgb, hit));
        if (state.getRenderShape() == RenderShape.INVISIBLE) return;
        var block = new BlockParticleOption(ParticleTypes.BLOCK, state);
        var dust = new BlockParticleOption(ParticleTypes.DUST_PILLAR, state);
        boolean dusty = lightShader != null && !IrisCompat.shaderPackInUse(), rubble = WingmanRubble.strike(w.level(), hit, on, state, slam, ticks + partial, stop, rgb, dusty, r);
        for (int i = 0; i < (slam ? 40 : 14) * (rubble ? 0.4F : 1); i++) {
            float a = r.nextFloat() * Mth.TWO_PI, d = (0.15F + 0.5F * r.nextFloat()) * size;
            w.level().addParticle(block, hit.x + Mth.cos(a) * d, hit.y + 0.1, hit.z + Mth.sin(a) * d, Mth.cos(a) * 0.25, 0.25 + 0.3 * r.nextFloat(), Mth.sin(a) * 0.25);
        }
        for (int i = 0; i < (rubble && dusty ? 0 : (slam ? 34 : 8) / (rubble ? 3 : 1)); i++) {
            float a = r.nextFloat() * Mth.TWO_PI, d = (0.3F + 0.7F * r.nextFloat()) * size;
            w.level().addParticle(dust, hit.x + Mth.cos(a) * d, hit.y + 0.05, hit.z + Mth.sin(a) * d, r.nextGaussian() * 0.05, (slam ? 0.2 : 0.1) * r.nextFloat(), r.nextGaussian() * 0.05);
        }
    }

    /** 0.1.11.430: a thrown body strikes a wall, which cracks, or comes down: what it is made of comes off, and dust. No light: the body has none. */
    static void bodyStrikes(Level level, Entity body, Vec3 at, boolean wall, boolean driven) {
        if (driven) BladeShake.add(at, 0.7F, 6);
        if (!FcsClientConfig.wingmanFx()) return;
        Vec3 way = wall ? at.subtract(body.position()).multiply(1, 0, 1) : new Vec3(0, -1, 0);
        if (way.lengthSqr() < 1.0E-6) return;
        Vec3 start = wall ? new Vec3(at.x, at.y, at.z).subtract(way.normalize().scale(0.4)) : at.add(0, 0.4, 0);
        var hit = level.clip(new ClipContext(start, start.add(way.normalize().scale(1.4)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (hit.getType() == HitResult.Type.MISS || hit.isInside()) return;
        var state = level.getBlockState(hit.getBlockPos());
        if (state.getRenderShape() == RenderShape.INVISIBLE) return;
        Vec3 out = Vec3.atLowerCornerOf(hit.getDirection().getNormal()), on = hit.getLocation();
        RandomSource r = level.getRandom();
        if (wall || driven) {
            List<Vec3[]> rays = rays(level, on, out, r, driven ? 1.7F : 1);
            if (CRACKS.size() >= MOST_CRACKS) CRACKS.remove(0);
            if (!rays.isEmpty()) CRACKS.add(new Crack(rays, List.of(), ticks, 0, false, WHITE, on, out, true));
        }
        float size = Mth.clamp(body.getBbWidth(), 0.5F, 1.6F);
        var block = new BlockParticleOption(ParticleTypes.BLOCK, state);
        for (int i = 0; i < (wall ? 16 : 10); i++) {
            Vec3 aside = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).scale(0.35 * size);
            aside = aside.subtract(out.scale(aside.dot(out)));
            level.addParticle(block, on.x + aside.x + out.x * 0.08, on.y + aside.y + out.y * 0.08, on.z + aside.z + out.z * 0.08,
                aside.x * 0.4 + out.x * 0.16, Math.max(0.06, aside.y * 0.3 + out.y * 0.16), aside.z * 0.4 + out.z * 0.16);
        }
        boolean dusty = lightShader != null && !IrisCompat.shaderPackInUse();
        if (driven) WingmanRubble.strike(level, on, hit.getBlockPos(), state, false, ticks, 0, new float[3], dusty, r);   // 0.1.11.431: little blocks fly
        else if (!wall && hit.getDirection() == net.minecraft.core.Direction.UP)
            WingmanRubble.settle(level, on, hit.getBlockPos(), state, size, ticks, dusty, r);
    }

    /** Cracks in a wall that faces {@code out}, as far as it goes. */
    private static List<Vec3[]> rays(Level level, Vec3 on, Vec3 out, RandomSource r, float size) {
        Vec3 u = Math.abs(out.y) > 0.5 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0), v = out.cross(u);
        List<Vec3[]> rays = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            float turn = Mth.TWO_PI * i / 8 + r.nextFloat() * 0.5F, step = (0.17F + 0.26F * r.nextFloat()) * size;
            List<Vec3> ray = new ArrayList<>(List.of(on));
            for (int j = 0; j < 4; j++) {
                float a = turn + (r.nextFloat() - 0.5F) * 0.9F;
                Vec3 next = ray.get(j).add(u.scale(Mth.cos(a) * step)).add(v.scale(Mth.sin(a) * step));
                var hit = level.clip(new ClipContext(next.add(out.scale(0.2)), next.subtract(out.scale(0.05)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
                if (hit.getType() == HitResult.Type.MISS || hit.isInside()) break;
                ray.add(next);
            }
            if (ray.size() > 1) rays.add(ray.toArray(Vec3[]::new));
        }
        return rays;
    }

    /** The top of the ground at most {@code depth} below {@code from}, or null. */
    @Nullable
    public static Vec3 ground(Level level, Vec3 from, double depth) {
        var hit = level.clip(new ClipContext(from, from.add(0, -depth, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? null : hit.getLocation();
    }

    /** The clock of all this light, in ticks. */
    static int now() { return ticks; }

    static void tick() {
        ticks++;
        WingmanBurstFx.tick();
        WingmanRubble.tick(Minecraft.getInstance().level, ticks);
        BLOWS.removeIf(b -> b.clock(ticks) > b.mark() || b.victim.isRemoved() && b.clock(ticks) > 12);
        CRACKS.removeIf(c -> c.clock(ticks) > c.life());
        FLASHES.removeIf(f -> ticks - f.start >= f.life);
    }

    // ---- the target is thrown back

    private static float yaw(Entity e, float partial) {
        return (e instanceof LivingEntity l ? Mth.rotLerp(partial, l.yBodyRotO, l.yBodyRot) : e.getViewYRot(partial)) * Mth.DEG_TO_RAD;
    }

    /** How the last blow holds {@code victim} now: a turn about its feet; null when it stands. */
    @Nullable
    static Quaternionf recoil(Entity victim, float partial) {
        Blow last = null;
        for (Blow b : BLOWS) if (b.victim == victim) last = b;
        if (last == null || !(victim instanceof LivingEntity body) || WingmanImpact.unshaken(body)) return null;
        float t = last.age(ticks + partial), s = t - last.stop;
        if (t < 0 || s > 16) return null;
        float held = s < 0 ? 1 : (float) Math.exp(-s * 0.28F) * Mth.cos(s * 0.62F);
        float strength = 0.36F * Mth.clamp(0.75F / Math.max(0.1F, victim.getBbWidth()), 0.12F, 1) * (last.weight == 1 ? 0.75F : 1) * held;
        if (s < 0) strength += 0.05F * (1 - 0.6F * t / Math.max(1, last.stop)) * ((int) (t * 4) % 2 == 0 ? -1 : 1);
        Vec3 d = last.throwTo;
        float len = (float) d.length();
        return len < 0.01F ? null : new Quaternionf().rotationAxis(strength * len, (float) (d.z / len), 0, (float) (-d.x / len));
    }

    // ---- the light

    /** Writes the light: with the shader every piece in one draw; without it (a shader pack) in plain glowing quads. */
    public static final class Pen {
        private final VertexConsumer vc;
        final boolean plain;
        private final float strength;

        public Pen(VertexConsumer vc, boolean plain, float strength) {
            this.vc = vc;
            this.plain = plain;
            this.strength = strength;
        }

        public static final int LINE = 0, HALO = 1, GLOW = 2, VEIL = 3, DUST = 4, FLAME = 5, ADD = 8;

        private void put(Vec3 p, float[] c, float a, int kind, float u, float v, float along) {
            a = Mth.clamp(a * strength, 0, 1);
            vc.addVertex((float) p.x, (float) p.y, (float) p.z);
            if (plain) vc.setColor(c[0], c[1], c[2], a);
            else vc.setUv(u, v).setColor(c[0], c[1], c[2], a).setUv2(kind, (int) (along * 1000));
        }

        /** A line from {@code a} to {@code b} that shows its width to the eye (at the origin), or lies on a plane with {@code normal}. */
        public void line(int kind, Vec3 a, float wa, float[] ca, float aa, Vec3 b, float wb, float[] cb, float ab, @Nullable Vec3 normal) {
            Vec3 t = b.subtract(a), side = (normal == null ? a : normal).cross(t);
            if (side.lengthSqr() < 1.0E-12) return;
            side = side.normalize();
            if (!plain) {
                put(a.add(side.scale(-wa)), ca, aa, kind, 0, -1, 0);
                put(a.add(side.scale(wa)), ca, aa, kind, 0, 1, 0);
                put(b.add(side.scale(wb)), cb, ab, kind, 0, 1, 0);
                put(b.add(side.scale(-wb)), cb, ab, kind, 0, -1, 0);
                return;
            }
            float soft = (kind & 7) == HALO ? 0.5F : 1;
            for (int s = -1; s <= 1; s += 2) {
                put(a, ca, aa * soft, 0, 0, 0, 0);
                put(a.add(side.scale(s * wa * soft)), ca, 0, 0, 0, 0, 0);
                put(b.add(side.scale(s * wb * soft)), cb, 0, 0, 0, 0, 0);
                put(b, cb, ab * soft, 0, 0, 0, 0);
            }
        }

        /** 0.1.11.461: a band through many places that faces the eye and has no gaps at its bends; {@code w} half its width and {@code a} its strength at each. */
        public void strip(int kind, Vec3[] p, float[] w, float[] c, float[] a) {
            Vec3 side = null;
            for (int i = 0; i < p.length; i++) {
                Vec3 s = p[i].cross(p[Math.min(p.length - 1, i + 1)].subtract(p[Math.max(0, i - 1)]));
                s = s.lengthSqr() < 1.0E-14 ? side == null ? new Vec3(0, 1, 0) : side : s.normalize();
                if (i > 0) {
                    Vec3 b = p[i - 1];
                    if (!plain) {
                        put(b.add(side.scale(-w[i - 1])), c, a[i - 1], kind, 0, -1, 0);
                        put(b.add(side.scale(w[i - 1])), c, a[i - 1], kind, 0, 1, 0);
                        put(p[i].add(s.scale(w[i])), c, a[i], kind, 0, 1, 0);
                        put(p[i].add(s.scale(-w[i])), c, a[i], kind, 0, -1, 0);
                    } else {
                        float soft = (kind & 7) == HALO ? 0.5F : 1;
                        for (int k = -1; k <= 1; k += 2) {
                            put(b, c, a[i - 1] * soft, 0, 0, 0, 0);
                            put(b.add(side.scale(k * w[i - 1] * soft)), c, 0, 0, 0, 0, 0);
                            put(p[i].add(s.scale(k * w[i] * soft)), c, 0, 0, 0, 0, 0);
                            put(p[i], c, a[i] * soft, 0, 0, 0, 0);
                        }
                    }
                }
                side = s;
            }
        }

        /** A round glow facing the eye, or lying on the ground. */
        public void glow(Vec3 at, float radius, float[] c, float a, boolean flat) {
            Vec3 f = flat ? new Vec3(0, 1, 0) : at.normalize(), x = flat ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0).cross(f).normalize(), y = f.cross(x);
            if (plain) {
                for (int i = 0; i < 12; i++) {
                    double p = Math.PI * i / 6, q = Math.PI * (i + 1) / 6;
                    Vec3 e = at.add(x.scale(Math.cos(p) * radius * 0.7)).add(y.scale(Math.sin(p) * radius * 0.7)), g = at.add(x.scale(Math.cos(q) * radius * 0.7)).add(y.scale(Math.sin(q) * radius * 0.7));
                    put(at, c, a * 0.7F, 0, 0, 0, 0);
                    put(e, c, 0, 0, 0, 0, 0);
                    put(g, c, 0, 0, 0, 0, 0);
                    put(at, c, a * 0.7F, 0, 0, 0, 0);
                }
                return;
            }
            for (int i = 0; i < 4; i++) {
                int u = i == 0 || i == 3 ? -1 : 1, v = i < 2 ? -1 : 1;
                put(at.add(x.scale(u * radius)).add(y.scale(v * radius)), c, a, GLOW | ADD, u, v, 0);
            }
        }

        /** A puff of dust facing the eye, {@code low} its colour below; {@code age} 0..1 wears it away, {@code ground} is the height it ends at. */
        void dust(Vec3 at, float radius, float[] c, float[] low, float a, float age, int seed, float ground) {
            Vec3 f = at.normalize(), x = new Vec3(0, 1, 0).cross(f).normalize(), y = f.cross(x);
            int kind = DUST | (int) (Mth.clamp(age, 0, 1) * 127) << 4 | (seed & 15) << 11;
            for (int i = 0; i < 4; i++) {
                int u = i == 0 || i == 3 ? -1 : 1, v = i < 2 ? -1 : 1;
                Vec3 p = at.add(x.scale(u * radius)).add(y.scale(v * radius));
                vc.addVertex((float) p.x, (float) p.y, (float) p.z).setUv(u, v);
                float[] s = v < 0 ? low : c;
                vc.setColor(s[0], s[1], s[2], a).setUv2(kind, (int) ((p.y - ground) * 1000));
            }
        }

        /**
         * 0.1.11.436: a torn tongue of flame from {@code at} along {@code d}, bent by {@code bend} at its end: bright along its spine, open
         * at its edges, {@code tear} 0..1 worn away, {@code seed} for its own shape.
         */
        public void flame(Vec3 at, Vec3 d, float length, float width, float[] rgb, float a, float tear, int seed, Vec3 bend) {
            Vec3 side = at.cross(d);
            if (side.lengthSqr() < 1.0E-10) return;
            side = side.normalize();
            float shape = (seed & 7) * 3.7F;
            Vec3 p = at;
            float w = 0.35F * width;
            float[] c = mix(WHITE, rgb, 0.45F);
            for (int i = 1; i <= 5; i++) {
                float u0 = (i - 1) / 5F, u = i / 5F, w1 = width * (u < 0.3F ? 0.35F + 0.65F * u / 0.3F : 1 - (float) Math.pow((u - 0.3F) / 0.7F, 1.5));
                Vec3 q = at.add(d.scale(length * u)).add(bend.scale(length * u * u));
                float[] c1 = mix(WHITE, rgb, 0.45F + 0.55F * u);
                float s0 = plain ? 0 : Math.min(1.2F, tear + u0 * 0.3F), s1 = plain ? 0 : Math.min(1.2F, tear + u * 0.3F), a0 = plain ? a * (1 - tear) * (1 - u0) : a, a1 = plain ? a * (1 - tear) * (1 - u) : a;
                for (int k = -1; k <= 1; k += 2) {
                    put(p.add(side.scale(k * w)), c, plain ? 0 : a0, FLAME, s0, 1, shape + u0 * length * 2);
                    put(p, c, a0, FLAME, s0, 0, shape + u0 * length * 2);
                    put(q, c1, a1, FLAME, s1, 0, shape + u * length * 2);
                    put(q.add(side.scale(k * w1)), c1, plain ? 0 : a1, FLAME, s1, 1, shape + u * length * 2);
                }
                p = q;
                w = w1;
                c = c1;
            }
        }

        /** A soft dark spot on the ground. */
        void shadow(Vec3 at, float radius, float a) {
            for (int i = 0; i < 4; i++) {
                int u = i == 0 || i == 3 ? -1 : 1, v = i < 2 ? -1 : 1;
                vc.addVertex((float) at.x + u * radius, (float) at.y, (float) at.z + v * radius).setUv(u, v).setColor(0, 0, 0, a).setUv2(GLOW, 0);
            }
        }

        public void veil(Vec3 tip0, Vec3 grip0, float age0, float a0, float len0, Vec3 tip1, Vec3 grip1, float age1, float a1, float len1, float[] c) {
            float g = plain ? 0.35F : 1;
            put(grip0, c, plain ? 0 : a0, VEIL, age0, 0, len0);
            put(tip0, c, a0 * g, VEIL, age0, 1, len0);
            put(tip1, c, a1 * g, VEIL, age1, 1, len1);
            put(grip1, c, plain ? 0 : a1, VEIL, age1, 0, len1);
        }
    }

    static float[] mix(float[] a, float[] b, float u) {
        return new float[]{Mth.lerp(u, a[0], b[0]), Mth.lerp(u, a[1], b[1]), Mth.lerp(u, a[2], b[2])};
    }

    /** Hot metal by its age 0..1: white, then the weapon's colour, then dark. */
    public static float[] heat(float[] rgb, float q) {
        float[] warm = mix(WHITE, rgb, 0.6F);
        if (q < 0.18F) return mix(WHITE, warm, Math.max(0, q) / 0.18F);
        return q < 0.5F ? mix(warm, rgb, (q - 0.18F) / 0.32F) : mix(rgb, new float[]{rgb[0] * 0.25F, rgb[1] * 0.3F, rgb[2] * 0.5F}, Math.min(1, (q - 0.5F) / 0.5F));
    }

    /** The same slower to the end: when the glow is gone the crack stays, nearly black. */
    private static float[] cool(float[] rgb, float q) {
        return q < 0.7F ? heat(rgb, q / 0.7F) : mix(heat(rgb, 1), new float[]{0.03F, 0.05F, 0.07F}, Math.min(1, (q - 0.7F) / 0.3F));
    }

    public static void render(WorldFxEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        boolean wingmen = FcsClientConfig.wingmanFx();
        if (!wingmen && CRACKS.isEmpty() && FLASHES.isEmpty() && !WingmanRubble.any()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false), now = ticks + partial;
        Vec3 cam = event.getCamera().getPosition();
        List<WingmanEntity> near = wingmen ? WingmanFx.near(mc) : List.of();
        for (WingmanEntity w : near) if (w.isAlive()) {
            follow(w, partial);
            WingmanBurstFx.follow(w, partial);
        }
        boolean plain = lightShader == null || IrisCompat.shaderPackInUse();
        var buffers = mc.renderBuffers().bufferSource();
        float strength = FcsClientConfig.flashScale();
        boolean lit = surfaceShader != null && !IrisCompat.shaderPackInUse();
        WingmanRubble.blocks(buffers, mc.level, now, partial, cam, lit, strength);
        if (lit) surfaces(mc, near, now, partial, cam, buffers, strength, event);
        RenderType type = plain ? SiFxBuffers.glowType() : SiRenderTypes.STRIKE_LIGHT;
        Pen pen = new Pen(plain ? SiFxBuffers.glow(buffers) : buffers.getBuffer(type), plain, strength);
        for (Crack c : CRACKS) cracks(pen, c, now, cam);
        WingmanRubble.dust(pen, mc.level, now, partial, cam, strength);
        WingmanBurstFx.draw(pen, near, partial, cam);
        for (WingmanEntity w : near) if (w.isAlive()) edge(pen, w, partial, cam);
        for (Blow b : BLOWS) blow(pen, b, now, partial, cam);
        buffers.endBatch(type);
    }

    /** Keeps the path of the weapon's edge up to this frame: the strike's pose is asked for every {@link #STEP} of a tick since. */
    private static void follow(WingmanEntity w, float partial) {
        Edge e = EDGES.getOrCreate(w, Edge::new);
        float now = w.tickCount + partial, passed = now - e.seen;
        if (passed == 0) return;
        if (!(passed > 0 && passed < 3)) { e.path.clear(); e.action = Integer.MIN_VALUE; passed = 0; e.frame = null; }
        e.seen = now;
        e.clock += passed * (w.anim.stopped(partial) ? SLOW : 1);
        while (!e.path.isEmpty() && e.clock - e.path.peekFirst().clock > TRAIL) e.path.removeFirst();
        WingmanMoves.Move move = w.anim.move(partial);
        if (move == null) { e.frame = null; return; }
        float x = w.anim.sinceAction(partial);
        boolean begun = e.action != w.anim.actionAt();
        if (begun) { e.action = w.anim.actionAt(); e.x = Math.min(0, move.cutFrom()); }
        Vec3 origin = w.getPosition(partial);
        Matrix4f frame = WingmanRenderer.frame(w, partial, origin);
        if (frame == null) return;
        Matrix4f oldFrame = e.frame == null ? frame : e.frame;
        Vec3 oldOrigin = e.frame == null ? origin : e.origin;
        float from = Math.max(e.x, move.cutFrom()), to = Math.min(x, move.cutTo());
        if (to > from) {
            boolean left = w.getMainArm() == HumanoidArm.LEFT;
            Vector3f tip = WingmanMotion.tip(w), grip = new Vector3f(tip).mul(0.3F);
            float[] rgb = Arrays.copyOf(WingmanFx.slashPalette(w), 3);
            int n = Mth.clamp(Mth.ceil((to - from) / STEP), 1, 60);
            for (int i = 1; i <= n; i++) {
                float at = Mth.lerp(i / (float) n, from, to), u = x - e.x < 1.0E-4F ? 1 : (at - e.x) / (x - e.x);
                e.path.addLast(new Point(place(move, at, left, tip, oldFrame, oldOrigin, frame, origin, u), place(move, at, left, grip, oldFrame, oldOrigin, frame, origin, u),
                    e.clock - (1 - u) * passed, rgb, begun && i == 1));
            }
            while (e.path.size() > 240) e.path.removeFirst();
        }
        // the head of a heavy weapon meets the ground at the end of its blow, a slam as it lands, hit or not
        if (e.struck != e.action && (move == WingmanMoves.SLAM_IMPACT || move == WingmanMoves.HEAVY && x >= move.cutTo())) {
            e.struck = e.action;
            strikeGround(w, move, partial);
        }
        e.x = x;
        e.frame = frame;
        e.origin = origin;
    }

    /** The place in the world of a point of the weapon at {@code x} of its strike, the Wingman {@code u} of the way from the last frame to this. */
    private static Vec3 place(WingmanMoves.Move move, float x, boolean left, Vector3f point, Matrix4f from, Vec3 fromAt, Matrix4f to, Vec3 toAt, float u) {
        Vector3f p = WingmanMoves.weapon(move, x, left, point).div(16), a = from.transformPosition(p, new Vector3f()), b = to.transformPosition(p, new Vector3f());
        return fromAt.add(a.x, a.y, a.z).lerp(toAt.add(b.x, b.y, b.z), u);
    }

    private static void edge(Pen pen, WingmanEntity w, float partial, Vec3 cam) {
        Edge e = EDGES.get(w);
        if (e == null) return;
        // the path: a thin veil, a hair of light on its rim, a soft halo
        Point next = null;
        float len = 0;
        for (var it = e.path.descendingIterator(); it.hasNext(); ) {
            Point p = it.next();
            if (next != null && !next.first) {
                Vec3 a = next.tip.subtract(cam), b = p.tip.subtract(cam);
                float more = len + (float) a.distanceTo(b), qa = (e.clock - next.clock) / TRAIL, qb = Math.min(1, (e.clock - p.clock) / TRAIL);
                if (more - len < 0.012F && it.hasNext()) continue;
                if (more > REACH) break;
                float fa = (1 - qa) * (1 - len / REACH), fb = (1 - qb) * (1 - more / REACH);
                Vec3 ga = a.lerp(next.grip.subtract(cam), 0.62 * (1 - 0.35 * qa)), gb = b.lerp(p.grip.subtract(cam), 0.62 * (1 - 0.35 * qb));
                pen.veil(a, ga, qa, 0.85F * (float) Math.pow(1 - qa, 0.8) * (1 - len / REACH), len, b, gb, qb, 0.85F * (float) Math.pow(1 - qb, 0.8) * (1 - more / REACH), more, p.rgb);
                pen.line(Pen.HALO | Pen.ADD, a, 0.15F * fa + 0.02F, p.rgb, 0.42F * fa * fa, b, 0.15F * fb + 0.02F, p.rgb, 0.42F * fb * fb, null);
                pen.line(Pen.LINE, a, 0.026F * (float) Math.pow(fa, 1.4) + 0.002F, heat(p.rgb, qa), Math.min(1, fa * 1.5F),
                    b, 0.026F * (float) Math.pow(fb, 1.4) + 0.002F, heat(p.rgb, qb), Math.min(1, fb * 1.5F), null);
                len = more;
            }
            next = p;
        }
        // the edge itself: it heats up as the strike gathers, and motes run into it
        WingmanMoves.Move move = w.anim.move(partial);
        if (move == null || e.frame == null || move.weight == 1 && w.anim.sinceAction(partial) < move.cutFrom()) return;
        if (move.cutTo() <= move.cutFrom() && move.charge(w.anim.sinceAction(partial)) <= 0) return;   // 0.1.11.434: a kick, a gesture: the blade stays cold
        float x = w.anim.sinceAction(partial), charge = move.charge(x), hot = charge > 0 ? charge : x < move.hit ? 1 : 1 - (x - move.hit) / 5;
        if (move == WingmanMoves.SLAM_FALL) hot = 1;
        if (hot <= 0.02F) return;
        boolean left = w.getMainArm() == HumanoidArm.LEFT;
        Vector3f tip = WingmanMotion.tip(w);
        Vec3 at = e.origin.subtract(cam);
        Vec3 t0 = held(move, x, left, tip, 1, e.frame, at), t1 = held(move, x, left, tip, 0.75F, e.frame, at), t2 = held(move, x, left, tip, 0.45F, e.frame, at);
        float[] rgb = Arrays.copyOf(WingmanFx.slashPalette(w), 3), c = mix(rgb, WHITE, hot);
        float h = hot * hot;
        pen.line(Pen.LINE, t0, 0.014F, c, h, t1, 0.018F, c, h, null);
        pen.line(Pen.LINE, t1, 0.018F, c, h, t2, 0.006F, c, h * 0.4F, null);
        pen.line(Pen.HALO | Pen.ADD, t0, 0.1F, rgb, h * 0.5F, t1, 0.13F, rgb, h * 0.5F, null);
        pen.line(Pen.HALO | Pen.ADD, t1, 0.13F, rgb, h * 0.5F, t2, 0.05F, rgb, h * 0.2F, null);
        float drawn = move.gather(x);
        if (drawn > 0) {
            if (drawn < 1) gather(pen, w, e, drawn, t1, rgb);
            float z = Mth.clamp((drawn - 0.2F) / 0.8F, 0, 1);
            pen.glow(t1.add(t1.normalize().scale(-0.05)), 0.2F + 0.16F * z, rgb, 0.34F * z * z, false);
        } else if (charge > 0.05F && move.weight > 1)
            for (int i = 0; i < 9; i++) {
                RandomSource r = RandomSource.create(i * 7919L + w.getId());
                float u = (charge * 2.2F + r.nextFloat()) % 1, far = 0.35F + 0.4F * r.nextFloat(), k = (float) Math.pow(1 - u, 1.6);
                Vec3 d = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
                pen.line(Pen.LINE, t1.add(d.scale(far * k)), 0.011F, WHITE, u * charge, t1.add(d.scale(far * Math.min(1, k + 0.1F))), 0.002F, rgb, 0, null);
            }
    }

    /** Streaks of light that run into the weapon at {@code to}, each on a bend of its own, faster and faster; {@code drawn} 0..1 of the way. */
    private static void gather(Pen pen, WingmanEntity w, Edge e, float drawn, Vec3 to, float[] rgb) {
        for (int i = 0; i < 26; i++) {
            float u = (drawn - i / 26F * 0.68F) / 0.32F;
            if (u <= 0 || u >= 1) continue;
            RandomSource r = RandomSource.create(i * 7919L + e.action * 31L + w.getId());
            Vec3 way = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize(), bend = way.cross(new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian())).normalize();
            float far = 0.8F + 0.75F * r.nextFloat(), wide = 0.006F + 0.008F * r.nextFloat(), a = Math.min(1, u * 4) * 0.95F;
            Vec3 last = null;
            for (int j = 0; j <= 5; j++) {
                float back = j / 5F, y = Mth.clamp(u - back * (0.1F + 0.3F * u), 0, 1);
                Vec3 p = to.add(way.scale(far * (1 - Math.pow(y, 2.6)))).add(bend.scale(Mth.sin(y * 3.1F) * 0.22F * far * (1 - y)));
                if (last != null) {
                    float b0 = (j - 1) / 5F;
                    pen.line(Pen.HALO | Pen.ADD, last, wide * 5 * (1 - b0), rgb, a * (1 - b0) * 0.35F * u, p, wide * 5 * (1 - back), rgb, a * (1 - back) * 0.35F * u, null);
                    pen.line(Pen.LINE, last, wide * (1 - b0) + 0.001F, mix(WHITE, rgb, b0 * 0.9F), a * (1 - b0), p, wide * (1 - back) + 0.001F, mix(WHITE, rgb, back * 0.9F), a * (1 - back), null);
                }
                last = p;
            }
        }
    }

    private static Vec3 held(WingmanMoves.Move move, float x, boolean left, Vector3f tip, float part, Matrix4f frame, Vec3 at) {
        Vector3f p = frame.transformPosition(WingmanMoves.weapon(move, x, left, new Vector3f(tip).mul(part)).div(16));
        return at.add(p.x, p.y, p.z);
    }

    private static void blow(Pen pen, Blow b, float now, float partial, Vec3 cam) {
        float age = b.clock(now);
        if (age < 0) return;
        Vec3 at = b.at.subtract(cam);
        if (age < 1.6F) pen.glow(at.add(at.normalize().scale(-0.15)), (b.weight == 1 ? 0.24F : 0.42F) * (1 - age * 0.3F), mix(WHITE, b.rgb, age / 1.6F), 0.95F * (1 - age / 1.6F), false);
        float t = age + 1.3F * Math.min(1, b.age(now));   // they are already on their way when the blow is seen
        for (Spark s : b.sparks) {
            float u = t / s.life;
            if (u >= 1) continue;
            Vec3 p = fly(b, s, t).add(at), q = fly(b, s, Math.max(0, t - 0.95F * (1 - u * 0.6F))).add(at);
            pen.line(Pen.LINE, p, (0.008F + 0.011F * s.size) * (1 - u * 0.5F), heat(b.rgb, u), 1 - u * u, q, 0.002F, b.rgb, 0, null);
            if (s.glows) pen.line(Pen.HALO | Pen.ADD, p, 0.06F * (1 - u), b.rgb, 0.5F * (1 - u), q, 0.02F, b.rgb, 0, null);
        }
    }

    /** Where a spark is after {@code t} ticks, from the blow: slowed by the air, falling, bouncing off the ground. */
    private static Vec3 fly(Blow b, Spark s, float t) {
        Vec3 p = s.speed.scale((1 - Math.exp(-0.28 * t)) / 0.28);
        double y = p.y - 0.022 * t * t, floor = b.floor + 0.02;
        return new Vec3(p.x, y < floor ? floor + Math.min(0.5, (floor - y) * 0.38) : y, p.z);
    }

    private static void cracks(Pen pen, Crack c, float now, Vec3 cam) {
        float age = c.clock(now), life = c.life(), size = c.size(), left = 1 - Mth.clamp((age / life - 0.62F) / 0.38F, 0, 1), grown = 1 - (float) Math.pow(1 - Math.min(1, (age + 0.15F) / 0.9F), 3);
        left = left * left * (3 - 2 * left);
        if (left <= 0.01F || age < 0) return;
        float glow = c.cold ? 0 : glowing(age, c.slam);
        float[] dark = {0.02F, 0.03F, 0.04F};
        Vec3 up = c.up, lift = up.scale(0.012).subtract(cam);
        if (glow > 0.01F && up.y > 0.5) pen.glow(c.middle.add(lift), c.slam ? 1.8F : 1.1F, c.rgb, 0.2F * glow, true);
        for (Vec3[] ray : c.rays)
            for (int i = 0; i + 1 < ray.length; i++) {
                float a = i / 4F, b = (i + 1) / 4F;
                if (a >= grown) break;
                Vec3 p = ray[i].add(lift), q = ray[i].lerp(ray[i + 1], Math.min(1, (grown - a) / (b - a))).add(lift);
                // it cools from the ends to the middle
                float w0 = 0.03F * size * (1 - a * 0.85F), w1 = 0.03F * size * (1 - b * 0.85F),
                    qa = Math.min(1, age / (life * (0.8F - 0.5F * a))), qb = Math.min(1, age / (life * (0.8F - 0.5F * b)));
                if (c.cold) qa = qb = 1;
                float ha = 0.42F * (float) Math.pow(1 - qa, 1.6), hb = 0.42F * (float) Math.pow(1 - qb, 1.6);
                if (!pen.plain) pen.line(Pen.LINE, p, w0 * 1.9F, dark, 0.75F * left, q, w1 * 1.9F, dark, 0.75F * left, up);
                Vec3 h = up.scale(0.004);
                pen.line(Pen.LINE, p.add(h), w0, cool(c.rgb, qa), left, q.add(h), w1, cool(c.rgb, qb), left, up);
                if (ha > 0.01F) pen.line(Pen.HALO | Pen.ADD, p.add(h), w0 * 6, c.rgb, ha, q.add(h), w1 * 6, c.rgb, hb, up);
            }
        for (Ember m : c.embers) {
            float u = (age - m.born) / m.life;
            if (u <= 0 || u >= 1) continue;
            Vec3 p = rise(m, u).subtract(cam), q = rise(m, Math.max(0, u - 0.07F)).subtract(cam);
            pen.line(Pen.LINE, p, 0.008F + 0.005F * m.size, heat(c.rgb, u * 0.9F), Math.min(1, u * 8) * (1 - u), q, 0.002F, c.rgb, 0, null);
            pen.line(Pen.HALO | Pen.ADD, p, 0.045F * (1 - u), c.rgb, 0.4F * (1 - u), q, 0.01F, c.rgb, 0, null);
        }
    }

    private static Vec3 rise(Ember m, float u) {
        return m.at.add(Mth.sin(u * 5 + m.sway) * 0.06 * u, 0.02 + u * (0.3 + 0.5 * m.size) * (1 - 0.35 * u), Mth.cos(u * 4 + m.sway * 1.5F) * 0.06 * u);
    }

    // ---- the faces of what stands near

    /** How strong the light of a blow still is. */
    private static float shine(Blow b, float now) {
        float t = b.clock(now), peak = switch (b.weight) { case 1 -> 0.6F; case 2 -> 1.1F; case 3 -> 1.6F; default -> 1.75F; };
        return t < 0 ? 0 : t < 1 ? peak : peak * (float) Math.exp((1 - t) * 0.55F);
    }

    /** Draws the bodies near a fresh blow, and those that carry a mark, once more with its light on them. */
    private static void surfaces(Minecraft mc, List<WingmanEntity> near, float now, float partial, Vec3 cam, MultiBufferSource.BufferSource buffers, float strength, WorldFxEvent event) {
        Set<Entity> lit = new LinkedHashSet<>();
        for (Blow b : BLOWS) {
            if (b.at.distanceToSqr(cam) > 40 * 40) continue;
            lit.add(b.victim);
            if (shine(b, now) > 0.12F) lit.addAll(b.victim.level().getEntitiesOfClass(LivingEntity.class, new AABB(b.at, b.at).inflate(2 + b.weight * 0.5)));
            if (lit.size() > MOST_LIT) break;
        }
        for (Flash f : FLASHES)
            if (lit.size() <= MOST_LIT && f.shine(now) > 0.1F && f.at.distanceToSqr(cam) < 32 * 32) some(lit, mc, new AABB(f.at, f.at).inflate(f.reach));
        for (Crack c : CRACKS)   // the cracks light who stands by them, while they glow
            if (lit.size() <= MOST_LIT && !c.cold && glowing(c.clock(now), c.slam) > 0.2F && c.middle.distanceToSqr(cam) < 24 * 24)
                some(lit, mc, new AABB(c.middle, c.middle).inflate(c.size(), 1.5, c.size()));
        for (WingmanEntity w : near) {
            WingmanMoves.Move move = w.anim.move(partial);
            if ((move != null && move.weight > 1 && move.charge(w.anim.sinceAction(partial)) > 0.2F || WingmanBurstFx.light(w) != null) && w.distanceToSqr(cam) < 24 * 24) lit.add(w);
        }
        for (Entity e : lit) {
            if (e.isRemoved() || e.isInvisible() || e == mc.getCameraEntity() && !event.getCamera().isDetached() || EntitySplits.hides(e) || !event.getFrustum().isVisible(e.getBoundingBox())) continue;
            surface(mc, e, now, partial, cam, buffers, strength);
        }
    }

    /** So many bodies are drawn a second time in one frame, about: a crowd under a turret is not lit to the last one. */
    private static final int MOST_LIT = 12;

    private static void some(Set<Entity> lit, Minecraft mc, AABB box) {
        for (Entity e : mc.level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (lit.size() > MOST_LIT) return;
            lit.add(e);
        }
    }

    /** Sets the shader of the faces to a light at {@code at} (from the camera), without a mark. */
    static void light(Vec3 at, float power, float reach, float[] rgb) {
        surfaceShader.safeGetUniform("LightAt").set((float) at.x, (float) at.y, (float) at.z, power);
        surfaceShader.safeGetUniform("Reach").set(reach);
        surfaceShader.safeGetUniform("Tint").set(rgb[0], rgb[1], rgb[2]);
        surfaceShader.safeGetUniform("Scar").set(0F, 0F, 1F, 1F);
    }

    private static <E extends Entity> void surface(Minecraft mc, E e, float now, float partial, Vec3 cam, MultiBufferSource.BufferSource buffers, float strength) {
        // the strongest light on it
        float best = 0.02F, reach = 1;
        Vec3 from = Vec3.ZERO;
        float[] tint = WHITE;
        Vec3 middle = e.getPosition(partial).add(0, e.getBbHeight() * 0.5, 0);
        Blow mark = null;
        for (Blow b : BLOWS) {
            if (b.victim == e) mark = b;
            float r = 1 + 0.45F * b.weight, k = shine(b, now) * strength / (1 + (float) Math.pow(b.at.distanceTo(middle) / r, 2.4));
            if (k > best) { best = k; reach = r; from = b.at; tint = b.rgb; }
        }
        for (Flash f : FLASHES) {
            float k = f.shine(now) * strength / (1 + (float) Math.pow(f.at.distanceTo(middle) / f.reach, 2.4));
            if (k > best) { best = k; reach = f.reach; from = f.at; tint = f.rgb; }
        }
        for (Crack c : CRACKS) {
            float r = c.slam ? 0.85F : 0.6F, k = 0.5F * glowing(c.clock(now), c.slam) * strength / (1 + (float) Math.pow(c.middle.distanceTo(middle) / r, 2.4));
            if (k > best) { best = k; reach = r; from = c.middle.add(0, 0.12, 0); tint = c.rgb; }
        }
        float power = best <= 0.02F ? 0 : best * (1 + (float) Math.pow(from.distanceTo(middle) / reach, 2.4));
        if (e instanceof WingmanEntity w && WingmanBurstFx.light(w) instanceof WingmanBurstFx.Light l && l.power() * strength > best) {   // its own shot or boost
            best = power = l.power() * strength;
            reach = l.reach();
            tint = l.rgb();
            from = l.at();
        }
        if (e instanceof WingmanEntity w && w.anim.move(partial) != null) {
            WingmanMoves.Move move = w.anim.move(partial);
            float charge = move.charge(w.anim.sinceAction(partial)), k = (move.weight > 2 ? 0.55F : 0.38F) * charge * charge * strength;
            Edge edge = EDGES.get(w);
            if (k > best && edge != null && edge.frame != null) {
                power = k;
                reach = 0.9F;
                tint = Arrays.copyOf(WingmanFx.slashPalette(w), 3);
                from = held(move, w.anim.sinceAction(partial), w.getMainArm() == HumanoidArm.LEFT, WingmanMotion.tip(w), 0.75F, edge.frame, edge.origin);
            }
        }
        float left = 0, age = 0;
        if (mark != null) {
            age = mark.clock(now);
            float s = Mth.clamp((age / mark.mark() - 0.35F) / 0.65F, 0, 1);
            left = 1 - s * s * (3 - 2 * s);
        }
        if (power < 0.02F && left < 0.01F) return;
        ShaderInstance shader = surfaceShader;
        light(from.subtract(cam), power, reach, left > 0 ? mark.rgb : tint);
        if (left > 0) {
            // the mark goes with the body: its turn since, and the throw of the blow
            Quaternionf turn = new Quaternionf().rotationY(mark.yaw - yaw(e, partial)), back = recoil(e, partial);
            if (back != null) turn.premul(back);
            Vec3 base = e.getPosition(partial).subtract(cam);
            Vector3f at = turn.transform(new Vector3f(mark.local)).add((float) base.x, (float) base.y, (float) base.z), out = turn.transform(new Vector3f(mark.out)),
                along = turn.transform(new Vector3f(mark.along));
            shader.safeGetUniform("HitAt").set(at.x, at.y, at.z);
            shader.safeGetUniform("HitOut").set(out.x, out.y, out.z);
            shader.safeGetUniform("HitAlong").set(along.x, along.y, along.z);
            shader.safeGetUniform("Blunt").set(mark.blunt ? 1F : 0F);
        }
        float grown = 1 - (float) Math.pow(1 - Math.min(1, (age + 0.12F) / 0.5F), 3);
        shader.safeGetUniform("Scar").set(grown, left, Math.min(1, age / (mark != null && mark.weight > 1 ? 24 : MARK / 1.5F)), mark == null ? 1 : mark.size);
        Set<RenderType> used = new LinkedHashSet<>();
        Vec3 at = e.getPosition(partial).subtract(cam);
        try {
            var dispatcher = mc.getEntityRenderDispatcher();
            var renderer = dispatcher.getRenderer(e);
            PoseStack pose = new PoseStack();
            Vec3 offset = at.add(renderer.getRenderOffset(e, partial));
            pose.translate(offset.x, offset.y, offset.z);
            renderer.render(e, Mth.lerp(partial, e.yRotO, e.getYRot()), partial, pose, new Faces(buffers, used), dispatcher.getPackedLightCoords(e, partial));
        } catch (RuntimeException | LinkageError t) {
            Singularity_Iteration.LOGGER.debug("Cannot light the model of {}: {}", e.getType(), t.toString());
        } finally {
            for (RenderType type : used) buffers.endBatch(type);
        }
    }

    /** Buffers that take the textured faces of a model and nothing else. */
    private record Faces(MultiBufferSource buffers, Set<RenderType> used) implements MultiBufferSource {
        @Override
        public VertexConsumer getBuffer(RenderType type) {
            if (type.format() == DefaultVertexFormat.NEW_ENTITY && type.mode() == VertexFormat.Mode.QUADS && !type.toString().startsWith("RenderType[eyes:")) {
                ResourceLocation texture = RenderTypeTextures.of(type).orElse(null);
                if (texture != null && !RenderTypeTextures.isGlint(texture)) {
                    RenderType own = SiRenderTypes.STRIKE_SURFACE.apply(texture);
                    used.add(own);
                    return buffers.getBuffer(own);
                }
            }
            return NOTHING;
        }
    }

    private static final VertexConsumer NOTHING = new VertexConsumer() {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    };

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        private Setup() {}

        @SubscribeEvent
        static void shaders(RegisterShadersEvent event) {
            try {
                event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "strike_light"), DefaultVertexFormat.PARTICLE), s -> lightShader = s);
                event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "strike_surface"), DefaultVertexFormat.NEW_ENTITY), s -> surfaceShader = s);
            } catch (IOException | RuntimeException e) {
                Singularity_Iteration.LOGGER.warn("The shaders of the Wingman's strikes did not load; plain light is drawn", e);
            }
        }
    }
}
