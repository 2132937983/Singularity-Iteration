package com.miophas.singularity_iteration.core.runtime.processing;

import com.miophas.singularity_iteration.core.runtime.diagnostics.QuietFailures;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.384: what a machine does when a block of another mod throws, or answers with an impossible amount, in the middle of
 * a transfer. How much moved is unknown, so the amount is written off (a loss, never a copy), the failure is logged, and
 * the machine does not call that block again for {@link #PAUSE} ticks. Before, the open amount stayed and was saved: the
 * machine never worked again, not even after a reload.
 */
public final class LostReceipt {
    public static final int PAUSE = 100;
    private final String key, what;
    private long resumeAt = Long.MIN_VALUE;

    public LostReceipt(String key, String what) {
        this.key = key;
        this.what = what;
    }

    public void report(@Nullable Level level, RuntimeException failure) {
        if (level != null) resumeAt = level.getGameTime() + PAUSE;
        QuietFailures.report(key, what, failure);
    }

    public void invalid(@Nullable Level level, long answered, long asked) {
        report(level, new IllegalStateException("answered " + answered + " for " + asked));
    }

    public boolean paused(@Nullable Level level) {
        return level != null && level.getGameTime() < resumeAt;
    }
}
