// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.armory.ArmoryBlock;
import com.miophas.singularity_iteration.common.armory.ArmoryMaintenance;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.armory.HangarMotion;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxLodRules;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import java.util.WeakHashMap;
import com.miophas.singularity_iteration.common.client.bastion.RoomLight;
import com.miophas.singularity_iteration.common.client.bastion.VaultView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Rotations;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * 0.1.11.488 (BASTION IV): the Armory. Shut it is one whole block; in its window stands a bar for each of its six suits, as high as that suit is ready. When somebody stands before it, when
 * it mends and when something goes through its roof, the roof opens and its units come up ({@link VaultView}); what they hold then is the picture of one stored suit after the other
 * ({@link ArmoryTableRules#featured}, {@link ArmorShowcaseRenderer.HoloSource}). Option {@code armory_fx}: that picture, not the block.
 */
public class ArmoryRenderer implements BlockEntityRenderer<mio_icif_armory> {
    static final ResourceLocation IRIS = ResourceLocation.fromNamespaceAndPath("mio_icif", "textures/block/armory/hall/iris.png");
    private static final float TOP = 1 + VaultView.FOOT;
    /** 0.1.11.445: not for longer than the world on the screen: a stand holds on to it. */
    private static final Map<mio_icif_armory, ArmorStand> STANDS = ClientState.perReload(ClientState.perLevel(new WeakHashMap<>()));
    /** Per Armory: {shown suit, game time it came up}. */
    private final Map<mio_icif_armory, float[]> states = new WeakHashMap<>();
    private ArmorShowcaseRenderer.MannequinRenderer mannequin;

    public ArmoryRenderer(BlockEntityRendererProvider.Context context) { }

    private ArmorShowcaseRenderer.MannequinRenderer mannequin() {
        if (mannequin == null) {
            Minecraft mc = Minecraft.getInstance();
            mannequin = new ArmorShowcaseRenderer.MannequinRenderer(new EntityRendererProvider.Context(mc.getEntityRenderDispatcher(),
                mc.getItemRenderer(), mc.getBlockRenderer(), mc.getEntityRenderDispatcher().getItemInHandRenderer(),
                mc.getResourceManager(), mc.getEntityModels(), mc.font));
        }
        return mannequin;
    }

    @Override
    public void render(mio_icif_armory armory, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (armory.getLevel() == null) return;
        var level = armory.getLevel();
        long gameTime = level.getGameTime();
        float time = gameTime + partial;
        BlockState state = armory.getBlockState();
        boolean lit = state.hasProperty(ArmoryBlock.LIT) && state.getValue(ArmoryBlock.LIT);
        int above = LevelRenderer.getLightColor(level, armory.getBlockPos().above());
        Vec3 center = Vec3.atCenterOf(armory.getBlockPos());
        int stored = 0;
        float[] ready = new float[mio_icif_armory.SETS];
        int maint = armory.shownMaintenance();
        for (int set = 0; set < mio_icif_armory.SETS; set++) {
            for (int c = 0; c < 4; c++) if (!armory.shownPiece(set, c).isEmpty()) { stored |= 1 << set; break; }
            ready[set] = !lit ? -1 : ArmoryTableRules.bar(ArmoryTableRules.status((stored >> set & 1) != 0, (armory.shownDeployed() >> set & 1) != 0, false, armory.repairLeft(set) > 0), ready(armory, set));
        }
        long installAge = armory.installSet() >= 0 ? gameTime - armory.installTime() : Long.MAX_VALUE;
        boolean working = lit && (maint == ArmoryMaintenance.WORKING || ArmoryTableRules.installing(installAge));
        // without power nothing is shown
        int shown = lit && FcsClientConfig.armoryFx() ? ArmoryTableRules.featured(stored, armory.installSet(), armory.installTime(), gameTime) : -1;
        float[] st = states.computeIfAbsent(armory, a -> new float[]{-2, Float.NEGATIVE_INFINITY});
        if (st[0] != shown) {
            st[1] = st[0] == -2 ? Float.NEGATIVE_INFINITY : time;
            st[0] = shown;
        }
        VaultView view = VaultView.of(armory);
        view.step(armory, lit, working, hatch(armory, partial, time), gameTime + (double) partial);
        view.draw(armory, ready, pose, level instanceof ClientLevel client ? RoomLight.in(client, center.add(0, .5, 0), 1, 1, buffers) : buffers, above);
        float k = view.shows();
        if (shown < 0 || k <= 0) return;
        double away = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(center);
        if (away < ArmoryFxRules.ICON_RANGE * ArmoryFxRules.ICON_RANGE) hologram(pose, buffers, armory, shown, st, time, partial, working ? 3F : 1F, k);
    }

    /** How far the hatch is open: a piece leaving from or coming into the table, or a Wingman launch. */
    private static float hatch(mio_icif_armory armory, float partial, float time) {
        return Math.max(hatchAt(armory.getLevel(), armory.launchTop(), partial), WingmanDeployFx.hatchOpen(armory.getBlockPos(), time));
    }

    /** 0.1.11.298: suits on hangar racks and in display pods are drawn up to this many blocks from the camera. */
    public static final double SUIT_DISTANCE = 32;

    /**
     * 0.1.11.298: whether the suits at {@code pos} are drawn: within {@link #SUIT_DISTANCE} of the camera, and not in the
     * shadow pass of a shader pack (a whole armour stand with its layers for each rack, again for the shadows).
     */
    public static boolean suitsShown(BlockPos pos) {
        if (IrisCompat.isShadowPass()) return false;
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        return cam.distanceToSqr(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5) <= SUIT_DISTANCE * SUIT_DISTANCE;
    }

    /** 0.1.11.292: how far a hatch at {@code top} is open for the pieces launching from it or landing in it. */
    static float hatchAt(Level level, Vec3 top, float partial) {
        float open = 0F;
        for (ArmoryPieceEntity piece : pieces(level)) {
            Vec3 at = piece.position();
            if (Math.abs(at.x - top.x) > 24 || Math.abs(at.y - top.y) > 24 || Math.abs(at.z - top.z) > 24) continue;
            if (piece.isReturn()) {
                if (piece.destination(partial).distanceToSqr(top) < 0.6 * 0.6) open = Math.max(open, ArmoryFxRules.hatch(piece.age(partial), piece.duration(), true));
            } else if (piece.start().distanceToSqr(top) < 0.6 * 0.6) {
                open = Math.max(open, ArmoryFxRules.hatch(piece.age(partial), piece.duration(), false));
            }
        }
        return open;
    }

    private static final List<ArmoryPieceEntity> PIECES = ClientState.perLevel(new ArrayList<>());
    private static Level piecesIn;
    private static long piecesAt = Long.MIN_VALUE;

    /**
     * 0.1.11.298: the flying pieces of the level, found once a game tick: every hatch on screen searched the 48-block cube
     * round it each frame (and again in the shadow pass).
     */
    public static List<ArmoryPieceEntity> pieces(Level level) {
        long now = level.getGameTime();
        if (level != piecesIn || now != piecesAt) {
            piecesIn = level;
            piecesAt = now;
            PIECES.clear();
            if (level instanceof ClientLevel client)
                for (Entity e : client.entitiesForRendering())
                    if (e instanceof ArmoryPieceEntity piece) PIECES.add(piece);
        }
        return PIECES;
    }

    // ------------------------------------------------------------------ hologram

    private void hologram(PoseStack pose, MultiBufferSource buffers, mio_icif_armory armory, int set, float[] st, float time, float partial,
                          float speed, float fade) {
        ArmorStand stand = STANDS.computeIfAbsent(armory, a -> {
            ArmorStand s = new ArmorStand(EntityType.ARMOR_STAND, a.getLevel());
            s.setNoBasePlate(true);
            s.setShowArms(true);
            s.setInvisible(true);
            s.setLeftArmPose(new Rotations(-8, 0, -6));
            s.setRightArmPose(new Rotations(-12, 0, 8));
            s.setPos(a.getBlockPos().getX() + 0.5, a.getBlockPos().getY() + TOP, a.getBlockPos().getZ() + 0.5);
            return s;
        });
        for (ArmoryPiece piece : ArmoryPiece.COLUMNS) {
            ItemStack want = armory.shownPiece(set, piece.column());
            if (!ItemStack.matches(want, stand.getItemBySlot(piece.slot))) stand.setItemSlot(piece.slot, want.copy());
        }
        float yaw = (time * 1.8F * speed) % 360F;
        stand.setYRot(yaw); stand.yRotO = yaw;
        stand.yBodyRot = yaw; stand.yBodyRotO = yaw;
        stand.yHeadRot = yaw; stand.yHeadRotO = yaw;
        stand.tickCount = (int) ((long) time & 0x3FFFFFFF);

        long seed = armory.getBlockPos().asLong();
        float flicker = (0.88F + 0.12F * (float) Math.sin(time * 0.37 + seed)) * fade;
        float age = time - st[1];
        float buildY = age < ArmorShowcaseRenderer.BUILD_TICKS ? -0.05F + 2.15F * (age / ArmorShowcaseRenderer.BUILD_TICKS) : -1F;

        pose.pushPose();
        pose.translate(0.5, TOP + 0.01, 0.5);
        pose.scale(ArmoryTableRules.HOLO_SCALE, ArmoryTableRules.HOLO_SCALE, ArmoryTableRules.HOLO_SCALE);
        var holo = new ArmorShowcaseRenderer.Holo(new Matrix4f(pose.last().pose()).invert(), flicker, time, buildY,
            ArmorShowcaseRenderer.slices(seed, time));
        mannequin().render(stand, yaw, partial, pose, new ArmorShowcaseRenderer.HoloSource(buffers, holo, false), LightTexture.FULL_BRIGHT);
        if (FxBudget.allow(-1 - (int) (seed & 0x3FFFFFFF), Vec3.atCenterOf(armory.getBlockPos())))
            mannequin().render(stand, yaw, partial, pose, new ArmorShowcaseRenderer.HoloSource(buffers, holo, true), LightTexture.FULL_BRIGHT);
        pose.popPose();

        if (buildY < 0 || IrisCompat.isShadowPass()) return;
        VertexConsumer glow = SiFxBuffers.glow(buffers);
        Matrix4f m = pose.last().pose();
        ring(glow, m, TOP + 0.01F + buildY * ArmoryTableRules.HOLO_SCALE, 0F, 0.22F, 0.6F, 0.95F, 1F, 0.9F * flicker);
    }

    /** How ready a suit is, 0..1: its charge, less for what is damaged. */
    private static float ready(mio_icif_armory armory, int set) {
        float energy = 0F, whole = 0F;
        int cells = 0, pieces = 0;
        for (int c = 0; c < ArmoryPiece.COLUMNS.length; c++) {
            if (armory.shownPiece(set, c).isEmpty()) continue;
            byte b = armory.shownCondition(set, c);
            pieces++;
            whole += 1F - HangarMotion.damage(b) / 15F;
            float e = HangarMotion.energy(b);
            if (e < 0F) continue;
            cells++;
            energy += e;
        }
        return pieces == 0 ? 0F : whole / pieces * (cells == 0 ? 1F : energy / cells);
    }

    /** 0.1.11.292: the iris (and its launch column) at height {@code top} of the block, also on the display pod. */
    static void irisAt(PoseStack pose, MultiBufferSource buffers, float top, float open, int light, int tier) {
        float[] blade = new float[6];
        Matrix4f m = pose.last().pose();
        if (!IrisCompat.isShadowPass() && open > 0.01F) {
            VertexConsumer glow = SiFxBuffers.glow(buffers);
            int seg = FxLodRules.segments(20, tier);
            float r0 = ArmoryFxRules.IRIS_RADIUS * 0.96F;
            for (int s = 0; s < seg; s++) {
                double a0 = s * Math.PI * 2 / seg, a1 = (s + 1) * Math.PI * 2 / seg;
                float x0 = 0.5F + (float) Math.cos(a0) * r0, z0 = 0.5F + (float) Math.sin(a0) * r0;
                float x1 = 0.5F + (float) Math.cos(a1) * r0, z1 = 0.5F + (float) Math.sin(a1) * r0;
                put(glow, m, 0.5F, top + 0.001F, 0.5F, 0.65F, 0.96F, 1F, 0.95F * open);
                put(glow, m, x0, top + 0.001F, z0, 0.28F, 0.78F, 1F, 0.55F * open);
                put(glow, m, x1, top + 0.001F, z1, 0.28F, 0.78F, 1F, 0.55F * open);
                put(glow, m, 0.5F, top + 0.001F, 0.5F, 0.65F, 0.96F, 1F, 0.95F * open);
                if (tier < FxLodRules.FAR) {
                    float rr = 0.19F * open;
                    float cx0 = 0.5F + (float) Math.cos(a0) * rr, cz0 = 0.5F + (float) Math.sin(a0) * rr;
                    float cx1 = 0.5F + (float) Math.cos(a1) * rr, cz1 = 0.5F + (float) Math.sin(a1) * rr;
                    put(glow, m, cx0, top, cz0, 0.42F, 0.88F, 1F, 0.34F * open);
                    put(glow, m, cx1, top, cz1, 0.42F, 0.88F, 1F, 0.34F * open);
                    put(glow, m, cx1, top + 2.05F, cz1, 0.42F, 0.88F, 1F, 0F);
                    put(glow, m, cx0, top + 2.05F, cz0, 0.42F, 0.88F, 1F, 0F);
                }
            }
        }
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(IRIS));
        PoseStack.Pose p = pose.last();
        float y = top + 0.003F, r = ArmoryFxRules.IRIS_RADIUS;
        for (int i = 0; i < 6; i++) {
            ArmoryFxRules.blade(i, open, blade);
            blade(vc, p, blade[0], blade[1], y, light, r);
            blade(vc, p, blade[2], blade[3], y, light, r);
            blade(vc, p, blade[4], blade[5], y, light, r);
            blade(vc, p, blade[4], blade[5], y, light, r);
        }
    }

    private static void blade(VertexConsumer vc, PoseStack.Pose p, float x, float z, float y, int light, float r) {
        vc.addVertex(p, 0.5F + x, y, 0.5F + z).setColor(0xFFFFFFFF).setUv(0.5F + x / (2 * r), 0.5F + z / (2 * r))
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 1, 0);
    }

    // ------------------------------------------------------------------ helpers

    private static void ring(VertexConsumer vc, Matrix4f m, float y, float r0, float r1, float r, float g, float b, float a) {
        for (int s = 0; s < 24; s++) {
            double a0 = s * Math.PI * 2 / 24, a1 = (s + 1) * Math.PI * 2 / 24;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            put(vc, m, 0.5F + c0 * r0, y, 0.5F + s0 * r0, r, g, b, r0 == 0 ? a : 0F);
            put(vc, m, 0.5F + c1 * r0, y, 0.5F + s1 * r0, r, g, b, r0 == 0 ? a : 0F);
            put(vc, m, 0.5F + c1 * r1, y, 0.5F + s1 * r1, r, g, b, a);
            put(vc, m, 0.5F + c0 * r1, y, 0.5F + s0 * r1, r, g, b, a);
        }
    }

    private static void put(VertexConsumer vc, Matrix4f m, float x, float y, float z, float r, float g, float b, float a) {
        vc.addVertex(m, x, y, z).setColor(r, g, b, Math.max(0F, Math.min(1F, a)));
    }

    @Override
    public AABB getRenderBoundingBox(mio_icif_armory armory) {
        var p = armory.getBlockPos();
        return new AABB(p.getX() - 0.6, p.getY() - 0.1, p.getZ() - 0.6, p.getX() + 1.6, p.getY() + 2.4, p.getZ() + 1.6);
    }

    @Override
    public int getViewDistance() { return 48; }
}
