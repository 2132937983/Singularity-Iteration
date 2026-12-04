// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.item;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.BeamFx;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.item.tools.NanoEnergyArrow;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_nano_bow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import org.joml.Matrix4f;

/**
 * 0.1.11.328 (bow audit, batch C): how the Nano Bow feels and looks on the client.
 *
 * <ul>
 *   <li><b>Draw.</b> The first-person pull follows the bow's own 5-tick draw (B-03: it used the vanilla 20-tick curve, so the
 *   shot was full while the arms were a quarter back); held overcharged the bow trembles.</li>
 *   <li><b>Zoom.</b> The view narrows as the string comes back, as with a vanilla bow (B-04), a little more overcharged.</li>
 *   <li><b>Hard light.</b> A nano arrow draws a straight cyan bar of hard light behind it, wider and whiter overcharged
 *   (B-09: a vanilla crit trail, dotted at 15 blocks a tick); the energy arrow is that light alone. The trail fades when the
 *   arrow stops.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class NanoBowClient implements IClientItemExtensions {
    public static final NanoBowClient INSTANCE = new NanoBowClient();

    private NanoBowClient() {}

    /** Nano cyan. */
    public static final int CYAN = 0x4FF3FF;
    /** Trail length behind the head (blocks), overcharged; ticks it takes to fade once the arrow stops. */
    static final float TRAIL = 5F, TRAIL_OVER = 8F;
    static final int FADE = 10;

    private record Trail(Vec3 start, Vec3 last, long stillSince) { }

    private static final Map<Integer, Boolean> MARKS = new HashMap<>();
    private static final Map<Integer, Trail> TRAILS = new HashMap<>();
    private static ClientLevel marksOf;

    /** A nano arrow came into view ({@code NanoArrowMark}). */
    public static void mark(int entity, boolean over) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != marksOf) { MARKS.clear(); TRAILS.clear(); marksOf = level; }
        MARKS.put(entity, over);
    }

    /** The draw 0..1 of a bow held {@code ticks} (fractional) ticks, by the arrow speed as the shot. */
    static float pull(float ticks) {
        if (ticks <= 0) return 0;
        float v = (ticks * ticks + ticks * 2) / 5F;
        return Math.min(v, mio_icif_nano_bow.MAX_VELOCITY) / mio_icif_nano_bow.MAX_VELOCITY;
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partialTick,
                                           float equipProcess, float swingProcess) {
        if (!player.isUsingItem() || player.getUseItemRemainingTicks() <= 0) return false;
        InteractionHand hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (player.getUsedItemHand() != hand || player.getUseItem() != stack) return false;
        int i = arm == HumanoidArm.RIGHT ? 1 : -1;
        // vanilla ItemInHandRenderer, the bow case, with the nano bow's draw
        pose.translate(i * 0.56F, -0.52F + equipProcess * -0.6F, -0.72F);
        pose.translate(i * -0.2785682F, 0.18344387F, 0.15731531F);
        pose.mulPose(Axis.XP.rotationDegrees(-13.935F));
        pose.mulPose(Axis.YP.rotationDegrees(i * 35.3F));
        pose.mulPose(Axis.ZP.rotationDegrees(i * -9.785F));
        float held = player.getTicksUsingItem() + partialTick;
        float f = pull(held);
        if (f > 0.1F) {
            float tremble = Mth.sin((held - 0.1F) * 1.3F) * (f - 0.1F) * 0.004F;
            if (mio_icif_nano_bow.overcharged((int) held)) tremble += Mth.sin(held * 7.3F) * 0.006F;
            pose.translate(0, tremble, 0);
        }
        pose.translate(0, 0, f * 0.04F);
        pose.scale(1.0F, 1.0F, 1.0F + f * 0.2F);
        pose.mulPose(Axis.YN.rotationDegrees(i * 45.0F));
        return true;
    }

    @SubscribeEvent
    static void fov(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();
        if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof mio_icif_nano_bow)) return;
        float held = player.getTicksUsingItem() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float f = pull(held);
        float zoom = 1 - 0.15F * f * f - (mio_icif_nano_bow.overcharged((int) held) ? 0.03F : 0);
        event.setNewFovModifier(event.getNewFovModifier() * Mth.lerp(Minecraft.getInstance().options.fovEffectScale().get().floatValue(), 1.0F, zoom));
    }

    @SubscribeEvent
    static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        if (level != marksOf) { MARKS.clear(); TRAILS.clear(); marksOf = level; }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getCamera().getPosition();
        Matrix4f m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = null;
        long time = level.getGameTime();
        float scale = FcsClientConfig.flashScale();
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof AbstractArrow arrow)) continue;
            boolean energy = arrow instanceof NanoEnergyArrow;
            Boolean over = MARKS.get(arrow.getId());
            if (!energy && over == null) continue;
            boolean strong = over != null ? over : arrow.getPierceLevel() > 0;
            Trail tr = TRAILS.get(arrow.getId());
            Vec3 pos = arrow.position();
            if (tr == null) tr = new Trail(new Vec3(arrow.xo, arrow.yo, arrow.zo), pos, -1);
            if (pos.distanceToSqr(tr.last) > 1.0E-6) tr = new Trail(tr.start, pos, -1);
            else if (tr.stillSince < 0 && arrow.tickCount > 1) tr = new Trail(tr.start, pos, time);
            TRAILS.put(arrow.getId(), tr);
            float fade = tr.stillSince < 0 ? 1 : 1 - (time - tr.stillSince + partial) / FADE;
            if (fade <= 0 && !energy) continue;
            Vec3 head = arrow.getPosition(partial);
            Vec3 v = arrow.getDeltaMovement();
            Vec3 dir = v.lengthSqr() > 1.0E-6 ? v.normalize() : head.subtract(tr.start).normalize();
            if (dir.lengthSqr() < 1.0E-6) continue;
            double back = Math.min(strong ? TRAIL_OVER : TRAIL, head.distanceTo(tr.start));
            Vec3 tail = head.subtract(dir.scale(back));
            Vec3 toCam = cam.subtract(head);
            toCam = toCam.lengthSqr() < 1.0E-8 ? new Vec3(0, 0, 1) : toCam.normalize();
            if (vc == null) vc = buffers.getBuffer(SiRenderTypes.ENERGY_BEAM);
            float width = (strong ? 0.035F : 0.022F) * (energy ? 1.3F : 1F);
            if (fade > 0) BeamFx.bolt(vc, m, head.subtract(cam), tail.subtract(cam), toCam, CYAN, width, Math.min(1, fade) * scale);
            // the energy arrow is the light alone: a bright head where the shaft would be
            if (energy) BeamFx.bolt(vc, m, head.subtract(cam), head.subtract(dir.scale(0.7)).subtract(cam), toCam, strong ? 0xBFFBFF : CYAN,
                width * 1.8F, scale);
        }
        if (vc != null) buffers.endBatch(SiRenderTypes.ENERGY_BEAM);
        if (TRAILS.size() > 256) TRAILS.keySet().removeIf(id -> level.getEntity(id) == null);
        if (MARKS.size() > 256) MARKS.keySet().removeIf(id -> level.getEntity(id) == null);
    }
}
