// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** One place of the wheel (0.1.11.447): a fixed order ({@link WheelAction}), a scheme of the suit or one of its actions. */
public interface WheelSlot {
    /** A 7 by 7 pixel sign, row by row ('#' set); not used when there is an {@link #item}. */
    String sign();
    /** The unit that does it, drawn in place of a sign. */
    default ItemStack item() { return ItemStack.EMPTY; }
    /** What it says; {@code at} is what the crosshair was on, or null. */
    Component text(@Nullable CommandWheelClient.Target at);
    /** The one line under the wheel that says what the slot does. */
    Component describe();
    /** It is on now. */
    default boolean current() { return false; }
    /** A step that cannot be taken back. */
    default boolean dangerous() { return false; }
    /** Only the entanglement relay gives it. */
    default boolean needsRelay() { return false; }
    /** 0..1 of a wait that is over or of a price that is there; the rim shows it. */
    default float charged() { return 1; }
    boolean enabled(boolean orderable, boolean aimed);
    /** Why it does not work now. */
    Component refusal();
    /** Runs it, after the wheel closed. */
    void run(CommandWheelClient.Target target, boolean shift);
}
