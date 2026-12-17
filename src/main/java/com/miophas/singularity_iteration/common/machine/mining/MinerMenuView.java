// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.mining;

import com.miophas.singularity_iteration.common.machine.MinerState;

/** 0.1.11.253: what the screens of both miners read. */
public interface MinerMenuView {
    /** A synced reading, see {@link com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider#readings}. */
    int reading(int i);

    default MinerState state() {
        return MinerState.byId(reading(com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider.STATE));
    }
}
