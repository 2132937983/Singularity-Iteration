// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.core.api.energy.grid.DispatchClass;
import com.miophas.singularity_iteration.core.api.energy.grid.IGridDispatch;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DispatchRule;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.474: why a storage block does not charge, and whether a full generator only waits for its turn. Both are notes and no
 * faults: a full or a resting storage block says nothing. Server thread only.
 */
final class StorageDiagnosis {
    private StorageDiagnosis() {}

    /** Why the storage block {@code be} takes nothing while it has room; null when it charges, is full, or nothing certain can be said. */
    static @Nullable MachineProblem charging(ServerLevel level, BlockEntity be) {
        var store = NetworkWalker.store(be);
        var engine = IndependentSiEnergy.current(level.getServer());
        if (store == null || engine == null || store.capacity() <= 0 || store.stored() >= store.capacity()) return null;
        BlockPos at = be.getBlockPos();
        var flow = engine.readFlow(level, at);
        if (flow.ticks() == 0 || flow.in() > 1e-6) return null;
        var lines = new SupplyLines(level, engine);
        if (!lines.fed(at)) return MachineProblem.of(Cause.UNFED);
        return why(lines.behind(at), engine.dispatchRule(level, at), 100.0 * store.stored() / store.capacity());
    }

    /** The same from what the search found; {@code fill} in percent. */
    static @Nullable MachineProblem why(SupplyChain.Found found, DispatchRule rule, double fill) {
        if (found.open != SupplyChain.NOWHERE && !found.supplying()) return MachineProblem.of(Cause.NO_SUPPLY).where(BlockPos.of(found.open));
        if (found.generators == 0) return found.giving > 0 || found.unloaded ? null : MachineProblem.of(Cause.NO_SUPPLY);
        boolean held = !rule.charges(true) || fill >= rule.chargeLimit(true);
        // a generator that stands full behind the storage's turn is idle too: it has power to give and may not
        if (found.room > 0.5) return held ? MachineProblem.of(Cause.STANDBY) : null;
        return MachineProblem.of(found.generators > found.idleGenerators ? Cause.NO_SURPLUS : Cause.SUPPLY_IDLE);
    }

    /** Whether the full generator {@code be} waits because this network uses its storage before fuel. */
    static boolean standsBy(ServerLevel level, BlockEntity be) {
        var engine = IndependentSiEnergy.current(level.getServer());
        if (engine == null || !(be instanceof IGridDispatch source) || source.dispatchClass() != DispatchClass.DISPATCHABLE) return false;
        var rule = engine.dispatchRule(level, be.getBlockPos());
        if (rule.charges(true) && rule.chargeLimit(true) == DispatchRule.NO_LIMIT) return false;
        return new SupplyLines(level, engine).storesBeside(be.getBlockPos());
    }
}
