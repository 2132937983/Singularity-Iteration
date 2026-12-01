// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine;

/**
 * 0.1.11.252 (miner overhaul K2): what a miner uses and how fast it is compared to what it could do. Tells a miner that
 * gets too little power (it goes on, slower) from one that gets none. Nothing of it is saved.
 */
public final class MinerMeter {
    /** Ticks of one half of the speed window, and ticks without any power until a miner counts as without power. */
    private static final int HALF = 40, PATIENCE = 40;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private long spent, powerStart = NEVER, power;
    private double wanted, wantedBefore, done, doneBefore;
    private long halfStart = NEVER;
    private long lastSupply = NEVER, lastStored = Long.MAX_VALUE, slowUntil = NEVER;

    /** Once a tick. */
    public void tick(long now) {
        if (powerStart == NEVER) powerStart = now;
        if (now - powerStart >= 20) {
            power = (spent + (now - powerStart) - 1) / (now - powerStart);
            spent = 0;
            powerStart = now;
        }
        if (halfStart == NEVER) halfStart = now;
        if (now - halfStart >= HALF) {
            wantedBefore = wanted; doneBefore = done;
            wanted = done = 0;
            halfStart = now;
        }
    }

    /** EU/t over the last second. */
    public long power() { return power; }

    public void spend(long eu) { spent += Math.max(0, eu); }

    /** What the miner could do in this tick with enough power. */
    public void want(double operations) { wanted += operations; }

    /** An operation was paid and done; {@code stored} is what the machine has left. */
    public void done(long now, long stored) {
        done++;
        lastSupply = now;
        lastStored = stored;
    }

    /** There is too little power for the next operation. True while some still comes in: the miner is only slower. */
    public boolean shortOfPower(long now, long stored) {
        if (stored > lastStored) lastSupply = now;
        lastStored = stored;
        if (now - lastSupply >= PATIENCE) { slowUntil = NEVER; return false; }
        slowUntil = now + PATIENCE;
        return true;
    }

    /** Too little power at some time in the last two seconds. */
    public boolean slowed(long now) { return now < slowUntil; }

    /** 0.1.11.253: operations a second over the last two to four seconds. */
    public double perSecond(long now) {
        long ticks = (doneBefore > 0 || wantedBefore > 0 ? HALF : 0) + (halfStart == NEVER ? 0 : now - halfStart);
        return ticks <= 0 ? 0 : 20.0 * (done + doneBefore) / ticks;
    }

    /** Speed in percent of the full speed, 1 to 99, over the last two to four seconds. */
    public int percent() {
        double all = wanted + wantedBefore;
        return all <= 0 ? 1 : (int) Math.clamp(Math.round(100 * (done + doneBefore) / all), 1, 99);
    }
}
