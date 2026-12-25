// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen.control;

import java.util.function.LongSupplier;
import net.minecraft.Util;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.446: one request at a time for what costs money or goods. The same request is not sent again before the server has
 * answered (at most three seconds, should the answer be lost), and never within a double click. The server checks each
 * request as before; this only keeps a trembling finger from buying twice.
 */
public final class Pending {
    static final long DOUBLE_CLICK = 350, LOST = 3000;

    private final LongSupplier clock;
    private @Nullable Object sent;
    private boolean answered;
    private long at;

    public Pending() { this(Util::getMillis); }

    Pending(LongSupplier clock) { this.clock = clock; }

    /** Sends unless the same request is still under way. */
    public boolean send(Object request, Runnable packet) {
        if (request.equals(sent) && holds()) return false;
        sent = request;
        answered = false;
        at = clock.getAsLong();
        packet.run();
        return true;
    }

    private boolean holds() {
        long age = clock.getAsLong() - at;
        return age < DOUBLE_CLICK || !answered && age < LOST;
    }

    /** The server's answer is here. */
    public void answered() { answered = true; }

    /** A request waits for its answer: the screen says "Working". */
    public boolean waits() { return sent != null && !answered && clock.getAsLong() - at < LOST; }
}
