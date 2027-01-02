// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.storage;

import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;

/**
 * The table of the energy storage boxes (0.1.11.414). Each tier has a box ({@link StorageBoxBlock}) and a charge pad
 * ({@link ChargePadBlock}) with the same numbers; boxes and pads of one tier next to each other are one bank. Until 0.1.11.413
 * every box and every pad had a block class and a block entity class of its own, copies but for the numbers here.
 *
 * <p>The order is the tier number the storage screen and the connected textures use.
 */
public enum StorageTier {
    BATBOX(40_000L, CableTier.LV, true),
    CESU(300_000L, CableTier.MV, true),
    MFE(4_000_000L, CableTier.HV, true),
    MFSU(40_000_000L, CableTier.EV, true),
    LESU(1_000_000L, CableTier.HV, false),
    EESU(400_000_000L, CableTier.IV, false),
    /** 0.1.11.476: stores for short, high power: little in them, but many packets a tick. They have no charge pad. */
    FLYWHEEL(8_000_000L, CableTier.EV, 16),
    SMES(200_000_000L, CableTier.LuV, 64);

    /** What one block holds, EU. */
    public final long capacity;
    /** The voltage: the box takes and gives {@link #packets} of it a tick, and a pad charges each item as fast as one. */
    public final CableTier voltage;
    /** IC2's own boxes keep IC2's limits for the redstone modes; the later ones and every pad use a packet as the limit. */
    public final boolean classicRedstone;
    /** Packets a tick of one block: 1, as in IC2, but for the stores for high power. */
    public final int packets;
    /** The network uses it after every other source and fills it up before other stores. */
    public final boolean peak;

    StorageTier(long capacity, CableTier voltage, boolean classicRedstone) { this(capacity, voltage, classicRedstone, 1, false); }

    StorageTier(long capacity, CableTier voltage, int packets) { this(capacity, voltage, false, packets, true); }

    StorageTier(long capacity, CableTier voltage, boolean classicRedstone, int packets, boolean peak) {
        this.capacity = capacity;
        this.voltage = voltage;
        this.classicRedstone = classicRedstone;
        this.packets = packets;
        this.peak = peak;
    }

    /** EU of one packet, in and out. */
    public long rate() { return voltage.powerRating; }
}
