// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.model;

import com.miophas.singularity_iteration.common.client.acoustics.field.Route;

/** A place a sound comes from, and its way to the ear as far as that is known. */
public class Emitter {
    public double x, y, z;
    public final Route route = new Route();
    /** False until the building was searched for the way once. */
    public boolean routed;
}
