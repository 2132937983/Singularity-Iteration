// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advancement;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_quantum_sword;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_steel_shield;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * 0.1.11.79: the advancements granted from game events rather than from a machine or an item:
 * <ul>
 *   <li>"Sorry, Not Tomorrow": the Steel Riot Shield blocks a projectile;</li>
 *   <li>"Forgot to Charge": a player starves or drowns wearing the Quantum Helmet (a charged helmet refills air and food,
 *       so such a death means it ran dry);</li>
 *   <li>"You Know Nothing of Power": a player's overclocked Quantum Sword kills a mob in full netherite holding a sword.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class AdvancementEvents {
    private AdvancementEvents() {}

    /** 0.1.11.451: the milestones with a sound of their own, {@code mio_icif:<name>}; the vanilla toast is heard as before. */
    private static final Map<String, DeferredHolder<SoundEvent, SoundEvent>> MILESTONES = Map.ofEntries(
        Map.entry("root", mio_icif_sounds.PROGRESS_ROOT),
        Map.entry("industrial_prologue", mio_icif_sounds.PROGRESS_INDUSTRIAL_PROLOGUE),
        Map.entry("industrial_age", mio_icif_sounds.PROGRESS_INDUSTRIAL_AGE),
        Map.entry("energy_terminal", mio_icif_sounds.PROGRESS_ENERGY_TERMINAL),
        Map.entry("steam_engine", mio_icif_sounds.PROGRESS_STEAM_ENGINE),
        Map.entry("nano_set", mio_icif_sounds.PROGRESS_NANO_SET),
        Map.entry("quantum_set", mio_icif_sounds.PROGRESS_QUANTUM_SET),
        Map.entry("fusion_formed", mio_icif_sounds.PROGRESS_FUSION_FORMED),
        Map.entry("fusion_ignition", mio_icif_sounds.PROGRESS_FUSION_IGNITION),
        Map.entry("fusion_full_power", mio_icif_sounds.PROGRESS_FUSION_FULL_POWER),
        Map.entry("quantum_jump", mio_icif_sounds.PROGRESS_QUANTUM_JUMP),
        Map.entry("reality_refactor", mio_icif_sounds.PROGRESS_REALITY_REFACTOR),
        Map.entry("singularity_ore", mio_icif_sounds.PROGRESS_SINGULARITY_ORE));
    /** The server tick of a player's last milestone sound. */
    private static final EntityState<Integer> LAST_EARNED = EntityState.kept();

    /** 0.1.11.451: one sound a second at most, so a command that grants everything is one sound, not a hundred. */
    @SubscribeEvent
    public static void onEarn(AdvancementEvent.AdvancementEarnEvent event) {
        var id = event.getAdvancement().id();
        var sound = Singularity_Iteration.MOD_ID.equals(id.getNamespace()) ? MILESTONES.get(id.getPath()) : null;
        if (sound == null || !(event.getEntity() instanceof ServerPlayer player) || player.connection == null) return;
        int now = player.server.getTickCount(), last = LAST_EARNED.getOrDefault(player, -20);
        if (now - last >= 0 && now - last < 20) return;
        LAST_EARNED.put(player, now);
        player.playNotifySound(sound.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onShieldBlock(LivingShieldBlockEvent event) {
        if (event.isCanceled() || !event.getBlocked() || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.getUseItem().getItem() instanceof mio_icif_steel_shield && event.getDamageSource().is(DamageTypeTags.IS_PROJECTILE))
            SiAdvancements.grant(player, "shield", "blocked");
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled()) return;
        DamageSource source = event.getSource();
        LivingEntity dead = event.getEntity();
        if (dead instanceof ServerPlayer player && (source.is(DamageTypes.STARVE) || source.is(DamageTypes.DROWN))
                && player.getItemBySlot(EquipmentSlot.HEAD).is(mio_icif_items_armors.ARMOR_QUANTUM_HELMET.get()))
            SiAdvancements.grant(player, "forgot_charge", "died");
        if (source.getEntity() instanceof ServerPlayer killer && source.getDirectEntity() == killer && fullNetheriteSwordsman(dead)) {
            var sword = killer.getMainHandItem();
            if (sword.getItem() instanceof mio_icif_quantum_sword && mio_icif_quantum_sword.isHyperState(sword))
                SiAdvancements.grant(killer, "know_nothing", "kill");
        }
    }

    /** True for a mob (not a player) in netherite helmet, chestplate, leggings and boots, holding any sword. */
    public static boolean fullNetheriteSwordsman(LivingEntity e) {
        return !(e instanceof Player)
            && e.getItemBySlot(EquipmentSlot.HEAD).is(Items.NETHERITE_HELMET)
            && e.getItemBySlot(EquipmentSlot.CHEST).is(Items.NETHERITE_CHESTPLATE)
            && e.getItemBySlot(EquipmentSlot.LEGS).is(Items.NETHERITE_LEGGINGS)
            && e.getItemBySlot(EquipmentSlot.FEET).is(Items.NETHERITE_BOOTS)
            && e.getMainHandItem().is(ItemTags.SWORDS);
    }
}
