package com.miophas.singularity_iteration.common.item.resource;

import com.miophas.singularity_iteration.common.util.Quantity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import com.miophas.singularity_iteration.common.processing.StoredPattern;
import com.miophas.singularity_iteration.common.processing.UuFormat;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;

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
            return tag.getString("item_name");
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
            if(!tag.contains(CONTAINER_VERSION,Tag.TAG_INT)||tag.getInt(CONTAINER_VERSION)!=1)return ItemStack.EMPTY;
            var contents=stack.get(DataComponents.CONTAINER);
            if(contents==null||contents.getSlots()!=1)return ItemStack.EMPTY;
            var item=contents.copyOne();
            return item.getCount()==1?item:ItemStack.EMPTY;
        }
        if (tag.contains("item_id",Tag.TAG_STRING)&&tag.contains("item_count",Tag.TAG_INT)
                &&!stack.has(DataComponents.CONTAINER)) {
            String itemId = tag.getString("item_id");
            ResourceLocation id = ResourceLocation.tryParse(itemId);
            if (id != null) {
                Item item = BuiltInRegistries.ITEM.get(id);
                if (item != null && item != Items.AIR) {
                    int count = tag.getInt("item_count");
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
            return tag.getLong("energy_cost");
        }
        return 0;
    }

    /**
     * 存储扫描结果到记忆水晶（旧版，使用物品名称字符串）
     */
    public void storeData(ItemStack stack, String itemName, double uuMatterCostBuckets, long energyCost) {
        if(!canReplace(stack)||itemName==null||itemName.isBlank()||!StoredPattern.validCosts(uuMatterCostBuckets,energyCost))return;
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
        if(!canReplace(stack)||!StoredPattern.valid(storedItem,uuMatterCostBuckets,energyCost))return false;
        var content=ItemContainerContents.fromItems(List.of(storedItem));
        CompoundTag tag = cleanOwnedTag(stack);
        String itemId = BuiltInRegistries.ITEM.getKey(storedItem.getItem()).toString();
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

    private boolean ownsContainer(ItemStack stack) {
        var tag=getDataTag(stack);return tag!=null&&tag.contains(CONTAINER_VERSION,Tag.TAG_INT)&&tag.getInt(CONTAINER_VERSION)==1;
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
        if(tag.contains("uu_matter_cost_buckets",Tag.TAG_DOUBLE))return tag.getDouble("uu_matter_cost_buckets");
        if(tag.contains("uu_matter_cost",Tag.TAG_LONG))return tag.getLong("uu_matter_cost")/1000.0;
        return Double.NaN;
    }
    private static boolean validCosts(CompoundTag tag) {
        return tag.contains("energy_cost",Tag.TAG_LONG)&&StoredPattern.validCosts(buckets(tag),tag.getLong("energy_cost"));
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
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);

        if (hasData(stack)) {
            // 显示存储的物品名称
            String itemName = getStoredItemName(stack);
            if (!itemName.isEmpty()) {
                tooltipComponents.add(Component.translatable("tooltip.mio_icif.memory.stored_item", itemName));
            }

            // 0.1.11.260: both are of the scan; the Replicator takes the price of the day
            tooltipComponents.add(Component.translatable("tooltip.mio_icif.memory.scan_price",
                UuFormat.mb(getUuMatterCost(stack))));
            tooltipComponents.add(Component.translatable("tooltip.mio_icif.memory.scan_energy", Quantity.exact(getEnergyCost(stack))));
            tooltipComponents.add(Component.translatable("tooltip.mio_icif.memory.current_price"));
        } else {
            // 显示空状态
            tooltipComponents.add(Component.translatable("tooltip.mio_icif.memory.empty"));
        }
    }

}
