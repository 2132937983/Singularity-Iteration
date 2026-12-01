// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.common.machine.MinerState;

/** 0.1.11.251: what both miners report to their GUI and to Jade. */
public interface MinerStateProvider {
    MinerState minerState();

    /** Layers below the machine. */
    int getCurrentDepth();

    /** Blocks left out so far (a claim, a fluid, too hard for the drill); they are tried again after the last layer. */
    int skippedBlocks();

    /** True when a part of the range was not loaded; it is mined once it is. */
    boolean missedUnloaded();
}
