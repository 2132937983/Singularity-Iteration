// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Player attachment {@code mio_icif:wingman_command} (0.1.10.2): the quantum command settings of
 * one player. Saved, copied on death. A player without the attachment has the defaults, which give
 * the 0.1.10.1 behaviour (no order).
 */
public final class WingmanCommandState {
    /** Data link: the Wingmen's sightings go to the owner's HUD and maps (needs the entanglement relay). */
    public boolean datalink = true;
    /** 0.1.11.311 (P8): the squad finisher goes by itself when full and a fitting target is near. */
    public boolean autoFinisher;
    /** 0.1.11.445: how the squad is to carry itself: -1 careful, 0 as it sees fit, 1 bold ({@code Nerve#temper}). */
    public int temper;

    // not saved: squad sync to the client
    int syncTimer;
    boolean sentActive;
    /** 0.1.11.320 (review 4): the squad view last sent and the checks since (not saved). */
    @org.jetbrains.annotations.Nullable WingmanCommandPackets.Squad lastSquad;
    int squadQuiet;
    // 0.1.11.311 (P8), not saved: the finisher's charge (0..100), the tick of the last gain, the tick it may go again, the
    // style it will take next (-1: none yet) and the style it took last
    public float finisherCharge;
    long finisherGain, finisherReadyAt;
    int finisherNext = -1, finisherLast = -1;

    public static final Codec<WingmanCommandState> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.BOOL.optionalFieldOf("datalink", true).forGetter(s -> s.datalink),
        Codec.BOOL.optionalFieldOf("auto_finisher", false).forGetter(s -> s.autoFinisher),
        Codec.INT.optionalFieldOf("temper", 0).forGetter(s -> s.temper)
    ).apply(i, (datalink, autoFinisher, temper) -> {
        WingmanCommandState s = new WingmanCommandState();
        s.datalink = datalink;
        s.autoFinisher = autoFinisher;
        s.temper = Math.max(-1, Math.min(1, temper));
        return s;
    }));
}
