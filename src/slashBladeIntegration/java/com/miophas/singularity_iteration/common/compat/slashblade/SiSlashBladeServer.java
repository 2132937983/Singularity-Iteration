// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.compat.slashblade;

import com.miophas.singularity_iteration.common.registry.TransferCapabilities;

import com.miophas.singularity_iteration.common.armory.ArmoryMaintenance;
import com.miophas.singularity_iteration.common.armory.blade.BladeCore;
import com.miophas.singularity_iteration.common.armory.blade.BladeEnergyStorage;
import com.miophas.singularity_iteration.common.armory.blade.BladeResources;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.common.suit.SuitEnergyPool;
import mods.flammpfeil.slashblade.capability.slashblade.BladeStateAccess;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.SlashArtsRegistry;
import mods.flammpfeil.slashblade.slasharts.SlashArts;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * 0.1.11.233 (SlashBlade collab B1): the server side of the collab blades on SlashBlade's events. Loaded only by
 * {@link SiSlashBlade} when SlashBlade is installed.
 *
 * <ul>
 *   <li>which blade a stack is: SlashBlade's translation key ({@link CollabBlade#resolver});</li>
 *   <li>an FE item energy storage on {@code slashblade:slashblade} for the collab blades: the Armory and FE chargers fill them;</li>
 *   <li>a worn electric suit charges the blades its wearer carries (0.1.11.238);</li>
 *   <li>a slash art is paid when it begins ({@link #pay}); a blade without the EU uses SlashBlade's own art instead
 *       (0.1.11.238), so nothing is refused;</li>
 *   <li>a blade the Armory has fully repaired is no longer broken.</li>
 * </ul>
 */
final class SiSlashBladeServer {
    private SiSlashBladeServer() {}

    static void register(IEventBus modEventBus) {
        CollabBlade.resolver = SiSlashBladeServer::resolve;
        ArmoryMaintenance.afterRepair = SiSlashBladeServer::afterRepair;
        modEventBus.addListener(SiSlashBladeServer::capabilities);
        NeoForge.EVENT_BUS.register(SiSlashBladeServer.class);
        // 0.1.11.234 (B2): slash arts, special effects and their combo states
        SiSlashBladeContent.register(modEventBus);
        NeoForge.EVENT_BUS.register(SiBladePassives.class);
        NeoForge.EVENT_BUS.register(SiArtClock.class);
    }

    static CollabBlade resolve(ItemStack stack) {
        if (!(stack.getItem() instanceof ItemSlashBlade)) return null;
        return BladeStateAccess.of(stack).map(s -> CollabBlade.byTranslationKey(s.getTranslationKey())).orElse(null);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        for (Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM)
            if (item instanceof ItemSlashBlade)
                TransferCapabilities.registerEnergyItem(event, (stack, ctx) -> BladeEnergyStorage.of(stack), item);
    }

    private static void afterRepair(ItemStack stack) {
        try {
            if (stack.getDamageValue() == 0 && CollabBlade.of(stack) != null)
                BladeStateAccess.of(stack).filter(ISlashBladeState::isBroken).ifPresent(s -> s.setBroken(false));
        } catch (RuntimeException ignored) {
            // a SlashBlade without the member: the blade stays broken until it is used
        }
    }

    /** 0.1.11.238: once a second the worn electric suit charges each collab blade its wearer carries. */
    @SubscribeEvent
    static void onUpdate(SlashBladeEvent.UpdateEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Player player)
            || player.tickCount % CollabBlade.CHARGE_INTERVAL != 0) return;
        ItemStack stack = event.getBlade();
        CollabBlade kind = CollabBlade.of(stack);
        if (kind == null) return;
        if (kind == CollabBlade.SINGULARITY)        // 0.1.11.248: one made before; a colour the player chose stays
            BladeStateAccess.of(stack).filter(s -> (s.getColorCode() & 0xFFFFFF) == CollabBlade.OLD_SWORDS).ifPresent(s -> s.setColorCode(CollabBlade.SWORDS));
        BladeCore c = CollabBlade.core(stack);
        if (BladeResources.room(c, kind) <= 0) return;
        long got = fromSuit(player, c, kind);
        if (got > 0) CollabBlade.set(stack, c.withEu(c.eu() + got));
    }

    /** EU taken from the suit: all four pieces of a full set, else the chestplate. No Energy Saving: the EU is moved, not spent. */
    private static long fromSuit(Player player, BladeCore c, CollabBlade kind) {
        var api = MioIcifAPI.instance().getItemAPI();
        ItemStack[] set = SuitEnergyPool.fullSet(player);
        if (set == null) {
            ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
            if (chest.isEmpty() || !api.isElectricArmor(chest)) return 0;
            set = new ItemStack[]{chest};
        }
        long capacity = 0;
        for (ItemStack piece : set) capacity += api.getElectricArmorMaxEnergy(piece);
        return SuitEnergyPool.drain(set, BladeResources.suitCharge(c, kind, SuitEnergyPool.stored(set), capacity));
    }

    @SubscribeEvent
    static void onSlashArt(SlashBladeEvent.PerformSlashArtEvent event) {
        LivingEntity user = event.getEntityLiving();
        if (user == null || user.level().isClientSide() || event.getType() == SlashArts.ArtsType.Fail) return;
        CollabBlade kind = own(user);
        if (kind != null && !affordable(user, kind)) event.setComboState(plain(kind).doArts(event.getType(), user));
    }

    /**
     * 0.1.11.243 (R5): the combo of a super art. SlashBlade starts super arts without {@link
     * SlashBladeEvent.PerformSlashArtEvent} ({@code SuperSlashArts}), so a blade without the EU is turned away here.
     */
    static Identifier superArt(LivingEntity user, Identifier combo) {
        CollabBlade kind = user == null ? null : own(user);
        return kind == null || affordable(user, kind) ? combo : plain(kind).doArts(SlashArts.ArtsType.Super, user);
    }

    /**
     * Pays the art that has just begun: the click action of each of our combo states, so every way to start one pays, and
     * an art that does not start costs nothing (up to 0.1.11.242 super arts were free).
     */
    static void pay(LivingEntity user) {
        if (user.level().isClientSide()) return;
        CollabBlade kind = own(user);
        if (kind == null) return;
        ItemStack stack = user.getMainHandItem();
        BladeCore paid = BladeResources.slashArt(CollabBlade.core(stack), kind);
        if (paid != null) CollabBlade.set(stack, paid);
    }

    private static boolean affordable(LivingEntity user, CollabBlade kind) {
        return BladeResources.affordable(CollabBlade.core(user.getMainHandItem()), kind);
    }

    /** The collab blade in the hand, if it has its own art: one that was changed to another art fires that for free. */
    private static CollabBlade own(LivingEntity user) {
        ItemStack stack = user.getMainHandItem();
        CollabBlade kind = CollabBlade.of(stack);
        return kind != null && BladeStateAccess.of(stack).filter(s -> art(kind).equals(s.getSlashArtsKey())).isPresent() ? kind : null;
    }

    /** The collab slash art of a blade. */
    private static Identifier art(CollabBlade kind) {
        return switch (kind) {
            case NANO -> SiSlashBladeContent.PIEZO_CLEAVE.getId();
            case QUANTUM -> SiSlashBladeContent.COLLAPSE_CUT.getId();
            case SINGULARITY -> SiSlashBladeContent.EVENT_HORIZON.getId();
        };
    }

    /** SlashBlade's own slash art a blade uses without EU. */
    private static SlashArts plain(CollabBlade kind) {
        return switch (kind) {
            case NANO -> SlashArtsRegistry.DRIVE_VERTICAL.get();
            case QUANTUM -> SlashArtsRegistry.JUDGEMENT_CUT.get();
            case SINGULARITY -> SlashArtsRegistry.VOID_SLASH.get();
        };
    }
}
