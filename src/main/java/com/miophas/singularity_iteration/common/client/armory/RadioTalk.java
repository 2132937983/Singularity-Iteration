// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanCallouts.Kind;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts.Tone;
import java.util.Locale;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.454: how a line of the squad radio sounds, and when. The server says one thing at a time, but a spoken line takes longer than
 * the tone it counts with: here one waits for the other, a pressing word cuts the smaller one off, and what waited too long is not said.
 *
 * <p>Each number of the squad has its own voice, so one hears who speaks before the number is out. Knows nothing of the client; time
 * in ticks.
 */
public final class RadioTalk<T> {
    /**
     * @param first what is heard at once
     * @param then  the words after the number, null without any
     * @param later ticks from the first to them
     * @param ticks how long all of it keeps the channel
     */
    public record Saying(String first, @Nullable String then, int later, int ticks) {
        public boolean spoken() { return first.startsWith("tac.en."); }
    }

    private static final String[] VOICES = {"sentinel", "recon", "vector", "bastion"}, NUMBERS = {"one", "two", "three", "four"};
    /** Ticks a number takes with the breath after it. */
    private static final int[] NUMBER = {11, 12, 12, 13};
    private static final int TONE = 10;

    /** The tone of a line, null for one that is only read. */
    @Nullable
    public static Saying tone(Tone tone) { return tone == Tone.NONE ? null : new Saying("tac." + tone.name().toLowerCase(Locale.ROOT), null, 0, TONE); }

    /**
     * The words of a line, null when nobody has recorded them. {@code who}: the number of the one who speaks; above four, and for two of
     * the same number, there is none, and nobody guesses. {@code other}: the number it speaks of, 0 for none.
     */
    @Nullable
    public static Saying voice(Kind kind, int who, int other) {
        String word = "tac.en.suit." + kind.name().toLowerCase(Locale.ROOT);
        switch (kind) {
            case ALL_BACK: return new Saying(word, null, 0, 33);
            case ECLIPSE_DARK: return new Saying(word, null, 0, 35);
            case ECLIPSE_OVER: return new Saying(word, null, 0, 19);
            default: break;
        }
        boolean named = kind == Kind.RELIEF && other >= 1 && other <= 4 && other != who;
        int ticks = switch (kind) {
            case BREAK_DRIVE, BREAK_OFF -> 35;
            case RELIEF -> named ? 24 : 31;
            case RESCUING -> 36;
            case CAUGHT -> 29;
            case DOWN -> 27;
            case REINFORCE -> 33;
            default -> 0;
        };
        if (ticks == 0 || who < 1 || who > 4) return null;
        String voice = "tac.en." + VOICES[who - 1] + '.';
        return new Saying(voice + NUMBERS[who - 1], voice + kind.name().toLowerCase(Locale.ROOT) + (named ? "_" + other : ""), NUMBER[who - 1], NUMBER[who - 1] + ticks);
    }

    /** What waited longer than this is said by nobody: one has read it by now. */
    static final int STALE = 30;

    private record Call<T>(T what, int weight, int ticks, long came) {}
    @Nullable private Call<T> speaks, waits;
    private long ends = Long.MIN_VALUE;

    /** Takes a line on. True when whoever speaks now is cut off for it. Of two that wait, the heavier or the newer one stays. */
    public boolean offer(T what, int weight, int ticks, long now) {
        if (waits == null || weight >= waits.weight) waits = new Call<>(what, weight, ticks, now);
        if (speaks == null || now >= ends || weight <= speaks.weight) return false;
        ends = now;
        return true;
    }

    /** What begins in this tick, or null. */
    @Nullable
    public T next(long now) {
        if (waits == null || now < ends) return null;
        Call<T> call = waits;
        waits = null;
        if (now - call.came > STALE) return null;
        speaks = call;
        ends = now + call.ticks;
        return call.what;
    }

    public void clear() {
        speaks = waits = null;
        ends = Long.MIN_VALUE;
    }
}
