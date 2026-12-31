// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.event;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.item.armor.mio_icif_soundproof_earmuffs;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.util.WorldSounds;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;

/** 0.1.11.451: the earmuffs come off. Going on in the helmet slot they have the equip sound of the item, as all armour. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class EarmuffSounds {
    private EarmuffSounds() {}

    @SubscribeEvent
    static void onHelmet(LivingEquipmentChangeEvent event) {
        // a helmet that takes their place has its own sound
        if (event.getSlot() == EquipmentSlot.HEAD && event.getTo().isEmpty()) changed(event.getEntity(), event.getFrom(), event.getTo());
    }

    /** One slot of {@code entity} changed. Joining and dying change it too, and are not heard. */
    public static void changed(LivingEntity entity, ItemStack from, ItemStack to) {
        boolean was = from.getItem() instanceof mio_icif_soundproof_earmuffs, is = to.getItem() instanceof mio_icif_soundproof_earmuffs;
        if (was == is || !(entity instanceof Player player) || !player.isAlive() || player.tickCount < 20) return;
        WorldSounds.by(player, is ? mio_icif_sounds.EARMUFFS_ON : mio_icif_sounds.EARMUFFS_OFF);
    }
}
