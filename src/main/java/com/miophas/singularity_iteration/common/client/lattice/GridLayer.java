// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.lattice;

import com.miophas.singularity_iteration.common.bastion.view.Gaze;
import com.miophas.singularity_iteration.common.bastion.view.GridInk;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.common.client.lattice.SightTags.Line;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.runtime.energy.GridSurvey;
import com.miophas.singularity_iteration.core.runtime.energy.GridView;
import com.miophas.singularity_iteration.core.runtime.energy.engine.Strokes.Stroke;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.478: the cables with what goes through them, how {@link GridInk} says. 0.1.11.482: no view of its own any more but a layer of the lattice ({@link LatticeSight}), with the same
 * opening, the same target and the same words. Red is what the next packet would burn, amber what gives all it can while more is wanted behind it. When one looks at a cable or at a block on
 * it, the other lines step back: what stays bright is one network. Every number comes from the server.
 */
final class GridLayer {
    private GridLayer() { }

    private static final String K = "lattice.mio_icif.grid.";
    /** Degrees beside a cable at which it is still meant. */
    private static final float NEAR = 2.2F;

    static Component text(String key, Object... with) { return Component.translatable(K + key, with); }
    private static String eu(double v) { return Quantity.compact(v); }
    private static Component name(BlockPos at) { return Minecraft.getInstance().level.getBlockState(at).getBlock().getName(); }

    static @Nullable GridView.Block block(GridView.@Nullable Frame f, @Nullable BlockPos at) {
        if (f != null && at != null) for (GridView.Block b : f.blocks()) if (b.at().equals(at)) return b;
        return null;
    }

    /** The cable in the crosshair, or the nearest to it; null: none within {@code most} degrees, or with no more than {@link #NEAR}. */
    static @Nullable SightTarget cable(GridView.Frame f, Vector3f look, Vec3 eye, float most) {
        Stroke best = null;
        float least = Math.min(NEAR, most), place = 0;
        float[] where = new float[1];
        for (Stroke s : f.strokes()) {
            Vector3f a = new Vector3f((float) (s.x() + .5 - eye.x), (float) (s.y() + .5 - eye.y), (float) (s.z() + .5 - eye.z)), b = new Vector3f(a);
            b.setComponent(s.axis(), b.get(s.axis()) + s.length());
            float off = Gaze.line(look, a, b, where) + (s.flow() == 0 ? .4F : 0);
            if (off < least) { least = off; best = s; place = where[0]; }
        }
        if (best == null) return null;
        int along = Math.round(place * best.length());
        BlockPos at = new BlockPos(best.x() + (best.axis() == 0 ? along : 0), best.y() + (best.axis() == 1 ? along : 0), best.z() + (best.axis() == 2 ? along : 0));
        return new SightTarget(null, at, best, best.line(), SightFrame.block(at));
    }

    private static int colour(GridView.Frame f, int line) {
        GridView.Line l = f.lines().get(line);
        return l.hazard() != null && l.hazard().victim() == null ? Ink.STOP : GridInk.colour(l.state().packet());
    }

    /** All lines while one looks at none; else the one he looks at, or those that the block he looks at is on. */
    private static boolean[] bright(GridView.Frame f, @Nullable SightTarget on) {
        boolean[] out = new boolean[f.lines().size()];
        boolean any = false;
        if (on != null && on.cable() != null && on.line() < out.length) any = out[on.line()] = true;
        else if (on != null && on.at() != null) for (GridView.Joint j : f.joints()) if (j.cable().relative(j.side()).equals(on.at())) any = out[j.line()] = true;
        if (!any) Arrays.fill(out, true);
        return out;
    }

    /** What the next packet can burn: the machine that does not bear it, and the source of it. */
    static Map<BlockPos, GridSurvey.Hazard> burns(GridView.@Nullable Frame f) {
        Map<BlockPos, GridSurvey.Hazard> out = new HashMap<>();
        if (f != null) for (GridView.Line l : f.lines()) if (l.hazard() != null) {
            out.put(l.hazard().source(), l.hazard());
            if (l.hazard().victim() != null) out.put(l.hazard().victim(), l.hazard());
        }
        return out;
    }

    interface Shown { float at(double x, double y, double z); }

    /** clock: seconds; shown: how much there is of something at a place. */
    static void draw(Ink ink, GridView.Frame f, @Nullable SightTarget on, Vec3 eye, Vector3f look, double clock, Shown shown) {
        Vector3f here = new Vector3f((float) (eye.x - ink.ox), (float) (eye.y - ink.oy), (float) (eye.z - ink.oz));
        boolean[] bright = bright(f, on);
        for (Stroke s : f.strokes()) {
            Vector3f a = new Vector3f((float) (s.x() + .5 - eye.x), (float) (s.y() + .5 - eye.y), (float) (s.z() + .5 - eye.z)), b = new Vector3f(a);
            b.setComponent(s.axis(), b.get(s.axis()) + s.length());
            if (a.dot(look) <= 0 && b.dot(look) <= 0) continue;
            GridInk.cable(ink, s, clock, shown.at(s.x() + .5, s.y() + .5, s.z() + .5) * (bright[s.line()] ? 1 : .3F), colour(f, s.line()), here);
        }
        for (GridView.Joint j : f.joints()) {
            BlockPos c = j.cable();
            GridInk.joint(ink, c.getX(), c.getY(), c.getZ(), j.side().getStepX(), j.side().getStepY(), j.side().getStepZ(), j.flow(),
                shown.at(c.getX() + .5, c.getY() + .5, c.getZ() + .5) * (bright[j.line()] ? 1 : .3F), colour(f, j.line()), here);
        }
    }

    /** The corners of a block on the grid, and a line under a storage block as long as what it has. open: 0..1 while he looks at it, or -1. */
    static void corners(Ink ink, GridView.Block b, float k, boolean stop, float open) {
        boolean on = open >= 0, works = b.in() > 0 || b.out() > 0;
        int colour = stop ? Ink.STOP : b.full() ? GridInk.NARROW : Ink.WHITE;
        SightFrame f = SightFrame.block(b.at());
        Matrix4f at = f.at(ink.ox, ink.oy, ink.oz);
        ink.corners(at, f.lo(), f.hi(), k * (on ? 1 : stop || b.full() ? .9F : works ? .55F : .28F), on ? open : 1, on ? .3F : .16F, on ? 2.2F : stop || b.full() ? 1.8F : 1.2F, colour);
        if (b.fill() < 0) return;
        float y = f.lo().y - .07F, z = f.hi().z;
        Vector3f a = at.transformPosition(new Vector3f(f.lo().x, y, z)), c = at.transformPosition(new Vector3f(f.hi().x, y, z));
        ink.stroke(a, c, .25F * k, 1.2F, Ink.WHITE, 0);
        ink.stroke(a, new Vector3f(a).lerp(c, Math.min(1, b.fill() / 100F)), (on ? 1 : .8F) * k, 2.4F, colour, 0);
    }

    // ------------------------------------------------------------------ words
    static Component burns(GridSurvey.Hazard h) {
        return h.victim() == null ? text("melts", name(h.source()), eu(h.packet()), eu(h.limit())) : text("bursts", name(h.source()), eu(h.packet()), name(h.victim()), eu(h.limit()));
    }

    static SightTags.Tag words(GridView.Frame f, SightTarget on, float open, float alpha) {
        GridView.Line l = f.lines().get(on.line());
        var r = l.state();
        List<Line> rows = new ArrayList<>();
        boolean burns = l.hazard() != null && l.hazard().victim() == null;
        Component here = on.cable().flow() == 0 ? text("here_none") : text("here", eu(Math.abs(on.cable().flow())));
        if (burns) rows.add(Line.of(here));
        if (r.arrived() > 0) rows.add(Line.of(text("moves", eu(r.arrived()), Quantity.percent(r.lossShare()))));
        if (r.packet() > 0) rows.add(Line.of(Double.isInfinite(r.packetLimit()) ? text("packet_free", eu(r.packet())) : text("packet", eu(r.packet()), eu(r.packetLimit()))));
        rows.add(Line.of(text("on", r.sources(), r.loads(), r.stores())));
        if (!r.supplied()) rows.add(Line.of(text("short", eu(r.unmet())), GridInk.NARROW));
        Component title = r.packet() > 0 ? text("line", NetworkWalker.tierName(r.packet()), r.cables()) : text("line_idle", r.cables());
        return new SightTags.Tag(on.key(), on.at().getCenter(), 0, title, burns ? burns(l.hazard()) : here, burns ? Ink.STOP : SightTags.QUIET, burns ? Ink.STOP : colour(f, on.line()), rows, open, alpha, -1, false);
    }

    /** What the grid alone says of a block: for one that is too far away to be read, or that the lattice does not know. */
    static List<Line> rows(GridView.Block b) {
        List<Line> rows = new ArrayList<>();
        rows.add(Line.of(switch (b.kind()) {
            case SOURCE -> b.out() > 0 ? text("source", eu(b.out())) : text("source_idle");
            case LOAD -> b.in() > 0 ? text("load", eu(b.in())) : text("load_idle");
            case STORE -> b.in() > 0 || b.out() > 0 ? text("store", eu(b.in()), eu(b.out())) : text("store_idle");
            case TRANSFORMER, SUBSTATION -> b.in() > 0 || b.out() > 0 ? text("passes", eu(Math.max(b.in(), b.out()))) : text("passes_idle");
        }));
        if (b.full()) rows.add(Line.of(text("full"), GridInk.NARROW));
        if (b.most() > 0 && b.out() > 0) rows.add(Line.of(text("most", eu(b.most()), Quantity.percent(Math.min(1, b.out() / b.most())))));
        if (b.fill() >= 0) rows.add(new Line(text("fill", b.fill()), null, SightTags.TEXT, b.fill() / 100F, 0));
        return rows;
    }
}
