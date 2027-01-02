package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.client.handheld.HandheldRenderer;
import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.advent.Schedule;
import com.miophas.singularity_iteration.common.armory.ArmoryFlight;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.client.bastion.RoomLight;
import com.miophas.singularity_iteration.common.armory.Bay;
import com.miophas.singularity_iteration.common.client.advent.FittingRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * Draws a piece of a suit on its way.
 *
 * <p>0.1.11.463: armour goes by {@link FittingRenderer}, part by part. Here are what goes into a hand and what has no parts, along the
 * path of the entity: nose along the way, and square to the body when it is nearly there.
 *
 * <p>0.1.10.31 ({@link PieceFx}): an ion trail behind the flying piece, a white-orange re-entry glow when it comes down
 * fast from the sky.
 *
 * <p>0.1.10.32 ({@link GateFx}): a piece that left a transfer gate drags three violet afterimages for its first 10 ticks
 * (near the camera only); a piece that flies home into a gate shrinks into it.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class ArmoryPieceRenderer extends EntityRenderer<ArmoryPieceEntity> {
    private final ItemRenderer items;

    public ArmoryPieceRenderer(EntityRendererProvider.Context context) {
        super(context);
        items = context.getItemRenderer();
        shadowRadius = 0.15F;
    }

    @Override
    public void render(ArmoryPieceEntity entity, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!renderPiece(entity, partialTick, pose, buffers, light) || entity.bay() != null) return;      // 0.1.11.470: out of a bay nothing flies
        Vec3 at = entity.flightPosition(partialTick);
        Vec3 origin = entity.getPosition(partialTick);
        // 0.1.10.31 (A-6): ion trail and phase-shock/re-entry glow
        if (FcsClientConfig.motionFx()) {
            PieceFx.flight(entity, pose, buffers, origin, at, partialTick);
        }
        // 0.1.10.32 (A-4): afterimages of a piece that just left a transfer gate
        float age = entity.age(partialTick);
        if (!entity.isReturn() && age >= 0 && age < 10 && FcsClientConfig.armoryFx()
                && GateFx.gated(entity) && GateFx.ghostsShown(entity)) {
            for (int k = 1; k <= 3; k++) {
                float back = partialTick - 1.5F * k;
                Vec3 o2 = entity.getPosition(back);
                pose.pushPose();
                pose.translate(o2.x - origin.x, o2.y - origin.y, o2.z - origin.z);
                renderPiece(entity, back, pose, GateFx.ghosts(buffers, (1 - age / 10F) * (0.8F - 0.2F * k)), light);
                pose.popPose();
            }
        }
        super.render(entity, entityYaw, partialTick, pose, buffers, light);
    }

    /** The way the suit in the bay looks, as a body yaw. */
    private static float bayYaw(ArmoryFlight.Way way) {
        Vec3 out = way.ahead();
        return (float) Math.toDegrees(Math.atan2(-out.x, out.z));
    }

    /** The piece itself at {@code partialTick} (afterimages draw it at earlier ticks); false when nothing is drawn. */
    private boolean renderPiece(ArmoryPieceEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        ItemStack stack = entity.item();
        boolean ret = entity.isReturn();
        float age = entity.age(partialTick);
        int flight = entity.duration();
        Bay bay = entity.bay();
        if (stack.isEmpty() || ret && (age < 0 && bay == null || age > flight + 1)) return false;      // 0.1.11.470: what goes back into a bay waits for its turn on the body
        if (!ret && age < -ArmoryFlight.HATCH_TICKS) return false;          // still inside the Armory
        Vec3 origin = entity.getPosition(partialTick);
        if (entity.piece().isArmor() && !entity.isStraight() && FittingRenderer.draw(entity, partialTick, pose, buffers, light, origin)) return true;
        if (!ret && entity.since(partialTick) >= 0 && entity.isSeated()) return false;      // in the hand, or worn
        Vec3 at = entity.flightPosition(partialTick);
        Entity target = entity.target();
        float bodyYaw = target == null ? 0 : ArmoryPieceEntity.bodyYaw(target, partialTick);

        // k: 0 = along its path, 1 = square to the body. What goes into a hand turns only when it is nearly there
        float k, scale = 1;
        float into = 12 * Schedule.scale(entity.plan().settle()) + 2;
        // 0.1.11.445: in a bay of the hall a piece is square to the suit that stands there: when it lets go, and when it comes to rest
        ArmoryFlight.Way way = entity.way();
        float square = bodyYaw, left = flight - age;
        if (bay != null) {
            k = 1;
            square = Mth.rotLerp(RoomLight.share(entity, partialTick), bodyYaw, bay.yaw());
            if (entity.level() instanceof ClientLevel level) buffers = RoomLight.in(level, bay.feet(), RoomLight.share(entity, partialTick), buffers);
        } else if (ret) {
            k = 1 - Curve.glide(age, ArmoryFlight.PURGE_TICKS - 4, ArmoryFlight.PURGE_TICKS + 6);
            if (way != null && left < 20 && k == 0) {
                k = (float) ArmoryFlight.ease((20 - left) / 12);
                square = bayYaw(way);
            }
            if (GateFx.gated(entity)) scale = ArmoryFxRules.swallow(age, flight);       // 0.1.10.32 into the homecoming gate
        } else if (age < 0) {
            k = 1;
            if (way != null) square = bayYaw(way);
        } else k = Math.max(1 - Curve.glide(age, 0, 6), Curve.glide(age, flight - into, flight - 2));

        Vec3 v0 = entity.flightPosition(partialTick - 0.5F), v1 = entity.flightPosition(partialTick + 0.5F), v2 = entity.flightPosition(partialTick + 1.5F);
        Vec3 vel = v1.subtract(v0), vel2 = v2.subtract(v1);
        float travelYaw = vel.horizontalDistanceSqr() > 1.0E-5 ? (float) Math.toDegrees(Math.atan2(-vel.x, vel.z)) : bodyYaw;
        float nextYaw = vel2.horizontalDistanceSqr() > 1.0E-5 ? (float) Math.toDegrees(Math.atan2(-vel2.x, vel2.z)) : travelYaw;
        float pitch = (float) Math.toDegrees(Math.atan2(vel.y, Math.sqrt(vel.horizontalDistanceSqr()) + 1.0E-4));
        boolean blade = isDrawnBlade(stack);
        float roll = Mth.clamp(Mth.wrapDegrees(nextYaw - travelYaw) * 4.5F, -55.0F, 55.0F) * (blade ? 0.25F : 1);
        pose.pushPose();
        pose.translate(at.x - origin.x, at.y - origin.y, at.z - origin.z);
        pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(k, 180.0F - travelYaw, 180.0F - square)));
        pose.mulPose(Axis.XP.rotationDegrees((1 - k) * -pitch * 0.8F));
        pose.mulPose(Axis.ZP.rotationDegrees((1 - k) * roll));
        pose.scale(scale, scale, scale);
        if (!blade || !renderDrawnBlade(pose, buffers, light, stack, entity, k, ret ? 0 : Math.max(0F, age - flight + ArmoryFlight.HOVER_TICKS + ArmoryFlight.SNAP_TICKS))) {
            // 0.1.11.464: a thing in the hand flies with its working end ahead, as large as it will be in the hand
            if (!HandheldRenderer.fly(stack, pose, buffers, light)) {
                float s = 0.55F + 0.2F * k;
                pose.scale(s, s, s);
                items.renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, entity.level(), entity.getId());
            }
        }
        pose.popPose();
        return true;
    }

    /** The parts of a piece go round its wearer, and not round the piece. */
    @Override
    public boolean shouldRender(ArmoryPieceEntity entity, Frustum frustum, double x, double y, double z) {
        if (super.shouldRender(entity, frustum, x, y, z)) return true;
        Entity target = entity.target();
        return target != null && (entity.bay() != null || entity.isReturn() ? entity.age(0) < 24 : entity.since(0) > -24)
            && target.shouldRender(x, y, z) && frustum.isVisible(target.getBoundingBox().inflate(3));
    }

    /**
     * Items that fly in as a drawn blade: blades of SlashBlade: Resharped (only that fork, see
     * {@link SlashBladeResharpedBridge}) and items in the {@code mio_icif:armory/drawn_blade} tag.
     */
    private static final TagKey<Item> DRAWN_BLADES = TagKey.create(
        Registries.ITEM, ResourceLocation.fromNamespaceAndPath("mio_icif", "armory/drawn_blade"));

    static boolean isDrawnBlade(ItemStack stack) {
        return SlashBladeResharpedBridge.isBlade(stack) || stack.is(DRAWN_BLADES);
    }

    /**
     * Stance of the blade once it squares up to the wearer (degrees from tip-forward to tip-up).
     * 0.1.10.6: 75, an upright blade leaning slightly forward, presented hilt-down while it hovers
     * in front of the wearer and held upright at the hand; with 30 the blade pointed away from the
     * wearer, level with the hand, and then vanished into a hand that holds nothing like it.
     */
    private static final float READY_TILT = 75.0F;

    /**
     * Drawn-blade flight pose (0.1.8.0, SlashBlade: Resharped link). The blade flies out of its
     * sheath, tip first along the flight path (local -z is the travel direction). As it squares
     * up to the body (k to 1) it turns upright into a ready stance with the grip at the dock point,
     * so it arrives grip first in the hand. A Resharped blade uses its own OBJ blade part (the
     * hand display contexts of Resharped draw nothing); a tagged item uses its item model.
     * 0.1.10.6: eased stance turn and a gentle glide (no thruster buffeting) for blades.
     */
    private boolean renderDrawnBlade(PoseStack pose, MultiBufferSource buffers, int light, ItemStack stack,
                                     ArmoryPieceEntity entity, float k, float hoverTicks) {
        pose.pushPose();
        float stance = k * k * (3 - 2 * k);                 // smoothstep: no snap at the start of the brake
        pose.mulPose(Axis.XP.rotationDegrees(READY_TILT * stance));
        // it turns once round its own length as it goes into the palm
        float spin = PieceFxRules.bladeSpin(hoverTicks);
        if (spin > 0.01F && spin < 359.99F) pose.mulPose(Axis.ZP.rotationDegrees(spin));
        boolean drawn;
        if (SlashBladeResharpedBridge.isBlade(stack)) {
            // blade.obj: tip at -x, grip near x = GRIP_X; turn -x onto the path
            pose.mulPose(Axis.YP.rotationDegrees(-90));
            float s = SlashBladeResharpedBridge.MODEL_SCALE;
            pose.scale(s, s, s);
            pose.translate(-SlashBladeResharpedBridge.GRIP_X, 0, 0);
            drawn = SlashBladeResharpedBridge.renderBlade(stack, pose, buffers, light);
        } else {
            // flat item model, no display transform: the tip is at the top right (+x, +y);
            // turn the diagonal onto +y, move the grip to the pivot, then lay +y onto the path
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.translate(0, 0.4, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(45));
            items.renderStatic(null, stack, ItemDisplayContext.NONE, false, pose, buffers, entity.level(),
                light, OverlayTexture.NO_OVERLAY, entity.getId());
            drawn = true;
        }
        pose.popPose();
        return drawn;
    }

    @Override
    public ResourceLocation getTextureLocation(ArmoryPieceEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
