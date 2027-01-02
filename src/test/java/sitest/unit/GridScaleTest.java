package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DomainDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor.LineLoss;
import com.miophas.singularity_iteration.core.runtime.energy.engine.PacketAllowance;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ProtectionRelay;
import com.miophas.singularity_iteration.core.runtime.energy.engine.RouteCosts;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** 0.1.11.471: a settlement at any size: the same answer as before below 2^37 EU, exact books up to the end of a long. */
class GridScaleTest {
    /** What 0.1.11.470 answered to {@link #digest}, taken from its own class. */
    private static final long BEFORE = -1463479341892413962L;

    private record Case(List<FairShareDistributor.Source> sources, List<DomainDistributor.Domain> domains, int[] contacts,
                        List<FairShareDistributor.Receiver> receivers, LineLoss loss, long rotation) {
        FairShareDistributor.Round settle() { return FairShareDistributor.allocate(sources, domains, contacts, receivers, List.of(), loss, rotation); }
    }

    /** One cable run with everything on it; a budget and a room have up to {@code bits} bits of whole EU. */
    private static Case random(Random random, int bits) {
        int s = 1 + random.nextInt(8), r = 1 + random.nextInt(12);
        var sources = new ArrayList<FairShareDistributor.Source>();
        for (int i = 0; i < s; i++) {
            int kind = random.nextInt(3) == 0 ? 1 : 0;
            sources.add(new FairShareDistributor.Source(amount(random, bits), 32L << 2 * random.nextInt(9), kind, kind, random.nextInt(5) > 0));
        }
        var receivers = new ArrayList<FairShareDistributor.Receiver>();
        for (int i = 0; i < r; i++) {
            int kind = random.nextInt(4) == 0 ? 1 : 0;
            var room = amount(random, bits);
            receivers.add(new FairShareDistributor.Receiver(room, random.nextInt(3) == 0 ? null : amount(random, bits).min(room), kind, EnergyAmount.ZERO, random.nextInt(3)));
        }
        int[] contacts = new int[r];
        for (int i = 0; i < r; i++) contacts[i] = i;
        long[][] milli = new long[s][r];
        for (var row : milli) for (int i = 0; i < r; i++) row[i] = random.nextInt(20_000);
        return new Case(sources, List.of(run(milli)), contacts, receivers,
            random.nextBoolean() ? LineLoss.LOSSLESS : LineLoss.PROPORTIONAL, random.nextInt(1000));
    }

    /** One cable run: the loss from each source to each receiver in thousandths of an EU a packet. */
    private static DomainDistributor.Domain run(long[][] milli) {
        int[] sources = new int[milli.length];
        var routes = new ArrayList<RouteCosts>();
        for (int i = 0; i < milli.length; i++) {
            sources[i] = i;
            long[] row = milli[i];
            routes.add(new RouteCosts() {
                @Override public boolean reaches(int contact) { return true; }
                @Override public long lossMilliTo(int contact) { return row[contact]; }
            });
        }
        return new DomainDistributor.Domain(sources, routes);
    }

    private static EnergyAmount amount(Random random, int bits) {
        if (random.nextInt(8) == 0) return EnergyAmount.ZERO;
        return new EnergyAmount(random.nextLong() >>> Long.SIZE - 1 - random.nextInt(bits), random.nextLong() >>> Long.SIZE - EnergyAmount.FRACTION_BITS);
    }

    private static long digest() {
        long digest = 1;
        for (int seed = 0; seed < 4000; seed++) {
            var round = random(new Random(seed), 33).settle();
            for (int i = 0; i < round.sourceCount(); i++) digest = 31 * digest + code(round.debit(i));
            for (int i = 0; i < round.receiverCount(); i++) digest = 31 * digest + code(round.credit(i));
            for (var d : round.deliveries()) digest = 31 * (31 * digest + code(d.pathLoss())) + Double.doubleToLongBits(d.voltage());
        }
        return digest;
    }

    private static long code(EnergyAmount amount) { return 31 * amount.whole() + amount.fraction(); }

    @Test
    void sameAnswerAsBeforeAtTodaysSizes() { assertEquals(BEFORE, digest()); }

    @Test
    void booksBalanceAtEverySize() {
        for (int bits = 1; bits <= 62; bits++) for (int seed = 0; seed < 120; seed++) {
            var c = random(new Random(bits * 1000L + seed), bits);
            var round = c.settle();
            BigInteger debit = BigInteger.ZERO, credit = BigInteger.ZERO;
            for (int i = 0; i < round.sourceCount(); i++) {
                assertTrue(round.debit(i).compareTo(c.sources.get(i).budget()) <= 0, "a source gave more than it had");
                debit = debit.add(round.debit(i).units());
            }
            for (int i = 0; i < round.receiverCount(); i++) {
                assertTrue(round.credit(i).compareTo(c.receivers.get(i).room()) <= 0, "a receiver got more than it takes");
                credit = credit.add(round.credit(i).units());
            }
            assertEquals(debit, credit.add(round.dissipated().units()), "bits " + bits + " seed " + seed);
        }
    }

    @Test
    void oneHugeSourceFillsOneHugeSink() {
        for (long eu : new long[]{1_000_000_000_000L, 1_000_000_000_000_000L, 1L << 60}) {
            var c = new Case(List.of(new FairShareDistributor.Source(EnergyAmount.of(eu), 2_147_483_647L, 0)),
                List.of(run(new long[][]{{0}})), new int[]{0},
                List.of(new FairShareDistributor.Receiver(EnergyAmount.of(eu), null, 0)), LineLoss.PROPORTIONAL, 0);
            assertEquals(EnergyAmount.of(eu), c.settle().credit(0));
        }
    }

    @Test
    void whatIsTooMuchForOneTickStays() {
        var two = List.of(new FairShareDistributor.Source(EnergyAmount.of(Long.MAX_VALUE), Long.MAX_VALUE, 0), new FairShareDistributor.Source(EnergyAmount.of(Long.MAX_VALUE), Long.MAX_VALUE, 0));
        var c = new Case(two, List.of(run(new long[][]{{5}, {5}})), new int[]{0},
            List.of(new FairShareDistributor.Receiver(EnergyAmount.of(Long.MAX_VALUE), null, 0)), LineLoss.PROPORTIONAL, 0);
        var round = c.settle();
        assertTrue(round.credit(0).whole() > 1L << 60 && round.credit(0).whole() <= 1L << 61);
    }

    @Test
    void packetsCarryMuchMoreThanSixtyFour() {
        var policy = new EnergyPacketPolicy(CableTier.MAX.getPowerRating(), EnergyPacketPolicy.MAX_PACKETS_PER_ROUND, true);
        assertTrue(policy.maximumTransfer() > 1_000_000_000_000_000_000L, "MAX voltage carries " + policy.maximumTransfer());
        assertEquals(Long.MAX_VALUE, new EnergyPacketPolicy(Long.MAX_VALUE, 3, true).maximumTransfer());
        var allowance = new PacketAllowance(policy, EnergyAmount.of(1L << 50));
        allowance.debit(EnergyAmount.of((1L << 50) - 1));
        assertTrue(!allowance.spent(EnergyAmount.of(1)));
        allowance.debit(new EnergyAmount(0, EnergyAmount.UNITS / 2));
        assertTrue(allowance.spent(new EnergyAmount(0, 1)), "half an EU of a 10^15 EU offer counts as energy left");
    }

    @Test
    void aBreakerIsSetForALargeLine() {
        var relay = new ProtectionRelay(ProtectionRelay.Kind.BREAKER);
        relay.configure(500_000_000_000L, ProtectionRelay.VOLTAGE_OFF, 1, true);
        assertEquals(500_000_000_000L, relay.ratedFlow());
    }

    @Test
    void theUnlimitedCableNeverShocks() {
        assertTrue(CableTier.UNLIMITED.insulationEnergyAbsorption > 1e18);
        assertEquals(Integer.MAX_VALUE, CableTier.MAX.insulationEnergyAbsorption);
    }
}
