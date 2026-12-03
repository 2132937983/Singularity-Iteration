package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.ArmoryHangarBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryMaintenance;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.HangarRules;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 0.1.11.293: the Armory hangar once built: the top frame over the four posts, light strips on the deck and the posts, six
 * racks in an arc round the back of the pad with the suits on them (the real gear on graphite mannequins at 0.55 size, in the
 * light of the world), and the iris of the pad that opens for Wingmen. A rack's strips: cyan with a suit, green while the
 * Armory services the suits, amber while the suit is out as a Wingman, dark when the suit is in a display pod or the rack is
 * empty.
 */
public class ArmoryHangarRenderer implements BlockEntityRenderer<ArmoryHangarBlockEntity> {
    private final Map<ArmoryHangarBlockEntity, ArmorStand[]> stands = new WeakHashMap<>();
    private ArmorShowcaseRenderer.MannequinRenderer renderer;

    public ArmoryHangarRenderer(BlockEntityRendererProvider.Context context) {}

    private ArmorShowcaseRenderer.MannequinRenderer renderer() {
        if (renderer == null) {
            Minecraft mc = Minecraft.getInstance();
            renderer = new ArmorShowcaseRenderer.MannequinRenderer(new EntityRendererProvider.Context(mc.getEntityRenderDispatcher(),
                mc.getItemRenderer(), mc.getBlockRenderer(), mc.getEntityRenderDispatcher().getItemInHandRenderer(), mc.getResourceManager(),
                mc.getEntityModels(), mc.font));
        }
        return renderer;
    }

    @Override
    public void render(ArmoryHangarBlockEntity hangar, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var level = hangar.getLevel();
        if (level == null || !hangar.formed()) return;
        float time = level.getGameTime() + partial;
        int inside = LevelRenderer.getLightColor(level, hangar.getBlockPos().above());
        mio_icif_armory armory = hangar.armoryPos() != null && level.getBlockEntity(hangar.armoryPos()) instanceof mio_icif_armory a ? a : null;
        boolean working = armory != null && armory.shownMaintenance() == ArmoryMaintenance.WORKING;

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-(hangar.facing().toYRot() + 180F)));
        // frame: beams over the post tops
        float t0 = 2.86F, t1 = 3.0F, h = 0.07F;
        for (int s = -1; s <= 1; s += 2) {
            ArmoryRenderer.cuboid(buffers, ArmoryRenderer.GUNMETAL, pose, -1 - h, t0, s - h, 1 + h, t1, s + h, inside);
            ArmoryRenderer.cuboid(buffers, ArmoryRenderer.GUNMETAL, pose, s - h, t0, -1 + h, s + h, t1, 1 - h, inside);
        }
        // racks and suits
        ArmorStand[] st = stands.computeIfAbsent(hangar, x -> new ArmorStand[HangarRules.RACKS]);
        int[] colours = new int[HangarRules.RACKS];
        boolean suits = ArmoryRenderer.suitsShown(hangar.getBlockPos());   // 0.1.11.298
        for (int i = 0; i < HangarRules.RACKS; i++) {
            boolean shown = (hangar.rackMask() >> i & 1) != 0 && armory != null;
            boolean any = false;
            if (shown) for (int c = 0; c < ArmoryPiece.COLUMNS.length; c++) any |= !armory.shownPiece(i, c).isEmpty();
            boolean out = shown && (armory.shownDeployed() >> i & 1) != 0;
            boolean repair = shown && armory.repairLeft(i) > 0;   // 0.1.11.304 (C1): shot down, the rack breathes green
            colours[i] = !shown ? 0x2A3038 : out ? 0xFFB347 : !any ? 0x2A3038 : repair ? breathe(time + i * 7) : working ? 0x7CFF9A : 0x55D8FF;
            double[] o = HangarRules.rackOffset(i);
            pose.pushPose();
            pose.translate(o[0], HangarRules.FLOOR, o[1]);
            pose.mulPose(Axis.YP.rotation((float) HangarRules.rackAngle(i)));
            rack(buffers, pose, inside);
            if (repair && !IrisCompat.isShadowPass()) countdown(pose, buffers, armory.repairLeft(i));   // 0.1.11.304 (C1)
            if (any && suits) {
                ArmorStand stand = st[i];
                if (stand == null) st[i] = stand = mannequin(hangar);
                for (ArmoryPiece piece : ArmoryPiece.COLUMNS) {
                    ItemStack want = armory.shownPiece(i, piece.column());
                    if (!ItemStack.matches(want, stand.getItemBySlot(piece.slot))) stand.setItemSlot(piece.slot, want.copy());
                }
                stand.tickCount = (int) (level.getGameTime() & 0x3FFFFFFF);
                pose.pushPose();
                pose.translate(0, 0.05, -0.04);
                float s = HangarRules.SUIT_SCALE;
                pose.scale(s, s, s);
                renderer().render(stand, 180F, partial, pose, buffers, inside);
                pose.popPose();
            }
            pose.popPose();
        }
        if (!IrisCompat.isShadowPass()) strips(pose, buffers, colours);
        pose.popPose();

        // the pad: its ring and the iris (Wingmen)
        int tier = com.miophas.singularity_iteration.common.client.render.FxBudget.tier(net.minecraft.world.phys.Vec3.atCenterOf(hangar.getBlockPos()));
        float open = Math.max(ArmoryRenderer.hatchAt(level, hangar.padTop(), partial), WingmanDeployFx.hatchOpen(hangar.getBlockPos(), time));
        ArmoryRenderer.irisAt(pose, buffers, 1.004F, open, inside, tier);
        if (!IrisCompat.isShadowPass()) {
            VertexConsumer glow = SiFxBuffers.glow(buffers);
            Matrix4f m = pose.last().pose();
            float pulse = 0.55F + 0.15F * (float) Math.sin(time * 0.08);
            for (int s = 0; s < 32; s++) {
                double a0 = s * Math.PI * 2 / 32, a1 = (s + 1) * Math.PI * 2 / 32;
                ring(glow, m, a0, a1, 0.40F, 0.47F, 1.003F, 0.33F, 0.85F, 1F, pulse);
            }
        }
    }

    /** One rack in its own frame: the front (towards the pad) is -z. */
    private static void rack(MultiBufferSource buffers, PoseStack pose, int light) {
        float w = 0.31F, top = HangarRules.RACK_HEIGHT;
        ArmoryRenderer.cuboid(buffers, ArmoryRenderer.GUNMETAL, pose, -w, 0, 0.18F, w, top, 0.26F, light);
        ArmoryRenderer.cuboid(buffers, ArmoryRenderer.WHITE, pose, -w, top - 0.08F, -0.06F, w, top, 0.26F, light);
        ArmoryRenderer.cuboid(buffers, ArmoryRenderer.WHITE, pose, -0.25F, 0, -0.24F, 0.25F, 0.05F, 0.18F, light);
        ArmoryRenderer.cuboid(buffers, ArmoryRenderer.WHITE, pose, -0.05F, 1.05F, 0.10F, 0.05F, 1.25F, 0.18F, light);   // back clamp
    }

    /** Solid, full-bright strips: deck edge, posts, and each rack in its colour. */
    private static void strips(PoseStack pose, MultiBufferSource buffers, int[] colours) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(ArmorShowcaseRenderer.STRIP));
        Matrix4f m = pose.last().pose();
        float e = 1.503F, y0 = 0.87F, y1 = 0.91F;
        float r = 0.33F, g = 0.85F, b = 1F;
        quad(vc, m, -1.5F, y0, -e, 1.5F, y1, -e, r, g, b);
        quad(vc, m, -1.5F, y0, e, 1.5F, y1, e, r, g, b);
        quad(vc, m, -e, y0, -1.5F, -e, y1, 1.5F, r, g, b);
        quad(vc, m, e, y0, -1.5F, e, y1, 1.5F, r, g, b);
        float p = 1F + 3F / 32F + 0.003F, w = 0.012F;
        for (int sx = -1; sx <= 1; sx += 2)
            for (int sz = -1; sz <= 1; sz += 2) {
                quad(vc, m, sx - w, 1.10F, sz * p, sx + w, 2.80F, sz * p, r, g, b);
                quad(vc, m, sx * p, 1.10F, sz - w, sx * p, 2.80F, sz + w, r, g, b);
            }
        for (int i = 0; i < colours.length; i++) {
            int c = colours[i];
            float cr = (c >> 16 & 255) / 255F, cg = (c >> 8 & 255) / 255F, cb = (c & 255) / 255F;
            double[] o = HangarRules.rackOffset(i);
            pose.pushPose();
            pose.translate(o[0], HangarRules.FLOOR, o[1]);
            pose.mulPose(Axis.YP.rotation((float) HangarRules.rackAngle(i)));
            Matrix4f k = pose.last().pose();
            float z = 0.177F;
            quad(vc, k, -0.30F, 0.10F, z, -0.28F, 1.70F, z, cr, cg, cb);
            quad(vc, k, 0.28F, 0.10F, z, 0.30F, 1.70F, z, cr, cg, cb);
            quad(vc, k, -0.30F, HangarRules.RACK_HEIGHT - 0.10F, -0.063F, 0.30F, HangarRules.RACK_HEIGHT - 0.075F, -0.063F, cr, cg, cb);
            pose.popPose();
        }
    }

    /** A vertical quad from (x0, y0, z0) to (x1, y1, z1) (constant x or constant z). */
    private static void quad(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float r, float g, float b) {
        vertex(vc, m, x0, y0, z0, r, g, b);
        vertex(vc, m, x1, y0, z1, r, g, b);
        vertex(vc, m, x1, y1, z1, r, g, b);
        vertex(vc, m, x0, y1, z0, r, g, b);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, float z, float r, float g, float b) {
        vc.addVertex(m, x, y, z).setColor(r, g, b, 1F).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    private static void ring(VertexConsumer vc, Matrix4f m, double a0, double a1, float r0, float r1, float y, float r, float g, float b, float a) {
        float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
        vc.addVertex(m, 0.5F + c0 * r0, y, 0.5F + s0 * r0).setColor(r, g, b, a);
        vc.addVertex(m, 0.5F + c1 * r0, y, 0.5F + s1 * r0).setColor(r, g, b, a);
        vc.addVertex(m, 0.5F + c1 * r1, y, 0.5F + s1 * r1).setColor(r, g, b, 0F);
        vc.addVertex(m, 0.5F + c0 * r1, y, 0.5F + s0 * r1).setColor(r, g, b, 0F);
    }

    private static ArmorStand mannequin(ArmoryHangarBlockEntity hangar) {
        ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, hangar.getLevel());
        stand.setNoBasePlate(true);
        stand.setShowArms(true);
        stand.setLeftArmPose(new Rotations(-4, 0, -10));
        stand.setRightArmPose(new Rotations(-4, 0, 10));
        stand.setPos(hangar.getBlockPos().getX() + 0.5, hangar.getBlockPos().getY() + 1, hangar.getBlockPos().getZ() + 0.5);
        stand.setYRot(180F); stand.yRotO = 180F;
        stand.yBodyRot = 180F; stand.yBodyRotO = 180F;
        stand.yHeadRot = 180F; stand.yHeadRotO = 180F;
        return stand;
    }

    @Override
    public AABB getRenderBoundingBox(ArmoryHangarBlockEntity hangar) {
        var p = hangar.getBlockPos();
        return new AABB(p.getX() - 1.5, p.getY(), p.getZ() - 1.5, p.getX() + 2.5, p.getY() + 5.2, p.getZ() + 2.5);
    }

    @Override
    public int getViewDistance() { return 64; }

    /** 0.1.11.304 (C1): the green of a rack whose suit is repaired after being shot down, breathing slowly. */
    private static int breathe(float time) {
        float k = 0.35F + 0.65F * (0.5F + 0.5F * (float) Math.sin(time * 0.08F));
        return (int) (0x7C * k) << 16 | (int) (0xFF * k) << 8 | (int) (0x8C * k);
    }

    /** 0.1.11.304 (C1): the time left of the repair, small, over the rack (on its front, like the suit). */
    private static void countdown(PoseStack pose, MultiBufferSource buffers, int ticks) {
        var font = Minecraft.getInstance().font;
        String text = com.miophas.singularity_iteration.common.armory.WingmanService.formatSeconds((ticks + 19) / 20);
        pose.pushPose();
        pose.translate(0, HangarRules.RACK_HEIGHT + 0.25, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180F));
        float s = 0.014F;
        pose.scale(-s, -s, s);
        font.drawInBatch(text, -font.width(text) / 2F, 0, 0xFF7CFF9A, false, pose.last().pose(), buffers,
            net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0x60000000, 0xF000F0);
        pose.popPose();
    }
}
