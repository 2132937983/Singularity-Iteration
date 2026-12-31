package com.miophas.singularity_iteration.common.client.terminal;

import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot;
import com.miophas.singularity_iteration.common.client.screen.UiSound;
import com.miophas.singularity_iteration.common.menu.wiring.EnergyTerminalMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * 0.1.11.451: what the net does while a player has its terminal open: a device joins or leaves, the supply falls short and
 * recovers. What was so when the screen opened is silent. A shortage must last for {@link #STEADY} samples (one a second), and
 * after a change of the supply nothing more is said about it for {@link #QUIET} milliseconds.
 */
public final class TerminalSounds {
    private TerminalSounds() {}

    private static final int STEADY = 3;
    private static final long NODE_GAP = 950, QUIET = 10_000;
    private static boolean strained;
    private static int turning;
    private static long nodeAt, supplyAt;

    /** A sample from the server, before the menu takes it. */
    public static void sample(EnergyTerminalMenu menu, EnergyNetworkSnapshot next) {
        EnergyNetworkSnapshot old = menu.snapshot();
        boolean first = menu.syncCount() == 0;
        if (first) say(mio_icif_sounds.TERMINAL_LOGIN);
        if (first || old.global != next.global) {   // another part of the net is shown: nothing happened in it
            strained = tripped(next) || short_(next, 0.9F);
            turning = 0;
            supplyAt = 0;
            return;
        }
        if (next.gameTime == old.gameTime) return;   // the answer to a key, not a sample
        long now = Util.getMillis();
        nodes(old, next, now);
        supply(next, now);
    }

    /** The player closes the terminal (the screens of the terminal change without this). */
    public static void left() { say(mio_icif_sounds.TERMINAL_LOGOUT); }

    private static void nodes(EnergyNetworkSnapshot old, EnergyNetworkSnapshot next, long now) {
        if (old.truncated || next.truncated || now - nodeAt < NODE_GAP) return;
        Set<BlockPos> before = places(old), after = places(next);
        if (before.equals(after)) return;
        nodeAt = now;
        say(before.containsAll(after) ? mio_icif_sounds.TERMINAL_DISCONNECT : mio_icif_sounds.TERMINAL_CONNECT);
    }

    private static Set<BlockPos> places(EnergyNetworkSnapshot s) {
        Set<BlockPos> places = new HashSet<>();
        for (var d : s.devices) places.add(d.pos());
        return places;
    }

    private static void supply(EnergyNetworkSnapshot s, long now) {
        boolean tripped = tripped(s), other = strained ? !tripped && !short_(s, 0.98F) : tripped || short_(s, 0.9F);
        turning = other ? turning + 1 : 0;
        if (turning < STEADY && !(other && tripped) || now - supplyAt < QUIET) return;
        strained = !strained;
        turning = 0;
        supplyAt = now;
        say(strained ? mio_icif_sounds.TERMINAL_OVERLOAD : mio_icif_sounds.TERMINAL_NORMAL);
    }

    /** A breaker or fuse is open because too much went through it. */
    private static boolean tripped(EnergyNetworkSnapshot s) {
        for (var b : s.breakers) if (b.state() != 0 && b.cause() == 1) return true;
        return false;
    }

    /** The loads get less than {@code share} of what they ask for, or a critical load goes short. */
    private static boolean short_(EnergyNetworkSnapshot s, float share) { return s.demandRatio() < share || s.criticalShortfall > 0; }

    private static void say(DeferredHolder<SoundEvent, SoundEvent> sound) { UiSound.play(sound, 1.0F, UiSound.EVENT); }
}
