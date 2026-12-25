package com.miophas.singularity_iteration.common.client.diagnosis;

import com.miophas.singularity_iteration.common.client.energy.PowerReasonText;
import com.miophas.singularity_iteration.common.client.screen.SiGuiTheme;
import com.miophas.singularity_iteration.common.energy.MachineDiagnosis;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import com.miophas.singularity_iteration.common.menu.tool.DiagnosisPacket;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Severity;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.446: the words and colours of a {@link MachineDiagnosis.Answer}, and the once-a-second question to the server. */
public final class ProblemText {
    private ProblemText() {}

    private static final String K = "gui.mio_icif.why.";
    /** An answer older than this says nothing about now. */
    private static final long STALE_MS = 3000;
    private static long askedAt;
    private static long askedPos = Long.MIN_VALUE;

    /**
     * One thing to tell the player.
     *
     * @param line what is wrong, with its numbers
     * @param more what to do, and for the supply where it fails
     * @param color of the lamp and the slot frame (ARGB)
     * @param slot the inventory slot of the machine, or -1
     * @param supply it is what the grid says about the supply
     * @param place the block to look at, or null
     */
    public record Entry(Severity severity, Component title, MutableComponent line, List<Component> more, int color, int slot, boolean supply, @Nullable BlockPos place) {
        /** The colour of text on a panel; the lamp colour of "switched off" is too pale to read. */
        public int ink() { return severity == Severity.OFF ? SiGuiTheme.INK : color; }
    }

    /**
     * The last answer for {@code pos}; asks the server again when it is a second old (or about another block). Call each frame
     * while the window or reading is shown. Null before the first answer, or when the answer is too old.
     */
    public static @Nullable MachineDiagnosis.Answer poll(BlockPos pos) {
        long now = System.currentTimeMillis();
        if (askedPos != pos.asLong() || now - askedAt >= 1000) {
            askedPos = pos.asLong();
            askedAt = now;
            try {
                if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(new DiagnosisPacket.Request(pos));
            } catch (RuntimeException ignored) { }
        }
        var answer = DiagnosisPacket.answer(pos);
        return answer == null || now - answer.at() > STALE_MS ? null : answer.answer();
    }

    private static String key(Cause cause) { return K + cause.name().toLowerCase(Locale.ROOT); }

    /** "Output full" */
    public static MutableComponent title(Cause cause) { return Component.translatable(key(cause)); }

    /** What to do about it. */
    public static MutableComponent hint(Cause cause) { return Component.translatable(key(cause) + ".hint"); }

    /** "Not enough fluid: Water · 200 / 1,000 mB" */
    public static MutableComponent line(MachineProblem p) {
        MutableComponent text = p.named() ? Component.translatable(K + "about", title(p.cause()), p.about()) : title(p.cause());
        String amount = amount(p);
        return amount.isEmpty() ? text : text.append(" · " + amount);
    }

    /** "200 / 1,000 mB"; empty when the problem has no numbers. */
    public static String amount(MachineProblem p) {
        if (p.need() <= 0 && p.unit() != Unit.PERCENT) return "";
        return switch (p.unit()) {
            case SECONDS -> Quantity.duration(p.need() - p.have());
            case PERCENT -> Quantity.percent(p.need() > 0 ? p.have() / p.need() : p.have());
            default -> Quantity.exact(p.have(), decimals(p.have())) + " / " + Quantity.exact(p.need(), decimals(p.need())) + unit(p.unit());
        };
    }

    private static int decimals(double v) { return Math.abs(v) < 100 && v != Math.rint(v) ? 1 : 0; }

    private static String unit(Unit unit) {
        return switch (unit) {
            case NONE, ITEMS, SECONDS, PERCENT -> "";
            case MILLIBUCKETS -> " mB";
            case MILLIBUCKETS_PER_TICK -> " mB/t";
            case EU -> " EU";
            case EU_PER_TICK -> " EU/t";
            case HU -> " HU";
            case HU_PER_TICK -> " HU/t";
            case KU -> " KU";
            case KU_PER_TICK -> " KU/t";
            case CELSIUS -> " °C";
            case BLOCKS -> " m";
            case BAR -> " bar";
        };
    }

    /** Red: it needs you. Amber: it waits. Blue: it works, but not at its best. Grey: switched off. */
    public static int color(Severity severity) {
        return switch (severity) {
            case OFF -> SiGuiTheme.LED_OFF;
            case FAULT -> SiGuiTheme.BAD;
            case WAIT -> SiGuiTheme.WARN;
            case NOTE -> SiGuiTheme.ACCENT;
        };
    }

    public static ChatFormatting format(Severity severity) {
        return switch (severity) {
            case OFF -> ChatFormatting.YELLOW;
            case FAULT -> ChatFormatting.RED;
            case WAIT -> ChatFormatting.GOLD;
            case NOTE -> ChatFormatting.AQUA;
        };
    }

    /**
     * All there is to tell, the most urgent first. "Not enough power" gives way to what the grid says about the supply, which
     * also tells why; a supply that is short while the machine still works comes last.
     */
    public static List<Entry> entries(@Nullable MachineDiagnosis.Answer answer) {
        if (answer == null) return List.of();
        List<Entry> out = new ArrayList<>();
        PowerDiagnosis.Result power = answer.power() != null && answer.power().missing() ? answer.power() : null;
        boolean told = false;
        for (MachineProblem p : answer.problems()) {
            if (p.cause() == Cause.NO_POWER && power != null) {
                told = true;
                out.add(supply(power, Severity.FAULT, p.slot()));
            } else out.add(new Entry(p.severity(), title(p.cause()), line(p), List.of(hint(p.cause()).withStyle(ChatFormatting.DARK_AQUA)), color(p.severity()), p.slot(), false, p.place()));
        }
        if (power != null && !told && !answer.has(Cause.REMOTE_OFF)) out.add(supply(power, Severity.WAIT, -1));
        return out;
    }

    private static Entry supply(PowerDiagnosis.Result power, Severity severity, int slot) {
        List<Component> lines = PowerReasonText.lines(power);
        return new Entry(severity, title(Cause.NO_POWER), PowerReasonText.line(power), lines.subList(1, lines.size()), PowerReasonText.color(power), slot, true, null);
    }

    /** The tooltip of {@code entries}: each problem in its colour, what to do under it. */
    public static List<Component> tooltip(List<Entry> entries) {
        List<Component> out = new ArrayList<>();
        for (Entry entry : entries) {
            out.add(entry.line().copy().withStyle(format(entry.severity())));
            out.addAll(entry.more());
        }
        return out;
    }
}
