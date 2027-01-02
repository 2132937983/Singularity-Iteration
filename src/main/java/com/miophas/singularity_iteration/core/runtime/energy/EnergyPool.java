// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 0.1.11.473: what the distribution has to know about the account behind a facility port. The store of such a port holds only a
 * loan, so its own fill level says nothing; the ports of one account also never charge each other.
 */
public interface EnergyPool {
    /** How full the account is, 0 to 100. */
    int fillPercent();

    /** EU in the account, and the most it holds. */
    long stored();
    long capacity();

    /** The ports that take part now, with their faces. */
    List<Member> members();

    /** What one input port asks for with the priority of a load, so that the account can pass on a tick of energy; zero with enough in stock. */
    EnergyAmount relayDemand();

    record Member(BlockEntity tile, BlockPos position, int inputs, int outputs) { }
}
