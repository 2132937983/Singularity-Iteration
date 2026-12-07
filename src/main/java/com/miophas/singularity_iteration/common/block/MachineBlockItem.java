package com.miophas.singularity_iteration.common.block;

import com.miophas.singularity_iteration.common.item.RecoveredPartsItem;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;

/**
 * Block item of the SI blocks (0.1.9.1). A machine picked up with the SI wrench keeps its
 * inventory, upgrade plugins included, in its item data. When such a machine is a crafting
 * material (for example a macerator into an advanced macerator, a solar panel into the next
 * tier), its items come back as the crafting remainder: one stack as it is, several stacks in a
 * {@link RecoveredPartsItem Recovered Parts Case}. The remainder path is the vanilla one, so it
 * works in the crafting table, the Crafter, the batch crafter and in AE2 molecular assemblers.
 */
public class MachineBlockItem extends BlockItem {
    public MachineBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public net.minecraft.world.item.ItemStackTemplate getCraftingRemainder(net.minecraft.world.item.ItemInstance stack) {
        List<ItemStack> contents = MachineContents.of(stack, null);
        if (contents.isEmpty()) return super.getCraftingRemainder(stack);
        ItemStack remainder = contents.size() == 1 ? contents.getFirst() : RecoveredPartsItem.pack(contents);
        return net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(remainder);
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity owner,
                              net.minecraft.world.entity.EquipmentSlot slot) {
        normalizeLoaded(stack);
    }

    public void normalizeLoaded(ItemStack stack) {
        var data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null) return;
        if (getBlock() instanceof com.miophas.singularity_iteration.common.block.wire.mio_icif_block_wire) {
            // Old cables saved passthrough EU as charge. A painted cable keeps its colour.
            if (!data.contains("energy")) return;
            var tag = BlockStorageData.copyTag(data);
            tag.remove("energy");
            if (tag.contains("CableColor")) BlockStorageData.pack(stack, tag);
            else stack.remove(DataComponents.BLOCK_ENTITY_DATA);
        } else if (getBlock() instanceof mio_icif_entity_block machine) {
            MachineItemData.normalizeLoaded(stack, machine, data);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag flag) {
        java.util.List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
        super.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, flag);
        if (getBlock() instanceof BlockItemTooltip blockTooltip) {
            blockTooltip.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, flag);
        }
        if (!MachineContents.has(stack)) { tooltip.forEach(tooltipOutput); return; }
        List<ItemStack> contents = MachineContents.of(stack, context.registries());
        if (contents.isEmpty()) { tooltip.forEach(tooltipOutput); return; }
        tooltip.add(Component.translatable("tooltip.siteration.machine_contents", contents.size()).withStyle(ChatFormatting.AQUA));
        RecoveredPartsItem.listContents(contents, tooltip, 4);
        tooltip.add(Component.translatable("tooltip.siteration.machine_contents.returned").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.forEach(tooltipOutput);
    }
}
