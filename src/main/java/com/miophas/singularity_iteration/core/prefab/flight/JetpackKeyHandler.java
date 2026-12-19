// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.prefab.flight;

import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import net.minecraft.world.entity.player.Player;

/** Side-local input snapshots. The two existing packet layouts retain their own bit-four meaning. */
public class JetpackKeyHandler {
    private static final int JUMP = 1 << 0;
    private static final int BOOST = 1 << 1;
    private static final int FORWARD = 1 << 2;
    private static final int SNEAK = 1 << 3;
    private static final int MODE = 1 << 4;
    private static final int VALID_MASK = JUMP | BOOST | FORWARD | SNEAK | MODE;
    private static final EntityState<Snapshot> KEYS = EntityState.kept();
    private static final Snapshot EMPTY = new Snapshot(0, false);
    private record Snapshot(int bits, boolean safety) {}

    /**
     * @deprecated since 0.1.11.359: its only caller, the separate jetpack key packet, is removed. The keys arrive through
     * {@link #processKeyboardUpdate}. Kept for addons until the next API major version.
     */
    @Deprecated(since = "0.1.11.359")
    public static void processKeyUpdate(Player player, int keyState) {
        if (player == null) return;
        Snapshot previous = state(player);
        update(player, keyState & VALID_MASK, previous.safety);
    }

    /** KeyboardStatePacket uses bit four for safety, unlike the mode bit of the removed jetpack key packet. */
    public static void processKeyboardUpdate(Player player, int keyState) {
        if (player == null) return;
        Snapshot previous = state(player);
        update(player, (previous.bits & MODE) | (keyState & (VALID_MASK ^ MODE)),
                (keyState & MODE) != 0);
    }

    private static void update(Player player, int bits, boolean safety) {
        if (bits == 0 && !safety) KEYS.remove(player);
        else KEYS.put(player, new Snapshot(bits, safety));
    }

    private static Snapshot state(Player player) {
        return player == null ? EMPTY : KEYS.getOrDefault(player, EMPTY);
    }

    public static boolean isJumpKeyDown(Player player) { return (state(player).bits & JUMP) != 0; }
    public static boolean isForwardKeyDown(Player player) { return (state(player).bits & FORWARD) != 0; }
    public static boolean isSneakKeyDown(Player player) { return (state(player).bits & SNEAK) != 0; }
    public static boolean isModeSwitchKeyDown(Player player) { return (state(player).bits & MODE) != 0; }
    public static boolean isAltKeyDown(Player player) { return isModeSwitchKeyDown(player); }
    public static boolean isBoostKeyDown(Player player) { return (state(player).bits & BOOST) != 0; }
    public static boolean isSafetyKeyDown(Player player) { return state(player).safety; }

    public static void removePlayer(Player player) {
        if (player != null) KEYS.remove(player);
    }

    /** @deprecated since 0.1.11.417: the keys are kept on the player and end with it. Does nothing; kept until the next API major version. */
    @Deprecated(since = "0.1.11.417")
    public static void clearServerStates() { }
    /** @deprecated since 0.1.11.417: see {@link #clearServerStates}. */
    @Deprecated(since = "0.1.11.417")
    public static void clearClientStates() { }

    public static class KeyState {
        public boolean jump;
        public boolean forward;
        public boolean sneak;
        public boolean modeSwitch;
        public boolean sprint;

        public int toInt() {
            int result = 0;
            if (jump) result |= JUMP;
            if (sprint) result |= BOOST;
            if (forward) result |= FORWARD;
            if (sneak) result |= SNEAK;
            if (modeSwitch) result |= MODE;
            return result;
        }

        public static KeyState fromInt(int bits) {
            KeyState state = new KeyState();
            state.jump = (bits & JUMP) != 0;
            state.sprint = (bits & BOOST) != 0;
            state.forward = (bits & FORWARD) != 0;
            state.sneak = (bits & SNEAK) != 0;
            state.modeSwitch = (bits & MODE) != 0;
            return state;
        }
    }
}
