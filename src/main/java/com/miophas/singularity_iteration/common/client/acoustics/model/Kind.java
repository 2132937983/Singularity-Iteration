// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.model;

import java.util.List;
import java.util.Map;

/**
 * What a kind of machine sounds like. It is data ({@code assets/<namespace>/acoustics/machines.json}): which recordings belong to
 * it and which part of the machine each of them is.
 *
 * @param level  loudness in dB against the usual machine
 * @param radius half the size in blocks
 * @param floor  dB of its vibration that goes into the floor, against a machine bolted to it
 * @param reach  blocks from which on nobody listens for it; pipes and other small voices are many
 * @param simple the one loop that stands for the machine when this system is off
 * @param events sound of a change: {@code start}, {@code stop}, {@code blocked}, {@code no_power}, {@code warm},
 *               {@code cool}
 */
public record Kind(String name, Body body, float level, float radius, float floor, float reach, String simple, List<Layer> layers, Map<String, Layer> events) {

    /** What makes a part louder. */
    public enum By {
        /** The machine runs. */
        RUN,
        /** It turns: loudness and playing speed follow the speed. */
        SPEED,
        /** It works on something: follows the load. */
        LOAD,
        /** Something in it is hot. */
        HEAT,
        /** Something flows. */
        FLOW
    }

    /**
     * One recording of a machine.
     *
     * @param sounds one sound event, or one for each variant of the work (material, mode)
     * @param pitch  playing speed at full run, 1 as recorded
     */
    public record Layer(List<String> sounds, float gain, By by, float pitch) {
        public String sound(int variant) { return sounds.get(variant >= 0 && variant < sounds.size() ? variant : 0); }
    }
}
