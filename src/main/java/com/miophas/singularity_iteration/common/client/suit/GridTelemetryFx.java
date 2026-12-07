// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.menu.tool.MeterHudPacket;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.core.api.energy.ICableEnergyNode;
import com.miophas.singularity_iteration.core.api.energy.IColoredEnergyTile;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * 0.1.11.333 (quantum module look, grid telemetry and the deflector sounds, all as recommended in the demo). The reading
 * card in the HUD stays as it was.
 *
 * <ul>
 *   <li><b>Reading pulse</b> (own): each reading of the block in view (every half second) sends a yellow front out along
 *   the cables connected to it, up the stubs of the machines it reaches; it fades out over {@link #REACH_MK1} blocks
 *   ({@link #REACH_MK2} with Mk.II). Brighter with more EU flowing, faint without. The cables come from a walk of the
 *   client's own block entities (the same links as the server walk: blocked faces and colours count).</li>
 *   <li><b>Over-voltage</b> (the card's OVER): the box flickers red, thin arcs leave the face to the cable, the pulse runs
 *   red, and a broken crackle sounds.</li>
 *   <li><b>Mk.II</b>: gold corner marks round the box.</li>
 *   <li><b>Visor scan</b> (server {@code FX_TELEMETRY_SCAN}, everyone near): when a wearer picks up a new block, a faint
 *   yellow beam runs from the visor and a line sweeps down the block face (0.3 s). The own one only in third person.</li>
 *   <li>Sounds (own): a light beep at a new block, the crackle while it is over.</li>
 *   <li><b>Deflector break</b> (server {@code FX_SHIELD_BREAK}, everyone near): a low glass break with a falling beacon
 *   tone. The refill sounds are in {@link ShieldHud}.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class GridTelemetryFx {
    private GridTelemetryFx() {}

    static final int YELLOW = SuitModuleType.GRID_TELEMETRY.color(), RED = 0xFF5A4D, GOLD = 0xFFC94D;
    /** Blocks a pulse runs along the cable; blocks per tick; ticks of the visor scan. */
    static final int REACH_MK1 = 24, REACH_MK2 = 36, SCAN_TICKS = 6, MAX_CELLS = 768;
    static final float PULSE_SPEED = 1.5F;

    /** One block of the walk: its parent (the block it was reached from), its depth, whether it is a machine. */
    record Cell(BlockPos pos, BlockPos parent, int depth, boolean device) { }

    private record Scan(int entity, BlockPos pos, long born) { }

    private static final List<Cell> CELLS = new ArrayList<>();
    private static final List<Long> PULSES = new ArrayList<>();
    private static final List<Scan> SCANS = new ArrayList<>();
    private static BlockPos walkedFor, beepedFor;
    private static long walkedAt;
    private static MeterHudPacket.Reply seen;
    private static ClientLevel of;
    private static final RandomSource RANDOM = RandomSource.create();

    private static void level(ClientLevel level) {
        if (level == of) return;
        CELLS.clear(); PULSES.clear(); SCANS.clear(); walkedFor = beepedFor = null; seen = null; of = level;
    }

    static float strength() {
        return FcsClientConfig.quantumFx();
    }

    /** The reading of the block in view, or null. */
    static MeterHudPacket.Reply reading() {
        BlockPos pos = FcsClient.telemetryPos();
        MeterHudPacket.Reply r = MeterHudPacket.latest();
        return pos == null || r == null || !r.pos().equals(pos) ? null : r;
    }

    static boolean over(MeterHudPacket.Reply r) {
        return r.ratedPacket() > 0 && r.voltage() > r.ratedPacket();
    }

    static int tier(Minecraft mc) {
        return mc.player == null ? 1 : SuitModules.tier(mc.player, SuitModuleType.GRID_TELEMETRY);
    }

    // ------------------------------------------------------------------ events from the server

    /** {@code FX_TELEMETRY_SCAN} of {@code fx.entityId()}. */
    public static void scan(NanoPackets.Fx fx, boolean self) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        level(level);
        if (SCANS.size() > 32) SCANS.remove(0);
        SCANS.add(new Scan(fx.entityId(), BlockPos.containing(fx.x(), fx.y(), fx.z()), level.getGameTime()));
    }

    /** {@code FX_SHIELD_BREAK} of {@code fx.entityId()}: a low glass break and a falling beacon tone, where it broke. */
    public static void shieldBreak(NanoPackets.Fx fx, boolean self) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Entity e = level.getEntity(fx.entityId());
        double x = e == null ? fx.x() : e.getX(), y = e == null ? fx.y() + 1 : e.getY() + e.getBbHeight() * 0.55, z = e == null ? fx.z() : e.getZ();
        level.playLocalSound(x, y, z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8F, 0.55F, false);
        level.playLocalSound(x, y, z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.55F, 1.25F, false);
    }

    // ------------------------------------------------------------------ tick

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        level(level);
        long now = level.getGameTime();
        SCANS.removeIf(s -> now - s.born > SCAN_TICKS || s.born > now);
        BlockPos pos = FcsClient.telemetryPos();
        if (pos == null) {
            if (!CELLS.isEmpty()) CELLS.clear();
            PULSES.clear();
            walkedFor = beepedFor = null;
            return;
        }
        int reach = tier(mc) >= 2 ? REACH_MK2 : REACH_MK1;
        if (!pos.equals(walkedFor) || now - walkedAt > 40 || now < walkedAt) {
            walk(level, pos, reach, CELLS);
            walkedFor = pos.immutable();
            walkedAt = now;
            PULSES.clear();
        }
        MeterHudPacket.Reply r = reading();
        if (r != null && r != seen) {
            seen = r;
            PULSES.add(now);
            if (PULSES.size() > 3) PULSES.remove(0);
            if (!pos.equals(beepedFor)) {
                beepedFor = pos.immutable();
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), 1.5F, 0.13F));
            }
        }
        if (r != null && over(r) && RANDOM.nextInt(6) == 0) {
            Vec3 c = pos.getCenter();
            level.playLocalSound(c.x, c.y, c.z, mio_icif_sounds.CORE_DISCHARGE.get(), SoundSource.BLOCKS, 0.09F, 1.8F + RANDOM.nextFloat() * 0.3F, false);
        }
    }

    /**
     * The cables (and the machines on them) connected to {@code start}, breadth first up to {@code reach} blocks, as the
     * server walk links them: a cable face that is blocked or a colour that does not match is no link.
     */
    static void walk(ClientLevel level, BlockPos start, int reach, List<Cell> out) {
        out.clear();
        Long2IntOpenHashMap depth = new Long2IntOpenHashMap();
        ArrayDeque<Cell> queue = new ArrayDeque<>();
        BlockEntity origin = level.getBlockEntity(start);
        Cell first = new Cell(start.immutable(), null, 0, !NetworkWalker.isConductor(origin));
        depth.put(start.asLong(), 0);
        out.add(first);
        queue.add(first);
        while (!queue.isEmpty() && out.size() < MAX_CELLS) {
            Cell at = queue.poll();
            if (at.depth >= reach) continue;
            BlockEntity from = level.getBlockEntity(at.pos);
            boolean fromCable = NetworkWalker.isConductor(from);
            if (!fromCable && at.depth > 0) continue;                       // a machine on the way is not walked through
            for (Direction side : Direction.values()) {
                if (from instanceof ICableEnergyNode cable && cable.isDirectionBlocked(side)) continue;
                BlockPos next = at.pos.relative(side);
                if (depth.containsKey(next.asLong()) || !level.isLoaded(next)) continue;
                BlockEntity be = level.getBlockEntity(next);
                if (be == null) continue;
                boolean conductor = NetworkWalker.isConductor(be);
                if (conductor) {
                    if (be instanceof ICableEnergyNode cable && cable.isDirectionBlocked(side.getOpposite())) continue;
                    if ((from instanceof IColoredEnergyTile || be instanceof IColoredEnergyTile) && !IColoredEnergyTile.connects(from, be, side)) continue;
                } else if (!fromCable || !device(be)) {
                    continue;                                                // only a cable reaches a machine
                }
                Cell cell = new Cell(next.immutable(), at.pos, at.depth + 1, !conductor);
                depth.put(next.asLong(), cell.depth);
                out.add(cell);
                if (conductor) queue.add(cell);
            }
        }
    }

    private static boolean device(BlockEntity be) {
        try {
            return NetworkWalker.categorize(be) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ render

    @SubscribeEvent
    static void onRenderLevelAfterTranslucentParticles(RenderLevelStageEvent.AfterTranslucentParticles event) {
        onRenderLevel(event);
    }

    static void onRenderLevel(RenderLevelStageEvent event) {
        if (!(event instanceof RenderLevelStageEvent.AfterTranslucentParticles)) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        float k = strength();
        if (level == null || level != of || k <= 0) return;
        BlockPos pos = FcsClient.telemetryPos();
        if (pos == null && SCANS.isEmpty()) return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partial;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        Matrix4f m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = SiFxBuffers.glow(buffers);
        boolean any = false;
        MeterHudPacket.Reply r = pos == null ? null : reading();
        if (r != null) {
            boolean over = over(r);
            int mk = tier(mc);
            float[] col = FxDraw.rgb(over ? RED : YELLOW);
            float flow = r.throughput() <= 0 ? 0.3F : 0.6F + 0.4F * Math.min(1, (float) Math.log10(r.throughput() + 1) / 4F);
            int reach = mk >= 2 ? REACH_MK2 : REACH_MK1;
            for (long t0 : PULSES) {
                float front = (float) (time - t0) * PULSE_SPEED;
                if (front < 0 || front > reach + 3) continue;
                any |= pulse(vc, m, cam, front, reach, col, flow * k);
            }
            if (over) { flicker(vc, m, cam, pos, time, k); any = true; }
            if (mk >= 2) { corners(vc, m, cam, pos, k); any = true; }
        }
        for (Scan s : SCANS) any |= scanBeam(vc, m, cam, level, mc, s, time, partial, k);
        if (any) SiFxBuffers.endGlow(buffers);
    }

    /** One reading pulse with its front {@code front} blocks out. */
    private static boolean pulse(VertexConsumer vc, Matrix4f m, Vec3 cam, float front, int reach, float[] c, float k) {
        boolean any = false;
        for (Cell cell : CELLS) {
            if (cell.parent == null) continue;
            float fade = Math.max(0, 1 - cell.depth / (float) reach) * k;
            if (fade <= 0) continue;
            Vec3 a = cell.parent.getCenter(), b = cell.pos.getCenter();
            if (cell.device) b = a.add(b.subtract(a).scale(0.55));           // up to the face of the machine
            float off = cell.depth - front;
            float bump = Math.max(0, 1 - Math.abs(off) / 1.6F);
            if (bump > 0) {
                Vec3 ra = a.subtract(cam), rb = b.subtract(cam);
                FxDraw.line(vc, m, ra, rb, Vec3.ZERO, 0.07F, c[0], c[1], c[2], 0.75F * bump * fade);
                if (Math.abs(off) < 0.5F) {
                    FxDraw.disc(vc, m, rb, rb.scale(-1), 0.13F, c[0], c[1], c[2], 0.7F * fade, 10);
                    FxDraw.disc(vc, m, rb, rb.scale(-1), 0.05F, 1F, 1F, 0.95F, 0.9F * fade, 8);
                }
                any = true;
            }
            // the machine it reaches lights its outline for a moment
            if (cell.device && off < 0 && off > -4) {
                box(vc, m, cam, cell.pos, 0.02, 0.03F, c, 0.45F * fade * (1 + off / 4));
                any = true;
            }
        }
        return any;
    }

    /** The box of an over-voltage block: red flicker, arcs from the face to the cable. */
    private static void flicker(VertexConsumer vc, Matrix4f m, Vec3 cam, BlockPos pos, double time, float k) {
        long ph = (long) (time * 1.0);
        float[] red = FxDraw.rgb(RED);
        box(vc, m, cam, pos, 0.03, 0.045F, red, (ph % 3 == 0 ? 0.35F : 0.95F) * k);
        Direction face = Direction.DOWN;
        for (Cell cell : CELLS) {
            if (cell.depth == 1 && !cell.device) {
                BlockPos d = cell.pos.subtract(pos);
                Direction f = Direction.getNearest(d, null);
                if (f != null) face = f;
                break;
            }
        }
        Vec3 n = face.getUnitVec3();
        Vec3 base = pos.getCenter().add(n.scale(0.5)).subtract(cam);
        RandomSource r = RandomSource.create(ph * 31 + pos.asLong());
        Vec3 u = Math.abs(n.y) > 0.5 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0), v = n.cross(u);
        for (int i = 0; i < 2; i++) {
            Vec3 p = base.add(u.scale((r.nextDouble() - 0.5) * 0.4)).add(v.scale((r.nextDouble() - 0.5) * 0.4));
            for (int j = 0; j < 4; j++) {
                Vec3 q = p.add(n.scale(0.08 + r.nextDouble() * 0.08)).add(u.scale((r.nextDouble() - 0.5) * 0.18)).add(v.scale((r.nextDouble() - 0.5) * 0.18));
                FxDraw.line(vc, m, p, q, Vec3.ZERO, 0.025F, 1F, 0.75F, 0.7F, 0.9F * k);
                p = q;
            }
            FxDraw.disc(vc, m, p, p.scale(-1), 0.1F, red[0], red[1], red[2], 0.5F * k, 8);
        }
    }

    /** Mk.II: gold corner marks round the box. */
    private static void corners(VertexConsumer vc, Matrix4f m, Vec3 cam, BlockPos pos, float k) {
        float[] g = FxDraw.rgb(GOLD);
        double e = 0.06, len = 0.24;
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? -e : 1 + e, y = (i & 2) == 0 ? -e : 1 + e, z = (i & 4) == 0 ? -e : 1 + e;
            Vec3 c = new Vec3(pos.getX() + x, pos.getY() + y, pos.getZ() + z).subtract(cam);
            double sx = x < 0.5 ? len : -len, sy = y < 0.5 ? len : -len, sz = z < 0.5 ? len : -len;
            FxDraw.line(vc, m, c, c.add(sx, 0, 0), Vec3.ZERO, 0.035F, g[0], g[1], g[2], 0.95F * k);
            FxDraw.line(vc, m, c, c.add(0, sy, 0), Vec3.ZERO, 0.035F, g[0], g[1], g[2], 0.95F * k);
            FxDraw.line(vc, m, c, c.add(0, 0, sz), Vec3.ZERO, 0.035F, g[0], g[1], g[2], 0.95F * k);
        }
    }

    /** The visor scan of a wearer: a beam from the eye, a line sweeping down the face it looks at. */
    private static boolean scanBeam(VertexConsumer vc, Matrix4f m, Vec3 cam, ClientLevel level, Minecraft mc, Scan s, double time, float partial, float k) {
        float u = (float) ((time - s.born) / SCAN_TICKS);
        if (u < 0 || u > 1) return false;
        Entity e = level.getEntity(s.entity);
        if (e == null || e.isInvisible()) return false;
        if (e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) return false;
        float[] c = FxDraw.rgb(YELLOW);
        Vec3 eye = e.getEyePosition(partial), centre = s.pos.getCenter();
        Vec3 to = eye.subtract(centre);
        // the face towards the wearer
        Direction face = Direction.getApproximateNearest(to.x, to.y * 0.3, to.z);
        Vec3 n = face.getUnitVec3();
        Vec3 side = n.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1.0E-6) side = new Vec3(1, 0, 0);
        side = side.normalize();
        Vec3 facePoint = centre.add(n.scale(0.51));
        float a = (1 - u) * k;
        FxDraw.line(vc, m, eye.subtract(cam), facePoint.subtract(cam), Vec3.ZERO, 0.025F, c[0], c[1], c[2], 0.45F * a);
        Vec3 head = eye.add(facePoint.subtract(eye).scale(Math.min(1, u * 1.6))).subtract(cam);
        FxDraw.disc(vc, m, head, head.scale(-1), 0.12F, c[0], c[1], c[2], 0.8F * a, 10);
        double y = 0.5 - Math.min(1, u * 1.4);
        Vec3 l0 = facePoint.add(side.scale(-0.5)).add(0, y, 0).subtract(cam), l1 = facePoint.add(side.scale(0.5)).add(0, y, 0).subtract(cam);
        FxDraw.line(vc, m, l0, l1, Vec3.ZERO, 0.04F, c[0], c[1], c[2], 0.85F * a);
        return true;
    }

    /** The 12 edges of a block, grown by {@code grow}. */
    private static void box(VertexConsumer vc, Matrix4f m, Vec3 cam, BlockPos pos, double grow, float width, float[] c, float a) {
        if (a <= 0) return;
        double x0 = pos.getX() - grow - cam.x, y0 = pos.getY() - grow - cam.y, z0 = pos.getZ() - grow - cam.z;
        double x1 = x0 + 1 + 2 * grow, y1 = y0 + 1 + 2 * grow, z1 = z0 + 1 + 2 * grow;
        double[][] e = {
            {x0, y0, z0, x1, y0, z0}, {x0, y1, z0, x1, y1, z0}, {x0, y0, z1, x1, y0, z1}, {x0, y1, z1, x1, y1, z1},
            {x0, y0, z0, x0, y1, z0}, {x1, y0, z0, x1, y1, z0}, {x0, y0, z1, x0, y1, z1}, {x1, y0, z1, x1, y1, z1},
            {x0, y0, z0, x0, y0, z1}, {x1, y0, z0, x1, y0, z1}, {x0, y1, z0, x0, y1, z1}, {x1, y1, z0, x1, y1, z1}};
        for (double[] l : e) FxDraw.line(vc, m, l[0], l[1], l[2], l[3], l[4], l[5], Vec3.ZERO, width, c[0], c[1], c[2], a);
    }
}
