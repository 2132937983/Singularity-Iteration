// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.armory.Mission.Hand;
import com.miophas.singularity_iteration.common.armory.Mission.Kit;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import com.mojang.serialization.JsonOps;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 0.1.11.466: a suit of the Armory keeps its place, says what it is for, and every piece of it can be called on its own. */
class LoadoutTest {
    private static final int HEAD = ArmoryPiece.HEAD.ordinal(), HAND = ArmoryPiece.MAINHAND.ordinal();

    @Test
    void everyPieceFindsItsOwnSuitAgain() {
        HomeLedger l = HomeLedger.EMPTY.came(HEAD, 2, "a:helmet").came(HAND, 2, "a:drill");
        assertEquals(2, l.of(HEAD, "a:helmet"));
        assertEquals(-1, l.of(HEAD, "b:helmet"), "a helmet from elsewhere has no place there");
        l = l.came(HEAD, 4, "b:helmet");      // the next suit
        assertEquals(4, l.of(HEAD, "b:helmet"));
        assertEquals(-1, l.of(HEAD, "a:helmet"), "the head wears one helmet");
        l = l.came(HAND, 4, "b:rifle");
        assertEquals(2, l.of(HAND, "a:drill"), "the drill is still in the pack and knows its place");
        assertEquals(4, l.of(HAND, "b:rifle"));
        assertEquals(-1, l.gone(HAND, "a:drill").of(HAND, "a:drill"));
        assertTrue(l.gone(HAND, "nothing") == l, "nothing went, nothing changes");
    }

    @Test
    void theLedgerStaysShort() {
        HomeLedger l = HomeLedger.EMPTY;
        for (int i = 0; i < 100; i++) l = l.came(HAND, i % mio_icif_armory.SETS, "a:tool" + i);
        assertEquals(HomeLedger.MOST, l.homes().size());
        assertEquals(99 % mio_icif_armory.SETS, l.of(HAND, "a:tool99"), "the newest is known");
        assertEquals(-1, l.of(HAND, "a:tool0"), "the oldest is forgotten");
    }

    @Test
    void theLedgerIsSaved() {
        HomeLedger l = HomeLedger.EMPTY.came(HEAD, 2, "a:helmet").came(HAND, 5, "a:drill");
        var json = HomeLedger.CODEC.encodeStart(JsonOps.INSTANCE, l).getOrThrow();
        assertEquals(l, HomeLedger.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        assertEquals(HomeLedger.EMPTY, HomeLedger.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("[]")).getOrThrow());
    }

    @Test
    void aSuitSaysWhatItIsFor() {
        assertEquals(Mission.NONE, Mission.of(kit(Hand.EMPTY, Hand.EMPTY, 0, 0, false, false, null)));
        assertEquals(Mission.TOOLS, Mission.of(kit(Hand.MINES, Hand.EMPTY, 0, 0, false, false, null)));
        assertEquals(Mission.MINING, Mission.of(kit(Hand.MINES, Hand.SHIELDS, 4, 20, true, false, Scheme.COMBAT)));
        assertEquals(Mission.BUILDING, Mission.of(kit(Hand.EMPTY, Hand.BUILDS, 4, 20, true, false, Scheme.COMBAT)));
        assertEquals(Mission.EXPLORING, Mission.of(kit(Hand.SURVEYS, Hand.EMPTY, 2, 6, false, false, null)));
        assertEquals(Mission.SKY, Mission.of(kit(Hand.SHOOTS, Hand.EMPTY, 4, 20, true, false, Scheme.COMBAT)));
        assertEquals(Mission.COMBAT, Mission.of(kit(Hand.SHOOTS, Hand.EMPTY, 4, 20, false, false, null)));
        assertEquals(Mission.COMBAT, Mission.of(kit(Hand.STRIKES, Hand.EMPTY, 4, 20, true, false, null)));
        assertEquals(Mission.GUARD, Mission.of(kit(Hand.STRIKES, Hand.SHIELDS, 4, 20, true, false, null)));
        assertEquals(Mission.GUARD, Mission.of(kit(Hand.EMPTY, Hand.EMPTY, 4, 20, false, false, null)));
        assertEquals(Mission.HAZARD, Mission.of(kit(Hand.EMPTY, Hand.OTHER, 4, 4, false, true, null)));
        assertEquals(Mission.MOBILITY, Mission.of(kit(Hand.EMPTY, Hand.EMPTY, 1, 0, true, false, null)));
        assertEquals(Mission.MOBILITY, Mission.of(kit(Hand.EMPTY, Hand.EMPTY, 4, 20, true, false, Scheme.MOBILITY)));
        assertEquals(Mission.ALL_ROUND, Mission.of(kit(Hand.EMPTY, Hand.EMPTY, 4, 20, true, false, Scheme.COMBAT)));
    }

    /** Every combination has an answer, and only an empty place is called empty. */
    @Test
    void noSuitIsWithoutAName() {
        for (Hand main : Hand.values()) for (Hand off : Hand.values()) for (int armor = 0; armor <= 4; armor++) for (int f = 0; f < 4; f++) for (int s = -1; s < Scheme.COUNT; s++) {
            Mission m = Mission.of(kit(main, off, armor, armor * 5, (f & 1) != 0, (f & 2) != 0 && armor == 4, s < 0 ? null : Scheme.VALUES[s]));
            assertEquals(main == Hand.EMPTY && off == Hand.EMPTY && armor == 0, m == Mission.NONE);
        }
    }

    private static Kit kit(Hand main, Hand off, int armor, int plate, boolean flies, boolean sealed, Scheme scheme) { return new Kit(main, off, armor, plate, flies, sealed, scheme); }

    @Test
    void everyCallOfAPieceHasItsOwnNumber() {
        Set<Integer> seen = new HashSet<>();
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            assertEquals(p.ordinal(), ArmoryPieceCall.index(p, -1), "the call of before");
            for (int set = -1; set < mio_icif_armory.SETS; set++) {
                int i = ArmoryPieceCall.index(p, set);
                assertTrue(seen.add(i) && i >= 0, "twice: " + i);
                assertEquals(p, ArmoryPieceCall.piece(i));
                assertEquals(set, ArmoryPieceCall.set(i));
            }
        }
    }
}
