// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.reactor;


/**
 * 0.1.10.36: a steam vent (IC2 Classic). In a steam reactor it turns its heat into steam, the more the hotter it is
 * (ReactorCycle STEAM_VENT); in any other reactor it is an ordinary heat vent.
 */
public class mio_icif_steam_vent extends mio_icif_heat_vent {
    private final int selfCooling;

    public mio_icif_steam_vent(Properties properties, int capacity, int selfCooling, int hullCooling) {
        super(properties, capacity, selfCooling, hullCooling);
        this.selfCooling = selfCooling;
    }
}
