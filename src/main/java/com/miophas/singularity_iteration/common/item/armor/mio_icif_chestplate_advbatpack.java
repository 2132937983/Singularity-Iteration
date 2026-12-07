package com.miophas.singularity_iteration.common.item.armor;

import net.minecraft.core.Holder;
import net.minecraft.world.item.equipment.ArmorMaterial;

/**
 * 高级电池背包 (Advanced BatPack)
 * 佩戴在胸甲槽，为手持电力工具充电
 */
public class mio_icif_chestplate_advbatpack extends mio_icif_chestplate_energy_pack {

    public static final int MAX_ENERGY = 600000;

    public static final int CHARGE_RATE = 1000;

    public mio_icif_chestplate_advbatpack(ArmorMaterial material, Properties properties) {
        super(material, properties, MAX_ENERGY, "advbatpack", CHARGE_RATE, 2);
    }
}