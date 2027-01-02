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
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * 0.1.11.290: the Armory holo table ({@link ArmoryTableRules}).
 * <ul>
 *   <li><b>Hologram:</b> one stored suit at a time stands on the shut iris as a small hologram (the projector's
 *       {@link ArmorShowcaseRenderer.HoloSource}), turning once while it is shown; a new suit builds up from the feet.</li>
 *   <li><b>Keys:</b> six keys in the comb on the front, one per suit; how far a key stands out tells the state of its suit
 *       ({@link ArmoryTableRules#key}). The slot between them carries light only while the table works or lacks something.</li>
 *   <li><b>Arms:</b> two folding arms on the back corners reach over the hologram while the table repairs and charges and
 *       when a unit goes in (the unit flashes in the chest of the hologram); sparks at the tools.</li>
 *   <li><b>Iris hatch:</b> six blades in the well open for a launch, with the launch column; the hologram steps aside.</li>
 * </ul>
 * Option {@code armory_fx}.
 */
public class ArmoryRenderer implements BlockEntityRenderer<mio_icif_armory> {
    static final ResourceLocation IRIS = ResourceLocation.fromNamespaceAndPath("mio_icif", "textures/block/armory/hall/iris.png");
    /** 0.1.11.445: the iris lies on the floor of the rim (14.4 px, the rim ends at 15.4 px); this much of the iris of a pod fits in it. */
    static final float TOP = 14.45F / 16F, IRIS_SIZE = 0.82F;
    private static final float PX = 1F / 16F;
    /** Arm shoulders (model space, front = north), upper arm and forearm lengths. */
    private static final float SHOULDER_Y = 17.2F / 16F, SHOULDER_Z = 14.1F / 16F, UPPER = 0.5F, FORE = 0.3F, TOOL = 3F / 16F;
    /** 0.1.11.301: the arm parts (Blockbench, batch AR1 b), each with its joint at (8, 0, 8) pointing along +y. */
    private static final ModelResourceLocation ARM_UPPER = part("arm_upper"), ARM_FORE = part("arm_fore"), ARM_TOOL = part("arm_tool"), KEY = part("key");
    /** The west edge of the first key and the step to the next one; the middle of the slot; the length of a key (tools/hangar/table.py). */
    private static final float KEY_X = 3.5F, KEY_STEP = 1.6F, KEY_Z = 1.35F, KEY_LONG = 4.2F;

    private static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("mio_icif", "block/producer/armory/" + name));
    }

    private final float[] arm = new float[3];
    /** 0.1.11.445: not for longer than the world on the screen: a stand holds on to it. */
    private static final Map<mio_icif_armory, ArmorStand> STANDS = ClientState.perReload(ClientState.perLevel(new WeakHashMap<>()));
    /** Per table: {shown suit, game time it came up, arm blend, last frame time, the height of each key}. */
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
        // without power nothing is projected
        int shown = lit ? ArmoryTableRules.featured(stored, armory.installSet(), armory.installTime(), gameTime) : -1;

        float[] st = states.computeIfAbsent(armory, a -> new float[]{-2, Float.NEGATIVE_INFINITY, 0, time, 0, 0, 0, 0, 0, 0});
        if (st[0] != shown) {
            st[1] = st[0] == -2 ? Float.NEGATIVE_INFINITY : time;
            st[0] = shown;
        }
        float dt = Math.max(0F, Math.min(4F, time - st[3]));
        st[2] = ArmoryTableRules.approach(st[2], working ? 1F : 0F, dt);
        st[3] = time;

        // model space (front = north) for the arms and the lights
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-(facing.toYRot() + 180F)));
        pose.translate(-0.5, 0, -0.5);
        float open = hatch(armory, partial, time);
        arms(pose, buffers, armory, st[2], open, time, above, tier);
        keys(pose, buffers, armory, stored, maint == ArmoryMaintenance.WORKING, st, dt, above);
        if (lit && !IrisCompat.isShadowPass()) slot(pose, buffers, maint, time);
        pose.popPose();

        if (!FcsClientConfig.armoryFx()) return;
        iris(pose, buffers, open, time, above, tier);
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

    // ------------------------------------------------------------------ keys

    private static int status(mio_icif_armory armory, int stored, boolean servicing, int set) {
        return ArmoryTableRules.status((stored >> set & 1) != 0, (armory.shownDeployed() >> set & 1) != 0, servicing, armory.repairLeft(set) > 0);
    }

    /** The six keys on the front: metal, so they can be read in the dark and with every effect off. */
    private static void keys(PoseStack pose, MultiBufferSource buffers, mio_icif_armory armory, int stored, boolean servicing, float[] st, float dt, int light) {
        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        for (int set = 0; set < mio_icif_armory.SETS; set++) {
            float want = ArmoryTableRules.key(status(armory, stored, servicing, set), ready(armory, set));
            st[4 + set] = st[4 + set] == 0F ? want : ArmoryTableRules.slide(st[4 + set], want, dt);
            pose.pushPose();
            pose.translate((KEY_X + set * KEY_STEP + 0.5F - 8F) * PX, (st[4 + set] - KEY_LONG) * PX, (KEY_Z - 8F) * PX);
            MinerRigRenderer.draw(KEY, pose, solid, 1F, 1F, 1F, light);
            pose.popPose();
        }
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

    /** The light in the slot under the keys: parcels that run out to both sides while the table works, a red breath when it lacks energy or mana. */
    private static void slot(PoseStack pose, MultiBufferSource buffers, int maint, float time) {
        if (maint == ArmoryMaintenance.IDLE) return;
        Matrix4f m = pose.last().pose();
        VertexConsumer glow = SiFxBuffers.glow(buffers);
        float[] c = new float[3];
        boolean works = maint == ArmoryMaintenance.WORKING;
        HangarMotion.colour(works ? 0F : 1F, c);
        float y = 14.53F * PX, z0 = 0.75F * PX, z1 = 1.95F * PX, run = time % 40F / 16F;
        for (int k = 0; k < 12; k++) {
            float u0 = Math.abs(k - 6) / 6F, u1 = Math.abs(k - 5) / 6F;      // 0 in the middle, 1 at both ends
            float a0 = works ? parcel(u0, run) : 0.3F + 0.3F * (float) Math.sin(time * 0.1F), a1 = works ? parcel(u1, run) : a0;
            float x0 = (3.2F + 0.8F * k) * PX, x1 = x0 + 0.8F * PX;
            put(glow, m, x0, y, z0, c[0], c[1], c[2], a0);
            put(glow, m, x0, y, z1, c[0], c[1], c[2], a0);
            put(glow, m, x1, y, z1, c[0], c[1], c[2], a1);
            put(glow, m, x1, y, z0, c[0], c[1], c[2], a1);
        }
    }

    private static float parcel(float u, float run) { return Math.max(0F, 0.9F - 2.2F * Math.abs(u - run)); }

    // ------------------------------------------------------------------ arms

    private void arms(PoseStack pose, MultiBufferSource buffers, mio_icif_armory armory, float w, float open, float time, int light, int tier) {
        for (int side = -1; side <= 1; side += 2) {
            ArmoryTableRules.armPose(w, time, side, arm);
            ArmoryTableRules.release(open, side, arm);
            pose.pushPose();
            pose.translate(side < 0 ? 2F * PX : 14F * PX, SHOULDER_Y, SHOULDER_Z);
            pose.mulPose(Axis.YP.rotation(arm[0]));
            pose.mulPose(Axis.XP.rotation(arm[1]));
            // not Sheets.cutoutBlockSheet(): that buffer is drawn at the end of the frame, after the hologram (translucent, no
            // depth write), and would paint over it; this type is drawn when the hologram asks for its own, so the hologram blends
            VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
            part(ARM_UPPER, pose, solid, light);
            pose.translate(0, UPPER, 0);
            pose.mulPose(Axis.XP.rotation(arm[2]));
            part(ARM_FORE, pose, solid, light);
            pose.translate(0, FORE, 0);
            part(ARM_TOOL, pose, solid, light);
            pose.translate(0, TOOL - 0.055F, 0);   // the glow and sparks at the tip of the tool
            if (w > 0.6F && open < 0.1F && !IrisCompat.isShadowPass()) {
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

    // ------------------------------------------------------------------ iris

    /** Six-blade iris in the well, its glow while open, and the launch column. */
    private void iris(PoseStack pose, MultiBufferSource buffers, float open, float time, int light, int tier) {
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.scale(IRIS_SIZE, 1F, IRIS_SIZE);
        pose.translate(-0.5, 0, -0.5);
        irisAt(pose, buffers, TOP, open, light, tier);
        pose.popPose();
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

    @EventBusSubscriber(modid = "mio_icif", value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {}

        @SubscribeEvent
        static void registerModels(ModelEvent.RegisterAdditional event) {
            event.register(ARM_UPPER);
            event.register(ARM_FORE);
            event.register(ARM_TOOL);
            event.register(KEY);
        }
    }
}
