// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.ArrayDeque;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.454: what one hears of the repair of one suit in its bay. The clamps close, a plate comes off, a broken part comes out; then a
 * weld now and then; when the suit is whole the new part goes in, the servos are tried and the clamps open. Each of these stands for
 * something the Armory really does: without damage nothing sounds, without power no weld, and a suit that is only charged is silent.
 *
 * <p>Pure (java.* only). Time in ticks.
 */
final class BayWork {
    /** The steps, and how long each is heard. */
    enum Step {
        CLAMP(18), PANEL(19), EXTRACT(22), WELD(31), FIT(15), TEST(29), CLEAR(23);

        final int ticks;
        Step(int ticks) { this.ticks = ticks; }
    }

    /** A suit is damaged for this long before the clamps close: its pieces have to arrive, and a scratch is gone by then. */
    static final int SETTLES = 40;
    /** Between two steps. Work that took less than SHORT ends without a trial of the servos. */
    private static final int BREATH = 6, SHORT = 100;

    private final ArrayDeque<Step> then = new ArrayDeque<>();
    private boolean looked, open, out;
    private long worn = Long.MIN_VALUE, since;
    /** From when on the next step may sound, and the next weld. */
    private long quiet, weld;

    /**
     * @param here   the suit hangs in its bay
     * @param damage something on it is not whole
     * @param broken it was shot down, or came home with a part that had failed
     * @param works  the Armory can pay for the work
     * @param pause  ticks until the next weld, if this call has one
     * @return what begins now, or null
     */
    @Nullable
    Step tick(long now, boolean here, boolean damage, boolean broken, boolean works, int pause) {
        if (!here) {      // it flies, or somebody took it: nothing is finished
            looked = true;
            open = false;
            worn = Long.MIN_VALUE;
            then.clear();
            return null;
        }
        if (!looked) {      // it was under repair before anybody looked: that does not begin now
            looked = true;
            open = damage;
            out = damage && broken;
            since = now - SHORT;
            weld = now + pause;
        }
        if (!damage) worn = Long.MIN_VALUE;
        else if (worn == Long.MIN_VALUE) worn = now;
        if (damage && !open && works && now - worn >= SETTLES) {
            open = true;
            out = false;
            since = now;
            then.clear();
            then.add(Step.PANEL);
            if (broken) then.add(Step.EXTRACT);
            return begin(Step.CLAMP, now, pause);
        }
        if (!damage && open) {
            open = false;
            then.clear();
            if (out) then.add(Step.FIT);
            if (now - since >= SHORT) then.add(Step.TEST);
            then.add(Step.CLEAR);
        }
        if (now < quiet) return null;
        if (!then.isEmpty()) return begin(then.poll(), now, pause);
        return open && works && now >= weld ? begin(Step.WELD, now, pause) : null;
    }

    private Step begin(Step step, long now, int pause) {
        out |= step == Step.EXTRACT;
        quiet = now + step.ticks + BREATH;
        weld = quiet + pause;
        return step;
    }
}
