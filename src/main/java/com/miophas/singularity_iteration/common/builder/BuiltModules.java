// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.builder;

import com.miophas.singularity_iteration.common.bastion.block.BastionModuleBlock;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 0.1.11.470 (BASTION): the modules of a base in a blueprint. A wall is sixteen blocks of the world and one thing in the hand: it costs one, and the drones put it up in one go, as a
 * player's click does. So the plan has one entry for it, at its first cell; what the players see of the plan has all its cells.
 */
final class BuiltModules {
    private BuiltModules() { }

    private record Module(BastionModuleBlock block, Stand stand) {
        int cells() { return stand.layout().cells().length; }
    }

    /**
     * The same plan with one entry for each module. A mirrored module that stands aslant may have lost a few cells on the way: it is whole again here. One that the blueprint cuts off
     * is left out: half a wall would be a wall for nothing when it is broken.
     */
    static List<Blueprint.Entry> whole(List<Blueprint.Entry> cells) {
        Map<Module, Integer> found = new LinkedHashMap<>();
        List<Blueprint.Entry> out = new ArrayList<>(cells.size());
        for (Blueprint.Entry e : cells) {
            if (e.state().getBlock() instanceof BastionModuleBlock b) found.merge(new Module(b, b.stand(e.state(), e.pos())), 1, Integer::sum);
            else out.add(e);
        }
        if (found.isEmpty()) return cells;
        found.forEach((m, n) -> { if (n * 2 > m.cells()) out.add(new Blueprint.Entry(BastionModuleBlock.cell(m.stand, 0), m.block.state(m.stand.turn(), 0))); });
        return out;
    }

    /** What is set down for one entry of the plan: all cells of a module, or the one block. */
    static List<Blueprint.Entry> cells(Blueprint.Entry e, BlockState target) {
        if (!(target.getBlock() instanceof BastionModuleBlock b)) return List.of(new Blueprint.Entry(e.pos(), target));
        Stand s = b.stand(target, e.pos());
        List<Blueprint.Entry> out = new ArrayList<>();
        for (int p = 0; p < s.layout().cells().length; p++) out.add(new Blueprint.Entry(BastionModuleBlock.cell(s, p), b.state(s.turn(), p)));
        return out;
    }

    /** All the cells that {@code plan} fills, for what is shown of it. */
    static List<Blueprint.Entry> shown(List<Blueprint.Entry> plan) {
        if (plan.stream().noneMatch(e -> is(e.state()))) return plan;
        List<Blueprint.Entry> out = new ArrayList<>(plan.size());
        for (Blueprint.Entry e : plan) out.addAll(cells(e, e.state()));
        out.sort((a, b) -> Integer.compare(a.pos().getY(), b.pos().getY()));      // the clients bake a section when the layers below its top have come
        return List.copyOf(out);
    }

    static boolean is(BlockState s) { return s.getBlock() instanceof BastionModuleBlock; }

    /** True for a cell that comes with the first one of its module: it costs nothing by itself. */
    static boolean comes(BlockState s) { return s.getBlock() instanceof BastionModuleBlock b && b.part(s) != 0; }

    /** {@code target} is a module, and {@code here} the same part of the same one in the same turn. Of a plain block: whether it is the same block. */
    static boolean same(BlockState here, BlockState target) {
        if (!(target.getBlock() instanceof BastionModuleBlock b)) return here.getBlock() == target.getBlock();
        return here.getBlock() == b && b.part(here) == b.part(target) && b.layout(here).turn() == b.layout(target).turn();
    }
}
