// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import com.miophas.singularity_iteration.common.bastion.plan.Nature.Care;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 0.1.11.470 (BASTION): one piece of equipment as the network sees it. This is a view, never the thing itself: the thing is where {@code place} says,
 * in a slot, on an entity or on a player, and only there. {@code id} stays with the piece for its whole life.
 *
 * @param type      what it is, the id of the item
 * @param family    what it is good for ("pickaxe", "helmet"): two of one family can stand in for each other if the player allows it. Empty: nobody knows
 * @param traits    what it can do beyond its type, and how well (silk touch 1, efficiency 5): a want may ask for some of them
 * @param care      how much of its owner's work is in it: only what is {@link Care#PLAIN} is ever taken without asking
 * @param place     the store or facility that has it
 */
public record Asset(long id, String type, String family, Map<String, Integer> traits, double charge, double health, Care care, long place) {
    public Asset { traits = Map.copyOf(traits); }

    /** What it can do is known only by name; treasured: it is somebody's own. */
    public Asset(long id, String type, String family, Set<String> traits, double charge, double health, boolean treasured, long place) {
        this(id, type, family, once(traits), charge, health, treasured ? Care.UNIQUE : Care.PLAIN, place);
    }

    public boolean treasured() { return care != Care.PLAIN; }

    public Asset at(long where) { return new Asset(id, type, family, traits, charge, health, care, where); }

    /** Each of them at least once: who knows no levels asks for none. */
    static Map<String, Integer> once(Set<String> traits) {
        Map<String, Integer> out = new HashMap<>();
        for (String t : traits) out.put(t, 1);
        return out;
    }
}
