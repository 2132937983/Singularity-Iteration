// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.kinesis;

/**
 * 0.1.11.469 (KINESIS): what a body does when it neither stands, walks, falls nor flies. The game itself lays down who swims, crawls, glides, spins or sleeps; here such a body
 * is upright, and up is where its head points.
 */
public enum Way {
    /** On its feet, in the air, in flight. */
    NONE,
    /** Flat through the water, arm over arm. */
    SWIM,
    /** On the elbows, where it is too low to stand. */
    CRAWL,
    /** Upright in deep water. */
    TREAD,
    /** On a ladder or a vine. */
    CLIMB,
    /** On a seat or astride an animal. */
    RIDE,
    /** On wings. */
    GLIDE,
    /** Behind a trident. */
    SPIN,
    /** On the back, in a bed. */
    SLEEP,
    /** Nobody moves it any more. */
    LIMP;

    static final Way[] ALL = values();

    /** It lies flat: what is ahead of it is over its head. */
    boolean flat() { return this == SWIM || this == CRAWL || this == GLIDE || this == SPIN; }

    /** One hand is enough for what is held; the other one has to do with the way. */
    boolean frees() { return this != NONE && this != RIDE && this != TREAD; }
}
