// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.builder;

import com.miophas.singularity_iteration.common.builder.BlueprintBuilderBlockEntity;
import com.miophas.singularity_iteration.common.builder.BuilderPlanPackets;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DynamicUniforms;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * 0.1.11.184: the Blueprint Builder's block hologram: every block still to place, drawn as a translucent ghost of itself (as a
 * schematic mod does), without slowing the game on a large blueprint.
 *
 * <h2>How it stays light</h2>
 * <ul>
 *   <li>The plan comes from the server once per version ({@link BuilderPlanPackets}), only for a builder near the player
 *       with its area shown; it is dropped when the builder has not been drawn for {@link #FORGET} ticks.</li>
 *   <li>The ghosts are baked by 16-block sections into vertex buffers on the graphics card; a frame only draws the buffers
 *       of the sections in view and within {@link #MAX_DISTANCE} blocks. The faces between two ghosts, and between a ghost
 *       and a solid block, are left out, so a filled volume costs its outer shell only.</li>
 *   <li>Baking takes at most {@link #BAKE_NANOS} of a frame: a large blueprint appears over a few frames instead of
 *       stopping one.</li>
 *   <li>Only the blocks still to place are drawn (a position with the plan's block, or a block that cannot be replaced,
 *       shows nothing). The client checks {@link #CHECKS_PER_TICK} positions a tick round the plan and re-bakes only a
 *       section whose blocks changed.</li>
 *   <li>The "layer" view draws only the lowest layer with blocks still to place (where the drones work).</li>
 * </ul>
 *
 * <p>0.1.11.185: while the player places the blueprint in the world ({@link BuilderAdjust}) the ghosts are drawn as far ahead
 * as the move asked for, until the new plan arrives. The client asks again after {@link #ASK_GAP} ticks (it was 40).
 *
 * <p>0.1.11.186 (the builder's range limit went, plans may be very large): the ghosts show as far as the render distance (at
 * most {@link #MAX_DISTANCE}); a frame sets the shader up once and gives each section only its offset, as the terrain is
 * drawn (it was a full shader set-up a section); the red of blocks out of range went with the range.
 *
 * <p>0.1.11.187 (a blueprint has no block limit any more): each part of the plan shows as it arrives (the server sends a few
 * a tick); the plan comes bottom layer first, so a section is baked once every block below its top has arrived (it is not
 * baked again for each part). A plan this client's memory cannot hold ({@link #BYTES_PER_BLOCK} a block) shows only its
 * box, with a line over the hotbar.
 */
public final class BuilderGhosts {
    private BuilderGhosts() {}

    /** The view while the area shows (chosen on the builder's screen, this client only). */
    public static final int BLOCKS = 0, LAYER = 1, FRAME = 2;
    public static int mode = BLOCKS;

    static final double MAX_DISTANCE = 512;
    static final long BAKE_NANOS = 2_000_000L;
    static final int CHECKS_PER_TICK = 8192, ASK_GAP = 10, FORGET = 100;
    static final float ALPHA = 0.5F;
    /** 0.1.11.187: what a block of a plan costs this client (positions, states, the index, the sections). */
    static final long BYTES_PER_BLOCK = 96;

    private static final Map<BlockPos, Ghost> GHOSTS = new HashMap<>();
    private static final Map<BlockPos, Long> ASKED = new HashMap<>();
    @Nullable private static ClientLevel lastLevel;
    @Nullable private static BlockStateModelSet lastModels;
    private static long ticks;

    /**
     * A builder's plan on this client: its blocks, which of them are still to place, its baked sections. 0.1.11.187: filled
     * part by part as the parts arrive ({@link #add}); {@link #size} blocks so far.
     */
    static final class Ghost {
        final BlockPos builder;
        final int version, count;
        /** 0.1.11.185: the offset the plan was placed with (the in-world placing draws ahead of it). */
        int[] offset = {0, 0, 0};
        final BitSet received = new BitSet();
        /** 0.1.11.187: the last block's height of each part, and how many parts from the first have all arrived. */
        final int[] lastY;
        int contiguous, frontier = Integer.MIN_VALUE;
        boolean ready, tooLarge;
        int size;
        long[] pos;
        BlockState[] state;
        int[] sectionOf;
        final BitSet missing = new BitSet();
        final Long2IntOpenHashMap index;
        final Long2IntOpenHashMap sectionIndex = new Long2IntOpenHashMap();
        final List<Section> sections = new ArrayList<>();
        int cursor, layer = Integer.MAX_VALUE, passLowest = Integer.MAX_VALUE;
        long seen;

        Ghost(BlockPos builder, int version, int count) {
            this.builder = builder;
            this.version = version;
            this.count = Math.max(0, count);
            long capacity = (long) this.count * BuilderPlanPackets.PER_PART;
            tooLarge = capacity > Integer.MAX_VALUE - 8 || !com.miophas.singularity_iteration.common.builder.Blueprint.affordable(capacity * BYTES_PER_BLOCK);
            int n = tooLarge ? 0 : (int) capacity;
            pos = new long[n];
            state = new BlockState[n];
            sectionOf = new int[n];
            lastY = new int[tooLarge ? 0 : this.count];
            index = new Long2IntOpenHashMap(Math.max(16, Math.min(n, 65536)));
            index.defaultReturnValue(-1);
            sectionIndex.defaultReturnValue(-1);
        }

        /** Adds part {@code p}'s blocks (still to place until checked: the bake checks each block itself). */
        void add(BuilderPlanPackets.Part p) {
            int n = p.blocks();
            if (n == 0 || size + n > pos.length) return;
            for (int k = 0; k < n; k++) {
                BlockPos at = p.pos(k);
                int i = size++;
                pos[i] = at.asLong();
                state[i] = Block.stateById(p.stateId(k));
                index.put(pos[i], i);
                layer = Math.min(layer, at.getY());
                long key = SectionPos.asLong(at.getX() >> 4, at.getY() >> 4, at.getZ() >> 4);
                int s = sectionIndex.get(key);
                if (s < 0) {
                    s = sections.size();
                    sectionIndex.put(key, s);
                    sections.add(new Section(key));
                }
                Section section = sections.get(s);
                section.entries.add(i);
                section.dirty = true;
                sectionOf[i] = s;
                missing.set(i);
            }
            lastY[p.index()] = p.pos(n - 1).getY();
            received.set(p.index());
            while (contiguous < count && received.get(contiguous)) frontier = lastY[contiguous++];
            ready = true;
        }

        /**
         * Whether every block of {@code s} has arrived: all parts have, or the parts in order have reached above its top (the
         * plan comes bottom layer first, so a block lower than the last one arrived is there).
         */
        boolean complete(Section s) { return contiguous >= count || s.sy * 16 + 15 < frontier; }

        void free() {
            for (Section s : sections) s.free();
        }
    }

    /** A 16-block section of a plan: its blocks and its baked ghosts. */
    static final class Section {
        final int sx, sy, sz;
        final IntArrayList entries = new IntArrayList();
        final AABB box;
        @Nullable GpuBuffer mesh;
        int indexCount;
        boolean dirty = true;
        int bakedMode = -1, bakedLayer = Integer.MIN_VALUE;

        Section(long key) {
            sx = SectionPos.x(key); sy = SectionPos.y(key); sz = SectionPos.z(key);
            box = new AABB(sx * 16, sy * 16, sz * 16, sx * 16 + 16, sy * 16 + 16, sz * 16 + 16);
        }

        void free() {
            if (mesh != null) mesh.close();
            mesh = null;
            indexCount = 0;
        }
    }

    // ------------------------------------------------------------------ the plan from the server

    /** Called by the builder's renderer while its area shows: asks for its plan when this client has another version. */
    public static void want(BlueprintBuilderBlockEntity be) {
        BlockPos at = be.getBlockPos().immutable();
        Ghost g = GHOSTS.get(at);
        if (g != null && g.version == be.planVersion()) { g.seen = ticks; return; }
        Long asked = ASKED.get(at);
        if (asked != null && ticks - asked < ASK_GAP) return;
        ASKED.put(at, ticks);
        ClientPacketDistributor.sendToServer(new BuilderPlanPackets.Request(at, be.planVersion()));
    }

    /** A part of a plan from the server: shown at once (0.1.11.187: it waited for the whole plan). */
    public static void accept(BuilderPlanPackets.Part p) {
        BlockPos at = p.builder().immutable();
        Ghost g = GHOSTS.get(at);
        if (g == null || g.version != p.version() || g.count != p.count()) {
            if (g != null) g.free();
            g = new Ghost(at, p.version(), p.count());
            g.offset = p.offset().length == 3 ? p.offset().clone() : g.offset;
            g.seen = ticks;
            GHOSTS.put(at, g);
            var player = Minecraft.getInstance().player;
            if (g.tooLarge && player != null)   // 0.1.11.187: the box shows, the blocks do not
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("gui.siteration.builder.preview.too_large"));
        }
        if (p.count() == 0 || g.tooLarge) { g.ready = true; return; }   // nothing to show
        if (p.index() < 0 || p.index() >= g.count || g.received.get(p.index())) return;
        g.add(p);
    }

    // ------------------------------------------------------------------ checking the world

    /** Whether the plan's block at {@code at} is still to place and can be: the position holds another, replaceable block. */
    static boolean missing(ClientLevel level, BlockPos at, BlockState target) {
        if (!level.isLoaded(at)) return false;
        BlockState now = level.getBlockState(at);
        return now.getBlock() != target.getBlock() && now.canBeReplaced();
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        if (mc.level != lastLevel) { clear(); lastLevel = mc.level; }
        if (mc.level == null || GHOSTS.isEmpty()) return;
        // forget the builders not drawn for a while (out of range, gone, area hidden)
        for (Iterator<Ghost> it = GHOSTS.values().iterator(); it.hasNext(); ) {
            Ghost g = it.next();
            if (ticks - g.seen > FORGET || !(mc.level.getBlockEntity(g.builder) instanceof BlueprintBuilderBlockEntity)) {
                g.free();
                it.remove();
                ASKED.remove(g.builder);
            }
        }
        // check positions round the plans; a change re-bakes its section
        int budget = CHECKS_PER_TICK;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Ghost g : GHOSTS.values()) {
            if (!g.ready || g.size == 0) continue;
            int n = Math.min(budget, g.size);
            budget -= n;
            for (int k = 0; k < n; k++) {
                int i = g.cursor;
                at.set(g.pos[i]);
                boolean miss = missing(mc.level, at, g.state[i]);
                if (miss) g.passLowest = Math.min(g.passLowest, at.getY());
                if (miss != g.missing.get(i)) {
                    g.missing.set(i, miss);
                    g.sections.get(g.sectionOf[i]).dirty = true;
                }
                if (++g.cursor >= g.size) {   // a full pass: the lowest layer with blocks to place
                    g.cursor = 0;
                    g.layer = g.passLowest;
                    g.passLowest = Integer.MAX_VALUE;
                }
            }
            if (budget <= 0) break;
        }
    }

    public static void clear() {
        for (Ghost g : GHOSTS.values()) g.free();
        GHOSTS.clear();
        ASKED.clear();
        lastModels = null;
    }

    // ------------------------------------------------------------------ drawing

    private record VisibleSection(Section section, int[] shift) {}

    public static void render(RenderLevelStageEvent event) {
        if (!(event instanceof RenderLevelStageEvent.AfterTranslucentBlocks) || mode == FRAME || GHOSTS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        BlockStateModelSet models = mc.getModelManager().getBlockStateModelSet();
        if (models != lastModels) {
            for (Ghost g : GHOSTS.values()) {
                for (Section s : g.sections) {
                    s.free();
                    s.dirty = true;
                }
            }
            lastModels = models;
        }
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        var frustum = event.getLevelRenderState().cameraRenderState.cullFrustum;
        double reach = Math.min(MAX_DISTANCE, mc.options.getEffectiveRenderDistance() * 16.0 + 16);   // as far as the terrain shows
        long deadline = System.nanoTime() + BAKE_NANOS;
        List<VisibleSection> draw = new ArrayList<>();
        int maxIndexCount = 0;
        for (Ghost g : GHOSTS.values()) {
            if (!g.ready || g.size == 0 || ticks - g.seen > 2) continue;   // drawn only while the builder's renderer wants it
            int[] d = BuilderAdjust.delta(g.builder, g.offset);
            int[] shift = d == null ? new int[3] : d;   // 0.1.11.185: ahead of the plan while the player moves the blueprint
            for (Section s : g.sections) {
                if (mode == LAYER && (g.layer < s.sy * 16 || g.layer >= s.sy * 16 + 16)) continue;
                AABB box = d == null ? s.box : s.box.move(d[0], d[1], d[2]);
                double cx = (box.minX + box.maxX) * 0.5 - cam.x;
                double cy = (box.minY + box.maxY) * 0.5 - cam.y;
                double cz = (box.minZ + box.maxZ) * 0.5 - cam.z;
                if (cx * cx + cy * cy + cz * cz > reach * reach || !frustum.isVisible(box)) continue;
                boolean stale = s.dirty || s.bakedMode != mode || mode == LAYER && s.bakedLayer != g.layer;
                if (stale && System.nanoTime() < deadline && g.complete(s)) bake(mc.level, g, s, models);
                if (s.bakedMode == mode && s.mesh != null) {
                    draw.add(new VisibleSection(s, shift));
                    maxIndexCount = Math.max(maxIndexCount, s.indexCount);
                }
            }
        }
        if (draw.isEmpty()) return;
        RenderTarget target = ChunkSectionLayerGroup.TRANSLUCENT.outputTarget();
        var atlas = mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS);
        var sequential = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GpuBuffer indices = sequential.getBuffer(maxIndexCount);
        Vector4f color = new Vector4f(1.0F);
        Matrix4f textureMatrix = new Matrix4f();
        DynamicUniforms.Transform[] transforms = new DynamicUniforms.Transform[draw.size()];
        for (int i = 0; i < draw.size(); i++) {
            VisibleSection visible = draw.get(i);
            Section s = visible.section();
            int[] shift = visible.shift();
            Vector3f offset = new Vector3f(
                (float) (s.sx * 16 + shift[0] - cam.x),
                (float) (s.sy * 16 + shift[1] - cam.y),
                (float) (s.sz * 16 + shift[2] - cam.z));
            transforms[i] = new DynamicUniforms.Transform(event.getModelViewMatrix(), color, offset, textureMatrix);
        }
        var uniformSlices = RenderSystem.getDynamicUniforms().writeTransforms(transforms);

        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Blueprint builder hologram", target.getColorTextureView(), OptionalInt.empty(),
                target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(RenderPipelines.TRANSLUCENT_BLOCK);
            RenderSystem.bindDefaultUniforms(pass);
            pass.bindTexture("Sampler0", atlas.getTextureView(), atlas.getSampler());
            pass.bindTexture("Sampler2", mc.gameRenderer.lightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.setIndexBuffer(indices, sequential.type());
            for (int i = 0; i < draw.size(); i++) {
                Section s = draw.get(i).section();
                pass.setUniform("DynamicTransforms", uniformSlices[i]);
                pass.setVertexBuffer(0, s.mesh);
                pass.drawIndexed(0, 0, s.indexCount, 1);
            }
        }
    }

    /** Bakes a section's ghosts (the blocks still to place; in the layer view those of the current layer) into its buffer. */
    static void bake(ClientLevel level, Ghost g, Section s, BlockStateModelSet models) {
        Minecraft mc = Minecraft.getInstance();
        ModelBlockRenderer renderer = new ModelBlockRenderer(mc.options.ambientOcclusion().get(), true, mc.getBlockColors());
        View view = new View(level, g);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        try (ByteBufferBuilder memory = new ByteBufferBuilder(Math.max(4096, s.entries.size() * 192))) {
            BufferBuilder builder = new BufferBuilder(memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
            BlockQuadOutput output = (x, y, z, quad, instance) -> {
                for (int vertex = 0; vertex < 4; vertex++) {
                    var position = quad.position(vertex);
                    long uv = quad.packedUV(vertex);
                    int color = ARGB.multiply(instance.getColor(vertex), quad.bakedColors().color(vertex));
                    builder.addVertex(x + position.x(), y + position.y(), z + position.z())
                        .setColor(tint(color))
                        .setUv(UVPair.unpackU(uv), UVPair.unpackV(uv))
                        .setLight(LightCoordsUtil.FULL_BRIGHT);
                }
            };
            for (int e = 0, n = s.entries.size(); e < n; e++) {
                int i = s.entries.getInt(e);
                at.set(g.pos[i]);
                BlockState state = g.state[i];
                boolean miss = missing(level, at, state);
                g.missing.set(i, miss);
                if (!miss || mode == LAYER && at.getY() != g.layer || state.getRenderShape() != RenderShape.MODEL) continue;
                renderer.tesselateBlock(output, at.getX() - s.sx * 16, at.getY() - s.sy * 16, at.getZ() - s.sz * 16,
                    view, at, state, models.get(state), state.getSeed(at));
            }
            try (MeshData mesh = builder.build()) {
                s.free();
                if (mesh != null) {
                    s.mesh = RenderSystem.getDevice().createBuffer(() -> "Blueprint builder section", GpuBuffer.USAGE_VERTEX,
                        mesh.vertexBuffer());
                    s.indexCount = mesh.drawState().indexCount();
                }
            }
        }
        s.dirty = false;
        s.bakedMode = mode;
        s.bakedLayer = g.layer;
    }

    /** The world as the bake sees it: the ghosts still to place stand where they will be (their shared faces are left out). */
    private record View(ClientLevel level, Ghost g) implements BlockAndTintGetter {
        @Override
        public BlockState getBlockState(BlockPos pos) {
            int i = g.index.get(pos.asLong());
            return i >= 0 && g.missing.get(i) ? g.state[i] : level.getBlockState(pos);
        }

        @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        @Override @Nullable public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public int getHeight() { return level.getHeight(); }
        @Override public int getMinY() { return level.getMinY(); }
        @Override public CardinalLighting cardinalLighting() { return level.cardinalLighting(); }
        @Override public LevelLightEngine getLightEngine() { return level.getLightEngine(); }
        @Override public int getBlockTint(BlockPos pos, ColorResolver resolver) { return level.getBlockTint(pos, resolver); }
        @Override public int getBrightness(LightLayer layer, BlockPos pos) { return 15; }   // ghosts glow evenly
        @Override public int getRawBrightness(BlockPos pos, int amount) { return 15; }
    }

    /** The ghosts' colour: half transparent, a little towards the hologram's cyan, full bright. */
    private static int tint(int argb) {
        int alpha = (int) (ARGB.alpha(argb) * ALPHA);
        int red = (int) (ARGB.red(argb) * 0.82F);
        int green = (int) (ARGB.green(argb) * 0.94F);
        int blue = Math.min(255, (int) (ARGB.blue(argb) * 1.08F) + 10);
        return ARGB.color(alpha, red, green, blue);
    }
}
