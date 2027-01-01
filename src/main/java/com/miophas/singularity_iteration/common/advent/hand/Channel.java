// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent.hand;

import java.util.Locale;

/** 0.1.11.464: what a thing in the hand can be doing. Its parts and the arms that hold it move by these numbers and by nothing else. */
public enum Channel {
    /** Turns of the motor since it was taken up; it has the inertia of the motor. */
    SPIN,
    /** How fast it turns, 0 to 1. */
    SPEED,
    /** It is put to work: 0 at rest, 1 pressed on. */
    WORK,
    /** It bites into what it is made for. */
    LOAD,
    /** The player holds the use key. */
    USE,
    /** How far it is drawn or charged. */
    DRAW,
    /** 1 right after a shot, falling to 0. */
    KICK,
    /** One stroke, one click: runs from 0 to 1 once, 0 at rest. */
    SNAP,
    HEAT,
    /** A switch of the thing itself: off 0, on 1, at the pace of the thing. */
    OPEN,
    /** It works on more than one block: 0 to 1. */
    WIDE,
    /** The number of the mode, moving from one to the next. */
    MODE,
    /** Its charge, 0 to 1. */
    ENERGY,
    /** Brought to the shoulder. */
    AIM,
    /** It comes into the hand: 0 to 1. */
    READY,
    /** A blow, from the click (0) to its end (1); 0 between blows. */
    SWING,
    /** The same for every second blow of a blade: it comes back the other way. */
    CROSS,
    /** Seconds, for what never stops. */
    TIME;

    public static final int COUNT = values().length;

    static Channel of(String name) { return valueOf(name.toUpperCase(Locale.ROOT)); }
}
