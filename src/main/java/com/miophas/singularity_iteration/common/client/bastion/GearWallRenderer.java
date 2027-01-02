// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.armory.ArmoryItemEnergy;
import com.miophas.singularity_iteration.common.bastion.block.BastionRegistry;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlock;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlockEntity;
import com.miophas.singularity_iteration.common.bastion.block.RackBlock;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.cube.Rack;
import com.miophas.singularity_iteration.common.bastion.view.GearWall;
import com.miophas.singularity_iteration.common.bastion.view.Grip;
import com.miophas.singularity_iteration.common.bastion.view.Handover;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): what moves in a {@link GearWallBlock}: shutters, carriers, what lies on them, and what is on its way to a hand or back. The units that carry it and the
 * strokes that say what is meant come with the other light of the world ({@link WorldFxEvent}).
 */
final class GearWallRenderer implements BlockEntityRenderer<GearWallBlockEntity> {
    /** Blocks from the eye to which units are drawn. */
    private static final double FAR = 24;
    private static final float CLOSE_MS = 180;
    private static final Vector3f NONE = new Vector3f();

    @Override
    public void render(GearWallBlockEntity wall, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Stand s = wall.stand();
        if (s == null || !(wall.getLevel() instanceof ClientLevel level)) return;
        GearWallView view = GearWallView.of(wall);
        GearWallBlockEntity.Front f = wall.front();
        view.step(wall, f, partial);
        double yaw = Math.toRadians(s.kind().yaw(s.turn()));
        Vec3 front = new Vec3(s.mx() + Math.sin(yaw) * .55, s.y(), s.mz() + Math.cos(yaw) * .55);
        int game = LevelRenderer.getLightColor(level, BlockPos.containing(front.x, front.y + 1.5, front.z));
        MultiBufferSource room = RoomLight.in(level, front, 1, buffers);
        LiveModule live = LiveModule.of(s.kind());
        Matrix4f flat = GearWallView.wall(s, false), wide = GearWallView.wall(s, true);
        BlockPos at = wall.getBlockPos();
        pose.pushPose();
        pose.translate(s.mx() - at.getX(), s.y() - at.getY(), s.mz() - at.getZ());
        float[] carriers = new float[GearWall.PLACES], opens = new float[GearWall.PLACES];
        for (int p = 0; p < GearWall.PLACES; p++) {
            Handover go = view.at(wall, f, p, partial, NONE);
            Hung lies = null;
            opens[p] = view.open(p);
            if (go != null) {
                carriers[p] = go.out;
                opens[p] = Math.max(opens[p], Curve.span(go.out, 0, .1F));
                if (view.carried(wall, p, partial)) {
                    float away = 1 - go.reach;      // in a hand it has the light of the game
                    Hung h = view.shows[p].what;
                    h.draw(pose, go.thing, away >= 1 ? room : RoomLight.in(level, front, away, buffers), game);
                    if (go.reach < .02F && GearWall.deep(h.lo(), h.hi())) opens[p] = 1;
                }
            } else if (!wall.item(p).isEmpty()) lies = Hung.of(wall.item(p));
            if (lies == null) continue;
            boolean deep = GearWall.deep(lies.lo(), lies.hi());
            if (deep) opens[p] = 1;
            if (opens[p] > 0) lies.draw(pose, new Matrix4f(flat).mul(GearWall.lies(p, lies.lo(), lies.hi(), 0)).scale(GearWall.size(lies.lo(), lies.hi())), room, game);
        }
        VertexConsumer vc = live.begin(room);      // after the things: they have pictures of their own
        for (int p = 0; p < GearWall.PLACES; p++) {
            for (int b = 0; b < GearWall.BLADES; b++) live.draw("move_s" + p + b, pose.last(), wide, 0, GearWall.drawn(opens[p], b), 0, vc, game);
            if (opens[p] > 0) live.draw("move_c" + p, pose.last(), wide, 0, 0, carriers[p] * GearWall.OUT, vc, game);
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(GearWallBlockEntity wall) {
        Stand s = wall.stand();
        if (s == null) return new AABB(wall.getBlockPos());
        boolean busy = false;
        for (int p = 0; p < GearWall.PLACES; p++) busy |= wall.job(p) != null;
        for (GearWallView.Show o : GearWallView.of(wall).shows) busy |= o != null;
        double out = busy ? 8 : 2.6;
        return new AABB(s.mx() - out, s.y() - 1, s.mz() - out, s.mx() + out, s.y() + 5, s.mz() + out);
    }

    // ------------------------------------------------------------------------------------------------ units and strokes
    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        private Setup() { }

        @SubscribeEvent
        static void renderers(EntityRenderersEvent.RegisterRenderers event) { event.registerBlockEntityRenderer(BastionRegistry.GEAR_WALL_ENTITY.get(), c -> new GearWallRenderer()); }
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    static final class Marks {
        private Marks() { }

        private static long looked = Long.MIN_VALUE, since;

        @SubscribeEvent
        static void draw(WorldFxEvent event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null || GearWallView.ALL.isEmpty() || IrisCompat.isShadowPass()) return;
            LatticeView how = FcsClientConfig.latticeView();
            Camera camera = event.getCamera();
            Vec3 eye = camera.getPosition();
            float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            Ink ink = new Ink(Math.floor(eye.x), Math.floor(eye.y), Math.floor(eye.z));
            List<LatticePainter.Tag> tags = new ArrayList<>();
            for (Map.Entry<GearWallBlockEntity, GearWallView> e : GearWallView.ALL.entrySet()) {
                GearWallBlockEntity wall = e.getKey();
                GearWallBlockEntity.Front s = wall.isRemoved() || wall.getLevel() != mc.level || !e.getValue().seen(mc.level) ? null : wall.front();
                if (s == null || eye.distanceToSqr(s.mx(), s.y() + 1, s.mz()) > FAR * FAR) continue;
                units(wall, e.getValue(), s, partial, ink, how != LatticeView.OFF && !mc.options.hideGui);
            }
            if (how == LatticeView.ALL && !mc.options.hideGui) look(mc, ink, tags);
            LatticePainter.paint(ink, tags, event.getPoseStack(), mc.renderBuffers().bufferSource(), camera);
        }

        private static Vector3f foot(Ink ink, GearWallBlockEntity.Front s) { return new Vector3f((float) (s.mx() - ink.ox), (float) (s.y() - ink.oy), (float) (s.mz() - ink.oz)); }

        /** They are things, not signs: whoever wants no signs still sees them. */
        private static void units(GearWallBlockEntity wall, GearWallView view, GearWallBlockEntity.Front s, float partial, Ink ink, boolean marks) {
            Vector3f foot = foot(ink, s);
            boolean out = false;
            for (int p = 0; p < wall.places(); p++) {
                Handover go = view.at(wall, s, p, partial, foot);
                if (go == null) continue;
                go.ink(ink, marks);
                out = true;
            }
            if (out || wall.rack() && (view.index > 0 || view.flaps() <= 0)) return;
            for (GearWallBlockEntity w : view.row) if (GearWallView.of(w).shows[0] != null) return;      // they are busy there
            Matrix4f m = view.space(wall, s).translateLocal(foot);
            Quaternionf q = m.getNormalizedRotation(new Quaternionf());
            for (int g = 0; g < GearWall.GROUPS; g++) {
                float[] at = wall.rack() ? Rack.homes(m, view.row.size(), g) : GearWall.homes(m, g);
                for (int i = 0; i < at.length; i += 3) ink.unit(at[i], at[i + 1], at[i + 2], q, Grip.SIZE, 0, .25F);
            }
        }

        /** What lies in the place that one looks at, and what a click will do. */
        private static void look(Minecraft mc, Ink ink, List<LatticePainter.Tag> tags) {
            GearWallBlockEntity wall = mc.hitResult instanceof BlockHitResult hit ? GearWallBlock.store(mc.level, hit.getBlockPos()) : null;
            if (wall == null && mc.hitResult instanceof BlockHitResult hit) wall = RackBlock.store(mc.level, hit.getBlockPos());
            GearWallBlockEntity.Front s = wall == null ? null : wall.front();
            if (s == null || wall.stand() == null && !wall.rack()) { looked = Long.MIN_VALUE; return; }
            GearWallView view = GearWallView.of(wall);
            int p = wall.rack() ? 0 : GearWallBlock.place(wall.stand(), (BlockHitResult) mc.hitResult);
            long now = Util.getMillis(), key = wall.getBlockPos().asLong() * GearWall.PLACES + p;
            if (key != looked) { looked = key; since = now; }
            if (wall.job(p) != null) { since = now; return; }      // it is on its way: that shows by itself
            float k = Math.min(1, (now - since) / CLOSE_MS);
            ItemStack lies = wall.item(p), held = mc.player.getMainHandItem(), kept = wall.ghost(p);
            boolean takes = GearWallBlockEntity.takes(held);
            String does = lies.isEmpty() ? takes ? "put" : kept.isEmpty() ? "empty" : "kept" : held.isEmpty() ? "take" : takes ? "swap" : null;
            Matrix4f m = view.space(wall, s).translateLocal(foot(ink, s));
            List<Component> rows = new ArrayList<>();
            if (!lies.isEmpty()) {
                Hung h = Hung.of(lies);
                Handover.Rest rest = view.rest(h);
                float size = wall.rack() ? rest.size() : GearWall.size(h.lo(), h.hi());
                ink.corners(new Matrix4f(m).mul(wall.rack() ? rest.lies(0) : GearWall.lies(p, h.lo(), h.hi(), 0)).scale(size), new Vector3f(h.lo()).sub(.03F, .03F, .03F), new Vector3f(h.hi()).add(.03F, .03F, .03F), k, k, .2F, 2, Ink.WHITE);
                float charge = ArmoryItemEnergy.fraction(lies);
                if (charge >= 0) rows.add(Component.translatable("lattice.mio_icif.charge", Math.round(100 * charge)));
                else if (lies.isDamageableItem()) rows.add(Component.translatable("lattice.mio_icif.wear", lies.getMaxDamage() - lies.getDamageValue(), lies.getMaxDamage()));
                if (held.isEmpty()) rows.add(Component.translatable("lattice.mio_icif.gear_wall.along"));
            }
            Vector3f at = m.transformPosition(wall.rack() ? new Vector3f(view.index + .95F, .8F, .5F) : new Vector3f(1.55F, GearWall.middle(p), .45F));
            tags.add(new LatticePainter.Tag(at, lies.isEmpty() ? kept.isEmpty() ? wall.getBlockState().getBlock().getName() : kept.getHoverName() : lies.getHoverName(), does == null ? Component.empty() : Component.translatable("lattice.mio_icif.gear_wall." + does), rows, k, 1, false));
        }
    }
}
