// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.466: which suit of the Armory each thing that a player got from it belongs to. A suit that is called in exchange for another one
 * took its place in the Armory before, and after a few calls every suit stood somewhere else, under the name of another one. Now each
 * piece finds its way back to its own place, and the six suits stay what the player made of them.
 *
 * <p>0.1.11.469 (KINESIS): two helmets of one kind are two helmets. What came gets a number that it carries itself ({@link HomeTag}), and the
 * ledger knows the number: neither its charge, its modules, its enchantments nor the slot it lies in says who it is. The ledger alone
 * gives a place, so a copy of an item, or one in the hands of somebody else, has none once the place is given back. Without a number
 * (0: what stacks, and every entry of a save from before) the kind and the position decide as they did.
 */
public record HomeLedger(List<Home> homes) {
    /** {@code piece}: the number of the {@link ArmoryPiece}; {@code item}: the id of what came; {@code number}: what it carries, 0 nothing. */
    public record Home(int piece, int set, String item, long number) {
        static final Codec<Home> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("piece").forGetter(Home::piece),
            Codec.INT.fieldOf("set").forGetter(Home::set),
            Codec.STRING.fieldOf("item").forGetter(Home::item),
            Codec.LONG.optionalFieldOf("number", 0L).forGetter(Home::number)
        ).apply(i, Home::new));

        /** The position in the suit it has its place at. */
        ArmoryPiece at() { return ArmoryPiece.VALUES[Math.floorMod(piece, ArmoryPiece.VALUES.length)]; }

        private boolean is(int piece, String item, long number) { return this.number == number && (number != 0 || this.piece == piece && this.item.equals(item)); }
    }

    /** One for every place of the Armory. Something that the player put away stays known for a while; the oldest is forgotten first. */
    static final int MOST = 36;
    public static final HomeLedger EMPTY = new HomeLedger(List.of());
    static final Codec<HomeLedger> CODEC = Home.CODEC.listOf().xmap(HomeLedger::new, HomeLedger::homes);

    public HomeLedger {
        homes = List.copyOf(homes.size() > MOST ? homes.subList(0, MOST) : homes);
    }

    private static boolean armor(int piece) { return ArmoryPiece.VALUES[Math.floorMod(piece, ArmoryPiece.VALUES.length)].isArmor(); }

    /** The place of what carries {@code number} ({@code item} at {@code piece} when it is 0), or null: it is not from the Armory. */
    @Nullable
    public Home find(int piece, String item, long number) {
        for (Home h : homes) if (h.is(piece, item, number)) return h;
        return null;
    }

    /** The suit that {@code item} at {@code piece} came from, or -1: it is not from the Armory. For what carries no number. */
    public int of(int piece, String item) {
        Home h = find(piece, item, 0);
        return h == null ? -1 : h.set;
    }

    /**
     * {@code item} of suit {@code set} is at {@code piece} now. What carries a number stays known wherever it lies meanwhile. Without one
     * there is only the position to go by: a body part wears one piece, but the pack holds more than one tool.
     */
    public HomeLedger came(int piece, int set, String item, long number) {
        List<Home> next = new ArrayList<>();
        next.add(new Home(piece, set, item, number));
        for (Home h : homes) {
            boolean replaced = h.number != 0 ? h.number == number : h.piece == piece && (armor(piece) || number == 0 && h.item.equals(item));
            if (!replaced) next.add(h);
        }
        return new HomeLedger(next);
    }

    public HomeLedger came(int piece, int set, String item) { return came(piece, set, item, 0); }

    /** It went home. */
    public HomeLedger gone(int piece, String item, long number) {
        List<Home> next = new ArrayList<>(homes);
        next.removeIf(h -> h.is(piece, item, number));
        return next.size() == homes.size() ? this : new HomeLedger(next);
    }

    public HomeLedger gone(int piece, String item) { return gone(piece, item, 0); }
}
