// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.lattice;

import com.miophas.singularity_iteration.common.bastion.view.GridInk;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.client.lattice.SightTags.Line;
import com.miophas.singularity_iteration.common.client.lattice.SightTags.Tag;
import com.miophas.singularity_iteration.common.lattice.LatticeReading;
import com.miophas.singularity_iteration.core.api.lattice.LatticeMotion;
import com.miophas.singularity_iteration.core.api.lattice.LatticeRelation;
import com.miophas.singularity_iteration.core.api.lattice.LatticeZone;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Severity;
import com.miophas.singularity_iteration.core.api.multiblock.mega.ZoneState;
import com.miophas.singularity_iteration.common.util.Quantity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.482: what the one block that he looks at has said ({@link LatticeReading}), in the world and in words. Nearly everything here is drawn for it alone: the way its power comes, the
 * place that is in the way, the parts of a large structure, where something that moves will stop. Nothing is added to what the server said.
 */
final class ReadingLayer {
    private ReadingLayer() { }

    private static final String K = "lattice.mio_icif.";

    static MutableComponent text(String key, Object... with) { return Component.translatable(K + key, with); }

    static int colour(@Nullable Severity s) { return s == Severity.FAULT ? Ink.STOP : s == Severity.WAIT ? GridInk.NARROW : Ink.WHITE; }

    private static int colour(ZoneState s) {
        return switch (s) {
            case DAMAGED -> Ink.STOP;
            case BUILDING -> GridInk.NARROW;
            default -> Ink.WHITE;
        };
    }

    static String time(double seconds) {
        long s = Math.round(seconds);
        return s < 60 ? s + " s" : s < 3600 ? s / 60 + " min " + s % 60 + " s" : s < 86_400 ? s / 3600 + " h " + s % 3600 / 60 + " min" : s / 86_400 + " d " + s % 86_400 / 3600 + " h";
    }

    // ------------------------------------------------------------------ words
    /**
     * The rows under the name. stage 0: only what is wrong; 1: the numbers; 2: also why, what comes next, and what he can do.
     *
     * @param chosen which of its actions the use key does; {@code again}: that one waits for the second click
     */
    static List<Line> rows(LatticeReading r, int stage, int chosen, boolean again, boolean free) {
        List<Line> out = new ArrayList<>();
        if (stage > 0) {
            if (r.progress() >= 0) out.add(new Line(text("progress"), Component.literal(Quantity.percent(r.progress()) + (r.left() >= 0 ? "  ·  " + time(r.left()) : "")), SightTags.TEXT, r.progress(), 0));
            for (LatticeReading.Row row : r.rows()) out.add(new Line(row.label(), row.value(), SightTags.TEXT, row.share(), 0));
        }
        if (stage < 2) return out;
        for (LatticeReading.Finding f : r.findings()) {
            out.add(new Line(Component.empty().append(text("sure." + f.certainty().name().toLowerCase(Locale.ROOT)).withColor(SightTags.DIM)).append("  ").append(f.what()), null, colour(f.severity()) == Ink.WHITE ? SightTags.TEXT : colour(f.severity()), -1, 0));
            if (!f.advice().getString().isEmpty()) out.add(new Line(f.advice(), null, SightTags.QUIET, -1, 8));
        }
        for (LatticeReading.Forecast f : r.forecasts()) out.add(new Line(f.what(), Component.literal(time(f.seconds())), SightTags.TEXT, -1, 0));
        if (r.acts().isEmpty()) return out;
        if (!free) { out.add(Line.of(text("act.hands"), SightTags.DIM)); return out; }
        LatticeReading.Act act = r.acts().get(chosen % r.acts().size());
        out.add(Line.of(text(again ? "act.again" : "act.use", act.label()), again ? GridInk.NARROW : SightTags.TITLE));
        if (r.acts().size() > 1) out.add(Line.of(text("act.next", chosen % r.acts().size() + 1, r.acts().size()), SightTags.DIM));
        return out;
    }

    // ------------------------------------------------------------------ in the world
    private static Vector3f from(Ink ink, double x, double y, double z) { return new Vector3f((float) (x - ink.ox), (float) (y - ink.oy), (float) (z - ink.oz)); }
    private static Vector3f middle(Ink ink, BlockPos at) { return from(ink, at.getX() + .5, at.getY() + .5, at.getZ() + .5); }

    private static void box(Ink ink, AABB b, float alpha, float width, int colour, float dashes) {
        ink.box(new Matrix4f(), from(ink, b.minX, b.minY, b.minZ), from(ink, b.maxX, b.maxY, b.maxZ), alpha, width, colour, dashes);
    }
    private static void corners(Ink ink, AABB b, float alpha, float close, int colour) {
        float arm = (float) Math.min(1.5, .18 * Math.max(b.getXsize(), Math.max(b.getYsize(), b.getZsize())) + .1);
        ink.corners(new Matrix4f(), from(ink, b.minX, b.minY, b.minZ), from(ink, b.maxX, b.maxY, b.maxZ), alpha, close, arm, 1.8F, colour);
    }

    private static Component name(LatticeRelation r) {
        return r.name().getString().isEmpty() ? Minecraft.getInstance().level.getBlockState(r.to()).getBlock().getName() : r.name();
    }

    /** k 0..1: how far it has come out; clock: seconds. {@code tags}: takes the words that belong to places away from the block. */
    static void draw(Ink ink, LatticeReading r, float k, double clock, List<Tag> tags) {
        if (k <= 0) return;
        ways(ink, r, k, clock, tags);
        BlockPos cause = null;
        for (LatticeReading.Finding f : r.findings()) {
            if (f.where() == null || f.where().equals(r.at())) continue;
            int colour = f.severity() == Severity.NOTE ? GridInk.NARROW : colour(f.severity());
            corners(ink, new AABB(f.where()).inflate(.04), k, k, colour);
            if (cause != null) continue;
            cause = f.where();
            tags.add(new Tag("cause", cause.getCenter(), 1, Minecraft.getInstance().level.getBlockState(cause).getBlock().getName(), f.severity() == Severity.NOTE ? f.what() : text("cause"), colour, colour, List.of(), k, 1, -1, true));
        }
        for (LatticeReading.Sign s : r.signs()) {
            corners(ink, s.box(), .8F * k, k, colour(s.severity()));
            if (!s.label().getString().isEmpty()) tags.add(Tag.small(s, s.box().getCenter(), 8, s.label(), null, colour(s.severity()), k));
        }
        zones(ink, r.zones(), k, tags);
        for (LatticeMotion m : r.motions()) {
            box(ink, m.now(), .5F * k, 1.3F, Ink.WHITE, 0);
            if (m.end().equals(m.now())) continue;
            box(ink, m.end(), .9F * k, 1.6F, Ink.WHITE, 4);      // where it will stop
            Vec3 a = m.now().getCenter(), b = m.end().getCenter();
            ink.stroke(from(ink, a.x, a.y, a.z), from(ink, b.x, b.y, b.z), .5F * k, 1.2F, Ink.WHITE, 4);
            tags.add(Tag.small("motion " + m.name().getString(), b, 3, m.name(), m.secondsLeft() < 0 ? null : Component.literal(time(m.secondsLeft())), Ink.WHITE, k));
        }
    }

    /** From the block over its ties, each from where the last one ended. What goes along it runs the way it really goes. */
    private static void ways(Ink ink, LatticeReading r, float k, double clock, List<Tag> tags) {
        BlockPos end = r.at();
        int rank = 4;
        for (LatticeRelation t : r.relations()) {
            boolean chain = t.kind() == LatticeRelation.Kind.FED_BY;
            List<Vector3f> points = new ArrayList<>();
            points.add(middle(ink, chain ? end : r.at()));
            for (BlockPos p : t.route()) points.add(middle(ink, p));
            points.add(middle(ink, t.to()));
            if (chain) end = t.to();
            int colour = t.blocked() ? GridInk.NARROW : Ink.WHITE;
            float length = 0;
            for (int i = 1; i < points.size(); i++) length += points.get(i).distance(points.get(i - 1));
            boolean still = t.medium() == LatticeRelation.Medium.NONE;
            float drawn = k * length, gone = 0;
            for (int i = 1; i < points.size() && gone < drawn; i++) {
                Vector3f a = points.get(i - 1), b = points.get(i);
                float l = a.distance(b);
                if (l < 1e-3F) continue;
                ink.stroke(a, gone + l <= drawn ? b : new Vector3f(a).lerp(b, (drawn - gone) / l), (still ? .45F : .9F) * k, still ? 1.1F : 2.2F, colour, still ? 4 : 0);
                // points that run along it, two blocks apart: towards the block when it is fed
                double first = (chain ? -clock : clock) * 2.5 - gone;
                if (!still && !t.blocked()) for (float q = (float) (first - 2 * Math.floor(first / 2)); q < l && gone + q <= drawn; q += 2) ink.cross(new Vector3f(a).lerp(b, q / l), .07F, k, 2, Ink.WHITE);
                gone += l;
            }
            corners(ink, new AABB(t.to()).inflate(.02), .9F * k, k, colour);
            tags.add(Tag.small("tie " + t.to().asLong(), t.to().getCenter(), rank++, name(t), t.load() >= 0 ? text("load", Quantity.percent(t.load())) : text("tie." + t.kind().name().toLowerCase(Locale.ROOT)), colour, k));
        }
    }

    private static void zones(Ink ink, List<LatticeZone> zones, float k, List<Tag> tags) {
        for (LatticeZone z : zones) {
            AABB b = AABB.of(z.box());
            int colour = colour(z.state());
            boolean known = z.state() != ZoneState.AWAY && z.state() != ZoneState.CHECKING;
            if (known) corners(ink, b, (z.active() ? 1 : .6F) * k, k, colour); else box(ink, b, .35F * k, 1, Ink.WHITE, 4);      // nobody knows: a dashed box
            if (known && z.progress() < 1) {      // it grows from its floor: how much of it stands
                double y = b.minY + Math.max(0, z.progress()) * b.getYsize();
                box(ink, new AABB(b.minX, y, b.minZ, b.maxX, y, b.maxZ), .7F * k, 1.6F, colour, 0);
            }
            tags.add(Tag.small("zone " + z.id(), b.getCenter(), z.state() == ZoneState.DAMAGED ? 2 : 6, z.name(), zone(z), colour, k));
        }
    }

    private static Component zone(LatticeZone z) {
        Component state = text("zone." + z.state().name().toLowerCase(Locale.ROOT));
        return z.state() == ZoneState.BUILDING || z.state() == ZoneState.DAMAGED ? Component.empty().append(state).append("  " + Quantity.percent(z.progress())) : state;
    }
}
