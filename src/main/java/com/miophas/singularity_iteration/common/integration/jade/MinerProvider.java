// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.integration.jade;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider;
import com.miophas.singularity_iteration.common.machine.MinerState;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** 0.1.11.251: what a miner does or waits for, its depth, and how much it left out. */
public enum MinerProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "miner");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (!data.contains("MinerState")) return;
        MinerState state = MinerState.byId(data.getInt("MinerState"));
        tooltip.add(Component.translatable(state.titleKey(), data.getInt("MinerPercent")).withStyle(state == MinerState.SLOWED ? ChatFormatting.GOLD : switch (state.lamp) {
            case RUNNING -> ChatFormatting.GREEN;
            case OFF -> ChatFormatting.AQUA;
            case NO_POWER -> ChatFormatting.GOLD;
            case BLOCKED -> ChatFormatting.RED;
        }));
        if (!state.fine()) tooltip.add(Component.translatable(state.hintKey(), Quantity.exact(data.getInt("MinerPower"))).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("gui.mio_icif.advanced_miner.depth", data.getInt("MinerDepth")));
        if (data.getInt("MinerRemaining") > 0)
            tooltip.add(Component.translatable(data.getBoolean("MinerOfLayer") ? "gui.mio_icif.miner.remaining_layer" : "gui.mio_icif.miner.remaining", Quantity.exact(data.getInt("MinerRemaining"))));
        if (data.getInt("MinerSkipped") > 0) tooltip.add(Component.translatable("gui.mio_icif.miner.skipped", data.getInt("MinerSkipped")));
        if (data.getBoolean("MinerUnloaded") && state != MinerState.DONE_UNLOADED)
            tooltip.add(Component.translatable("gui.mio_icif.miner.missed_unloaded"));
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof MinerStateProvider miner)) return;
        data.putInt("MinerState", miner.minerState().ordinal());
        data.putInt("MinerPercent", miner.statePercent());
        data.putInt("MinerPower", miner.fullSpeedPower());
        data.putBoolean("MinerOfLayer", miner.remainingOfLayer());
        data.putInt("MinerRemaining", miner.remainingBlocks());
        data.putInt("MinerDepth", miner.getCurrentDepth());
        data.putInt("MinerSkipped", miner.skippedBlocks());
        data.putBoolean("MinerUnloaded", miner.missedUnloaded());
    }

    @Override
    public ResourceLocation getUid() { return ID; }
}
