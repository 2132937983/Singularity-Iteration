package com.miophas.singularity_iteration.common.item;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.block.BastionRegistry;
import com.miophas.singularity_iteration.common.armory.ArmoryRegistry;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.builder.BuilderRegistry;
import com.miophas.singularity_iteration.common.guide.GuideBook;
import com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors;
import com.miophas.singularity_iteration.common.item.build.CFSprayerItem;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.item.crop.CropSeedItem;
import com.miophas.singularity_iteration.common.item.envtemplate.mio_icif_env_templates;
import com.miophas.singularity_iteration.common.item.lathe.mio_icif_lathe_items;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_bat;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import com.miophas.singularity_iteration.common.item.reactor.mio_icif_reactors;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_items_tools;
import com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrades;
import com.miophas.singularity_iteration.common.logistics.LogisticsRegistry;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.machine.storage.StorageTier;
import com.miophas.singularity_iteration.common.registry.mio_icif_items;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.item.IItemAPI;
import com.miophas.singularity_iteration.core.api.suit.SuitClass;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import com.miophas.singularity_iteration.core.runtime.diagnostics.QuietFailures;
import net.neoforged.fml.ModList;

/**
 * The mod's creative tab, grouped by kind so that each kind sits in one run (0.1.11.160; regrouped 0.1.11.161):
 * <ol>
 *   <li>items: the manual; every tool (hand and electric tools, scanners, remotes and the TESU connector, the building tools:
 *       sprayer, obscurator, painters, the lathing tools, boxes); weapons and explosives; armour and trinkets; ores and resource
 *       blocks; each metal's chain (raw, crushed, dust, nugget, ingot, plate, dense plate, casing); non-metals; nuclear and
 *       advanced materials; components; batteries; reactor components; upgrades and templates; farming; food; fluid containers;
 *       odds and ends;</li>
 *   <li>blocks: cables and transformers; energy storage (BatBox to TESU); generators (EU, kinetic, heat, steam); the nuclear and
 *       fusion reactors; machines; item and fluid transport; every building block (hulls, scaffolds, storage boxes and tanks,
 *       glass, doors, construction foam, rubber wood);</li>
 *   <li>last, the suit modification station and the nano and quantum suit plugins (units, Mk.II after each Mk.I, the bay
 *       expander, the lattice densifier, frame cores).</li>
 * </ol>
 * Electric items come empty, then full. 0.1.11.160 put things by theme (the connector by the TESU, the storage boxes with the
 * pipes...), which split the tools and the building blocks over several places.
 */
@SuppressWarnings("null")
public class mio_icif_creativeTabs {

    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Singularity_Iteration.MOD_ID);

    public static final Supplier<CreativeModeTab> ICIF_TAB = TABS.register("icif_tab", () -> CreativeModeTab.builder()
            .icon(() -> new ItemStack(mio_icif_blocks.THERMAL_GENERATOR.get()))
            .title(Component.translatable("itemGroup.mio_icif"))
            .displayItems((parameters, output) -> {
                GuideBook.addToTab(output);
                // items
                tools(output);
                weapons(output);
                armor(output);
                worldResources(output);
                metals(output);
                nonMetals(output);
                nuclearMaterials(output);
                advancedMaterials(output);
                components(output);
                batteries(output);
                reactorComponents(output);
                upgrades(output);
                farming(output);
                food(output);
                fluids(output);
                miscItems(output);
                // blocks
                grid(output);
                energyStorage(output);
                generators(output);
                reactors(output);
                machines(output);
                logistics(output);
                building(output);
                suit(output);   // the suit station and the nano / quantum plugins close the tab
            }).build());

    // ------------------------------------------------------------------ stacks

    private static void add(CreativeModeTab.Output out, ItemLike... items) {
        for (ItemLike item : items) out.accept(item);
    }

    private static IItemAPI api() { return MioIcifAPI.instance().getItemAPI(); }

    /** A battery-based item holding {@code energy}. */
    private static ItemStack charged(ItemLike item, long energy) {
        ItemStack stack = new ItemStack(item);
        api().setBatteryEnergy(stack, energy);
        return stack;
    }

    /** A battery-based item at full charge. */
    private static ItemStack full(ItemLike item) {
        ItemStack stack = new ItemStack(item);
        api().setBatteryEnergy(stack, api().getBatteryCapacity(stack));
        return stack;
    }

    /** An electric tool (its own energy store) holding {@code energy}. */
    private static ItemStack tool(ItemLike item, long energy) {
        ItemStack stack = new ItemStack(item);
        api().setElectricToolEnergy(stack, energy);
        return stack;
    }

    /** An electric tool at full charge. */
    private static ItemStack fullTool(ItemLike item) {
        ItemStack stack = new ItemStack(item);
        api().setElectricToolEnergy(stack, api().getElectricToolMaxEnergy(stack));
        return stack;
    }

    /** A battery item ({@link mio_icif_bat}) holding {@code energy}. */
    private static ItemStack bat(ItemLike item, long energy) {
        ItemStack stack = new ItemStack(item);
        ((mio_icif_bat) stack.getItem()).setEnergy(stack, energy);
        return stack;
    }

    /**
     * The item empty, then full (battery-based). 0.1.11.161: the empty one is written out: many tools hold their full capacity
     * as the default charge, so the item as registered is the full one and the tab used to show no empty one.
     */
    private static void withFull(CreativeModeTab.Output out, ItemLike... items) {
        for (ItemLike item : items) {
            out.accept(charged(item, 0));
            out.accept(full(item));
        }
    }

    /** The item empty, then full (electric tool). */
    private static void withFullTool(CreativeModeTab.Output out, ItemLike... items) {
        for (ItemLike item : items) {
            out.accept(tool(item, 0));
            out.accept(fullTool(item));
        }
    }

    /** A battery item at 0, then at {@code max}. */
    private static void batPair(CreativeModeTab.Output out, ItemLike item, long max) {
        out.accept(bat(item, 0));
        out.accept(bat(item, max));
    }

    /** An energy crystal empty, then full. */
    private static void crystal(CreativeModeTab.Output out, ItemLike... items) {
        for (ItemLike item : items) {
            out.accept(bat(item, 0));
            ItemStack full = new ItemStack(item);
            if (full.getItem() instanceof mio_icif_bat bat) bat.setEnergy(full, bat.getMaxEnergy());
            out.accept(full);
        }
    }

    /** A storage block as crafted, then holding {@code energy} (its block entity data). */
    private static void storageBlock(CreativeModeTab.Output out, ItemLike block, long energy, String blockEntityId) {
        out.accept(block);
        ItemStack full = new ItemStack(block);
        full.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(createEnergyTag(energy, blockEntityId)));
        out.accept(full);
    }

    /** The cell of each fluid, full. */
    private static void cells(CreativeModeTab.Output out, Fluid... fluids) {
        for (Fluid fluid : fluids) {
            out.accept(mio_icif_cells.getFilledCellForFluidStack(fluid));
        }
    }

    private static void seed(CreativeModeTab.Output out, String crop) {
        out.accept(CropSeedItem.createSeedStack(mio_icif_normal.CROP_SEED.get(), "mio_icif", crop, 0, 0, 0));
    }

    // ================================================================== items

    /** Every tool in one place: hand and electric tools, scanners, remotes, the TESU connector, building and farming tools. */
    private static void tools(CreativeModeTab.Output o) {
        // bronze and hand tools
        add(o, mio_icif_items_tools.TOOL_BRONZE_PICKAXE, mio_icif_items_tools.TOOL_BRONZE_AXE, mio_icif_items_tools.TOOL_BRONZE_SHOVEL,
            mio_icif_items_tools.TOOL_BRONZE_HOE, mio_icif_items.TOOL_BRONZE_SWORD, mio_icif_items_tools.TOOL_HAMMER, mio_icif_items_tools.TOOL_CUTTER,
            mio_icif_items_tools.WRENCH, mio_icif_items_tools.TOOL_TREE_TAP, mio_icif_normal.WEEDING_TROWEL);
        // electric tools
        withFull(o, mio_icif_items_tools.WRENCH_ELC, mio_icif_items_tools.TREETAP_ELC, mio_icif_items_tools.IRON_DRILLER, mio_icif_items_tools.DIAMOND_DRILLER,
            mio_icif_items_tools.IRIDIUM_DRILLER, mio_icif_items_tools.IRON_CHAINSAW, mio_icif_items_tools.IRON_HOE, mio_icif_items_tools.TOOL_LASER_MINER,
            mio_icif_items_tools.POWER_UNIT_SMALL, mio_icif_items_tools.POWER_UNIT);
        // scanners and meters
        withFull(o, mio_icif_items_tools.OD_SCANNER, mio_icif_items_tools.OV_SCANNER);
        add(o, mio_icif_items_tools.AREA_SCANNER);
        withFull(o, mio_icif_normal.CROP_ANALYZER.get());
        o.accept(mio_icif_items_tools.EU_METER.get());   // 0.1.11.200 (T5c): the multimeter; the wind meter and geomagnetic detector convert into it
        // remotes and link tools
        withFull(o, mio_icif_items_tools.ELECTRIC_WIRELESS_MANAGER.get());
        add(o, mio_icif_normal.TESU_CONNECTOR, mio_icif_normal.FREQ, mio_icif_normal.SETTINGS_CARD, ArmoryRegistry.REMOTE);
        withFull(o, mio_icif_normal.PORTABLE_FUTURES_TRADER.get());   // 0.1.10.38
        // portable electric devices
        withFull(o, mio_icif_items_tools.ELECTRIC_NUTRITION_SUPPLY, mio_icif_items_tools.ELECTRIC_FIRST_AID_LIFE_SUPPORT,
            mio_icif_items_tools.ELECTRIC_FORCE_FIELD_GENERATOR, mio_icif_items_tools.ELECTRIC_FISHING_ROD, mio_icif_items_tools.ELECTRIC_LIGHTER);
        // building tools: the construction foam sprayer (empty, then with a full tank), the obscurator, the painters
        add(o, mio_icif_normal.CF_SPRAYER);
        ItemStack fullSprayer = new ItemStack(mio_icif_normal.CF_SPRAYER.get());
        mio_icif_normal.CF_SPRAYER.get().fillFluid(fullSprayer, new FluidStack(mio_icif_fluids.CONSTRUCTIONFOAM.get(), CFSprayerItem.CAPACITY));
        o.accept(fullSprayer);
        withFull(o, mio_icif_normal.OBSCURATOR.get());   // 0.1.11.161: it is electric too
        add(o, mio_icif_normal.PAINTER, mio_icif_normal.PAINTER_WHITE, mio_icif_normal.PAINTER_ORANGE, mio_icif_normal.PAINTER_MAGENTA, mio_icif_normal.PAINTER_LIGHT_BLUE,
            mio_icif_normal.PAINTER_YELLOW, mio_icif_normal.PAINTER_LIME, mio_icif_normal.PAINTER_PINK, mio_icif_normal.PAINTER_GRAY, mio_icif_normal.PAINTER_LIGHT_GRAY,
            mio_icif_normal.PAINTER_CYAN, mio_icif_normal.PAINTER_PURPLE, mio_icif_normal.PAINTER_BLUE, mio_icif_normal.PAINTER_BROWN, mio_icif_normal.PAINTER_GREEN,
            mio_icif_normal.PAINTER_RED, mio_icif_normal.PAINTER_BLACK);
        // lathing tools
        add(o, mio_icif_lathe_items.IRON_LATHING_TOOL, mio_icif_lathe_items.DIAMOND_LATHING_TOOL);
        // boxes
        add(o, mio_icif_normal.TOOLBOX, mio_icif_normal.TOOLBOX_X, mio_icif_normal.CONTAIN_MENT_BOX);
    }

    private static void weapons(CreativeModeTab.Output o) {
        withFull(o, mio_icif_items_tools.NANO_SABER.get());
        withFullTool(o, mio_icif_items_tools.QUANTUM_SWORD.get());
        withFull(o, mio_icif_items_tools.PLASMA_LAUNCHER.get());
        withFullTool(o, mio_icif_items_tools.ELECTRIC_RIFLE, mio_icif_items_tools.ADVANCED_ELECTRIC_RIFLE, mio_icif_items_tools.TACTICAL_LASER_RIFLE,
            mio_icif_items_tools.PLASMA_AIR_CANNON, mio_icif_items_tools.ELECTRIC_PLASMA_GUN, mio_icif_items_tools.TACHYON_DISRUPTOR);
        withFull(o, mio_icif_items_tools.NANO_BOW.get());
        withFullTool(o, mio_icif_items_tools.ROCKET_LAUNCHER.get());
        add(o, mio_icif_items_tools.ROCKET);
        withFull(o, mio_icif_items_tools.STEEL_SHIELD.get());
        // explosives
        add(o, mio_icif_normal.DYNAMITE, mio_icif_normal.STICKY_DYNAMITE, mio_icif_normal.REMOTE, mio_icif_blocks.IC_TNT, mio_icif_blocks.NUKE);
    }

    private static void armor(CreativeModeTab.Output o) {
        add(o, mio_icif_items_armors.ARMOR_BRONZE_HELMET, mio_icif_items_armors.ARMOR_BRONZE_CHESTPLATE, mio_icif_items_armors.ARMOR_BRONZE_LEGGINGS,
            mio_icif_items_armors.ARMOR_BRONZE_BOOTS, mio_icif_items_armors.HAZMAT_HELMET, mio_icif_items_armors.HAZMAT_CHESTPLATE, mio_icif_items_armors.HAZMAT_LEGGINGS,
            mio_icif_items_armors.HAZMAT_BOOTS, mio_icif_normal.STATIC_BOOTS);
        o.accept(mio_icif_items_armors.SOUNDPROOF_EARMUFFS.get());   // 0.1.10.14
        withFull(o, mio_icif_items_armors.ARMOR_DIVING_MASK, mio_icif_items_armors.ARMOR_NIGHTVISION_GOGGLES);
        // battery packs and jetpacks
        withFull(o, mio_icif_items_armors.ARMOR_BATPACK, mio_icif_items_armors.ARMOR_ADV_BATPACK, mio_icif_items_armors.ARMOR_ENERGYPACK,
            mio_icif_items_armors.ARMOR_LAPPACK, mio_icif_items_armors.ARMOR_JETPACK_ELECTRIC, mio_icif_items_armors.ARMOR_ADVANCED_JETPACK);
        // nano and quantum suits (0.1.9.0: heavy / advanced quantum chestplates and solar helmets retired: frame cores)
        withFull(o, mio_icif_items_armors.ARMOR_NANO_HELMET, mio_icif_items_armors.ARMOR_NANO_CHESTPLATE, mio_icif_items_armors.ARMOR_NANO_LEGGINGS,
            mio_icif_items_armors.ARMOR_NANO_BOOTS, mio_icif_items_armors.ARMOR_QUANTUM_HELMET, mio_icif_items_armors.ARMOR_QUANTUM_CHESTPLATE,
            mio_icif_items_armors.ARMOR_QUANTUM_LEGGINGS, mio_icif_items_armors.ARMOR_QUANTUM_BOOTS);
        trinkets(o);
    }

    /** The Curios trinkets, empty then full (only with Curios). */
    private static void trinkets(CreativeModeTab.Output o) {
        if (!ModList.get().isLoaded("curios")) return;
        try {
            Class<?> curios = Class.forName("com.miophas.singularity_iteration.common.integration.CuriosIntegration");
            for (String field : new String[]{"TRINKET_FIREPROOF_NECKLACE", "TRINKET_ENERGY_CRYSTAL_BELT", "TRINKET_LAPORTON_CRYSTAL_BELT",
                                             "TRINKET_LIFE_SUPPORT_RING", "TRINKET_FLIGHT_RING"}) {
                ItemLike item = ((DeferredItem<?>) curios.getField(field).get(null)).get();
                o.accept(tool(item, 0));
                o.accept(fullTool(item));
            }
        } catch (Exception e) {
            QuietFailures.report("creative-tab-curios", "Creative tab entries of the Curios trinkets", e);
        }
    }

    /** Ores, raw ore blocks, metal blocks, irradiated ground and the rubber tree: what the world gives. */
    private static void worldResources(CreativeModeTab.Output o) {
        // ores, each with its deepslate form
        add(o, mio_icif_blocks.BLOCK_ORE_TIN, mio_icif_blocks.BLOCK_ORE_TIN_IN_DEEP, mio_icif_blocks.BLOCK_ORE_LEAD, mio_icif_blocks.BLOCK_ORE_LEAD_IN_DEEP);
        o.accept(mio_icif_blocks.BLOCK_ORE_SILVER.get());          // 0.1.11.98
        add(o, mio_icif_blocks.BLOCK_ORE_SILVER_IN_DEEP, mio_icif_blocks.BLOCK_ORE_URAN, mio_icif_blocks.BLOCK_ORE_URAN_IN_DEEP, mio_icif_blocks.BLOCK_ORE_NIOBIUM,
            mio_icif_blocks.BLOCK_ORE_NIOBIUM_IN_DEEP, mio_icif_blocks.BLOCK_ORE_TITANIUM, mio_icif_blocks.BLOCK_ORE_TITANIUM_IN_DEEP);
        o.accept(mio_icif_blocks.BLOCK_ORE_IRIDIUM_IN_DEEP.get());   // 0.1.10.36: made by nuclear blasts
        // raw ore blocks
        add(o, mio_icif_blocks.BLOCK_RAW_TIN, mio_icif_blocks.BLOCK_RAW_LEAD, mio_icif_blocks.BLOCK_RAW_SILVER, mio_icif_blocks.BLOCK_RAW_URAN,
            mio_icif_blocks.BLOCK_RAW_NIOBIUM, mio_icif_blocks.BLOCK_RAW_TITANIUM);
        // metal blocks
        add(o, mio_icif_blocks.BLOCK_TIN, mio_icif_blocks.BLOCK_BRONZE, mio_icif_blocks.BLOCK_LEAD, mio_icif_blocks.BLOCK_SILVER, mio_icif_blocks.BLOCK_ADVIRON,
            mio_icif_blocks.BLOCK_URAN, mio_icif_blocks.BLOCK_NIOBIUM, mio_icif_blocks.BLOCK_TITANIUM);
        // irradiated ground
        add(o, mio_icif_blocks.BLOCK_RADIATING_STONE, mio_icif_blocks.BLOCK_RADIATING_DIRT, mio_icif_blocks.BLOCK_RADIATING_DEEPSLATE);
        // the rubber tree (its planks and other wood blocks are with the building blocks)
        add(o, mio_icif_blocks.BLOCK_RUBBER_SAPLING, mio_icif_blocks.BLOCK_RUBBER_TREE, mio_icif_blocks.BLOCK_STRIPPED_RUBBER_WOOD, mio_icif_blocks.BLOCK_RUBBER_LEAF);
    }

    /** Each metal: raw, crushed, purified crushed, dust, small dust, nugget, ingot, plate, dense plate, casing. */
    private static void metals(CreativeModeTab.Output o) {
        // copper
        add(o, mio_icif_resources.COPPER_ORE_CRUSHED, mio_icif_resources.COPPER_ORE_CRUSHED_PURIFIED, mio_icif_resources.COPPER_DUST, mio_icif_resources.COPPER_DUST_SMALL,
            mio_icif_resources.COPPER_NUGGET, mio_icif_resources.COPPER_PLATE, mio_icif_resources.COPPER_DENSEPLATE, mio_icif_resources.COPPER_CASING);
        // tin
        add(o, mio_icif_resources.RAW_TIN, mio_icif_resources.TIN_ORE_CRUSHED, mio_icif_resources.TIN_ORE_CRUSHED_PURIFIED, mio_icif_resources.TIN_DUST,
            mio_icif_resources.TIN_DUST_SMALL, mio_icif_resources.TIN_NUGGET, mio_icif_resources.INGOT_TIN, mio_icif_resources.TIN_PLATE,
            mio_icif_resources.TIN_DENSEPLATE, mio_icif_resources.TIN_CASING);
        // bronze
        add(o, mio_icif_resources.BRONZE_DUST, mio_icif_resources.BRONZE_DUST_SMALL, mio_icif_resources.INGOT_BRONZE, mio_icif_resources.BRONZE_PLATE,
            mio_icif_resources.BRONZE_DENSEPLATE, mio_icif_resources.BRONZE_CASING);
        // iron
        add(o, mio_icif_resources.IRON_ORE_CRUSHED, mio_icif_resources.IRON_ORE_CRUSHED_PURIFIED, mio_icif_resources.IRON_DUST, mio_icif_resources.IRON_DUST_SMALL,
            mio_icif_resources.IRON_PLATE, mio_icif_resources.IRON_DENSEPLATE, mio_icif_resources.IRON_CASING);
        // refined iron
        add(o, mio_icif_resources.ADVIRON_INGOT, mio_icif_resources.ADVIRON_PLATE, mio_icif_resources.ADVIRON_DENSEPLATE, mio_icif_resources.ADVIRON_CASING);
        // gold
        add(o, mio_icif_resources.GOLD_ORE_CRUSHED, mio_icif_resources.GOLD_ORE_CRUSHED_PURIFIED, mio_icif_resources.GOLDEN_DUST, mio_icif_resources.GOLDEN_DUST_SMALL,
            mio_icif_resources.GOLDEN_PLATE, mio_icif_resources.GOLDEN_DENSEPLATE, mio_icif_resources.GOLDEN_CASING);
        // lead
        add(o, mio_icif_resources.RAW_LEAD, mio_icif_resources.LEAD_ORE_CRUSHED, mio_icif_resources.LEAD_ORE_CRUSHED_PURIFIED, mio_icif_resources.LEAD_DUST,
            mio_icif_resources.LEAD_DUST_SMALL, mio_icif_resources.LEAD_NUGGET, mio_icif_resources.LEAD_INGOT, mio_icif_resources.LEAD_PLATE,
            mio_icif_resources.LEAD_DENSEPLATE, mio_icif_resources.LEAD_CASING);
        // silver (0.1.11.98; plate, dense plate and casing 0.1.11.153)
        add(o, mio_icif_resources.RAW_SILVER, mio_icif_resources.SILVER_ORE_CRUSHED, mio_icif_resources.SILVER_ORE_CRUSHED_PURIFIED, mio_icif_resources.SILVER_DUST,
            mio_icif_resources.SILVER_DUST_SMALL, mio_icif_resources.SILVER_NUGGET, mio_icif_resources.SILVER_INGOT, mio_icif_resources.SILVER_PLATE,
            mio_icif_resources.SILVER_DENSEPLATE, mio_icif_resources.SILVER_CASING);
        // niobium
        add(o, mio_icif_resources.RAW_NIOBIUM, mio_icif_resources.NIOBIUM_ORE_CRUSHED, mio_icif_resources.NIOBIUM_ORE_CRUSHED_PURIFIED, mio_icif_resources.NIOBIUM_DUST,
            mio_icif_resources.NIOBIUM_DUST_SMALL, mio_icif_resources.NIOBIUM_INGOT, mio_icif_resources.NIOBIUM_PLATE, mio_icif_resources.NIOBIUM_DENSEPLATE,
            mio_icif_resources.NIOBIUM_CASING);
        // titanium
        add(o, mio_icif_resources.RAW_TITANIUM, mio_icif_resources.TITANIUM_ORE_CRUSHED, mio_icif_resources.TITANIUM_ORE_CRUSHED_PURIFIED,
            mio_icif_resources.TITANIUM_DUST, mio_icif_resources.TITANIUM_DUST_SMALL, mio_icif_resources.TITANIUM_NUGGET, mio_icif_resources.TITANIUM_INGOT,
            mio_icif_resources.TITANIUM_PLATE, mio_icif_resources.TITANIUM_DENSEPLATE, mio_icif_resources.TITANIUM_CASING);
        // niobium-titanium
        add(o, mio_icif_resources.NIOBIUM_TITANIUM_DUST, mio_icif_resources.NIOBIUM_TITANIUM_INGOT, mio_icif_resources.NIOBIUM_TITANIUM_PLATE);
        // iridium
        add(o, mio_icif_resources.IRIDIUM, mio_icif_resources.SHARD_IRIDIUM, mio_icif_resources.IRIDIUM_DUST_SMALL, mio_icif_resources.IRIDIUM_INGOT,
            mio_icif_resources.IRIDIUM_PLATE);
        // advanced alloy
        add(o, mio_icif_resources.ALLOY_INGOT, mio_icif_resources.ALLOY_PLATE, mio_icif_resources.DCP_PLATE);
    }

    private static void nonMetals(CreativeModeTab.Output o) {
        // rubber
        add(o, mio_icif_resources.HARZ, mio_icif_resources.RUBBER);
        // lapis and obsidian
        add(o, mio_icif_resources.LAPI_DUST, mio_icif_resources.LAPI_DUST_SMALL, mio_icif_resources.LAPI_PLATE, mio_icif_resources.LAPI_DENSEPLATE,
            mio_icif_resources.OBSIDIAN_DUST, mio_icif_resources.OBSIDIAN_DUST_SMALL, mio_icif_resources.OBSIDIAN_PLATE, mio_icif_resources.OBSIDIAN_DENSEPLATE);
        // gems
        add(o, mio_icif_resources.DIAMOND_DUST, mio_icif_resources.DIAMOND_DUST_SMALL, mio_icif_normal.INDUSTRIAL_DIAMOND, mio_icif_resources.EMERALD_DUST,
            mio_icif_resources.EMERALD_DUST_SMALL, mio_icif_resources.ENDER_PEARL_DUST, mio_icif_resources.ENERGIUM_DUST);
        // coal and carbon
        add(o, mio_icif_resources.COAL_DUST, mio_icif_resources.CHARCOAL_DUST, mio_icif_resources.COAL_BALL, mio_icif_resources.ZIP_COAL_BLOCK,
            mio_icif_resources.COAL_CHUNK, mio_icif_resources.COAL_FABRE, mio_icif_resources.COAL_MESH, mio_icif_resources.CARBON_PLATE);
        // other dusts
        add(o, mio_icif_resources.STONE_DUST, mio_icif_resources.CLAY_DUST, mio_icif_resources.NETHERRACK_DUST, mio_icif_resources.FLINT_DUST,
            mio_icif_resources.SILICONDIOXIDE_DUST, mio_icif_resources.SULFUR_DUST, mio_icif_resources.SULFUR_DUST_SMALL, mio_icif_resources.NITRE_DUST,
            mio_icif_resources.LITHIUM_DUST, mio_icif_resources.LITHIUM_DUST_SMALL, mio_icif_resources.GRIN_DUST, mio_icif_resources.ASH);
        // construction foam
        add(o, mio_icif_resources.CF_DUST, mio_icif_resources.PELLET);
        // scrap
        add(o, mio_icif_normal.SCRAP, mio_icif_normal.SCRAPBOX, mio_icif_normal.SLAG);
    }

    private static void nuclearMaterials(CreativeModeTab.Output o) {
        add(o, mio_icif_resources.RAW_URAN, mio_icif_resources.URAN_ORE_CRUSHED, mio_icif_resources.URAN_ORE_CRUSHED_PURIFIED, mio_icif_resources.URAN,
            mio_icif_resources.URAN_238, mio_icif_resources.URAN_238_SMALL, mio_icif_resources.URAN_235, mio_icif_resources.URAN_235_SMALL, mio_icif_resources.URAN_PELLET,
            mio_icif_normal.RE_ENRICHED_URANIUM, mio_icif_resources.PLUTONIUM, mio_icif_resources.PLUTONIUM_SMALL, mio_icif_resources.MOX, mio_icif_resources.RTG_PELLET,
            mio_icif_resources.THORIUM_DUST, mio_icif_resources.THORIUM_DUST_SMALL, mio_icif_resources.THORIUM_SCRAP);
    }

    private static void advancedMaterials(CreativeModeTab.Output o) {
        // the advanced solar panels' materials
        add(o, mio_icif_resources.SUNNARIUM_SMALL, mio_icif_resources.SUNNARIUM, mio_icif_resources.SUNNARIUM_ALLOY, mio_icif_resources.ENRICHED_SUNNARIUM,
            mio_icif_resources.ENRICHED_SUNNARIUM_ALLOY, mio_icif_resources.URANIUM_INGOT, mio_icif_resources.IRRADIANT_URANIUM_INGOT,
            mio_icif_resources.IRIDIUMIRON_PLATE, mio_icif_resources.IRIDIUMIRON_REINFORCED_PLATE, mio_icif_resources.IRRADIANT_REINFORCED_PLATE);
        // late-game alloys
        add(o, mio_icif_resources.METS_SUPER_IRIDIUM_ALLOY, mio_icif_resources.METS_SUPER_IRIDIUM_COMPRESS_PLATE, mio_icif_resources.METS_NEUTRON_PLATE,
            mio_icif_resources.METS_NANO_LIVING_METAL, mio_icif_resources.METS_PLANT_EXTRACT);
    }

    private static void components(CreativeModeTab.Output o) {
        // circuits
        add(o, mio_icif_normal.CIRCUIT, mio_icif_normal.ADCIRCUIT, mio_icif_normal.METS_SUPER_CIRCUIT, mio_icif_normal.METS_LIVING_CIRCUIT);
        // parts
        add(o, mio_icif_resources.MOTOR, mio_icif_resources.COIL, mio_icif_resources.HEATCONDUCTOR, mio_icif_resources.DRILL_BIT, mio_icif_resources.CHAINSAW_BLADE,
            mio_icif_resources.IRON_CUT_BLADE, mio_icif_resources.ADVIRON_CUTBLADE, mio_icif_resources.DIAMOND_CUT_BLADE, mio_icif_normal.METS_LENS,
            mio_icif_normal.METS_DIAMOND_LENS, mio_icif_normal.METS_FIELD_GENERATOR, mio_icif_resources.CRYSTAL_MEMORY_RAW, mio_icif_resources.CRYSTAL_MEMORY,
            mio_icif_resources.QUANTUM_CORE, mio_icif_resources.MOLECULAR_TRANSFORMER_CORE);
        // shafts, rotor blades and the rotors of the wind and water kinetic generators
        add(o, mio_icif_resources.BRONZE_SHAFT, mio_icif_resources.IRON_SHAFT, mio_icif_resources.ADVIRON_SHAFT, mio_icif_resources.METS_TITANIUM_SHAFT,
            mio_icif_resources.WOOD_ROTOR_BLADE, mio_icif_resources.BRONZE_ROTOR_BLADE, mio_icif_resources.IRON_ROTOR_BLADE, mio_icif_resources.CARBON_ROTORBLADE,
            mio_icif_resources.ADVIRON_ROTOR_BLADE, mio_icif_resources.TITANIUM_IRON_ROTOR_BLADE, mio_icif_resources.SUPER_IRIDIUM_ROTOR_BLADE, mio_icif_items.ROTOR_WOOD,
            mio_icif_items.ROTOR_BRONZE, mio_icif_items.ROTOR_IRON, mio_icif_items.ROTOR_CARBON, mio_icif_items.ROTOR_ADVIRON, mio_icif_items.ROTOR_TITANIUM_IRON,
            mio_icif_items.ROTOR_SUPER_IRIDIUM);
        // steam parts
        add(o, mio_icif_resources.COPPER_BOILER, mio_icif_normal.STEAM_TURBIN, mio_icif_normal.STEAM_TURBINE_BLADE);
        // lathe blanks
        add(o, mio_icif_normal.WOODEN_TURNING_BLANKS, mio_icif_normal.IRON_TURNING_BLANKS);
    }

    /** Batteries and energy crystals, empty then full; the charging ones (they charge your inventory) after them. */
    private static void batteries(CreativeModeTab.Output o) {
        batPair(o, mio_icif_normal.BAT_LEV0.get(), 10_000);
        batPair(o, mio_icif_normal.ADVBAT_LEV0.get(), 100_000);
        batPair(o, mio_icif_normal.LITHIUM_BATTERY.get(), 50_000);
        batPair(o, mio_icif_normal.ADV_LITHIUM_BATTERY.get(), 200_000);
        withFull(o, mio_icif_normal.THORIUM_BATTERY.get());
        crystal(o, mio_icif_normal.CRYSTAL_LEV0, mio_icif_normal.LAPOTRON_CRYSTAL_LEV0);
        withFull(o, mio_icif_normal.SUPER_LAPOTRON_CRYSTAL, mio_icif_normal.CHARGEBAT_LEV0, mio_icif_normal.ADVCHARGEBAT_0, mio_icif_normal.CRYSTAL_CHARGEBAT_LEV0,
            mio_icif_normal.LAMACRYSTAL_CHARGEBAT_LEV0, mio_icif_normal.CHARGING_SUPER_LAPOTRON_CRYSTAL);
    }

    /** What goes into the nuclear reactor's grid, and the fusion reactor's fuel. */
    private static void reactorComponents(CreativeModeTab.Output o) {
        // fuel rods: uranium, MOX, proton (0.1.10.36; octuple 0.1.10.38)
        add(o, mio_icif_normal.FUEL_ROD, mio_icif_reactors.URANIUM_SIMPLE, mio_icif_reactors.URANIUM_DUAL, mio_icif_reactors.URANIUM_QUAD,
            mio_icif_reactors.URANIUM_SIMPLE_DEPLETED, mio_icif_reactors.URANIUM_DUAL_DEPLETED, mio_icif_reactors.URANIUM_QUAD_DEPLETED, mio_icif_reactors.MOX_SIMPLE,
            mio_icif_reactors.MOX_DUAL, mio_icif_reactors.MOX_QUAD, mio_icif_reactors.MOX_SIMPLE_DEPLETED, mio_icif_reactors.MOX_DUAL_DEPLETED,
            mio_icif_reactors.MOX_QUAD_DEPLETED, mio_icif_normal.MOX_QUAD_DEPLETE, mio_icif_reactors.PROTON_SIMPLE, mio_icif_reactors.PROTON_DUAL,
            mio_icif_reactors.PROTON_QUAD, mio_icif_reactors.PROTON_OCTUPLE, mio_icif_reactors.PROTON_SIMPLE_DEPLETED, mio_icif_reactors.PROTON_DUAL_DEPLETED,
            mio_icif_reactors.PROTON_QUAD_DEPLETED, mio_icif_reactors.PROTON_OCTUPLE_DEPLETED, mio_icif_reactors.PROTON_OCTUPLE_CASING, mio_icif_reactors.PROTON_SHARD);
        // neutron sources and breeding
        add(o, mio_icif_reactors.ISOTOPE_ROD, mio_icif_reactors.LITHIUM_CELL);
        o.accept(mio_icif_normal.TRITIUM_CELL.get());   // 0.1.10.36
        add(o, mio_icif_reactors.HEATPACK);
        // cooling
        add(o, mio_icif_reactors.COLLANT_SIMPLE, mio_icif_reactors.COLLANT_TRIPLE, mio_icif_reactors.COOLANT_SIX, mio_icif_reactors.CONDENSATOR,
            mio_icif_reactors.CONDENSATOR_LAP, mio_icif_reactors.VENT, mio_icif_reactors.VENT_CORE, mio_icif_reactors.VENT_SPREAD, mio_icif_reactors.OVERCLOCKED_HEAT_VENT,
            mio_icif_reactors.DIAMOND_VENT, mio_icif_reactors.IRIDIUM_HEAT_VENT, mio_icif_reactors.IRIDIUM_OVERCLOCKED_HEAT_VENT);
        o.accept(mio_icif_reactors.STEAM_VENT.get());   // 0.1.10.36: the steam reactor's vents
        add(o, mio_icif_reactors.STEAM_VENT_CORE, mio_icif_reactors.STEAM_VENT_OVERCLOCKED, mio_icif_reactors.STEAM_VENT_ADVANCED, mio_icif_reactors.HEAT_SWITCH,
            mio_icif_reactors.HEAT_SWITCH_CORE, mio_icif_reactors.HEAT_SWITCH_SPREAD, mio_icif_reactors.DIAMOND_HEAT_SWITCH);
        // plating and reflectors
        add(o, mio_icif_reactors.PLATE, mio_icif_reactors.HEAT_PLATE, mio_icif_reactors.EXPLOSIVE_PLATE, mio_icif_reactors.REFLECTOR, mio_icif_reactors.THICK_REFLECTOR,
            mio_icif_reactors.IRIDIUM_REFLECTOR);
        // records and configuration
        o.accept(mio_icif_reactors.REACTOR_BLACKBOX.get());   // 0.1.10.12
        o.accept(mio_icif_reactors.REACTOR_CONFIG_CARD.get());   // 0.1.11.76
        // fusion fuel
        o.accept(mio_icif_normal.DEUTERIUM_CELL.get());   // 0.1.11.92
        o.accept(mio_icif_normal.FROZEN_NEON_PELLET.get());   // 0.1.11.137
    }

    /** Machine upgrades, the trade box upgrade kit and the terraformer's templates. */
    private static void upgrades(CreativeModeTab.Output o) {
        add(o, mio_icif_upgrades.OVERCLOCKER_UPGRADE, mio_icif_upgrades.ENERGY_STORAGE_UPGRADE, mio_icif_upgrades.TRANSFORMER_UPGRADE, mio_icif_upgrades.EJECTOR_UPGRADE,
            mio_icif_upgrades.PULLING_UPGRADE, mio_icif_upgrades.FLUID_EJECTOR_UPGRADE, mio_icif_upgrades.FLUID_PULLING_UPGRADE);
        o.accept(mio_icif_upgrades.THERMAL_RETENTION_UPGRADE.get());   // 0.1.9.1
        add(o, mio_icif_upgrades.REDSTONE_INVERTER_UPGRADE);
        o.accept(mio_icif_upgrades.WIRELESS_UPGRADE.get());   // 0.1.11.158: the TESU wireless field
        add(o, mio_icif_normal.TRADE_BOX_UPGRADE, mio_icif_env_templates.EVT_EMPTY, mio_icif_env_templates.EVT_CULTIVATION, mio_icif_env_templates.EVT_DESERT,
            mio_icif_env_templates.EVT_IRRIGATION, mio_icif_env_templates.EVT_CHILLING, mio_icif_env_templates.EVT_FLATIFICATION, mio_icif_env_templates.EVT_MUSHROOM);
    }

    private static void farming(CreativeModeTab.Output o) {
        add(o, mio_icif_resources.FERTILIZER, mio_icif_normal.WEEDEX);
        // seeds
        for (String crop : new String[]{"wheat", "carrots", "potato", "cocoa", "coffee", "hops", "melon", "pumpkin", "dandelion", "rose",
                                        "tulip", "cyazint", "ferru", "cyprium", "stagnium", "plumbiscus", "redwheat", "netherWart",
                                        "redMushroom", "brownMushroom", "reed", "stickreed", "aurelia", "shining", "blackthorn",
                                        "venomilia", "eatingplant", "titanium", "uranium"}) seed(o, crop);
        // ore-rich seeds (vanilla farmland)
        add(o, mio_icif_normal.SEED_IRON_RICH, mio_icif_normal.SEED_COPPER_RICH, mio_icif_normal.SEED_TIN_RICH, mio_icif_normal.SEED_TITANIUM_RICH,
            mio_icif_normal.SEED_LEAD_RICH, mio_icif_normal.SEED_URANIUM_RICH);
        // harvests
        add(o, mio_icif_resources.TERRA_WART, mio_icif_resources.MILK_WART, mio_icif_resources.OIL_BERRY, mio_icif_resources.BOBS_BERRY, mio_icif_resources.COFFEE_BEAN,
            mio_icif_resources.COFFEE_DUST, mio_icif_normal.HOPS, mio_icif_normal.BIOCHAFF, mio_icif_resources.FUEL_PLANT_BALL);
    }

    private static void food(CreativeModeTab.Output o) {
        add(o, mio_icif_normal.COFFEE_0, mio_icif_normal.COFFEE_1, mio_icif_normal.COFFEE_2, mio_icif_normal.BEER, mio_icif_normal.RUM, mio_icif_normal.ALE,
            mio_icif_normal.BREW, mio_icif_normal.YOUNGSTER, mio_icif_normal.EMPTY_MUG, mio_icif_normal.RED_MUG, mio_icif_normal.CAN, mio_icif_normal.TIN_EMPTY_CAN,
            mio_icif_normal.TIN_FILLED_CAN);
    }

    /** Buckets, then the universal cell empty and filled, in the same fluid order. */
    private static void fluids(CreativeModeTab.Output o) {
        add(o, mio_icif_fluids.DISTILLEDWATER_BUCKET, mio_icif_fluids.HOTWATER_BUCKET);
        o.accept(mio_icif_fluids.UNSTABLE_HOTWATER_BUCKET.get());   // 0.1.11.94
        add(o, mio_icif_fluids.STEAM_BUCKET, mio_icif_fluids.SUPERHEATEDSTEAM_BUCKET, mio_icif_fluids.COOLANT_BUCKET, mio_icif_fluids.HOTCOOLANT_BUCKET,
            mio_icif_fluids.PAHOEHOELAVA_BUCKET, mio_icif_fluids.BIOMASS_BUCKET, mio_icif_fluids.BIOGAS_BUCKET, mio_icif_fluids.CRUDEOIL_BUCKET,
            mio_icif_fluids.DIESELOIL_BUCKET, mio_icif_fluids.CONSTRUCTIONFOAM_BUCKET, mio_icif_fluids.UUMATTER_BUCKET, mio_icif_cells.CELL_EMPTY);
        cells(o, Fluids.WATER, Fluids.LAVA, mio_icif_fluids.DISTILLEDWATER.get(), mio_icif_fluids.HOTWATER.get(), mio_icif_fluids.UNSTABLE_HOTWATER.get(), mio_icif_fluids.STEAM.get(),
            mio_icif_fluids.SUPERHEATEDSTEAM.get(), mio_icif_fluids.COOLANT.get(), mio_icif_fluids.HOTCOOLANT.get(), mio_icif_fluids.PAHOEHOELAVA.get(), mio_icif_fluids.BIOMASS.get(),
            mio_icif_fluids.BIOGAS.get(), mio_icif_fluids.CONSTRUCTIONFOAM.get(), mio_icif_fluids.UUMATTER.get(), mio_icif_fluids.AIR.get());
    }

    private static void miscItems(CreativeModeTab.Output o) {
        add(o, mio_icif_normal.ENTITY_RUBBER_BOAT, mio_icif_normal.BROKEN_RUBBER_BOAT, mio_icif_normal.ENTITY_COAL_BOAT, mio_icif_normal.ENTITY_ELECTRIC_BOAT,
            mio_icif_normal.COIN, mio_icif_normal.ID_CARD, mio_icif_normal.INTELLIGENCE, mio_icif_normal.MODIFY, mio_icif_normal.STUFF, mio_icif_normal.DRAGONBLOOD);
    }

    // ================================================================== blocks

    private static void grid(CreativeModeTab.Output o) {
        // bare and insulated wires by voltage
        add(o, mio_icif_blocks.WIRE_LV, mio_icif_blocks.WIRE_MV, mio_icif_blocks.WIRE_HV, mio_icif_blocks.WIRE_EV, mio_icif_blocks.WIRE_IV,
            mio_icif_blocks.WIRE_ISOLATION_LV, mio_icif_blocks.WIRE_ISOLATION_MV, mio_icif_blocks.WIRE_ISOLATION_HV, mio_icif_blocks.WIRE_ISOLATION_EV,
            mio_icif_blocks.WIRE_ISOLATION_HV_2, mio_icif_blocks.WIRE_ISOLATION_EV_2, mio_icif_blocks.WIRE_ISOLATION_EV_3, mio_icif_blocks.SUPERCONDUCTING_CABLE);
        // special cables
        add(o, mio_icif_blocks.WIRE_DETECTOR, mio_icif_blocks.WIRE_SPLITTER);
        o.accept(mio_icif_blocks.WIRE_BREAKER.get());   // 0.1.10.22
        add(o, mio_icif_blocks.WIRE_FUSE);
        // 0.1.11.177: the voltage checker is hidden (still registered, so placed ones survive)
        // transformers
        add(o, mio_icif_blocks.TRANSFORMER_LV_MV, mio_icif_blocks.TRANSFORMER_MV_HV, mio_icif_blocks.TRANSFORMER_HV_EV, mio_icif_blocks.TRANSFORMER_EV_SC,
            mio_icif_blocks.TRANSFORMER_IV_LUV, mio_icif_blocks.TRANSFORMER_LUV_ZPMV, mio_icif_blocks.SUBSTATION);
        // wireless power, the grid-tie interface (Energy Converter id; a legacy block from 0.1.10.39 to 0.1.11.0) and the terminal
        add(o, mio_icif_blocks.WIRELESS_POWER_TRANSMISSION_NODE, mio_icif_blocks.ENERGY_CONVERTER, mio_icif_blocks.ENERGY_TERMINAL);
    }

    /** Each storage block as crafted, then full; the chargers beside them. */
    private static void energyStorage(CreativeModeTab.Output o) {
        storageBlock(o, mio_icif_blocks.BAT_BOX.get(), 40_000L, "mio_icif:batbox");
        storageBlock(o, mio_icif_blocks.BATBOX_CHARGER.get(), 40_000L, "mio_icif:batbox_charger");
        storageBlock(o, mio_icif_blocks.CESU.get(), 300_000L, "mio_icif:cesu");
        storageBlock(o, mio_icif_blocks.CESU_CHARGER.get(), 300_000L, "mio_icif:cesu_charger");
        storageBlock(o, mio_icif_blocks.MFE.get(), 4_000_000L, "mio_icif:mfe");
        storageBlock(o, mio_icif_blocks.MFE_CHARGER.get(), 4_000_000L, "mio_icif:mfe_charger");
        storageBlock(o, mio_icif_blocks.MFSU.get(), 40_000_000L, "mio_icif:mfsu");
        storageBlock(o, mio_icif_blocks.MFSU_CHARGER.get(), 40_000_000L, "mio_icif:mfsu_charger");
        storageBlock(o, mio_icif_blocks.LESU.get(), 1_000_000L, "mio_icif:lesu");
        storageBlock(o, mio_icif_blocks.LESU_CHARGER.get(), 1_000_000L, "mio_icif:lesu_charger");
        storageBlock(o, mio_icif_blocks.EESU.get(), 400_000_000L, "mio_icif:eesu");
        storageBlock(o, mio_icif_blocks.EESU_CHARGER.get(), 400_000_000L, "mio_icif:eesu_charger");
        storageBlock(o, mio_icif_blocks.FLYWHEEL.get(), StorageTier.FLYWHEEL.capacity, "mio_icif:flywheel");
        storageBlock(o, mio_icif_blocks.SMES.get(), StorageTier.SMES.capacity, "mio_icif:smes");
        // GESU
        storageBlock(o, mio_icif_blocks.GESU_CORE.get(), 2_147_483_647L, "mio_icif:gesu_core");
        add(o, mio_icif_blocks.GESU_INPUT_IV, mio_icif_blocks.GESU_OUTPUT_IV, mio_icif_blocks.GESU_OUTPUT_LUV);
        o.accept(mio_icif_blocks.GESU_INDUCTION_PORT.get());   // 0.1.11.206
        // TESU (0.1.11.157; 227,000,000,000 EU since 0.1.11.158) and its wireless field (the connector is with the tools)
        storageBlock(o, mio_icif_blocks.TESU_CONTROLLER.get(), 227_000_000_000L, "mio_icif:tesu_controller");
        add(o, mio_icif_blocks.TESU_INPUT, mio_icif_blocks.TESU_OUTPUT, mio_icif_blocks.TESU_CASING, mio_icif_blocks.TESU_CELL, mio_icif_blocks.TESU_WIRELESS_PORT);
        o.accept(mio_icif_blocks.TESU_INDUCTION_PORT.get());   // 0.1.11.206
        add(o, mio_icif_blocks.TESU_RELAY);
    }

    /** EU generators, then kinetic, heat and steam. */
    private static void generators(CreativeModeTab.Output o) {
        add(o, mio_icif_blocks.THERMAL_GENERATOR, mio_icif_blocks.GEO_GENERATOR, mio_icif_blocks.WATER_GENERATOR, mio_icif_blocks.WIND_GENERATOR);
        // solar panels
        add(o, mio_icif_blocks.SOLAR_GENERATOR, mio_icif_blocks.ADVANCED_SOLAR_PANEL, mio_icif_blocks.HYBRID_SOLAR_PANEL, mio_icif_blocks.ULTIMATE_HYBRID_SOLAR_PANEL,
            mio_icif_blocks.QUANTUM_SOLAR_PANEL, mio_icif_blocks.METS_ADVANCED_SOLAR_GENERATOR, mio_icif_blocks.PHOTON_RESONANCE_SOLAR_GENERATOR,
            mio_icif_blocks.ULTIMATE_PHOTON_RESONANCE_SOLAR_GENERATOR);
        // fuel generators
        add(o, mio_icif_blocks.SEMIFLUID_GENERATOR, mio_icif_blocks.ADVANCED_SEMIFLUID_GENERATOR, mio_icif_blocks.DIESEL_GENERATOR, mio_icif_blocks.RT_GENERATOR,
            mio_icif_blocks.DROP_GENERATOR, mio_icif_blocks.ADVANCED_DROP_GENERATOR, mio_icif_blocks.EXPERIENCE_GENERATOR, mio_icif_blocks.ADVANCED_EXPERIENCE_GENERATOR);
        // geomagnetic
        add(o, mio_icif_blocks.GEOMAGNETIC_GENERATOR, mio_icif_blocks.GEOMAGNETIC_ANTENNA, mio_icif_blocks.GEOMAGNETIC_PEDESTAL);
        // 0.1.10.36: the Infinite Generator is hidden (still registered, so placed ones survive), and so is the quantum generator
        add(o, mio_icif_blocks.CREATIVE_GENERATOR);
        // kinetic
        add(o, mio_icif_blocks.MANUAL_KINETIC_GENERATOR, mio_icif_blocks.STIRLING_KINETIC_GENERATOR, mio_icif_blocks.WIND_KINETIC_GENERATOR,
            mio_icif_blocks.WATER_KINETIC_GENERATOR, mio_icif_blocks.KINETIC_GENERATOR_ELC, mio_icif_blocks.KINETIC_GENERATOR, mio_icif_blocks.TURBO_KINETIC_GENERATOR,
            mio_icif_blocks.TWIN_TURBO_KINETIC_GENERATOR);
        // heat
        add(o, mio_icif_blocks.SOLID_HEAT_GENERATOR, mio_icif_blocks.FLUID_HEAT_GENERATOR, mio_icif_blocks.RT_HEAT_GENERATOR, mio_icif_blocks.HEAT_GENERATOR_ELC,
            mio_icif_blocks.HEAT_SOURCE_FLUID, mio_icif_blocks.STIRLING_GENERATOR, mio_icif_blocks.ADVANCED_STIRLING_GENERATOR);
        // steam, the steam tunnel (0.1.10.39) and its rotors (0.1.10.41)
        add(o, mio_icif_blocks.STEAM_GENERATOR, mio_icif_blocks.STEAM_KINETIC_GENERATOR, mio_icif_blocks.SOLAR_DISTILLER, mio_icif_blocks.STEAM_REPRESSURIZER);
        o.accept(mio_icif_blocks.STEAM_TURBINE.get());   // 0.1.10.36
        add(o, mio_icif_blocks.STEAM_TUNNEL, mio_icif_blocks.STEAM_TUNNEL_CASING, mio_icif_blocks.STEAM_TUNNEL_FLUID_PORT, mio_icif_blocks.STEAM_TUNNEL_POWER_PORT,
            mio_icif_blocks.STEAM_TURBINE_ROTOR_BRONZE, mio_icif_blocks.STEAM_TURBINE_ROTOR_IRON, mio_icif_blocks.STEAM_TURBINE_ROTOR_ADVIRON,
            mio_icif_blocks.STEAM_TURBINE_ROTOR_TITANIUM, mio_icif_blocks.STEAM_TURBINE_ROTOR_IRIDIUM, mio_icif_blocks.STEAM_TURBINE_ROTOR_NETHERITE);
    }

    /** The nuclear reactors' blocks and the fusion reactor's. */
    private static void reactors(CreativeModeTab.Output o) {
        add(o, mio_icif_blocks.NUCLEAR_REACTOR_GENERATOR, mio_icif_blocks.REACTOR_CHAMBER);
        o.accept(mio_icif_blocks.STEAM_REACTOR.get());   // 0.1.10.36
        add(o, mio_icif_blocks.STEAM_REACTOR_CHAMBER, mio_icif_blocks.REACTOR_VESSEL, mio_icif_blocks.REACTOR_ACCESS_HATCH, mio_icif_blocks.REACTOR_FLUID_PORT,
            mio_icif_blocks.REACTOR_REDSTONE_PORT, mio_icif_blocks.REDSTONE_REACTOR_COOLANT_INJECTOR, mio_icif_blocks.LAPIS_REACTOR_COOLANT_INJECTOR);
        o.accept(mio_icif_blocks.FUSION_CONTROLLER.get());   // 0.1.11.89
        add(o, mio_icif_blocks.FUSION_CENTRAL_SOLENOID, mio_icif_blocks.FUSION_TOROIDAL_COIL, mio_icif_blocks.FUSION_POLOIDAL_COIL, mio_icif_blocks.FUSION_VACUUM_VESSEL,
            mio_icif_blocks.FUSION_BLANKET);
        o.accept(mio_icif_blocks.FUSION_VIEWPORT.get());   // 0.1.11.139
        add(o, mio_icif_blocks.FUSION_DIVERTOR, mio_icif_blocks.FUSION_CRYOSTAT, mio_icif_blocks.FUSION_NBI_PORT, mio_icif_blocks.FUSION_ECRH_PORT,
            mio_icif_blocks.FUSION_FUEL_PORT, mio_icif_blocks.FUSION_EXHAUST_PORT, mio_icif_blocks.FUSION_CRYO_PORT, mio_icif_blocks.FUSION_POWER_PORT,
            mio_icif_blocks.FUSION_MITIGATION_PORT);
    }

    private static void machines(CreativeModeTab.Output o) {
        // basic processing
        add(o, mio_icif_blocks.FURNACE_ELC, mio_icif_blocks.INDUCTION_ELC, mio_icif_blocks.POWDER_ELC, mio_icif_blocks.POWDER_ADVANCED_ELC, mio_icif_blocks.COMPRESSOR_ELC,
            mio_icif_blocks.COMPRESSOR_ADVANCED_ELC, mio_icif_blocks.EXTRACTOR_ELC, mio_icif_blocks.WASHER_ELC, mio_icif_blocks.METAL_FORMER,
            mio_icif_blocks.METAL_FORMER_ADVANCED, mio_icif_blocks.BLOCK_CUTTER, mio_icif_blocks.LATHE, mio_icif_blocks.CANNER_ELC, mio_icif_blocks.RECYCLER_ELC,
            mio_icif_blocks.BLAST_FURNACE, mio_icif_blocks.BLAST_FURNACE_ELC, mio_icif_blocks.BLAST_FURNACE_ADVANCED);
        // chemistry and fluids
        add(o, mio_icif_blocks.CENTRIFUGE_ELC, mio_icif_blocks.ELECTROLYZER, mio_icif_blocks.MAGNETIZER, mio_icif_blocks.PUMP_ELC, mio_icif_blocks.CONDENSER,
            mio_icif_blocks.FERMENTER_ELC, mio_icif_blocks.OIL_REFINERY_ELC);
        // UU-matter
        add(o, mio_icif_blocks.MATTER_ELC, mio_icif_blocks.LARGE_FABRICATOR_CORE, mio_icif_blocks.LARGE_FABRICATOR_INPUT_IV, mio_icif_blocks.LARGE_FABRICATOR_TANK,
            mio_icif_blocks.LARGE_FABRICATOR_SCRAP, mio_icif_blocks.SCANNER_ELC, mio_icif_blocks.REPLICATOR_ELC, mio_icif_blocks.NEUTRON_POLYMERIZER,
            mio_icif_blocks.MOLECULAR_TRANSFORMER);
        // special machines
        add(o, mio_icif_blocks.TELEPORTER_ELC, mio_icif_blocks.TERRA_ELC, mio_icif_blocks.INDUSTRIAL_WORKBENCH, mio_icif_blocks.BATCH_CRAFTER,
            BuilderRegistry.BUILDER_ITEM, mio_icif_blocks.CHUNK_LOADER);
        // agriculture
        add(o, mio_icif_blocks.RESIN_COLLECTOR, mio_icif_blocks.CROP_STICK, mio_icif_blocks.CROP_STICK_UPGRADED, mio_icif_blocks.HARVEST_ELC, mio_icif_blocks.MATRON_ELC);
        // oil and mining
        add(o, mio_icif_blocks.OIL_RIG_CORE, mio_icif_blocks.OIL_RIG_BASE, mio_icif_blocks.OIL_RIG_INPUT, mio_icif_blocks.OIL_RIG_OUTPUT, mio_icif_blocks.OIL_RIG_PANEL,
            mio_icif_blocks.DIMENSION_OIL_RIG_CORE, mio_icif_blocks.MINER_ELC, mio_icif_blocks.ADVANCED_MINER_ELC, mio_icif_blocks.BLOCK_MINING_PIPE,
            mio_icif_blocks.BLOCK_MINING_TIP);
        // defence
        add(o, mio_icif_blocks.TESLA, mio_icif_blocks.LASER_DEFENSE_TOWER, mio_icif_blocks.SKY_PATROL_LASER_TOWER);
        // the armory
        add(o, ArmoryRegistry.ARMORY_ITEM, ArmoryRegistry.SHOWCASE_ITEM);
        o.accept(ArmoryRegistry.HANGAR_ITEM.get());          // 0.1.11.293
        add(o, ArmoryRegistry.HANGAR_DECK_ITEM, ArmoryRegistry.HANGAR_POST_ITEM, ArmoryRegistry.HANGAR_BAY_ITEM, BuilderRegistry.MATERIAL_INTERFACE_ITEM);
        o.accept(BuilderRegistry.INFINITE_MATERIAL_INTERFACE_ITEM.get());   // 0.1.11.187
        // trade and futures
        add(o, mio_icif_blocks.TRADE_TERMINAL);
        o.accept(mio_icif_blocks.TRADE_BOX.get());   // 0.1.10.42
        add(o, mio_icif_blocks.TRADE_BOX_ADVANCED, mio_icif_blocks.FUTURE_ELC);
    }

    /** Item and fluid transport. */
    private static void logistics(CreativeModeTab.Output o) {
        add(o, mio_icif_blocks.ITEM_BUFFER_ELC, mio_icif_blocks.SORTER_ELC, mio_icif_blocks.ITEM_DISTRIBUTOR_ELC, LogisticsRegistry.EJECTOR_ITEM,
            mio_icif_blocks.PIPE_ITEM_INPUT, mio_icif_blocks.PIPE_ITEM_TRANSPORT);
        // fluids (the legacy water pipe stays registered and craftable for existing worlds)
        add(o, mio_icif_blocks.FLUID_DISTRIBUTOR_ELC, mio_icif_blocks.WEIGHTED_FLUID_DISTRIBUTOR_ELC, mio_icif_blocks.FLUID_REGULATOR_ELC);
        mio_icif_blocks.FLUID_PIPE_ITEMS.forEach(pipe -> o.accept(pipe.get()));
        add(o, mio_icif_blocks.PIPE_WATER_EXTRACT);
    }

    /** Every building block in one run: machine hulls, the iron fence, then all the build/ blocks. */
    private static void building(CreativeModeTab.Output o) {
        add(o, mio_icif_blocks.MACHINE_HULL_BASIC, mio_icif_blocks.MACHINE_HULL_ADVANCED, mio_icif_blocks.BLOCK_FENCE_IRON);
        BastionRegistry.offered().forEach(item -> o.accept(item.get()));   // 0.1.11.488
        // scaffolds
        add(o, mio_icif_blocks.SCAFFOLD_WOOD, mio_icif_blocks.SCAFFOLD_IRON, mio_icif_blocks.SCAFFOLD_STEEL, mio_icif_blocks.SCAFFOLD_CARBON,
            mio_icif_blocks.TITANIUM_DRILL_FRAME);
        // storage boxes and tanks, by material
        add(o, mio_icif_blocks.STORAGE_BOX_WOOD, mio_icif_blocks.STORAGE_BOX_BRONZE, mio_icif_blocks.STORAGE_BOX_IRON, mio_icif_blocks.STORAGE_BOX_ADVIRON,
            mio_icif_blocks.STORAGE_BOX_TITANIUM, mio_icif_blocks.STORAGE_BOX_IRIDIUM, mio_icif_blocks.BRONZE_TANK, mio_icif_blocks.IRON_TANK,
            mio_icif_blocks.ADVIRON_TANK, mio_icif_blocks.TITANIUM_TANK, mio_icif_blocks.IRIDIUM_TANK);
        // glass, door, construction foam
        add(o, mio_icif_blocks.BLOCK_ALLOY_GLASS, mio_icif_blocks.BLOCK_IRRADIANT_GLASS_PANE, mio_icif_blocks.BLOCK_ALLOY_DOOR, mio_icif_blocks.CONSTRUCTION_FOAM,
            mio_icif_blocks.CONSTRUCTION_WALL);
        // rubber wood
        add(o, mio_icif_blocks.RUBBER_PLANKS, mio_icif_blocks.RUBBER_STAIRS, mio_icif_blocks.RUBBER_SLAB, mio_icif_blocks.RUBBER_FENCE, mio_icif_blocks.RUBBER_FENCE_GATE,
            mio_icif_blocks.RUBBER_DOOR, mio_icif_blocks.RUBBER_TRAPDOOR, mio_icif_blocks.RUBBER_PRESSURE_PLATE, mio_icif_blocks.RUBBER_BUTTON,
            mio_icif_blocks.RUBBER_SIGN, mio_icif_blocks.RUBBER_HANGING_SIGN);
    }

    // ------------------------------------------------------------------ suits (last)

    /**
     * Suit plugins: quantum-only units and the bay expander, units both suits take, nano-only units
     * and the lattice densifier, each unit's Mk.II right after its Mk.I; the frame cores last.
     * (The standalone modification station was retired into the Armory's integrated modification bay.)
     */
    private static void suit(CreativeModeTab.Output o) {
        for (int group = 0; group < 3; group++) {
            for (SuitModuleType type : SuitModuleType.VALUES) {
                boolean nano = type.allows(SuitClass.NANO), quantum = type.allows(SuitClass.QUANTUM);
                int of = type.nanoOnly() ? 2 : nano && quantum ? 1 : 0;
                if (of != group) continue;
                o.accept(SuitRegistry.unitItem(type));
                if (type.hasMk2()) o.accept(SuitRegistry.unitItem(type, 2));
            }
            if (group == 0) {
                add(o, SuitRegistry.BAY_EXPANDER, SuitRegistry.LIVING_NANO_LINING);
            }
            if (group == 2) o.accept(SuitRegistry.LATTICE_DENSIFIER.get());
        }
        for (var core : SuitRegistry.cores()) o.accept(core.get());
    }

    /**
     * 创建包含能量数据的BlockEntityTag NBT 标签
     * 用于给储电方块物品添加满电状态
     * @param energy 能量值（EU）
     * @param blockEntityId BlockEntity 的注册ID（如 "mio_icif:batbox"）
     * @return 包含能量数据的CompoundTag
     */
    private static CompoundTag createEnergyTag(long energy, String blockEntityId) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", blockEntityId);
        tag.putLong("energy", energy);
        return tag;
    }

    public static void register(IEventBus eventBus) {
        TABS.register(eventBus);
    }
}
