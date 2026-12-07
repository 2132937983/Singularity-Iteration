// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import net.minecraft.client.renderer.rendertype.RenderTypes;

import com.miophas.singularity_iteration.common.Singularity_Iteration_Config;
import com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_miner_elc;
import com.miophas.singularity_iteration.common.client.area.AreaPreviewClient;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_area_scanner;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_od_scanner;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_ov_scanner;
import com.miophas.singularity_iteration.common.menu.producer.MinerMenu;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.joml.Matrix4f;

/**
 * 0.1.11.255: the range of a miner as a hologram that follows the ground (it was a yellow and black band one block high,
 * always there). It shows while a wrench or a scanner is held near the machine, while its screen is open, for five seconds
 * after it was placed or its range changed, and as long as the work area preview shows the machine.
 *
 * <p>Miner: amber. Laser lines run from the derrick to stakes at the corners, then the survey line with its ticks and tape.
 * Advanced miner: cyan. A wave runs over the ground, then a curtain with a moving grid and tall corner pillars come up.
 * Both: a frame at the layer that is mined, a faint outline through the ground, hatching where ranges overlap. With "Fast"
 * graphics only the lines, the pillars and the frame. All of it is in coordinates from the block of the machine.
 */
public final class MinerRangeFx {
    private MinerRangeFx() {}

    private static final int SHOWN_TICKS = 100, NEAR = 32, HATCH_DISTANCE = 40, HATCH = 5;
    private static final float FADE_IN = 0.25F, FADE_OUT = 0.45F;
    private static final int AMBER = 0xFFC22E, CYAN = 0x35D6FF, ORANGE = 0xFF7A3C;

    /** What the client remembers of a miner it has drawn. */
    private static final class Entry {
        MinerStateProvider miner;
        boolean basic, on, outdoors;
        float radius = -1, visible;
        double since = -99, last = Double.NaN;
        long seen, heightsUntil;
        final Long2IntOpenHashMap heights = new Long2IntOpenHashMap();

        Entry() { heights.defaultReturnValue(Integer.MIN_VALUE); }
    }

    private static final Map<BlockPos, Entry> ALL = new HashMap<>();
    private static ClientLevel bound;
    private static BlockPos previewAt;
    private static int previewRadius;
    private static long previewUntil;

    /** The slider of a screen: this radius instead of the one the machine has, for a moment. */
    public static void preview(BlockPos at, int radius) {
        previewAt = at;
        previewRadius = radius;
        previewUntil = net.minecraft.util.Util.getMillis() + 250;
    }

    private static boolean holds(LocalPlayer player) {
        return holds(player.getMainHandItem()) || holds(player.getOffhandItem());
    }

    private static boolean holds(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Tags.Items.TOOLS_WRENCH) || stack.getItem() instanceof mio_icif_od_scanner
            || stack.getItem() instanceof mio_icif_ov_scanner || stack.getItem() instanceof mio_icif_area_scanner);
    }

    /** The border stands in for the boxes of the work area preview. */
    public static boolean replacesPreview(BlockPos at) {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && Singularity_Iteration_Config.MINER_RANGE_DISPLAY_ENABLED.get()
            && level.getBlockEntity(at) instanceof MinerStateProvider miner && miner.getMiningRangeRadius() > 0;
    }

    /**
     * 0.1.11.298: whether the range of {@code be} may show this frame (or is fading out): only then does its renderer need the
     * large box round the whole range and drawing while the machine is off screen. The rest of the time every miner was
     * drawn wherever the camera looked, out to 256 blocks.
     */
    public static boolean mayShow(BlockEntity be) {
        if (!(be instanceof MinerStateProvider miner) || !(be.getLevel() instanceof ClientLevel level)
            || !Singularity_Iteration_Config.MINER_RANGE_DISPLAY_ENABLED.get()) return false;
        BlockPos at = be.getBlockPos();
        Entry entry = bound == level ? ALL.get(at) : null;
        if (entry != null && entry.visible > 0) return true;
        if (at.equals(previewAt) && net.minecraft.util.Util.getMillis() < previewUntil) return true;
        int radius = miner.getMiningRangeRadius();
        if (radius <= 0) return false;
        if (wanted(level, at, miner, radius)) return true;
        // another range that shows may bring this one up faintly
        for (var other : ALL.values()) if (other.on) return true;
        return false;
    }

    private static boolean wanted(ClientLevel level, BlockPos at, MinerStateProvider miner, int radius) {
        if (radius <= 0 || !Singularity_Iteration_Config.MINER_RANGE_DISPLAY_ENABLED.get()) return false;
        long age = level.getGameTime() - miner.rangeShownAt();
        if (age >= 0 && age < SHOWN_TICKS || AreaPreviewClient.isShown(at)) return true;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;
        if (player.containerMenu instanceof MinerMenu menu && menu.reading(MinerStateProvider.POS_X) == at.getX()
            && menu.reading(MinerStateProvider.TOP) + 1 == at.getY() && menu.reading(MinerStateProvider.POS_Z) == at.getZ()) return true;
        return Math.abs(player.getX() - at.getX()) <= radius + NEAR && Math.abs(player.getZ() - at.getZ()) <= radius + NEAR && holds(player);
    }

    private static boolean overlap(BlockPos a, float ra, BlockPos b, float rb) {
        return Math.abs(a.getX() - b.getX()) < ra + rb + 1 && Math.abs(a.getZ() - b.getZ()) < ra + rb + 1;
    }

    /** Draws the range of {@code be}; the pose is at its block. */
    public static void render(BlockEntity be, MinerStateProvider miner, float partial, PoseStack pose, MultiBufferSource buffers) {
        if (!(be.getLevel() instanceof ClientLevel level)) return;
        if (bound != level) { ALL.clear(); bound = level; }
        BlockPos at = be.getBlockPos();
        long tick = level.getGameTime();
        if (tick % 100 == 0) ALL.entrySet().removeIf(e -> tick - e.getValue().seen > 100 || !(level.getBlockEntity(e.getKey()) instanceof MinerStateProvider));
        Entry entry = ALL.computeIfAbsent(at.immutable(), p -> new Entry());
        entry.miner = miner;
        entry.basic = miner instanceof mio_icif_miner_elc;
        entry.seen = tick;
        double now = (tick + partial) / 20.0;
        float dt = Double.isNaN(entry.last) ? 0 : (float) Mth.clamp(now - entry.last, 0, 0.25);
        entry.last = now;

        boolean preview = at.equals(previewAt) && net.minecraft.util.Util.getMillis() < previewUntil;
        int radius = preview ? previewRadius : miner.getMiningRangeRadius();
        boolean on = preview || wanted(level, at, miner, radius);
        // another range that shows and overlaps this one brings it up faintly
        float target = on ? 1 : 0;
        if (!on && radius > 0)
            for (var other : ALL.entrySet())
                if (other.getValue().on && other.getValue().visible > 0.5F && !other.getKey().equals(at)
                    && overlap(at, radius, other.getKey(), other.getValue().radius)) { target = 0.4F; break; }
        if (!Singularity_Iteration_Config.MINER_RANGE_DISPLAY_ENABLED.get()) target = 0;
        if (on && !entry.on && entry.visible < 0.05F) entry.since = now;
        entry.on = on;
        entry.visible = entry.visible < target ? Math.min(target, entry.visible + dt / FADE_IN) : Math.max(target, entry.visible - dt / FADE_OUT);
        if (radius > 0) {
            if (entry.radius < 0 || entry.visible <= 0) entry.radius = radius;
            else if (Math.abs(radius - entry.radius) < 0.03F) entry.radius = radius;
            else entry.radius += (radius - entry.radius) * Math.min(1, dt * 9);
        }
        if (tick >= entry.heightsUntil || entry.heightsUntil - tick > 60) {
            entry.heights.clear();
            entry.heightsUntil = tick + 60;
            entry.outdoors = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) <= at.getY() + 6;
        }
        if (entry.visible <= 0.004F || entry.radius <= 0) return;
        new Frame(level, at, entry, now, level.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.SKY_LIGHT_FACTOR, at), pose, buffers).draw();
    }

    /**
     * 0.1.11.256: a ring of light on the ground round a scanning machine, {@code t} 0 at the machine to 1 at the corners.
     * Only after {@link #render} in the same frame, which finds the ground.
     */
    static void ring(BlockEntity be, float t, float strength, float partial, PoseStack pose, MultiBufferSource buffers) {
        Entry entry = ALL.get(be.getBlockPos());
        if (entry == null || entry.radius <= 0 || !(be.getLevel() instanceof ClientLevel level)) return;
        Frame frame = new Frame(level, be.getBlockPos(), entry, entry.last, level.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.SKY_LIGHT_FACTOR, be.getBlockPos()), pose, buffers);
        float r = t * frame.edge * 1.45F;
        frame.ring(SiFxBuffers.translucent(buffers), r, strength);
        if (frame.day < 0.95F) frame.ring(SiFxBuffers.glow(buffers), r, strength * 0.6F * (1 - frame.day));
    }

    /** 0 in the dark to 1 in full daylight, for a machine that was drawn. */
    static float day(BlockEntity be, float partial) {
        Entry entry = ALL.get(be.getBlockPos());
        return entry != null && entry.outdoors && be.getLevel() instanceof ClientLevel level ? Mth.clamp((level.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.SKY_LIGHT_FACTOR, be.getBlockPos()) - 0.2F) / 0.8F, 0, 1) : 0;
    }

    /**
     * The block above the ground at a column: under the open sky the surface without its trees, else the floor nearest to
     * the height of the machine (in a cave, or below the roof of the Nether).
     */
    private static int surface(ClientLevel level, BlockPos machine, boolean outdoors, int x, int z) {
        if (!level.hasChunk(x >> 4, z >> 4)) return machine.getY();
        var pos = new BlockPos.MutableBlockPos();
        int y;
        if (outdoors) {
            y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            for (int i = 0; i < 40 && y > level.getMinY(); i++, y--) {
                BlockState below = level.getBlockState(pos.set(x, y - 1, z));
                if (!below.is(BlockTags.LEAVES) && !below.is(BlockTags.LOGS) && (below.blocksMotion() || !below.getFluidState().isEmpty())) break;
            }
            return y;
        }
        y = machine.getY();
        if (level.getBlockState(pos.set(x, y, z)).blocksMotion()) {
            for (int i = 1; i <= 24; i++) if (!level.getBlockState(pos.set(x, y + i, z)).blocksMotion()) return y + i;
            return y;
        }
        for (int i = 1; i <= 24; i++) if (level.getBlockState(pos.set(x, y - i, z)).blocksMotion()) return y - i + 1;
        return y;
    }

    /** One machine in one frame. */
    private static final class Frame {
        final ClientLevel level;
        final BlockPos at;
        final Entry entry;
        final Matrix4f m;
        final MultiBufferSource buffers;
        final Vec3 camera;
        final double now;
        final boolean full, basic;
        final int colour;
        final float edge, visible, shown, reach, age, high;
        /** 0 in the dark to 1 in full daylight: light on light does not show, so by day it is drawn as colour. */
        final float day;

        Frame(ClientLevel level, BlockPos at, Entry entry, double now, float sky, PoseStack pose, MultiBufferSource buffers) {
            this.level = level; this.at = at; this.entry = entry; this.now = now; this.buffers = buffers;
            m = pose.last().pose();
            camera = Minecraft.getInstance().gameRenderer.getMainCamera().position().subtract(at.getX(), at.getY(), at.getZ());
            full = Minecraft.getInstance().options.graphicsPreset().get() != GraphicsPreset.FAST && entry.on;
            basic = entry.basic;
            colour = basic ? AMBER : CYAN;
            edge = entry.radius + 0.5F;
            visible = entry.visible;
            age = (float) (now - entry.since);
            reach = !full ? 0 : basic ? 0.55F : 1.25F;
            shown = Mth.clamp((age - reach) / (!full ? 0.2F : basic ? 0.95F : 0.55F), 0, 1);
            high = basic ? 1.7F + Mth.clamp(edge * 0.08F, 0.4F, 1.2F) : Mth.clamp(edge * 0.16F, 3, 9);
            day = entry.outdoors ? Mth.clamp((sky - 0.2F) / 0.8F, 0, 1) : 0;
        }

        /** The ground at a block (from the machine), from the bottom of the machine. */
        float ground(int x, int z) {
            long key = BlockPos.asLong(x, 0, z);
            int y = entry.heights.get(key);
            if (y == Integer.MIN_VALUE) {
                y = surface(level, at, entry.outdoors, at.getX() + x, at.getZ() + z) - at.getY();
                entry.heights.put(key, y);
            }
            return y;
        }

        void draw() {
            VertexConsumer solid = SiFxBuffers.translucent(buffers);
            if (entry.on) hatch(solid);
            if (shown > 0) border(solid, 1);
            if (full) { wave(solid); if (basic) rays(solid); }
            corners(solid, 1);
            layer(solid, 1);
            // by night the same light once more, added
            float extra = full ? 1 - day : 0;
            if (extra > 0.05F) {
                VertexConsumer glow = SiFxBuffers.glow(buffers);
                if (shown > 0) border(glow, 0.5F * extra);
                corners(glow, 0.6F * extra);
                layer(glow, 0.5F * extra);
            }
            if (!IrisCompat.shaderPackInUse() && entry.on) {
                VertexConsumer through = buffers.getBuffer(SiRenderTypes.XRAY_FILL);
                if (shown > 0) outline(through, 0.16F);
                // only for who is below: from above it looks like a second border in the wrong place
                if (camera.y < 0) layer(through, 0.28F);
            }
        }

        // ------------------------------------------------------------------ the border

        /** A stretch of the border: one block or a part of it. */
        private interface Piece {
            /** From (x0, z0) to (x1, z1) on the ground at {@code y}; {@code along} from the first corner, {@code corner} from the nearest, {@code step} up from the piece before. */
            void draw(float x0, float z0, float x1, float z1, float y, float along, float corner, float step);
        }

        void pieces(Piece piece) {
            float c = 0.5F;
            for (int side = 0; side < 4; side++) {
                float last = Float.NaN, from = -edge;
                while (from < edge - 1e-3F) {
                    // blocks end at whole numbers: in coordinates from the middle at halves
                    float to = Math.min(edge, (float) Math.floor(from + c + 1e-3F) + 1 - c), mid = (from + to) / 2;
                    float x0 = sideX(side, from), z0 = sideZ(side, from), x1 = sideX(side, to), z1 = sideZ(side, to);
                    float mx = sideX(side, mid), mz = sideZ(side, mid), ox = side == 1 ? 0.3F : side == 3 ? -0.3F : 0, oz = side == 0 ? -0.3F : side == 2 ? 0.3F : 0;
                    float y = Math.max(ground(Mth.floor(mx + c + ox), Mth.floor(mz + c + oz)), ground(Mth.floor(mx + c - ox), Mth.floor(mz + c - oz))) + 0.04F;
                    piece.draw(x0 + c, z0 + c, x1 + c, z1 + c, y, side * 2 * edge + from + edge, edge - Math.abs(mid), Float.isNaN(last) ? 0 : y - last);
                    last = y;
                    from = to;
                }
            }
        }

        float sideX(int side, float u) { return switch (side) { case 0 -> u; case 1 -> edge; case 2 -> -u; default -> -edge; }; }
        float sideZ(int side, float u) { return switch (side) { case 0 -> -edge; case 1 -> u; case 2 -> edge; default -> -u; }; }

        /** Thicker far away, so that the line stays as thick on the screen. */
        float thick(float x, float y, float z) {
            return Mth.clamp((float) Math.sqrt(camera.distanceToSqr(x, y, z)) * 0.0045F, 0.07F, 0.5F);
        }

        boolean revealed(float corner) { return !basic || corner <= shown * edge + 0.5F; }

        void border(VertexConsumer vc, float strength) {
            float a = visible * strength, up = basic ? 1 : shown, time = (float) (now % 1000);
            pieces((x0, z0, x1, z1, y, along, corner, step) -> {
                if (!revealed(corner)) return;
                float w = thick(x0, y, z0), run = Mth.frac(along / 14 - time * (basic ? 0.28F : 0.4F)), flow = (float) Math.pow(run, 14);
                // the line, with light running along it
                wall(vc, x0, z0, x1, z1, y, y + w, colour, a * 0.95F, a * 0.95F, 0.15F + 0.75F * flow);
                if (Math.abs(step) > 0.01F) {
                    float dx = (x1 - x0) * w * 0.5F / Math.max(0.05F, Math.abs(x1 - x0) + Math.abs(z1 - z0)), dz = (z1 - z0) * w * 0.5F / Math.max(0.05F, Math.abs(x1 - x0) + Math.abs(z1 - z0));
                    wall(vc, x0 - dx, z0 - dz, x0 + dx, z0 + dz, Math.min(y, y - step), Math.max(y, y - step) + w, colour, a * 0.8F, a * 0.8F, 0.15F);
                }
                if (!full) return;
                // light on the ground on both sides, each on its own ground
                float nx = -(z1 - z0), nz = x1 - x0, len = Math.max(0.05F, (float) Math.sqrt(nx * nx + nz * nz)), reachOut = Math.max(1, w * 5);
                for (int s = -1; s <= 1; s += 2) {
                    float gx = nx / len * reachOut * s, gz = nz / len * reachOut * s;
                    float gy = ground(Mth.floor((x0 + x1) / 2 + nx / len * 0.3F * s), Mth.floor((z0 + z1) / 2 + nz / len * 0.3F * s)) + 0.04F;
                    quad(vc, x0, gy, z0, x1, gy, z1, x1 + gx, gy, z1 + gz, x0 + gx, gy, z0 + gz, colour, a * 0.42F, 0, 0.1F);
                }
                if (basic) {
                    wall(vc, x0, z0, x1, z1, y + w, y + high, colour, a * 0.2F, 0, 0);
                    wall(vc, x0, z0, x1, z1, y + 1.3F, y + 1.3F + w * 0.6F, colour, a * 0.55F, a * 0.55F, 0.1F);   // the tape
                    boolean big = Math.floorMod(Math.round(along), 8) == 0;
                    post(vc, x0, z0, x1, z1, y, big ? 1.3F : 0.45F, w * 0.6F, a * 0.8F);
                } else {
                    float h = high * up, wave = 0.5F + 0.5F * Mth.sin(along * 0.22F + time * 1.3F);
                    wall(vc, x0, z0, x1, z1, y + w, y + h, colour, a * (0.3F + 0.3F * flow), 0, 0);
                    if (Math.floorMod(Math.round(along), 2) == 0) post(vc, x0, z0, x1, z1, y, h * 0.8F, w * 0.5F, a * (0.2F + 0.3F * wave));
                    float gap = 1.5F, first = Mth.frac(time * 0.22F) * gap;
                    for (float gy = first; gy < h * 0.85F; gy += gap) {
                        float fade = 1 - gy / h;
                        wall(vc, x0, z0, x1, z1, y + gy, y + gy + w * 0.4F, colour, a * 0.6F * fade * (0.5F + 0.5F * wave), a * 0.6F * fade * (0.5F + 0.5F * wave), 0.1F);
                    }
                    if (shown < 1) wall(vc, x0, z0, x1, z1, y + h, y + h + w, colour, a, a, 0.6F);   // the front as it comes up
                }
            });
        }

        void post(VertexConsumer vc, float x0, float z0, float x1, float z1, float y, float h, float w, float a) {
            float len = Math.max(0.05F, (float) Math.sqrt((x1 - x0) * (x1 - x0) + (z1 - z0) * (z1 - z0))), dx = (x1 - x0) / len * w / 2, dz = (z1 - z0) / len * w / 2;
            wall(vc, x0 - dx, z0 - dz, x0 + dx, z0 + dz, y, y + h, colour, a, basic ? a : 0, 0.15F);
        }

        /** Only the line, for the part of it behind the ground. */
        void outline(VertexConsumer vc, float strength) {
            float a = visible * strength;
            pieces((x0, z0, x1, z1, y, along, corner, step) -> {
                if (revealed(corner)) wall(vc, x0, z0, x1, z1, y, y + thick(x0, y, z0), colour, a, a, 0.2F);
            });
        }

        // ------------------------------------------------------------------ how it comes up

        /** Advanced miner: the ring of the wave, as it runs over the ground. */
        void wave(VertexConsumer vc) {
            if (basic || age > reach + 0.7F) return;
            ring(vc, Math.min(1, age / reach) * edge * 1.45F, visible * Mth.clamp(1 - (age - reach) / 0.7F, 0, 1));
        }

        void ring(VertexConsumer vc, float r, float a) {
            int n = Math.clamp((int) (r * 3), 40, 144);
            float px = 0, pz = 0, py = 0;
            boolean before = false;
            for (int i = 0; i <= n; i++) {
                double angle = 2 * Math.PI * i / n;
                float x = r * (float) Math.cos(angle), z = r * (float) Math.sin(angle);
                boolean in = Math.abs(x) < edge && Math.abs(z) < edge;
                float y = in ? ground(Mth.floor(x + 0.5F), Mth.floor(z + 0.5F)) + 0.05F : 0;
                if (in && before) {
                    float k = Math.max(0, 1 - 2.5F / Math.max(0.1F, r)), w = thick(x, y, z);
                    quad(vc, px + 0.5F, py, pz + 0.5F, x + 0.5F, y, z + 0.5F, x + 0.5F, y + 2.2F, z + 0.5F, px + 0.5F, py + 2.2F, pz + 0.5F, colour, a * 0.6F, 0, 0.3F);
                    quad(vc, px + 0.5F, py, pz + 0.5F, x + 0.5F, y, z + 0.5F, x + 0.5F, y + w, z + 0.5F, px + 0.5F, py + w, pz + 0.5F, colour, a, a, 0.7F);
                    quad(vc, px + 0.5F, py, pz + 0.5F, x + 0.5F, y, z + 0.5F, x * k + 0.5F, y, z * k + 0.5F, px * k + 0.5F, py, pz * k + 0.5F, colour, a * 0.5F, 0, 0.2F);
                }
                px = x; pz = z; py = y; before = in;
            }
        }

        /** Miner: laser lines from the derrick to the stakes. */
        void rays(VertexConsumer vc) {
            float a = visible * 0.9F * Mth.clamp(1 - (age - reach - 0.95F) / 0.5F, 0, 1);
            if (a <= 0) return;
            float far = Mth.clamp(age / reach, 0, 1);
            far = far * far * (3 - 2 * far);
            for (int k = 0; k < 4; k++) {
                float x = cornerX(k), z = cornerZ(k), y = cornerY(k) + stake() - 0.1F;
                float ex = 0.5F + (x - 0.5F) * far, ey = 2.9F + (y - 2.9F) * far, ez = 0.5F + (z - 0.5F) * far, w = thick(ex, ey, ez) * 0.6F;
                quad(vc, 0.5F, 2.9F, 0.5F, ex, ey, ez, ex, ey + w, ez, 0.5F, 2.9F + w, 0.5F, colour, a, a, 0.5F);
                float len = Math.max(0.1F, (float) Math.hypot(ex - 0.5F, ez - 0.5F)), sx = -(ez - 0.5F) / len * w / 2, sz = (ex - 0.5F) / len * w / 2;
                quad(vc, 0.5F - sx, 2.9F, 0.5F - sz, ex - sx, ey, ez - sz, ex + sx, ey, ez + sz, 0.5F + sx, 2.9F, 0.5F + sz, colour, a, a, 0.5F);
            }
        }

        // ------------------------------------------------------------------ corners and the layer

        float cornerX(int k) { return 0.5F + (k == 0 || k == 3 ? -edge : edge); }
        float cornerZ(int k) { return 0.5F + (k < 2 ? -edge : edge); }
        float cornerY(int k) {
            return ground(Mth.floor(cornerX(k) + (k == 0 || k == 3 ? 0.4F : -0.4F)), Mth.floor(cornerZ(k) + (k < 2 ? 0.4F : -0.4F)));
        }
        float stake() { return Mth.clamp(edge * 0.09F, 1.4F, 2.4F); }

        void corners(VertexConsumer vc, float strength) {
            float a = visible * strength, grown = full ? Mth.clamp((age - reach * 0.75F) / 0.25F, 0, 1) : 1;
            float tall = (basic ? Mth.clamp(edge * 0.6F, 3, 7) : Mth.clamp(edge * 0.62F, 8, 34)) * shown * (entry.on ? 1 : 0.5F);
            for (int k = 0; k < 4; k++) {
                float x = cornerX(k), z = cornerZ(k), y = cornerY(k);
                float w = Math.max(basic ? 0.3F : 0.8F, thick(x, y, z) * (basic ? 2.5F : 4));
                if (basic && strength >= 1 && grown > 0) {
                    float h = stake() * grown, s = h * 0.06F;
                    for (int j = 0; j < 6; j++) box(vc, x - s, y + h * j / 6, z - s, x + s, y + h * (j + 1) / 6, z + s, j % 2 == 0 ? 0xF0C62E : 0x2B2F34, a * 0.95F);
                }
                if (tall > 0.1F) beam(vc, x, y, z, tall, w, a * 0.85F);
                // down to the bottom of the world, for who is below
                if (entry.on && camera.y < y - 1) beam(vc, x, y, z, level.getMinY() - at.getY() - y, w * 0.5F, a * 0.5F);
            }
        }

        /** A pillar of light that faces the camera, gone at its end. */
        void beam(VertexConsumer vc, float x, float y, float z, float tall, float w, float a) {
            double dx = camera.x - x, dz = camera.z - z, len = Math.max(0.01, Math.hypot(dx, dz));
            float sx = (float) (-dz / len) * w / 2, sz = (float) (dx / len) * w / 2, top = y + tall;
            int mid = mix(colour, 0.6F);
            for (int s = -1; s <= 1; s += 2) {
                vertex(vc, x, y, z, mid, a);
                vertex(vc, x + sx * s, y, z + sz * s, colour, 0);
                vertex(vc, x + sx * s, top, z + sz * s, colour, 0);
                vertex(vc, x, top, z, mid, 0);
            }
            float c = 0.22F;
            vertex(vc, x - sx * c, y, z - sz * c, mid, a);
            vertex(vc, x + sx * c, y, z + sz * c, mid, a);
            vertex(vc, x + sx * c, top, z + sz * c, mid, 0);
            vertex(vc, x - sx * c, top, z - sz * c, mid, 0);
        }

        /** A frame round the layer that is mined. */
        void layer(VertexConsumer vc, float strength) {
            int mined = entry.miner.minedLayer();
            if (mined == Integer.MIN_VALUE || mined < level.getMinY() || !entry.on) return;
            float y = mined + 0.5F - at.getY(), a = visible * strength * shown, lo = 0.5F - edge, hi = 0.5F + edge;
            float w = Mth.clamp((float) Math.abs(camera.y - y) * 0.004F, 0.08F, 0.4F);
            float pulse = 0.75F + 0.25F * Mth.sin((float) (now % 1000) * 4);
            for (int k = 0; k < 4; k++) {
                boolean alongX = k < 2;
                float fixed = k % 2 == 0 ? lo : hi;
                if (alongX) box(vc, lo, y - w / 2, fixed - w / 2, hi, y + w / 2, fixed + w / 2, mix(colour, 0.35F), a * 0.8F * pulse);
                else box(vc, fixed - w / 2, y - w / 2, lo, fixed + w / 2, y + w / 2, hi, mix(colour, 0.35F), a * 0.8F * pulse);
            }
        }

        /** Orange stripes on the ground where another range that shows overlaps this one. Each pair is drawn once. */
        void hatch(VertexConsumer vc) {
            for (var other : ALL.entrySet()) {
                Entry o = other.getValue();
                BlockPos q = other.getKey();
                if (o == entry || o.visible < 0.05F || o.radius <= 0 || Math.abs(q.getY() - at.getY()) > 48 || !overlap(at, entry.radius, q, o.radius)
                    || o.on && q.asLong() < at.asLong()) continue;
                int ox = q.getX() - at.getX(), oz = q.getZ() - at.getZ(), r = Math.round(entry.radius), s = Math.round(o.radius);
                int x0 = Math.max(Math.max(-r, ox - s), Mth.floor(camera.x) - HATCH_DISTANCE), x1 = Math.min(Math.min(r, ox + s), Mth.floor(camera.x) + HATCH_DISTANCE);
                int z0 = Math.max(Math.max(-r, oz - s), Mth.floor(camera.z) - HATCH_DISTANCE), z1 = Math.min(Math.min(r, oz + s), Mth.floor(camera.z) + HATCH_DISTANCE);
                float a = 0.5F * Math.min(visible, o.visible / 0.4F) * shown;
                for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                    if (Math.floorMod(x + z + at.getX() + at.getZ(), HATCH) > 1) continue;
                    float y = ground(x, z) + 0.03F;
                    quad(vc, x, y, z, x, y, z + 1, x + 1, y, z + 1, x + 1, y, z, ORANGE, a, a, 0);
                }
            }
        }

        // ------------------------------------------------------------------ vertices

        static int mix(int rgb, float white) {
            int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            return (int) (r + (255 - r) * white) << 16 | (int) (g + (255 - g) * white) << 8 | (int) (b + (255 - b) * white);
        }

        void vertex(VertexConsumer vc, float x, float y, float z, int rgb, float a) {
            vc.addVertex(m, x, y, z).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) (255 * Mth.clamp(a, 0, 1)));
        }

        /** Four corners in turn; the first two with one alpha, the last two with the other. */
        void quad(VertexConsumer vc, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
                  float dx, float dy, float dz, int rgb, float a0, float a1, float white) {
            int c = white > 0 ? mix(rgb, white) : rgb;
            vertex(vc, ax, ay, az, c, a0);
            vertex(vc, bx, by, bz, c, a0);
            vertex(vc, cx, cy, cz, c, a1);
            vertex(vc, dx, dy, dz, c, a1);
        }

        void wall(VertexConsumer vc, float x0, float z0, float x1, float z1, float y0, float y1, int rgb, float a0, float a1, float white) {
            if (y1 > y0) quad(vc, x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0, rgb, a0, a1, white);
        }

        void box(VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, float a) {
            wall(vc, x0, z0, x1, z0, y0, y1, rgb, a, a, 0);
            wall(vc, x1, z0, x1, z1, y0, y1, rgb, a, a, 0);
            wall(vc, x1, z1, x0, z1, y0, y1, rgb, a, a, 0);
            wall(vc, x0, z1, x0, z0, y0, y1, rgb, a, a, 0);
            quad(vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, rgb, a, a, 0);
            quad(vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, rgb, a, a, 0);
        }
    }
}
