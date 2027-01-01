// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.handheld;

import com.miophas.singularity_iteration.common.client.armament.Grip;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.advent.hand.Channel;
import com.miophas.singularity_iteration.common.advent.hand.Rig;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.client.armory.EdgeTrail;
import com.miophas.singularity_iteration.common.client.armory.GunFlash;
import com.miophas.singularity_iteration.common.client.armory.WingmanRubble;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx.Pen;
import com.miophas.singularity_iteration.common.client.render.BeamFx;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.item.tools.GunTrigger;
import com.miophas.singularity_iteration.common.item.tools.WeaponChargeFx;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_plasma_air_cannon;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_quantum_sword;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 0.1.11.465: the light of what is in the hands of players, with the pen and by the rule of the Wingmen's fight: each piece is the trace of
 * something that happened, and lies where it happened.
 *
 * <ul>
 *   <li><b>A blade</b> leaves its real path in the air, as bright as its edge is fast; where the server says it hit, it cuts
 *       ({@link #struck}).</li>
 *   <li><b>A gun</b> has torn flames at the end of its barrel as drawn, in its own colour; while it spools, light runs into it. A launcher
 *       also blows out of its back.</li>
 *   <li><b>The air cannon</b> sends rings of pressed air down the same cone in which it hits, as far as it hits.</li>
 *   <li><b>A drill</b> throws sparks from rock and metal.</li>
 * </ul>
 */
public final class HandFx {
    private HandFx() {}

    /** Farther than this from the eye nothing of it is drawn. */
    private static final double FAR = 64;

    private record Shot(LivingEntity by, boolean main, float at, int seed, float power, float[] rgb, boolean spool) { }

    /** A blast of the air cannon: from where, which way, and how far it reaches. */
    private record Blast(Vec3 from, Vec3 way, float at, float reach, int seed) { }

    private static final List<Shot> SHOTS = ClientState.perLevel(new ArrayList<>());
    private static final List<Blast> BLASTS = ClientState.perLevel(new ArrayList<>());

    /** Something that burns in this picture: a rocket's tail ({@code back}: where to, blocks), or the end of a fuse. From the eye. */
    private record Burning(Vec3 at, @Nullable Vec3 back, int seed) { }

    private static final List<Burning> BURNING = ClientState.perLevel(new ArrayList<>());

    /** What one body's blade and tool leave, from picture to picture. */
    private static final class Trace {
        final EdgeTrail trail = new EdgeTrail();
        float seen = Float.NaN;
        boolean own;
        /** The blow whose victims are counted, and how many it has. */
        int blow = -1, victims;
        /** Since when a tool has been in the block, and until when. */
        float bites = Float.NaN, bitten = Float.NaN;
    }

    private static final EntityState<Trace> TRACES = EntityState.perLife();
    private static int seeds;

    public static boolean any() {
        if (!SHOTS.isEmpty() || !BLASTS.isEmpty() || !BURNING.isEmpty()) return true;
        var level = Minecraft.getInstance().level;
        if (level != null) for (Player p : level.players()) {
            Trace t = TRACES.get(p);
            if (t != null && (!t.trail.empty() || t.bitten == t.bitten)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------------- what happens
    /** A gun of {@code shooter} told of a shot, or that it spools. */
    public static void shot(LivingEntity shooter, boolean main, float power, int colour, boolean spool) {
        float now = WingmanStrikeFx.time();
        SHOTS.removeIf(s -> s.by == shooter && (s.spool || now - s.at > 12));
        if (SHOTS.size() >= 48) SHOTS.remove(0);
        float[] rgb = GunFlash.flame(colour);
        SHOTS.add(new Shot(shooter, main, now, ++seeds, power, rgb, spool));
        if (spool || !FcsClientConfig.muzzleFlash()) return;
        Vec3 end = BeamFx.muzzle(shooter, main, 1);
        WingmanStrikeFx.flash(end, 0.5F + 0.7F * power, 0.6F + 0.5F * power, GunFlash.bright(rgb, 0.7F), 4);
    }

    /** The air cannon of {@code shooter} went off, {@code charge} 0..1 full. */
    public static void blast(LivingEntity shooter, float charge) {
        Vec3 way = shooter.getViewVector(1), from = shooter.getEyePosition();
        if (BLASTS.size() >= 12) BLASTS.remove(0);
        BLASTS.add(new Blast(from, way, WingmanStrikeFx.time(), charge * mio_icif_plasma_air_cannon.MAX_CHARGE, ++seeds));
        Vec3 ground = WingmanStrikeFx.ground(shooter.level(), shooter.position().add(0, 0.5, 0), 2.5), flat = way.multiply(1, 0, 1);
        if (ground != null && flat.lengthSqr() > 0.05) WingmanRubble.gust(shooter.level(), ground.add(flat.normalize().scale(1.5)), flat.normalize(), 0.3F + 0.7F * charge, HandLight.AIR, shooter.level().getRandom());
    }

    private static boolean lit(ItemStack stack, float[] ch) {
        return ch[Channel.ENERGY.ordinal()] > 0 && (!(stack.getItem() instanceof mio_icif_nanosaber) || ch[Channel.OPEN.ordinal()] > 0.9F);
    }

    /** The colour of its edge, as the lamps on it have it. */
    private static float[] edge(ItemStack stack) {
        return stack.getItem() instanceof mio_icif_nanosaber ? new float[]{0.2F, 1, 0.5F} : mio_icif_quantum_sword.isHyperState(stack) ? new float[]{1, 0.3F, 0.24F} : new float[]{0.3F, 0.72F, 1};
    }

    /**
     * The client is told that {@code victim} was hurt: by the blade of a player? Then the cut is shown there, when the edge is there. The
     * blade of the one who strikes is held up in it for a moment ({@code Motion.struck}).
     */
    public static void struck(LivingEntity victim, DamageSource source) {
        if (!source.is(DamageTypes.PLAYER_ATTACK) || !(source.getDirectEntity() instanceof Player by)) return;
        ItemStack stack = by.getMainHandItem();
        Rig rig = Handhelds.rig(stack);
        Held held = Held.last(by, InteractionHand.MAIN_HAND);
        if (rig == null || held == null || !rig.hold.strikes || !rig.sockets.containsKey("blade1") || !lit(stack, held.channels())) return;
        Minecraft mc = Minecraft.getInstance();
        float wait = Math.min(3, held.motion().struck(rig.motor, by != mc.player) * 20);
        boolean eyes = by == mc.player && mc.options.getCameraType().isFirstPerson();
        float meets = Grip.strikes(by, eyes);                                        // 0.1.12: this body strikes in its own time
        if (meets >= 0) wait = Math.min(6, meets * 20);
        if (victim == mc.player && mc.options.getCameraType().isFirstPerson()) return;
        Trace t = TRACES.getOrCreate(by, Trace::new);
        if (t.blow != held.motion().blows()) { t.blow = held.motion().blows(); t.victims = 0; }
        boolean first = t.victims++ == 0;
        Vec3 eye = by.getEyePosition(), way = by.getViewVector(1), up = new Vec3(0, 1, 0), right = way.cross(up);
        right = right.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : right.normalize();
        AABB box = victim.getBoundingBox();
        Vec3 aim = eye.add(way.scale(eye.distanceTo(box.getCenter())));
        Vec3 at = box.clip(eye, eye.add(way.scale(6))).orElse(new Vec3(Mth.clamp(aim.x, box.minX, box.maxX), Mth.clamp(aim.y, box.minY + 0.2 * box.getYsize(), box.maxY), Mth.clamp(aim.z, box.minZ, box.maxZ)));
        Vec3 flat = by.position().subtract(victim.position()).multiply(1, 0, 1), out = flat.lengthSqr() < 1.0E-4 ? way.scale(-1).multiply(1, 0, 1).normalize() : flat.normalize();
        // from its own side to the other, or back
        double side = (by.getMainArm() == HumanoidArm.RIGHT ? -1 : 1) * ((meets >= 0 ? Grip.backhand(by, eyes) : held.motion().backhand()) ? -1 : 1);
        Vec3 fly = right.scale(side).add(0, -0.45, 0);
        WingmanStrikeFx.cut(victim, at, out, fly, edge(stack), first ? 2 : 1, wait);
    }

    /** A sweep of the game would be drawn over the path of a blade that has one of its own. */
    public static boolean sweeps(double x, double y, double z) {
        var level = Minecraft.getInstance().level;
        if (level == null) return false;
        for (Player p : level.players()) {
            double turn = Math.toRadians(p.getYRot());      // the game puts it one block before the one who strikes
            if (p.distanceToSqr(x + Math.sin(turn), p.getY(), z - Math.cos(turn)) > 1 || Math.abs(y - p.getY()) > 3) continue;
            ItemStack stack = p.getMainHandItem();
            Rig rig = Handhelds.rig(stack);
            Held held = rig == null || !rig.hold.strikes || !rig.sockets.containsKey("blade1") ? null : Held.last(p, InteractionHand.MAIN_HAND);
            if (held != null && lit(stack, held.channels())) return true;
        }
        return false;
    }

    /** A rocket has just been drawn with {@code pose}, its nose at -z. */
    public static void tail(PoseStack.Pose pose, int seed) { burns(pose, 0, 0, 5.4F, true, seed); }

    /** A fuse has been drawn that burns at {@code p} of the model. */
    public static void fuse(PoseStack.Pose pose, float[] p, int seed) { burns(pose, p[0], p[1], p[2], false, seed); }

    private static void burns(PoseStack.Pose pose, float x, float y, float z, boolean flame, int seed) {
        if (!Points.inWorld() || BURNING.size() >= 48) return;
        float s = 0.8F / 16;
        Vector3f at = pose.pose().transformPosition(x * s, y * s, z * s, new Vector3f()), back = flame ? pose.pose().transformDirection(0, 0, 1, new Vector3f()) : null;
        BURNING.add(new Burning(new Vec3(at), back == null ? null : new Vec3(back), seed));
    }

    // ------------------------------------------------------------------------------------------------- from picture to picture
    /** What {@code body} holds has just been drawn in the world, or before its own eye. */
    static void drawn(LivingEntity body, Held held, Rig rig, ItemStack stack, boolean own) {
        if (!(body instanceof Player) || !(rig.hold.strikes || rig.sockets.containsKey("bit"))) return;
        Trace t = TRACES.getOrCreate(body, Trace::new);
        float now = WingmanStrikeFx.time(), dt = now - t.seen;
        if (dt == 0) return;
        if (!rig.hold.strikes) {
            t.seen = now;
            boolean in = held.grinds();
            if (in && !(now - t.bitten < 2)) t.bites = now;
            if (in) t.bitten = now;
            return;
        }
        if (Arms.thing(stack) != null) { t.trail.clear(); t.seen = now; return; }      // 0.1.12: its edge leaves its own light
        if (!(dt > 0 && dt < 3) || own != t.own) { t.trail.clear(); dt = 0; }
        t.seen = now;
        t.own = own;
        t.trail.age(dt);
        Vec3 tip = held.end.get(body), root = held.root.get(body);
        if (tip == null || root == null || !held.motion().cuts(rig.motor) || !rig.sockets.containsKey("blade1") || !lit(stack, held.channels())) { t.trail.rests(); return; }
        // the path is kept from the body that swings, so that it goes with it: who flies does not drag a banner
        Vec3 from = origin(body, own);
        t.trail.sweep(tip.subtract(from), root.subtract(from), edge(stack));
    }

    private static Vec3 origin(LivingEntity body, boolean own) {
        Minecraft mc = Minecraft.getInstance();
        return own ? mc.gameRenderer.getMainCamera().getPosition() : body.getPosition(mc.getTimer().getGameTimeDeltaPartialTick(false));
    }

    // ------------------------------------------------------------------------------------------------- drawing
    public static void draw(Pen pen, float now, float partial, Vec3 cam) {
        Minecraft mc = Minecraft.getInstance();
        boolean first = mc.options.getCameraType().isFirstPerson();
        for (AbstractClientPlayer p : mc.level.players()) {
            Trace t = TRACES.get(p);
            if (t == null) continue;
            if (now - t.seen > 3) { t.trail.clear(); t.bites = t.bitten = Float.NaN; continue; }
            boolean own = p == mc.player && first;
            if (own == t.own) t.trail.draw(pen, origin(p, own).subtract(cam), own ? 0.8F : 1, own ? 0.5F : 0.8F);
            if (now - t.bitten > 6) t.bites = t.bitten = Float.NaN;
            Vec3 bit = t.bitten == t.bitten ? Points.of(p, InteractionHand.MAIN_HAND) : null;
            if (bit != null && bit.distanceToSqr(cam) < 24 * 24) HandLight.grind(pen, bit.subtract(cam), p.getViewVector(partial), t.bites, t.bitten, p.getId(), now, own ? 0.4F : 0.8F);
        }
        SHOTS.removeIf(s -> now - s.at > (s.spool ? GunTrigger.SPOOL_TICKS + 1 : 24) || s.by.isRemoved());
        for (Shot s : SHOTS) {
            boolean own = s.by == mc.player && first;
            InteractionHand hand = s.main ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            Vec3 at = BeamFx.muzzle(s.by, s.main, partial);
            if (at.distanceToSqr(cam) > FAR * FAR) continue;
            float age = now - s.at, z = own ? 0.34F : 0.8F;
            if (s.spool) {
                float drawn = age / GunTrigger.SPOOL_TICKS;
                if (drawn < 1) pen.gather(s.seed, drawn, at.subtract(cam), s.rgb, own ? 0.3F : 0.55F);
                continue;
            }
            if (!FcsClientConfig.muzzleFlash()) continue;
            // the barrel points at what is looked at
            Vec3 way = s.by.getEyePosition(partial).add(s.by.getViewVector(partial).scale(32)).subtract(at).normalize();
            if (age < 12) GunFlash.shot(pen, s.seed, s.power, s.rgb, age, at.subtract(cam), way, z, at.distanceToSqr(cam) < 40 * 40);
            Vec3 back = own ? null : Points.root(s.by, hand);
            if (back != null) HandLight.exhaust(pen, s.seed, s.rgb, age, back.subtract(cam), way.scale(-1));
        }
        for (Burning b : BURNING) HandLight.burning(pen, b.at, b.back, b.seed, now);
        BURNING.clear();
        BLASTS.removeIf(b -> now - b.at > 12);
        for (Blast b : BLASTS) HandLight.blast(pen, b.from.subtract(cam), b.way, b.reach, b.seed, now - b.at);
    }
}
