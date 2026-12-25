package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.armory.ArmoryHangarBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryMaintenance;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.HangarRules;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.state.ClientState;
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
import net.minecraft.client.resources.model.ModelResourceLocation;
import com.miophas.singularity_iteration.common.client.render.MinerRigRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.core.Rotations;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.WeakHashMap;
import com.miophas.singularity_iteration.common.armory.WingmanService;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import net.minecraft.client.gui.Font;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * 0.1.11.293: the Armory hangar once built: the top frame over the four posts, light strips on the deck and the posts, six
 * racks in an arc round the back of the pad with the suits on them (the real gear on graphite mannequins at 0.55 size, in the
 * light of the world), and the iris of the pad that opens for Wingmen. A rack's strips: cyan with a suit, green while the
 * Armory services the suits, amber while the suit is out as a Wingman, dark when the suit is in a display pod or the rack is
 * empty.
 *
 * <p>0.1.11.306 (AR2 b, Blockbench): the beams, skirts, racks and rack lights are baked models; the code strips are gone. The rack
 * lights glow in the rack's colour.
 */
public class ArmoryHangarRenderer implements BlockEntityRenderer<ArmoryHangarBlockEntity> {
    private static final ModelResourceLocation BEAM = part("beam"), SKIRT = part("skirt"), RACK = part("rack"), RACK_LIGHT = part("rack_light");

    /** Fetched per part: the suits in between end the previous buffer when another type is asked for. */
    private static VertexConsumer solid(MultiBufferSource buffers) {
        return buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
    }

    private static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("mio_icif", "block/producer/armory/hangar/" + name));
    }

    /** 0.1.11.445: not for longer than the world on the screen: a stand holds on to it. */
    private static final Map<ArmoryHangarBlockEntity, ArmorStand[]> STANDS = ClientState.perReload(ClientState.perLevel(new WeakHashMap<>()));
    private ArmorShowcaseRenderer.MannequinRenderer renderer;
    private final HangarHallRenderer hall = new HangarHallRenderer(this::renderer);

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
        if (hangar.hall()) {
            hall.render(hangar, partial, pose, buffers);
            return;
        }
        float time = level.getGameTime() + partial;
        int inside = LevelRenderer.getLightColor(level, hangar.getBlockPos().above());
        mio_icif_armory armory = hangar.armoryPos() != null && level.getBlockEntity(hangar.armoryPos()) instanceof mio_icif_armory a ? a : null;
        boolean working = armory != null && armory.shownMaintenance() == ArmoryMaintenance.WORKING;

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-(hangar.facing().toYRot() + 180F)));
        // 0.1.11.306 (AR2 b): beams over the post tops and the skirts round the deck, each turned four times round the centre
        for (int q = 0; q < 4; q++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(q * 90F));
            pose.pushPose();
            pose.translate(-1F, 2F, -1.5F);   // the file's (0, y, 8) on the north-west post top
            MinerRigRenderer.draw(BEAM, pose, solid(buffers), 1F, 1F, 1F, inside);
            pose.popPose();
            pose.translate(-0.5F, 0F, -1.5F);   // the file's z 0 on the outer face of the north decks
            MinerRigRenderer.draw(SKIRT, pose, solid(buffers), 1F, 1F, 1F, inside);
            pose.popPose();
        }
        // racks and suits
        ArmorStand[] st = STANDS.computeIfAbsent(hangar, x -> new ArmorStand[HangarRules.RACKS]);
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
            pose.pushPose();
            pose.translate(-0.5F, 0F, -0.5F);
            MinerRigRenderer.draw(RACK, pose, solid(buffers), 1F, 1F, 1F, inside);
            int c = colours[i];
            MinerRigRenderer.draw(RACK_LIGHT, pose, solid(buffers), (c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F, LightTexture.FULL_BRIGHT);
            pose.popPose();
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
                pose.translate(0, HangarRules.SUIT_FEET, -0.64F / 16F);   // AR2 b: feet on the stand point (8, 1.6, 7.36)
                float s = HangarRules.SUIT_SCALE;
                pose.scale(s, s, s);
                renderer().render(stand, 180F, partial, pose, buffers, inside);
                pose.popPose();
            }
            pose.popPose();
        }
        pose.popPose();

        // the pad: its ring and the iris (Wingmen)
        int tier = FxBudget.tier(Vec3.atCenterOf(hangar.getBlockPos()));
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
        if (hangar.hall()) return HangarHallRenderer.bounds(p);
        return new AABB(p.getX() - 1.5, p.getY(), p.getZ() - 1.5, p.getX() + 2.5, p.getY() + 5.2, p.getZ() + 2.5);
    }

    @Override
    public int getViewDistance() { return 64; }

    @EventBusSubscriber(modid = "mio_icif", value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {}

        @SubscribeEvent
        static void registerModels(ModelEvent.RegisterAdditional event) {
            event.register(BEAM);
            event.register(SKIRT);
            event.register(RACK);
            event.register(RACK_LIGHT);
            event.register(HangarHallRenderer.HEAD);
            event.register(HangarHallRenderer.GLOW);
        }
    }

    /** 0.1.11.304 (C1): the green of a rack whose suit is repaired after being shot down, breathing slowly. */
    private static int breathe(float time) {
        float k = 0.35F + 0.65F * (0.5F + 0.5F * (float) Math.sin(time * 0.08F));
        return (int) (0x7C * k) << 16 | (int) (0xFF * k) << 8 | (int) (0x8C * k);
    }

    /** 0.1.11.304 (C1): the time left of the repair, small, over the rack (on its front, like the suit). */
    private static void countdown(PoseStack pose, MultiBufferSource buffers, int ticks) {
        var font = Minecraft.getInstance().font;
        String text = Quantity.duration((ticks + 19) / 20);
        pose.pushPose();
        pose.translate(0, HangarRules.RACK_HEIGHT + 0.25, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180F));
        float s = 0.014F;
        pose.scale(s, -s, s);      // 0.1.11.445: it was mirrored, so nobody on the pad could see it
        font.drawInBatch(text, -font.width(text) / 2F, 0, 0xFF7CFF9A, false, pose.last().pose(), buffers,
            Font.DisplayMode.NORMAL, 0x60000000, 0xF000F0);
        pose.popPose();
    }
}
