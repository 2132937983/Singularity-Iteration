// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.lattice;

import com.miophas.singularity_iteration.common.armory.ArmorShowcaseBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.armory.Bay;
import com.miophas.singularity_iteration.common.armory.BerthWay;
import com.miophas.singularity_iteration.common.bastion.block.GateBlockEntity;
import com.miophas.singularity_iteration.common.bastion.block.LiftEntity;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.build.Way;
import com.miophas.singularity_iteration.common.bastion.sight.Mark;
import com.miophas.singularity_iteration.common.bastion.view.AheadInk;
import com.miophas.singularity_iteration.common.bastion.view.Drum;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.bastion.view.Leaves;
import com.miophas.singularity_iteration.common.client.lattice.SightTags.Tag;
import com.miophas.singularity_iteration.common.lattice.view.Onward;
import com.miophas.singularity_iteration.common.util.Quantity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * 0.1.11.484: where what moves in a base will be. Gates, lifts, drums and pieces of a suit go by a plan that follows from the time alone, and the client has it already, because it draws them
 * by it; so the lattice only draws the end of the same plan, with no word to the server. The way of a Wingman is in his mark. Nothing here is a guess: what has no plan has no line.
 *
 * <p>A dashed line is where something will be, a full one where it is. What one looks at also shows the room that it needs.
 */
final class MotionLayer {
    private static final double FAR = 48, WIDE = 96;
    private static final String K = "lattice.mio_icif.ahead.";
    /** Strokes of a curve ahead of a piece. */
    private static final int CURVE = 14;

    /** How much of it is out at a place in the world: the front of the lattice has to have passed. */
    interface Shown { float at(Vec3 p); }

    private List<LiftEntity> lifts = List.of();
    private List<ArmoryPieceEntity> pieces = List.of();

    void clear() {
        lifts = List.of();
        pieces = List.of();
    }

    /** A few times a second: which decks and which pieces are under way. A deck behind a wall is not told of; a piece only to him who wears the suit, or whose Wingman does. */
    void look(Minecraft mc, @Nullable List<Mark> marks) {
        AABB round = mc.player.getBoundingBox();
        lifts = mc.level.getEntitiesOfClass(LiftEntity.class, round.inflate(FAR), l -> l.getBoundingBox().inflate(.5, 3, .5).intersects(round) || SightMachines.sees(mc, BlockPos.containing(l.getX(), l.getY() + .5, l.getZ())));
        pieces = mc.level.getEntitiesOfClass(ArmoryPieceEntity.class, round.inflate(WIDE), p -> {
            Entity who = p.target();
            if (who == mc.player) return true;
            if (who != null && marks != null) for (Mark m : marks) if (m.kind() == Mark.Kind.WINGMAN && m.index() == who.getId()) return true;
            return false;
        });
    }

    private static Vector3f from(Ink ink, double x, double y, double z) { return new Vector3f((float) (x - ink.ox), (float) (y - ink.oy), (float) (z - ink.oz)); }
    private static Vector3f from(Ink ink, Vec3 p) { return from(ink, p.x, p.y, p.z); }
    private static Component in(String what, double ticks) { return Component.translatable(K + what, Quantity.ticks(ticks)); }

    /** quiet: in a fight only what comes to him, and no words. */
    void draw(Minecraft mc, Ink ink, List<Tag> words, @Nullable List<Mark> marks, @Nullable Mark looked, float open, float partial, boolean quiet, Shown shown) {
        long now = mc.level.getGameTime();
        pieces(ink, quiet ? null : words, partial, shown);
        if (quiet) return;
        for (LiftEntity l : lifts) if (!l.isRemoved()) lift(ink, words, l, partial, shown);
        if (marks == null) return;
        Tag roof = null;
        double nearest = Double.MAX_VALUE;
        for (Mark m : marks) {
            BlockEntity be = m.kind() == Mark.Kind.WINGMAN || !mc.level.isLoaded(m.at()) ? null : mc.level.getBlockEntity(m.at());
            boolean on = m.is(looked);
            if (be instanceof GateBlockEntity g) {
                Stand s = g.stand();
                Leaves l = s == null ? null : Leaves.of(s.kind().name());
                Way w = s == null ? null : Way.of(s);
                if (l == null || w == null) continue;
                Vec3 mid = new Vec3(s.mx(), s.y() + (w.lo()[1] + w.hi()[1]) / 2, s.mz());
                float k = shown.at(mid), left = g.left(l, now, partial);
                if (k > 0 && left > 0) {
                    AheadInk.leaves(ink, s, l, w, g.at(l, now, partial), g.opens(), k);
                    Tag t = Tag.small("leaves " + m.at().asLong(), mid, 3, m.name(), in(g.opens() ? "opens" : "shuts", left), Ink.WHITE, k);
                    double away = mid.distanceToSqr(mc.player.position());
                    if (!l.roof()) words.add(t);
                    else if (away < nearest) { nearest = away; roof = t; }      // the strips of a roof are one roof
                }
                if (on && k > 0 && open > 0) passage(mc, ink, s, l, w, k * open);
            } else if (be instanceof ArmorShowcaseBlockEntity stand && m.kind() != Mark.Kind.GEAR) {
                Bay bay = stand.bay();
                if (bay == null) continue;
                float k = shown.at(bay.feet());
                if (k <= 0) continue;
                if (stand.isDrum() && m.index() == stand.linkedSuit() && stand.drumLeft(now, partial) > 0) drum(ink, words, stand, bay, m, now, partial, k);
                if (on && open > 0) room(ink, stand, bay, k * open);
            }
        }
        if (roof != null) words.add(roof);
    }

    // ------------------------------------------------------------------ a way through that opens
    /** Under a roof the room goes down to what stands there; over nothing there is none to show. */
    private static void passage(Minecraft mc, Ink ink, Stand s, Leaves l, Way w, float k) {
        float floor = 0;
        if (l.roof()) {
            Vec3 a = new Vec3(s.mx(), s.y() + w.lo()[1] - .1, s.mz());
            var hit = mc.level.clip(new ClipContext(a, a.add(0, -64, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() == HitResult.Type.MISS) return;
            floor = (float) (hit.getLocation().y - s.y());
        }
        AheadInk.passage(ink, s, l.roof(), w, floor, k);
    }

    // ------------------------------------------------------------------ a deck, a drum, a bay
    private static void lift(Ink ink, List<Tag> words, LiftEntity l, float partial, Shown shown) {
        double left = l.way().left(l.age() + partial);
        if (left <= 0) return;
        AABB is = l.getBoundingBox();
        Vec3 end = new Vec3(l.getX(), l.way().to(), l.getZ());
        float k = shown.at(l.position());
        if (k <= 0) return;
        AheadInk.deck(ink, from(ink, is.minX, is.minY, is.minZ), from(ink, is.maxX, is.maxY, is.maxZ), (float) (l.way().to() - is.maxY), k);
        words.add(Tag.small("lift " + l.getId(), end, 3, Component.translatable(K + "deck"), in("arrives", left), Ink.WHITE, k));
    }

    /** The suit that was called to the front runs round the axis of the drum. */
    private static void drum(Ink ink, List<Tag> words, ArmorShowcaseBlockEntity stand, Bay bay, Mark m, long now, float partial, float k) {
        double turn = Drum.yaw(m.index(), stand.drumAt(now, partial));
        AheadInk.drum(ink, from(ink, bay.feet()), bay.yaw(), (float) (turn - 360 * Math.rint(turn / 360)), k);
        words.add(Tag.small("drum " + m.at().asLong(), bay.feet().add(0, 2.2, 0), 3, m.name(), in("front", stand.drumLeft(now, partial)), Ink.WHITE, k));
    }

    /** Where one has to stand to be dressed; for a bay on a wall the way in that a Wingman takes. */
    private static void room(Ink ink, ArmorShowcaseBlockEntity stand, Bay bay, float k) {
        if (!stand.isDock()) {
            AheadInk.room(ink, from(ink, bay.feet().x, Math.floor(bay.feet().y) + .04, bay.feet().z), bay.yaw(), (float) Bay.REACH, k);
            return;
        }
        Vector3f[] p = new Vector3f[13];
        double first = BerthWay.unlock(false), last = BerthWay.ticks(false);
        for (int i = 0; i < p.length; i++) p[i] = from(ink, bay.at(BerthWay.out(first + (last - first) * i / (p.length - 1), false)).add(0, .06, 0));
        AheadInk.route(ink, p, k);
    }

    // ------------------------------------------------------------------ what flies
    /** The way home of a Wingman, with points that run ahead of him, and the place where he will stand. True: it was drawn. */
    static boolean home(Minecraft mc, Ink ink, Mark m, SightFrame is, float k, double clock, boolean on) {
        if (m.way().isEmpty()) return false;
        List<Vector3f> corners = new ArrayList<>();
        for (Vec3 p : m.way()) corners.add(from(ink, p).add(0, .9F, 0));      // not along the soles of his feet
        AheadInk.course(ink, Onward.rest(from(ink, is.middle()), corners), clock, on, k);
        Bay bay = m.home() != null && mc.level.isLoaded(m.home()) && mc.level.getBlockEntity(m.home()) instanceof ArmorShowcaseBlockEntity s ? s.bay() : null;
        AheadInk.person(ink, from(ink, bay != null ? bay.feet() : m.way().get(m.way().size() - 1)), bay != null ? bay.yaw() : 0, k);
        return true;
    }

    /** Pieces of a suit, each with the rest of its curve. One word for all that go to, or come from, the same wearer. */
    private void pieces(Ink ink, @Nullable List<Tag> words, float partial, Shown shown) {
        Map<Integer, double[]> last = new HashMap<>();      // ticks, how many, and where the last of them is
        for (ArmoryPieceEntity p : pieces) {
            float left = p.duration() - p.age(partial);
            if (p.isRemoved() || p.isSeated() || left <= 1) continue;
            Vec3 is = p.flightPosition(partial);
            float k = shown.at(is);
            if (k <= 0) continue;
            Vector3f[] way = new Vector3f[CURVE + 1];
            for (int i = 0; i <= CURVE; i++) way[i] = from(ink, p.flightPosition(partial, left * i / CURVE));
            AheadInk.curve(ink, way, k);
            double[] d = last.computeIfAbsent((p.target() == null ? -1 : p.target().getId()) * 2 + (p.isReturn() ? 1 : 0), x -> new double[5]);
            d[1]++;
            if (left > d[0]) { d[0] = left; d[2] = is.x; d[3] = is.y; d[4] = is.z; }
        }
        if (words != null) last.forEach((who, d) -> words.add(Tag.small("pieces " + who, new Vec3(d[2], d[3], d[4]), 2, Component.translatable(K + ((who & 1) != 0 ? "returns" : "comes"), (int) d[1]), in("arrives", d[0]), Ink.WHITE, 1)));
    }
}
