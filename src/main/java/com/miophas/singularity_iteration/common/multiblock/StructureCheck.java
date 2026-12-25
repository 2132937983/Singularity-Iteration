package com.miophas.singularity_iteration.common.multiblock;

import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.446: what a core and its parts say about a structure that is not complete: which block is wrong, where it is and what
 * belongs there. It changes nothing about what counts as complete.
 */
public final class StructureCheck {
    /** Ticks that one answer holds. */
    private static final int HOLD_TICKS = 20;

    private final mio_icif_multiblock_validator validator;
    private long checkedAt;
    @Nullable
    private MachineProblem answer;

    /** For a core of 7 blocks (the core and its 6 faces) that is checked only after a block change. */
    public StructureCheck(mio_icif_multiblock_validator validator) { this.validator = validator; }

    /**
     * The problem of the unformed core at {@code core}. The validator reads the 7 blocks again at most once a second, and only
     * while somebody looks at the core.
     */
    public MachineProblem problem(Level level, BlockPos core) {
        long now = level.getGameTime();
        if (answer == null || now - checkedAt >= HOLD_TICKS || now < checkedAt) {
            checkedAt = now;
            answer = check(level, core);
        }
        return answer;
    }

    private MachineProblem check(Level level, BlockPos core) {
        for (Direction side : Direction.values()) {
            BlockPos at = core.relative(side);
            if (!level.isLoaded(at)) return wrongAt(at, null);
        }
        mio_icif_multiblock_validation_result result = validator.validate(level, core);
        return result.isValid() ? of("structure_replace") : of(result);
    }

    /** The structure problem of a failed check ({@code null}: not checked yet). */
    public static MachineProblem of(@Nullable mio_icif_multiblock_validation_result failed) {
        MachineProblem structure = MachineProblem.of(MachineProblem.Cause.STRUCTURE);
        if (failed == null || failed.expected() == null) return structure;
        return failed.wrongAt() == null ? structure.about(failed.expected()) : wrongAt(failed.wrongAt(), failed.expected());
    }

    /** A structure problem about one of the short texts of {@link Explain#about}. */
    public static MachineProblem of(String about) {
        return MachineProblem.of(MachineProblem.Cause.STRUCTURE).about(Explain.about(about));
    }

    /** The block at {@code at} is wrong; {@code expected} belongs there ({@code null}: its chunk is not loaded). */
    public static MachineProblem wrongAt(BlockPos at, @Nullable Component expected) {
        return MachineProblem.of(MachineProblem.Cause.STRUCTURE).about(expected == null
            ? Explain.about("chunk_unloaded", at.getX(), at.getY(), at.getZ())
            : Component.translatable("gui.mio_icif.tesu.wrong_at", at.getX(), at.getY(), at.getZ(), expected)).where(at);
    }

    /** The loaded core of a kind that touches {@code part}, or {@code null}: a part without a structure asks it what is wrong. */
    @Nullable
    public static StatefulBlockEntity coreBeside(BlockEntity part, Predicate<BlockEntity> core) {
        Level level = part.getLevel();
        if (level == null) return null;
        for (Direction side : Direction.values()) {
            BlockPos at = part.getBlockPos().relative(side);
            if (level.isLoaded(at) && level.getBlockEntity(at) instanceof StatefulBlockEntity found && core.test(found)) return found;
        }
        return null;
    }

    /** Adds what {@code machine} says, for the window of another block: the slots of {@code machine} are not there. */
    public static void repeat(StatefulBlockEntity machine, List<MachineProblem> out) {
        for (MachineProblem problem : machine.problems()) out.add(problem.at(-1));
    }

    /** Instead of the plain structure problem of a loose part: what the core beside it says, when there is one. */
    public static void loosePart(BlockEntity part, Predicate<BlockEntity> core, List<MachineProblem> out) {
        StatefulBlockEntity found = coreBeside(part, core);
        out.removeIf(p -> p.cause() == MachineProblem.Cause.STRUCTURE);
        if (found == null) out.add(of("no_core"));
        else repeat(found, out);
    }
}
