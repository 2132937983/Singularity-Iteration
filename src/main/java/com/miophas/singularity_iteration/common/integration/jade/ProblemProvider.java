package com.miophas.singularity_iteration.common.integration.jade;

import com.miophas.singularity_iteration.common.energy.MachineDiagnosis;
import com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider;
import com.miophas.singularity_iteration.core.api.machine.IJadeDisplayDelegate;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.StreamServerDataProvider;

/**
 * 0.1.11.446: why a machine stands, in the words of its window ({@link MachineDiagnosis}): the most urgent reason, and with the
 * details key all of them and what to do. The miners say more by themselves ({@link MinerProvider}). This is the server's half; the
 * lines are drawn by {@code client.integration.jade.ProblemTooltip}, so that a dedicated server never loads client code.
 */
public enum ProblemProvider implements StreamServerDataProvider<BlockAccessor, MachineDiagnosis.Answer> {
    INSTANCE;

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "problem");

    @Override
    public @Nullable MachineDiagnosis.Answer streamData(BlockAccessor accessor) {
        var be = accessor.getBlockEntity();
        if (!(accessor.getLevel() instanceof ServerLevel level) || !(be instanceof StatefulBlockEntity) || be instanceof MinerStateProvider) return null;
        // a part of a structure shows its core
        if (be instanceof IJadeDisplayDelegate part && part.getJadeDisplayTarget() instanceof StatefulBlockEntity core) be = core;
        var answer = MachineDiagnosis.of(level, be.getBlockPos());
        return answer == null || answer.problems().isEmpty() && answer.power() == null && answer.run() == null ? null : answer;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, MachineDiagnosis.Answer> streamCodec() { return MachineDiagnosis.Answer.CODEC; }

    @Override
    public ResourceLocation getUid() { return ID; }
}
