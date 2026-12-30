// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.api.energy.storage.EUApi;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.network.IContainerFactory;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import com.miophas.singularity_iteration.common.armory.WingmanCommandState;
import com.miophas.singularity_iteration.common.block.MachineBlockItem;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCoreItem;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.core.LegacyConversionRecipe;
import com.miophas.singularity_iteration.common.suit.nano.EmpStunEffect;
import com.miophas.singularity_iteration.common.suit.nano.LatticeDensifierItem;
import com.miophas.singularity_iteration.common.suit.nano.NanoCoreState;
import com.miophas.singularity_iteration.common.suit.quantum.LivingNanoLiningItem;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumBayItem;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumCoreState;
import com.miophas.singularity_iteration.common.suit.rule.UnitLineage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Registrations of the quantum suit upgrade system; {@link #register} runs in the mod constructor. */
@SuppressWarnings("null")
public final class SuitRegistry {
    private SuitRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Singularity_Iteration.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Singularity_Iteration.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, Singularity_Iteration.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(BuiltInRegistries.MENU, Singularity_Iteration.MOD_ID);

    public static final DeferredBlock<QuantumModStationBlock> STATION = BLOCKS.register("producer/block_quantum_modification_station",
        () -> new QuantumModStationBlock(Block.Properties.of().mapColor(MapColor.METAL).strength(4.0F, 30.0F)
            .sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 6)));
    public static final DeferredItem<BlockItem> STATION_ITEM = ITEMS.register("producer/block_quantum_modification_station",
        () -> new MachineBlockItem(STATION.get(), new Item.Properties().rarity(Rarity.EPIC)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<QuantumModStationBlockEntity>> STATION_ENTITY =
        BLOCK_ENTITIES.register("quantum_modification_station",
            () -> BlockEntityType.Builder.of(QuantumModStationBlockEntity::new, STATION.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<QuantumModStationMenu>> STATION_MENU = MENUS.register("quantum_modification_station_menu",
        () -> new MenuType<>((IContainerFactory<QuantumModStationMenu>) QuantumModStationMenu::new, FeatureFlags.VANILLA_SET));

    /** The unit items by the id of their unit ("module/item_module_<id>", Mk.II with "_mk2"), in the order of the table. */
    private static final Map<String, DeferredItem<SuitModuleItem>> UNITS = new LinkedHashMap<>(), UNITS_MK2 = new LinkedHashMap<>();
    /** 0.1.11.447: the items of units that went into others. They keep their ids, install as the new unit and can be crafted into its item. */
    private static final Map<String, DeferredItem<SuitModuleItem>> OLD_UNITS = new LinkedHashMap<>(), OLD_UNITS_MK2 = new LinkedHashMap<>();
    /** The old units without a Mk.II item. */
    private static final Set<String> OLD_WITHOUT_MK2 = Set.of("blast_warning");
    static {
        for (SuitModuleType type : SuitModuleType.VALUES) {
            UNITS.put(type.id(), unitItem(type, type.id(), 1));
            if (type.hasMk2()) UNITS_MK2.put(type.id(), unitItem(type, type.id(), 2));
        }
        UnitLineage.table().forEach((old, now) -> {
            SuitModuleType type = SuitModuleType.byId(now);
            OLD_UNITS.put(old, unitItem(type, old, 1));
            if (!OLD_WITHOUT_MK2.contains(old)) OLD_UNITS_MK2.put(old, unitItem(type, old, 2));
        });
    }

    private static DeferredItem<SuitModuleItem> unitItem(SuitModuleType type, String id, int tier) {
        return ITEMS.register("module/item_module_" + id + (tier >= 2 ? "_mk2" : ""), () -> new SuitModuleItem(type, id, tier, new Item.Properties()));
    }

    public static SuitModuleItem unitItem(SuitModuleType type) { return unitItem(type, 1); }

    /** The item of {@code type} at {@code tier} (Mk.I when the unit has no Mk.II). */
    public static SuitModuleItem unitItem(SuitModuleType type, int tier) { return itemOf(type.id(), tier); }

    /** The item of a stored unit id, old ones included. */
    public static SuitModuleItem itemOf(String id, int tier) {
        DeferredItem<SuitModuleItem> item = tier >= 2 ? UNITS_MK2.getOrDefault(id, OLD_UNITS_MK2.get(id)) : null;
        return (item != null ? item : UNITS.getOrDefault(id, OLD_UNITS.get(id))).get();
    }

    /** Every unit item: Mk.I in table order, then Mk.II. */
    public static Iterable<DeferredItem<SuitModuleItem>> units() {
        List<DeferredItem<SuitModuleItem>> all = new ArrayList<>(UNITS.values());
        all.addAll(UNITS_MK2.values());
        return all;
    }

    /** The items of units that went into others (not in the creative tab). */
    public static Iterable<DeferredItem<SuitModuleItem>> oldUnits() {
        List<DeferredItem<SuitModuleItem>> all = new ArrayList<>(OLD_UNITS.values());
        all.addAll(OLD_UNITS_MK2.values());
        return all;
    }

    // ---------------------------------------------------------------- nano suit (0.1.8.5)

    /** Lattice densifier: +2 LP for a nano piece in the station. */
    public static final DeferredItem<LatticeDensifierItem> LATTICE_DENSIFIER =
        ITEMS.register("module/item_nano_lattice_densifier",
            () -> new LatticeDensifierItem(new Item.Properties()));

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Singularity_Iteration.MOD_ID);

    /** Player attachment: nano core (reserve, heat, burst keys); saved and copied on death. */
    public static final Supplier<AttachmentType<NanoCoreState>> NANO_CORE =
        ATTACHMENTS.register("nano_core", () -> AttachmentType
            .builder(NanoCoreState::new)
            .serialize(NanoCoreState.CODEC).copyOnDeath().build());

    /** 0.1.10.0 player attachment: quantum core (coherence); saved and copied on death. */
    public static final Supplier<AttachmentType<QuantumCoreState>> QUANTUM_CORE =
        ATTACHMENTS.register("quantum_core", () -> AttachmentType
            .builder(QuantumCoreState::new)
            .serialize(QuantumCoreState.CODEC).copyOnDeath().build());

    /** 0.1.11.447 player attachment: scheme, focus, keys of each scheme and reflexes; saved and copied on death. */
    public static final Supplier<AttachmentType<SuitProfile>> SUIT_PROFILE =
        ATTACHMENTS.register("suit_profile", () -> AttachmentType
            .builder(SuitProfile::new)
            .serialize(SuitProfile.CODEC).copyOnDeath().build());

    /** 0.1.10.2 player attachment: quantum command settings (data link, automatic finisher); saved and copied on death. */
    public static final Supplier<AttachmentType<WingmanCommandState>> WINGMAN_COMMAND =
        ATTACHMENTS.register("wingman_command", () -> AttachmentType
            .builder(WingmanCommandState::new)
            .serialize(WingmanCommandState.CODEC).copyOnDeath().build());

    /** 0.1.10.0: quantum bay expander: +1 unit slot for a quantum piece in the station. */
    public static final DeferredItem<QuantumBayItem> BAY_EXPANDER =
        ITEMS.register("module/item_quantum_bay_expander",
            () -> new QuantumBayItem(new Item.Properties()));

    /** Living nano lining: awakens a quantum piece's internal nano undersuit layer in the station. */
    public static final DeferredItem<LivingNanoLiningItem> LIVING_NANO_LINING =
        ITEMS.register("module/item_living_nano_lining",
            () -> new LivingNanoLiningItem(new Item.Properties()));

    public static final DeferredRegister<MobEffect> EFFECTS =
        DeferredRegister.create(BuiltInRegistries.MOB_EFFECT, Singularity_Iteration.MOD_ID);

    /** EMP stun: no target, no walking, creeper fuse falls back. */
    public static final DeferredHolder<MobEffect, EmpStunEffect> EMP_STUN =
        EFFECTS.register("emp_stun", EmpStunEffect::new);

    // ---------------------------------------------------------------- frame cores (0.1.9.0)

    private static final Map<FrameCore, DeferredItem<FrameCoreItem>> CORES = new EnumMap<>(FrameCore.class);
    static {
        for (FrameCore core : FrameCore.values()) {
            CORES.put(core, ITEMS.register(core.itemPath(), () -> new FrameCoreItem(core, new Item.Properties())));
        }
    }

    public static FrameCoreItem coreItem(FrameCore core) {
        return CORES.get(core).get();
    }

    public static Iterable<DeferredItem<FrameCoreItem>> cores() {
        return CORES.values();
    }

    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
        DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, Singularity_Iteration.MOD_ID);
    /** One legacy shell in the crafting grid becomes its conversion. */
    public static final DeferredHolder<RecipeSerializer<?>,
        RecipeSerializer<LegacyConversionRecipe>> LEGACY_CONVERSION =
        SERIALIZERS.register("legacy_armor_conversion",
            () -> new SimpleCraftingRecipeSerializer<>(LegacyConversionRecipe::new));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        ATTACHMENTS.register(modBus);
        EFFECTS.register(modBus);
        SERIALIZERS.register(modBus);
        FrameCores.bootstrap();
        modBus.addListener(SuitRegistry::capabilities);
        SuitModules.bootstrap();
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(EUApi.SIDED, STATION_ENTITY.get(), (entity, side) ->
            entity instanceof AbstractEnergyBlockEntity energy ? energy.getEnergyStorageCapability(side) : null);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, STATION_ENTITY.get(), (entity, side) ->
            entity.getItemHandlerCapability(side));
    }
}
