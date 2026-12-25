// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen.control;

import java.util.function.LongSupplier;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.446: a key whose work cannot be undone asks for a second press: the first one turns it red with "Again to confirm"
 * for three seconds, the second one does it. A press on anything else takes the question back. One of these for each screen;
 * {@code key} names the action with its target, so that a list that moves under the mouse cannot confirm another line.
 */
public final class Twice {
    static final long ASK = 3000, SETTLE = 250;

    private final LongSupplier clock;
    private @Nullable Object asked;
    private long at;

    public Twice() { this(Util::getMillis); }

    Twice(LongSupplier clock) { this.clock = clock; }

    /** True for the press that confirms. The second click of a double click is too soon to be an answer. */
    public boolean press(Object key) {
        if (!asks(key)) {
            asked = key;
            at = clock.getAsLong();
            return false;
        }
        if (clock.getAsLong() - at < SETTLE) return false;
        asked = null;
        return true;
    }

    /** The key waits for its second press. */
    public boolean asks(Object key) { return key.equals(asked) && clock.getAsLong() - at < ASK; }

    /** Another press: the question is taken back. */
    public void forget() { asked = null; }

    public Component label(Object key, Component normal) { return asks(key) ? Component.translatable("gui.mio_icif.control.again") : normal; }
}
