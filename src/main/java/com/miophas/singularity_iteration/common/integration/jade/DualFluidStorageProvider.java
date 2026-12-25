package com.miophas.singularity_iteration.common.integration.jade;

import com.miophas.singularity_iteration.common.util.Quantity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jspecify.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_reactor_mode;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_source_fluid;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Stirling_Kinetic_Generator;

/**
 * Jade provider for blocks with two fluid tanks.
 * Shows the fluid information of the input tank and the output tank.
 */
@SuppressWarnings({"null", "removal"})
public enum DualFluidStorageProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {

    INSTANCE;

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "dual_fluid_storage");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        line(tooltip, data, "Input", "jade.mio_icif.input_fluid");
        line(tooltip, data, "Output", "jade.mio_icif.output_fluid");
    }

    /** The name in the player's language: 0.1.11.446 sends the fluid itself; the server's word for it, or a raw key, was sent before. */
    private static void line(ITooltip tooltip, CompoundTag data, String tank, String key) {
        int capacity = data.getInt(tank + "FluidCapacity");
        if (capacity <= 0) return;
        FluidStack fluid = new FluidStack(BuiltInRegistries.FLUID.get(ResourceLocation.parse(data.getString(tank + "Fluid"))), 1000);
        Component name = fluid.isEmpty() ? Component.translatable("jade.mio_icif.fluid.empty") : fluid.getHoverName();
        tooltip.add(Component.translatable(key, name, Quantity.fluid(data.getInt(tank + "FluidAmount")), Quantity.fluid(capacity)));
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        BlockEntity blockEntity = accessor.getBlockEntity();
        if (blockEntity == null) {
            return;
        }

        DualFluidHandler dualHandler = getDualFluidHandler(blockEntity);
        if (dualHandler == null) return;
        put(data, "Input", dualHandler.getInputFluid(), dualHandler.getInputCapacity());
        put(data, "Output", dualHandler.getOutputFluid(), dualHandler.getOutputCapacity());
    }

    private static void put(CompoundTag data, String tank, FluidStack fluid, int capacity) {
        data.putString(tank + "Fluid", BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString());
        data.putInt(tank + "FluidAmount", fluid.getAmount());
        data.putInt(tank + "FluidCapacity", capacity);
    }

    /**
     * 获取双流体处理器
     * 尝试从方块实体获取双流体槽信息
 */
    @Nullable
    private DualFluidHandler getDualFluidHandler(BlockEntity blockEntity) {
        // 检查是否是热交换机
        if (blockEntity instanceof mio_icif_heat_source_fluid heatSource) {
            return new HeatSourceFluidHandler(heatSource);
        }
        
        // 检查是否是斯特林动能机
        if (blockEntity instanceof mio_icif_Stirling_Kinetic_Generator stirling) {
            return new StirlingFluidHandler(stirling);
        }

        // 检查是否是核反应堆（流体模式）
        if (blockEntity instanceof mio_icif_nuclear_reactor_generator reactor) {
            if (reactor.getReactorMode() == mio_icif_reactor_mode.FLUID) {
                return new NuclearReactorFluidHandler(reactor);
            }
        }

        return null;
    }

    @Override
    public ResourceLocation getUid() {
        return ID;
    }

    /**
     * 双流体处理器接口
     */
    public interface DualFluidHandler {
        FluidStack getInputFluid();
        int getInputCapacity();
        FluidStack getOutputFluid();
        int getOutputCapacity();
    }

    /**
     * 热交换机的流体处理器实现
     */
    private static class HeatSourceFluidHandler implements DualFluidHandler {
        private final mio_icif_heat_source_fluid heatSource;

        public HeatSourceFluidHandler(mio_icif_heat_source_fluid heatSource) {
            this.heatSource = heatSource;
        }

        @Override
        public FluidStack getInputFluid() {
            return heatSource.getInputTank().getFluid();
        }

        @Override
        public int getInputCapacity() {
            return heatSource.getInputTank().getCapacity();
        }

        @Override
        public FluidStack getOutputFluid() {
            return heatSource.getOutputTank().getFluid();
        }

        @Override
        public int getOutputCapacity() {
            return heatSource.getOutputTank().getCapacity();
        }
    }

    /**
     * 斯特林动能机的流体处理器实现
     */
    private static class StirlingFluidHandler implements DualFluidHandler {
        private final mio_icif_Stirling_Kinetic_Generator stirling;

        public StirlingFluidHandler(mio_icif_Stirling_Kinetic_Generator stirling) {
            this.stirling = stirling;
        }

        @Override
        public FluidStack getInputFluid() {
            return stirling.getWaterTank().getFluid();
        }

        @Override
        public int getInputCapacity() {
            return stirling.getWaterTank().getCapacity();
        }

        @Override
        public FluidStack getOutputFluid() {
            return stirling.getHotWaterTank().getFluid();
        }

        @Override
        public int getOutputCapacity() {
            return stirling.getHotWaterTank().getCapacity();
        }
    }

    /**
     * 核反应堆（流体模式）的流体处理器实现
     */
    private static class NuclearReactorFluidHandler implements DualFluidHandler {
        private final mio_icif_nuclear_reactor_generator reactor;

        public NuclearReactorFluidHandler(mio_icif_nuclear_reactor_generator reactor) {
            this.reactor = reactor;
        }

        @Override
        public FluidStack getInputFluid() {
            var fluidHandler = reactor.getFluidHandler();
            return fluidHandler != null ? fluidHandler.getFluidInTank(0) : FluidStack.EMPTY;
        }

        @Override
        public int getInputCapacity() {
            var fluidHandler = reactor.getFluidHandler();
            return fluidHandler != null ? fluidHandler.getTankCapacity(0) : 0;
        }

        @Override
        public FluidStack getOutputFluid() {
            var fluidHandler = reactor.getFluidHandler();
            return fluidHandler != null ? fluidHandler.getFluidInTank(1) : FluidStack.EMPTY;
        }

        @Override
        public int getOutputCapacity() {
            var fluidHandler = reactor.getFluidHandler();
            return fluidHandler != null ? fluidHandler.getTankCapacity(1) : 0;
        }
    }
}

