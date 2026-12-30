// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.suit.rule.Figure;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import com.miophas.singularity_iteration.core.api.suit.SuitClass;

/**
 * An upgrade unit item. The Universal Suit Modification Station installs it into a suit piece.
 * 0.1.8.6: a unit item has a tier; a Mk.II item installs the same unit as Mk.II.
 */
public class SuitModuleItem extends Item {
    private final SuitModuleType type;
    private final int tier;
    /** The unit id this item had when it was made; another one than the unit's when that unit went into it (0.1.11.447). */
    private final String id;

    public SuitModuleItem(SuitModuleType type, String id, int tier, Properties properties) {
        super(properties.stacksTo(16).rarity(Rarity.EPIC));
        this.type = type;
        this.id = id;
        this.tier = tier;
    }

    /** True for an item of a unit that went into {@link #type}. */
    public boolean old() { return !id.equals(type.id()); }
    /** The unit id the item stands for ({@code SuitRegistry.itemOf}). */
    public String unitId() { return id; }

    public SuitModuleType type() { return type; }
    /** 1 or 2 (Mk.II). */
    public int tier() { return tier; }

    /** Tier of a unit item stack (1 for addon unit items). */
    public static int tierOf(ItemStack stack) {
        return stack.getItem() instanceof SuitModuleItem item ? item.tier : 1;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return tier >= 2;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (old()) {
            tooltip.add(Component.translatable("module.mio_icif.tooltip.old", Component.translatable(type.nameKey())
                .withStyle(s -> s.withColor(type.color()))).withStyle(ChatFormatting.YELLOW));
        }
        tooltip.add(Component.literal("[").append(ModuleText.discipline(type.discipline())).append("] ").withStyle(ChatFormatting.DARK_GRAY)
            .append(type.description().withStyle(ChatFormatting.GRAY)));
        tooltip.addAll(ModuleText.figures(type, tier));
        Component action = ModuleText.action(type);
        if (action != null) tooltip.add(action.copy().withStyle(ChatFormatting.GOLD));
        // where it goes and what it takes there
        boolean quantum = type.allows(SuitClass.QUANTUM), nano = type.allows(SuitClass.NANO);
        tooltip.add(Component.translatable("module.mio_icif.tooltip.class." + (quantum && nano ? "shared" : nano ? "nano" : "quantum"),
            ModuleText.slots(type.ref()), type.latticePoints()).withStyle(ChatFormatting.DARK_AQUA));
        if (!type.switchable()) tooltip.add(Component.translatable("module.mio_icif.tooltip.structural").withStyle(ChatFormatting.DARK_GREEN));
        if (type.drainPerTick() > 0) {
            double drain = SuitModules.drainPerSecond(type, tier) / (double) SuitModules.DRAIN_INTERVAL;
            tooltip.add(Component.translatable("module.mio_icif.tooltip.drain", Figure.plain(drain, Figure.Unit.EU)).withStyle(ChatFormatting.DARK_AQUA));
        }
        Component couplings = ModuleText.couplings(type);
        if (couplings != null) tooltip.add(couplings.copy().withStyle(ChatFormatting.DARK_AQUA));
        if (type.needsVisor()) tooltip.add(Component.translatable("module.mio_icif.tooltip.visor").withStyle(ChatFormatting.DARK_GRAY));
    }
}
