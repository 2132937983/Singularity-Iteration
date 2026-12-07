// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing.scanner;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * 0.1.11.260: one level of a price, as the Scanner's window shows it: where the price comes from and what it is made of.
 * {@link ScannerDetails} makes it on the server. All prices are in buckets of UU-matter.
 *
 * @param price      what a copy costs (an item in the Scanner) or what it counts as an input; of 1000 mB of a fluid; 0: none
 * @param calculated what the recipes give now, when the Replicator takes another price (a saved one); else 0
 * @param recipeCost for a {@link Kind#MINIMUM}: what its recipes would cost; else 0
 * @param copyable   whether the Replicator can copy it
 * @param copyEu     the EU of a copy; 0 for an input
 * @param maker      the machine of the recipe, or of one that cannot be read; empty when there is none
 * @param outputs    how many the recipe makes: the rows, {@code euCost} and {@code fee} are for all of them
 * @param eu         the EU of the recipe, and {@code euCost} what it costs
 * @param fee        the fixed cost of the recipe
 * @param rows       the inputs; for {@link Kind#MISSING} those without a price, at a cost of 0
 */
public record ScannerDetail(Kind kind, Target target, double price, double calculated, double recipeCost, boolean copyable, long copyEu,
                            Component maker, int outputs, long eu, double euCost, double fee, List<Row> rows) {
    public static final int MAX_ROWS = 81;

    public enum Kind {
        /** From the published prices. */
        FIXED,
        RECIPE,
        /** A written price that is above the cost of the recipes (if there are any). */
        MINIMUM,
        /** The lowest published price of the same material. */
        SAME_MATERIAL,
        ESTIMATE,
        FLUID,
        /** A saved price that cannot be worked out any more. */
        SAVED,
        // without a price:
        /** Recipes need something without a price. */
        MISSING,
        /** Recipes lead back to the item itself, without a start. */
        LOOP,
        /** Only recipes the Scanner cannot read. */
        UNREADABLE,
        NO_RECIPE,
        /** The price table does not allow it. */
        DENIED,
        HOLDS_FLUID,
        NEVER,
        /** An excluded mod, or a creative-only item. */
        EXCLUDED;

        public boolean priced() { return ordinal() <= SAVED.ordinal(); }
    }

    /** An item, or a fluid (its amount does not count). */
    public record Target(ItemStack item, FluidStack fluid) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Target> CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, Target::item, FluidStack.OPTIONAL_STREAM_CODEC, Target::fluid, Target::new);

        public boolean isFluid() { return !fluid.isEmpty(); }
        public Component name() { return isFluid() ? fluid.getHoverName() : item.getHoverName(); }
    }

    /**
     * @param count   items, or times 1000 mB of a fluid
     * @param returns whether the recipe gives a container back, whose price {@code cost} does not include
     */
    public record Row(Target target, int count, double cost, boolean returns) {}

    public static final StreamCodec<RegistryFriendlyByteBuf, ScannerDetail> CODEC = StreamCodec.of(
        (buf, d) -> {
            buf.writeEnum(d.kind);
            Target.CODEC.encode(buf, d.target);
            buf.writeDouble(d.price);
            buf.writeDouble(d.calculated);
            buf.writeDouble(d.recipeCost);
            buf.writeBoolean(d.copyable);
            buf.writeVarLong(d.copyEu);
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, d.maker);
            buf.writeVarInt(d.outputs);
            buf.writeVarLong(d.eu);
            buf.writeDouble(d.euCost);
            buf.writeDouble(d.fee);
            int n = Math.min(MAX_ROWS, d.rows.size());
            buf.writeByte(n);
            for (Row row : d.rows.subList(0, n)) {
                Target.CODEC.encode(buf, row.target);
                buf.writeVarInt(row.count);
                buf.writeDouble(row.cost);
                buf.writeBoolean(row.returns);
            }
        },
        buf -> {
            Kind kind = buf.readEnum(Kind.class);
            Target target = Target.CODEC.decode(buf);
            double price = buf.readDouble(), calculated = buf.readDouble(), recipeCost = buf.readDouble();
            boolean copyable = buf.readBoolean();
            long copyEu = buf.readVarLong();
            Component maker = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
            int outputs = buf.readVarInt();
            long eu = buf.readVarLong();
            double euCost = buf.readDouble(), fee = buf.readDouble();
            int n = Math.min(MAX_ROWS, buf.readUnsignedByte());
            List<Row> rows = new ArrayList<>(n);
            for (int i = 0; i < n; i++) rows.add(new Row(Target.CODEC.decode(buf), buf.readVarInt(), buf.readDouble(), buf.readBoolean()));
            return new ScannerDetail(kind, target, price, calculated, recipeCost, copyable, copyEu, maker, outputs, eu, euCost, fee, List.copyOf(rows));
        });

    /** The cost of the recipe for everything it makes. */
    public double total() {
        double sum = euCost + fee;
        for (Row row : rows) sum += row.cost;
        return sum;
    }
}
