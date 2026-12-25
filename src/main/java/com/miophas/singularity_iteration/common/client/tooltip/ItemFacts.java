package com.miophas.singularity_iteration.common.client.tooltip;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.miophas.singularity_iteration.common.block.wire.mio_icif_block_wire;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatures;
import com.miophas.singularity_iteration.core.runtime.diagnostics.QuietFailures;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * 0.1.11.446: the parts that every item tooltip of the mod has in common, always in this order: the name, one sentence on what the item
 * is for ({@code use.<namespace>.<path>}, with dots for the slashes), what the item itself has to tell, the few figures by which a
 * player chooses a machine, and with Shift all its technical data. An addon gets the sentence with a translation key of its own, and
 * the figures from {@code StatefulBlockEntity#specs}.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class ItemFacts {
    private ItemFacts() {}

    /** Text wider than this wraps, in every language and at every GUI scale. */
    private static final int WIDTH = 230;

    public static String useKey(ResourceLocation item) { return "use." + item.getNamespace() + "." + item.getPath().replace('/', '.'); }

    /** Before the listeners of other mods and before the tooltip that Alt holds. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> lines = event.getToolTip();
        if (stack.isEmpty() || lines.isEmpty() || stack.has(DataComponents.HIDE_TOOLTIP)) return;
        try {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            String use = useKey(id);
            if (I18n.exists(use)) lines.add(1, Component.translatable(use).withStyle(ChatFormatting.GRAY));
            List<Component> data = data(stack, event.getFlags().hasShiftDown());
            if (!data.isEmpty()) lines.addAll(event.getFlags().isAdvanced() ? technical(lines, id) : lines.size(), data);
        } catch (RuntimeException e) {
            QuietFailures.report("item-facts", "Item tooltip", e);
        }
    }

    /** Where the lines of the F3+H tooltip begin: they stay last. */
    private static int technical(List<Component> lines, ResourceLocation id) {
        for (int i = lines.size() - 1; i > 0; i--) if (lines.get(i).getString().equals(id.toString())) return i;
        return lines.size();
    }

    /** The charge in the item, then the figures of the machine: the main ones, or all of them. */
    static List<Component> data(ItemStack stack, boolean all) {
        // a cable tells its packet, its loss and its shock itself
        if (stack.getItem() instanceof BlockItem item && item.getBlock() instanceof mio_icif_block_wire) return List.of();
        SpecSheet sheet = SpecText.of(stack);
        List<Component> out = new ArrayList<>();
        long stored = stack.getItem() instanceof BlockItem ? mio_icif_entity_block.getStoredEnergyFromStack(stack) : 0;
        SpecSheet.Row storage = sheet.get("spec.mio_icif.storage");
        if (stored > 0) out.add((storage == null ? Component.translatable("tooltip.mio_icif.stored", Quantity.exact(stored) + " EU")
            : Component.translatable("tooltip.mio_icif.stored.of", Quantity.exactOf(stored, (long) storage.value(), "EU"), Quantity.percent(stored, (long) storage.value()))).withStyle(ChatFormatting.GREEN));
        boolean more = false;
        for (SpecSheet.Row row : sheet.all()) {
            if (!row.main() && !all) { more = true; continue; }
            out.add(SpecText.line(row));
        }
        if (more) out.add(Component.translatable("spec.mio_icif.more").withStyle(ChatFormatting.DARK_AQUA));
        return out;
    }

    /** Long sentences wrap; a suit piece keeps one line for each function, because a click on a line of a held tooltip switches it. */
    @SubscribeEvent
    public static void onLayout(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || event.getMaxWidth() >= 0 || !I18n.exists(useKey(BuiltInRegistries.ITEM.getKey(stack.getItem())))) return;
        if (!ArmorFeatures.features(stack).isEmpty()) return;
        event.setMaxWidth(WIDTH);
    }
}
