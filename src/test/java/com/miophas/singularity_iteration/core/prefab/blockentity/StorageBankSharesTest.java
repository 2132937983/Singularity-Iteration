package com.miophas.singularity_iteration.core.prefab.blockentity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** 0.1.11.477: how a bank of battery boxes spreads its energy (pure arithmetic, no game). */
class StorageBankSharesTest {
    private static BigInteger[] of(long... values) { return Arrays.stream(values).mapToObj(BigInteger::valueOf).toArray(BigInteger[]::new); }

    private static BigInteger sum(BigInteger[] all) { return Arrays.stream(all).reduce(BigInteger.ZERO, BigInteger::add); }

    /** One box feeds a line for a while, then the line on the other box wants energy too: it gets all of it from its first tick on. */
    @Test
    void aSecondLineStartsToDrawFromABankThatAlreadyGives() {
        long packet = 2048;
        for (long start : new long[] {3_000_000, 200_000}) {
            BigInteger[] held = of(start, 0), room = of(40_000_000, 40_000_000), ready = of(packet, packet);
            long[] got = new long[2];
            for (int tick = 0; tick < 60; tick++) {
                long[] drawn = {Math.min(packet, held[0].longValue()), tick < 20 ? 0 : Math.min(packet, held[1].longValue())};
                for (int i = 0; i < 2; i++) { held[i] = held[i].subtract(BigInteger.valueOf(drawn[i])); got[i] += drawn[i]; }
                if (tick == 20) assertEquals(packet, drawn[1], "the first packet of the second line, with " + start + " EU in the bank");
                var next = StorageBank.shares(sum(held), room, of(drawn[0] * 1024, drawn[1] * 1024), ready);
                if (next != null) held = next;
            }
            assertEquals(start, sum(held).longValue() + got[0] + got[1], "nothing is made or lost");
            if (start > 1_000_000) assertEquals(40 * packet, got[1]);
        }
    }

    /** A nearly empty bank gives its last EU: the boxes that nobody draws from never hold more than half of what is left. */
    @Test
    void anEmptyingBankGivesEverything() {
        BigInteger[] held = of(9_000, 0, 0), room = of(100_000, 100_000, 100_000), ready = of(2048, 2048, 2048);
        for (int tick = 0; tick < 40; tick++) {
            long drawn = Math.min(2048, held[0].longValue());
            held[0] = held[0].subtract(BigInteger.valueOf(drawn));
            var next = StorageBank.shares(sum(held), room, of(1, 0, 0), ready);
            if (next != null) held = next;
        }
        assertEquals(0, sum(held).longValue());
    }

    @Test
    void everyUnitFindsABox() {
        var random = new SplittableRandom(477);
        for (int round = 0; round < 20_000; round++) {
            int n = 1 + random.nextInt(6);
            BigInteger[] room = new BigInteger[n], weight = new BigInteger[n], ready = new BigInteger[n];
            for (int i = 0; i < n; i++) {
                room[i] = BigInteger.valueOf(random.nextLong(1, 1L << 40)).shiftLeft(random.nextInt(50));
                weight[i] = BigInteger.valueOf(random.nextInt(3) == 0 ? 0 : random.nextLong(1, 1L << 30));
                ready[i] = BigInteger.valueOf(random.nextInt(3) == 0 ? 0 : random.nextLong(1, 1L << 30)).shiftLeft(random.nextInt(50));
            }
            BigInteger total = sum(room).multiply(BigInteger.valueOf(random.nextInt(1001))).divide(BigInteger.valueOf(1000));
            var out = StorageBank.shares(total, room, weight, ready);
            if (sum(weight).signum() == 0) { assertNull(out); continue; }
            assertNotNull(out);
            assertEquals(total, sum(out));
            for (int i = 0; i < n; i++) assertTrue(out[i].signum() >= 0 && out[i].compareTo(room[i]) <= 0);
        }
        assertNull(StorageBank.shares(BigInteger.TEN, of(4, 4), of(1, 1), of(0, 0)), "more than the boxes hold stays where it is");
    }
}
