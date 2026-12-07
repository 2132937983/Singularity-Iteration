package com.miophas.singularity_iteration.common.future;

import net.minecraft.network.chat.Component;

/**
 * Commodity category enum.
 * It defines the categories of commodities in the futures machine. */
@SuppressWarnings("null")
public enum CommodityCategory {
    MINERAL("mineral", "gui.siteration.future.category.mineral"),      // 矿产
    AGRICULTURE("agriculture", "gui.siteration.future.category.agriculture"),  // 农产品
    // WOOD sat inside the comment above (a broken byte swallowed the line break), so wood
    // commodities fell back to OTHER
    WOOD("wood", "gui.siteration.future.category.wood"),              // 木材
    FOOD("food", "gui.siteration.future.category.food"),              // 食物
    INDUSTRIAL("industrial", "gui.siteration.future.category.industrial"),  // 0.1.10.25: 工业品（锡、青铜、橡胶、电路……）
    OTHER("other", "gui.siteration.future.category.other");           // 其他

    private final String id;
    private final String translationKey;

    CommodityCategory(String id, String translationKey) {
        this.id = id;
        this.translationKey = translationKey;
    }

    public String getId() {
        return id;
    }

    public String getTranslationKey() {
        return translationKey;
    }

    public Component getDisplayName() {
        return Component.translatable(translationKey);
    }

    /**
     * 根据ID获取种类
     */
    public static CommodityCategory fromId(String id) {
        for (CommodityCategory category : values()) {
            if (category.id.equalsIgnoreCase(id)) {
                return category;
            }
        }
        return OTHER; // 默认返回其他
    }

    /**
     * 获取所有种类的ID数组
     */
    public static String[] getAllIds() {
        String[] ids = new String[values().length];
        for (int i = 0; i < values().length; i++) {
            ids[i] = values()[i].id;
        }
        return ids;
    }
}


