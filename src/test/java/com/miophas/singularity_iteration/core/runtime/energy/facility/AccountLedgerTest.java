package com.miophas.singularity_iteration.core.runtime.energy.facility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** 0.1.11.473: one account behind many ports: nothing twice, nothing lost, and a fair part for each. */
class AccountLedgerTest {
    private static final class Store implements AccountLedger.Store {
        EnergyAmount held = EnergyAmount.ZERO;
        long capacity, in, out;
        @Override public EnergyAmount held() { return held; }
        @Override public void lend(long amount, long capacity, long maxReceive, long maxExtract) {
            held = EnergyAmount.of(amount); this.capacity = capacity; in = maxReceive; out = maxExtract;
        }
        EnergyAmount take(EnergyAmount eu) { var t = eu.min(held); held = held.subtract(t); return t; }
        EnergyAmount put(EnergyAmount eu) { var t = eu.min(held.roomBelow(capacity)); held = held.add(t); return t; }
    }

    private record Site(AccountLedger account, List<Store> stores, List<AccountLedger.Port> ports) {
        static Site of(long balance, long capacity, int ports, long out, long in) {
            var site = new Site(new AccountLedger(EnergyAmount.of(balance), capacity), new ArrayList<>(), new ArrayList<>());
            for (int i = 0; i < ports; i++) site.port(out, in);
            return site;
        }
        void port(long out, long in) {
            var store = new Store(); var port = new AccountLedger.Port(store);
            port.limits(out, in); account.add(port); stores.add(store); ports.add(port);
        }
        void begin() { account.close(); account.nextTick(); account.open(); }
        void middle() { account.close(); account.open(); }
    }

    @Test
    void tenPortsCannotSpendTheSameEnergyTwice() {
        var site = Site.of(1_000, 10_000, 10, 1_000, 0);
        site.begin();
        long taken = 0;
        for (var store : site.stores) taken += store.take(EnergyAmount.of(1_000)).whole();
        assertEquals(1_000, taken);
        site.account.close();
        assertTrue(site.account.balance().isZero());
    }

    @Test
    void aRichAccountLendsEveryPortItsFullLimit() {
        var site = Site.of(1_000_000, 2_000_000, 30, 32_768, 8_192);
        site.begin();
        for (var port : site.ports) { assertEquals(32_768, port.loan()); assertEquals(8_192, port.room()); }
    }

    /** Random ports, limits, machines, generation, own use, breaks and reloads: the sum is the same to the last unit. */
    @Test
    void nothingIsMadeOrLost() {
        for (int seed = 0; seed < 400; seed++) {
            var random = new Random(seed);
            long scale = seed % 4 == 0 ? Long.MAX_VALUE / 64 : 1L << (4 + random.nextInt(40));
            var site = Site.of(random.nextLong(scale), scale, 1 + random.nextInt(24), 1 + random.nextLong(scale), random.nextLong(scale));
            BigInteger outside = BigInteger.ZERO, start = site.account.balance().units();
            for (int tick = 0; tick < 60; tick++) {
                site.begin();
                for (int half = 0; half < 2; half++) {
                    if (half == 1) site.middle();
                    for (int k = 0; k < 12; k++) {
                        if (site.ports.isEmpty()) break;
                        int p = random.nextInt(site.stores.size());
                        var eu = new EnergyAmount(random.nextLong(scale), random.nextLong(EnergyAmount.UNITS));
                        switch (random.nextInt(5)) {
                            case 0, 1 -> outside = outside.add(site.stores.get(p).take(eu).units());
                            case 2 -> outside = outside.subtract(site.stores.get(p).put(eu).units());
                            case 3 -> outside = outside.subtract(EnergyAmount.of(site.account.generate(eu.whole(), false)).units());
                            default -> outside = outside.add(EnergyAmount.of(site.account.consume(eu.whole(), false)).units());
                        }
                        assertEquals(start, site.account.exactBalance().units().add(outside), "seed " + seed + " tick " + tick);
                    }
                    if (random.nextInt(10) == 0 && !site.ports.isEmpty()) {   // a chunk unloads in the middle of the tick
                        int p = random.nextInt(site.ports.size());
                        site.account.remove(site.ports.remove(p)); site.stores.remove(p);
                    }
                    if (random.nextInt(10) == 0) site.port(1 + random.nextLong(scale), random.nextLong(scale));
                }
            }
            site.account.close();
            assertEquals(start, site.account.balance().units().add(outside), "seed " + seed);
        }
    }

    @Test
    void theLoansNeverExceedTheBalanceNorTheRoomsTheRoom() {
        var random = new Random(5);
        for (int round = 0; round < 20_000; round++) {
            int n = 1 + random.nextInt(40);
            long pool = random.nextInt(4) == 0 ? random.nextInt(50) : random.nextLong(Long.MAX_VALUE);
            long[] limits = random.longs(n, 0, random.nextBoolean() ? 100 : Long.MAX_VALUE).toArray(), wants = random.longs(n, 0, 1 + random.nextLong(Long.MAX_VALUE)).toArray(), out = new long[n];
            AccountLedger.share(pool, limits, wants, out, round);
            BigInteger sum = BigInteger.ZERO, all = BigInteger.ZERO;
            for (int i = 0; i < n; i++) { assertTrue(out[i] >= 0 && out[i] <= limits[i]); sum = sum.add(BigInteger.valueOf(out[i])); all = all.add(BigInteger.valueOf(limits[i])); }
            assertEquals(all.min(BigInteger.valueOf(pool)), sum, "nothing may lie idle while a port could carry it");
        }
    }

    /** One small and three large networks at a generator that is too small: the small one is full, the others share the rest and stay there. */
    @Test
    void whenThereIsNotEnoughThePortsShareByNeed() {
        var site = Site.of(0, 4_000, 4, 5_000, 0);
        long[] needs = {100, 3_000, 3_000, 3_000};
        double[] got = new double[4];
        for (int tick = 0; tick < 100; tick++) {
            site.begin();
            site.account.generate(1_000, false);
            site.middle();
            for (int p = 0; p < 4; p++) { long eu = site.stores.get(p).take(EnergyAmount.of(needs[p])).whole(); if (tick >= 20) got[p] += eu / 80.0; }
        }
        assertEquals(100, got[0], 1);
        for (int p = 1; p < 4; p++) assertEquals(300, got[p], 3);
    }

    @Test
    void aPortThatWakesUpGetsItsShareWithinASecond() {
        var site = Site.of(0, 4_000, 5, 5_000, 0);
        long late = 0;
        for (int tick = 0; tick < 60; tick++) {
            site.begin();
            site.account.generate(1_000, false);
            site.middle();
            for (int p = 0; p < 4; p++) site.stores.get(p).take(EnergyAmount.of(5_000));
            if (tick >= 40) late = site.stores.get(4).take(EnergyAmount.of(5_000)).whole();
        }
        assertEquals(200, late, 2);
    }

    /** A generator hall with no more storage than it makes in one tick still delivers everything. */
    @Test
    void aBufferOfOneTickIsEnough() {
        long perTick = 20_000_000_000L;
        var site = Site.of(0, perTick, 8, 4_000_000_000L, 0);
        EnergyAmount sent = EnergyAmount.ZERO;
        for (int tick = 0; tick < 50; tick++) {
            site.begin();
            assertEquals(perTick, site.account.generate(perTick, false));
            site.middle();
            for (var store : site.stores) sent = sent.add(store.take(EnergyAmount.of(2_500_000_000L)));
        }
        assertEquals(50 * perTick, sent.whole());
    }

    @Test
    void theReserveIsForTheFacilityOnly() {
        var site = Site.of(1_000, 2_000, 3, 1_000, 0);
        site.account.setReserve(400);
        site.begin();
        long taken = 0;
        for (var store : site.stores) taken += store.take(EnergyAmount.of(1_000)).whole();
        assertEquals(600, taken);
        assertEquals(400, site.account.consume(5_000, false));
        assertEquals(0, site.account.exactBalance().whole());
    }

    @Test
    void theFacilityTakesItsOwnNeedBackFromTheLoans() {
        var site = Site.of(1_000, 1_000, 4, 1_000, 0);
        site.begin();
        assertEquals(700, site.account.consume(700, false));
        long taken = 0;
        for (var store : site.stores) taken += store.take(EnergyAmount.of(1_000)).whole();
        assertEquals(300, taken);
    }

    @Test
    void aSmallerCapacityDestroysNothing() {
        var site = Site.of(1_000, 1_000, 2, 100, 100);
        site.account.setCapacity(10);
        site.begin();
        assertEquals(0, site.ports.getFirst().room());
        assertEquals(0, site.account.generate(5, false));
        site.account.close();
        assertEquals(1_000, site.account.balance().whole());
    }

    @Test
    void aHaltedAccountLendsNothingAndKeepsItsBalance() {
        var site = Site.of(1_000, 2_000, 2, 100, 100);
        site.account.halt(true);
        site.begin();
        assertTrue(Arrays.stream(site.ports.toArray(AccountLedger.Port[]::new)).allMatch(p -> p.loan() == 0 && p.room() == 0));
        assertEquals(1_000, site.account.exactBalance().whole());
    }

    @Test
    void aThousandPortsCostLittle() {
        var site = Site.of(1L << 40, 1L << 50, 1_000, 1L << 35, 1L << 35);
        var random = new Random(1);
        long[] use = random.longs(1_000, 0, 1L << 33).toArray();
        for (int warm = 0; warm < 400; warm++) { site.begin(); site.middle(); }
        long start = System.nanoTime();
        for (int tick = 0; tick < 200; tick++) {
            site.begin(); site.account.generate(1L << 39, false); site.middle();
            for (int p = 0; p < use.length; p++) site.stores.get(p).take(EnergyAmount.of(use[p]));
        }
        System.out.printf("1000 ports of one account: %.3f ms a tick%n", (System.nanoTime() - start) / 200 / 1e6);
    }

    /** An FE cable empties its port before the networks settle; what it is lent afterwards it cannot see. That is a wish for more. */
    @Test
    void aPortThatWasEmptyOnceInATickWantsMore() {
        var site = Site.of(100, 1_000, 2, 1_000, 0);
        site.begin();
        long loan = site.ports.get(0).loan();
        assertEquals(loan, site.stores.get(0).take(EnergyAmount.of(1_000)).whole());
        site.account.generate(500, false);
        site.middle();
        assertTrue(site.ports.get(0).loan() > 0);
        site.account.close();
        site.account.nextTick();
        assertTrue(site.ports.get(0).wantsMore());
        assertFalse(site.ports.get(1).wantsMore());
        site.account.open();
    }

    /** An error anywhere in a turn: no store may keep a loan that the account has as well. */
    @Test
    void anErrorInATurnCopiesNothing() {
        for (int broken = 0; broken < 3; broken++) {
            var account = new AccountLedger(EnergyAmount.of(900), 1_000);
            boolean[] fails = new boolean[1];
            var stores = new java.util.ArrayList<Store>();
            for (int p = 0; p < 3; p++) {
                boolean bad = p == broken;
                var store = new Store();
                stores.add(store);
                var port = new AccountLedger.Port(new AccountLedger.Store() {
                    @Override public EnergyAmount held() { return store.held(); }
                    @Override public void lend(long amount, long capacity, long in, long out) {
                        if (bad && fails[0]) { fails[0] = false; throw new IllegalStateException("test"); }
                        store.lend(amount, capacity, in, out);
                    }
                });
                port.limits(200, 50);
                account.add(port);
            }
            account.open();
            stores.get(1).take(EnergyAmount.of(70));
            account.close();
            fails[0] = true;
            assertThrows(IllegalStateException.class, account::open);
            account.shut();
            for (var store : stores) assertTrue(store.held().isZero());
            assertEquals(830, account.balance().whole());
            account.nextTick();
            account.open();
            assertEquals(830, account.exactBalance().whole());
        }
    }

    // ------------------------------------------------------------------ 0.1.11.481: what a tick moved is counted once, whatever happens to the ports and however much it is

    /** Reported on 2027-01-02: a port gives 100 EU and is broken before the tick is over. The account lost 100 EU and nobody was said to have got them. */
    @Test
    void aPortThatLeavesIsStillCountedInItsTick() {
        var site = Site.of(1_000, 1_000, 2, 1_000, 1_000);
        site.begin();
        site.stores.get(0).take(EnergyAmount.of(100));
        site.stores.get(1).take(EnergyAmount.of(30));
        var port = site.ports.get(0);
        site.account.remove(port);
        site.begin();
        assertEquals(130, site.account.gaveLastTick().whole());
        assertEquals(870, site.account.exactBalance().whole());
        site.begin();
        assertEquals(0, site.account.gaveLastTick().whole(), "once");

        site.account.add(port);      // the chunk is loaded again
        site.begin();
        assertEquals(0, site.account.gaveLastTick().whole(), "what it gave then is not given now");
        assertEquals(0, port.gave().whole());
        site.stores.get(0).put(EnergyAmount.of(7));
        site.begin();
        assertEquals(7, site.account.tookLastTick().whole());
        assertEquals(7, port.took().whole());
    }

    @Test
    void aPortThatComesBackInTheSameTickHasOneLimitAndOneCount() {
        var site = Site.of(1_000, 1_000, 1, 100, 0);
        site.begin();
        var store = site.stores.get(0); var port = site.ports.get(0);
        assertEquals(60, store.take(EnergyAmount.of(60)).whole());
        for (int again = 0; again < 5; again++) { site.account.remove(port); site.account.add(port); site.middle(); store.take(EnergyAmount.of(20)); }
        site.begin();
        assertEquals(100, port.gave().whole(), "its limit is for the tick, not for each time it is connected");
        assertEquals(100, site.account.gaveLastTick().whole());
        assertEquals(900, site.account.exactBalance().whole());
    }

    @Test
    void aPortThatGoesToAnotherAccountIsCountedInBoth() {
        var a = Site.of(1_000, 1_000, 1, 100, 0);
        var b = new AccountLedger(EnergyAmount.of(500), 500);
        a.begin();
        var store = a.stores.get(0); var port = a.ports.get(0);
        store.take(EnergyAmount.of(40));
        a.account.remove(port);
        b.add(port); b.open();
        store.take(EnergyAmount.of(9));
        a.begin(); b.close(); b.nextTick();
        assertEquals(40, a.account.gaveLastTick().whole());
        assertEquals(9, b.gaveLastTick().whole());
        assertEquals(9, port.gave().whole());
    }

    /** Ports come, go and come back at any moment; at the end of every tick the account says exactly what went through its stores. */
    @Test
    void everyTickIsReportedToTheLastUnit() {
        for (int seed = 0; seed < 300; seed++) {
            var random = new Random(seed);
            long scale = seed % 3 == 0 ? Long.MAX_VALUE / 2 : 1L << (4 + random.nextInt(40));
            var site = Site.of(random.nextLong(scale), scale, 1 + random.nextInt(8), 1 + random.nextLong(scale), random.nextLong(scale));
            boolean[] in = new boolean[64];
            Arrays.fill(in, true);
            for (int tick = 0; tick < 80; tick++) {
                site.begin();
                BigInteger out = BigInteger.ZERO, back = BigInteger.ZERO;
                for (int k = 0; k < 24; k++) {
                    int p = random.nextInt(site.ports.size());
                    var eu = new EnergyAmount(random.nextLong(scale), random.nextLong(EnergyAmount.UNITS));
                    switch (random.nextInt(8)) {
                        // a port is an input or an output: of one that did both, the account books the difference
                        case 0, 1, 2, 3, 4 -> { if (p % 2 == 0) out = out.add(site.stores.get(p).take(eu).units()); else back = back.add(site.stores.get(p).put(eu).units()); }
                        case 5 -> { if (in[p]) site.account.remove(site.ports.get(p)); else site.account.add(site.ports.get(p)); in[p] = !in[p]; }
                        case 6 -> site.middle();
                        default -> { site.account.generate(eu.whole(), false); site.account.consume(eu.whole() / 2, false); }
                    }
                }
                site.account.close(); site.account.nextTick();
                var most = BigInteger.valueOf(Long.MAX_VALUE).shiftLeft(EnergyAmount.FRACTION_BITS);
                if (out.compareTo(most) < 0) assertEquals(out, site.account.gaveLastTick().units(), "seed " + seed + " tick " + tick);
                else assertEquals(Long.MAX_VALUE, site.account.gaveLastTick().whole());
                if (back.compareTo(most) < 0) assertEquals(back, site.account.tookLastTick().units(), "seed " + seed + " tick " + tick);
                else assertEquals(Long.MAX_VALUE, site.account.tookLastTick().whole());
                site.account.open();
            }
        }
    }

    /** Reported on 2027-01-02: the last call changed the balance and then failed, because the sum of the tick did not fit into a long. */
    @Test
    void whatWasMadeInATickMayBeMoreThanAnAccountHolds() {
        var account = new AccountLedger(EnergyAmount.ZERO, Long.MAX_VALUE);
        assertEquals(Long.MAX_VALUE, account.generate(Long.MAX_VALUE, false));
        assertEquals(1, account.consume(1, false));
        assertEquals(1, account.generate(1, true));
        assertEquals(1, account.generate(1, false));
        assertEquals(Long.MAX_VALUE, account.balance().whole());
        account.nextTick();
        assertEquals(Long.MAX_VALUE, account.generatedLastTick().whole(), "as much as can be said");
        assertEquals(1, account.consumedLastTick().whole());
        account.generate(5, false);
        account.nextTick();
        assertEquals(0, account.generatedLastTick().whole(), "the next tick begins at nothing");
    }

    /** As large as it gets: what is quoted is what happens, nothing fails half way, and the balance is right to the last unit. */
    @Test
    void atTheEndOfTheRangeAQuoteIsKept() {
        for (int seed = 0; seed < 200; seed++) {
            var random = new Random(seed);
            long most = Long.MAX_VALUE - random.nextInt(3);
            var site = Site.of(random.nextLong(most), most, 1 + random.nextInt(4), Long.MAX_VALUE - random.nextInt(2), Long.MAX_VALUE - random.nextInt(2));
            BigInteger expected = site.account.balance().units();
            for (int k = 0; k < 400; k++) {
                long eu = random.nextInt(3) == 0 ? 1 + random.nextInt(3) : Long.MAX_VALUE - random.nextInt(5);
                var part = new EnergyAmount(eu - 1, random.nextLong(EnergyAmount.UNITS));
                int p = random.nextInt(site.ports.size());
                switch (random.nextInt(7)) {
                    case 0, 1 -> { long quote = site.account.generate(eu, true); assertEquals(quote, site.account.generate(eu, false)); expected = expected.add(EnergyAmount.of(quote).units()); }
                    case 2, 3 -> { long quote = site.account.consume(eu, true); assertEquals(quote, site.account.consume(eu, false)); expected = expected.subtract(EnergyAmount.of(quote).units()); }
                    case 4 -> expected = expected.subtract(site.stores.get(p).take(part).units());
                    case 5 -> expected = expected.add(site.stores.get(p).put(part).units());
                    default -> { if (random.nextInt(4) == 0) site.begin(); else site.middle(); }
                }
                assertEquals(expected, site.account.exactBalance().units(), "seed " + seed + " step " + k);
            }
        }
    }

    @Test
    void aTransferMovesWhatItQuotesAndNoMore() {
        for (int seed = 0; seed < 400; seed++) {
            var random = new Random(seed);
            long scale = seed % 2 == 0 ? Long.MAX_VALUE - random.nextInt(2) : 1 + random.nextInt(5_000);
            var a = Site.of(random.nextLong(scale), scale, 1 + random.nextInt(4), 1 + random.nextLong(scale), random.nextLong(scale));
            var b = Site.of(random.nextLong(scale), scale, 1 + random.nextInt(4), 1 + random.nextLong(scale), random.nextLong(scale));
            for (int k = 0; k < 60; k++) {
                if (random.nextInt(3) == 0) { a.begin(); b.begin(); }
                a.stores.get(0).take(new EnergyAmount(random.nextLong(scale), random.nextLong(EnergyAmount.UNITS)));
                b.stores.get(0).put(new EnergyAmount(random.nextLong(scale), random.nextLong(EnergyAmount.UNITS)));
                var before = a.account.exactBalance().units(); var there = b.account.exactBalance().units();
                long moved = a.account.transfer(b.account, random.nextLong(scale));
                assertTrue(moved >= 0);
                assertEquals(before.subtract(EnergyAmount.of(moved).units()), a.account.exactBalance().units(), "seed " + seed);
                assertEquals(there.add(EnergyAmount.of(moved).units()), b.account.exactBalance().units(), "seed " + seed);
                assertEquals(0, a.account.transfer(a.account, 5), "not to itself");
            }
        }
    }
}
