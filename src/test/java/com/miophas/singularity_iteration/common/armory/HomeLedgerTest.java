// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

/** 0.1.11.469 (KINESIS): two things of one model are two things, and each of them finds its own place again. */
class HomeLedgerTest {
    private static final int HEAD = ArmoryPiece.HEAD.ordinal(), HAND = ArmoryPiece.MAINHAND.ordinal(), OFF = ArmoryPiece.OFFHAND.ordinal();
    private static final String HELMET = "mio_icif:quantum_helmet", DRILL = "mio_icif:drill";

    private static int set(HomeLedger.Home home) { return home == null ? -1 : home.set(); }

    @Test
    void twoOfOneModelAreNotMixedUp() {
        HomeLedger l = HomeLedger.EMPTY.came(HAND, 1, DRILL, 11).came(HAND, 4, DRILL, 44);
        assertEquals(1, set(l.find(HAND, DRILL, 11)), "the first one is in the pack now and still from suit 1");
        assertEquals(4, set(l.find(HAND, DRILL, 44)));
        l = l.gone(HAND, DRILL, 44);
        assertEquals(1, set(l.find(HAND, DRILL, 11)), "the other one went, not this one");
        assertNull(l.find(HAND, DRILL, 44));
        assertNull(l.find(HAND, DRILL, 0), "a third drill, from a chest, has no place there");
        l = HomeLedger.EMPTY.came(HEAD, 0, HELMET, 1).came(HEAD, 5, HELMET, 2);
        assertEquals(0, set(l.find(HEAD, HELMET, 1)), "the helmet that was taken off by hand");
        assertEquals(5, set(l.find(HEAD, HELMET, 2)));
    }

    /** The number says who it is: another hand, and another item made of it at the smithing table, do not change that. */
    @Test
    void itIsKnownInTheOtherHand() {
        HomeLedger l = HomeLedger.EMPTY.came(HAND, 3, DRILL, 7).came(OFF, 2, "mio_icif:shield", 8);
        assertEquals(new HomeLedger.Home(HAND, 3, DRILL, 7), l.find(OFF, DRILL, 7));
        assertEquals(ArmoryPiece.MAINHAND, l.find(OFF, DRILL, 7).at(), "its place is the one for the main hand");
        assertEquals(3, set(l.find(HAND, "mio_icif:better_drill", 7)));
        assertNull(l.gone(OFF, DRILL, 7).find(HAND, DRILL, 7));
    }

    /** A copy carries the number too. Whichever of the two goes home first has the place; after that nobody has it. */
    @Test
    void aCopyGetsNoSecondPlace() {
        HomeLedger l = HomeLedger.EMPTY.came(HAND, 3, DRILL, 7);
        HomeLedger after = l.gone(HAND, DRILL, 7);
        assertNull(after.find(HAND, DRILL, 7));
        assertSame(after, after.gone(HAND, DRILL, 7), "the copy comes: nothing is left to give back");
        HomeLedger again = after.came(HAND, 3, DRILL, 9);
        assertNull(again.find(HAND, DRILL, 7), "it was called again under a new number: the copy has nothing of that");
        assertEquals(1, again.homes().size());
    }

    /** What died with the player, was thrown away or given to somebody else has a number that his ledger does not know. */
    @Test
    void itHasNoPlaceWithSomebodyElse() {
        HomeLedger mine = HomeLedger.EMPTY.came(HEAD, 1, HELMET, 5), theirs = HomeLedger.EMPTY.came(HEAD, 2, HELMET, 6);
        assertNull(theirs.find(HEAD, HELMET, 5));
        assertSame(theirs, theirs.gone(HEAD, HELMET, 5), "and takes nobody else's away");
        assertEquals(1, set(mine.find(HEAD, HELMET, 5)), "given back, it is known again");
    }

    /** The same thing comes again under the number it had, as when it did not fit in: one place, not two. */
    @Test
    void oneThingHasOnePlace() {
        HomeLedger l = HomeLedger.EMPTY.came(HAND, 3, DRILL, 7).came(HAND, 3, DRILL, 7).came(OFF, 2, DRILL, 7);
        assertEquals(1, l.homes().size());
        assertEquals(2, set(l.find(HAND, DRILL, 7)));
    }

    /** A save from before has no numbers: what it says is read as it was meant, next to what has one. */
    @Test
    void aSaveFromBeforeIsRead() {
        String saved = "[{piece:%d,set:2,item:'%s'},{piece:%d,set:5,item:'%s'}]".formatted(HEAD, HELMET, HAND, DRILL).replace('\'', '"');
        HomeLedger l = HomeLedger.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(saved)).getOrThrow();
        assertEquals(2, l.of(HEAD, HELMET));
        assertEquals(5, l.of(HAND, DRILL));
        assertEquals(0, l.homes().get(0).number());
        l = l.came(HAND, 1, DRILL, 9);
        assertEquals(5, l.of(HAND, DRILL), "the old one has no number and is known by its kind");
        assertEquals(1, set(l.find(HAND, DRILL, 9)));
        l = l.came(HEAD, 4, HELMET, 10);
        assertEquals(-1, l.of(HEAD, HELMET), "the head wears one: what it wore went home");
        assertEquals(4, set(l.find(HEAD, HELMET, 10)));
    }

    @Test
    void theNumbersAreSaved() {
        HomeLedger l = HomeLedger.EMPTY.came(HEAD, 2, HELMET, Long.MIN_VALUE).came(HAND, 5, DRILL, Long.MAX_VALUE).came(OFF, 1, "minecraft:torch", 0);
        assertEquals(l, HomeLedger.CODEC.parse(NbtOps.INSTANCE, HomeLedger.CODEC.encodeStart(NbtOps.INSTANCE, l).getOrThrow()).getOrThrow());
        var json = HomeLedger.CODEC.encodeStart(JsonOps.INSTANCE, l).getOrThrow().getAsJsonArray();
        assertFalse(json.get(0).getAsJsonObject().has("number"), "what has none is written as before");
    }

    /** All thirty-six places at once: nothing that came from the Armory is forgotten while something else of it is out. */
    @Test
    void everyPlaceIsKnownAtOnce() {
        HomeLedger l = HomeLedger.EMPTY;
        long n = 0;
        for (int s = 0; s < mio_icif_armory.SETS; s++) for (ArmoryPiece p : ArmoryPiece.VALUES) l = l.came(p.ordinal(), s, "a:same", ++n);
        assertEquals(mio_icif_armory.SETS * ArmoryPiece.VALUES.length, l.homes().size());
        n = 0;
        for (int s = 0; s < mio_icif_armory.SETS; s++) for (ArmoryPiece p : ArmoryPiece.VALUES) assertEquals(s, set(l.find(p.ordinal(), "a:same", ++n)));
    }

    /** What stacks carries no number, or it would not stack any more. */
    @Test
    void onlyWhatNeverStacksIsNumbered() {
        assertTrue(HomeTag.numbered(1, 1));
        assertFalse(HomeTag.numbered(64, 64), "torches");
        assertFalse(HomeTag.numbered(1, 16), "a kind that stacks as soon as it is charged alike");
        Set<Long> seen = new HashSet<>();
        for (int i = 0; i < 10_000; i++) {
            long n = HomeTag.draw();
            assertNotEquals(0, n);
            assertTrue(seen.add(n), "twice");
        }
    }

    @Test
    void theNumberLiesBesideWhatElseIsThere() {
        CompoundTag data = new CompoundTag();
        assertEquals(0, HomeTag.read(data));
        data.putLong("mio_icif_repair_until", 77);
        data.putLong(HomeTag.KEY, -5);
        assertEquals(-5, HomeTag.read(data));
        assertEquals(77, data.getLong("mio_icif_repair_until"));
    }
}
