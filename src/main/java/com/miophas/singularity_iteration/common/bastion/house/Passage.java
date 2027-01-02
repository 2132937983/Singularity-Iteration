// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.house;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** 0.1.11.488: what opens for who comes, as the rest of a base knows it: a gate of the modules, and a drive with what it opens. */
public interface Passage {
    /** It is kept open by hand; redstone keeps it open; it opens for its own people only; it is open or opens. */
    boolean held();
    boolean powered();
    boolean closed();
    boolean opens();
    /** One goes up and down through it. */
    boolean roof();
    /** A roof that is open only because somebody flies through. */
    boolean flies();
    boolean belongsTo(Player player);
    void use(ServerPlayer player);
    /** Something of its owner goes out or comes in along this line in a moment. */
    void expects(Vec3 from, Vec3 to, int ticks);
    /** 0.1.11.489: its people are called: a way through a wall is open from one world time until another. */
    default void readies(long from, long until) { }
}
