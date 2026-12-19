package com.miophas.singularity_iteration.common.block;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_Semifluid_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_semifluid_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_diesel_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Stirling_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Water_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Wind_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_batch_crafter;
import com.miophas.singularity_iteration.common.machine.processing.ElectricFurnaceBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pump_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_recycler_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_generator;
import com.miophas.singularity_iteration.common.builder.BlueprintBuilderBlockEntity;
import com.miophas.singularity_iteration.common.energy.StirlingPhysics;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.google.common.collect.MapMaker;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.jetbrains.annotations.Nullable;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.Container;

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

    /** Transfers under way of the core components, for an addon's block entity that writes its tag by hand. */
    private static final String[] COMPONENT_LEDGERS = {"scex_fe_uncertain_output", "scex_fluid_output_pending", "scex_fluid_input_pending"};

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
        if (be instanceof StatefulBlockEntity stateful) stateful.cleanItem(tag, registries, true);   // 0.1.11.389: the fields say it themselves
        else for (String key : COMPONENT_LEDGERS) tag.remove(key);
        stripItemBookkeeping(tag, be);
        BlockEntity fresh = be.getType().create(BlockPos.ZERO, be.getBlockState().getBlock().defaultBlockState());
        return omitDefaults(tag, fresh, registries);
    }

    /**
     * The drop of a block that always keeps its contents (storage boxes, tanks): {@code block} as an item, with the data of its
     * block entity; a plain item when there is nothing in it (0.1.11.410).
     */
    public static ItemStack filled(Block block, LootParams.Builder params) {
        BlockEntity be = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        return apply(new ItemStack(block), be == null ? null : capture(be, params.getLevel().registryAccess(), true));
    }

    /**
     * Data that {@link #normalizeLoaded} has seen, by identity, with the block it belongs to. The game verifies an item each
     * time it copies one, and the copies share this unchanging object; without the memory each copy of a filled box or a
     * charged machine copied its whole data and built a block entity to compare it with.
     */
    private static final Map<CustomData, Block> CLEAN = new MapMaker().weakKeys().makeMap();

    /** Normalizes block items already serialized in inventories, storage keys, or patterns. */
    static void normalizeLoaded(ItemStack stack, Block block, EntityBlock entities, CustomData data) {
        if (CLEAN.get(data) == block || !data.contains("id")) return;
        CompoundTag tag = data.copyTag();
        BlockEntity fresh = entities.newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
        if (fresh == null) return;
        var type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(fresh.getType());
        if (type == null || !type.toString().equals(tag.getString("id"))) return;

        // Old special-purpose drops may contain full transfer or recovery ledgers from saveWithId.
        HolderLookup.Provider registries = MachineContents.lookup();
        boolean complete = registries != null;
        if (!complete) registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        if (fresh instanceof StatefulBlockEntity stateful) stateful.cleanItem(tag, registries, false);
        stripItemBookkeeping(tag, fresh);
        CompoundTag normalized = omitDefaults(tag, fresh, registries);
        if (normalized == null) stack.remove(DataComponents.BLOCK_ENTITY_DATA);
        else {
            CustomData updated = CustomData.of(normalized);
            if (data.equals(updated)) updated = data;
            else stack.set(DataComponents.BLOCK_ENTITY_DATA, updated);
            if (complete) CLEAN.put(updated, block);
        }
    }

    private static void stripItemBookkeeping(CompoundTag tag, BlockEntity be) {
        if (be instanceof ElectricFurnaceBlockEntity && (!tag.contains("furnace_temperature")
                || tag.contains("furnace_temperature", Tag.TAG_ANY_NUMERIC)
                    && tag.getDouble("furnace_temperature") == ElectricFurnaceBlockEntity.AMBIENT)) {
            tag.remove("furnace_temperature_time");
        }
        if (be instanceof mio_icif_pump_elc) {
            // The block always assigns the pump to the new placer. The tank and work ledger travel with it.
            tag.getCompound("scex_pump_v1").remove("ActionOwner");
        }
        if (be instanceof mio_icif_batch_crafter && tag.getInt("progress") == 0) {
            // Only used to rescale the progress of a partly completed operation on load.
            tag.remove("scex_operation_ticks");
        }
        if (be instanceof mio_icif_recycler_elc && tag.contains("recycle_yield_carry", Tag.TAG_ANY_NUMERIC)
                && tag.getDouble("recycle_yield_carry") == 0) {
            tag.remove("recycle_yield_product");
        }
        if (be instanceof mio_icif_Semifluid_generator || be instanceof mio_icif_advanced_semifluid_generator
                || be instanceof mio_icif_diesel_generator) {
            var engine = tag.getCompound("Engine");
            engine.remove("HistLoad");
            engine.remove("HistEgt");
            engine.remove("HistHead");
        }
        if (tag.contains("scex_stirling_head", Tag.TAG_COMPOUND)) omitIdleStirlingHead(tag, be);
        if (be instanceof mio_icif_nuclear_reactor_generator) omitColdReactorBookkeeping(tag);
        if (be instanceof BlueprintBuilderBlockEntity) BlueprintBuilderBlockEntity.omitDockedDronesFromItem(tag);
        if ((be instanceof mio_icif_Wind_Kinetic_Generator || be instanceof mio_icif_Water_Kinetic_Generator)
                && tag.getCompound("Items").getList("Items", Tag.TAG_COMPOUND).isEmpty()) {
            tag.remove("TicksUntilRotorDamage");
        }
        if (be instanceof AbstractEnergyBlockEntity && tag.contains("energy", Tag.TAG_INT)) {
            tag.putLong("energy", tag.getInt("energy"));
        }
        if (be instanceof AbstractGeneratorBlockEntity
                && tag.getInt("BurnTime") == 0 && tag.getDouble("BurnLeft") == 0) {
            tag.remove("BurnDuration");
        }
    }

    private static void omitIdleStirlingHead(CompoundTag tag, BlockEntity be) {
        var head = tag.getCompound("scex_stirling_head");
        if (head.size() != 3 || !head.contains("flow", Tag.TAG_ANY_NUMERIC) || head.getDouble("flow") != 0
                || !head.contains("hot", Tag.TAG_ANY_NUMERIC) || !head.contains("cold", Tag.TAG_ANY_NUMERIC)) return;
        double hot = head.getDouble("hot");
        double cold = head.getDouble("cold");
        // The kinetic Stirling cooler also approaches its water temperature while idle.
        if (hot == cold || be instanceof mio_icif_Stirling_Kinetic_Generator && be.getLevel() != null
                && hot == StirlingPhysics.ambient(be.getLevel(), be.getBlockPos())
                && Math.min(hot, StirlingPhysics.WATER_TEMPERATURE) <= cold && cold <= hot) {
            tag.remove("scex_stirling_head");
        }
    }

    private static void omitColdReactorBookkeeping(CompoundTag tag) {
        var ledger = tag.getCompound("scex_reactor");
        var accident = ledger.getCompound("accident");
        if (tag.getBoolean("IsRunning") || tag.getLong("HeatStored") != 0
                || !tag.getList("ReactorItems", Tag.TAG_COMPOUND).isEmpty()
                || !ledger.getString("failure").isEmpty() || !ledger.getCompound("hold").isEmpty()
                || !accident.isEmpty() && !accident.getString("state").equals("OPEN")) return;
        tag.remove("AuditOwner");
        tag.remove("AuditOwnerName");
        if (tag.contains("ReactorCycleTicks", Tag.TAG_INT)) {
            int cycle = tag.getInt("ReactorCycleTicks");
            if (cycle >= 0 && cycle < 20) tag.remove("ReactorCycleTicks");
        }
    }

    /**
     * Takes off every field that a new block has anyway: placing merges the item's data into a new block entity. 0.1.11.411: each
     * field by itself (it was all or nothing), so equal machines stack whichever version or creative tab they come from.
     */
    @Nullable
    private static CompoundTag omitDefaults(CompoundTag tag, @Nullable BlockEntity fresh, HolderLookup.Provider registries) {
        if (tag.size() == 1) return null;
        if (fresh == null) return tag;
        CompoundTag defaults = fresh.saveCustomOnly(registries);
        if (fresh instanceof StatefulBlockEntity stateful) stateful.cleanItem(defaults, registries, false);
        stripItemBookkeeping(defaults, fresh);
        for (String key : List.copyOf(tag.getAllKeys()))
            if (!key.equals("id") && !isVersion(key) && tag.get(key).equals(defaults.get(key))) tag.remove(key);
        // A freshly crafted item has no block-entity component at all, even if the entity saves default fields.
        for (String key : tag.getAllKeys()) if (!key.equals("id") && !(isVersion(key) && tag.get(key).equals(defaults.get(key)))) return tag;
        return null;
    }

    /** The version of a saved form stays next to the data it describes: a later version of the mod has to know how to read that. */
    private static boolean isVersion(String key) { return key.endsWith("ersion"); }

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
        if (data != null) stack.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(data));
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
        if (!(be instanceof Container container)) return false;
        CompoundTag data = capture(be, registries, true);
        if (data == null || size(data) > MAX_BYTES) return false;
        container.clearContent();
        mio_icif_entity_block.takeOverflow(be, registries);   // 0.1.11.384: in the data already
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
