package com.miophas.singularity_iteration.common.client.integration.jade;

import com.miophas.singularity_iteration.common.client.diagnosis.ProblemText;
import com.miophas.singularity_iteration.common.client.energy.PowerReasonText;
import com.miophas.singularity_iteration.common.energy.MachineDiagnosis;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import com.miophas.singularity_iteration.common.integration.jade.ProblemProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Why a machine stands, as Jade shows it: the client's half of {@link ProblemProvider} (0.1.11.447: apart from the server's). */
enum ProblemTooltip implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        MachineDiagnosis.Answer answer = ProblemProvider.INSTANCE.decodeFromData(accessor).orElse(null);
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
    public ResourceLocation getUid() { return ProblemProvider.ID; }
}
