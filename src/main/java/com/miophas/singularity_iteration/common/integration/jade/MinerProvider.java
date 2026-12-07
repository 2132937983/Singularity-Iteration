// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.integration.jade;

import com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider;
import com.miophas.singularity_iteration.common.machine.MinerState;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** 0.1.11.251: what a miner does or waits for, its depth, and how much it left out. */
public enum MinerProvider implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    public static final Identifier ID = Identifier.fromNamespaceAndPath("siteration", "miner");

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
    public Identifier getUid() { return ID; }

    /** What Jade shows. Since 26.1 a data provider may not also be a component provider; both use {@link #ID}. */
    public enum Client implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("MinerState")) return;
            MinerState state = MinerState.byId(data.getIntOr("MinerState", 0));
            tooltip.add(Component.translatable(state.titleKey(), data.getIntOr("MinerPercent", 0)).withStyle(state == MinerState.SLOWED ? ChatFormatting.GOLD : switch (state.lamp) {
                case RUNNING -> ChatFormatting.GREEN;
                case OFF -> ChatFormatting.AQUA;
                case NO_POWER -> ChatFormatting.GOLD;
                case BLOCKED -> ChatFormatting.RED;
            }));
            if (!state.fine()) tooltip.add(Component.translatable(state.hintKey(), String.format("%,d", data.getIntOr("MinerPower", 0))).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("gui.siteration.advanced_miner.depth", data.getIntOr("MinerDepth", 0)));
            if (data.getIntOr("MinerRemaining", 0) > 0)
                tooltip.add(Component.translatable(data.getBooleanOr("MinerOfLayer", false) ? "gui.siteration.miner.remaining_layer" : "gui.siteration.miner.remaining", String.format("%,d", data.getIntOr("MinerRemaining", 0))));
            if (data.getIntOr("MinerSkipped", 0) > 0) tooltip.add(Component.translatable("gui.siteration.miner.skipped", data.getIntOr("MinerSkipped", 0)));
            if (data.getBooleanOr("MinerUnloaded", false) && state != MinerState.DONE_UNLOADED)
                tooltip.add(Component.translatable("gui.siteration.miner.missed_unloaded"));
        }

        @Override
        public Identifier getUid() {
            return ID;
        }
    }
}
