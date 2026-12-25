package com.miophas.singularity_iteration.common.armory.mind;

/**
 * What the thinking of all squads together may cost in one tick. A question nobody has the budget for is not asked: the asker
 * keeps its last answer. So the worst tick is bounded however many squads there are, and with too many each only thinks slower.
 */
public final class Budget {
    private final int perTick;
    private long tick = Long.MIN_VALUE;
    private int left;
    private long refused, spent;

    public Budget(int perTick) { this.perTick = perTick; }

    /** Takes {@code n} for tick {@code now}; false (and nothing taken) when there is not so much left. */
    public boolean take(long now, int n) {
        turn(now);
        if (left < n) { refused++; return false; }
        left -= n;
        spent += n;
        return true;
    }

    public int left(long now) { turn(now); return left; }

    private void turn(long now) {
        if (now == tick) return;
        tick = now;
        left = perTick;
    }

    public long refused() { return refused; }
    public long spent() { return spent; }
    public int perTick() { return perTick; }
}
