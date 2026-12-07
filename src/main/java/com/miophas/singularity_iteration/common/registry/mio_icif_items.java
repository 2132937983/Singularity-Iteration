package com.miophas.singularity_iteration.common.registry;

import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.item.rotors.mio_icif_rotor;
import com.miophas.singularity_iteration.common.item.envtemplate.mio_icif_env_templates;
import com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrades;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@SuppressWarnings("null")
public class mio_icif_items {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Singularity_Iteration.MOD_ID);

    public static final ToolMaterial BRONZE = new ToolMaterial(
        BlockTags.INCORRECT_FOR_IRON_TOOL, 250, 6.0F, 2.0F, 14,
        TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "bronze_tool_materials"))
    );

    //BronzeSword
    public static final DeferredItem<Item> TOOL_BRONZE_SWORD = ITEMS.register("item_tool_bronze_sword", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).sword(BRONZE, 3.0F, -2.4F)));

    //Rotors (IC2 1.12.2 compatible stats)
    public static final DeferredItem<mio_icif_rotor> ROTOR_WOOD = ITEMS.register("rotors/item_wood_rotor", registryId -> new mio_icif_rotor(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 10800, 5, 0.25f, 10, 60, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/item/rotors/rotor_wood_model.png"), false));
    public static final DeferredItem<mio_icif_rotor> ROTOR_BRONZE = ITEMS.register("rotors/item_bronze_rotor", registryId -> new mio_icif_rotor(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 86400, 7, 0.50f, 14, 75, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/item/rotors/rotor_bronze_model.png"), true));
    public static final DeferredItem<mio_icif_rotor> ROTOR_IRON = ITEMS.register("rotors/item_iron_rotor", registryId -> new mio_icif_rotor(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 86400, 7, 0.50f, 14, 75, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/item/rotors/rotor_iron_model.png"), true));
    public static final DeferredItem<mio_icif_rotor> ROTOR_CARBON = ITEMS.register("rotors/item_carbon_rotor", registryId -> new mio_icif_rotor(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 604800, 11, 1.00f, 20, 110, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/item/rotors/rotor_carbon_model.png"), true));
    public static final DeferredItem<mio_icif_rotor> ROTOR_ADVIRON = ITEMS.register("rotors/item_adviron_rotor", registryId -> new mio_icif_rotor(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 172800, 9, 0.75f, 17, 90, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/item/rotors/rotor_steel_model.png"), true));
    public static final DeferredItem<mio_icif_rotor> ROTOR_TITANIUM_IRON = ITEMS.register("rotors/item_titanium_iron_alloy_rotor", registryId -> new mio_icif_rotor(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 192800, 9, 0.91f, 12, 100, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/item/rotors/rotor_titanium_iron_alloy_model.png"), true));
    public static final DeferredItem<mio_icif_rotor> ROTOR_SUPER_IRIDIUM = ITEMS.register("rotors/item_super_iridium_alloy_rotor", registryId -> new mio_icif_rotor(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 2147483647, 11, 1.00f, 18, 155, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/item/rotors/rotor_super_iridium_alloy_model.png"), true));

    //CarryEvent
    /** 0.1.9.1: items that were inside a machine used as a crafting material. */
    public static final DeferredItem<com.miophas.singularity_iteration.common.item.RecoveredPartsItem> RECOVERED_PARTS = ITEMS.register("normal/item_recovered_parts",
        registryId -> new com.miophas.singularity_iteration.common.item.RecoveredPartsItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);

        // 注册地形转换模板
        mio_icif_env_templates.register(eventBus);

        // 注册升级插件
        mio_icif_upgrades.register(eventBus);
    }
}

