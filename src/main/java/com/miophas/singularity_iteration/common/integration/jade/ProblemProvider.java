package com.miophas.singularity_iteration.common.integration.jade;

import com.miophas.singularity_iteration.common.client.diagnosis.ProblemText;
import com.miophas.singularity_iteration.common.client.energy.PowerReasonText;
import com.miophas.singularity_iteration.common.energy.MachineDiagnosis;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider;
import com.miophas.singularity_iteration.core.api.machine.IJadeDisplayDelegate;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.config.IPluginConfig;

/**
 * 0.1.11.446: why a machine stands, in the words of its window ({@link MachineDiagnosis}): the most urgent reason, and with the
 * details key all of them and what to do. The miners say more by themselves ({@link MinerProvider}).
 */
public enum ProblemProvider implements IBlockComponentProvider, StreamServerDataProvider<BlockAccessor, MachineDiagnosis.Answer> {
    INSTANCE;

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "problem");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        MachineDiagnosis.Answer answer = decodeFromData(accessor).orElse(null);
        if (answer == null) return;
        var entries = ProblemText.entries(answer);
        if (entries.isEmpty()) {   // the supply is fine: the reading
            PowerDiagnosis.Result power = answer.power();
            if (power == null || power.reason() == PowerDiagnosis.Reason.MEASURING) return;
            var line = PowerReasonText.line(power);
            if (power.reason() == PowerDiagnosis.Reason.OK) line.append(" · " + PowerReasonText.eu(power.got()) + " EU/t");
            tooltip.add(line.withColor(PowerReasonText.color(power) & 0xFFFFFF));
            return;
        }
        if (accessor.showDetails()) {
            for (Component line : ProblemText.tooltip(entries)) tooltip.add(line);
            return;
        }
        var main = entries.getFirst();
        tooltip.add(main.line().copy().withStyle(ProblemText.format(main.severity())));
        if (entries.size() > 1) tooltip.append(Component.literal(" (+" + (entries.size() - 1) + ")").withStyle(ProblemText.format(main.severity())));
    }

    @Override
    public @Nullable MachineDiagnosis.Answer streamData(BlockAccessor accessor) {
        var be = accessor.getBlockEntity();
        if (!(accessor.getLevel() instanceof ServerLevel level) || !(be instanceof StatefulBlockEntity) || be instanceof MinerStateProvider) return null;
        // a part of a structure shows its core
        if (be instanceof IJadeDisplayDelegate part && part.getJadeDisplayTarget() instanceof StatefulBlockEntity core) be = core;
        var answer = MachineDiagnosis.of(level, be.getBlockPos());
        return answer == null || answer.problems().isEmpty() && answer.power() == null ? null : answer;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, MachineDiagnosis.Answer> streamCodec() { return MachineDiagnosis.Answer.CODEC; }

    @Override
    public ResourceLocation getUid() { return ID; }
}
