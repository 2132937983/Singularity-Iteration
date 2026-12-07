// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.ponder;

import net.createmod.ponder.api.client.PonderIndex;

/** Registers the ponder plugin (0.1.8.0). Called only when the Ponder library is loaded. */
public final class PonderIntegration {
    private PonderIntegration() {}

    public static void register() {
        PonderIndex.addPlugin(new SiPonderPlugin());
    }
}
