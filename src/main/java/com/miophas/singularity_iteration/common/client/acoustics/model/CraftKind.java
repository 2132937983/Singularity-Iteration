// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.model;

import java.util.List;
import java.util.Map;

/**
 * 0.1.11.451: what a moving body sounds like: a thruster pack, a flying suit, a Wingman. Data
 * ({@code assets/<namespace>/acoustics/crafts.json}).
 *
 * @param level loudness in dB right beside it, 0 as loud as a machine at arm's length
 * @param carry metres after which it has lost 3 dB
 * @param reach blocks from which on nobody listens for it
 * @param rear  dB between the nozzle side and the front
 * @param fast  the speed in m/s that counts as 1 for {@link By#SPEED} and {@link By#WIND}
 * @param up    seconds to run up
 * @param down  seconds to run down
 * @param simple the one loop that stands for it when this system is off
 * @param events {@code start}, {@code stop}, {@code cut} (no power), {@code boost}, {@code load}, {@code enter} and {@code leave} (water)
 */
public record CraftKind(String name, float level, float carry, float reach, float rear, float fast, float up, float down, String simple, List<Layer> layers, Map<String, Kind.Layer> events) {

    /**
     * What a part follows; all are 0..1. WATER is the push of a drive that is under water. WEAR is how badly the drive runs; BEARING, CORE
     * and SHELL (0.1.11.454) say what of the body is worn: the thrusters, what feeds them, everything else that is bolted on.
     */
    public enum By { RUN, THRUST, BOOST, SPEED, WIND, FIELD, CHARGE, WEAR, WATER, BEARING, CORE, SHELL }

    /**
     * One recording of a craft.
     *
     * @param sounds  one sound event, or one for each {@link Craft#variant} of the work or the suit; "" for none
     * @param idle    dB when the driver is at 0; -40 and below is silence
     * @param slow    playing speed at 0
     * @param quick   playing speed at 1
     * @param inside  dB on top for the one who flies it
     * @param outside dB on top for everybody else
     */
    public record Layer(List<String> sounds, By by, float gain, float idle, float slow, float quick, float inside, float outside) {
        public String sound(int variant) { return sounds.get(variant >= 0 && variant < sounds.size() ? variant : 0); }
    }
}
