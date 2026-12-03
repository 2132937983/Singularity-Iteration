// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.ArmoryBlock;
import com.miophas.singularity_iteration.common.armory.ArmoryMaintenance;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxLodRules;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.ModelResourceLocation;
import com.miophas.singularity_iteration.common.client.render.MinerRigRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.Rotations;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.290: the Armory holo table ({@link ArmoryTableRules}).
 * <ul>
 *   <li><b>Hologram:</b> one stored suit at a time stands on the shut iris as a small hologram (the projector's
 *       {@link ArmorShowcaseRenderer.HoloSource}), turning once while it is shown; a new suit builds up from the feet.</li>
 *   <li><b>Status lights:</b> six lights on the front rim (cyan stored, amber out as a Wingman, green being serviced, dark
 *       empty); the shown suit's light is larger. 0.1.11.301: the front screen became a port like the sides.</li>
 *   <li><b>Arms:</b> two folding arms on the back corners reach over the hologram while the table repairs and charges and
 *       when a unit goes in (the unit flashes in the chest of the hologram); sparks at the tools.</li>
 *   <li><b>Iris hatch:</b> six blades in the well open for a launch, with the launch column; the hologram steps aside.</li>
 * </ul>
 * Option {@code armory_fx}.
 */
public class ArmoryRenderer implements BlockEntityRenderer<mio_icif_armory> {
    static final ResourceLocation IRIS = ResourceLocation.fromNamespaceAndPath("mio_icif", "textures/block/armory_iris.png");
    static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath("mio_icif", "textures/block/armory/armory_white_panel.png");
    static final ResourceLocation GUNMETAL = ResourceLocation.fromNamespaceAndPath("mio_icif", "textures/block/armory/armory_gunmetal.png");
    /** 0.1.11.301 (AR1 b): on the glowing floor of the well (13 px, below the 15 px deck and 16 px rim). */
    static final float TOP = 13.05F / 16F;
    private static final float PX = 1F / 16F;
    /** Arm shoulders (model space, front = north), upper arm and forearm lengths. */
    private static final float SHOULDER_Y = 17.2F / 16F, SHOULDER_Z = 14.1F / 16F, UPPER = 0.5F, FORE = 0.3F, TOOL = 3F / 16F;
    /** 0.1.11.301: the arm parts (Blockbench, batch AR1 b), each with its joint at (8, 0, 8) pointing along +y. */
    private static final ModelResourceLocation ARM_UPPER = part("arm_upper"), ARM_FORE = part("arm_fore"), ARM_TOOL = part("arm_tool");

    private static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("mio_icif", "block/producer/armory/" + name));
    }
    private static final float[][] STATUS_RGB = {{0.22F, 0.27F, 0.32F}, {0.25F, 0.86F, 1F}, {1F, 0.70F, 0.28F}, {0.48F, 1F, 0.70F}, {0.48F, 1F, 0.55F}};

    private final float[] arm = new float[3];
    private final Map<mio_icif_armory, ArmorStand> stands = new WeakHashMap<>();
    /** Per table: {shown suit, game time it came up, arm blend, last frame time}. */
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
        Direction facing = state.hasProperty(ArmoryBlock.FACING) ? state.getValue(ArmoryBlock.FACING) : Direction.NORTH;
        int above = LevelRenderer.getLightColor(level, armory.getBlockPos().above());
        Vec3 center = Vec3.atCenterOf(armory.getBlockPos());
        int tier = FxBudget.tier(center);

        // suits: stored, out, being serviced
        int stored = 0;
        for (int set = 0; set < mio_icif_armory.SETS; set++) {
            for (int c = 0; c < 4; c++) if (!armory.shownPiece(set, c).isEmpty()) { stored |= 1 << set; break; }
        }
        int maint = armory.shownMaintenance();
        long installAge = armory.installSet() >= 0 ? gameTime - armory.installTime() : Long.MAX_VALUE;
        boolean working = lit && (maint == ArmoryMaintenance.WORKING || ArmoryTableRules.installing(installAge));
        int shown = ArmoryTableRules.featured(stored, armory.installSet(), armory.installTime(), gameTime);

        float[] st = states.computeIfAbsent(armory, a -> new float[]{-2, Float.NEGATIVE_INFINITY, 0, time});
        if (st[0] != shown) {
            st[1] = st[0] == -2 ? Float.NEGATIVE_INFINITY : time;
            st[0] = shown;
        }
        st[2] = ArmoryTableRules.approach(st[2], working ? 1F : 0F, Math.min(4F, time - st[3]));
        st[3] = time;

        // model space (front = north) for the arms and the lights
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-(facing.toYRot() + 180F)));
        pose.translate(-0.5, 0, -0.5);
        arms(pose, buffers, armory, st[2], time, above, tier);
        if (!IrisCompat.isShadowPass()) {
            VertexConsumer glow = SiFxBuffers.glow(buffers);
            lights(glow, pose.last().pose(), armory, stored, maint == ArmoryMaintenance.WORKING, shown, lit, time);
        }
        pose.popPose();

        if (!FcsClientConfig.armoryFx()) return;
        float open = hatch(armory, partial, time);
        iris(pose, buffers, open, time, above, tier);
        maintenance(pose, buffers, maint, time, tier);
        double camDistSqr = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(center);
        if (shown >= 0 && open < 0.3F && camDistSqr < ArmoryFxRules.ICON_RANGE * ArmoryFxRules.ICON_RANGE) {
            hologram(pose, buffers, armory, shown, st, time, partial, working ? 3F : 1F, 1F - open / 0.3F);
        }
        if (shown >= 0 && installAge < ArmoryTableRules.INSTALL_WORK && !IrisCompat.isShadowPass()) {
            float k = (installAge + partial - ArmoryTableRules.INSTALL_FLASH) / 10F;
            if (k >= 0 && k <= 1) {
                VertexConsumer glow = SiFxBuffers.glow(buffers);
                float y = TOP + 1.32F * ArmoryTableRules.HOLO_SCALE;
                disc(glow, pose.last().pose(), 0.5F, y, 0.5F, 0.02F + 0.22F * k, 0.6F, 1F, 1F, 0.9F * (1 - k));
            }
        }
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
    public static boolean suitsShown(net.minecraft.core.BlockPos pos) {
        if (com.miophas.singularity_iteration.common.client.render.IrisCompat.isShadowPass()) return false;
        var cam = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        return cam.distanceToSqr(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5) <= SUIT_DISTANCE * SUIT_DISTANCE;
    }

    /** 0.1.11.292: how far a hatch at {@code top} is open for the pieces launching from it or landing in it. */
    static float hatchAt(net.minecraft.world.level.Level level, Vec3 top, float partial) {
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

    private static final java.util.List<ArmoryPieceEntity> PIECES = new java.util.ArrayList<>();
    private static net.minecraft.world.level.Level piecesIn;
    private static long piecesAt = Long.MIN_VALUE;

    /**
     * 0.1.11.298: the flying pieces of the level, found once a game tick: every hatch on screen searched the 48-block cube
     * round it each frame (and again in the shadow pass).
     */
    private static java.util.List<ArmoryPieceEntity> pieces(net.minecraft.world.level.Level level) {
        long now = level.getGameTime();
        if (level != piecesIn || now != piecesAt) {
            piecesIn = level;
            piecesAt = now;
            PIECES.clear();
            if (level instanceof net.minecraft.client.multiplayer.ClientLevel client)
                for (net.minecraft.world.entity.Entity e : client.entitiesForRendering())
                    if (e instanceof ArmoryPieceEntity piece) PIECES.add(piece);
        }
        return PIECES;
    }

    // ------------------------------------------------------------------ hologram

    private void hologram(PoseStack pose, MultiBufferSource buffers, mio_icif_armory armory, int set, float[] st, float time, float partial,
                          float speed, float fade) {
        ArmorStand stand = stands.computeIfAbsent(armory, a -> {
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

        if (IrisCompat.isShadowPass()) return;
        VertexConsumer glow = SiFxBuffers.glow(buffers);
        Matrix4f m = pose.last().pose();
        // projection cone from the iris up to the figure
        float h = 2F * ArmoryTableRules.HOLO_SCALE;
        for (int s = 0; s < 16; s++) {
            double a0 = s * Math.PI * 2 / 16, a1 = (s + 1) * Math.PI * 2 / 16;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            put(glow, m, 0.5F + c0 * 0.10F, TOP + 0.01F, 0.5F + s0 * 0.10F, 0.30F, 0.88F, 1F, 0.16F * flicker);
            put(glow, m, 0.5F + c1 * 0.10F, TOP + 0.01F, 0.5F + s1 * 0.10F, 0.30F, 0.88F, 1F, 0.16F * flicker);
            put(glow, m, 0.5F + c1 * 0.24F, TOP + h, 0.5F + s1 * 0.24F, 0.30F, 0.88F, 1F, 0F);
            put(glow, m, 0.5F + c0 * 0.24F, TOP + h, 0.5F + s0 * 0.24F, 0.30F, 0.88F, 1F, 0F);
        }
        if (buildY >= 0) ring(glow, m, TOP + 0.01F + buildY * ArmoryTableRules.HOLO_SCALE, 0F, 0.22F, 0.6F, 0.95F, 1F, 0.9F * flicker);
    }

    // ------------------------------------------------------------------ status lights and screen

    private static int status(mio_icif_armory armory, int stored, boolean servicing, int set) {
        return ArmoryTableRules.status((stored >> set & 1) != 0, (armory.shownDeployed() >> set & 1) != 0, servicing, armory.repairLeft(set) > 0);
    }

    /** Six lights on the front rim of the well. */
    private static void lights(VertexConsumer vc, Matrix4f m, mio_icif_armory armory, int stored, boolean servicing, int shown, boolean lit, float time) {
        float y = 16.02F * PX, z = 2.35F * PX;   // on the status rail (top 16 px, z 1.5–3.2)
        for (int set = 0; set < mio_icif_armory.SETS; set++) {
            int s = status(armory, stored, servicing, set);
            float[] c = STATUS_RGB[s];
            float a = !lit ? 0.12F : s == ArmoryTableRules.EMPTY ? 0.35F
                : s == ArmoryTableRules.WORKING ? 0.55F + 0.45F * (float) Math.sin(time * 0.3F + set)
                : s == ArmoryTableRules.REPAIR ? 0.35F + 0.55F * (0.5F + 0.5F * (float) Math.sin(time * 0.08F + set)) : 0.9F;
            float x = (4.25F + set * 1.5F) * PX, r = (set == shown ? 0.62F : 0.42F) * PX;
            put(vc, m, x - r, y, z - r, c[0], c[1], c[2], a);
            put(vc, m, x - r, y, z + r, c[0], c[1], c[2], a);
            put(vc, m, x + r, y, z + r, c[0], c[1], c[2], a);
            put(vc, m, x + r, y, z - r, c[0], c[1], c[2], a);
        }
    }

    // ------------------------------------------------------------------ arms

    private void arms(PoseStack pose, MultiBufferSource buffers, mio_icif_armory armory, float w, float time, int light, int tier) {
        for (int side = -1; side <= 1; side += 2) {
            ArmoryTableRules.armPose(w, time, side, arm);
            pose.pushPose();
            pose.translate(side < 0 ? 2F * PX : 14F * PX, SHOULDER_Y, SHOULDER_Z);
            pose.mulPose(Axis.YP.rotation(arm[0]));
            pose.mulPose(Axis.XP.rotation(arm[1]));
            // not Sheets.cutoutBlockSheet(): that buffer is drawn at the end of the frame, after the hologram (translucent, no
            // depth write), and would paint over it; this type is drawn when the hologram asks for its own, so the hologram blends
            VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS));
            part(ARM_UPPER, pose, solid, light);
            pose.translate(0, UPPER, 0);
            pose.mulPose(Axis.XP.rotation(arm[2]));
            part(ARM_FORE, pose, solid, light);
            pose.translate(0, FORE, 0);
            part(ARM_TOOL, pose, solid, light);
            pose.translate(0, TOOL - 0.055F, 0);   // the glow and sparks at the tip of the tool
            if (w > 0.6F && !IrisCompat.isShadowPass()) {
                VertexConsumer glow = SiFxBuffers.glow(buffers);
                float a = (w - 0.6F) / 0.4F * (0.6F + 0.4F * (float) Math.sin(time * 1.3F + side));
                disc(glow, pose.last().pose(), 0F, 0.055F, 0F, 0.045F, 0.55F, 0.95F, 1F, a);
                if (tier < FxLodRules.FAR && armory.getLevel().random.nextFloat() < 0.04F) {
                    Vector3f tip = pose.last().pose().transformPosition(0, 0.06F, 0, new Vector3f());
                    var p = armory.getBlockPos();
                    armory.getLevel().addParticle(ParticleTypes.ELECTRIC_SPARK, p.getX() + tip.x(), p.getY() + tip.y(), p.getZ() + tip.z(),
                        (armory.getLevel().random.nextDouble() - 0.5) * 0.06, 0.02, (armory.getLevel().random.nextDouble() - 0.5) * 0.06);
                }
            }
            pose.popPose();
        }
    }

    /** One arm part with its joint at the current origin. */
    private static void part(ModelResourceLocation model, PoseStack pose, VertexConsumer vc, int light) {
        pose.pushPose();
        pose.translate(-0.5F, 0F, -0.5F);
        MinerRigRenderer.draw(model, pose, vc, 1F, 1F, 1F, light);
        pose.popPose();
    }

    /** A textured box (block texture, unwrapped per face). */
    static void cuboid(MultiBufferSource buffers, ResourceLocation texture, PoseStack pose, float x0, float y0, float z0,
                               float x1, float y1, float z1, int light) {
        // fetched per box: an unbatched source ends the previous buffer when another type is asked for
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutout(texture));
        PoseStack.Pose p = pose.last();
        face(vc, p, light, 0, 0, -1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        face(vc, p, light, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        face(vc, p, light, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        face(vc, p, light, 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        face(vc, p, light, 0, 1, 0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        face(vc, p, light, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
    }

    private static void face(VertexConsumer vc, PoseStack.Pose p, int light, float nx, float ny, float nz, float... v) {
        float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        for (int i = 0; i < 4; i++) {
            vc.addVertex(p, v[i * 3], v[i * 3 + 1], v[i * 3 + 2]).setColor(0xFFFFFFFF).setUv(uv[i][0] * 0.25F, uv[i][1] * 0.25F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        }
    }

    // ------------------------------------------------------------------ iris and maintenance

    /** Six-blade iris in the well, its glow while open, and the launch column. */
    private void iris(PoseStack pose, MultiBufferSource buffers, float open, float time, int light, int tier) {
        irisAt(pose, buffers, TOP, open, light, tier);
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

    /** Floor ring in the status colour; while working a scan ring runs up through the hologram (additive). */
    private static void maintenance(PoseStack pose, MultiBufferSource buffers, int state, float time, int tier) {
        if (state == ArmoryMaintenance.IDLE || IrisCompat.isShadowPass()) return;
        float r, g, b, a;
        switch (state) {
            case ArmoryMaintenance.WORKING -> { r = 0.48F; g = 1F; b = 0.70F; a = 0.62F; }
            case ArmoryMaintenance.NEED_POWER -> { r = 1F; g = 0.66F; b = 0.22F; a = 0.35F + 0.35F * (float) Math.sin(time * 0.3F); }
            default -> { r = 0.72F; g = 0.47F; b = 1F; a = 0.35F + 0.35F * (float) Math.sin(time * 0.3F); }
        }
        VertexConsumer vc = SiFxBuffers.glow(buffers);
        Matrix4f m = pose.last().pose();
        int seg = FxLodRules.segments(36, tier);
        for (int s = 0; s < seg; s++) {
            double a0 = s * Math.PI * 2 / seg, a1 = (s + 1) * Math.PI * 2 / seg;
            float arc = state == ArmoryMaintenance.WORKING ? 0.35F + 0.65F * (float) Math.pow(Math.max(0, Math.cos(a0 * 3 - time * 0.12F)), 6) : 1F;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            put(vc, m, 0.5F + c0 * 0.80F, 0.015F, 0.5F + s0 * 0.80F, r, g, b, a * arc);
            put(vc, m, 0.5F + c1 * 0.80F, 0.015F, 0.5F + s1 * 0.80F, r, g, b, a * arc);
            put(vc, m, 0.5F + c1 * 0.89F, 0.015F, 0.5F + s1 * 0.89F, r, g, b, 0F);
            put(vc, m, 0.5F + c0 * 0.89F, 0.015F, 0.5F + s0 * 0.89F, r, g, b, 0F);
        }
        if (state == ArmoryMaintenance.WORKING) {
            float u = 0.5F - 0.5F * (float) Math.cos(time * 0.09F);
            ring(vc, m, TOP + 0.02F + u * 2F * ArmoryTableRules.HOLO_SCALE, 0.16F, 0.24F, r, g, b, 0.7F);
        }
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

    /** A flat glowing disc (bright centre, soft edge). */
    private static void disc(VertexConsumer vc, Matrix4f m, float cx, float y, float cz, float rad, float r, float g, float b, float a) {
        for (int s = 0; s < 12; s++) {
            double a0 = s * Math.PI * 2 / 12, a1 = (s + 1) * Math.PI * 2 / 12;
            put(vc, m, cx, y, cz, r, g, b, a);
            put(vc, m, cx, y, cz, r, g, b, a);
            put(vc, m, cx + (float) Math.cos(a1) * rad, y, cz + (float) Math.sin(a1) * rad, r, g, b, 0F);
            put(vc, m, cx + (float) Math.cos(a0) * rad, y, cz + (float) Math.sin(a0) * rad, r, g, b, 0F);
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

    @net.neoforged.fml.common.EventBusSubscriber(modid = "mio_icif", value = net.neoforged.api.distmarker.Dist.CLIENT)
    public static final class Registration {
        private Registration() {}

        @net.neoforged.bus.api.SubscribeEvent
        static void registerModels(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) {
            event.register(ARM_UPPER);
            event.register(ARM_FORE);
            event.register(ARM_TOOL);
        }
    }
}
