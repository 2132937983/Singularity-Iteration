package com.miophas.singularity_iteration.common.client.tooltip;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.item.IBatteryItem;
import com.miophas.singularity_iteration.core.api.item.IElectricArmorItem;
import com.miophas.singularity_iteration.core.api.item.IElectricToolItem;
import com.miophas.singularity_iteration.core.api.item.IEnergyPackItem;
import com.miophas.singularity_iteration.core.api.item.TechnicalItem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.runtime.diagnostics.QuietFailures;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;

/** 0.1.11.446: the technical data of the blocks ({@link SpecSheet}) and their words, for the tooltip and the handbook. */
public final class SpecText {
    private SpecText() {}

    private static final String K = "spec.mio_icif.";
    /** A new block entity is asked again after this time, because the server configuration can change a figure. */
    private static final long KEPT_MS = 10_000;

    private record Known(SpecSheet sheet, long at) {}

    private static final Map<Block, Known> SHEETS = ClientState.perLevel(new IdentityHashMap<>());

    /** The data of {@code block} as it is new; empty for a block that has none. */
    public static SpecSheet of(Block block) {
        long now = System.currentTimeMillis();
        Known known = SHEETS.get(block);
        if (known != null && now - known.at() < KEPT_MS) return known.sheet();
        SpecSheet sheet = new SpecSheet();
        try {
            if (block instanceof EntityBlock entity && entity.newBlockEntity(BlockPos.ZERO, block.defaultBlockState()) instanceof StatefulBlockEntity machine)
                sheet = machine.specSheet();
        } catch (RuntimeException e) {
            QuietFailures.report("spec-sheet", "Technical data of " + block, e);
        }
        SHEETS.put(block, new Known(sheet, now));
        return sheet;
    }

    /** The data of what {@code stack} is: of its block, or of the item itself. */
    public static SpecSheet of(ItemStack stack) {
        if (stack.getItem() instanceof BlockItem item) return of(item.getBlock());
        SpecSheet sheet = new SpecSheet();
        if (stack.getItem() instanceof TechnicalItem item) item.specs(stack, sheet);
        // what gives its charge to other items is chosen by its rate; a tool or a suit only takes charge
        if (stack.getItem() instanceof IBatteryItem battery && (battery instanceof IEnergyPackItem || !(battery instanceof IElectricToolItem || battery instanceof IElectricArmorItem))
            && battery.getChargeRate(stack) > 0) sheet.main(K + "transfer", battery.getChargeRate(stack), SpecSheet.Unit.EU_PER_TICK);
        return sheet;
    }

    /** "Use while working" */
    public static MutableComponent name(SpecSheet.Row row) { return Component.translatable(row.key()); }

    /** "2 EU/t, varies by recipe", "LV (32 EU packets)" */
    public static Component value(SpecSheet.Row row) {
        if (row.words() != null) return row.words();
        Component plain = row.tier() != null ? tier(row.tier()) : Component.literal(number(row.value(), row.unit()));
        return switch (row.sense()) {
            case EXACTLY -> plain;
            case UP_TO -> Component.translatable(K + "up_to", plain);
            case FROM -> Component.translatable(K + "from", plain);
            case BY_RECIPE -> Component.translatable(K + "by_recipe", plain);
        };
    }

    /** "Use while working: 2 EU/t" */
    public static MutableComponent line(SpecSheet.Row row) {
        return Component.translatable(K + "row", name(row), value(row).copy().withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GRAY);
    }

    public static Component tier(ICableTier tier) {
        return tier.getPowerRating() >= Long.MAX_VALUE / 2 ? Component.translatable(K + "tier.any")
            : Component.translatable(K + "tier", tier.getDisplayName(), Quantity.exact(tier.getPowerRating()));
    }

    static String number(double v, SpecSheet.Unit unit) {
        if (unit == SpecSheet.Unit.TICKS) return Quantity.ticks(v);
        if (unit == SpecSheet.Unit.PERCENT) return Quantity.finePercent(v, 1);
        String text = v >= Long.MAX_VALUE / 2.0 ? Quantity.ENDLESS : Quantity.exact(v, Math.abs(v) < 100 ? 2 : 0);
        return text + switch (unit) {
            case COUNT, TICKS, PERCENT -> "";
            case EU -> " EU";
            case EU_PER_TICK -> " EU/t";
            case HU -> " HU";
            case HU_PER_TICK -> " HU/t";
            case HU_PER_SECOND -> " HU/s";
            case KU -> " KU";
            case KU_PER_TICK -> " KU/t";
            case MILLIBUCKETS -> " mB";
            case MILLIBUCKETS_PER_TICK -> " mB/t";
            case CELSIUS -> " °C";
            case BLOCKS -> " m";
            case BAR -> " bar";
            case WATTS_PER_SQUARE_METRE -> " W/m²";
        };
    }
}
