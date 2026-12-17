// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.common.machine.MinerState;
import net.minecraft.core.BlockPos;

/** 0.1.11.251: what both miners report to their GUI and to Jade. */
public interface MinerStateProvider {
    MinerState minerState();

    /** Layers below the machine. */
    int getCurrentDepth();

    /** Blocks left out so far (a claim, a fluid, too hard for the drill); they are tried again after the last layer. */
    int skippedBlocks();

    /** True when a part of the range was not loaded; it is mined once it is. */
    boolean missedUnloaded();

    /** 0.1.11.252: speed in percent of the full speed (SLOWED), or how much is scanned (SCANNING); 100 otherwise. */
    int statePercent();

    /** 0.1.11.252: EU/t it uses at full speed. */
    int fullSpeedPower();

    /** 0.1.11.252: blocks found by the scan and not mined yet; -1 for a miner that does not know. */
    default int remainingBlocks() { return -1; }

    /** 0.1.11.253: {@link #remainingBlocks} is for the layer only. */
    default boolean remainingOfLayer() { return false; }

    // 0.1.11.253 (miner overhaul K3): the readings of the screens

    /** Blocks (advanced miner) or steps a second, measured. */
    double perSecond();

    /** About how long the rest takes at this speed; -1 when not known. */
    int secondsLeft();

    /** The highest layer it mines, and how many there are down to the bottom of the world. */
    int topLayer();
    int layers();

    int getMiningRangeRadius();

    // 0.1.11.255: the range can be chosen

    /** The largest radius with this scanner, 0 without one. */
    int maxRadius();

    /** The slider: this radius, up to {@link #maxRadius}. */
    void chooseRadius(int radius);

    /** Shows the range to the players near for a few seconds. */
    void showRange();

    /** Client: the game time at which {@link #showRange} was called last. */
    long rangeShownAt();

    /** Client: the height of the layer that is mined, or {@link Integer#MIN_VALUE}. */
    int minedLayer();

    BlockPos getBlockPos();

    /** The menu button for a radius is this plus the radius. */
    int RANGE_BUTTON = 100;

    long getDisplayedEnergyPerTick();

    /** Positions in {@link #readings}. */
    int STATE = 0, PERCENT = 1, FULL_POWER = 2, POWER = 3, SPEED = 4, TIME = 5, DEPTH = 6, LAYERS = 7, SKIPPED = 8, UNLOADED = 9,
        REMAINING = 10, TOP = 11, RADIUS = 12, MAX_RADIUS = 13, POS_X = 14, POS_Z = 15, READINGS = 16;

    /** What both menus send; the speed in tenths. */
    default int[] readings() {
        return new int[]{minerState().ordinal(), statePercent(), fullSpeedPower(), (int) Math.min(Integer.MAX_VALUE, getDisplayedEnergyPerTick()),
            (int) Math.round(10 * perSecond()), secondsLeft(), getCurrentDepth(), layers(), skippedBlocks(), missedUnloaded() ? 1 : 0,
            remainingBlocks(), topLayer(), getMiningRangeRadius(), maxRadius(), getBlockPos().getX(), getBlockPos().getZ()};
    }
}
