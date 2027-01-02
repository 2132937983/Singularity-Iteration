// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.486 (LATTICE): a client hears here that something in a base may have begun to move. All it needs to know of the motion lies in the block entity already, so nothing more is sent. */
public interface Ear {
    void told(BlockEntity of);

    /** Installed by the client setup. */
    final class Of {
        private Of() { }
        @Nullable public static volatile Ear client;
    }

    /** From the reading of the state: {@code of} has just got news from the server. */
    static void news(BlockEntity of) {
        Ear ear = Of.client;
        if (ear != null && of.getLevel() != null && of.getLevel().isClientSide) ear.told(of);
    }
}
