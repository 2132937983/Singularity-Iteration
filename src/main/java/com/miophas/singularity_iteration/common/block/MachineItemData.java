package com.miophas.singularity_iteration.common.block;

import com.miophas.singularity_iteration.core.platform.neoforge.LegacyNbt;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_Semifluid_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_semifluid_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_diesel_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_geomagnetic_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_rt_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_solar_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_water_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_wind_generator;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_rt_heat_generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Stirling_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Water_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Wind_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.mio_icif_Thermal_Generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_batch_crafter;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_furnace_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_harvest_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_matron_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pump_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_recycler_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_terra_elc;
import com.miophas.singularity_iteration.common.builder.BlueprintBuilderBlockEntity;
import com.miophas.singularity_iteration.common.energy.StirlingPhysics;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * What a machine keeps when it is picked up with a wrench: its full block-entity data (energy,
 * upgrades and inventory, modes, filters / ghost items, redstone mode, upgrade directions, step
 * mode ...) copied into {@link DataComponents#BLOCK_ENTITY_DATA}. Vanilla's {@code BlockItem}
 * loads it back into the new block entity on placement.
 *
 * <p>World-bound runtime state is stripped first (a miner's dig position and layer, multiblock
 * links, chunk-loader tickets, timers, in-flight transfers, the remote-off switch of a terminal
 * the machine may no longer be wired to), so a machine placed elsewhere starts clean. A tag that
 * would grow past {@link #MAX_BYTES} keeps settings only and lets the inventory spill as before.
 */
public final class MachineItemData {
    private MachineItemData() {}

    /** Safe ceiling for an item component (client packets cap item NBT at 2 MiB). */
    public static final int MAX_BYTES = 256 * 1024;

    // History, readings and cursors that are recalculated or started afresh when placed elsewhere.
    private static final Map<Class<? extends BlockEntity>, Set<String>> ITEM_BOOKKEEPING = Map.ofEntries(
        Map.entry(mio_icif_Thermal_Generator.class, Set.of("ChartHeat", "ChartOutput", "ChartIndex")),
        Map.entry(mio_icif_geomagnetic_generator.class, Set.of("CurrentTick", "LastSourceValue", "ShouldMachineWork", "BurnTime", "BurnDuration")),
        Map.entry(mio_icif_solar_generator.class, Set.of("IsGenerating", "SolarDay", "SolarRecordG", "SolarRecordOut", "SolarToday")),
        Map.entry(mio_icif_wind_generator.class, Set.of("IsGenerating", "WindStrength", "TicksUntilUpdate", "CurrentEnergyOutput", "ObstacleCount", "EffectiveHeight")),
        Map.entry(mio_icif_water_generator.class, Set.of("IsGenerating", "CurrentEnergyOutput", "HasWaterInFront")),
        Map.entry(mio_icif_Wind_Kinetic_Generator.class, Set.of("IsGenerating", "WindStrength", "LastObstruction", "TicksUntilUpdate", "CurrentKineticOutput", "CurrentMCU")),
        Map.entry(mio_icif_Water_Kinetic_Generator.class, Set.of("IsGenerating", "TicksUntilUpdate", "CurrentKineticOutput", "IsInValidBiome", "IsInNaturalWater", "BiomeType")),
        Map.entry(mio_icif_rt_generator.class, Set.of("CachedPelletCount", "CurrentGenerationRate")),
        Map.entry(mio_icif_rt_heat_generator.class, Set.of("CachedPelletCount", "CurrentHeatRate")),
        Map.entry(mio_icif_harvest_elc.class, Set.of("CropScanIndex")),
        Map.entry(mio_icif_matron_elc.class, Set.of("CropScanIndex")),
        Map.entry(mio_icif_steam_generator.class, Set.of("isWorking")),
        Map.entry(mio_icif_terra_elc.class, Set.of("failed_attempts")),
        Map.entry(BlueprintBuilderBlockEntity.class, Set.of("BuilderOwner", "BuilderOwnerName")));

    /** Runtime keys of every SI machine. */
    private static final Set<String> ALWAYS_STRIP = Set.of(
        "scex_fe_uncertain_output", "is_power_source", "power_output", "cable_tier", "remote_disabled",
        "progress", "is_working", "scex_work_cycle", "scex_item_output_pending", "scex_item_input_pending",
        "scex_fluid_output_pending", "scex_fluid_input_pending", "scex_machine_action_owner",
        // engine-side transfer ledgers of pipes / generators
        "scex_pipe_source", "scex_pipe_phase", "scex_pipe_transfer_id", "scex_pipe_uncertain",
        "scex_extract_transfer", "scex_output_transfer");

    /** Per block-entity type: position- or time-bound state (checked with instanceof, most specific first). */
    private static final Map<String, Set<String>> TYPE_STRIP = new LinkedHashMap<>();
    static {
        TYPE_STRIP.put("com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_advanced_miner_elc", Set.of(
            "tipPos", "oresInCurrentLayer", "currentDepth", "currentOreIndex", "workTicker",
            "scex_mining_payment", "scex_pending_mining_drops",
            "scex_skipped", "scex_skipped_more", "scex_unloaded_chunks", "scex_pass_chunks",
            "scex_layer_left", "scex_pass_top", "scex_scan_y", "scex_pass_radius", "scex_ores_found", "scex_map"));
        TYPE_STRIP.put("com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_miner_elc", Set.of(
            "TipPosX", "TipPosY", "TipPosZ", "OreCount", "CurrentDepth", "CurrentOreIndex", "IsPaused",
            "scex_layer_ready", "scex_mining_route", "scex_pipe_advance", "scex_mining_cost",
            "scex_mining_payment", "scex_pending_mining_drops",
            "scex_layer_skipped", "scex_layer_unloaded", "scex_skipped_layers", "scex_unloaded_layers", "scex_revisit_y",
            "scex_wider_layers", "scex_layer_radius", "scex_owed_steps"));
        // 0.1.10.11: the next placer becomes the owner; an admin lock stays with the loader
        TYPE_STRIP.put("com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_chunk_loader", Set.of("loadedChunks", "active", "NoEnergySince", "GraceSpent",
            "Owner", "OwnerName", "OwnerSeen", "Parked"));
        TYPE_STRIP.put("com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyPart", Set.of(
            "coreX", "coreY", "coreZ", "structureCompleted", "structureComplete"));
        TYPE_STRIP.put("com.miophas.singularity_iteration.common.armory.mio_icif_armory", Set.of("ArmoryBusyUntil"));
        TYPE_STRIP.put("com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_tesla", Set.of("LastAttacked", "WorkTimer"));
        TYPE_STRIP.put("com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_teleporter_elc", Set.of("cooldown", "isActive"));
        TYPE_STRIP.put("com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_terra_elc", Set.of("tick_counter", "last_x", "last_z"));
        TYPE_STRIP.put("com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_molecular_transformer", Set.of("currentRecipeEU", "consumedEU"));
        TYPE_STRIP.put("com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_laser_tower", Set.of("TowerCooldown"));
        TYPE_STRIP.put("com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity", Set.of("active", "redstone_signal"));
    }

    private static boolean isA(BlockEntity be, String className) {
        for (Class<?> c = be.getClass(); c != null; c = c.getSuperclass()) if (c.getName().equals(className)) return true;
        return false;
    }

    /**
     * Item data for {@code be}. With {@code withInventory=false} item slots are removed (they were
     * or will be spilled). Returns null when the block entity has nothing to keep.
     */
    @Nullable
    public static CompoundTag capture(BlockEntity be, HolderLookup.Provider registries, boolean withInventory) {
        var type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
        if (type == null) return null;
        CompoundTag tag = be.saveCustomOnly(registries);
        if (!withInventory) {
            // rci_reserve: the coolant reserve of a reactor coolant injector saved before 0.1.10.14
            for (String k : new String[]{"inventory", "Inventory", "Items", "items", "rci_reserve"}) tag.remove(k);
        }
        // energy stays under "energy" for tooltips and for the legacy placement path
        if (be instanceof AbstractEnergyBlockEntity energy) tag.putLong("energy", energy.getEnergyStorage().getAmount());
        if (be instanceof mio_icif_steam_generator boiler) tag.putFloat("systemHeat", boiler.getSystemHeatForPickup());
        tag.putString("id", type.toString());
        stripRuntime(tag, be);
        stripItemBookkeeping(tag, be);
        if (hasStoredEnergy(tag)) return tag;
        BlockEntity fresh = be.getType().create(BlockPos.ZERO, be.getBlockState().getBlock().defaultBlockState());
        return omitDefaults(tag, fresh, registries);
    }

    /** Normalizes machine items already serialized in inventories, storage keys, or patterns. */
    static void normalizeLoaded(ItemStack stack, mio_icif_entity_block block, net.minecraft.world.item.component.TypedEntityData<net.minecraft.world.level.block.entity.BlockEntityType<?>> data) {
        CompoundTag tag = BlockStorageData.copyTag(data);
        BlockEntity fresh = block.newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
        if (fresh == null) return;
        var type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(fresh.getType());
        if (type == null || !type.toString().equals(tag.getStringOr("id", ""))) return;

        // Old special-purpose drops may contain full transfer or recovery ledgers from saveWithId.
        stripItemBookkeeping(tag, fresh);
        HolderLookup.Provider registries = MachineContents.lookup();
        if (registries == null) registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        CompoundTag normalized = omitDefaults(tag, fresh, registries);
        if (normalized == null) stack.remove(DataComponents.BLOCK_ENTITY_DATA);
        else {
            BlockStorageData.pack(stack, normalized);
        }
    }

    private static void stripRuntime(CompoundTag tag, BlockEntity be) {
        ALWAYS_STRIP.forEach(tag::remove);
        for (var e : TYPE_STRIP.entrySet()) if (isA(be, e.getKey())) e.getValue().forEach(tag::remove);
        // miner ore list Ore{i}X/Y/Z
        tag.keySet().removeIf(k -> k.matches("Ore\\d+[XYZ]"));
    }

    private static void stripItemBookkeeping(CompoundTag tag, BlockEntity be) {
        for (var entry : ITEM_BOOKKEEPING.entrySet()) {
            if (entry.getKey().isInstance(be)) entry.getValue().forEach(tag::remove);
        }
        if (be instanceof mio_icif_furnace_elc && (!tag.contains("furnace_temperature")
                || LegacyNbt.hasAnyNumeric(tag, "furnace_temperature")
                    && tag.getDoubleOr("furnace_temperature", 0.0D) == mio_icif_furnace_elc.AMBIENT)) {
            tag.remove("furnace_temperature_time");
        }
        if (be instanceof mio_icif_pump_elc) {
            // The block always assigns the pump to the new placer. The tank and work ledger travel with it.
            tag.getCompoundOrEmpty("scex_pump_v1").remove("ActionOwner");
        }
        if (be instanceof mio_icif_batch_crafter && tag.getIntOr("progress", 0) == 0) {
            // Only used to rescale the progress of a partly completed operation on load.
            tag.remove("scex_operation_ticks");
        }
        if (be instanceof mio_icif_recycler_elc && LegacyNbt.hasAnyNumeric(tag, "recycle_yield_carry")
                && tag.getDoubleOr("recycle_yield_carry", 0.0D) == 0) {
            tag.remove("recycle_yield_product");
        }
        if (be instanceof mio_icif_Semifluid_generator || be instanceof mio_icif_advanced_semifluid_generator
                || be instanceof mio_icif_diesel_generator) {
            var engine = tag.getCompoundOrEmpty("Engine");
            engine.remove("HistLoad");
            engine.remove("HistEgt");
            engine.remove("HistHead");
        }
        if (com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "scex_stirling_head", Tag.TAG_COMPOUND)) omitIdleStirlingHead(tag, be);
        if (be instanceof mio_icif_nuclear_reactor_generator) omitColdReactorBookkeeping(tag);
        if (be instanceof BlueprintBuilderBlockEntity) BlueprintBuilderBlockEntity.omitDockedDronesFromItem(tag);
        if ((be instanceof mio_icif_Wind_Kinetic_Generator || be instanceof mio_icif_Water_Kinetic_Generator)
                && tag.getCompoundOrEmpty("Items").getListOrEmpty("Items").isEmpty()) {
            tag.remove("TicksUntilRotorDamage");
        }
        if (be instanceof AbstractEnergyBlockEntity && com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "energy", Tag.TAG_INT)) {
            tag.putLong("energy", tag.getIntOr("energy", 0));
        }
        if (be instanceof AbstractGeneratorBlockEntity
                && tag.getIntOr("BurnTime", 0) == 0 && tag.getDoubleOr("BurnLeft", 0.0D) == 0) {
            tag.remove("BurnDuration");
        }
    }

    private static void omitIdleStirlingHead(CompoundTag tag, BlockEntity be) {
        var head = tag.getCompoundOrEmpty("scex_stirling_head");
        if (head.size() != 3 || !LegacyNbt.hasAnyNumeric(head, "flow") || head.getDoubleOr("flow", 0.0D) != 0
                || !LegacyNbt.hasAnyNumeric(head, "hot") || !LegacyNbt.hasAnyNumeric(head, "cold")) return;
        double hot = head.getDoubleOr("hot", 0.0D);
        double cold = head.getDoubleOr("cold", 0.0D);
        // The kinetic Stirling cooler also approaches its water temperature while idle.
        if (hot == cold || be instanceof mio_icif_Stirling_Kinetic_Generator && be.getLevel() != null
                && hot == StirlingPhysics.ambient(be.getLevel(), be.getBlockPos())
                && Math.min(hot, StirlingPhysics.WATER_TEMPERATURE) <= cold && cold <= hot) {
            tag.remove("scex_stirling_head");
        }
    }

    private static void omitColdReactorBookkeeping(CompoundTag tag) {
        var ledger = tag.getCompoundOrEmpty("scex_reactor");
        var accident = ledger.getCompoundOrEmpty("accident");
        if (tag.getBooleanOr("IsRunning", false) || tag.getLongOr("HeatStored", 0L) != 0
                || !tag.getListOrEmpty("ReactorItems").isEmpty()
                || !ledger.getStringOr("failure", "").isEmpty() || !ledger.getCompoundOrEmpty("hold").isEmpty()
                || !accident.isEmpty() && !accident.getStringOr("state", "").equals("OPEN")) return;
        tag.remove("AuditOwner");
        tag.remove("AuditOwnerName");
        if (com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "ReactorCycleTicks", Tag.TAG_INT)) {
            int cycle = tag.getIntOr("ReactorCycleTicks", 0);
            if (cycle >= 0 && cycle < 20) tag.remove("ReactorCycleTicks");
        }
    }

    private static boolean hasStoredEnergy(CompoundTag tag) {
        return tag.getLongOr("energy", 0L) != 0 || tag.getLongOr("scex_energy_fraction", 0L) != 0;
    }

    @Nullable
    private static CompoundTag omitDefaults(CompoundTag tag, @Nullable BlockEntity fresh, HolderLookup.Provider registries) {
        if (tag.size() == 1) return null;
        if (fresh == null || hasStoredEnergy(tag)) return tag;
        CompoundTag defaults = fresh.saveCustomOnly(registries);
        stripItemBookkeeping(defaults, fresh);
        for (String key : tag.keySet()) {
            if (!key.equals("id") && !Objects.equals(tag.get(key), defaults.get(key))) return tag;
        }
        // A freshly crafted item has no block-entity component at all, even if the entity saves default fields.
        return null;
    }

    /** Serialized size in bytes (compressed-free NBT stream). */
    public static long size(CompoundTag tag) {
        long[] n = {0};
        try (var out = new DataOutputStream(new OutputStream() {
            @Override public void write(int b) { n[0]++; }
            @Override public void write(byte[] b, int off, int len) { n[0] += len; }
        })) {
            NbtIo.write(tag, out);
        } catch (IOException e) {
            return Long.MAX_VALUE;
        }
        return n[0];
    }

    /** Puts {@code data} on {@code stack} (no-op for null). */
    public static ItemStack apply(ItemStack stack, @Nullable CompoundTag data) {
        if (data != null) BlockStorageData.pack(stack, data);
        return stack;
    }

    // ------------------------------------------------------------------ wrench pick-up handshake
    /**
     * Set by the wrench while it removes a machine whose inventory travels inside the item:
     * {@code onRemove} must not spill (and clear) the container then.
     */
    private record Carried(BlockPos pos, CompoundTag data) { }
    private static final ThreadLocal<Carried> CARRIED = new ThreadLocal<>();

    /**
     * Wrench pick-up, step 1 (before the block is removed): captures the full data including the
     * inventory, then empties the block entity's container so that no removal hook - the shared
     * one or a machine's own {@code onRemove} - spills a second copy. Returns false (nothing
     * changed, the inventory spills as usual) when there is no container or the data is too big.
     */
    public static boolean carryContents(BlockEntity be, HolderLookup.Provider registries) {
        if (!(be instanceof net.minecraft.world.Container container)) return false;
        CompoundTag data = capture(be, registries, true);
        if (data == null || size(data) > MAX_BYTES) return false;
        container.clearContent();
        CARRIED.set(new Carried(be.getBlockPos().immutable(), data));
        return true;
    }

    /** Step 3: the drop code takes the captured data for this position (once). */
    @Nullable
    public static CompoundTag takeCarried(BlockPos pos) {
        Carried c = CARRIED.get();
        if (c == null || !c.pos().equals(pos)) return null;
        CARRIED.remove();
        return c.data();
    }

    /** Clears a capture that no drop consumed (removal cancelled, other drop path). */
    public static void endCarry() {
        CARRIED.remove();
    }
}
