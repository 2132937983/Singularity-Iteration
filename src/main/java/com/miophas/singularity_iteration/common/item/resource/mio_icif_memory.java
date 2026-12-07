package com.miophas.singularity_iteration.common.item.resource;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 记忆水晶物品。
 * 用于存储模式存储机中的扫描结果
 *
 * 可以存储一个扫描结果，包含：
 * - 物品信息
 * - UU物质消耗
 * - EU能量消耗
 */
@SuppressWarnings("null")
public class mio_icif_memory extends Item {
    private static final String CONTAINER_VERSION="scex_pattern_container";
    private static final String[] OWNED_KEYS={"item_id","item_count","item_name","uu_matter_cost_buckets","uu_matter_cost","energy_cost",CONTAINER_VERSION};

    public mio_icif_memory(Properties properties) {
        super(properties.stacksTo(1));
    }

    /**
     * 检查记忆水晶是否已存储数据
     */
    public boolean hasData(ItemStack stack) {
        CompoundTag tag=getDataTag(stack);
        return tag!=null&&(tag.contains(CONTAINER_VERSION)||tag.contains("item_id")||tag.contains("item_name"));
    }

    /**
     * 获取存储的物品名称
     */
    public String getStoredItemName(ItemStack stack) {
        CompoundTag tag = getDataTag(stack);
        if (tag != null && tag.contains("item_name")) {
            return tag.getStringOr("item_name", "");
        }
        return "";
    }

    /**
     * 获取存储的物品堆
     */
    public ItemStack getStoredItemStack(ItemStack stack) {
        CompoundTag tag=getDataTag(stack);
        return tag!=null&&validCosts(tag)?getStoredItemIdentity(stack):ItemStack.EMPTY;
    }

    /** Identity-only migration boundary; returned identity never authorizes a stored price. */
    public ItemStack getStoredItemIdentity(ItemStack stack) {
        CompoundTag tag = getDataTag(stack);
        if (tag == null || stack.getItem()!=this || stack.getCount()!=1) return ItemStack.EMPTY;
        if(tag.contains(CONTAINER_VERSION)) {
            if(!com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, CONTAINER_VERSION, net.minecraft.nbt.Tag.TAG_INT)||tag.getIntOr(CONTAINER_VERSION, 0)!=1)return ItemStack.EMPTY;
            var contents=stack.get(DataComponents.CONTAINER);
            if(contents==null||contents.getSlots()!=1)return ItemStack.EMPTY;
            var item=contents.copyOne();
            return item.getCount()==1?item:ItemStack.EMPTY;
        }
        if (com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "item_id", net.minecraft.nbt.Tag.TAG_STRING)&&com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "item_count", net.minecraft.nbt.Tag.TAG_INT)
                &&!stack.has(DataComponents.CONTAINER)) {
            String itemId = tag.getStringOr("item_id", "");
            net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(itemId);
            if (id != null) {
                net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
                if (item != null && item != net.minecraft.world.item.Items.AIR) {
                    int count = tag.getIntOr("item_count", 0);
                    if (count == 1) return new ItemStack(item);
                }
            }
        }

        return ItemStack.EMPTY;
    }

    /**
     * 获取存储的UU物质消耗
     */
    public double getUuMatterCost(ItemStack stack) {
        CompoundTag tag = getDataTag(stack);
        return tag!=null&&validCosts(tag)?buckets(tag):0;
    }

    /**
     * 获取存储的EU能量消耗
     */
    public long getEnergyCost(ItemStack stack) {
        CompoundTag tag = getDataTag(stack);
        if (tag != null && validCosts(tag)) {
            return tag.getLongOr("energy_cost", 0L);
        }
        return 0;
    }

    /**
     * 存储扫描结果到记忆水晶（旧版，使用物品名称字符串）
     */
    public void storeData(ItemStack stack, String itemName, double uuMatterCostBuckets, long energyCost) {
        if(!canReplace(stack)||itemName==null||itemName.isBlank()||!com.miophas.singularity_iteration.common.processing.StoredPattern.validCosts(uuMatterCostBuckets,energyCost))return;
        CompoundTag tag = cleanOwnedTag(stack);
        tag.putString("item_name", itemName);
        tag.putDouble("uu_matter_cost_buckets", uuMatterCostBuckets);
        tag.putLong("energy_cost", energyCost);
        if(ownsContainer(stack))stack.remove(DataComponents.CONTAINER);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    /**
     * 存储扫描结果到记忆水晶（新版，使用物品堆）
     */
    public void storeData(ItemStack stack, ItemStack storedItem, double uuMatterCostBuckets, long energyCost) {
        tryStoreData(stack,storedItem,uuMatterCostBuckets,energyCost);
    }

    public boolean tryStoreData(ItemStack stack,ItemStack storedItem,double uuMatterCostBuckets,long energyCost) {
        if(!canReplace(stack)||!com.miophas.singularity_iteration.common.processing.StoredPattern.valid(storedItem,uuMatterCostBuckets,energyCost))return false;
        var content=net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(storedItem));
        CompoundTag tag = cleanOwnedTag(stack);
        String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(storedItem.getItem()).toString();
        tag.putString("item_id", itemId);
        tag.putInt("item_count", storedItem.getCount());
        tag.putDouble("uu_matter_cost_buckets", uuMatterCostBuckets);
        tag.putLong("energy_cost", energyCost);
        tag.putString("item_name", storedItem.getHoverName().getString());
        tag.putInt(CONTAINER_VERSION,1);
        stack.set(DataComponents.CONTAINER,content);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return true;
    }

    /**
     * 清除记忆水晶中的数据
     */
    public void clearData(ItemStack stack) {
        var existing=getDataTag(stack);
        if(existing==null||existing.contains(CONTAINER_VERSION)&&!ownsContainer(stack))return;
        if(ownsContainer(stack))stack.remove(DataComponents.CONTAINER);
        var tag=cleanOwnedTag(stack);
        if(tag.isEmpty())stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
    }

    private boolean ownsContainer(ItemStack stack) {
        var tag=getDataTag(stack);return tag!=null&&com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, CONTAINER_VERSION, net.minecraft.nbt.Tag.TAG_INT)&&tag.getIntOr(CONTAINER_VERSION, 0)==1;
    }
    private boolean canReplace(ItemStack stack) {
        if(stack.getItem()!=this||stack.getCount()!=1)return false;
        var tag=getDataTag(stack);
        if(tag!=null&&tag.contains(CONTAINER_VERSION)&&!ownsContainer(stack))return false;
        return ownsContainer(stack)||!stack.has(DataComponents.CONTAINER);
    }
    private CompoundTag cleanOwnedTag(ItemStack stack) {
        var tag=getDataTag(stack);if(tag==null)tag=new CompoundTag();
        for(var key:OWNED_KEYS)tag.remove(key);return tag;
    }
    private static double buckets(CompoundTag tag) {
        if(com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "uu_matter_cost_buckets", net.minecraft.nbt.Tag.TAG_DOUBLE))return tag.getDoubleOr("uu_matter_cost_buckets", 0.0D);
        if(com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "uu_matter_cost", net.minecraft.nbt.Tag.TAG_LONG))return tag.getLongOr("uu_matter_cost", 0L)/1000.0;
        return Double.NaN;
    }
    private static boolean validCosts(CompoundTag tag) {
        return com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "energy_cost", net.minecraft.nbt.Tag.TAG_LONG)&&com.miophas.singularity_iteration.common.processing.StoredPattern.validCosts(buckets(tag),tag.getLongOr("energy_cost", 0L));
    }

    /**
     * 获取数据标签
     */
    @Nullable
    private CompoundTag getDataTag(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            return customData.copyTag();
        }
        return null;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        // 如果有数据，显示附魔光效
        return hasData(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, tooltipFlag);

        if (hasData(stack)) {
            // 显示存储的物品名称
            String itemName = getStoredItemName(stack);
            if (!itemName.isEmpty()) {
                tooltipOutput.accept(Component.translatable("tooltip.siteration.memory.stored_item", itemName));
            }

            // 0.1.11.260: both are of the scan; the Replicator takes the price of the day
            tooltipOutput.accept(Component.translatable("tooltip.siteration.memory.scan_price",
                com.miophas.singularity_iteration.common.processing.UuFormat.mb(getUuMatterCost(stack))));
            tooltipOutput.accept(Component.translatable("tooltip.siteration.memory.scan_energy", String.format(java.util.Locale.ROOT, "%,d", getEnergyCost(stack))));
            tooltipOutput.accept(Component.translatable("tooltip.siteration.memory.current_price"));
        } else {
            // 显示空状态
            tooltipOutput.accept(Component.translatable("tooltip.siteration.memory.empty"));
        }
    }

}
