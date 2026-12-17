package com.miophas.singularity_iteration.common.registry;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.item.IBatteryItem;
import com.miophas.singularity_iteration.core.api.energy.storage.EUApi;
import com.miophas.singularity_iteration.core.api.energy.storage.ILongEnergyStorage;
import com.miophas.singularity_iteration.core.platform.neoforge.CoreCapabilityRegistration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.ICapabilityProvider;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import com.miophas.singularity_iteration.core.runtime.energy.BatteryFeCapability;
import com.miophas.singularity_iteration.common.energy.MekanismStrictEnergyBridge;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_drop_generator;
import com.miophas.singularity_iteration.common.item.build.CFSprayerItem;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cell;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_dynamic_cell;
import com.miophas.singularity_iteration.common.item.normal.WeedExFluidHandler;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * 能力注册类
 * 统一管理所有方块实体的能力注册
 */
@SuppressWarnings("null")
public class mio_icif_capacities {

    // 0.1.10.42: no generic heat adapter any more. It wrapped the block entity and ignored the side, so a machine registered with it
    // took or gave heat on every face (the blast furnaces and the fermenter heated from the back). Each heat block registers its
    // own directional provider above it.

    /** A provider that is not the standard getter of the block entity. */
    private static <T, C, BE extends BlockEntity> void special(RegisterCapabilitiesEvent event, BlockCapability<T, C> cap,
            Supplier<BlockEntityType<BE>> type, ICapabilityProvider<? super BE, C, T> provider) {
        BlockEntityCapabilities.special(event, cap, type.get(), provider);
    }

    /** The type has not got this capability, although its base class gives it. */
    private static void none(BlockCapability<?, ?> cap, Supplier<? extends BlockEntityType<?>> type) {
        BlockEntityCapabilities.none(cap, type.get());
    }

    /**
     * 注册所有方块实体的能力
     * @param event 能力注册事件
     */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        // 0.1.11.360: only the providers that are not the standard getter of the block entity are here; the standard ones
        // (EU, long EU, FE, items, fluids, heat, kinetic) are registered for every type of the mod by
        // BlockEntityCapabilities.register at the end. NeoForge takes the first provider that answers, so these come first.

        // 0.1.11.1: the grid-tie interface (Energy Converter id). EU on its SI faces only; the front is FE only.
        special(event, EUApi.SIDED, mio_icif_block_entities.ENERGY_CONVERTER_ENTITY_TYPE, (be, side) -> be.siPort(side));
        // FE on the front only (the cables of other mods), gated by the mode and the limit
        special(event, Capabilities.EnergyStorage.BLOCK, mio_icif_block_entities.ENERGY_CONVERTER_ENTITY_TYPE, (be, side) -> be.frontFe(side));
        // ILongEnergyStorage on the SI faces only
        special(event, ILongEnergyStorage.BLOCK, mio_icif_block_entities.ENERGY_CONVERTER_ENTITY_TYPE, (be, side) -> be.siPort(side));

        CoreCapabilityRegistration.registerComponent(event, mio_icif_block_entities.PIPE_WATER_EXTRACT_ENTITY_TYPE.get());

        CoreCapabilityRegistration.registerComponent(event, mio_icif_block_entities.PIPE_ITEM_INPUT_ENTITY_TYPE.get());

        special(event, Capabilities.FluidHandler.BLOCK, mio_icif_block_entities.GEO_GENERATOR_ENTITY_TYPE, (be, side) -> be.getLavaHandlerCapability(side));

        // 0.1.11.13: pipes fill the water generator's tank
        special(event, Capabilities.FluidHandler.BLOCK, mio_icif_block_entities.WATER_GENERATOR_ENTITY_TYPE, (be, side) -> be.getWaterHandler(side));
        special(event, Capabilities.FluidHandler.BLOCK, mio_icif_block_entities.SEMIFLUID_GENERATOR_ENTITY_TYPE, (be, side) -> be.getFuelHandlerCapability(side));
        special(event, Capabilities.FluidHandler.BLOCK, mio_icif_block_entities.ADVANCED_SEMIFLUID_GENERATOR_ENTITY_TYPE, (be, side) -> be.getFuelHandlerCapability(side));
        special(event, Capabilities.FluidHandler.BLOCK, mio_icif_block_entities.FLUID_HEAT_GENERATOR, (be, side) -> be.getFuelHandlerCapability(side));

        // 0.1.11.19: the item generators' ash pit can be emptied by hoppers and pipes
        for (var type : List.of(mio_icif_block_entities.DROP_GENERATOR_ENTITY_TYPE.get(), mio_icif_block_entities.ADVANCED_DROP_GENERATOR_ENTITY_TYPE.get()))
            BlockEntityCapabilities.special(event, Capabilities.ItemHandler.BLOCK, type, (blockEntity, direction) ->
                blockEntity instanceof mio_icif_drop_generator drop ? drop.getAshHandler() : null);

        special(event, IMioIcifCapabilities.KINETIC_STORAGE_BLOCK, mio_icif_block_entities.KINETIC_GENERATOR_ENTITY_TYPE,
            (be, side) -> MioIcifAPI.instance().getCapabilities().adaptKineticStorage(be.getKineticStorageCapability(side)));
        special(event, IMioIcifCapabilities.KINETIC_STORAGE_BLOCK, mio_icif_block_entities.TURBO_KINETIC_GENERATOR_ENTITY_TYPE,
            (be, side) -> MioIcifAPI.instance().getCapabilities().adaptKineticStorage(be.getKineticStorageCapability(side)));
        special(event, IMioIcifCapabilities.KINETIC_STORAGE_BLOCK, mio_icif_block_entities.TWIN_TURBO_KINETIC_GENERATOR_ENTITY_TYPE,
            (be, side) -> MioIcifAPI.instance().getCapabilities().adaptKineticStorage(be.getKineticStorageCapability(side)));

        // 0.1.11.86: Water Kinetic Generator (水力动能发生机), the one kinetic block without the capability. It pushes its
        // KU out of its back itself; the capability (its internal storage, capacity 0: nothing to pull) lets the kinetic
        // API and the kinetic generators' screens see it as a kinetic block.
        // 0.1.11.87: its rotor slot for pipes and hoppers, as the Wind Kinetic Generator has (water-compatible rotors only)
        special(event, Capabilities.ItemHandler.BLOCK, mio_icif_block_entities.WATER_KINETIC_GENERATOR_ENTITY_TYPE, (be, side) -> be.createItemHandler());
        special(event, Capabilities.ItemHandler.BLOCK, mio_icif_block_entities.STIRLING_KINETIC_GENERATOR_ENTITY_TYPE, (be, side) -> be.getItemHandler());
        special(event, Capabilities.FluidHandler.BLOCK, mio_icif_block_entities.STIRLING_KINETIC_GENERATOR_ENTITY_TYPE, (be, side) -> be.getCombinedFluidHandler());
        // heat on every side but the front
        special(event, IMioIcifCapabilities.HEAT_STORAGE_BLOCK, mio_icif_block_entities.STIRLING_KINETIC_GENERATOR_ENTITY_TYPE,
            (be, side) -> side == be.getBlockState().getValue(BlockStateProperties.FACING)
            ? null : MioIcifAPI.instance().getCapabilities().adaptHeatStorage(be.getHeatStorageCapability(side)));

        special(event, Capabilities.FluidHandler.BLOCK, mio_icif_block_entities.HEAT_SOURCE_FLUID, (be, side) -> be.getCombinedFluidHandler());

        // A live port: cached capability users must observe the actual buffer, not a detached heat snapshot which can become
        // stale or be drawn twice.
        special(event, IMioIcifCapabilities.HEAT_STORAGE_BLOCK, mio_icif_block_entities.HEAT_SOURCE_FLUID, (be, side) -> be.getHeatStorageCapability(side));
        special(event, Capabilities.FluidHandler.BLOCK, mio_icif_block_entities.CANNER_ELC_ENTITY_TYPE, (be, side) -> be.getCombinedFluidHandler());
        special(event, IMioIcifCapabilities.HEAT_STORAGE_BLOCK, mio_icif_block_entities.INDUCTION_ELC_ENTITY_TYPE,
            (be, side) -> MioIcifAPI.instance().getCapabilities().adaptHeatStorage(be.getHeatStorageCapability(side)));
        special(event, Capabilities.ItemHandler.BLOCK, mio_icif_block_entities.LARGE_FABRICATOR_SCRAP, (be, side) -> be.getItemHandler());
        special(event, Capabilities.FluidHandler.BLOCK, mio_icif_block_entities.REACTOR_FLUID_PORT_ENTITY_TYPE, (be, side) -> be);
        special(event, Capabilities.ItemHandler.BLOCK, mio_icif_block_entities.REACTOR_FLUID_PORT_ENTITY_TYPE, (be, side) -> be.getItemHandler());

        // 0.1.10.36: the steam reactor (item, heat, fluid; no EU) and its chambers (the same, forwarded to the reactor)
        special(event, IMioIcifCapabilities.HEAT_STORAGE_BLOCK, mio_icif_block_entities.STEAM_REACTOR_CHAMBER_ENTITY_TYPE,
            (blockEntity, direction) -> blockEntity.getHeatStorageCapability(direction) instanceof IMioIcifCapabilities.IHeatStorage api ? api : null);
        // 0.1.10.39: the Steam Tunnel: steam in and water out at the controller and the fluid ports, EU at the power ports
        special(event, Capabilities.FluidHandler.BLOCK, mio_icif_block_entities.STEAM_TUNNEL_ENTITY_TYPE, (blockEntity, direction) -> blockEntity);
        special(event, Capabilities.FluidHandler.BLOCK, mio_icif_block_entities.STEAM_TUNNEL_FLUID_PORT_ENTITY_TYPE, (blockEntity, direction) -> blockEntity);
        // 0.1.11.92: the fusion reactor: the controller takes EU, the power output ports send it. 0.1.11.97: the fuel injection port
        // and the disruption mitigation port have slots of their own (fuel rods / coolant cells in, empty fuel rods out), which the
        // controller takes from; the controller's own faces still take only fuel rods (never the blanket)
        special(event, Capabilities.ItemHandler.BLOCK, mio_icif_block_entities.FUSION_ITEM_PORT_ENTITY_TYPE, (be, side) -> be.automation());
        special(event, Capabilities.ItemHandler.BLOCK, mio_icif_block_entities.FUSION_CONTROLLER_ENTITY_TYPE, (be, side) -> be.fuelHandler());
        // 0.1.10.36: the steam turbine (EU, cell and battery slots, the steam tank)
        special(event, Capabilities.FluidHandler.BLOCK, mio_icif_block_entities.STEAM_TURBINE_ENTITY_TYPE, (blockEntity, direction) -> blockEntity.getFuelHandlerCapability(direction));

        // 0.1.10.38: the reactor chamber is a fluid port of its reactor (coolant in), like the steam reactor chamber
        // 0.1.11.152: pipes and hoppers reach the reactor's 54 component slots through its chambers and (a fluid reactor) its access
        // hatches, as in IC2: with six chambers, or inside the 5x5x5 vessel, the reactor itself has no free face. The reactor's own
        // automation handler (supported components, one a slot, nothing while it cannot operate)
        special(event, Capabilities.ItemHandler.BLOCK, mio_icif_block_entities.REACTOR_CHAMBER_ENTITY_TYPE, (chamber, direction) -> {
            var reactor = chamber.getConnectedReactor();
            return reactor == null ? null : reactor.getItemHandlerCapability(direction);
        });
        special(event, Capabilities.ItemHandler.BLOCK, mio_icif_block_entities.REACTOR_ACCESS_HATCH_ENTITY_TYPE, (hatch, direction) -> {
            var reactor = hatch.getConnectedReactor();
            return reactor == null ? null : reactor.getItemHandlerCapability(direction);
        });

        // 核反应仓本身没有存储，只是转发到连接的核反应堆
        special(event, IMioIcifCapabilities.HEAT_STORAGE_BLOCK, mio_icif_block_entities.REACTOR_CHAMBER_ENTITY_TYPE,
            (be, side) -> be.getHeatStorageCapability(side) instanceof IMioIcifCapabilities.IHeatStorage api ? api : null);

        special(event, Capabilities.FluidHandler.BLOCK, mio_icif_block_entities.REPLICATOR_ELC_ENTITY_TYPE, (be, side) -> be.getUuMatterTank());
        special(event, Capabilities.ItemHandler.BLOCK, mio_icif_block_entities.CHUNK_LOADER, (be, side) -> be.getItemHandler());
        special(event, Capabilities.ItemHandler.BLOCK, mio_icif_block_entities.RESIN_COLLECTOR, (collector, side) -> collector.getItemHandler());
        special(event, Capabilities.ItemHandler.BLOCK, mio_icif_block_entities.STORAGE_BOX_ENTITY_TYPE, (be, side) -> be.getItemHandler());

        // 0.1.11.77: the fuel tank, so pipes and fluid ejector upgrades can fill it (it had no fluid capability)
        special(event, Capabilities.FluidHandler.BLOCK, mio_icif_block_entities.DIESEL_GENERATOR_ENTITY_TYPE, (be, side) -> be.getFuelHandlerCapability(side));

        // 0.1.11.360: capabilities these types have not got although their base class gives them
        none(EUApi.SIDED, mio_icif_block_entities.STEAM_REACTOR_ENTITY_TYPE);
        none(EUApi.SIDED, mio_icif_block_entities.LARGE_FABRICATOR_SCRAP);
        none(EUApi.SIDED, mio_icif_block_entities.LARGE_FABRICATOR_TANK);
        none(EUApi.SIDED, mio_icif_block_entities.GESU_INDUCTION_PORT);
        none(Capabilities.ItemHandler.BLOCK, mio_icif_block_entities.FLUID_DISTRIBUTOR_ELC);
        none(Capabilities.ItemHandler.BLOCK, mio_icif_block_entities.FLUID_REGULATOR_ELC);
        none(Capabilities.ItemHandler.BLOCK, mio_icif_block_entities.WEIGHTED_FLUID_DISTRIBUTOR_ELC);
        BlockEntityCapabilities.register(event);
        // the kinetic API's view of the whole block entity: a fallback after the standard (sided) provider
        for (var type : List.of(mio_icif_block_entities.STEAM_KINETIC_GENERATOR_ENTITY_TYPE, mio_icif_block_entities.MANUAL_KINETIC_GENERATOR_ENTITY_TYPE,
                mio_icif_block_entities.TURBO_KINETIC_GENERATOR_ENTITY_TYPE, mio_icif_block_entities.TWIN_TURBO_KINETIC_GENERATOR_ENTITY_TYPE,
                mio_icif_block_entities.WIND_KINETIC_GENERATOR_ENTITY_TYPE, mio_icif_block_entities.STIRLING_KINETIC_GENERATOR_ENTITY_TYPE))
            event.registerBlockEntity(IMioIcifCapabilities.KINETIC_STORAGE_BLOCK, type.get(), (be, side) -> MioIcifAPI.instance().getCapabilities().adaptKineticStorage(be));
        registerCellFluidCapabilities(event);
        registerBatteryItemCapabilities(event);
        MekanismStrictEnergyBridge.register(event);
        // one line at INFO
        Singularity_Iteration.LOGGER.info("Registered Singularity Iteration capabilities (details at DEBUG level)");
    }

    /**
     * 注册流体单元的 Forge Fluid Handler Item Capability
     * 使单元可以与其他模组的流体系统交互
     */
    private static void registerCellFluidCapabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.FluidHandler.ITEM,
            (stack, context) -> new WeedExFluidHandler(stack),
            mio_icif_normal.WEEDEX.get(),
            mio_icif_normal.HERBICIDE_MATRON.get());
        // 注册 CF 喷枪的流体能力（容量 8000 mB，仅接受建筑泡沫流体）
        event.registerItem(Capabilities.FluidHandler.ITEM,
            (stack, context) -> ((CFSprayerItem) stack.getItem())
                .createFluidHandler(stack),
            mio_icif_normal.CF_SPRAYER.get());
        // 注册所有流体单元的 FluidHandler.ITEM 能力
        var cellItems = List.of(
            mio_icif_cells.CELL_WATER.get(),
            mio_icif_cells.CELL_LAVA.get(),
            mio_icif_cells.CELL_BIOGAS.get(),
            mio_icif_cells.CELL_HOTWATER.get(),
            mio_icif_cells.CELL_BIOMASS.get(),
            mio_icif_cells.CELL_CONSTRUCTIONFOAM.get(),
            mio_icif_cells.CELL_COOLANT.get(),
            mio_icif_cells.CELL_DISTILLEDWATER.get(),
            mio_icif_cells.CELL_HOTCOOLANT.get(),
            mio_icif_cells.CELL_PAHOEHOELAVA.get(),
            mio_icif_cells.CELL_STEAM.get(),
            mio_icif_cells.CELL_SUPERHEATEDSTEAM.get(),
            mio_icif_cells.CELL_UUMATTER.get(),
            // the compressor makes this one: without the capability no fluid machine or pipe could empty it
            mio_icif_cells.CELL_AIR.get(),
            // 0.1.11.94
            mio_icif_cells.CELL_UNSTABLE_HOTWATER.get()
        );

        for (var cellItem : cellItems) {
            if (cellItem instanceof mio_icif_cell cell) {
                event.registerItem(
                    Capabilities.FluidHandler.ITEM,
                    (stack, context) -> cell.createFluidHandler(stack),
                    cellItem
                );
            }
        }

        // 注册动态单元的 Fluid Capability
        var dynamicCell = mio_icif_cells.CELL_EMPTY.get();
        if (dynamicCell instanceof mio_icif_dynamic_cell dynamicCellItem) {
            event.registerItem(
                Capabilities.FluidHandler.ITEM,
                (stack, context) -> dynamicCellItem.createFluidHandler(stack),
                dynamicCell
            );
        }

        Singularity_Iteration.LOGGER.debug("Registered FluidHandler.ITEM capabilities for all fluid cells including dynamic cell");
    }

    /** Expose SI batteries, tools and armour to standard FE item chargers. */
    private static void registerBatteryItemCapabilities(RegisterCapabilitiesEvent event) {
        int registered = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            if (!(item instanceof IBatteryItem)) continue;
            event.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, context) -> BatteryFeCapability.create(stack), item);
            registered++;
        }
        Singularity_Iteration.LOGGER.debug("Registered EnergyStorage.ITEM capabilities for {} SI battery items", registered);
    }

    /**
     * 将能力注册器注册到事件总线
     * @param eventBus 事件总线
     */
    public static void register(IEventBus eventBus) {
        eventBus.addListener(mio_icif_capacities::registerCapabilities);
    }
}

