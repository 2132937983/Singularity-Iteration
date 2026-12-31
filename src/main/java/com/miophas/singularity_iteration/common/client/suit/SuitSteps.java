// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * 0.1.11.451: the weight of a powered suit on the ground. Others are heard with every step; one's own steps only at a run, for
 * nobody wants to hear his boots for hours. A nano suit is light: only the block sounds under it.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
final class SuitSteps {
    private SuitSteps() {}

    private static final class Gait { double x, z, walked; }
    private static final Int2ObjectOpenHashMap<Gait> GAITS = ClientState.perLevel(new Int2ObjectOpenHashMap<>());
    private static final double RANGE = 32;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        if (mc.player.tickCount % 100 == 0) GAITS.keySet().removeIf((int id) -> mc.level.getEntity(id) == null);
        for (Player p : mc.level.players()) {
            boolean walks = SuitMotionFx.wearing(p, EquipmentSlot.FEET, SuitMotionFx.BOOTS) && p.onGround() && !p.isPassenger() && !p.isSpectator() && !p.isShiftKeyDown() && !p.isInWater();
            step(mc, p, walks && (!(p instanceof LocalPlayer) || p.isSprinting()), p.isSprinting() ? 2.3 : 1.7, SoundSource.PLAYERS);
        }
        for (WingmanEntity w : mc.level.getEntitiesOfClass(WingmanEntity.class, mc.player.getBoundingBox().inflate(RANGE)))
            step(mc, w, w.onFoot() && !w.anim.dead() && SuitModules.isQuantumPiece(w.getItemBySlot(EquipmentSlot.FEET)), 2, SoundSource.NEUTRAL);
    }

    private static void step(Minecraft mc, LivingEntity e, boolean walks, double stride, SoundSource source) {
        if (!walks || e.distanceToSqr(mc.player) > RANGE * RANGE) { GAITS.remove(e.getId()); return; }
        Gait g = GAITS.get(e.getId());
        if (g == null) {
            GAITS.put(e.getId(), g = new Gait());
            g.walked = stride * 0.5;
        } else {
            double moved = Math.hypot(e.getX() - g.x, e.getZ() - g.z);
            if (moved < 1.5) g.walked += moved;
        }
        g.x = e.getX();
        g.z = e.getZ();
        if (g.walked < stride) return;
        g.walked %= stride;
        float lift = e.getRandom().nextFloat();
        e.level().playLocalSound(e.getX(), e.getY(), e.getZ(), mio_icif_sounds.ARMOR_STEP.get(), source, 0.8F + 0.2F * lift, 0.92F + 0.16F * e.getRandom().nextFloat(), false);
    }
}
