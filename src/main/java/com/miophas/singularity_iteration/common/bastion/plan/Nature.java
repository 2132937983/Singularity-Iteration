// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import java.util.Map;
import java.util.Set;

/**
 * 0.1.11.480 (LATTICE): what sets a piece apart from one that has just been made. It is told by everything on it that its kind does not have by itself, and not by a list of what is
 * worth something: what nobody here has heard of, a component of another mod for example, counts as somebody's own. So a mistake keeps a thing where it is.
 *
 * @param traits what it can do beyond its kind, and how well: the enchantments with their levels
 */
public record Nature(Care care, Map<String, Integer> traits) {
    /** How much of somebody's work is in a piece. */
    public enum Care {
        /** As it was made. What is worn or empty, or what one click sets otherwise, makes no difference. */ PLAIN,
        /** Enchanted, and nothing else: another one with the same enchantments is as good. */ WORKED,
        /** It has a name, modules, something in it, or anything else that is known to nobody but its owner. */ UNIQUE
    }

    /** What changes by use alone. */
    private static final Set<String> USE = Set.of("minecraft:damage", "minecraft:repair_cost", "mio_icif:battery_energy");
    private static final String ENCHANTMENTS = "minecraft:enchantments", DATA = "minecraft:custom_data";
    /** The number by which a thing is known again, and the time of a repair: both say nothing of the thing itself. */
    private static final Set<String> OURS = Set.of("mio_icif_home", "mio_icif_repair_until", "energy");

    public Nature { traits = Map.copyOf(traits); }

    /**
     * @param components the components that are not those of its kind, also those that were taken away
     * @param data       the names in its custom data; true: a number or a switch
     * @param own        a thing of this mod: numbers in its data are modes, and a click sets them
     */
    public static Nature of(Set<String> components, Map<String, Boolean> data, Map<String, Integer> enchantments, boolean own) {
        boolean unique = false;
        for (String c : components) unique |= !USE.contains(c) && !c.equals(ENCHANTMENTS) && !c.equals(DATA);
        for (var d : data.entrySet()) unique |= !OURS.contains(d.getKey()) && !(own && d.getValue());
        return new Nature(unique ? Care.UNIQUE : enchantments.isEmpty() ? Care.PLAIN : Care.WORKED, enchantments);
    }
}
