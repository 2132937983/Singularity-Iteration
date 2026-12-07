// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.suit.ResonanceField;
import com.miophas.singularity_iteration.common.suit.ResonancePulse;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.329 (quantum module look, the demo choice "resonance shell"): how the Resonance Deconstruction Field looks and sounds,
 * from the {@link ResonancePulse} of the server.
 *
 * <ul>
 *   <li><b>Shell.</b> A violet sphere around the waist that shows only where it meets the rock: the rock faces around the
 *   tunnel light up near the sphere, breathing with a standing wave; in the open air it is a faint ring. The Mk.II has a
 *   ring of gold dashes just outside it. In first person the wearer's own shell is half as bright.</li>
 *   <li><b>Afterimage.</b> Each broken block stays as a trembling, cracking ghost for {@link ResonancePulse#TREMBLE_TICKS}
 *   ticks (the block itself is gone on the server already), flashes and bursts into violet shards that stream along an
 *   arc into the wearer's waist, as the drops go into the inventory.</li>
 *   <li><b>Sound</b> (vanilla sounds only). A low hum while the field works; one crack per tick in which blocks shatter,
 *   whatever their number (the first block's own break sound and an amethyst chime).</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class ResonanceFieldClient {
    private ResonanceFieldClient() {}

    static final int VIOLET = SuitModuleType.RESONANCE_FIELD.color(), LIGHT = 0xD9CCFF, GOLD = 0xFFC94D;
    /** The shell stays this many ticks after the last pulse (the bare pulse comes every 4). */
    static final int LINGER = 6;
    /** Shards per block, and how long they fly to the waist (ticks). */
    static final int SHARDS = 4;
    static final float FLY = 9F;
    /** Shells are drawn for wearers this close to the camera (blocks). */
    static final double SHELL_RANGE = 40;
    /** At most this many afterimages at once. */
    static final int MAX_GHOSTS = 96;

    private record Field(boolean mk2, long last) { }

    private record Ghost(BlockPos pos, BlockState state, int wearer, long start, long seed) { }

    private static final Int2ObjectOpenHashMap<Field> FIELDS = new Int2ObjectOpenHashMap<>();
    private static final List<Ghost> GHOSTS = new ArrayList<>();
    private static final Int2ObjectOpenHashMap<Hum> HUMS = new Int2ObjectOpenHashMap<>();
    /** Cracks waiting for the end of their afterimage: {game tick, state id}. */
    private static final List<long[]> CRACKS = new ArrayList<>();
    private static ClientLevel of;

    private static boolean sameLevel(ClientLevel level) {
        if (level == of) return true;
        FIELDS.clear(); GHOSTS.clear(); CRACKS.clear();
        of = level;
        return false;
    }

    public static void play(ResonancePulse pulse) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        sameLevel(level);
        long now = level.getGameTime();
        FIELDS.put(pulse.wearer(), new Field(pulse.mk2(), now));
        int n = Math.min(pulse.blocks().length, pulse.states().length);
        for (int i = 0; i < n; i++) {
            BlockState state = Block.stateById(pulse.states()[i]);
            if (state.isAir()) continue;
            if (GHOSTS.size() >= MAX_GHOSTS) GHOSTS.remove(0);
            GHOSTS.add(new Ghost(BlockPos.of(pulse.blocks()[i]), state, pulse.wearer(), now, pulse.blocks()[i] * 31 + now));
        }
        if (n > 0) CRACKS.add(new long[]{now + ResonancePulse.TREMBLE_TICKS, pulse.states()[0], pulse.blocks()[0]});
        if (FcsClientConfig.quantumFx() > 0 && !HUMS.containsKey(pulse.wearer()) && level.getEntity(pulse.wearer()) instanceof Player p
            && p.distanceToSqr(mc.gameRenderer.getMainCamera().position()) < Hum.RANGE * Hum.RANGE) {
            Hum hum = new Hum(p);
            HUMS.put(p.getId(), hum);
            mc.getSoundManager().play(hum);
        }
    }

    /** The waist of the wearer, where the shell is centred and the shards go. */
    static Vec3 waist(Entity e, float partial) {
        return e.getPosition(partial).add(0, 1.0, 0);
    }

    // ---- the shards burst and the crack sound at the end of the afterimage

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        HUMS.int2ObjectEntrySet().removeIf(e -> e.getValue().isStopped() || !mc.getSoundManager().isActive(e.getValue()) && e.getValue().age > 2);
        ClientLevel level = mc.level;
        if (level == null || !sameLevel(level) && CRACKS.isEmpty()) return;
        long now = level.getGameTime();
        for (Iterator<long[]> it = CRACKS.iterator(); it.hasNext(); ) {
            long[] c = it.next();
            if (now < c[0]) continue;
            it.remove();
            if (now - c[0] > 4) continue;
            BlockState state = Block.stateById((int) c[1]);
            BlockPos pos = BlockPos.of(c[2]);
            SoundType type = state.getSoundType(level, pos, null);
            level.playLocalSound(pos, type.getBreakSound(), SoundSource.BLOCKS, 0.45F, type.getPitch() * 1.25F, false);
            level.playLocalSound(pos, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 0.35F, 1.6F + level.getRandom().nextFloat() * 0.2F, false);
        }
        // a few chips of the real block where each afterimage bursts
        for (Ghost g : GHOSTS) {
            if (now - g.start != ResonancePulse.TREMBLE_TICKS) continue;
            for (int i = 0; i < 3; i++) {
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, g.state), g.pos.getX() + level.getRandom().nextFloat(),
                    g.pos.getY() + level.getRandom().nextFloat(), g.pos.getZ() + level.getRandom().nextFloat(), 0, 0, 0);
            }
        }
        GHOSTS.removeIf(g -> now - g.start > ResonancePulse.TREMBLE_TICKS + FLY + 2);
        FIELDS.int2ObjectEntrySet().removeIf(e -> now - e.getValue().last > LINGER + 20);
    }

    // ---- the shell, the afterimages and the shards

    @SubscribeEvent
    static void onRenderLevelAfterTranslucentParticles(RenderLevelStageEvent.AfterTranslucentParticles event) {
        onRenderLevel(event);
    }

    static void onRenderLevel(RenderLevelStageEvent event) {
        if (!(event instanceof RenderLevelStageEvent.AfterTranslucentParticles)) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || !sameLevel(level) || FIELDS.isEmpty() && GHOSTS.isEmpty()) return;
        float fx = FcsClientConfig.quantumFx();
        if (fx <= 0) return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partial;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        float flash = FcsClientConfig.flashScale();

        // the trembling afterimages: the block itself, cracking, a violet wash
        boolean drewBlocks = false;
        for (Ghost g : GHOSTS) {
            float age = (float) (time - g.start);
            if (age < 0 || age >= ResonancePulse.TREMBLE_TICKS) continue;
            if (!level.getBlockState(g.pos).isAir()) continue;   // something else is there now
            float k = age / ResonancePulse.TREMBLE_TICKS;
            float jx = Mth.sin(age * 9.0F + g.seed % 7) * 0.05F * (1 - 0.3F * k), jz = Mth.cos(age * 7.5F + g.seed % 5) * 0.03F;
            pose.pushPose();
            pose.translate(g.pos.getX() - cam.x + 0.5 + jx, g.pos.getY() - cam.y + 0.5, g.pos.getZ() - cam.z + 0.5 + jz);
            pose.scale(0.985F, 0.985F, 0.985F);                // off the faces of the neighbours
            pose.translate(-0.5, -0.5, -0.5);
            int light = LevelRenderer.getLightCoords(level, g.pos);
            com.miophas.singularity_iteration.common.client.render.NativeModelDraw.block(g.state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
            int stage = Mth.clamp((int) (k * 10) + 2, 0, 9);
            VertexConsumer crack = new SheetedDecalTextureGenerator(mc.renderBuffers().crumblingBufferSource()
                .getBuffer(ModelBakery.DESTROY_TYPES.get(stage)), pose.last(), 1.0F);
            var model = mc.getModelManager().getBlockStateModelSet().get(g.state);
            var parts = new java.util.ArrayList<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart>();
            model.collectParts(level, g.pos, g.state, net.minecraft.util.RandomSource.create(g.state.getSeed(g.pos)), parts);
            for (var part : parts) {
                com.miophas.singularity_iteration.common.client.render.BakedBlockPart.render(pose.last(), crack,
                    com.miophas.singularity_iteration.common.client.render.BakedBlockPart.quads(part), -1, light, OverlayTexture.NO_OVERLAY);
            }
            pose.popPose();
            drewBlocks = true;
        }
        if (drewBlocks) {
            buffers.endBatch();
            mc.renderBuffers().crumblingBufferSource().endBatch();
        }

        Matrix4f m = pose.last().pose();
        VertexConsumer vc = SiFxBuffers.glow(buffers);
        Vector3f left = new Vector3f(new org.joml.Vector3f(Minecraft.getInstance().gameRenderer.getMainCamera().leftVector())), up = new Vector3f(new org.joml.Vector3f(Minecraft.getInstance().gameRenderer.getMainCamera().upVector()));
        float[] v = FxDraw.rgb(VIOLET), vl = FxDraw.rgb(LIGHT), gold = FxDraw.rgb(GOLD);
        Vec3 origin = Vec3.ZERO;
        boolean any = false;

        // the shells
        for (var e : FIELDS.int2ObjectEntrySet()) {
            Field f = e.getValue();
            float on = 1 - Mth.clamp((float) (time - f.last - LINGER) / 4F, 0, 1);
            if (on <= 0 || !(level.getEntity(e.getIntKey()) instanceof Player wearer)) continue;
            Vec3 w = waist(wearer, partial);
            if (w.distanceToSqr(cam) > SHELL_RANGE * SHELL_RANGE || !FxBudget.allow(-1_000_000 - wearer.getId(), w)) continue;
            boolean firstPerson = wearer == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            float a = on * fx * flash * (firstPerson ? 0.5F : 1F);
            shell(vc, m, level, w.subtract(cam), w, f.mk2 ? ResonanceField.RADIUS_MK2 : ResonanceField.RADIUS, f.mk2, time, a, v, vl, gold);
            // a faint ring in the open air at the waist
            FxDraw.ring(vc, m, w.subtract(cam), new Vec3(0, 1, 0), (float) (f.mk2 ? ResonanceField.RADIUS_MK2 : ResonanceField.RADIUS) - 0.04F,
                0.08F, v[0], v[1], v[2], 0.12F * a, 48);
            any = true;
        }

        // the flash and the shards of each burst afterimage
        for (Ghost g : GHOSTS) {
            float d = (float) (time - g.start - ResonancePulse.TREMBLE_TICKS);
            Vec3 c = Vec3.atCenterOf(g.pos);
            if (d < 0) {
                // the violet wash of the trembling ghost
                float k = (float) (time - g.start) / ResonancePulse.TREMBLE_TICKS;
                FxDraw.star(vc, m, c.subtract(cam), left, up, 0.55F, v[0], v[1], v[2], 0.25F * k * fx * flash);
                any = true;
                continue;
            }
            if (d > FLY + 2) continue;
            if (d < 1.2F) FxDraw.star(vc, m, c.subtract(cam), left, up, 0.9F, vl[0], vl[1], vl[2], 0.8F * (1 - d / 1.2F) * fx * flash);
            Entity wearer = level.getEntity(g.wearer);
            Vec3 to = wearer != null ? waist(wearer, partial) : c;
            for (int j = 0; j < SHARDS; j++) {
                float u0 = Mth.clamp((d - j * 0.6F) / FLY, 0, 1), u1 = Mth.clamp((d - j * 0.6F - 0.8F) / FLY, 0, 1);
                if (u0 <= 0 || u1 >= 1) continue;
                long s = g.seed * 2654435761L + j * 97L;
                double ox = ((s >> 8 & 255) / 255.0 - 0.5) * 0.7, oy = ((s >> 16 & 255) / 255.0 - 0.5) * 0.7, oz = ((s >> 24 & 255) / 255.0 - 0.5) * 0.7;
                double bend = ((s >> 32 & 255) / 255.0 - 0.5) * 1.6;
                Vec3 from = c.add(ox, oy, oz);
                Vec3 head = arc(from, to, ease(u0), bend), tail = arc(from, to, ease(u1), bend);
                float[] col = j % 2 == 0 ? v : vl;
                float alpha = (1 - 0.5F * ease(u0)) * fx * flash;
                FxDraw.beam(vc, m, head.subtract(cam), tail.subtract(cam), origin, 0.05F * (1 - 0.5F * ease(u0)), col[0], col[1], col[2], alpha, 0);
            }
            any = true;
        }
        if (any) SiFxBuffers.endGlow(buffers);
    }

    static float ease(float u) {
        return 1 - (1 - u) * (1 - u) * (1 - u);
    }

    /** A point {@code u} of the way along the shards' arc: lifted and bent sideways in the middle. */
    static Vec3 arc(Vec3 from, Vec3 to, float u, double bend) {
        Vec3 d = to.subtract(from);
        Vec3 side = new Vec3(-d.z, 0, d.x);
        side = side.lengthSqr() < 1.0E-6 ? Vec3.ZERO : side.normalize();
        double lift = Math.sin(u * Math.PI);
        return from.add(d.scale(u)).add(0, lift * 0.5, 0).add(side.scale(lift * bend));
    }

    /**
     * The shell around {@code w} (world) drawn at {@code wc} (camera space): each rock face around the tunnel that looks
     * into the field lights by how near it is to the sphere ({@link ResonancePulse#shell}); the Mk.II gold dashes just
     * outside it.
     */
    private static void shell(VertexConsumer vc, Matrix4f m, ClientLevel level, Vec3 wc, Vec3 w, double r, boolean mk2, double time,
                              float alpha, float[] v, float[] vl, float[] gold) {
        int reach = (int) Math.ceil(r + 1.3);
        BlockPos centre = BlockPos.containing(w);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(), next = new BlockPos.MutableBlockPos();
        float pulse = 0.75F + 0.25F * Mth.sin((float) time * 1.1F);
        double ox = wc.x - w.x, oy = wc.y - w.y, oz = wc.z - w.z;   // world to camera space
        for (int dx = -reach; dx <= reach; dx++) for (int dy = -reach; dy <= reach; dy++) for (int dz = -reach; dz <= reach; dz++) {
            at.set(centre.getX() + dx, centre.getY() + dy, centre.getZ() + dz);
            double cx = at.getX() + 0.5 - w.x, cy = at.getY() + 0.5 - w.y, cz = at.getZ() + 0.5 - w.z;
            double dc = Math.sqrt(cx * cx + cy * cy + cz * cz);
            if (dc < r - 1.8 || dc > r + 2.2) continue;
            BlockState state = level.getBlockState(at);
            if (state.isAir() || !state.isSolidRender()) continue;
            for (Direction face : Direction.values()) {
                // a face that looks into the field, onto open space
                double fx = cx + face.getStepX() * 0.5, fy = cy + face.getStepY() * 0.5, fz = cz + face.getStepZ() * 0.5;
                if (fx * face.getStepX() + fy * face.getStepY() + fz * face.getStepZ() >= 0) continue;
                next.setWithOffset(at, face);
                if (level.getBlockState(next).isSolidRender()) continue;
                double df = Math.sqrt(fx * fx + fy * fy + fz * fz);
                boolean dash = mk2 && ResonancePulse.goldDash(df, r, Math.atan2(fz, fx));
                float lit = ResonancePulse.shell(df, r);
                if (lit <= 0.01F && !dash) continue;
                // a standing wave running inwards over the rock
                float wave = 0.8F + 0.2F * Mth.sin((float) (df * 6 - time * 0.9));
                float a = alpha * pulse * wave;
                if (lit > 0.01F) face(vc, m, at, face, ox, oy, oz, w, r, lit > 0.6F ? vl : v, a * 0.55F);
                if (dash) face(vc, m, at, face, ox, oy, oz, w, r + 0.9, gold, a * 0.35F);
            }
        }
    }

    /** One rock face, its corners lit by their own distance to the sphere of radius {@code r}. */
    private static void face(VertexConsumer vc, Matrix4f m, BlockPos at, Direction face, double ox, double oy, double oz, Vec3 w, double r,
                             float[] c, float alpha) {
        double e = 0.003;
        double x0 = at.getX(), y0 = at.getY(), z0 = at.getZ();
        double[][] q = switch (face) {
            case DOWN -> new double[][]{{0, -e, 0}, {1, -e, 0}, {1, -e, 1}, {0, -e, 1}};
            case UP -> new double[][]{{0, 1 + e, 0}, {0, 1 + e, 1}, {1, 1 + e, 1}, {1, 1 + e, 0}};
            case NORTH -> new double[][]{{0, 0, -e}, {0, 1, -e}, {1, 1, -e}, {1, 0, -e}};
            case SOUTH -> new double[][]{{0, 0, 1 + e}, {1, 0, 1 + e}, {1, 1, 1 + e}, {0, 1, 1 + e}};
            case WEST -> new double[][]{{-e, 0, 0}, {-e, 0, 1}, {-e, 1, 1}, {-e, 1, 0}};
            case EAST -> new double[][]{{1 + e, 0, 0}, {1 + e, 1, 0}, {1 + e, 1, 1}, {1 + e, 0, 1}};
        };
        for (double[] p : q) {
            double px = x0 + p[0], py = y0 + p[1], pz = z0 + p[2];
            double d = Math.sqrt((px - w.x) * (px - w.x) + (py - w.y) * (py - w.y) + (pz - w.z) * (pz - w.z));
            float lit = ResonancePulse.shell(d, r);
            vc.addVertex(m, (float) (px + ox), (float) (py + oy), (float) (pz + oz)).setColor(c[0], c[1], c[2], Mth.clamp(alpha * lit, 0, 1));
        }
    }

    /** The low hum of a working field: a beacon drone pitched down, at the wearer, fading in and out with the pulses. */
    static final class Hum extends AbstractTickableSoundInstance {
        static final double RANGE = 24;
        private final Player wearer;
        private float level;
        int age;

        Hum(Player wearer) {
            super(SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, RandomSource.create());
            this.wearer = wearer;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.01F;
            this.pitch = 0.7F;
            this.x = wearer.getX();
            this.y = wearer.getY() + 1;
            this.z = wearer.getZ();
        }

        @Override
        public void tick() {
            age++;
            Field f = FIELDS.get(wearer.getId());
            if (wearer.isRemoved() || wearer.level() != Minecraft.getInstance().level) { stop(); return; }
            x = wearer.getX();
            y = wearer.getY() + 1;
            z = wearer.getZ();
            boolean on = f != null && wearer.level().getGameTime() - f.last <= LINGER && FcsClientConfig.quantumFx() > 0;
            float want = on ? (wearer == Minecraft.getInstance().player ? 0.4F : 0.3F) : 0;
            level += (want - level) * 0.25F;
            volume = Math.max(0.001F, level);
            pitch = f != null && f.mk2 ? 0.6F : 0.7F;
            if (!on && level < 0.01F) stop();
        }
    }
}
