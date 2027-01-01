// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;

/**
 * 0.1.11.466: which suit of the Armory each thing that a player got from it belongs to. A suit that is called in exchange for another one
 * took its place in the Armory before, and after a few calls every suit stood somewhere else, under the name of another one. Now each
 * piece finds its way back to its own place, and the six suits stay what the player made of them.
 */
public record HomeLedger(List<Home> homes) {
    /** {@code piece}: the number of the {@link ArmoryPiece}; {@code item}: the id of what came. */
    public record Home(int piece, int set, String item) {
        static final Codec<Home> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("piece").forGetter(Home::piece),
            Codec.INT.fieldOf("set").forGetter(Home::set),
            Codec.STRING.fieldOf("item").forGetter(Home::item)
        ).apply(i, Home::new));
    }

    /** A tool that the player put away stays known for a while; the oldest is forgotten first. */
    static final int MOST = 12;
    public static final HomeLedger EMPTY = new HomeLedger(List.of());
    static final Codec<HomeLedger> CODEC = Home.CODEC.listOf().xmap(HomeLedger::new, HomeLedger::homes);

    public HomeLedger {
        homes = List.copyOf(homes.size() > MOST ? homes.subList(0, MOST) : homes);
    }

    private static boolean armor(int piece) { return ArmoryPiece.VALUES[Math.floorMod(piece, ArmoryPiece.VALUES.length)].isArmor(); }

    /** The suit that {@code item} at {@code piece} came from, or -1: it is not from the Armory. */
    public int of(int piece, String item) {
        for (Home h : homes) if (h.piece == piece && h.item.equals(item)) return h.set;
        return -1;
    }

    /** {@code item} of suit {@code set} is worn at {@code piece} now. A body part wears one piece, but the pack holds more than one tool. */
    public HomeLedger came(int piece, int set, String item) {
        List<Home> next = new ArrayList<>();
        next.add(new Home(piece, set, item));
        for (Home h : homes) if (h.piece != piece || !armor(piece) && !h.item.equals(item)) next.add(h);
        return new HomeLedger(next);
    }

    /** It went home. */
    public HomeLedger gone(int piece, String item) {
        List<Home> next = new ArrayList<>(homes);
        next.removeIf(h -> h.piece == piece && h.item.equals(item));
        return next.size() == homes.size() ? this : new HomeLedger(next);
    }
}
