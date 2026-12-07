package com.miophas.singularity_iteration.common.util;

import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

@SuppressWarnings("null")
public class mio_icif_tags {

    public static final TagKey<Item> NUCLEAR = ItemTags.create(Identifier.fromNamespaceAndPath("c", "nuclear"));

    public static final TagKey<Item> CIRCUITS = ItemTags.create(Identifier.fromNamespaceAndPath("c", "circuits"));
    public static final TagKey<Item> CIRCUITS_BASIC = ItemTags.create(Identifier.fromNamespaceAndPath("c", "circuits/basic"));
    public static final TagKey<Item> CIRCUITS_ADVANCED = ItemTags.create(Identifier.fromNamespaceAndPath("c", "circuits/advanced"));

    public static final TagKey<Block> MACHINE = BlockTags.create(Identifier.fromNamespaceAndPath("c", "machine"));

    public static final TagKey<Block> CABLE = BlockTags.create(Identifier.fromNamespaceAndPath("c", "cable"));

    /**
     * 0.1.11.170: parts the wrench takes apart as it takes machines (multiblock casings and ports, machine hulls): a wrench mines
     * them fast and right-click dismantles them. They are not machines ({@link #MACHINE}): any correct tool still drops them
     * whole, they carry no settings and get no salvage.
     */
    public static final TagKey<Block> WRENCHABLE = BlockTags.create(Identifier.fromNamespaceAndPath("siteration", "wrenchable"));

    /** 0.1.11.170: items a toolbox takes besides tools, weapons and electric items (this mod's hand tools; see mio_icif_toolbox). */
    public static final TagKey<Item> TOOLBOX_STORABLE = ItemTags.create(Identifier.fromNamespaceAndPath("siteration", "toolbox_storable"));

    public static final TagKey<Block> GENERATOR = BlockTags.create(Identifier.fromNamespaceAndPath("siteration", "generator"));

    public static final TagKey<Block> ENERGY_CONTAINER = BlockTags.create(Identifier.fromNamespaceAndPath("siteration", "energy_container"));

    public static final TagKey<Block> PRODUCER = BlockTags.create(Identifier.fromNamespaceAndPath("siteration", "producer"));

    public static final TagKey<Block> CHARGEPAD = BlockTags.create(Identifier.fromNamespaceAndPath("siteration", "chargepad"));

    /** 0.1.10.39: crop sticks (plain and upgraded): a charged Electric Chainsaw or Electric Hoe breaks them at once. */
    public static final TagKey<Block> CROP_STICKS = BlockTags.create(Identifier.fromNamespaceAndPath("siteration", "crop_sticks"));

    public static final TagKey<Item> ORES_IRON = ItemTags.create(Identifier.fromNamespaceAndPath("c", "ores/iron"));
    public static final TagKey<Item> ORES_GOLD = ItemTags.create(Identifier.fromNamespaceAndPath("c", "ores/gold"));
    public static final TagKey<Item> ORES_COPPER = ItemTags.create(Identifier.fromNamespaceAndPath("c", "ores/copper"));
    public static final TagKey<Item> ORES_TIN = ItemTags.create(Identifier.fromNamespaceAndPath("c", "ores/tin"));
    public static final TagKey<Item> ORES_LEAD = ItemTags.create(Identifier.fromNamespaceAndPath("c", "ores/lead"));
    public static final TagKey<Item> ORES_URANIUM = ItemTags.create(Identifier.fromNamespaceAndPath("c", "ores/uranium"));
    public static final TagKey<Item> ORES_COAL = ItemTags.create(Identifier.fromNamespaceAndPath("c", "ores/coal"));
    public static final TagKey<Item> ORES_DIAMOND = ItemTags.create(Identifier.fromNamespaceAndPath("c", "ores/diamond"));
    public static final TagKey<Item> ORES_EMERALD = ItemTags.create(Identifier.fromNamespaceAndPath("c", "ores/emerald"));
    public static final TagKey<Item> ORES_LAPIS = ItemTags.create(Identifier.fromNamespaceAndPath("c", "ores/lapis"));
    public static final TagKey<Item> ORES_REDSTONE = ItemTags.create(Identifier.fromNamespaceAndPath("c", "ores/redstone"));
    public static final TagKey<Item> ORES_QUARTZ = ItemTags.create(Identifier.fromNamespaceAndPath("c", "ores/quartz"));
    public static final TagKey<Item> ORES_NETHER_GOLD = ItemTags.create(Identifier.fromNamespaceAndPath("c", "ores/nether_gold"));
}