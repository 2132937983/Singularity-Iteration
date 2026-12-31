// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanPoise;
import com.miophas.singularity_iteration.common.armory.WingmanTow;
import com.miophas.singularity_iteration.common.client.acoustics.game.Fleet;
import com.miophas.singularity_iteration.common.client.acoustics.model.Craft;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.451: what the drive of each Wingman does, for the ear. It works harder while it speeds up, turns or pulls another suit,
 * coughs with a worn core or a torn thruster and runs down when the Wingman is shot down; then one hears the air round the falling suit, the line
 * that holds it and the charge that goes over.
 */
public final class WingmanDrive {
    private WingmanDrive() {}

    private static final int BOOST = 12;
    /** A stop worth hearing: from this speed (blocks in a tick) down to half of it within half a second. Small corrections in the formation are none. */
    private static final float BRAKES_FROM = 0.5F, FADES = 0.97F;
    private static final int BRAKES_AGAIN = 40;

    private static final class Last {
        Vec3 velocity = Vec3.ZERO;
        int boosts, boostAge = 100, braked = -100;
        /** The speed it had lately. */
        float top;
    }

    private static final Int2ObjectOpenHashMap<Last> LAST = ClientState.perLevel(new Int2ObjectOpenHashMap<>());

    public static void report(Minecraft mc, Fleet.Roll roll) {
        if (!FcsClientConfig.wingmanEngineSound()) return;
        float option = FcsClientConfig.wingmanEngineVolume();
        LAST.keySet().removeIf((int id) -> mc.level.getEntity(id) == null);
        for (WingmanEntity w : mc.level.getEntitiesOfClass(WingmanEntity.class, Fleet.listener(mc).getBoundingBox().inflate(Fleet.RANGE))) {
            if (w.isRemoved()) continue;
            Last last = LAST.computeIfAbsent(w.getId(), id -> { Last l = new Last(); l.boosts = w.boostCount(); return l; });
            Vec3 v = w.getDeltaMovement();
            boolean dead = w.anim.dead();
            int does = w.tow.does();
            if (w.boostCount() != last.boosts) last.boostAge = 0;
            last.boosts = w.boostCount();
            last.boostAge++;
            float accel = Mth.clamp((float) v.subtract(last.velocity).length() / WingmanPoise.ENGINE_FULL_ACCEL, 0, 1), fast = (float) v.length();
            last.top = Math.max(fast, last.top * FADES);
            if (last.top > BRAKES_FROM && fast < 0.5F * last.top) {
                last.top = fast;
                if (!dead && !w.landed() && w.tickCount - last.braked >= BRAKES_AGAIN) {
                    last.braked = w.tickCount;
                    w.level().playLocalSound(w.getX(), w.getY() + 0.5, w.getZ(), mio_icif_sounds.FLIGHT_BRAKE.get(), SoundSource.NEUTRAL, 0.6F * option, 1.06F, false);
                }
            }
            last.velocity = v;
            if (!w.landed() && !w.onFoot() && !dead) {
                Craft craft = roll.craft(w, 0, kind(w), 0.9, SoundSource.NEUTRAL, option);
                if (craft != null) {
                    float strain = does == WingmanTow.HOLDS || does == WingmanTow.ARMS ? 0.25F : 0;
                    craft.thrust = Mth.clamp((0.22F + 0.4F * accel + 0.18F * Math.min(2, fast)) * (0.4F + 0.6F * w.anim.thrust(1)) + strain, 0, 1);
                    craft.boost = Math.max(0, 1 - last.boostAge / (float) BOOST);
                    // 0.1.11.452: a torn thruster is heard as well as a worn core. 0.1.11.454: each sounds like what it is.
                    Frame parts = w.frame.parts();
                    craft.core = (float) parts.wear(Frame.Part.CORE);
                    craft.bearing = (float) Math.max(parts.wear(Frame.Part.LEFT), parts.wear(Frame.Part.RIGHT));
                    craft.shell = (float) Math.max(parts.wear(Frame.Part.EYES), Math.max(parts.wear(Frame.Part.ARMS), parts.wear(Frame.Part.LINK)));
                    craft.wear = Math.max(craft.core, craft.bearing);
                }
            } else if (dead) {
                Craft craft = roll.craft(w, 0, kind(w), 0.9, SoundSource.NEUTRAL, option);
                if (craft != null) { craft.running = false; craft.starved = true; }
            }
            if (dead && does != WingmanTow.HANGS && fast > 0.15F) roll.craft(w, 1, "wingman_fall", 0.9, SoundSource.NEUTRAL, option);
            if (does == WingmanTow.HOLDS) {
                Craft craft = roll.craft(w, 2, "wingman_line", 0.9, SoundSource.NEUTRAL, option);
                if (craft != null) craft.thrust = Mth.clamp(fast + (float) v.y, 0, 1);
            }
            if (does == WingmanTow.FEEDS) roll.craft(w, 3, "wingman_charge", 0.9, SoundSource.NEUTRAL, option);
        }
    }

    /** A quantum suit flies on its field, a nano suit on small turbines, anything else on the pack the Armory gives it. */
    private static String kind(WingmanEntity w) {
        ItemStack chest = w.getItemBySlot(EquipmentSlot.CHEST);
        return SuitModules.isQuantumPiece(chest) ? "wingman_quantum" : SuitModules.isNanoPiece(chest) ? "wingman_nano" : "wingman";
    }
}
