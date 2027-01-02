// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.armory.CradleBlock;
import com.miophas.singularity_iteration.common.bastion.block.GateBlock;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlock;
import com.miophas.singularity_iteration.common.bastion.sight.Mark;
import com.miophas.singularity_iteration.common.bastion.sight.SightPackets;
import com.miophas.singularity_iteration.common.bastion.sight.SightService;
import com.miophas.singularity_iteration.common.bastion.view.Gaze;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.bastion.view.Path;
import com.miophas.singularity_iteration.common.client.diagnosis.ProblemText;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): the lattice view: a way to look at a base that its owner opens from the command wheel. The world steps back into a dark drawing; what is his stands in front of it, behind
 * walls too, with a line to where it belongs. What he looks at answers with its name and how it is, and the use key does the one thing it can do from afar. Machines that stand still are marked
 * red, but only those that he has before his eyes: they have no owner, and a wall keeps its secrets.
 *
 * <p>Nothing needs it. It closes by itself when he is hurt or strikes. What it shows comes from the server ({@link SightService}), twice a second.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class SightView {
    private SightView() { }

    private static final float OPEN_MS = 750, SHUT_MS = 320, CLOSE_MS = 220;
    private static final int ASK = 10, SEARCH = 20, FAULTS = 16;
    /** How many of his things are drawn a second time, in their colours, over the drawing of the world. */
    private static final int COLOURED = 12;
    private static final String K = "lattice.mio_icif.sight.";

    /** A machine that stands still. */
    private record Fault(BlockPos at, MachineStatus status) { }

    /** One thing to look at: a mark or a fault, and where it is now. */
    private record Seen(@Nullable Mark mark, @Nullable Fault fault, SightFrame frame) {
        boolean is(@Nullable Seen s) { return s != null && (mark != null ? mark.is(s.mark) : s.fault != null && s.fault.at.equals(fault.at)); }
    }

    private static boolean open, told;
    private static long since = Long.MIN_VALUE / 2, lookedSince, clicked;
    private static int ticks;
    private static List<Fault> faults = List.of();
    @Nullable private static Seen looked;

    static { ClientState.onLevelEnd(SightView::end); }

    private static void end() {
        open = told = false;
        since = Long.MIN_VALUE / 2;
        faults = List.of();
        looked = null;
        SightPackets.forget();
    }

    public static boolean isOpen() { return open; }

    /** True while the world is drawn back, also on the way there and out of it: what is to stand out is drawn after that. */
    public static boolean dims() { return amount() > 0 && !IrisCompat.shaderPackInUse(); }

    public static void toggle() {
        if (open) { close(); return; }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.isSpectator()) return;
        float amount = amount();
        open = true;
        told = false;
        ticks = 0;
        since = Util.getMillis() - (long) (amount * OPEN_MS);
        mc.getSoundManager().play(SimpleSoundInstance.forUI(mio_icif_sounds.ARMORY_PULSE.get(), 1.4F, .25F));
    }

    public static void close() {
        if (!open) return;
        float amount = amount();
        open = false;
        since = Util.getMillis() - (long) ((1 - amount) * SHUT_MS);
        looked = null;
    }

    /** 0..1: how far it is open. */
    private static float amount() {
        float k = (Util.getMillis() - since) / (open ? OPEN_MS : SHUT_MS);
        return open ? Math.min(1, k) : Math.max(0, 1 - k);
    }

    // ------------------------------------------------------------------ every tick
    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!open || mc.player == null || mc.level == null || mc.isPaused()) return;
        if (!mc.player.isAlive() || mc.player.isSpectator() || mc.player.hurtTime > 0) { close(); return; }
        if (ticks % ASK == 0) try {
            PacketDistributor.sendToServer(new SightPackets.Look(ticks == 0 || SightPackets.latest() == null));
        } catch (RuntimeException ignored) { }      // a server without it
        if (ticks % SEARCH == 0) faults = faults(mc);
        ticks++;
        List<Mark> marks = SightPackets.latest();
        if (!told && marks != null) {
            told = true;
            mc.gui.setOverlayMessage(Component.translatable(K + (marks.isEmpty() && faults.isEmpty() ? "none" : "hint")), false);
        }
    }

    /** Machines near by that say with their lamp that they have no power or cannot go on, and that are not hidden from here. */
    private static List<Fault> faults(Minecraft mc) {
        Vec3 eye = mc.player.getEyePosition();
        int r = (int) SightService.MACHINE;
        List<Fault> out = new ArrayList<>();
        for (int cx = Mth.floor(eye.x) - r >> 4; cx <= Mth.floor(eye.x) + r >> 4; cx++) for (int cz = Mth.floor(eye.z) - r >> 4; cz <= Mth.floor(eye.z) + r >> 4; cz++) {
            if (!mc.level.hasChunk(cx, cz)) continue;
            for (var be : mc.level.getChunk(cx, cz).getBlockEntities().values()) {
                if (!(be instanceof AbstractEnergyBlockEntity m) || be.getBlockPos().getCenter().distanceToSqr(eye) > r * r) continue;
                MachineStatus s = m.clientMachineStatus();
                if (s == MachineStatus.NO_POWER || s == MachineStatus.BLOCKED) out.add(new Fault(be.getBlockPos(), s));
            }
        }
        out.sort(Comparator.comparingDouble(f -> f.at.getCenter().distanceToSqr(eye)));
        List<Fault> seen = new ArrayList<>();
        for (int i = 0; i < out.size() && i < 4 * FAULTS && seen.size() < FAULTS; i++) {
            BlockPos at = out.get(i).at;
            BlockHitResult hit = mc.level.clip(new ClipContext(eye, at.getCenter(), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(at)) seen.add(out.get(i));
        }
        return seen;
    }

    // ------------------------------------------------------------------ a click
    @SubscribeEvent(priority = EventPriority.LOW)
    static void click(InputEvent.InteractionKeyMappingTriggered event) {
        if (!open) return;
        Minecraft mc = Minecraft.getInstance();
        if (event.isAttack()) {
            if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY) close();      // one who strikes wants to see what he strikes
            return;
        }
        if (!event.isUseItem() || looked == null || looked.mark == null || mc.player == null || mc.level == null) return;
        Mark m = looked.mark;
        boolean second = mc.player.isSecondaryUseActive() && m.hasSecond();
        if (!m.acts() && !second || SightHands.now(mc) != SightHands.FREE) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        long now = Util.getMillis(), last = clicked;
        clicked = now;
        if (now - last < 350) return;      // the game sends a key that is held down again and again: one click is one click
        PacketDistributor.sendToServer(new SightPackets.Act(m.kind(), m.kind() == Mark.Kind.SUIT && m.home() != null ? m.home() : m.at(), m.index(), second));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(mio_icif_sounds.ARMORY_LATCH.get(), 1.2F, .35F));
    }

    // ------------------------------------------------------------------ what is seen
    /** The world steps back. Before all that is drawn for {@link WorldFxEvent}. */
    public static void world(Camera camera, Matrix4f projection, float partial) {
        float k = amount();
        boolean calm = FcsClientConfig.flashScale() < 1 || !open;      // who wants no flashes gets no front that runs through the picture either
        SightWorld.run(camera, projection, partial, calm ? Curve.glide(k) : 1, calm ? 1e6F : Gaze.front(k));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void draw(WorldFxEvent event) {
        float k = Curve.span(amount(), .25F, 1);
        Minecraft mc = Minecraft.getInstance();
        if (k <= 0 || mc.level == null || mc.player == null || mc.options.hideGui) return;
        List<Mark> marks = SightPackets.latest();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Camera camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        List<Seen> all = new ArrayList<>();
        if (marks != null) for (Mark m : marks) {
            SightFrame f = SightFrame.of(mc.level, m, partial);
            if (f != null) all.add(new Seen(m, null, f));
        }
        for (Fault f : faults) all.add(new Seen(null, f, SightFrame.block(f.at)));
        if (dims()) coloured(mc, all, event.getPoseStack(), eye, partial);
        look(mc, all, camera.getLookVector(), eye);
        Ink ink = new Ink(Math.floor(eye.x), Math.floor(eye.y), Math.floor(eye.z));
        List<LatticePainter.Tag> tags = new ArrayList<>();
        List<BlockPos> lines = new ArrayList<>();
        for (Seen s : all) {
            boolean on = s.is(looked), crowd = false, first = s.mark == null || !lines.contains(s.mark.at());
            if (s.mark != null) {
                for (Seen o : all) crowd |= o != s && o.mark != null && o.mark.kind() == Mark.Kind.SUIT && s.mark.kind() == Mark.Kind.SUIT && o.mark.at().equals(s.mark.at());
                lines.add(s.mark.at());
            }
            mark(mc, s, k, ink, tags, partial, on, on || !crowd, on || first);
        }
        LatticePainter.paint(ink, tags, event.getPoseStack(), mc.renderBuffers().bufferSource(), camera, true);
    }

    /** What is his keeps its colours: suits, what hangs in the walls, Wingmen. Drawn where it is already, thus nothing but the colour changes. */
    private static void coloured(Minecraft mc, List<Seen> all, PoseStack pose, Vec3 eye, float partial) {
        List<Object> done = new ArrayList<>();
        var buffers = mc.renderBuffers().bufferSource();
        var bodies = mc.getEntityRenderDispatcher();
        for (Seen s : all) {
            if (s.mark == null || s.mark.kind() == Mark.Kind.ARMORY || s.mark.kind() == Mark.Kind.GATE || done.size() >= COLOURED) continue;
            if (s.mark.kind() == Mark.Kind.WINGMAN) {
                Entity e = mc.level.getEntity(s.mark.index());
                if (e == null) continue;
                done.add(e);
                Vec3 p = s.frame.foot().subtract(eye);
                bodies.setRenderShadow(false);      // it has one on the floor already
                bodies.render(e, p.x, p.y, p.z, e.getViewYRot(partial), partial, pose, buffers, bodies.getPackedLightCoords(e, partial));
                bodies.setRenderShadow(true);
                continue;
            }
            BlockPos at = s.mark.at();
            BlockEntity be = mc.level.getBlockEntity(at);
            if (be == null || done.contains(at)) continue;
            done.add(at);
            pose.pushPose();
            pose.translate(at.getX() - eye.x, at.getY() - eye.y, at.getZ() - eye.z);
            mc.getBlockEntityRenderDispatcher().render(be, partial, pose, buffers);
            pose.popPose();
        }
        buffers.endBatch();
    }

    private static void look(Minecraft mc, List<Seen> all, Vector3f way, Vec3 eye) {
        if (!open || answers(mc)) { looked = null; return; }
        List<Gaze.Spot> spots = new ArrayList<>();
        int was = -1;
        for (int i = 0; i < all.size(); i++) {
            Vec3 m = all.get(i).frame.middle().subtract(eye);
            spots.add(new Gaze.Spot(new Vector3f((float) m.x, (float) m.y, (float) m.z), all.get(i).frame.size()));
            if (all.get(i).is(looked)) was = i;
        }
        int i = Gaze.pick(way, spots, was);
        if (i != was || looked == null) lookedSince = Util.getMillis();
        looked = i < 0 ? null : all.get(i);
    }

    /** A part of the base in reach says itself what a click does there: two answers at once would be one too many. */
    private static boolean answers(Minecraft mc) {
        if (FcsClientConfig.latticeView() != LatticeView.ALL || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS) return false;
        return CradleBlock.store(mc.level, hit.getBlockPos()) != null || GateBlock.of(mc.level, hit.getBlockPos()) != null || mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof GearWallBlock;
    }

    private static Vector3f from(Ink ink, Vec3 p) { return new Vector3f((float) (p.x - ink.ox), (float) (p.y - ink.oy), (float) (p.z - ink.oz)); }

    /** corners: not for six suits on one drum, whose boxes lie in each other; line: one is enough for what stands in one place. */
    private static void mark(Minecraft mc, Seen s, float k, Ink ink, List<LatticePainter.Tag> tags, float partial, boolean on, boolean corners, boolean line) {
        SightFrame f = s.frame;
        Mark m = s.mark;
        boolean stop = m == null || m.stop();
        int colour = stop ? Ink.STOP : Ink.WHITE;
        float t = on ? Math.min(1, (Util.getMillis() - lookedSince) / CLOSE_MS) : 0;
        Matrix4f at = f.at(ink.ox, ink.oy, ink.oz);
        if (corners) ink.corners(at, f.lo(), f.hi(), k * (on ? 1 : .55F), on ? t : 1, on ? .3F : .16F, on ? 2.2F : 1.3F, colour);
        if (m != null && m.charge() >= 0) {      // a line under it, as long as what it has
            float y = f.lo().y - .07F, z = f.hi().z, x0 = f.lo().x, x1 = f.hi().x;
            Vector3f a = at.transformPosition(new Vector3f(x0, y, z)), b = at.transformPosition(new Vector3f(x1, y, z)), c = new Vector3f(a).lerp(b, m.charge());
            ink.stroke(a, b, .25F * k, 1.2F, Ink.WHITE, 0);
            ink.stroke(a, c, (on ? 1 : .8F) * k, 2.4F, colour, 0);
        }
        if (line && m != null && m.home() != null && (on || m.busy() || m.kind() != Mark.Kind.GEAR)) line(mc, m, f, k, ink, partial, on);
        if (!on || t <= 0) return;
        Vec3 mid = f.middle(), side = mc.player.getEyePosition(partial).subtract(mid).multiply(1, 0, 1).normalize();
        float half = Math.min(1.5F, (f.hi().x - f.lo().x) / 2), up = Math.min(.9F, (f.hi().y - f.lo().y) * .28F);
        Vector3f where = from(ink, mid.add(side.z * half, up, -side.x * half));
        tags.add(m != null ? words(mc, m, where, t) : words(mc, s.fault, where, t));
    }

    /** To where it belongs: along the floor and not across the room. A point runs along it while something is done for it there. */
    private static void line(Minecraft mc, Mark m, SightFrame f, float k, Ink ink, float partial, boolean on) {
        Vector3f a = from(ink, Vec3.atBottomCenterOf(m.home()).add(0, .06, 0)), b = m.kind() == Mark.Kind.WINGMAN ? from(ink, f.middle()) : from(ink, f.foot().add(0, .06, 0));
        if (a.distanceSquared(b) < .5F) return;
        Path way = Path.steps(.25F, a, b, Math.abs(a.x - b.x) > Math.abs(a.z - b.z) ? "xzy" : "zxy", m.kind() == Mark.Kind.WINGMAN ? Float.NaN : a.y);
        ink.way(way, 0, 1, k * (on ? .8F : .3F), on ? 1.6F : 1.1F, Ink.WHITE, m.kind() == Mark.Kind.WINGMAN ? 4 : 0);
        if (m.busy()) ink.cross(way.on(((mc.level.getGameTime() % 72_000 + partial) * .25F / Math.max(1, way.length())) % 1, new Vector3f()), .09F, k, 2, Ink.WHITE);
    }

    private static LatticePainter.Tag words(Minecraft mc, Mark m, Vector3f at, float t) {
        List<Component> rows = new ArrayList<>(m.rows());
        SightHands hands = m.acts() || m.hasSecond() ? SightHands.now(mc) : SightHands.FREE;
        Component does = hands == SightHands.FREE ? m.does() : Component.translatable(K + (hands == SightHands.FULL ? "hands" : "taken"));
        if (!does.getString().isEmpty()) rows.add(does);
        if (hands == SightHands.FREE && m.hasSecond()) rows.add(m.second());
        return new LatticePainter.Tag(at, m.name(), m.state(), rows, t, 1, m.stop());
    }

    private static LatticePainter.Tag words(Minecraft mc, Fault f, Vector3f at, float t) {
        List<ProblemText.Entry> why = ProblemText.entries(ProblemText.poll(f.at));
        List<Component> rows = why.isEmpty() ? List.of() : why.getFirst().more();
        return new LatticePainter.Tag(at, mc.level.getBlockState(f.at).getBlock().getName(), why.isEmpty() ? Component.translatable(K + (f.status == MachineStatus.NO_POWER ? "no_power" : "blocked")) : why.getFirst().line(),
            rows.size() > 4 ? rows.subList(0, 4) : rows, t, 1, true);
    }
}
