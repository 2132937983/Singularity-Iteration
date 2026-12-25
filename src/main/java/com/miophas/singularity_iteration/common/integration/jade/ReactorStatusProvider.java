package com.miophas.singularity_iteration.common.integration.jade;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** 0.1.10.39: in fluid mode, that the heat of a reactor leaves as hot coolant instead of EU. Why it stands: {@link ProblemProvider}. */
public enum ReactorStatusProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "reactor_status");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (data.getBoolean("ReactorFluidMode"))
            tooltip.add(Component.translatable("jade.mio_icif.reactor.fluid_mode", Quantity.exact(data.getInt("ReactorHeatOutput"))));
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof mio_icif_nuclear_reactor_generator reactor)) return;
        if (reactor.isFluidMode()) {
            data.putBoolean("ReactorFluidMode", true);
            data.putInt("ReactorHeatOutput", reactor.getFluidHeatOutput());
        }
    }

    @Override
    public ResourceLocation getUid() {
        return ID;
    }
}
