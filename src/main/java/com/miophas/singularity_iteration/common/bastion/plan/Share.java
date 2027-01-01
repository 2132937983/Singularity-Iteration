// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

/**
 * 0.1.11.470 (BASTION): how the power of an armory is shared out. What a call needs is kept back first. The rest is filled in like water: everybody gets the same for his
 * weight until he has enough, and what he leaves goes to the others. The sum never exceeds what there is.
 */
public final class Share {
    /** want: what each can take in this step; weight: how much it counts (more than 0). */
    public static long[] of(long have, long keep, long[] want, double[] weight) {
        long[] out = new long[want.length];
        long left = Math.max(0, have - keep);
        boolean more = true;
        while (left > 0 && more) {
            double sum = 0;
            for (int i = 0; i < want.length; i++) if (out[i] < want[i]) sum += weight[i];
            if (sum <= 0) break;
            more = false;
            long pot = left;
            for (int i = 0; i < want.length && left > 0; i++) {
                long open = want[i] - out[i];
                if (open <= 0) continue;
                long give = Math.min(Math.min(open, left), Math.max(1, (long) (pot * (weight[i] / sum))));
                out[i] += give;
                left -= give;
                more = true;
            }
        }
        return out;
    }

    private Share() { }
}
