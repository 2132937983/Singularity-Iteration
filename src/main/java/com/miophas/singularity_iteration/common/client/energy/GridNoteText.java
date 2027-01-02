// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.energy;

import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.GridNote;
import com.miophas.singularity_iteration.common.client.screen.panel.PanelStyle;
import com.miophas.singularity_iteration.common.util.Quantity;
import java.util.Locale;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** 0.1.11.474: the words and colours of a {@link GridNote}: what is so, and what to do about it. */
public final class GridNoteText {
    private GridNoteText() {}

    private static final String K = "gui.mio_icif.grid_panel.note.";

    public static int colour(GridNote note) {
        return switch (note.kind().group) { case RISK -> PanelStyle.BAD; case LIMIT -> PanelStyle.WARN; case ADVICE -> PanelStyle.ACCENT; };
    }

    /** What is so, with its numbers. */
    public static Component line(GridNote n) {
        Component block = name(n.block());
        String value = rate(n.value()), limit = rate(n.limit());
        return switch (n.kind()) {
            case LOUD_CABLE, LOUD_MACHINE -> text(n, block, Quantity.compact(n.value()), Quantity.compact(n.limit()));
            case TURNED -> text(n);
            case TRANSFORMER_FULL, STORAGE_RATE -> text(n, block, value, limit);
            case BREAKER_NEAR -> text(n, value, limit);
            case ADD_GENERATORS -> n.count() > 0 ? text(n, n.count(), block, value) : Component.translatable(K + "add_generators_any", value);
            case ADD_TRANSFORMERS, ADD_STORES -> n.block().isEmpty() ? text(n.kind() == GridNote.Kind.ADD_STORES ? "storage_rate_any" : "transformer_full_any", value) : text(n, n.count(), block, value);
            case LIVES_ON_STORAGE -> n.limit() >= 0 ? text(n, value, Quantity.duration(n.limit())) : Component.translatable(K + "lives_on_storage_any", value);
            case STORE_MORE -> text(n, Quantity.compact(n.value()), Quantity.compact(n.limit()));
            case LESS_LOSS -> text(n, value, Quantity.percent(n.limit()));
            case ROOM -> text(n, value, n.count(), block);
        };
    }

    /** What to do, or where the number comes from. */
    public static Component fix(GridNote n) {
        String key = K + n.kind().name().toLowerCase(Locale.ROOT) + ".fix";
        return switch (n.kind()) {
            case ADD_GENERATORS -> n.count() > 0 ? Component.translatable(key, rate(n.limit())) : Component.translatable(K + "add_generators_any.fix");
            case ROOM -> Component.translatable(key, rate(n.limit()));
            case STORE_MORE -> Component.translatable(key, Quantity.compact(n.value()));
            default -> Component.translatable(key);
        };
    }

    private static Component text(GridNote n, Object... with) { return text(n.kind().name().toLowerCase(Locale.ROOT), with); }
    private static Component text(String key, Object... with) { return Component.translatable(K + key, with); }

    /** The name of a block by its id; empty for none. */
    public static Component name(String block) {
        var id = ResourceLocation.tryParse(block);
        return block.isEmpty() || id == null ? Component.empty() : Component.translatable(Util.makeDescriptionId("block", id));
    }

    private static String rate(double eu) { return Quantity.compact(eu) + " EU/t"; }
}
