// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.machine.mining.AdvancedMinerBlockEntity;
import com.miophas.singularity_iteration.common.client.screen.MinerGroundView;
import com.miophas.singularity_iteration.common.machine.MinerCore;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import java.util.HashMap;
import java.util.WeakHashMap;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;

/**
 * 0.1.11.256 (miner overhaul K5): an advanced miner at work, with the border of its range. Above it a core in three rings
 * turns; {@link MinerCore} has the motion and what the server told. 0.1.11.257 (MN2): the body is the block's own model; the
 * cradle, its lights and the rings are parts drawn here. With two free blocks the cradle is up, else folded.
 * <ul>
 *   <li>Scanning: light on the ground runs out from the machine, a sheet of light goes down through the range, and the ores
 *   it passes flare up and keep an outline in their own colour; purple for what cannot be mined.</li>
 *   <li>Mining: light goes down from the core to the layer, from there to each block; a frame closes round the block, it
 *   breaks up, and its shards go up round the machine into the core.</li>
 * </ul>
 * What is behind the ground shows through it, except with a shader pack. With "Fast" graphics there are no shards, rays and
 * rings on the ground, and only few outlines. Coordinates are in blocks from the middle of the bottom of the machine.
 */
public class AdvancedMinerRenderer extends mio_icif_MinerRangeRenderer<AdvancedMinerBlockEntity> {
    /** Blocks from the core, or from each block, within which they are drawn. */
    private static final int CORE_DISTANCE = 128, MARK_DISTANCE = 48, LOCK_DISTANCE = 80, GHOST_DISTANCE = 40, FAR_DISTANCE = 96;
    private static final int MARKS = 240, FEW_MARKS = 60;
    private static final int CYAN = 0x4FD4FF, PALE = 0xBDF2FF, LOCK = 0x9EEAFF, RED = 0xFF8D80, PURPLE = 0xB06BFF;
    private static final String[] RINGS = {"ring_outer", "ring_middle", "ring_inner"};
    /** Of each ring, in 1/16 of a block: the middle of its band, and half its thickness. */
    private static final float[] RING_MIDDLE = {8.85F, 7.45F, 6.05F}, RING_HALF = {0.8F, 0.7F, 0.6F};
    private static final float U = 1 / 16F, BODY = 12 * U;
    /** The height of the cradle above the body, and of the folded one. */
    private static final float CRADLE = 26 * U, FOLDED = 4 * U;
    private static final Map<String, ModelResourceLocation> MODELS = new HashMap<>();
    static {
        for (String part : new String[]{"cradle_lower", "cradle_upper", "cradle_folded", "lights_raised", "lights_folded", "ring_outer", "ring_middle", "ring_inner"})
            MODELS.put(part, ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "block/producer/advanced_miner/" + part)));
    }

    /** What was looked up for a machine. */
    private static final class Near {
        long checked = -100;   // not Long.MIN_VALUE: the difference would overflow
        int free;
        final List<MinerCore.Mark> marks = new ArrayList<>();
        double sound = -1, particles = -1;

        /** The particles of at most 16 blocks a second and the sound of at most 10 (the server sends neither). */
        void breakUp(Level level, BlockPos machine, MinerCore core, Vec3 camera, double now, boolean full) {
            if (now < sound || now < particles) sound = particles = now - 1;
            for (MinerCore.Lock lock : core.broken(now)) {
                if (camera.distanceToSqr(lock.x(), lock.y() + 0.5, lock.z()) > 32 * 32) continue;
                BlockPos at = machine.offset(lock.x(), lock.y(), lock.z());
                BlockState state = Block.stateById(lock.state());
                if (full && now - particles >= 0.0625) {
                    particles = now;
                    level.addDestroyBlockEffect(at, state);
                }
                if (now - sound < 0.1) continue;
                sound = now;
                var type = state.getSoundType(level, at, null);
                level.playLocalSound(at, type.getBreakSound(), SoundSource.BLOCKS, (type.getVolume() + 1) / 2, type.getPitch() * 0.8F, false);
            }
        }
    }
    private final Map<AdvancedMinerBlockEntity, Near> near = new WeakHashMap<>();

    public AdvancedMinerRenderer(BlockEntityRendererProvider.Context context) { super(context); }

    @Override
    public void render(AdvancedMinerBlockEntity miner, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        super.render(miner, partial, pose, buffers, light, overlay);
        Level level = miner.getLevel();
        if (level == null || IrisCompat.isShadowPass()) return;   // 0.1.11.298: light and glass cast no shadow
        BlockPos pos = miner.getBlockPos();
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        // 0.1.11.298: past FAR_DISTANCE only the light of the shaft: the parts were too small to see and cost the same
        boolean far = camera.lengthSqr() >= FAR_DISTANCE * FAR_DISTANCE;
        boolean full = !far && Minecraft.getInstance().options.graphicsMode().get() != GraphicsStatus.FAST;
        MinerCore core = miner.core();
        long tick = level.getGameTime();
        double now = (tick + partial) / 20.0;
        Near known = near.computeIfAbsent(miner, m -> new Near());
        if (!far && (tick - known.checked >= 10 || tick < known.checked)) {
            known.checked = tick;
            known.free = !free(level, pos.above()) ? 0 : free(level, pos.above(2)) ? 2 : 1;
            findMarks(level, pos, core, camera, known.marks, full ? MARKS : FEW_MARKS);
        }
        core.step(now, known.free);
        known.breakUp(level, pos, core, camera, now, full);

        float scan = core.sheet(), day = MinerRangeFx.day(miner, partial);
        if (full && scan > 0.02F) {
            float turn = (float) (now / 1.8 % 1);
            MinerRangeFx.ring(miner, turn, 0.9F * scan * (1 - turn), partial, pose, buffers);
        }
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        Frame frame = new Frame(level, pos, core, now, pose, buffers, camera, full, day, miner.getMiningRangeRadius() + 0.5F);
        boolean close = camera.distanceToSqr(0, core.height(), 0) < CORE_DISTANCE * CORE_DISTANCE;
        if (close) {
            VertexConsumer parts = buffers.getBuffer(Sheets.cutoutBlockSheet());
            int up = LevelRenderer.getLightColor(level, pos.above());
            frame.cradle(parts, miner.getBlockState(), up);
            if (core.size() > 0) frame.rings(parts, up);
        }
        if (full) frame.ghosts();
        if (close || full) {
            VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(SiRenderTypes.WHITE_TEXTURE));
            if (close && core.size() > 0) frame.ringLights(solid);
            if (full) frame.shards(solid);
        }
        VertexConsumer colour = SiFxBuffers.translucent(buffers);
        frame.light(colour, 1, close);
        // by night the same light once more, added
        if (full && day < 0.95F) frame.light(SiFxBuffers.glow(buffers), 0.6F * (1 - day), close);
        if (!far && !IrisCompat.shaderPackInUse()) frame.through(buffers.getBuffer(SiRenderTypes.XRAY_FILL), known.marks);
        pose.popPose();
    }

    private static boolean free(Level level, BlockPos pos) { return !level.isOutsideBuildHeight(pos) && level.getBlockState(pos).isAir(); }

    /** The outlines nearest to the camera. An ore that is gone loses its outline. */
    private static void findMarks(Level level, BlockPos machine, MinerCore core, Vec3 camera, List<MinerCore.Mark> out, int most) {
        out.clear();
        var at = new BlockPos.MutableBlockPos();
        for (var it = core.marks().iterator(); it.hasNext(); ) {
            MinerCore.Mark mark = it.next();
            if (camera.distanceToSqr(mark.x(), mark.y() + 0.5, mark.z()) > MARK_DISTANCE * MARK_DISTANCE) continue;
            at.setWithOffset(machine, mark.x(), mark.y(), mark.z());
            if (level.isLoaded(at) && level.getBlockState(at).getBlock() != Block.stateById(mark.state()).getBlock()) it.remove();
            else out.add(mark);
        }
        if (out.size() > most) {
            out.sort(Comparator.comparingDouble(mark -> camera.distanceToSqr(mark.x(), mark.y() + 0.5, mark.z())));
            out.subList(most, out.size()).clear();
        }
    }

    /** One machine in one frame. */
    private static final class Frame {
        final Level level;
        final BlockPos at;
        final MinerCore core;
        final double now;
        final PoseStack pose;
        final MultiBufferSource buffers;
        final Matrix4f m;
        final Vec3 camera;
        final boolean full;
        final float edge, power, flash, height, size, day;

        Frame(Level level, BlockPos at, MinerCore core, double now, PoseStack pose, MultiBufferSource buffers, Vec3 camera, boolean full, float day, float edge) {
            this.level = level; this.at = at; this.core = core; this.now = now; this.pose = pose; this.buffers = buffers;
            this.camera = camera; this.full = full; this.day = day; this.edge = edge;
            m = pose.last().pose();
            power = core.power(); flash = core.flash(now); height = core.height(); size = core.size();
        }

        float far(double x, double y, double z) { return (float) Math.sqrt(camera.distanceToSqr(x, y, z)); }

        // ------------------------------------------------------------------ solid: rings, shards, blocks that are locked

        /** Cyan at work, red with something in its way, dim without anything to do. */
        int lamp() {
            float alarm = core.alarm() * (0.75F + 0.25F * Mth.sin((float) (now % 1000) * 4));
            return mix(CYAN, RED, core.alarm(), Math.min(1, 0.35F + 0.65F * Math.max(power, alarm)));
        }

        private void draw(String part, VertexConsumer vc, int rgb, int light) {
            MinerRigRenderer.draw(MODELS.get(part), pose, vc, (rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, light);
        }

        /** The cradle comes up out of its folded form and stays in the middle of the block. */
        void cradle(VertexConsumer vc, BlockState state, int light) {
            float raised = core.cradle(), tall = CRADLE * raised;
            pose.pushPose();
            pose.translate(-0.5F, 0, -0.5F);
            if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) MinerRigRenderer.turn(pose, state.getValue(BlockStateProperties.HORIZONTAL_FACING));
            // below that it would be lower than its folded self
            if (tall <= FOLDED) {
                draw("cradle_folded", vc, 0xFFFFFF, light);
                draw("lights_folded", vc, lamp(), LightTexture.FULL_BRIGHT);
            } else {
                pose.translate(0, BODY, 0);
                pose.scale(1, raised, 1);
                pose.translate(0, -BODY, 0);
                draw("cradle_lower", vc, 0xFFFFFF, light);
                draw("lights_raised", vc, lamp(), LightTexture.FULL_BRIGHT);
                pose.translate(0, 2, 0);
                draw("cradle_upper", vc, 0xFFFFFF, light);
            }
            pose.popPose();
        }

        private void turnRing(int k) {
            float spin = core.spin();
            pose.translate(0, height, 0);
            pose.mulPose(Axis.YP.rotation(spin * (1 - k * 0.25F) + k * 2));
            pose.mulPose(Axis.XP.rotation(spin * (0.7F + k * 0.3F) + k));
            pose.scale(size, size, size);
        }

        void rings(VertexConsumer vc, int light) {
            for (int k = 0; k < 3; k++) {
                pose.pushPose();
                turnRing(k);
                pose.translate(-0.5F, -0.5F, -0.5F);
                draw(RINGS[k], vc, 0xFFFFFF, light);
                pose.popPose();
            }
        }

        /** A line of light on both sides of each ring. */
        void ringLights(VertexConsumer vc) {
            int rgb = lamp();
            for (int k = 0; k < 3; k++) {
                pose.pushPose();
                turnRing(k);
                ringLight(vc, pose.last(), RING_MIDDLE[k] * U, RING_HALF[k] * U + 0.006F, rgb);
                pose.popPose();
            }
        }

        /** Two flat strips round the z axis with the corners of the model's 16 pieces. */
        private static void ringLight(VertexConsumer vc, PoseStack.Pose p, float middle, float deep, int rgb) {
            int n = 16, light = LightTexture.FULL_BRIGHT;
            float half = 0.012F, in = (middle - half) / Mth.cos(Mth.PI / n), out = (middle + half) / Mth.cos(Mth.PI / n);
            for (int i = 0; i < n; i++) {
                float a0 = Mth.TWO_PI * (i - 0.5F) / n, a1 = Mth.TWO_PI * (i + 0.5F) / n;
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                solid(vc, p, rgb, light, 0, 0, 1, c0 * in, s0 * in, deep, c0 * out, s0 * out, deep, c1 * out, s1 * out, deep, c1 * in, s1 * in, deep);
                solid(vc, p, rgb, light, 0, 0, -1, c1 * in, s1 * in, -deep, c1 * out, s1 * out, -deep, c0 * out, s0 * out, -deep, c0 * in, s0 * in, -deep);
            }
        }

        private static void solid(VertexConsumer vc, PoseStack.Pose p, int rgb, int light, float nx, float ny, float nz, float... v) {
            for (int i = 0; i < 12; i += 3)
                vc.addVertex(p, v[i], v[i + 1], v[i + 2]).setColor(0xFF000000 | rgb).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        }

        private static void cube(VertexConsumer vc, PoseStack.Pose p, float h, int rgb, int light) {
            solid(vc, p, rgb, light, 0, 1, 0, -h, h, -h, -h, h, h, h, h, h, h, h, -h);
            solid(vc, p, rgb, light, 0, -1, 0, -h, -h, h, -h, -h, -h, h, -h, -h, h, -h, h);
            solid(vc, p, rgb, light, 0, 0, -1, h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h);
            solid(vc, p, rgb, light, 0, 0, 1, -h, -h, h, h, -h, h, h, h, h, -h, h, h);
            solid(vc, p, rgb, light, -1, 0, 0, -h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h);
            solid(vc, p, rgb, light, 1, 0, 0, h, -h, h, h, -h, -h, h, h, -h, h, h, h);
        }

        int colourOf(int id) {
            BlockState state = Block.stateById(id);
            return MinerGroundView.colour(state.getBlock()) & 0xFFFFFF;
        }

        void shards(VertexConsumer vc) {
            float[] p = new float[3];
            for (MinerCore.Lock lock : core.locks()) {
                int rgb = -1;
                for (int i = 0; i < lock.shards(); i++) {
                    float t = MinerCore.shard(lock, i, now);
                    if (Float.isNaN(t)) continue;
                    if (rgb < 0) rgb = lock.ore() ? colourOf(lock.state()) : Block.stateById(lock.state()).getMapColor(level, at).col;
                    MinerCore.path(lock, i, t, height, p);
                    float h = (0.08F + 0.05F * MinerCore.hash(lock.id(), i + 500)) * (1 - 0.55F * t);
                    pose.pushPose();
                    pose.translate(p[0], p[1], p[2]);
                    pose.mulPose(Axis.YP.rotation(t * 8 + i));
                    pose.mulPose(Axis.XP.rotation(t * 5 + i));
                    cube(vc, pose.last(), h, mix(rgb, 0xFFFFFF, 0.15F, 1), LightTexture.FULL_BRIGHT);
                    pose.popPose();
                }
            }
        }

        /** The blocks that are gone on the server but not locked yet. */
        void ghosts() {
            var pos = new BlockPos.MutableBlockPos();
            for (MinerCore.Lock lock : core.locks()) {
                if (now - lock.start() >= MinerCore.LOCK || camera.distanceToSqr(lock.x(), lock.y() + 0.5, lock.z()) > GHOST_DISTANCE * GHOST_DISTANCE) continue;
                BlockState state = Block.stateById(lock.state());
                if (state.getRenderShape() != RenderShape.MODEL) continue;
                int block = 6, sky = 0;   // the light of the lock
                for (Direction side : Direction.values()) {
                    pos.setWithOffset(at, lock.x(), lock.y(), lock.z()).move(side);
                    int l = LevelRenderer.getLightColor(level, pos);
                    block = Math.max(block, LightTexture.block(l));
                    sky = Math.max(sky, LightTexture.sky(l));
                }
                pose.pushPose();
                pose.translate(lock.x(), lock.y() + 0.5F, lock.z());
                pose.scale(1.003F, 1.003F, 1.003F);
                pose.translate(-0.5F, -0.5F, -0.5F);
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, LightTexture.pack(block, sky), OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
                pose.popPose();
            }
        }

        // ------------------------------------------------------------------ light

        void light(VertexConsumer vc, float strength, boolean close) {
            if (close && size > 0) core(vc, strength);
            float on = power * strength * (full ? 1 : 0.6F);
            if (on > 0.01F) pillar(vc, height, -core.depth(), on);
            locks(vc, strength, false);
            if (core.sheet() > 0.02F) sheet(vc, strength * core.sheet() * 0.8F);
            if (full) {
                float[] p = new float[3];
                for (MinerCore.Lock lock : core.locks()) for (int i = 0; i < lock.shards(); i++) {
                    float t = MinerCore.shard(lock, i, now);
                    if (Float.isNaN(t)) continue;
                    // a short tail
                    MinerCore.path(lock, i, t, height, p);
                    float x = p[0], y = p[1], z = p[2];
                    MinerCore.path(lock, i, Math.max(0, t - 0.06F), height, p);
                    line(vc, p[0], p[1], p[2], x, y, z, 0.07F, CYAN, 0, 0.7F * strength);
                }
            }
        }

        void core(VertexConsumer vc, float strength) {
            float r = 0.23F * size * (0.75F + 0.35F * power + 0.2F * flash), turn = core.spin() * 1.5F;
            int rgb = mix(PALE, RED, core.alarm(), 1);
            int wide = mix(CYAN, RED, core.alarm(), 1);
            float alive = Math.max(0.25F, Math.max(power, core.alarm() * (0.65F + 0.35F * Mth.sin((float) (now % 1000) * 4))));
            // a soft disc that faces the camera
            float dx = (float) camera.x, dy = (float) camera.y - height, dz = (float) camera.z, len = Math.max(0.1F, Mth.sqrt(dx * dx + dy * dy + dz * dz));
            float flat = Math.max(0.01F, Mth.sqrt(dx * dx + dz * dz)), sx = -dz / flat, sz = dx / flat;
            float ux = -dx * dy / (flat * len), uy = flat / len, uz = -dz * dy / (flat * len), halo = size * (0.7F + 0.25F * power + 0.35F * flash);
            int n = 16;
            for (int i = 0; i < n; i += 2) {
                vertex(vc, 0, height, 0, wide, 0.55F * alive * strength);
                for (int j = 0; j <= 2; j++) {
                    float c = Mth.cos(Mth.TWO_PI * (i + j) / n) * halo, s = Mth.sin(Mth.TWO_PI * (i + j) / n) * halo;
                    vertex(vc, sx * c + ux * s, height + uy * s, sz * c + uz * s, wide, 0);
                }
            }
            for (int i = 0; i < 4; i++) for (int s = -1; s <= 1; s += 2) {
                float a0 = turn + i * Mth.HALF_PI, a1 = a0 + Mth.HALF_PI;
                int face = mix(rgb, (i + (s < 0 ? 1 : 0)) % 2 == 0 ? 0xFFFFFF : wide, 0.35F, 0.5F + 0.5F * alive);
                vertex(vc, 0, height + s * r * 1.25F, 0, face, strength);
                vertex(vc, Mth.cos(a0) * r, height, Mth.sin(a0) * r, face, strength);
                vertex(vc, Mth.cos(a1) * r, height, Mth.sin(a1) * r, face, strength);
                vertex(vc, 0, height + s * r * 1.25F, 0, face, strength);
            }
        }

        /** Light from {@code top} down to {@code bottom}, facing the camera, with bands that run down. */
        void pillar(VertexConsumer vc, float top, float bottom, float a) {
            float flat = Math.max(0.05F, (float) Math.hypot(camera.x, camera.z)), sx = (float) (-camera.z / flat), sz = (float) (camera.x / flat);
            float w = Mth.clamp(flat * 0.006F, 0.26F, 0.8F), run = (float) (now * 3 % 4);
            for (float y = top + run - 4; y > bottom - 4; y -= 4) {
                band(vc, sx, sz, w, Mth.clamp(y + 4, bottom, top), Mth.clamp(y + 2, bottom, top), 0.45F * a, 0.85F * a);
                band(vc, sx, sz, w, Mth.clamp(y + 2, bottom, top), Mth.clamp(y, bottom, top), 0.85F * a, 0.45F * a);
            }
        }

        private void band(VertexConsumer vc, float sx, float sz, float w, float y0, float y1, float a0, float a1) {
            if (y0 - y1 < 1e-3F) return;
            for (int s = -1; s <= 1; s += 2) {
                vertex(vc, 0, y0, 0, CYAN, a0);
                vertex(vc, sx * w * s, y0, sz * w * s, CYAN, 0);
                vertex(vc, sx * w * s, y1, sz * w * s, CYAN, 0);
                vertex(vc, 0, y1, 0, CYAN, a1);
            }
            float c = w * 0.16F;
            vertex(vc, -sx * c, y0, -sz * c, PALE, a0);
            vertex(vc, sx * c, y0, sz * c, PALE, a0);
            vertex(vc, sx * c, y1, sz * c, PALE, a1);
            vertex(vc, -sx * c, y1, -sz * c, PALE, a1);
        }

        void locks(VertexConsumer vc, float strength, boolean through) {
            for (MinerCore.Lock lock : core.locks()) {
                float age = (float) (now - lock.start()), x = lock.x(), y = lock.y() + 0.5F, z = lock.z();
                if (age < 0 || age > MinerCore.LOCK + MinerCore.FADE) continue;
                float far = far(x, y, z), k = strength * Mth.clamp((LOCK_DISTANCE - far) / 16, 0, 1);
                if (k <= 0) continue;
                float t = age / MinerCore.LOCK, w = Mth.clamp(far * 0.0035F, 0.05F, 0.2F);
                if (t < 1) {
                    frame(vc, x, y, z, MinerCore.frame(t) / 2, w, LOCK, (0.3F + 0.7F * t) * k);
                    if (full) line(vc, 0, y, 0, x, y, z, w * (1 + 1.5F * t * t), CYAN, (0.25F + 0.75F * t * t) * k, (0.25F + 0.75F * t * t) * k);
                } else {
                    float u = (age - MinerCore.LOCK) / MinerCore.FADE;
                    frame(vc, x, y, z, 0.51F, w, PALE, (1 - u) * k);
                    if (!through) box(vc, x, y, z, 0.4F * (1 - u), 0x8FE6FF, 0.6F * (1 - u) * k);
                }
            }
        }

        /** A grid of light across the range, with rings running outwards. */
        void sheet(VertexConsumer vc, float a) {
            float y = 0.02F - core.depth(), above = (float) Math.abs(camera.y - y);
            float w = Mth.clamp(above * 0.0025F, 0.04F, 0.2F);
            int step = edge < 13 ? 1 : edge < 26 ? 2 : 4;
            quad(vc, -edge, y, -edge, edge, y, -edge, edge, y, edge, -edge, y, edge, CYAN, 0.07F * a);
            for (float g = -edge; g < edge + step; g += step) {
                float p = Math.min(g, edge);
                boolean border = p <= -edge || p >= edge;
                float half = border ? w * 1.5F : w / 2, b = (border ? 0.9F : 0.3F) * a;
                quad(vc, p - half, y, -edge, p + half, y, -edge, p + half, y, edge, p - half, y, edge, CYAN, b);
                quad(vc, -edge, y, p - half, -edge, y, p + half, edge, y, p + half, edge, y, p - half, CYAN, b);
            }
            if (!full) return;
            for (int k = 0; k < 2; k++) {
                float turn = (float) ((now * 0.7 + k * 0.5) % 1), r = turn * edge, in = Math.max(0, r - Math.max(0.6F, edge * 0.08F)), b = 0.7F * a * (1 - turn);
                for (int i = 0; i < 48; i++) {
                    float c0 = Mth.cos(Mth.TWO_PI * i / 48), s0 = Mth.sin(Mth.TWO_PI * i / 48), c1 = Mth.cos(Mth.TWO_PI * (i + 1) / 48), s1 = Mth.sin(Mth.TWO_PI * (i + 1) / 48);
                    vertex(vc, c0 * r, y, s0 * r, CYAN, b);
                    vertex(vc, c1 * r, y, s1 * r, CYAN, b);
                    vertex(vc, c1 * in, y, s1 * in, CYAN, 0);
                    vertex(vc, c0 * in, y, s0 * in, CYAN, 0);
                }
            }
        }

        /** What shows through the ground. */
        void through(VertexConsumer vc, List<MinerCore.Mark> marks) {
            if (core.outlines() > 0.01F) for (MinerCore.Mark mark : marks) {
                float y = mark.y() + 0.5F, far = far(mark.x(), y, mark.z());
                float hot = core.sheet() > 0 ? Math.max(0, 1 - Math.abs(-y - core.depth()) / 2.5F) * core.sheet() : 0;
                float a = (mark.blocked() ? 0.9F : mark.left() ? 0.07F : 0.34F) * (full ? 1 : 0.6F) + 0.9F * hot;
                a *= core.outlines() * Mth.clamp((MARK_DISTANCE - far) / 16, 0, 1);
                if (a > 0.01F) frame(vc, mark.x(), y, mark.z(), 0.505F, Mth.clamp(far * 0.003F, 0.04F, 0.12F), mark.blocked() ? PURPLE : colourOf(mark.state()), a);
            }
            if (core.sheet() > 0.02F) sheet(vc, 0.5F * core.sheet());
            if (power > 0.01F) pillar(vc, 0, -core.depth(), 0.3F * power);
            locks(vc, 0.6F, true);
        }

        // ------------------------------------------------------------------ vertices

        /** {@code a} towards {@code b} by {@code t}, then darker by {@code bright}. */
        static int mix(int a, int b, float t, float bright) {
            int r = (int) (Mth.lerp(t, a >> 16 & 255, b >> 16 & 255) * bright), g = (int) (Mth.lerp(t, a >> 8 & 255, b >> 8 & 255) * bright);
            return r << 16 | g << 8 | (int) (Mth.lerp(t, a & 255, b & 255) * bright);
        }

        void vertex(VertexConsumer vc, float x, float y, float z, int rgb, float a) {
            vc.addVertex(m, x, y, z).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) (255 * Mth.clamp(a, 0, 1)));
        }

        void quad(VertexConsumer vc, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, int rgb, float a) {
            vertex(vc, ax, ay, az, rgb, a);
            vertex(vc, bx, by, bz, rgb, a);
            vertex(vc, cx, cy, cz, rgb, a);
            vertex(vc, dx, dy, dz, rgb, a);
        }

        /** A line as one strip that faces the camera. */
        void line(VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, float w, int rgb, float a0, float a1) {
            float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
            float cx = (float) camera.x - (x0 + x1) / 2, cy = (float) camera.y - (y0 + y1) / 2, cz = (float) camera.z - (z0 + z1) / 2;
            float nx = dy * cz - dz * cy, ny = dz * cx - dx * cz, nz = dx * cy - dy * cx, len = Mth.sqrt(nx * nx + ny * ny + nz * nz);
            if (len < 1e-5F) return;
            float k = w / 2 / len;
            nx *= k; ny *= k; nz *= k;
            vertex(vc, x0 - nx, y0 - ny, z0 - nz, rgb, a0);
            vertex(vc, x0 + nx, y0 + ny, z0 + nz, rgb, a0);
            vertex(vc, x1 + nx, y1 + ny, z1 + nz, rgb, a1);
            vertex(vc, x1 - nx, y1 - ny, z1 - nz, rgb, a1);
        }

        /** The twelve edges of a cube, {@code h} from its middle to its sides. */
        void frame(VertexConsumer vc, float x, float y, float z, float h, float w, int rgb, float a) {
            for (int i = 0; i < 4; i++) {
                float u = (i & 1) == 0 ? -h : h, v = (i & 2) == 0 ? -h : h;
                line(vc, x - h, y + u, z + v, x + h, y + u, z + v, w, rgb, a, a);
                line(vc, x + u, y - h, z + v, x + u, y + h, z + v, w, rgb, a, a);
                line(vc, x + u, y + v, z - h, x + u, y + v, z + h, w, rgb, a, a);
            }
        }

        void box(VertexConsumer vc, float x, float y, float z, float h, int rgb, float a) {
            quad(vc, x - h, y - h, z - h, x + h, y - h, z - h, x + h, y + h, z - h, x - h, y + h, z - h, rgb, a);
            quad(vc, x - h, y - h, z + h, x + h, y - h, z + h, x + h, y + h, z + h, x - h, y + h, z + h, rgb, a);
            quad(vc, x - h, y - h, z - h, x - h, y - h, z + h, x - h, y + h, z + h, x - h, y + h, z - h, rgb, a);
            quad(vc, x + h, y - h, z - h, x + h, y - h, z + h, x + h, y + h, z + h, x + h, y + h, z - h, rgb, a);
            quad(vc, x - h, y + h, z - h, x - h, y + h, z + h, x + h, y + h, z + h, x + h, y + h, z - h, rgb, a);
            quad(vc, x - h, y - h, z - h, x - h, y - h, z + h, x + h, y - h, z + h, x + h, y - h, z - h, rgb, a);
        }
    }

    /** 0.1.11.298: the light of the shaft and, while it works, the falling blocks and outlines over the whole range. */
    @Override
    public AABB getRenderBoundingBox(AdvancedMinerBlockEntity miner) {
        BlockPos pos = miner.getBlockPos();
        int r = miner.getMiningRangeRadius() + 3;
        Level level = miner.getLevel();
        int bottom = level == null ? pos.getY() - 64 : level.getMinBuildHeight();
        return super.getRenderBoundingBox(miner).minmax(new AABB(
            pos.getX() - r, bottom, pos.getZ() - r, pos.getX() + r + 1, pos.getY() + 16, pos.getZ() + r + 1));
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {}

        @SubscribeEvent
        static void registerModels(ModelEvent.RegisterAdditional event) { MODELS.values().forEach(event::register); }
    }
}
