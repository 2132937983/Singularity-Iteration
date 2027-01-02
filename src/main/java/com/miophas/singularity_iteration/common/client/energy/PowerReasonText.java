package com.miophas.singularity_iteration.common.client.energy;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.screen.SiGuiTheme;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/** 0.1.11.277: the words and colours of a {@link PowerDiagnosis.Result}, for {@code ProblemText} and the energy terminal. */
public final class PowerReasonText {
    private PowerReasonText() {}

    private static final String K = "gui.mio_icif.power.";

    /** The status colour: green fine, grey off, amber short, red fault. */
    public static int color(PowerDiagnosis.Result r) {
        return switch (r.reason().severity) {
            case FINE -> r.reason() == PowerDiagnosis.Reason.OK ? SiGuiTheme.GOOD : SiGuiTheme.LED_OFF;
            case OFF -> SiGuiTheme.LED_OFF;
            case SHORT -> SiGuiTheme.WARN;
            case FAULT -> SiGuiTheme.BAD;
        };
    }

    private static ChatFormatting format(PowerDiagnosis.Result r) {
        return switch (r.reason().severity) {
            case FINE -> r.reason() == PowerDiagnosis.Reason.OK ? ChatFormatting.GREEN : ChatFormatting.GRAY;
            case OFF -> ChatFormatting.YELLOW;
            case SHORT -> ChatFormatting.GOLD;
            case FAULT -> ChatFormatting.RED;
        };
    }

    /** The one-line answer ("Not enough power", "Line open: breaker tripped"). */
    public static MutableComponent headline(PowerDiagnosis.Result r) {
        String key = K + "reason." + r.reason().name().toLowerCase(Locale.ROOT);
        if (r.reason() == PowerDiagnosis.Reason.LINE_OPEN) return Component.translatable(key, Component.translatable(K + "open." + r.detail()));
        return Component.translatable(key);
    }

    /** 0.1.11.455: the reason alone, for many machines at once. */
    public static MutableComponent reason(PowerDiagnosis.Reason reason) {
        return Component.translatable(K + "reason." + reason.name().toLowerCase(Locale.ROOT), "…");
    }

    /** The headline with the numbers when they say something ("Not enough power · 2.1 / 6 EU/t"). */
    public static MutableComponent line(PowerDiagnosis.Result r) {
        MutableComponent c = headline(r);
        if (r.reason().severity == PowerDiagnosis.Severity.SHORT && r.reason() != PowerDiagnosis.Reason.SOURCES_IDLE && r.wanted() > 0)
            c = c.copy().append(" · " + eu(r.got()) + " / " + eu(r.wanted()) + " EU/t");
        return c;
    }

    /** The full tooltip: headline, numbers, sources, where, and what to do. */
    public static List<Component> lines(PowerDiagnosis.Result r) {
        List<Component> out = new ArrayList<>();
        out.add(headline(r).withStyle(format(r)));
        var reason = r.reason();
        if (reason != PowerDiagnosis.Reason.MEASURING && reason != PowerDiagnosis.Reason.NOT_CONNECTED && reason != PowerDiagnosis.Reason.LEFT_OUT) {
            out.add((r.wanted() > 0 && reason != PowerDiagnosis.Reason.FULL
                ? Component.translatable(K + "got", eu(r.got()), eu(r.wanted()))
                : Component.translatable(K + "got_only", eu(r.got()))).withStyle(ChatFormatting.GRAY));
        }
        if (r.generators() + r.storages() > 0 && reason != PowerDiagnosis.Reason.NOT_CONNECTED)
            out.add(Component.translatable(K + "sources", r.generators(), r.storages()).withStyle(ChatFormatting.GRAY));
        if (reason == PowerDiagnosis.Reason.SOURCES_IDLE || reason == PowerDiagnosis.Reason.SHORT) {
            if (r.idleGenerators() > 0) out.add(Component.translatable(K + "idle_generators", r.idleGenerators()).withStyle(ChatFormatting.GRAY));
            if (r.emptyStorages() > 0) out.add(Component.translatable(K + "empty_storages", r.emptyStorages()).withStyle(ChatFormatting.GRAY));
            if (r.off() > 0) out.add(Component.translatable(K + "off_sources", r.off()).withStyle(ChatFormatting.YELLOW));
            for (var idle : r.idle()) {
                var block = BuiltInRegistries.BLOCK.get(ResourceLocation.tryParse(idle.block()));
                out.add(Component.translatable(K + "idle_item", block.getName(), idle.count()).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        if (reason == PowerDiagnosis.Reason.LINE_OPEN || reason == PowerDiagnosis.Reason.TRANSFORMER_FULL
                || reason == PowerDiagnosis.Reason.STORAGE_RATE || reason == PowerDiagnosis.Reason.TRANSFORMER_TURNED)
            out.add(Component.translatable(K + "at", r.at().getX(), r.at().getY(), r.at().getZ()).withStyle(ChatFormatting.GRAY));
        String hint = switch (reason) {
            case OK -> null;
            case LINE_OPEN -> "hint.line_open." + r.detail();
            case SOURCES_IDLE -> r.off() > 0 ? "hint.sources_off" : "hint.sources_idle";
            default -> "hint." + reason.name().toLowerCase(Locale.ROOT);
        };
        if (hint != null) {
            Component h = reason == PowerDiagnosis.Reason.OUTRANKED
                ? Component.translatable(K + hint, Component.translatable("gui.mio_icif.grid_panel.priority." + Math.max(0, Math.min(2, r.detail()))))
                : Component.translatable(K + hint);
            out.add(h.copy().withStyle(ChatFormatting.DARK_AQUA));
        }
        return out;
    }

    /** EU/t with one decimal below 100, whole above. */
    public static String eu(double v) {
        return Quantity.exact(Math.max(0, v), v < 100 ? 1 : 0);
    }
}
