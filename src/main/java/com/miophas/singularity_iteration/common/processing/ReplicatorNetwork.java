// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.processing;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** 0.1.11.263: a Replicator's connection to an item network. The AE2 one is only loaded with AE2. */
public interface ReplicatorNetwork {
    /** Whether the network is connected, powered and has a channel for the machine. */
    boolean online();

    /** Gives items to the network (a crafting job that waits for them comes first); returns how many it took. */
    int insert(ItemStack item, int count);

    /** Gives UU-matter back to the network; returns how many mB it took. */
    int insertUu(int mb);

    /** The patterns, the prices or the settings may have changed. */
    void update();

    /** Adds what the connection itself saves. */
    void save(CompoundTag tag);

    /** The machine is removed or unloaded. */
    void destroy();
}
