package com.miophas.singularity_iteration.common.armory.mind;

/**
 * The owner as the squad sees them, for one tick.
 *
 * @param guard     the place the squad keeps: the owner's own, or the point of an order
 * @param look      where they look (unit)
 * @param health    0 to 1
 * @param quiet     the squad may start nothing (cease fire)
 * @param aiming    they hold a weapon that shoots: their line of sight stays free
 */
public record Owner(V3 pos, V3 vel, V3 guard, V3 look, double health, boolean quiet, boolean aiming) {
    /** What stands for the owner where an enemy's prey is named. */
    public static final int ID = -10;

    public V3 eyes() { return pos.add(0, 1.6, 0); }

    public static Owner at(V3 pos) { return new Owner(pos, V3.ZERO, pos, new V3(0, 0, 1), 1, false, false); }
}
