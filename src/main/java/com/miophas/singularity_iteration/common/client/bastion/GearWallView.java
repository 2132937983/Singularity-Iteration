// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlockEntity;
import com.miophas.singularity_iteration.common.bastion.block.RackBlock;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.cube.Rack;
import com.miophas.singularity_iteration.common.bastion.view.GearWall;
import com.miophas.singularity_iteration.common.bastion.house.Rouse;
import com.miophas.singularity_iteration.common.bastion.view.Handover;
import com.miophas.singularity_iteration.common.bastion.view.Heed;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.client.armament.Grip;
import com.miophas.singularity_iteration.common.client.handheld.Held;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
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
    private static final double NEAR = 5.5, REACH = 4.5;
    /** Ticks until all three are up; how long a picture waits for the hand, at most. */
    private static final float OPENS = 15, WAITS = 6, STAYS = 12;

    /** Something on its way, and what this client knows of it. */
    static final class Show {
        final GearWallBlockEntity.Job job;
        final Hung what;
        final Handover go;
        /** Where the hand was last: what the units do after that does not hang on it any more. From the foot of the wall. */
        @Nullable private Matrix4f last;
        /** Since when it goes back; NaN: it does not. */
        private float turned = Float.NaN;

        private Show(GearWallBlockEntity wall, GearWallView view, int place, GearWallBlockEntity.Job job, ItemStack what) {
            this.job = job;
            this.what = Hung.of(what);
            go = wall.rack() ? new Handover(job.take(), job.trade(), job.ticks(), view.rest(this.what), this.what.lo(), this.what.hi())
                : new Handover(job.take(), job.trade(), job.ticks(), place, this.what.lo(), this.what.hi());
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

    // ------------------------------------------------------------------ 0.1.11.488: one rack of a row
    /** The racks that share their length with this one, from the left; where in it this one is. */
    List<GearWallBlockEntity> row = List.of();
    int index;
    /** Where its thing lies along the row, and how large it is there: both go to where they belong when something else comes or goes. */
    private float middle = Float.NaN, size = 1, toMiddle, toSize = 1;
    private ItemStack stack = ItemStack.EMPTY;
    private Hung hung;
    /** The world time until which its flaps are drawn after they have shut: the wall is built again meanwhile. */
    private double stays = Double.NEGATIVE_INFINITY;

    /** What lies in it; null: nothing. */
    @Nullable
    Hung lies(GearWallBlockEntity wall) {
        ItemStack s = wall.item(0);
        if (s.isEmpty()) return null;
        if (s != stack) { stack = s; hung = Hung.of(s); }
        return hung;
    }

    Handover.Rest rest(Hung h) { return Rack.rest(Math.max(1, row.size()), Float.isNaN(middle) ? toMiddle : middle, size, h.lo(), h.hi()); }

    /** The first of its row opens for all of them. */
    GearWallView lead() { return row.isEmpty() ? this : of(row.getFirst()); }
    /** How far the flaps of its row are, 0..1. */
    float flaps() { return lead().open; }
    boolean drawn(double now) { return open > 0 || now < stays; }

    private void row(GearWallBlockEntity wall, float dt) {
        float[] lengths = new float[row.size()];
        for (int i = 0; i < lengths.length; i++) { Hung h = of(row.get(i)).lies(row.get(i)); lengths[i] = h == null ? 0 : h.hi().z - h.lo().z; }
        Rack.Lay lay = Rack.lay(lengths);
        Hung own = lies(wall);
        if (own == null) { middle = Float.NaN; return; }
        toMiddle = lay.middles()[index];
        toSize = Rack.size(lay, own.lo(), own.hi());
        float k = 1 - (float) Math.exp(-dt / 3);
        if (Float.isNaN(middle)) { middle = toMiddle; size = toSize; }
        else { middle += (toMiddle - middle) * k; size += (toSize - size) * k; }
    }

    /** From the space in which things lie to one with the foot of the block, or of the wall, at 0 0 0 and the axes of the world. */
    Matrix4f space(GearWallBlockEntity wall, GearWallBlockEntity.Front f) { Matrix4f m = wall(f, false); return wall.rack() ? m.translate(-.5F - index, 0, .5F) : m; }

    private final Heed heed = new Heed();

    /** 0.1.11.489: somebody comes to this row, or looks at it. x y z: its middle; ax az: along it; half: how long it is, without the last half a block at each end; far: from how far. */
    static boolean wanted(Level level, double x, double y, double z, double ax, double az, double half, double far) {
        for (Player p : level.players()) {
            if (p.isSpectator() || Math.abs(p.getEyeY() - .6 - y) > 3) continue;
            double dx = x - p.getX(), dz = z - p.getZ(), on = Mth.clamp(-(dx * ax + dz * az), -half, half);
            Vec3 look = p.getLookAngle();
            if (Heed.counts(dx + ax * on, dz + az * on, look.x, look.z, p.getX() - p.xo, p.getZ() - p.zo, far)) return true;
        }
        return false;
    }

    /** Its owner gave an order, and a thing in this row may be wanted. */
    private boolean called(Level level, long now) {
        if (Rouse.HEARD.idle(now)) return false;
        for (GearWallBlockEntity w : row) { BlockPos p = w.getBlockPos(); if (Rouse.HEARD.rack(p.asLong(), p.getX() + .5, p.getY() + .5, p.getZ() + .5, now)) return true; }
        return false;
    }

    /** Brings it to this moment. */
    void step(GearWallBlockEntity wall, GearWallBlockEntity.Front s, float partial) {
        Level level = wall.getLevel();
        long tick = level.getGameTime();
        double now = tick + (double) partial;
        if (now == asked) return;
        if (wall.rack() && open > 0 && !Ajar.open(wall.getBlockPos())) { open = 0; asked = now; }      // one looked away for so long that its blocks were shut: it opens once more, and is not there twice
        float dt = Double.isNaN(asked) || now < asked || now - asked > 40 ? OPENS : (float) (now - asked);
        asked = now;
        if (tick != looked) {
            looked = tick;
            if (wall.rack()) {
                row = RackBlock.row(level, wall.getBlockPos());
                index = Math.max(0, row.indexOf(wall));
            }
            if (index == 0) {
                double half = Math.max(0, row.size() - 1) / 2., a = Math.toRadians(s.yaw());
                double x = s.mx() + Math.cos(a) * half, y = s.y() + Math.min(1, s.high() / 2), z = s.mz() - Math.sin(a) * half;
                if (!wall.rack()) near = level.getNearestPlayer(x, y, z, NEAR + half, false) != null;
                else near = heed.step(wanted(level, x, y, z, Math.cos(a), -Math.sin(a), half, REACH), 1) || called(level, tick);
            }
        }
        if (wall.rack()) row(wall, dt);
        boolean busy = wall.stirs(tick);
        for (int p = 0; p < wall.places(); p++) {
            GearWallBlockEntity.Job j = wall.job(p);
            Show had = shows[p];
            ItemStack lies = wall.item(p);
            if (j != null && (had == null || !had.job.equals(j)) && tick - j.since() < j.ticks() + Handover.HOME && !lies.isEmpty()) {
                shows[p] = had = new Show(wall, this, p, j, lies.copy());
                if (j.take() && level.getEntity(j.who()) instanceof LivingEntity who) Held.handed(who, lies.getItem());
            } else if (j == null && had != null && had.job.take() && Float.isNaN(had.turned) && !lies.isEmpty()) {      // nobody has taken it
                float t = had.time(tick, partial);
                had.turned = (Math.min(t, had.go.ticks()) + t) / 2;
                if (level.getEntity(had.job.who()) instanceof LivingEntity who) Held.handed(who, null);
            }
            if (had != null && had.over(had.time(tick, partial))) shows[p] = null;
            busy |= shows[p] != null;
        }
        if (wall.rack() && index > 0) { lead().step(row.getFirst(), row.getFirst().front(), partial); return; }
        for (GearWallBlockEntity w : row) busy |= w != wall && (w.stirs(tick) || of(w).shows[0] != null);
        float was = open;
        open = Mth.clamp(open + (near || busy ? dt : -dt) / (wall.rack() ? Rack.TICKS : OPENS), 0, 1);
        if (wall.rack()) {
            if (open > 0 || was > 0) stays = now + STAYS;
            for (GearWallBlockEntity w : row) Ajar.shows(w.getBlockPos(), open > 0);
            if (dt < 5) BaseSound.flaps(level, wall.mouth(0), was, open);
        } else if (dt < 5) BaseSound.shutters(level, new Vec3(s.mx(), s.y(), s.mz()), was, open);      // what one did not see one did not hear either
    }

    /** It was drawn in this picture or just before. */
    boolean seen(Level level) { return Math.abs(level.getGameTime() - asked) < 3; }

    /** How far a place is open, 0..1: from the lowest up, one after the other. */
    float open(int place) { return Curve.span(open * 1.4F, place * .2F, place * .2F + 1); }

    /** The wall in a space that has its foot at 0 0 0 and the axes of the world. stretch: as its blocks are, along a diagonal. */
    static Matrix4f wall(GearWallBlockEntity.Front s, boolean stretch) { return new Matrix4f().rotateY((float) Math.toRadians(s.yaw())).scale(stretch ? s.stretch() : 1, 1, 1); }

    static Matrix4f wall(Stand s, boolean stretch) { return new Matrix4f().rotateY((float) Math.toRadians(s.kind().yaw(s.turn()))).scale(stretch ? s.layout().stretch() : 1, 1, 1); }

    /** What is on its way to or from this place, as it is now, its foot of the wall at {@code foot}; null: nothing. */
    @Nullable
    Handover at(GearWallBlockEntity wall, GearWallBlockEntity.Front s, int place, float partial, Vector3f foot) {
        Level level = wall.getLevel();
        Show show = shows[place];
        if (show == null) return null;
        float t = show.time(level.getGameTime(), partial);
        // it follows the hand as long as it goes there; what leaves a hand leaves from where that was
        boolean follows = show.last == null || show.job.take() && t < show.go.ticks();
        if (follows && level.getEntity(show.job.who()) instanceof LivingEntity e) show.last = hand(e, show, s, partial);
        if (show.last == null) show.last = wall(s, false).translate(0, 1.1F, 1.4F);      // nobody is there any more
        return show.go.at(t, space(wall, s).translateLocal(foot), new Matrix4f(show.last).translateLocal(foot));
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
    private static Matrix4f hand(LivingEntity e, Show show, GearWallBlockEntity.Front s, float partial) {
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
