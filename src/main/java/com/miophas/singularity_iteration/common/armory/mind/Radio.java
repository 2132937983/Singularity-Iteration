package com.miophas.singularity_iteration.common.armory.mind;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * 0.1.11.451: the one channel a squad has to its owner. One voice at a time, the pressing word first; a word that waited is asked
 * once more whether it is still true, and goes unsaid when it is not or when it comes too late. The same trouble is told once.
 *
 * <p>Time in ticks. Knows nothing of the world: {@code T} is whatever is sent.
 */
public final class Radio<T> {
    /** What a word is worth. */
    public enum Weight {
        /** Small talk: now or never, and only when nobody else speaks. */
        ASIDE,
        /** The squad: who comes, who goes, who takes over. */
        NEWS,
        /** A suit in trouble. */
        ALERT,
        /** A life in the air. */
        RESCUE
    }

    /**
     * @param about what it is about: later words about the same thing replace those that still wait
     * @param word  which word of those: not said again within {@link #AGAIN}, and the longer the oftener it was said
     * @param until the tick after which it is no news any more
     * @param still asked right before it is sent
     */
    public record Call<T>(T what, Weight weight, String about, String word, long until, BooleanSupplier still) { }

    /**
     * Ticks a spoken word keeps the channel; after how many a heavier one may cut in; within how many a word is not repeated. A word
     * that keeps coming back waits twice as long each time, up to eight times; a fall is told each time.
     */
    public static final int AIR = 34, CUT_IN = 12, AGAIN = 200, FALL_AGAIN = 60;
    /** More than these do not wait: whoever hears four reports in a row has no use for a fifth. */
    private static final int WAITING = 4;

    private final List<Call<T>> waiting = new ArrayList<>();
    private record Said(long at, int times, Weight weight) {
        int pause() { return weight == Weight.RESCUE ? FALL_AGAIN : AGAIN << Math.min(times - 1, 3); }
    }
    private final Map<String, Said> said = new HashMap<>();
    private long since = Long.MIN_VALUE / 2;
    private Weight last = Weight.ASIDE;

    /**
     * What the owner has had to listen to: one for each word, and in {@link #FORGET} ticks one is forgotten. News wait for a calm
     * moment, trouble only when there was a lot of it; a life never waits.
     */
    private double talk;
    private static final int FORGET = 100;
    private static final double[] ENOUGH = {1.5, 3, 4, 1000};

    private boolean free(Weight weight, long now) {
        if (Math.max(0, talk - (now - since) / (double) FORGET) >= ENOUGH[weight.ordinal()]) return false;
        return now - since >= AIR || weight.ordinal() > last.ordinal() && now - since >= CUT_IN;
    }

    /** Takes a word on. False when it will not be said: said just now, nobody listens to small talk, too much waits already. */
    public boolean offer(Call<T> call, long now) {
        Said before = said.get(call.word);
        if (before != null && now - before.at < before.pause()) return false;
        for (Call<T> w : waiting) if (w.word.equals(call.word)) return true;
        if (call.weight == Weight.ASIDE && (!waiting.isEmpty() || !free(Weight.ASIDE, now))) return false;
        waiting.removeIf(w -> w.about.equals(call.about) && w.weight.ordinal() <= call.weight.ordinal());
        if (waiting.size() >= WAITING) {
            Call<T> least = waiting.get(0);
            for (Call<T> w : waiting) if (w.weight.ordinal() < least.weight.ordinal()) least = w;
            if (least.weight.ordinal() >= call.weight.ordinal()) return false;
            waiting.remove(least);
        }
        waiting.add(call);
        return true;
    }

    /** The word to be said in this tick, or null. */
    public Call<T> next(long now) {
        waiting.removeIf(w -> now > w.until || !w.still.getAsBoolean());
        Call<T> best = null;
        for (Call<T> w : waiting) if (best == null || w.weight.ordinal() > best.weight.ordinal()) best = w;
        if (best == null || !free(best.weight, now)) return null;
        waiting.remove(best);
        talk = Math.max(0, talk - Math.min(1000, now - since) / (double) FORGET) + (best.weight == Weight.ASIDE ? 0 : 1);
        since = now;
        last = best.weight;
        Said before = said.get(best.word);
        said.put(best.word, new Said(now, before != null && now - before.at < 2L * before.pause() ? before.times + 1 : 1, best.weight));
        if (said.size() > 64) said.values().removeIf(t -> now - t.at >= 2L * t.pause());
        return best;
    }

    public boolean idle() { return waiting.isEmpty(); }
}
