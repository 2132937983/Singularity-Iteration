// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.lattice;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.armory.CradleBlock;
import com.miophas.singularity_iteration.common.bastion.block.GateBlock;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlock;
import com.miophas.singularity_iteration.common.bastion.block.RackBlock;
import com.miophas.singularity_iteration.common.client.bastion.DriveRenderer;
import com.miophas.singularity_iteration.common.bastion.sight.Mark;
import com.miophas.singularity_iteration.common.bastion.sight.SightPackets;
import com.miophas.singularity_iteration.common.bastion.view.Gaze;
import com.miophas.singularity_iteration.common.bastion.view.GridInk;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.bastion.view.Path;
import com.miophas.singularity_iteration.common.client.bastion.LatticePainter;
import com.miophas.singularity_iteration.common.client.bastion.LatticeView;
import com.miophas.singularity_iteration.common.client.lattice.SightMachines.Machine;
import com.miophas.singularity_iteration.common.client.lattice.SightTags.Line;
import com.miophas.singularity_iteration.common.client.lattice.SightTags.Tag;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.energy.sight.GridSight;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_eu_meter;
import com.miophas.singularity_iteration.common.lattice.LatticeAccess;
import com.miophas.singularity_iteration.common.lattice.LatticeReading;
import com.miophas.singularity_iteration.common.lattice.view.Detail;
import com.miophas.singularity_iteration.common.lattice.view.Entry;
import com.miophas.singularity_iteration.common.lattice.view.Groups;
import com.miophas.singularity_iteration.common.lattice.view.Hush;
import com.miophas.singularity_iteration.core.api.lattice.LatticeCategory;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.runtime.energy.GridSurvey;
import com.miophas.singularity_iteration.core.runtime.energy.GridView;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.482 (LATTICE): the lattice: the world as the phase of the blocks tells it. It grew out of two views that did the same thing twice, the one for a base (0.1.11.470) and the one for
 * the grid (0.1.11.478); now there is one, with one way in, one target, one question to the server and one pass over the picture, and the grid is a layer of it.
 *
 * <p>A front runs out from the eye ({@link Entry}), the world steps back into a drawing, and what the lattice knows by name keeps its colours ({@link LatticeWorld}). What is his stands in
 * front of it, behind walls too. A machine has no owner, so it is told of only when nothing is between it and the eye. One look at a thing gives its name and how it is; a longer one its
 * numbers; a still longer one, or sneaking, why, where its power comes from and what he can do. Nothing needs the lattice, and it closes by itself when he is hurt or strikes.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class LatticeSight {
    private LatticeSight() { }

    private static final int ASK = 10, SEARCH = 20, SOON = 4;
    private static final float TAG_MS = 200;
    /** How long he looks at something before the numbers come, and before the reasons come. */
    private static final long ROWS_MS = 450, DEEP_MS = 1500;
    /** So long after a blow the view is quiet, and it opens at once. */
    private static final long FIGHT_MS = 10_000;
    /** A click that has to be made twice waits so long for the second. */
    private static final long AGAIN_MS = 3000;
    /** Nearer than this every machine has its name. */
    private static final float NAMED = 10;
    /** Wingmen drawn a second time, in their colours, over the drawing of the world. */
    private static final int COLOURED = 12;
    private static final String K = "lattice.mio_icif.sight.";

    private static final Entry ENTRY = new Entry();
    private static final Detail.Watch WATCH = new Detail.Watch();
    private static final SightMachines MACHINES = new SightMachines();
    private static final LatticeVoice VOICE = new LatticeVoice();
    private static final SightTags WORDS = new SightTags();
    private static final MotionLayer MOTIONS = new MotionLayer();

    private static boolean grid, forGrid, told, lost, quiet, near;
    private static int ticks, asked;
    /** With a shader pack: 1, the depth of the picture is there; -1, it is not; 0, not known yet. */
    private static int pack;
    private static long fought = Long.MIN_VALUE / 2, lookedSince, clicked, meter, pending, frame;
    /** ms that the eye has to rest on a thing before it is heard; and whether it was. */
    private static final long RESTS_MS = 180;
    private static boolean heard;
    private static int chosen;
    @Nullable private static SightTarget looked;
    private static List<Tag> tags = List.of();
    private static final Matrix4f CLIP = new Matrix4f();
    private static Vec3 eye = Vec3.ZERO;

    static { ClientState.onLevelEnd(LatticeSight::end); }

    private static void end() {
        ENTRY.end(true);
        forget();
        WORDS.forget();
        tags = List.of();
        fought = Long.MIN_VALUE / 2;
    }

    private static void forget() {
        grid = forGrid = told = lost = false;
        looked = null;
        MACHINES.clear();
        MOTIONS.clear();
        SightPackets.forget();
    }

    // ------------------------------------------------------------------ open and shut
    public static boolean isOpen() { return ENTRY.isOpen(); }
    /** The cables are shown. */
    public static boolean showsGrid() { return isOpen() && grid; }

    /** Who can read a grid: with the instrument, or a helmet that has one built in. */
    public static boolean readsGrid() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && GridSight.able(mc.player);
    }

    public static void toggle() { if (isOpen()) close(); else open(false); }

    /** The layer of the cables. It opens the lattice when it is shut, and shuts it again when nothing else was asked for. */
    public static void toggleGrid() {
        if (showsGrid()) { if (forGrid) close(); else grid = false; return; }
        if (!readsGrid()) { say(Component.translatable("lattice.mio_icif.grid.cannot")); return; }
        if (isOpen()) { grid = true; told = false; soon(); } else open(true);
    }

    private static void open(boolean cables) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.isSpectator()) return;
        long now = Util.getMillis();
        boolean back = ENTRY.shows(now);      // it was still on its way out
        if (!back) forget();
        grid = forGrid = cables;
        told = false;
        ticks = asked = 0;
        pack = 0;
        near = !mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(12), e -> e instanceof Enemy && e.isAlive()).isEmpty();
        ENTRY.open(now, reach(mc), near || now - fought < FIGHT_MS);
        WATCH.start(Detail.NORMAL);
        frame = 0;
        MACHINES.search(mc, LatticeAccess.range(mc.player));
        MACHINES.look(mc, true);
        VOICE.opens(mc, ENTRY.pace(), MACHINES.all(), ENTRY.pace() == Entry.Pace.FIGHT);
    }

    /** With a helmet the world is read as far as one sees; without one the receiver in the hand, or the one in the command wheel, gets as far as it can read a block. */
    private static float reach(Minecraft mc) { double r = LatticeAccess.range(mc.player); return r > LatticeAccess.READ ? Entry.EVERYWHERE : (float) r; }

    public static void close() {
        if (!isOpen()) return;
        ENTRY.shut(Util.getMillis());
        looked = null;
        VOICE.say(Minecraft.getInstance(), Hush.Say.SHUT, null, false);
    }

    private static void say(Component text) { Minecraft.getInstance().gui.setOverlayMessage(text, false); }
    private static boolean calm() { return FcsClientConfig.flashScale() < 1; }

    private static Detail detail() {
        Detail fixed = FcsClientConfig.latticeDetail().fixed, d = fixed != null ? fixed : WATCH.now();
        return !d.world || LatticeWorld.works() && (pack > 0 || !IrisCompat.shaderPackInUse()) ? d : Detail.PLAIN;
    }

    // ------------------------------------------------------------------ every tick
    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (mc.player.hurtTime > 0) fought = Util.getMillis();
        if (!isOpen() || mc.isPaused()) return;
        if (!mc.player.isAlive() || mc.player.isSpectator() || mc.player.hurtTime > 0) { close(); return; }
        if (grid && !readsGrid()) { grid = false; if (forGrid) { close(); return; } }      // he put the instrument away
        long now = Util.getMillis();
        quiet = near || now - fought < FIGHT_MS;
        ENTRY.reach(reach(mc));
        if (ticks % SEARCH == 0 && ticks > 0) MACHINES.search(mc, LatticeAccess.range(mc.player));
        MACHINES.look(mc, false);
        if (ticks % SOON == 0) MOTIONS.look(mc, SightPackets.latest());
        boolean silent = SightPackets.lost();
        if (silent != lost) {
            lost = silent;
            ticks -= ticks % ASK;      // the names go out, or come back
            if (!silent) ENTRY.again(now);
            VOICE.say(mc, silent ? Hush.Say.LOST : Hush.Say.BACK, null, false);
        }
        if (ticks % ASK == 0 && LatticeWorld.works()) names(mc);
        target(mc, now);
        VOICE.tick(mc, ENTRY, MACHINES, calm(), quiet, ticks % SEARCH == 0);
        if (looked != null && !heard && now - lookedSince >= RESTS_MS) {
            heard = true;
            if (looked.at() != null && ENTRY.amount(now) >= 1) VOICE.say(mc, Hush.Say.FOCUS, looked.at(), quiet);
        }
        boolean deep = looked != null && (now - lookedSince > DEEP_MS || mc.player.isShiftKeyDown());
        if (ticks % ASK == 0) ask(new SightPackets.Look(SightPackets.latest() == null, false, grid, deep, looked == null ? null : ask(looked)));
        else if (asked == 0 && looked != null && ask(looked) != null) ask(new SightPackets.Look(false, true, grid, deep, ask(looked)));
        if (asked >= 0) asked--;
        ticks++;
        hint(mc);
    }

    /** The next question does not wait for its turn. */
    private static void soon() { asked = Math.min(asked < 0 ? SOON : asked, SOON); ticks -= ticks % ASK; }

    private static void ask(CustomPacketPayload packet) {
        asked = -1;
        try {
            PacketDistributor.sendToServer(packet);
        } catch (RuntimeException ignored) { }      // a server without it
    }

    /** The block to read for a target; for what is his own and no block: none. */
    private static @Nullable BlockPos ask(SightTarget t) { return t.cable() != null ? null : t.at(); }

    private static void hint(Minecraft mc) {
        List<Mark> marks = SightPackets.latest();
        GridView.Frame f = SightPackets.grid();
        if (told || marks == null || grid && f == null) return;
        told = true;
        if (grid) say(f.cut() ? Component.translatable("lattice.mio_icif.grid.cut", GridView.CABLES) : Component.translatable("lattice.mio_icif.grid." + (f.strokes().isEmpty() && f.blocks().isEmpty() ? "none" : "hint")));
        else say(Component.translatable(K + (marks.isEmpty() && MACHINES.all().isEmpty() ? "none" : "hint")));
    }

    /** Who has a name keeps the colours; without the answers of the server nobody has one. */
    private static void names(Minecraft mc) {
        Vec3 e = mc.player.getEyePosition();
        LatticeWorld.NAMES.begin(e.x, e.y, e.z);
        if (!lost) {
            for (Machine m : MACHINES.all()) LatticeWorld.NAMES.add(m.at.getX(), m.at.getY(), m.at.getZ(), 255, m.stands());
            List<Mark> marks = SightPackets.latest();
            if (marks != null) for (Mark m : marks) {
                if (m.kind() == Mark.Kind.WINGMAN) continue;      // it moves: it is drawn a second time
                SightFrame f = SightFrame.of(mc.level, m, 1);
                if (f == null) continue;
                Matrix4f at = f.at(0, 0, 0);
                Vector3f lo = new Vector3f(1e9F), hi = new Vector3f(-1e9F), p = new Vector3f();
                Vec3 foot = f.foot();
                at.setTranslation(0, 0, 0);
                for (int c = 0; c < 8; c++) {
                    at.transformPosition(p.set((c & 1) != 0 ? f.hi().x : f.lo().x, (c & 2) != 0 ? f.hi().y : f.lo().y, (c & 4) != 0 ? f.hi().z : f.lo().z));
                    lo.min(p);
                    hi.max(p);
                }
                LatticeWorld.NAMES.add(foot.x + lo.x, foot.y + lo.y, foot.z + lo.z, foot.x + hi.x, foot.y + hi.y, foot.z + hi.z, 255, m.stop());
            }
        }
        if (LatticeWorld.NAMES.end()) LatticeWorld.named();
    }

    // ------------------------------------------------------------------ what he looks at
    private static void target(Minecraft mc, long now) {
        SightTarget was = looked, is = lost || answers(mc) ? null : find(mc);
        if (is != null && is.is(was)) { looked = is; return; }
        looked = is;
        lookedSince = now;
        heard = false;
        chosen = 0;
        pending = 0;
        if (is != null) soonFor();
    }

    private static void soonFor() { if (asked < 0) asked = ticks % ASK > ASK - SOON ? -1 : SOON - 2; }

    /** A part of the base in reach says itself what a click does there: two answers at once would be one too many. */
    private static boolean answers(Minecraft mc) {
        if (FcsClientConfig.latticeView() != LatticeView.ALL || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS) return false;
        return CradleBlock.store(mc.level, hit.getBlockPos()) != null || GateBlock.of(mc.level, hit.getBlockPos()) != null || mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof GearWallBlock
            || RackBlock.store(mc.level, hit.getBlockPos()) != null || DriveRenderer.answers(mc.level, hit.getBlockPos(), mc.player) != null;
    }

    private static @Nullable SightTarget find(Minecraft mc) {
        Vec3 from = mc.player.getEyePosition(), ahead = mc.player.getViewVector(1);
        Vector3f way = new Vector3f((float) ahead.x, (float) ahead.y, (float) ahead.z);
        GridView.Frame f = grid ? SightPackets.grid() : null;
        List<Mark> marks = SightPackets.latest();
        // what the eye rests on goes first, if it can speak
        if (mc.player.pick(LatticeAccess.range(mc.player), 1, false) instanceof BlockHitResult hit && hit.getType() != HitResult.Type.MISS) {
            BlockPos at = hit.getBlockPos();
            boolean his = false;
            if (marks != null) for (Mark m : marks) his |= m.at().equals(at);
            if (!his && (MACHINES.at(at) != null || GridLayer.block(f, at) != null)) return SightTarget.block(at);
        }
        List<Gaze.Spot> spots = new ArrayList<>();
        List<SightTarget> all = new ArrayList<>();
        if (marks != null) for (Mark m : marks) {
            SightFrame b = SightFrame.of(mc.level, m, 1);
            if (b != null) all.add(new SightTarget(m, m.kind() == Mark.Kind.WINGMAN ? null : m.at(), null, -1, b));
        }
        for (Machine m : MACHINES.all()) if (m.seen && m.away < Groups.FAR) all.add(SightTarget.block(m.at));
        if (f != null) for (GridView.Block b : f.blocks()) if (MACHINES.at(b.at()) == null) all.add(SightTarget.block(b.at()));
        int was = -1;
        for (int i = 0; i < all.size(); i++) {
            Vec3 m = all.get(i).frame().middle().subtract(from);
            spots.add(new Gaze.Spot(new Vector3f((float) m.x, (float) m.y, (float) m.z), all.get(i).frame().size()));
            if (all.get(i).is(looked)) was = i;
        }
        int i = Gaze.pick(way, spots, was);
        SightTarget cable = f == null ? null : GridLayer.cable(f, way, from, i < 0 ? 180 : .6F);
        return cable != null ? cable : i < 0 ? null : all.get(i);
    }

    // ------------------------------------------------------------------ clicks
    @SubscribeEvent(priority = EventPriority.LOW)
    static void click(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.isAttack()) {
            if (mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.ENTITY) return;
            fought = Util.getMillis();
            close();      // one who strikes wants to see what he strikes
            return;
        }
        if (!isOpen() || !event.isUseItem() || looked == null || mc.player == null || mc.level == null) return;
        Mark m = looked.mark();
        LatticeReading r = m == null ? SightPackets.reading(ask(looked)) : null;
        boolean sneak = mc.player.isSecondaryUseActive(), second = m != null && sneak && m.hasSecond();
        if (m != null ? !m.acts() && !second : r == null || r.acts().isEmpty()) return;
        if (SightHands.now(mc) != SightHands.FREE) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        long now = Util.getMillis(), last = clicked;
        clicked = now;
        if (now - last < 350) return;      // the game sends a key that is held down again and again: one click is one click
        if (m != null) PacketDistributor.sendToServer(new SightPackets.Act(m.kind(), m.kind() == Mark.Kind.SUIT && m.home() != null ? m.home() : m.at(), m.index(), second));
        else if (sneak && r.acts().size() > 1) { chosen = (chosen + 1) % r.acts().size(); pending = 0; VOICE.say(mc, Hush.Say.NEXT, null, quiet); return; }
        else {
            LatticeReading.Act act = r.acts().get(chosen % r.acts().size());
            if (act.confirm() && now - pending > AGAIN_MS) { pending = now; VOICE.say(mc, Hush.Say.AGAIN, null, quiet); return; }
            pending = 0;
            PacketDistributor.sendToServer(new SightPackets.Do(r.at(), act.id()));
        }
        if (asked < 0) asked = SOON;
        VOICE.say(mc, Hush.Say.SENT, null, quiet);
    }

    /** The instrument into the air: the layer of the cables. */
    @SubscribeEvent
    static void meter(PlayerInteractEvent.RightClickItem event) {
        if (!event.getLevel().isClientSide || event.getEntity() != Minecraft.getInstance().player || event.getEntity().isShiftKeyDown()) return;
        if (!(event.getItemStack().getItem() instanceof mio_icif_eu_meter) || mio_icif_eu_meter.getProbe(event.getItemStack()) != mio_icif_eu_meter.Probe.ENERGY) return;
        long now = Util.getMillis(), last = meter;
        meter = now;
        if (now - last >= 350) toggleGrid();
    }

    // ------------------------------------------------------------------ the picture
    /**
     * True while effects in the world are drawn after the finished level: then they stand out of the drawing. Not with a shader pack before it is known that its picture is complete by
     * then.
     */
    public static boolean late() { return ENTRY.shows(Util.getMillis()) && (!IrisCompat.shaderPackInUse() || pack > 0); }

    /** After the finished level, before all that is drawn for {@link WorldFxEvent}. */
    public static void world(Camera camera, Matrix4f projection, Matrix4f view) {
        long now = Util.getMillis(), time = System.nanoTime();
        if (!ENTRY.shows(now)) return;
        if (isOpen() && frame != 0 && ENTRY.amount(now) >= 1 && !Minecraft.getInstance().isPaused()) WATCH.frame((time - frame) / 1e6F);
        frame = time;
        if (IrisCompat.shaderPackInUse() && pack == 0 && ticks % 5 == 0) pack = LatticeWorld.fits(Minecraft.getInstance(), camera, projection);
        Detail d = detail();
        if (d.world) LatticeWorld.run(camera, projection, view, ENTRY.strength(now, calm()), ENTRY.front(now, calm()), calm() || !d.numbers ? 0 : ENTRY.speak(now), !d.numbers ? 0 : d == Detail.FULL ? 52 : 34);
    }

    private static float shown(long now, double x, double y, double z) {
        return ENTRY.shown(now, (float) Math.max(Math.abs(x - eye.x), Math.max(Math.abs(y - eye.y), Math.abs(z - eye.z))), calm());
    }
    private static float shown(long now, Vec3 p) { return shown(now, p.x, p.y, p.z); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void draw(WorldFxEvent event) {
        long now = Util.getMillis();
        Minecraft mc = Minecraft.getInstance();
        if (!ENTRY.shows(now) || mc.level == null || mc.player == null || mc.options.hideGui) { tags = List.of(); return; }
        Camera camera = event.getCamera();
        eye = camera.getPosition();
        CLIP.set(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double clock = (mc.level.getGameTime() % 72_000 + partial) / 20;
        Ink ink = new Ink(Math.floor(eye.x), Math.floor(eye.y), Math.floor(eye.z));
        List<Tag> words = new ArrayList<>();
        float open = looked == null ? 0 : Math.min(1, (now - lookedSince) / TAG_MS);
        Set<BlockPos> his = marks(mc, ink, words, event.getPoseStack(), partial, now, open, clock);
        if (!lost) MOTIONS.draw(mc, ink, words, SightPackets.latest(), looked == null ? null : looked.mark(), open, partial, quiet, p -> shown(now, p));
        GridView.Frame f = grid ? SightPackets.grid() : null;
        Map<BlockPos, GridSurvey.Hazard> burns = GridLayer.burns(f);
        if (f != null) {
            GridLayer.draw(ink, f, looked, eye, camera.getLookVector(), clock, (x, y, z) -> shown(now, x, y, z));
            for (GridView.Block b : f.blocks()) {
                Machine m = MACHINES.at(b.at());
                GridLayer.corners(ink, b, shown(now, b.at().getCenter()), burns.containsKey(b.at()) || m != null && m.stands(), looked != null && looked.mark() == null && looked.cable() == null && b.at().equals(looked.at()) ? open : -1);
            }
        }
        machines(mc, ink, words, his, f, now, open);
        if (looked != null && looked.mark() == null) target(mc, ink, words, f, burns, clock, now, open);
        if (lost) words.add(new Tag("lost", camera.getPosition().add(new Vec3(camera.getLookVector()).scale(4)), -1, Component.translatable(K + "lost"), Component.translatable(K + "lost.more"), SightTags.QUIET, GridInk.NARROW, List.of(), 1, 1, -1, false));
        LatticePainter.paint(ink, List.of(), event.getPoseStack(), mc.renderBuffers().bufferSource(), camera, true);
        tags = words;
    }

    /** The words of the picture that has just been drawn. */
    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.CROSSHAIR, ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "lattice"), LatticeSight::words);
    }

    private static void words(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (tags.isEmpty() || mc.options.hideGui || mc.screen != null && !(mc.screen instanceof ChatScreen)) return;
        WORDS.draw(g, tags, CLIP, eye, detail().tags, Util.getMillis());
    }

    // ------------------------------------------------------------------ what is his
    private static Vector3f from(Ink ink, Vec3 p) { return new Vector3f((float) (p.x - ink.ox), (float) (p.y - ink.oy), (float) (p.z - ink.oz)); }

    /** What is his has corners, a line under it for its charge, and a line to where it belongs. The blocks that it told of. */
    private static Set<BlockPos> marks(Minecraft mc, Ink ink, List<Tag> words, PoseStack pose, float partial, long now, float open, double clock) {
        Set<BlockPos> his = new HashSet<>(), lines = new HashSet<>();
        List<Mark> marks = SightPackets.latest();
        if (marks == null) return his;
        List<Entity> bodies = new ArrayList<>();
        for (Mark m : marks) {
            SightFrame f = SightFrame.of(mc.level, m, partial);
            if (f == null) continue;
            if (m.kind() == Mark.Kind.WINGMAN) { Entity e = mc.level.getEntity(m.index()); if (e != null && bodies.size() < COLOURED) bodies.add(e); } else his.add(m.at());
            boolean on = looked != null && m.is(looked.mark()), crowd = false, first = lines.add(m.at());
            if (m.kind() == Mark.Kind.SUIT) for (Mark o : marks) crowd |= o != m && o.kind() == Mark.Kind.SUIT && o.at().equals(m.at());
            float k = shown(now, f.middle());
            if (k <= 0) continue;
            int colour = m.stop() ? Ink.STOP : Ink.WHITE;
            Matrix4f at = f.at(ink.ox, ink.oy, ink.oz);
            // not for six suits on one drum, whose boxes lie in each other
            if (on || !crowd) ink.corners(at, f.lo(), f.hi(), k * (on ? 1 : .55F), on ? open : 1, on ? .3F : .16F, on ? 2.2F : 1.3F, colour);
            if (m.charge() >= 0) {
                float y = f.lo().y - .07F, z = f.hi().z;
                Vector3f a = at.transformPosition(new Vector3f(f.lo().x, y, z)), b = at.transformPosition(new Vector3f(f.hi().x, y, z));
                ink.stroke(a, b, .25F * k, 1.2F, Ink.WHITE, 0);
                ink.stroke(a, new Vector3f(a).lerp(b, m.charge()), (on ? 1 : .8F) * k, 2.4F, colour, 0);
            }
            if (MotionLayer.home(mc, ink, m, f, k, clock, on)) { if (!quiet && !on) words.add(Tag.small(new SightTarget(m, null, null, -1, f).key(), f.middle(), 4, m.name(), m.state(), Ink.WHITE, k)); }
            else if ((on || first) && m.home() != null && (on || m.busy() || m.kind() != Mark.Kind.GEAR)) home(mc, m, f, k, ink, partial, on);
            if (on && open > 0) words.add(words(mc, m, beside(mc, f, partial), open, now));
            else if (!quiet && m.stop()) words.add(Tag.small(new SightTarget(m, null, null, -1, f).key(), f.middle(), 12, m.name(), m.state(), Ink.STOP, k));
        }
        if (late()) coloured(mc, bodies, pose, partial);
        return his;
    }

    /** Beside it and a little above its middle, on the side that is to the right of him. */
    private static Vec3 beside(Minecraft mc, SightFrame f, float partial) {
        Vec3 mid = f.middle(), side = mc.player.getEyePosition(partial).subtract(mid).multiply(1, 0, 1).normalize();
        float half = Math.min(1.5F, (f.hi().x - f.lo().x) / 2), up = Math.min(.9F, (f.hi().y - f.lo().y) * .28F);
        return mid.add(side.z * half, up, -side.x * half);
    }

    /** To where it belongs: along the floor and not across the room. A point runs along it while something is done for it there. */
    private static void home(Minecraft mc, Mark m, SightFrame f, float k, Ink ink, float partial, boolean on) {
        boolean flies = m.kind() == Mark.Kind.WINGMAN;
        Vector3f a = from(ink, Vec3.atBottomCenterOf(m.home()).add(0, .06, 0)), b = flies ? from(ink, f.middle()) : from(ink, f.foot().add(0, .06, 0));
        if (a.distanceSquared(b) < .5F) return;
        Path way = Path.steps(.25F, a, b, Math.abs(a.x - b.x) > Math.abs(a.z - b.z) ? "xzy" : "zxy", flies ? Float.NaN : a.y);
        ink.way(way, 0, 1, k * (on ? .8F : .3F), on ? 1.6F : 1.1F, Ink.WHITE, flies ? 4 : 0);
        if (m.busy()) ink.cross(way.on(((mc.level.getGameTime() % 72_000 + partial) * .25F / Math.max(1, way.length())) % 1, new Vector3f()), .09F, k, 2, Ink.WHITE);
    }

    /** Wingmen keep their colours: they are drawn where they are already, thus nothing but the colour changes. What stands still keeps them in the shader. */
    private static void coloured(Minecraft mc, List<Entity> all, PoseStack pose, float partial) {
        if (all.isEmpty() || !detail().world) return;
        var buffers = mc.renderBuffers().bufferSource();
        var bodies = mc.getEntityRenderDispatcher();
        bodies.setRenderShadow(false);      // they have one on the floor already
        for (Entity e : all) {
            Vec3 p = e.getPosition(partial).subtract(eye);
            bodies.render(e, p.x, p.y, p.z, e.getViewYRot(partial), partial, pose, buffers, bodies.getPackedLightCoords(e, partial));
        }
        bodies.setRenderShadow(true);
        buffers.endBatch();
    }

    private static Tag words(Minecraft mc, Mark m, Vec3 at, float open, long now) {
        List<Line> rows = new ArrayList<>();
        for (Component c : m.rows()) rows.add(Line.of(c));
        SightHands hands = m.acts() || m.hasSecond() ? SightHands.now(mc) : SightHands.FREE;
        Component does = hands == SightHands.FREE ? m.does() : Component.translatable(K + (hands == SightHands.FULL ? "hands" : "taken"));
        if (!does.getString().isEmpty()) rows.add(Line.of(does, hands == SightHands.FREE ? SightTags.TITLE : SightTags.DIM));
        if (hands == SightHands.FREE && m.hasSecond()) rows.add(Line.of(m.second()));
        return new Tag(looked.key(), at, 0, m.name(), m.state(), m.stop() ? Ink.STOP : SightTags.QUIET, m.stop() ? Ink.STOP : Ink.WHITE, rows, open, 1, -1, false);
    }

    // ------------------------------------------------------------------ machines
    /** What stands still is red and has its name; what is near has its name too; what is far is told together. In a fight none of it. */
    private static void machines(Minecraft mc, Ink ink, List<Tag> words, Set<BlockPos> his, GridView.@Nullable Frame f, long now, float open) {
        if (quiet || lost) return;
        List<Groups.Thing> things = new ArrayList<>();
        List<Machine> shown = new ArrayList<>();
        for (Machine m : MACHINES.all()) {
            if (!m.seen || m.lamp == null || his.contains(m.at) || looked != null && looked.mark() == null && m.at.equals(looked.at())) continue;
            shown.add(m);
            things.add(new Groups.Thing(m.at.getX() + .5, m.at.getY() + .5, m.at.getZ() + .5, m.category.ordinal(), m.stands()));
        }
        Groups.Told all = Groups.of(things, eye.x, eye.y, eye.z);
        for (int i : all.single()) {
            Machine m = shown.get(i);
            Vec3 at = m.at.getCenter();
            float k = shown(now, at), away = (float) at.distanceTo(eye);
            boolean stands = m.stands();
            if (k <= 0) continue;
            if (GridLayer.block(f, m.at) == null) {
                SightFrame b = SightFrame.block(m.at);
                ink.corners(b.at(ink.ox, ink.oy, ink.oz), b.lo(), b.hi(), k * (stands ? .9F : away < NAMED ? .4F : .22F), 1, .16F, stands ? 1.8F : 1.2F, stands ? Ink.STOP : Ink.WHITE);
            }
            if (!stands && away > NAMED) continue;
            Component state = Component.translatable("lattice.mio_icif.state." + m.lamp.name().toLowerCase(Locale.ROOT));
            words.add(new Tag(m.at, at.add(0, .5, 0), (stands ? 10 : 40) + away * .1F, mc.level.getBlockState(m.at).getBlock().getName(), state, stands ? Ink.STOP : SightTags.QUIET, stands ? Ink.STOP : Ink.WHITE, List.of(), 1, k * (stands ? 1 : .8F), -1, stands && away < NAMED * 2));
        }
        for (Groups.Group g : all.groups()) {
            if (g.count() < 2 && g.standing() == 0) continue;
            Vec3 at = new Vec3(g.x(), g.y() + 1, g.z());
            Component title = Component.translatable("lattice.mio_icif.group." + (g.mixed() ? "mixed" : LatticeCategory.values()[g.kind()].name().toLowerCase(Locale.ROOT)), g.count());
            words.add(Tag.small("group " + Math.floorDiv((int) g.x(), 16) + " " + Math.floorDiv((int) g.y(), 16) + " " + Math.floorDiv((int) g.z(), 16), at, 30 - Math.min(9, g.standing()), title,
                g.standing() == 0 ? null : Component.translatable("lattice.mio_icif.group.standing", g.standing()), g.standing() == 0 ? Ink.WHITE : Ink.STOP, shown(now, at)));
        }
    }

    /** The one block he looks at, and everything that belongs to it. */
    private static void target(Minecraft mc, Ink ink, List<Tag> words, GridView.@Nullable Frame f, Map<BlockPos, GridSurvey.Hazard> burns, double clock, long now, float open) {
        float k = shown(now, looked.frame().middle());
        if (open <= 0 || k <= 0) return;
        if (looked.cable() != null) { if (f != null && looked.line() < f.lines().size()) words.add(GridLayer.words(f, looked, open, k)); return; }
        BlockPos at = looked.at();
        LatticeReading r = SightPackets.reading(at);
        GridView.Block b = GridLayer.block(f, at);
        GridSurvey.Hazard burn = burns.get(at);
        Machine m = MACHINES.at(at);
        long since = now - lookedSince;
        boolean sneak = mc.player.isShiftKeyDown(), stands = burn != null || (r != null ? r.stands() : m != null && m.stands());
        int stage = since > DEEP_MS || sneak ? 2 : since > ROWS_MS ? 1 : 0, colour = stands ? Ink.STOP : b != null && b.full() ? GridInk.NARROW : Ink.WHITE;
        if (b == null) {
            SightFrame box = looked.frame();
            ink.corners(box.at(ink.ox, ink.oy, ink.oz), box.lo(), box.hi(), k, open, .3F, 2.2F, colour);
        }
        Component name = r != null ? r.name() : mc.level.getBlockState(at).getBlock().getName(), sub = null;
        List<Line> rows = new ArrayList<>();
        LatticeReading.Finding fault = r == null ? null : r.fault();
        if (burn != null) sub = GridLayer.burns(burn);
        else if (fault != null && stage < 2) sub = fault.what();      // later it stands among the reasons, with how sure it is
        else if (r != null && !r.words().getString().isEmpty()) sub = r.words();
        else if (m != null && m.lamp != null) sub = Component.translatable("lattice.mio_icif.state." + m.lamp.name().toLowerCase(Locale.ROOT));
        if (r != null) rows.addAll(ReadingLayer.rows(r, stage, chosen, pending != 0 && now - pending < AGAIN_MS, SightHands.now(mc) == SightHands.FREE));
        else if (b != null && stage > 0) rows.addAll(GridLayer.rows(b));
        words.add(new Tag(looked.key(), beside(mc, looked.frame(), 1), 0, name, sub, stands ? Ink.STOP : SightTags.QUIET, colour, rows, open, k, r == null || stage == 2 ? -1 : (float) since / DEEP_MS, false));
        if (r != null && r.deep() && stage == 2) ReadingLayer.draw(ink, r, k * Curve.glide(Math.min(1, sneak ? 1 : (since - DEEP_MS) / 500F)), clock, words);
    }
}
