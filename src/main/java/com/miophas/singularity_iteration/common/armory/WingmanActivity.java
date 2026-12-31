// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.424 (Wingman decision layer): what a Wingman does in this tick, one of these, in the order of their priority.
 *
 * <p>Before, {@code customServerAiStep} asked fourteen questions in a row, and the first one that answered "yes" returned: what
 * the Wingman did was nowhere written down, and nothing ran when it stopped doing it. Now each tick {@link Agenda#choose} goes
 * down this list once; the first activity that {@link #run takes the tick} is the Wingman's activity, and a change is noted
 * (with its tick, for the tests and the debug view). The order and every check are the ones of 0.1.11.423: the behaviour has
 * not changed.
 *
 * <p>An activity may look at the tick and give it up ({@link #DEATH_GUARD} when the owner came back, {@link #ASSIST} when the
 * squadmate's attacker is gone): then the next one is asked, as before. {@link #reach} runs for an activity that is asked,
 * whether or not it takes the tick: the ground check before {@link #FINISHER} and the catch-up jump before {@link #ASSIST}
 * ran at that place in the chain.
 */
public enum WingmanActivity {
    /** Shot down: it falls and is secured ({@link WingmanHomeward#tickDowned}); chosen before everything else of the tick. */
    DOWNED,
    /** 0.1.11.445: between its bay in the full-size hall and the sky ({@link WingmanPassage}), whatever else there is to do. */
    PASSAGE {
        @Override boolean run(WingmanEntity w, Tick t) { return w.passage.tick(t.world, t.player); }
    },
    /** On the way home to the Armory. */
    HOMEWARD {
        @Override boolean run(WingmanEntity w, Tick t) {
            if (w.state() != WingmanEntity.RETURNING) return false;
            w.footing.setGround(false);
            w.homeward.tickReturn(t.world);
            return true;
        }
    },
    /** Guards the place where its owner died. */
    DEATH_GUARD {
        @Override boolean run(WingmanEntity w, Tick t) { return w.duty.deathGuard && w.duty.tickDeathGuard(t.world, t.player, t.ownerHere); }
    },
    /** Its owner watches as a spectator: it holds still for a while. */
    SPECTATOR_WAIT {
        @Override boolean run(WingmanEntity w, Tick t) {
            if (!t.waiting) return false;
            w.setDeltaMovement(w.getDeltaMovement().scale(0.6));
            w.target = null;
            return true;
        }
    },
    /** Its owner is not in this world and nothing else keeps it busy: it does nothing (it is sent home elsewhere). */
    OWNER_AWAY {
        @Override boolean run(WingmanEntity w, Tick t) {
            return !t.ownerHere && !w.swap.running() && !w.special.rescuing() && w.special.cleanSlate < 0;
        }
    },
    /** Flown by its owner (the pilot key). */
    PILOTED {
        @Override boolean run(WingmanEntity w, Tick t) {
            if (w.special.pilot == null) return false;
            w.footing.setGround(false);
            w.special.tickPiloted();
            return true;
        }
    },
    /** The Clean Slate protocol. */
    CLEAN_SLATE {
        @Override boolean run(WingmanEntity w, Tick t) {
            if (w.special.cleanSlate < 0) return false;
            w.footing.setGround(false);
            w.special.tickCleanSlate();
            return true;
        }
    },
    /** An emergency rescue of its owner. */
    RESCUE {
        @Override boolean run(WingmanEntity w, Tick t) {
            if (!w.special.rescuing()) return false;
            w.footing.setGround(false);
            w.special.tickRescue(t.player, t.ownerHere);
            return true;
        }
    },
    /** Brings its owner a suit and takes the worn one. */
    SUIT_SWAP {
        @Override boolean run(WingmanEntity w, Tick t) {
            if (!w.swap.running()) return false;
            w.footing.setGround(false);
            w.swap.tickSwap(t.player, t.ownerHere);
            return true;
        }
    },
    /** 0.1.11.450: has a squadmate that was shot down on its line, and flies it out ({@link WingmanTow}). */
    TOW {
        @Override boolean run(WingmanEntity w, Tick t) {
            if (!w.tow.carries()) return false;
            w.footing.setGround(false);
            w.tow.carry(WingmanSquad.of(t.player).think(t.player), t.player);
            return true;
        }
    },
    /** A squad finisher. From here on the owner is in this world, and the Wingman may go on foot. */
    FINISHER {
        @Override void reach(WingmanEntity w, Tick t) { w.footing.updateGround(t.player); }
        @Override boolean run(WingmanEntity w, Tick t) {
            if (w.special.finisherTicks <= 0) return false;
            w.special.tickFinisher();
            return true;
        }
    },
    /** Breaks off at its owner's order and keeps by the owner. */
    RETREAT {
        @Override boolean run(WingmanEntity w, Tick t) {
            if (w.duty.fallBackTicks <= 0) return false;
            w.duty.tickRetreat(t.player);
            return true;
        }
    },
    /** Badly hurt: breaks off by itself and mends by its owner, a squadmate takes its attackers (0.1.11.427). */
    WITHDRAW {
        @Override boolean run(WingmanEntity w, Tick t) { return w.duty.tickWithdraw(t.player); }
    },
    /** An order of its owner (focus, move, hold, suppress): it replaces the mode and the leash. */
    ORDER {
        @Override boolean run(WingmanEntity w, Tick t) {
            if (w.duty.order == WingmanOrder.NONE) return false;
            w.duty.tickOrder(t.world, t.player);
            return true;
        }
    },
    /** Goes for the mob that hurt a squadmate who called for help. Too far from its owner, it catches up first. */
    ASSIST {
        @Override void reach(WingmanEntity w, Tick t) {
            if (w.helm.farOff(t.player)) w.helm.catchUp(t.player);
        }
        @Override boolean run(WingmanEntity w, Tick t) { return w.targeting.tickAssist(t.world, t.player); }
    },
    /** Judges for itself: protects its owner, else fights the threats round it, else follows. */
    AUTO {
        @Override boolean run(WingmanEntity w, Tick t) {
            if (w.mode() != WingmanMode.AUTO) return false;
            w.duty.tickAuto(t.world, t.player);
            return true;
        }
    },
    /** Called back: keeps by its owner. */
    CLOSE {
        @Override boolean run(WingmanEntity w, Tick t) {
            w.duty.tickClose(t.world, t.player);
            return true;
        }
    },
    /** Nothing took the tick. */
    NONE;

    private static final WingmanActivity[] VALUES = values();

    /** What this tick knows of the owner. {@code player} is null when the owner is not online. */
    record Tick(ServerLevel world, @Nullable ServerPlayer player, boolean ownerHere, boolean waiting) {}

    /** Runs when the choice comes to this activity, before {@link #run}. */
    void reach(WingmanEntity w, Tick t) {}

    /** Does this activity's tick when it applies; false when it does not (the next one is asked). */
    boolean run(WingmanEntity w, Tick t) { return false; }

    /** A Wingman's activity, and since when. Not saved: it is chosen again each tick. */
    public static final class Agenda {
        private WingmanActivity current = NONE, previous = NONE;
        private int since;

        /** The activity of the last tick. */
        public WingmanActivity current() { return current; }
        /** The one before it. */
        public WingmanActivity previous() { return previous; }
        /** The Wingman's tick count when the current activity began. */
        public int since() { return since; }

        /** Notes {@code now} as the activity of this tick. */
        void note(WingmanEntity w, WingmanActivity now) {
            if (now == current) return;
            WingmanNavDebug.changed(w, current, now, w.tickCount - since);
            w.slots.leave();   // 0.1.11.425: another activity leaves the attack ring
            previous = current;
            current = now;
            since = w.tickCount;
        }

        /** Asks the activities from {@link #PASSAGE} on, in order; the first that takes the tick is noted and returned. */
        WingmanActivity choose(WingmanEntity w, Tick t) {
            WingmanActivity taken = NONE;
            for (WingmanActivity a : VALUES) {
                if (a == DOWNED || a == NONE) continue;
                a.reach(w, t);
                if (a.run(w, t)) { taken = a; break; }
            }
            // 0.1.11.450: only these have to do with a line; an order in the middle of it left the beam and its sound on
            if (taken != AUTO && taken != CLOSE && taken != ASSIST && taken != TOW && taken != RESCUE) w.tow.idle();
            note(w, taken);
            return taken;
        }
    }
}
