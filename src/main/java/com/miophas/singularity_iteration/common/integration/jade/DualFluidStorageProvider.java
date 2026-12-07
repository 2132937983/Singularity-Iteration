package com.miophas.singularity_iteration.common.integration.jade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jspecify.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade provider for blocks with two fluid tanks.
 * Shows the fluid information of the input tank and the output tank.
 */
@SuppressWarnings({"null", "removal"})
public enum DualFluidStorageProvider implements IServerDataProvider<BlockAccessor> {

    INSTANCE;

    public static final Identifier ID = Identifier.fromNamespaceAndPath("siteration", "dual_fluid_storage");

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        BlockEntity blockEntity = accessor.getBlockEntity();
        if (blockEntity == null) {
            return;
        }

        // 尝试获取双流体槽能力
        // Use a custom interface to get both fluid tanks.
    DualFluidHandler dualHandler = getDualFluidHandler(blockEntity);
        
        if (dualHandler != null) {
            // Input tank. Always send its data, also when the tank is empty.
        FluidStack inputFluid = dualHandler.getInputFluid();
            if (!inputFluid.isEmpty()) {
                data.putString("InputFluid", inputFluid.getHoverName().getString());
                data.putInt("InputFluidAmount", inputFluid.getAmount());
            } else {
                data.putString("InputFluid", "jade.siteration.fluid.empty");
                data.putInt("InputFluidAmount", 0);
            }
            data.putInt("InputFluidCapacity", dualHandler.getInputCapacity());
            
            // Output tank. Always send its data, also when the tank is empty.
        FluidStack outputFluid = dualHandler.getOutputFluid();
            if (!outputFluid.isEmpty()) {
                data.putString("OutputFluid", outputFluid.getHoverName().getString());
                data.putInt("OutputFluidAmount", outputFluid.getAmount());
            } else {
                data.putString("OutputFluid", "jade.siteration.fluid.empty");
                data.putInt("OutputFluidAmount", 0);
            }
            data.putInt("OutputFluidCapacity", dualHandler.getOutputCapacity());
        }
    }

    /**
     * 获取双流体处理器
     * 尝试从方块实体获取双流体槽信息
 */
    @Nullable
    private DualFluidHandler getDualFluidHandler(BlockEntity blockEntity) {
        // 检查是否是热交换机
        if (blockEntity instanceof com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_source_fluid heatSource) {
            return new HeatSourceFluidHandler(heatSource);
        }
        
        // 检查是否是斯特林动能机
        if (blockEntity instanceof com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Stirling_Kinetic_Generator stirling) {
            return new StirlingFluidHandler(stirling);
        }

        // 检查是否是核反应堆（流体模式）
        if (blockEntity instanceof com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator reactor) {
            if (reactor.getReactorMode() == com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_reactor_mode.FLUID) {
                return new NuclearReactorFluidHandler(reactor);
            }
        }

        return null;
    }

    @Override
    public Identifier getUid() {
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
        private final com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_source_fluid heatSource;

        public HeatSourceFluidHandler(com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_source_fluid heatSource) {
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
        private final com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Stirling_Kinetic_Generator stirling;

        public StirlingFluidHandler(com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Stirling_Kinetic_Generator stirling) {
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
        private final com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator reactor;

        public NuclearReactorFluidHandler(com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator reactor) {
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

    /** What Jade shows. Since 26.1 a data provider may not also be a component provider; both use {@link #ID}. */
    public enum Client implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
        
            // Show the input tank. The tooltip always shows it.
            if (data.contains("InputFluid") && data.contains("InputFluidAmount") && data.contains("InputFluidCapacity")) {
                String fluidName = data.getStringOr("InputFluid", "");
                int amount = data.getIntOr("InputFluidAmount", 0);
                int capacity = data.getIntOr("InputFluidCapacity", 0);
            
                if (capacity > 0) {
                    tooltip.add(Component.translatable("jade.siteration.input_fluid", 
                        fluidName, amount, capacity));
                }
            }
        
            // Show the output tank. The tooltip always shows it.
            if (data.contains("OutputFluid") && data.contains("OutputFluidAmount") && data.contains("OutputFluidCapacity")) {
                String fluidName = data.getStringOr("OutputFluid", "");
                int amount = data.getIntOr("OutputFluidAmount", 0);
                int capacity = data.getIntOr("OutputFluidCapacity", 0);
            
                if (capacity > 0) {
                    tooltip.add(Component.translatable("jade.siteration.output_fluid", 
                        fluidName, amount, capacity));
                }
            }
        }

        @Override
        public Identifier getUid() {
            return ID;
        }
    }
}
