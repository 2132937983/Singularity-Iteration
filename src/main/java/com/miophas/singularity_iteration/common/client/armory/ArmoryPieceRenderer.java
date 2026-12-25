package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.ArmoryFlight;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import com.miophas.singularity_iteration.common.armory.SuitUpFxRules;
import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.miophas.singularity_iteration.common.client.suit.SuitFxRules;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * Draws a flying suit piece.
 *
 * <p>Armour is drawn with the wearer's real armour model and textures (including dyes,
 * custom models from other mods via {@link IClientItemExtensions}, and enchantment
 * glint), positioned as if worn by a "ghost" body whose dock point is the piece: on
 * arrival the ghost coincides with the player, so the piece clicks seamlessly into the
 * worn armour layer. During the cruise it tumbles, then for the last quarter it turns to
 * the wearer's body yaw and settles. Hand-held items are drawn as their item model.
 *
 * <p>0.1.10.31 (A-6, {@link PieceFx}): an ion trail behind the flying piece, a white-orange re-entry glow when it comes down
 * fast from the sky, and a line of light that runs down the seams of each segment of a baked suit piece as it locks.
 *
 * <p>0.1.10.32 (A-4, {@link GateFx}): a piece that left a transfer gate drags three violet afterimages for its first 10 ticks
 * (near the camera only); a piece that flies home into a gate shrinks into it.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class ArmoryPieceRenderer extends EntityRenderer<ArmoryPieceEntity> {
    private final HumanoidModel<LivingEntity> inner;
    private final HumanoidModel<LivingEntity> outer;
    private final ItemRenderer items;

    public ArmoryPieceRenderer(EntityRendererProvider.Context context) {
        super(context);
        inner = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
        outer = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
        items = context.getItemRenderer();
        shadowRadius = 0.15F;
    }

    @Override
    public void render(ArmoryPieceEntity entity, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!renderPiece(entity, partialTick, pose, buffers, light)) return;
        Vec3 at = entity.flightPosition(partialTick);
        Vec3 origin = entity.getPosition(partialTick);
        // 0.1.10.31 (A-6): ion trail, phase-shock/re-entry glow, and hover->snap magnetic tethers
        if (FcsClientConfig.motionFx()) {
            PieceFx.flight(entity, pose, buffers, origin, at, partialTick);
            PieceFx.tether(entity, pose, buffers, origin, at, partialTick);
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
        if (stack.isEmpty() || (ret && (age < 0 || age > entity.duration() + 1))) return false;
        if (!ret && age < -ArmoryFlight.HATCH_TICKS) return false;          // still inside the Armory
        Vec3 at = entity.flightPosition(partialTick);
        Vec3 origin = entity.getPosition(partialTick);
        Entity target = entity.target();
        float bodyYaw = target instanceof LivingEntity living ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot)
            : target != null ? target.getYRot() : 0;
        float height = target != null ? target.getBbHeight() : 1.8F;
        int flight = entity.duration();
        float latch = entity.latchAge(partialTick);

        // Body alignment k: 0 = flying free (nose along its path), 1 = squared up to the body.
        // Delivery: free while launching and cruising, swings square during the air brake.
        float k;
        float thrustPitch = 0, jitterAmp;
        // 0.1.11.445: in a bay of the hall a piece is square to the suit that stands there: when it lets go, and when it comes to rest
        ArmoryFlight.Way way = entity.way();
        float square = bodyYaw, left = flight - age;
        if (ret) {
            k = 1 - Mth.clamp((age - ArmoryFlight.PURGE_TICKS) / 6.0F, 0, 1);
            jitterAmp = 2.5F * (1 - k);
            if (way != null && left < 20 && k == 0) {
                k = (float) ArmoryFlight.ease((20 - left) / 12);
                jitterAmp = 2.5F * (1 - k);
                square = bayYaw(way);
            }
        } else if (age < 0) {
            k = 1;                                                               // in the hatch, facing out
            jitterAmp = way == null ? 1.5F : 0F;
            if (way != null) square = bayYaw(way);
        } else if (age < flight) {
            double t = age / flight;
            k = (float) ArmoryFlight.ease(Mth.clamp((t - ArmoryFlight.BRAKE_AT) / (1 - ArmoryFlight.BRAKE_AT), 0, 1));
            double accel = t < 0.12 ? 1 - t / 0.12 : 0;
            if (way != null) accel *= Math.min(1, age / 5);                     // it leaves its bay without a jolt
            double brake = t >= ArmoryFlight.BRAKE_AT ? Math.pow(1 - (t - ArmoryFlight.BRAKE_AT) / (1 - ArmoryFlight.BRAKE_AT), 1.5) : 0;
            thrustPitch = (float) (-20 * accel + 30 * brake);                  // lean in on launch, flare on the brake
            jitterAmp = (float) (1.2 + 3.5 * accel + 4.0 * brake);
        } else if (latch < 0) {
            float hover = age - flight;
            thrustPitch = 30 * (float) Math.exp(-hover / 2.0);                  // flare settling out
            k = 1;
            jitterAmp = 1.6F;
        } else {
            k = 1;
            jitterAmp = 0;
        }

        // Travel attitude: nose along the velocity, pitch into climbs/dives, bank hard into turns.
        Vec3 v0 = entity.flightPosition(partialTick - 0.5F), v1 = entity.flightPosition(partialTick + 0.5F);
        Vec3 v2 = entity.flightPosition(partialTick + 1.5F);
        Vec3 vel = v1.subtract(v0), vel2 = v2.subtract(v1);
        float travelYaw = vel.horizontalDistanceSqr() > 1.0E-5 ? (float) Math.toDegrees(Math.atan2(-vel.x, vel.z)) : bodyYaw;
        float nextYaw = vel2.horizontalDistanceSqr() > 1.0E-5 ? (float) Math.toDegrees(Math.atan2(-vel2.x, vel2.z)) : travelYaw;
        float pitch = (float) Math.toDegrees(Math.atan2(vel.y, Math.sqrt(vel.horizontalDistanceSqr()) + 1.0E-4));
        float roll = Mth.clamp(Mth.wrapDegrees(nextYaw - travelYaw) * 4.5F, -55.0F, 55.0F);
        // 0.1.10.6: a blade has no thrusters: it glides (no buffeting, a light bank, a soft flare)
        boolean blade = isDrawnBlade(stack);
        if (blade) {
            jitterAmp = 0;
            roll *= 0.25F;
            thrustPitch *= 0.3F;
        }
        // thruster buffeting: two incommensurate frequencies so it never looks periodic
        float buffet = jitterAmp * (Mth.sin(age * 2.3F) + 0.5F * Mth.sin(age * 5.1F + 1.3F));
        float buffetYaw = jitterAmp * 0.6F * Mth.sin(age * 3.7F + 0.4F);

        float yaw = Mth.rotLerp(k, 180.0F - travelYaw, 180.0F - square) + buffetYaw;
        float scale = ret ? 1 + 0.08F * (float) Math.sin(Math.min(age, ArmoryFlight.PURGE_TICKS) / ArmoryFlight.PURGE_TICKS * Math.PI)
            : ArmoryFlight.latchScale(latch);
        if (ret && GateFx.gated(entity)) scale *= ArmoryFxRules.swallow(age, flight);       // 0.1.10.32 into the homecoming gate
        float wobble = buffet - thrustPitch;
        pose.pushPose();
        pose.translate(at.x - origin.x, at.y - origin.y, at.z - origin.z);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees((1 - k) * -pitch * 0.8F + wobble));
        pose.mulPose(Axis.ZP.rotationDegrees((1 - k) * roll + buffet * 0.5F));
        pose.scale(scale, scale, scale);
        ArmoryPiece piece = entity.piece();
        boolean drawn = false;
        boolean flash = !ret && latch >= 0 && latch < 3.5F;
        // segmented assembly: how far each segment is opened (0 = locked) and which one just locked
        int n = ArmoryFlight.segments(piece);
        float[] open = new float[n];
        boolean[] seat = new boolean[n];
        if (ret) {
            float spread = (float) ArmoryFlight.burstSpread(age);
            Arrays.fill(open, spread);
        } else if (age >= flight) {
            float unfold = (float) ArmoryFlight.unfold(age - flight);
            float sinceSnap = age - flight - ArmoryFlight.HOVER_TICKS;
            for (int j = 0; j < n; j++) {
                double close = sinceSnap < 0 ? 0 : ArmoryFlight.segmentClose(sinceSnap, j, n);
                open[j] = unfold * (float) (1 - close);
                float lockAge = sinceSnap - ArmoryFlight.segmentLockTick(j, n);
                seat[j] = lockAge >= 0 && lockAge < 3;
            }
        }
        if (piece.isArmor() && stack.getItem() instanceof ArmorItem armor && armor.getEquipmentSlot() == piece.slot) {
            drawn = renderArmor(pose, buffers, light, stack, armor, piece, height, target, flash, open, seat,
                new SegmentClock(ret, age, flight), flash ? latch : -1F);
        }
        if (!drawn && isDrawnBlade(stack)) {
            drawn = renderDrawnBlade(pose, buffers, light, stack, entity, k, Math.max(0F, age - flight));
        }
        if (!drawn) {
            float s = 0.55F + 0.2F * k;
            pose.scale(s, s, s);
            items.renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, entity.level(), entity.getId());
        }
        pose.popPose();
        return true;
    }

    /**
     * Segment timing for any number of segments (0.1.8.0): a baked suit model has more segments
     * than the vanilla model (for example back unit, front plate, two arms).
     */
    record SegmentClock(boolean ret, float age, int flight) {
        float open(int j, int n) {
            if (ret) return (float) ArmoryFlight.burstSpread(age);
            if (age < flight) return 0;
            float unfold = (float) ArmoryFlight.unfold(age - flight);
            float since = age - flight - ArmoryFlight.HOVER_TICKS;
            double close = since < 0 ? 0 : ArmoryFlight.segmentClose(since, j, n);
            return unfold * (float) (1 - close);
        }
        boolean seat(int j, int n) {
            if (ret || age < flight) return false;
            float lockAge = age - flight - ArmoryFlight.HOVER_TICKS - ArmoryFlight.segmentLockTick(j, n);
            return lockAge >= 0 && lockAge < 3;
        }
        /** 0.1.10.31: ticks since segment j locked while its seam light runs, else -1. */
        float seatAge(int j, int n) {
            if (ret || age < flight) return -1F;
            float lockAge = age - flight - ArmoryFlight.HOVER_TICKS - ArmoryFlight.segmentLockTick(j, n);
            return lockAge >= 0 && lockAge < PieceFxRules.SEAM_TICKS ? lockAge : -1F;
        }
    }

    /** One segment of a baked suit piece: the humanoid part, its baked part names and a quad filter. */
    private record BakedSegment(String id, String[] parts, Predicate<float[]> filter) { }

    /**
     * Segments of a baked suit piece in locking order (0.1.8.0). The chestplate locks the back
     * unit first, then the front plate, then the right and the left arm with their gauntlets; the
     * helmet locks its shell, then the face plate. Entry 3 of each centre carries the lock
     * from the mesh. Older packs fall back to the quad centre in part space.
     */
    private static BakedSegment[] bakedSegments(EquipmentSlot slot) {
        return SEGMENTS.get(slot);
    }

    /** 0.1.10.30: the segments of each slot, built once (the filters are the keys of the quad cache of BakedArmorModel). */
    private static final Map<EquipmentSlot, BakedSegment[]> SEGMENTS = new EnumMap<>(EquipmentSlot.class);
    static {
        for (EquipmentSlot slot : EquipmentSlot.values()) SEGMENTS.put(slot, buildSegments(slot));
    }

    private static BakedSegment[] buildSegments(EquipmentSlot slot) {
        return switch (slot) {
            case CHEST -> new BakedSegment[]{
                new BakedSegment("back", new String[]{"body"}, c -> !SuitFxRules.front(c[3], c[2], false)),
                new BakedSegment("front", new String[]{"body"}, c -> SuitFxRules.front(c[3], c[2], false)),
                new BakedSegment("right_arm", new String[]{"right_arm", "right_hand"}, c -> true),
                new BakedSegment("left_arm", new String[]{"left_arm", "left_hand"}, c -> true)};
            case HEAD -> new BakedSegment[]{
                new BakedSegment("shell", new String[]{"head"}, c -> !SuitFxRules.front(c[3], c[2], true)),
                new BakedSegment("face", new String[]{"head"}, c -> SuitFxRules.front(c[3], c[2], true))};
            case LEGS -> new BakedSegment[]{
                new BakedSegment("hip", new String[]{"body"}, c -> true),
                new BakedSegment("right_leg", new String[]{"right_leg"}, c -> true),
                new BakedSegment("left_leg", new String[]{"left_leg"}, c -> true)};
            case FEET -> new BakedSegment[]{
                new BakedSegment("right_leg", new String[]{"right_leg"}, c -> true),
                new BakedSegment("left_leg", new String[]{"left_leg"}, c -> true)};
            default -> new BakedSegment[0];
        };
    }

    /** Humanoid part that carries a baked part. */
    private static ModelPart partFor(HumanoidModel<?> m, String baked) {
        return switch (baked) {
            case "head" -> m.head;
            case "body" -> m.body;
            case "right_arm", "right_hand" -> m.rightArm;
            case "left_arm", "left_hand" -> m.leftArm;
            case "right_leg" -> m.rightLeg;
            default -> m.leftLeg;
        };
    }

    /** Pulls a baked segment off its joint and hinges it open, by {@code o} (0..1). */
    private static void displaceBaked(ModelPart part, String id, float o) {
        switch (id) {
            case "back" -> { part.z += 7 * o; part.y -= 1.5F * o; part.xRot -= 0.3F * o; }
            case "front" -> { part.z -= 7 * o; part.y += 1.0F * o; part.xRot += 0.35F * o; }
            case "shell" -> { part.y -= 6 * o; part.z += 2.5F * o; part.xRot += 0.4F * o; }
            case "face" -> { part.y -= 3 * o; part.z -= 6 * o; part.xRot -= 0.7F * o; }
            case "hip" -> { part.z -= 4 * o; part.y += 1.5F * o; }
            case "right_arm" -> { part.x -= 7 * o; part.y -= 2 * o; part.zRot += 0.95F * o; part.xRot -= 0.3F * o; }
            case "left_arm" -> { part.x += 7 * o; part.y -= 2 * o; part.zRot -= 0.95F * o; part.xRot -= 0.3F * o; }
            case "right_leg" -> { part.x -= 5 * o; part.y += 2.5F * o; part.z -= 2 * o; part.zRot += 0.4F * o; }
            default -> { part.x += 5 * o; part.y += 2.5F * o; part.z -= 2 * o; part.zRot -= 0.4F * o; }
        }
    }

    /**
     * Segmented assembly of a baked suit piece (0.1.8.0). Each segment flies in with its own
     * offset and slams shut in turn, with a glint flash when it locks. The textures and colours
     * come from the same armour layers as the worn piece (palette included).
     */
    private static void renderBakedSegments(PoseStack pose, MultiBufferSource buffers, int light, ItemStack stack, ArmorMaterial material,
                                            IClientItemExtensions ext, int fallback, LivingEntity wearer,
                                            BakedArmorModel baked, HumanoidModel<LivingEntity> base, Map<String, float[][]> geometry,
                                            EquipmentSlot slot, boolean innerLayer, boolean flash, SegmentClock clock, float latch) {
        base.copyPropertiesTo(baked);            // a shared model may hold the pose of the last wearer
        BakedSegment[] segs = bakedSegments(slot);
        int n = segs.length;
        for (int j = 0; j < n; j++) {
            BakedSegment seg = segs[j];
            float o = clock.open(j, n);
            boolean seat = flash || clock.seat(j, n);
            for (int i = 0; i < material.layers().size(); i++) {
                ArmorMaterial.Layer layer = material.layers().get(i);
                int color = ext.getArmorLayerTintColor(stack, wearer, layer, i, fallback);
                if (color == 0) continue;
                ResourceLocation texture = ClientHooks.getArmorTexture(wearer, stack, layer, innerLayer, slot);
                var vc = buffers.getBuffer(RenderType.armorCutoutNoCull(texture));
                drawSegment(pose, vc, light, color, baked, geometry, seg, o);
                if (i == 0 && (stack.hasFoil() || seat))   // 0.1.10.36: the glint at the scale of the suit texture
                    drawSegment(pose, buffers.getBuffer(SiRenderTypes.SUIT_ARMOR_GLINT),
                        light, -1, baked, geometry, seg, o);
            }
            // 0.1.10.31 (A-6): the seam light of a locking segment (and of every segment at the final latch)
            float seamAge = latch >= 0 ? latch : clock.seatAge(j, n);
            if (seamAge >= 0 && FcsClientConfig.motionFx())
                drawSeams(pose, buffers, baked, geometry, seg, o, seamAge,
                    SuitUpFxRules.coreColor(PieceFx.tierOf(stack)));
        }
    }

    /** 0.1.10.31: the seam light of one segment, with its parts displaced as {@link #drawSegment} draws them. */
    private static void drawSeams(PoseStack pose, MultiBufferSource buffers, BakedArmorModel baked,
                                  Map<String, float[][]> geometry, BakedSegment seg, float o, float age, float[] col) {
        for (String name : seg.parts()) {
            if (name.endsWith("_hand") && !FcsClientConfig.handArmorThirdPerson()) continue;
            var part = partFor(baked, name);
            float sx = part.x, sy = part.y, sz = part.z, rx = part.xRot, ry = part.yRot, rz = part.zRot;
            displaceBaked(part, seg.id(), o);
            PieceFx.seams(pose, buffers, part,
                BakedArmorModel.segment(geometry.get(name), seg.filter()), age, col);
            part.x = sx; part.y = sy; part.z = sz; part.xRot = rx; part.yRot = ry; part.zRot = rz;
        }
    }

    private static void drawSegment(PoseStack pose, VertexConsumer vc, int light, int color,
                                    BakedArmorModel baked,
                                    Map<String, float[][]> geometry, BakedSegment seg, float o) {
        for (String name : seg.parts()) {
            if (name.endsWith("_hand") && !FcsClientConfig.handArmorThirdPerson()) continue;
            var part = partFor(baked, name);
            float sx = part.x, sy = part.y, sz = part.z, rx = part.xRot, ry = part.yRot, rz = part.zRot;
            displaceBaked(part, seg.id(), o);
            BakedArmorModel.drawFiltered(pose, vc, part, geometry.get(name),
                seg.filter(), light, OverlayTexture.NO_OVERLAY, color);
            part.x = sx; part.y = sy; part.z = sz; part.xRot = rx; part.yRot = ry; part.zRot = rz;
        }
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
        // 360-degree axial spin-to-grip flourish as the blade snaps cleanly into the wearer's palm
        float spin = SuitUpFxRules.bladeSpinDeg(hoverTicks);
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

    private boolean renderArmor(PoseStack pose, MultiBufferSource buffers, int light, ItemStack stack, ArmorItem armor,
                                ArmoryPiece piece, float height, Entity target, boolean flash, float[] open, boolean[] seat,
                                SegmentClock clock, float latch) {
        LivingEntity wearer = target instanceof LivingEntity l ? l : Minecraft.getInstance().player;
        if (wearer == null) return false;
        pose.pushPose();
        try {
            EquipmentSlot slot = piece.slot;
            boolean innerLayer = slot == EquipmentSlot.LEGS;
            HumanoidModel<LivingEntity> base = innerLayer ? inner : outer;
            base.setAllVisible(false);
            switch (slot) {
                case HEAD -> { base.head.visible = true; base.hat.visible = true; }
                case CHEST -> { base.body.visible = true; base.rightArm.visible = true; base.leftArm.visible = true; }
                case LEGS -> { base.body.visible = true; base.rightLeg.visible = true; base.leftLeg.visible = true; }
                case FEET -> { base.rightLeg.visible = true; base.leftLeg.visible = true; }
                default -> { }
            }
            base.crouching = false;
            base.young = false;
            var model = ClientHooks.getArmorModel(wearer, stack, slot, base);

            // ghost body: dock point at the origin, feet below it, standard living-entity transform
            pose.translate(0, -height * piece.heightFraction, 0);
            pose.scale(-1.0F, -1.0F, 1.0F);
            pose.translate(0, -1.501F, 0);
            ArmorMaterial material = armor.getMaterial().value();
            IClientItemExtensions ext = IClientItemExtensions.of(stack);
            int fallback = ext.getDefaultDyeColor(stack);
            boolean anyOpen = false;
            for (float o : open) anyOpen |= o > 0.001F;
            // 0.1.8.0: baked suit models (nano, quantum) assemble in finer segments
            if (model instanceof BakedArmorModel baked) {
                // When the target unloads the local player only supplies the client hooks, never the frame.
                var geometry = baked.stowedGeometry(stack, target instanceof LivingEntity ? wearer : null);
                renderBakedSegments(pose, buffers, light, stack, material, ext, fallback, wearer, baked, base,
                    geometry, slot, innerLayer, flash, clock, latch);
                return true;
            }
            if (model == base && anyOpen) {
                // vanilla armour model: draw each segment on its own, displaced off its joint and hinged open
                ModelPart[][] segs = segments(base, slot);
                for (int j = 0; j < segs.length && j < open.length; j++) {
                    base.setAllVisible(false);
                    float[][] saved = new float[segs[j].length][];
                    for (int k = 0; k < segs[j].length; k++) {
                        var part = segs[j][k];
                        part.visible = true;
                        saved[k] = new float[]{part.x, part.y, part.z, part.xRot, part.yRot, part.zRot};
                        displace(base, part, open[j]);
                    }
                    if (slot == EquipmentSlot.HEAD) base.hat.visible = true;
                    drawLayers(pose, buffers, light, stack, material, ext, fallback, wearer, model, innerLayer, slot, flash || seat[j]);
                    for (int k = 0; k < segs[j].length; k++) {
                        var part = segs[j][k];
                        part.x = saved[k][0]; part.y = saved[k][1]; part.z = saved[k][2];
                        part.xRot = saved[k][3]; part.yRot = saved[k][4]; part.zRot = saved[k][5];
                    }
                }
                return true;
            }
            drawLayers(pose, buffers, light, stack, material, ext, fallback, wearer, model, innerLayer, slot, flash);
            return true;
        } catch (RuntimeException e) {
            return false;
        } finally {
            pose.popPose();
        }
    }

    private static void drawLayers(PoseStack pose, MultiBufferSource buffers, int light, ItemStack stack, ArmorMaterial material,
                                   IClientItemExtensions ext, int fallback, LivingEntity wearer, Model model,
                                   boolean innerLayer, EquipmentSlot slot, boolean glint) {
        for (int i = 0; i < material.layers().size(); i++) {
            ArmorMaterial.Layer layer = material.layers().get(i);
            int color = ext.getArmorLayerTintColor(stack, wearer, layer, i, fallback);
            if (color == 0) continue;
            ResourceLocation texture = ClientHooks.getArmorTexture(wearer, stack, layer, innerLayer, slot);
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.armorCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY, color);
        }
        // Enchantment glint, and a shimmer while the plate seats and locks.
        if (stack.hasFoil() || glint) {
            // 0.1.10.36: a baked suit model takes the glint at the scale of its 128x128 texture
            RenderType type = model instanceof BakedArmorModel
                ? SiRenderTypes.SUIT_ARMOR_GLINT : RenderType.armorEntityGlint();
            model.renderToBuffer(pose, buffers.getBuffer(type), light, OverlayTexture.NO_OVERLAY);
        }
    }

    /** Segments of a piece, in locking order (torso plate / hip plate first, then the limbs). */
    private static ModelPart[][] segments(HumanoidModel<LivingEntity> m, EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> new ModelPart[][]{{m.head, m.hat}};
            case CHEST -> new ModelPart[][]{{m.body}, {m.rightArm}, {m.leftArm}};
            case LEGS -> new ModelPart[][]{{m.body}, {m.rightLeg}, {m.leftLeg}};
            case FEET -> new ModelPart[][]{{m.rightLeg}, {m.leftLeg}};
            default -> new ModelPart[0][];
        };
    }

    /** Pulls a segment off its joint (model pixels) and hinges it open, by {@code o} (0..1). */
    private static void displace(HumanoidModel<LivingEntity> m, ModelPart part, float o) {
        if (part == m.head || part == m.hat) { part.y -= 6 * o; part.z += 2 * o; part.xRot -= 0.7F * o; }
        else if (part == m.body) { part.z -= 6 * o; part.y += 1.5F * o; part.xRot += 0.35F * o; }
        else if (part == m.rightArm) { part.x -= 7 * o; part.y -= 2 * o; part.zRot += 0.95F * o; part.xRot -= 0.3F * o; }
        else if (part == m.leftArm) { part.x += 7 * o; part.y -= 2 * o; part.zRot -= 0.95F * o; part.xRot -= 0.3F * o; }
        else if (part == m.rightLeg) { part.x -= 5 * o; part.y += 2.5F * o; part.z -= 2 * o; part.zRot += 0.4F * o; }
        else if (part == m.leftLeg) { part.x += 5 * o; part.y += 2.5F * o; part.z -= 2 * o; part.zRot -= 0.4F * o; }
    }

    @Override
    public ResourceLocation getTextureLocation(ArmoryPieceEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
