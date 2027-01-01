// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import java.util.Set;

/**
 * 0.1.11.470 (BASTION): one piece of equipment as the network sees it. This is a view, never the thing itself: the thing is where {@code place} says,
 * in a slot, on an entity or on a player, and only there. {@code id} stays with the piece for its whole life.
 *
 * @param type      what it is, the id of the item
 * @param family    what it is good for ("pickaxe", "helmet"): two of one family can stand in for each other if the player allows it
 * @param traits    what it can do beyond its type (silk touch, a module): a want may ask for some of them
 * @param treasured it carries something the player has worked for; it is never taken as a stand-in without asking
 * @param place     the store or facility that has it
 */
public record Asset(long id, String type, String family, Set<String> traits, double charge, double health, boolean treasured, long place) {
    public Asset {
        traits = Set.copyOf(traits);
    }

    public Asset at(long where) { return new Asset(id, type, family, traits, charge, health, treasured, where); }
}
