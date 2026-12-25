// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

/**
 * 0.1.11.445: what happens when one Wingman's thinking fails (another mod's weapon or creature throws at it, say). The server and the
 * rest of the squad go on: this one logs it, forgets what it was at and hovers for a moment; when it happens again and again it takes
 * its gear home, the ordinary way. Only the choice of what to do while on duty is fenced in like this: the way home, the falling and
 * everything that moves items is not, an error there must not be passed over. In a development run nothing is caught.
 */
final class WingmanFault {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Ticks it hovers after a fault, ticks after which faults are forgotten, faults after which it goes home. */
    private static final int REST = 40, FORGET = 1200, MOST = 3;

    private int until, count, last;

    /** It rests from a fault now. */
    boolean resting(WingmanEntity w) {
        if (w.tickCount >= until || w.state() != WingmanEntity.ACTIVE) return false;
        w.setDeltaMovement(w.getDeltaMovement().scale(0.6));
        return true;
    }

    /** Takes {@code e} on, or throws it when it is none that may be passed over. */
    void caught(WingmanEntity w, RuntimeException e) {
        if (!FMLEnvironment.production || w.isRemoved() || w.state() != WingmanEntity.ACTIVE || w.swap.running() || w.special.cleanSlate >= 0) throw e;
        count = w.tickCount - last > FORGET ? 1 : count + 1;
        last = w.tickCount;
        until = w.tickCount + REST;
        LOGGER.error("Wingman {} of {} failed to think ({} of {}), activity {}, target {}", w.getId(), w.owner(), count, MOST, w.agenda.current(), w.target, e);
        w.target = null;
        w.targeting.assist = null;
        w.nav.reset();
        w.stuck.reset();
        w.helm.flier.reset();
        if (count < MOST) return;
        count = 0;
        w.homeward.startReturn(WingmanReason.FAULT, Component.translatable("message.mio_icif.wingman.mind_fault"));
    }
}
