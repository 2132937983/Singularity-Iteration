package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.bastion.block.GearWallBlockEntity;
import com.miophas.singularity_iteration.common.bastion.house.House;
import com.miophas.singularity_iteration.common.bastion.plan.Share;
import com.miophas.singularity_iteration.common.bastion.plan.Turns;
import com.miophas.singularity_iteration.common.bastion.view.GearWall;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Keeps stored suits battle-ready: repairs durability and recharges built-in batteries,
 * paying with the Armory's EU (or mana for Botania gear), and estimates how long it will
 * take until everything is done.
 *
 * <p>All pieces are serviced in parallel, each at a fixed rate, inside a per-tick EU budget. Who gets how much of it when it is not
 * enough for all: {@link Turns}.
 * A reserve is always kept so a summon never fails because maintenance drained the tank.
 * The estimate is the slowest of: the slowest piece at its service rate, the EU budget,
 * the EU still missing at the current income, and the same for mana.
 */
public final class ArmoryMaintenance {
    public static final long REPAIR_EU_PER_POINT = 40;
    public static final int REPAIR_POINTS_PER_TICK = 1;
    public static final long CHARGE_EU_PER_TICK = 256;
    public static final long EU_BUDGET_PER_TICK = 1024;
    public static final int MANA_CHARGE_PER_TICK = 1000;
    /** EU never spent on maintenance: enough for a full six-piece summon over ~60 blocks. */
    public static final long SUMMON_RESERVE = 6 * (mio_icif_armory.COST_PER_PIECE + 64 * mio_icif_armory.COST_PER_PIECE_PER_BLOCK);

    public static final int IDLE = 0, WORKING = 1, NEED_POWER = 2, NEED_MANA = 3;
    /** {@link #etaTicks} value for "cannot finish at the current income". */
    public static final int ETA_UNKNOWN = -1;

    private final mio_icif_armory armory;
    private double euIncome, manaIncome;
    private long lastEnergy = -1;
    private int lastMana = -1;
    private long spentThisTick;
    private int manaSpentThisTick;
    private boolean repairedThisTick;

    // published state
    private int state = IDLE, etaTicks, pendingPieces;
    /** 0.1.11.291: durability points per piece this tick ({@link mio_icif_armory#repairPerTick}). */
    private int repairStep = 1;
    private long euNeeded;
    private int manaNeeded;
    // stats since work started, for the completion notice
    private int repairedPoints;
    private long chargedEu;
    private int manaUsed;
    private boolean session;

    ArmoryMaintenance(mio_icif_armory armory) {
        this.armory = armory;
    }

    /** 0.1.11.484: EU a tick that came in from outside, averaged over the last second. */
    public double income() { return euIncome; }
    public int state() { return state; }
    public int etaTicks() { return etaTicks; }
    public int pendingPieces() { return pendingPieces; }
    public long euNeeded() { return euNeeded; }
    public int manaNeeded() { return manaNeeded; }
    /** Finished service sessions (each one sent a completion notice). */
    public int completedSessions() { return completedSessions; }
    private int completedSessions;
    private boolean dirty = true;
    /** 0.1.11.445: ticks until each suit is whole and full (0: it is; {@link #ETA_UNKNOWN}: not with what comes in). */
    private final int[] suitEta = new int[mio_icif_armory.SETS];

    public int[] suitEta() { return suitEta; }

    public void markDirty() { dirty = true; }

    /**
     * 0.1.11.296: the service runs every {@value} ticks and does that many ticks of work at once (the same EU, points and
     * mana a second). Run every tick, it changed every stored piece every tick: a player with the Armory open got up to
     * 36 whole item stacks a tick.
     */
    public static final int SERVICE_TICKS = 10;

    /** Runs one tick of service. Returns a finished-session report, or null. */
    Report tick(long gameTime) {
        sampleIncome();
        long curEnergy = armory.storedEnergy();
        int curMana = armory.mana();
        if (Math.floorMod(gameTime + armory.getBlockPos().asLong(), SERVICE_TICKS) != 0) {
            lastEnergy = curEnergy;
            lastMana = curMana;
            return null;
        }
        // 0.1.11.296: idle needs no work whatever the energy does (a powered Armory's energy changes every tick, so the
        // old check never let it rest)
        if (!dirty && state == IDLE && !session && pendingPieces == 0 && curMana == lastMana) {
            lastEnergy = curEnergy;
            return null;
        }
        dirty = false;
        spentThisTick = 0;
        manaSpentThisTick = 0;
        repairedThisTick = false;
        // 0.1.11.293: suits on the racks of a hangar are serviced eight times faster (the budget grows with them)
        int[] boosts = boosts();
        long budget = Math.min(armory.maintenanceBudget() * maxBoost(boosts) * SERVICE_TICKS, Math.max(0, curEnergy - SUMMON_RESERVE));
        repairStep = armory.repairPerTick() * SERVICE_TICKS;
        pace.clear();
        int first = armory.serviceFirst();      // 0.1.11.445: the suit its owner wants first, then the others; 0.1.11.485: with what it takes along
        List<Hung> meant = new ArrayList<>(), walls = new ArrayList<>();
        for (Hung h : hung()) (first >= 0 && armory.means(first, h.number) ? meant : walls).add(h);
        if (first >= 0) budget -= suit(first, budget, boosts[first]);
        budget -= tend(meant, budget);
        long open = 0;
        for (Hung h : walls) open += h.want;
        long kept = Turns.kept(budget, open);
        budget -= kept;
        for (int set = 0; set < mio_icif_armory.SETS; set++) if (set != first) budget -= suit(set, budget, boosts[set]);
        tend(walls, kept + budget);
        if (spentThisTick > 0) armory.spendEnergy(spentThisTick);
        if (manaSpentThisTick > 0) armory.spendMana(manaSpentThisTick);
        if (spentThisTick > 0 || manaSpentThisTick > 0 || repairedThisTick) armory.markStorageChanged();
        lastEnergy = armory.storedEnergy();
        lastMana = armory.mana();

        boolean worked = spentThisTick > 0 || manaSpentThisTick > 0;
        estimate();   // 0.1.11.296: every service (every SERVICE_TICKS ticks, as before)
        if (pendingPieces > 0) {
            if (repairedPoints > 0 || chargedEu > 0 || manaUsed > 0) session = true;
            return null;
        }
        if (!session) return null;
        Report report = new Report(repairedPoints, chargedEu, manaUsed);
        completedSessions++;
        session = false;
        repairedPoints = 0;
        chargedEu = 0;
        manaUsed = 0;
        return report;
    }

    /** Services suit {@code set}; returns the EU it spent. */
    private long suit(int set, long budget, int boost) {
        long spent = 0;
        for (ArmoryPiece piece : ArmoryPiece.COLUMNS) {
            ItemStack stack = armory.piece(set, piece);
            if (!stack.isEmpty()) spent += service(stack, budget - spent, boost);
        }
        return spent;
    }

    /** One thing in a gear wall. want: what it can take in one service. */
    private record Hung(GearWallBlockEntity wall, ItemStack thing, long number, long want) { }

    private List<Hung> hung() {
        List<Hung> out = new ArrayList<>();
        for (GearWallBlockEntity w : House.walls(armory)) for (int i = 0; i < GearWall.PLACES; i++) {
            ItemStack s = w.item(i);
            if (s.isEmpty()) continue;
            long mend = needsRepair(s) && !ArmoryMana.isManaGear(s) ? Math.min(repairStep, s.getDamageValue()) * REPAIR_EU_PER_POINT : 0;
            out.add(new Hung(w, s, HomeTag.of(s), mend + Math.min(boosted(ArmoryItemEnergy.rate(s), SERVICE_TICKS), ArmoryItemEnergy.room(s))));
        }
        return out;
    }

    /** 0.1.11.470 (BASTION): what hangs in the gear walls shares {@code budget} as long as it can take it ({@link Share}); what a suit takes along gets more than the rest. Returns the EU spent. */
    private long tend(List<Hung> things, long budget) {
        if (things.isEmpty()) return 0;
        long[] want = new long[things.size()];
        double[] weight = new double[want.length];
        for (int i = 0; i < want.length; i++) {
            want[i] = things.get(i).want;
            weight[i] = Turns.weight(armory.means(-1, things.get(i).number));
        }
        long[] gets = Share.of(budget, 0, want, weight);
        long all = 0;
        for (int i = 0; i < want.length; i++) {
            Hung h = things.get(i);
            int mana = manaSpentThisTick;
            long spent = service(h.thing, gets[i], 1);
            if (spent > 0 && h.number != 0) pace.put(h.number, (double) spent / SERVICE_TICKS);
            if (spent > 0 || manaSpentThisTick > mana) h.wall.tended();
            all += spent;
        }
        return all;
    }

    /** EU a tick that each thing in a wall got in the last service, by its number. */
    private final Map<Long, Double> pace = new HashMap<>();

    /** 0.1.11.485: ticks until {@code thing} in a gear wall is whole and full, by what it got in the last service; 0: it is, -1: it gets nothing now. */
    public int left(ItemStack thing) {
        long open = ArmoryItemEnergy.room(thing) + (needsRepair(thing) && !ArmoryMana.isManaGear(thing) ? thing.getDamageValue() * REPAIR_EU_PER_POINT : 0);
        return Turns.left(open, pace.getOrDefault(HomeTag.of(thing), 0.0));
    }

    /** Services one piece within {@code budget} EU; returns the EU it spent. */
    private long service(ItemStack stack, long budget, int boost) {
        long spent = 0;
        if (needsRepair(stack)) {
            int points = Math.min(repairStep * boost, stack.getDamageValue());
            if (ArmoryMana.isManaGear(stack)) {
                points = Math.min(points, (armory.mana() - manaSpentThisTick) / ArmoryMana.MANA_PER_DURABILITY);      // 0.1.11.485: as much as there is for, not all or nothing
                int cost = points * ArmoryMana.MANA_PER_DURABILITY;
                if (points > 0) {
                    stack.setDamageValue(stack.getDamageValue() - points);
                    manaSpentThisTick += cost;
                    manaUsed += cost;
                    repairedPoints += points;
                    repairedThisTick = true;
                }
            } else if ((points = (int) Math.min(points, (budget - spent) / REPAIR_EU_PER_POINT)) > 0) {
                stack.setDamageValue(stack.getDamageValue() - points);
                spent += points * REPAIR_EU_PER_POINT;
                repairedPoints += points;
                repairedThisTick = true;
                afterRepair.accept(stack);
            }
        }
        long offer = Math.min(boosted(boosted(ArmoryItemEnergy.rate(stack), boost), SERVICE_TICKS), budget - spent);
        if (offer > 0 && ArmoryItemEnergy.room(stack) > 0) {
            long took = ArmoryItemEnergy.charge(stack, offer, false);
            spent += took;
            chargedEu += took;
        }
        int manaLeft = armory.mana() - manaSpentThisTick;
        if (manaLeft > 0 && ArmoryMana.itemRoom(stack) > 0) {
            int took = ArmoryMana.fillItem(stack, Math.min(MANA_CHARGE_PER_TICK * SERVICE_TICKS, manaLeft));
            manaSpentThisTick += took;
            manaUsed += took;
        }
        spentThisTick += spent;
        return spent;
    }

    /**
     * 0.1.11.233: called after a repair step on a stack (SlashBlade sets it: a fully repaired SlashBlade is no longer
     * broken). Must not throw.
     */
    public static volatile Consumer<ItemStack> afterRepair = stack -> { };

    /** 0.1.11.293: the service speed factor of each suit ({@link mio_icif_armory#serviceBoost}). */
    private int[] boosts() {
        int[] out = new int[mio_icif_armory.SETS];
        for (int set = 0; set < out.length; set++) out[set] = armory.serviceBoost(set);
        return out;
    }

    private static int maxBoost(int[] boosts) {
        int m = 1;
        for (int b : boosts) m = Math.max(m, b);
        return m;
    }

    /** {@code rate} times {@code boost}, without overflow. */
    static long boosted(long rate, int boost) {
        return rate > Long.MAX_VALUE / Math.max(1, boost) ? Long.MAX_VALUE : rate * boost;
    }

    static boolean needsRepair(ItemStack stack) {
        return stack.isDamageableItem() && stack.isDamaged() && stack.getCount() == 1;
    }

    private void sampleIncome() {
        long energy = armory.storedEnergy();
        int mana = armory.mana();
        // Anything that went up since the end of last tick came in from outside.
        if (lastEnergy >= 0) euIncome = euIncome * 0.95 + Math.max(0, energy - lastEnergy) * 0.05;
        if (lastMana >= 0) manaIncome = manaIncome * 0.95 + Math.max(0, mana - lastMana) * 0.05;
    }

    /** What {@link #estimate} has found so far. */
    private long eu;
    private int manaLacks, pending;

    /** Adds what {@code stack} still takes; returns the ticks it needs by itself. */
    private long lacks(ItemStack stack, int boost, long budget) {
        long ticks = 0;
        boolean work = false;
        if (needsRepair(stack)) {
            int points = stack.getDamageValue();
            if (ArmoryMana.isManaGear(stack)) manaLacks += points * ArmoryMana.MANA_PER_DURABILITY;
            else eu += points * REPAIR_EU_PER_POINT;
            ticks = Math.max(ticks, ceil(points, (long) armory.repairPerTick() * boost));
            work = true;
        }
        long room = ArmoryItemEnergy.room(stack);
        if (room > 0) {
            eu += room;
            ticks = Math.max(ticks, ceil(room, Math.min(boosted(ArmoryItemEnergy.rate(stack), boost), budget)));
            work = true;
        }
        int manaRoom = ArmoryMana.itemRoom(stack);
        if (manaRoom > 0) {
            manaLacks += manaRoom;
            ticks = Math.max(ticks, ceil(manaRoom, MANA_CHARGE_PER_TICK));
            work = true;
        }
        if (work) pending++;
        return ticks;
    }

    /** Recomputes the outstanding work and the time to finish it. */
    void estimate() {
        eu = 0;
        manaLacks = pending = 0;
        long slowest = 0;
        int[] boosts = boosts();
        long budget = armory.maintenanceBudget() * maxBoost(boosts);
        long have = Math.max(0, armory.storedEnergy() - SUMMON_RESERVE);
        for (int i = -1; i < mio_icif_armory.SETS; i++) {
            int set = i < 0 ? armory.serviceFirst() : i;
            if (set < 0 || i >= 0 && set == armory.serviceFirst()) continue;
            long suitSlowest = 0;
            for (ArmoryPiece piece : ArmoryPiece.COLUMNS) {
                ItemStack stack = armory.piece(set, piece);
                if (stack.isEmpty()) continue;
                long ticks = lacks(stack, boosts[set], budget);
                slowest = Math.max(slowest, ticks);
                suitSlowest = Math.max(suitSlowest, ticks);
            }
            suitEta[set] = suitSlowest == 0 ? 0 : Turns.until(suitSlowest, eu, budget, have, euIncome);      // 0.1.11.485: those before it have their turn first
        }
        for (GearWallBlockEntity w : House.walls(armory)) for (int i = 0; i < GearWall.PLACES; i++) if (!w.item(i).isEmpty()) slowest = Math.max(slowest, lacks(w.item(i), 1, budget));      // 0.1.11.470
        int mana = manaLacks;
        pendingPieces = pending;
        euNeeded = eu;
        manaNeeded = mana;
        if (pending == 0) {
            state = IDLE;
            etaTicks = 0;
            return;
        }
        long eta = Math.max(slowest, ceil(eu, budget));
        state = WORKING;
        if (eu > have) {
            if (euIncome < Turns.NOTHING) { state = NEED_POWER; eta = ETA_UNKNOWN; }
            else eta = Math.max(eta, (long) Math.ceil((eu - have) / euIncome));
        }
        if (eta != ETA_UNKNOWN && mana > armory.mana()) {
            if (manaIncome < 0.5) { state = NEED_MANA; eta = ETA_UNKNOWN; }
            else eta = Math.max(eta, (long) Math.ceil((mana - armory.mana()) / manaIncome));
        }
        etaTicks = eta == ETA_UNKNOWN ? ETA_UNKNOWN : (int) Math.min(Integer.MAX_VALUE, eta);
        if (state == NEED_MANA) for (int set = 0; set < suitEta.length; set++) if (suitEta[set] > 0) suitEta[set] = ETA_UNKNOWN;
    }

    private static long ceil(long a, long b) {
        return (a + b - 1) / b;
    }

    /** What a finished maintenance session did. */
    public record Report(int repairedPoints, long chargedEu, int manaUsed) { }
}
