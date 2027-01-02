// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.bastion.view.Gaze;
import com.miophas.singularity_iteration.common.bastion.view.GridInk;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.common.client.diagnosis.ProblemText;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.energy.sight.GridSight;
import com.miophas.singularity_iteration.common.energy.sight.GridSightPackets;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_eu_meter;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.GridSurvey;
import com.miophas.singularity_iteration.core.runtime.energy.GridView;
import com.miophas.singularity_iteration.core.runtime.energy.engine.Strokes.Stroke;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.478: the grid view. The world steps back into the dark drawing of the lattice view, and the cables stand out of it
 * with what goes through them: how {@link GridInk} says. The machines on them wear the corners of the lattice view; red is one
 * that stands still or that the next packet would burn, amber one that gives all it can while more is wanted behind it. What
 * one looks at tells its numbers, and the other lines step back: what stays bright is one network.
 *
 * <p>It opens from the command wheel, or with a right click of the multimeter into the air, for who can read a grid
 * ({@link GridSight#able}). It closes when he is hurt or strikes. Every number comes from the server.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class GridSightView {
    private GridSightView() { }

    private static final int ASK = 10;
    private static final float TAG_MS = 220;
    /** Degrees beside a cable at which it is still meant. */
    private static final float NEAR = 2.2F;
    private static final String K = "lattice.mio_icif.grid.";
    private static final SightStage STAGE = SightStage.GRID;

    private static boolean told;
    private static int ticks;
    private static long lookedSince, clicked;
    @Nullable private static BlockPos lookedAt;
    private static boolean lookedCable;

    static { ClientState.onLevelEnd(GridSightView::end); }

    private static void end() {
        STAGE.end();
        told = false;
        lookedAt = null;
        GridSightPackets.forget();
    }

    public static boolean isOpen() { return STAGE.isOpen(); }

    public static boolean able() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && GridSight.able(mc.player);
    }

    public static void toggle() {
        if (isOpen()) { close(); return; }
        if (!able()) { say(Component.translatable(K + "cannot")); return; }
        if (!STAGE.open()) return;
        told = false;
        ticks = 0;
        GridSightPackets.forget();
    }

    public static void close() {
        if (!isOpen()) return;
        STAGE.shut();
        lookedAt = null;
    }

    private static void say(Component text) { Minecraft.getInstance().gui.setOverlayMessage(text, false); }

    // ------------------------------------------------------------------ every tick
    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!isOpen() || mc.player == null || mc.level == null || mc.isPaused()) return;
        if (!mc.player.isAlive() || mc.player.isSpectator() || mc.player.hurtTime > 0) { close(); return; }
        if (!able()) { close(); return; }      // he put the meter away
        if (ticks % ASK == 0) try {
            PacketDistributor.sendToServer(new GridSightPackets.Look(GridSightPackets.latest() == null));
        } catch (RuntimeException ignored) { }      // a server without it
        ticks++;
        GridView.Frame f = GridSightPackets.latest();
        if (told || f == null) return;
        told = true;
        say(f.cut() ? Component.translatable(K + "cut", GridView.CABLES) : Component.translatable(K + (f.strokes().isEmpty() && f.blocks().isEmpty() ? "none" : "hint")));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void click(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (isOpen() && event.isAttack() && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY) close();      // one who strikes wants to see what he strikes
    }

    /** The multimeter into the air. */
    @SubscribeEvent
    static void meter(PlayerInteractEvent.RightClickItem event) {
        if (!event.getLevel().isClientSide || event.getEntity() != Minecraft.getInstance().player || event.getEntity().isShiftKeyDown()) return;
        if (!(event.getItemStack().getItem() instanceof mio_icif_eu_meter) || mio_icif_eu_meter.getProbe(event.getItemStack()) != mio_icif_eu_meter.Probe.ENERGY) return;
        long now = Util.getMillis(), last = clicked;
        clicked = now;
        if (now - last >= 350) toggle();      // the game sends a key that is held down again and again: one click is one click
    }

    // ------------------------------------------------------------------ what is seen
    /** What one looks at: a block, or a place on a cable. */
    private record Looked(@Nullable GridView.Block block, @Nullable Stroke stroke, int line, BlockPos at) { }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void draw(WorldFxEvent event) {
        float k = Curve.span(STAGE.amount(), .25F, 1);
        Minecraft mc = Minecraft.getInstance();
        GridView.Frame f = GridSightPackets.latest();
        if (k <= 0 || f == null || mc.level == null || mc.player == null || mc.options.hideGui) return;
        Vec3 eye = event.getCamera().getPosition();
        Ink ink = new Ink(Math.floor(eye.x), Math.floor(eye.y), Math.floor(eye.z));
        Vector3f here = new Vector3f((float) (eye.x - ink.ox), (float) (eye.y - ink.oy), (float) (eye.z - ink.oz)), look = event.getCamera().getLookVector();
        Looked on = isOpen() ? look(mc, f, look, eye) : null;
        remember(on);
        boolean[] bright = bright(f, on);
        double clock = (mc.level.getGameTime() % 72_000 + event.getPartialTick().getGameTimeDeltaPartialTick(false)) / 20;
        for (Stroke s : f.strokes()) if (ahead(s, ink, here, look)) GridInk.cable(ink, s, clock, k * (bright[s.line()] ? 1 : .3F), colour(f, s.line()), here);
        for (GridView.Joint j : f.joints())
            GridInk.joint(ink, j.cable().getX(), j.cable().getY(), j.cable().getZ(), j.side().getStepX(), j.side().getStepY(), j.side().getStepZ(), j.flow(), k * (bright[j.line()] ? 1 : .3F), colour(f, j.line()), here);
        Map<BlockPos, GridSurvey.Hazard> burns = burns(f);
        float t = on == null ? 0 : Math.min(1, (Util.getMillis() - lookedSince) / TAG_MS);
        List<LatticePainter.Tag> tags = new ArrayList<>();
        for (GridView.Block b : f.blocks()) block(mc, ink, b, k, burns.get(b.at()), on != null && on.block == b ? t : -1);
        if (on != null && t > 0) tags.add(on.block != null ? words(mc, ink, on.block, burns.get(on.at), t) : words(ink, f.lines().get(on.line), on, t));
        LatticePainter.paint(ink, tags, event.getPoseStack(), mc.renderBuffers().bufferSource(), event.getCamera(), true);
    }

    private static boolean ahead(Stroke s, Ink ink, Vector3f here, Vector3f look) {
        Vector3f a = new Vector3f((float) (s.x() + .5 - ink.ox), (float) (s.y() + .5 - ink.oy), (float) (s.z() + .5 - ink.oz)).sub(here), b = new Vector3f(a);
        b.setComponent(s.axis(), b.get(s.axis()) + s.length());
        return a.dot(look) > 0 || b.dot(look) > 0;
    }

    private static int colour(GridView.Frame f, int line) {
        GridView.Line l = f.lines().get(line);
        return l.hazard() != null && l.hazard().victim() == null ? Ink.STOP : GridInk.colour(l.state().packet());
    }

    /** All lines while one looks at none; else the one he looks at, or those that the block he looks at is on. */
    private static boolean[] bright(GridView.Frame f, @Nullable Looked on) {
        boolean[] out = new boolean[f.lines().size()];
        boolean any = false;
        if (on != null && on.block == null) any = out[on.line] = true;
        else if (on != null) for (GridView.Joint j : f.joints()) if (j.cable().relative(j.side()).equals(on.at)) any = out[j.line()] = true;
        if (!any) Arrays.fill(out, true);
        return out;
    }

    /** What the next packet can burn: the machine that does not bear it, and the source of it. */
    private static Map<BlockPos, GridSurvey.Hazard> burns(GridView.Frame f) {
        Map<BlockPos, GridSurvey.Hazard> out = new HashMap<>();
        for (GridView.Line l : f.lines()) if (l.hazard() != null) {
            out.put(l.hazard().source(), l.hazard());
            if (l.hazard().victim() != null) out.put(l.hazard().victim(), l.hazard());
        }
        return out;
    }

    private static void remember(@Nullable Looked on) {
        boolean cable = on != null && on.block == null;
        // along a cable the words go with the eye and do not open again at every block
        if (on != null && (lookedAt == null || cable != lookedCable || !cable && !on.at.equals(lookedAt))) lookedSince = Util.getMillis();
        lookedAt = on == null ? null : on.at;
        lookedCable = cable;
    }

    private static @Nullable Looked look(Minecraft mc, GridView.Frame f, Vector3f look, Vec3 eye) {
        BlockPos hit = mc.hitResult instanceof BlockHitResult h && h.getType() != HitResult.Type.MISS ? h.getBlockPos() : null;
        List<Gaze.Spot> spots = new ArrayList<>();
        int was = -1;
        for (int i = 0; i < f.blocks().size(); i++) {
            GridView.Block b = f.blocks().get(i);
            if (b.at().equals(hit)) return new Looked(b, null, -1, b.at());
            if (!lookedCable && b.at().equals(lookedAt)) was = i;
            Vec3 m = b.at().getCenter().subtract(eye);
            spots.add(new Gaze.Spot(new Vector3f((float) m.x, (float) m.y, (float) m.z), .5F));
        }
        // the cable in the crosshair, or the nearest to it
        Stroke best = null;
        float least = NEAR, place = 0;
        float[] where = new float[1];
        for (Stroke s : f.strokes()) {
            Vector3f a = new Vector3f((float) (s.x() + .5 - eye.x), (float) (s.y() + .5 - eye.y), (float) (s.z() + .5 - eye.z)), b = new Vector3f(a);
            b.setComponent(s.axis(), b.get(s.axis()) + s.length());
            float off = Gaze.line(look, a, b, where) + (s.flow() == 0 ? .4F : 0);
            if (off < least) { least = off; best = s; place = where[0]; }
        }
        int i = Gaze.pick(look, spots, was);
        if (i >= 0 && (best == null || least > .6F)) return new Looked(f.blocks().get(i), null, -1, f.blocks().get(i).at());
        if (best == null) return null;
        int along = Math.round(place * best.length());
        return new Looked(null, best, best.line(), new BlockPos(best.x() + (best.axis() == 0 ? along : 0), best.y() + (best.axis() == 1 ? along : 0), best.z() + (best.axis() == 2 ? along : 0)));
    }

    private static boolean stands(Minecraft mc, BlockPos at) {
        if (!(mc.level.getBlockEntity(at) instanceof AbstractEnergyBlockEntity m)) return false;
        MachineStatus s = m.clientMachineStatus();
        return s == MachineStatus.NO_POWER || s == MachineStatus.BLOCKED;
    }

    /** open: how far its words are open, or -1 when nobody looks at it. */
    private static void block(Minecraft mc, Ink ink, GridView.Block b, float k, @Nullable GridSurvey.Hazard burns, float open) {
        boolean on = open >= 0, stop = burns != null || stands(mc, b.at()), works = b.in() > 0 || b.out() > 0;
        int colour = stop ? Ink.STOP : b.full() ? GridInk.NARROW : Ink.WHITE;
        SightFrame f = SightFrame.block(b.at());
        Matrix4f at = f.at(ink.ox, ink.oy, ink.oz);
        ink.corners(at, f.lo(), f.hi(), k * (on ? 1 : stop || b.full() ? .9F : works ? .55F : .28F), on ? open : 1, on ? .3F : .16F, on ? 2.2F : stop || b.full() ? 1.8F : 1.2F, colour);
        if (b.fill() < 0) return;      // a line under a storage block, as long as what it has
        float y = f.lo().y - .07F, z = f.hi().z;
        Vector3f a = at.transformPosition(new Vector3f(f.lo().x, y, z)), c = at.transformPosition(new Vector3f(f.hi().x, y, z));
        ink.stroke(a, c, .25F * k, 1.2F, Ink.WHITE, 0);
        ink.stroke(a, new Vector3f(a).lerp(c, Math.min(1, b.fill() / 100F)), (on ? 1 : .8F) * k, 2.4F, colour, 0);
    }

    // ------------------------------------------------------------------ words
    private static String eu(double v) { return Quantity.compact(v); }
    private static Component text(String key, Object... with) { return Component.translatable(K + key, with); }

    private static LatticePainter.Tag words(Ink ink, GridView.Line l, Looked on, float t) {
        var r = l.state();
        List<Component> rows = new ArrayList<>();
        boolean burns = l.hazard() != null && l.hazard().victim() == null;
        Component here = on.stroke.flow() == 0 ? text("here_none") : text("here", eu(Math.abs(on.stroke.flow())));
        if (burns) rows.add(here);
        if (r.arrived() > 0) rows.add(text("moves", eu(r.arrived()), Quantity.percent(r.lossShare())));
        if (r.packet() > 0) rows.add(Double.isInfinite(r.packetLimit()) ? text("packet_free", eu(r.packet())) : text("packet", eu(r.packet()), eu(r.packetLimit())));
        rows.add(text("on", r.sources(), r.loads(), r.stores()));
        if (!r.supplied()) rows.add(text("short", eu(r.unmet())));
        Component title = r.packet() > 0 ? text("line", NetworkWalker.tierName(r.packet()), r.cables()) : text("line_idle", r.cables());
        return new LatticePainter.Tag(point(ink, on.at, .5, .5, .5), title, burns ? melts(l.hazard()) : here, rows, t, 1, burns);
    }

    private static Component melts(GridSurvey.Hazard h) { return text("melts", name(h.source()), eu(h.packet()), eu(h.limit())); }
    private static Component name(BlockPos at) { return Minecraft.getInstance().level.getBlockState(at).getBlock().getName(); }

    private static LatticePainter.Tag words(Minecraft mc, Ink ink, GridView.Block b, @Nullable GridSurvey.Hazard burns, float t) {
        List<Component> rows = new ArrayList<>();
        Component flow = switch (b.kind()) {
            case SOURCE -> b.out() > 0 ? text("source", eu(b.out())) : text("source_idle");
            case LOAD -> b.in() > 0 ? text("load", eu(b.in())) : text("load_idle");
            case STORE -> b.in() > 0 || b.out() > 0 ? text("store", eu(b.in()), eu(b.out())) : text("store_idle");
            case TRANSFORMER, SUBSTATION -> b.in() > 0 || b.out() > 0 ? text("passes", eu(Math.max(b.in(), b.out()))) : text("passes_idle");
        };
        Component sub = flow;
        boolean stop = true;
        if (burns != null) sub = burns.victim() == null ? melts(burns) : text("bursts", name(burns.source()), eu(burns.packet()), name(burns.victim()), eu(burns.limit()));
        else if (stands(mc, b.at())) {
            List<ProblemText.Entry> why = ProblemText.entries(ProblemText.poll(b.at()));
            sub = why.isEmpty() ? text("stands") : why.getFirst().line();
            if (!why.isEmpty()) rows.addAll(why.getFirst().more().subList(0, Math.min(3, why.getFirst().more().size())));
        } else stop = false;
        if (stop) rows.add(0, flow);
        if (b.full()) { if (stop) rows.add(text("full")); else { rows.add(flow); sub = text("full"); } }
        if (b.most() > 0 && b.out() > 0) rows.add(text("most", eu(b.most()), Quantity.percent(Math.min(1, b.out() / b.most()))));
        if (b.fill() >= 0) rows.add(text("fill", b.fill()));
        Vec3 side = mc.player.getEyePosition().subtract(b.at().getCenter()).multiply(1, 0, 1).normalize();
        return new LatticePainter.Tag(point(ink, b.at(), .5 + side.z * .5, .78, .5 - side.x * .5), name(b.at()), sub, rows, t, 1, stop);
    }

    private static Vector3f point(Ink ink, BlockPos at, double x, double y, double z) {
        return new Vector3f((float) (at.getX() + x - ink.ox), (float) (at.getY() + y - ink.oy), (float) (at.getZ() + z - ink.oz));
    }
}
