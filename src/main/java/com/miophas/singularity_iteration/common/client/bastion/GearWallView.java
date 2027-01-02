// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlockEntity;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.view.GearWall;
import com.miophas.singularity_iteration.common.bastion.view.Handover;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.client.armament.Grip;
import com.miophas.singularity_iteration.common.client.handheld.Held;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): what a client sees at one gear wall: how far its shutters are up, and what is on its way ({@link Handover}). The server says only that something has begun;
 * where things are in between is worked out here. A thing that did not get there goes back the way it came.
 */
public final class GearWallView {
    static final Map<GearWallBlockEntity, GearWallView> ALL = ClientState.perReload(ClientState.perLevel(new WeakHashMap<>()));
    /** Somebody this near to the front opens the shutters; blocks. */
    private static final double NEAR = 5.5;
    /** Ticks until all three are up; how long a picture waits for the hand, at most. */
    private static final float OPENS = 15, WAITS = 6;

    /** Something on its way, and what this client knows of it. */
    static final class Show {
        final GearWallBlockEntity.Job job;
        final Hung what;
        final Handover go;
        /** Where the hand was last: what the units do after that does not hang on it any more. From the foot of the wall. */
        @Nullable private Matrix4f last;
        /** Since when it goes back; NaN: it does not. */
        private float turned = Float.NaN;

        private Show(int place, GearWallBlockEntity.Job job, ItemStack what) {
            this.job = job;
            this.what = Hung.of(what);
            go = new Handover(job.take(), job.trade(), job.ticks(), place, this.what.lo(), this.what.hi());
        }

        /** Ticks since it began; of what goes back, falling. */
        float time(long tick, float partial) {
            float t = tick - job.since() + partial;
            return Math.max(0, Float.isNaN(turned) ? t : 2 * turned - t);
        }

        /** The hand has it and the units are at home, or it is back in its place. */
        private boolean over(float t) { return Float.isNaN(turned) ? go.over(t) : t <= 0; }
    }

    final Show[] shows = new Show[GearWall.PLACES];
    private float open;
    private double asked = Double.NaN;
    private boolean near;
    private long looked = Long.MIN_VALUE;

    static GearWallView of(GearWallBlockEntity wall) { return ALL.computeIfAbsent(wall, w -> new GearWallView()); }

    /** Brings it to this moment. */
    void step(GearWallBlockEntity wall, Stand s, float partial) {
        Level level = wall.getLevel();
        long tick = level.getGameTime();
        double now = tick + (double) partial;
        if (now == asked) return;
        float dt = Double.isNaN(asked) || now < asked || now - asked > 40 ? OPENS : (float) (now - asked);
        asked = now;
        if (tick != looked) {
            looked = tick;
            near = level.getNearestPlayer(s.mx(), s.y() + 1, s.mz(), NEAR, false) != null;
        }
        boolean busy = wall.stirs(tick);
        for (int p = 0; p < shows.length; p++) {
            GearWallBlockEntity.Job j = wall.job(p);
            Show had = shows[p];
            ItemStack lies = wall.item(p);
            if (j != null && (had == null || !had.job.equals(j)) && tick - j.since() < j.ticks() + Handover.HOME && !lies.isEmpty()) {
                shows[p] = had = new Show(p, j, lies.copy());
                if (j.take() && level.getEntity(j.who()) instanceof LivingEntity who) Held.handed(who, lies.getItem());
            } else if (j == null && had != null && had.job.take() && Float.isNaN(had.turned) && !lies.isEmpty()) {      // nobody has taken it
                float t = had.time(tick, partial);
                had.turned = (Math.min(t, had.go.ticks()) + t) / 2;
                if (level.getEntity(had.job.who()) instanceof LivingEntity who) Held.handed(who, null);
            }
            if (had != null && had.over(had.time(tick, partial))) shows[p] = null;
            busy |= shows[p] != null;
        }
        float was = open;
        open = Mth.clamp(open + (near || busy ? dt : -dt) / OPENS, 0, 1);
        if (dt < 5) BaseSound.shutters(level, s, was, open);      // what one did not see one did not hear either
    }

    /** It was drawn in this picture or just before. */
    boolean seen(Level level) { return Math.abs(level.getGameTime() - asked) < 3; }

    /** How far a place is open, 0..1: from the lowest up, one after the other. */
    float open(int place) { return Curve.span(open * 1.4F, place * .2F, place * .2F + 1); }

    /** The wall in a space that has its foot at 0 0 0 and the axes of the world. stretch: as its blocks are, along a diagonal. */
    static Matrix4f wall(Stand s, boolean stretch) { return new Matrix4f().rotateY((float) Math.toRadians(s.kind().yaw(s.turn()))).scale(stretch ? s.layout().stretch() : 1, 1, 1); }

    /** What is on its way to or from this place, as it is now, its foot of the wall at {@code foot}; null: nothing. */
    @Nullable
    Handover at(Level level, Stand s, int place, float partial, Vector3f foot) {
        Show show = shows[place];
        if (show == null) return null;
        float t = show.time(level.getGameTime(), partial);
        // it follows the hand as long as it goes there; what leaves a hand leaves from where that was
        boolean follows = show.last == null || show.job.take() && t < show.go.ticks();
        if (follows && level.getEntity(show.job.who()) instanceof LivingEntity e) show.last = hand(e, show, s, partial);
        if (show.last == null) show.last = wall(s, false).translate(0, 1.1F, 1.4F);      // nobody is there any more
        return show.go.at(t, wall(s, false).translateLocal(foot), new Matrix4f(show.last).translateLocal(foot));
    }

    /** Somebody has to draw it. Before the own eye it stays in the picture until the hand is drawn with it. */
    boolean carried(GearWallBlockEntity wall, int place, float partial) {
        Show s = shows[place];
        if (s.go.carried || !s.job.take()) return true;
        if (wall.job(place) != null) return true;
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && s.job.who() == mc.player.getId() && mc.options.getCameraType().isFirstPerson() && s.time(wall.getLevel().getGameTime(), partial) < s.go.ticks() + WAITS
            && mc.player.getMainHandItem().is(s.what.stack().getItem()) && !GearHand.holds(s.what.stack());
    }

    /** Where {@code e} holds the thing in its main hand, counted from the foot of the wall. */
    private static Matrix4f hand(LivingEntity e, Show show, Stand s, float partial) {
        Minecraft mc = Minecraft.getInstance();
        boolean left = e.getMainArm() == HumanoidArm.LEFT;
        int side = left ? -1 : 1;
        if (e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
            Camera c = mc.gameRenderer.getMainCamera();
            Vec3 eye = c.getPosition();
            float wide = 1 / RenderSystem.getProjectionMatrix().m11() / .70021F;      // what is in the hand has a field of view of its own, 70 degrees
            Matrix4f at = new Matrix4f().translate((float) (eye.x - s.mx()), (float) (eye.y - s.y()), (float) (eye.z - s.mz())).rotate(c.rotation()).scale(wide, wide, 1);
            return straight(at.mul(before(e, show, left, side, partial)));
        }
        Vec3 at = e.getPosition(partial);
        float yaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot), size = e.getScale();
        return new Matrix4f().translate((float) (at.x - s.mx()), (float) (at.y - s.y()), (float) (at.z - s.mz())).rotateY((float) Math.PI - yaw * Mth.DEG_TO_RAD)
            .translate(side * .32F * size, (e.isCrouching() ? .88F : 1.05F) * size, -.48F * size);
    }

    /** In the space of the eye, as the hand will be drawn with it. */
    private static Matrix4f before(LivingEntity e, Show show, boolean left, int side, float partial) {
        if (!show.what.ours()) return show.what.held(left);
        Arms.Thing thing = Arms.thing(show.what.stack());
        // the body that is seen from within gets used to it while it comes; with another thing of ours in the hand it has to do with that
        if (!left && show.job.take() && thing != null && e instanceof AbstractClientPlayer p && Arms.thing(p.getMainHandItem()) == null) return Grip.awaits(p, thing, show.what.stack(), partial);
        return new Matrix4f().translate(side * .33F, -.34F, -.62F);
    }

    /** The same place without what the field of view does to its shape. */
    private static Matrix4f straight(Matrix4f m) {
        Vector3f p = m.getTranslation(new Vector3f()), n = m.getScale(new Vector3f());
        return new Matrix4f().translationRotateScale(p, m.getNormalizedRotation(new org.joml.Quaternionf()), (float) Math.cbrt(n.x * n.y * n.z));
    }

    // ------------------------------------------------------------------ for the body
    /** How much the arm of {@code p} goes to meet what it is handed or still follows what it gave, 0..1. */
    public static float reach(Player p, float partial) {
        if (ALL.isEmpty() || !p.getMainHandItem().isEmpty()) return 0;
        float r = 0;
        for (Map.Entry<GearWallBlockEntity, GearWallView> e : ALL.entrySet()) {
            GearWallView v = e.getValue();
            if (e.getKey().getLevel() != p.level() || !v.seen(p.level())) continue;
            for (Show s : v.shows) if (s != null && s.job.who() == p.getId() && s.time(p.level().getGameTime(), partial) < s.go.ticks() + WAITS) r = Math.max(r, s.go.reach);
        }
        return r;
    }
}
