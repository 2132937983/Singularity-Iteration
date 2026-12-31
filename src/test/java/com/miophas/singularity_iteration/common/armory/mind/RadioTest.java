package com.miophas.singularity_iteration.common.armory.mind;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.armory.mind.Radio.Call;
import com.miophas.singularity_iteration.common.armory.mind.Radio.Weight;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;

/** 0.1.11.451: what a player hears on the radio is true, rare and in the right order. */
class RadioTest {
    private final Radio<String> radio = new Radio<>();
    private final List<String> heard = new ArrayList<>();
    private long now = 1000;

    private boolean offer(String text, Weight weight, String about, int lasts, BooleanSupplier still) {
        boolean taken = radio.offer(new Call<>(text, weight, about, text, now + lasts, still), now);
        listen();
        return taken;
    }
    private boolean offer(String text, Weight weight, String about) { return offer(text, weight, about, 100, () -> true); }
    private void listen() {
        Call<String> call = radio.next(now);
        if (call != null) heard.add(call.what());
    }
    private void pass(int ticks) { for (int i = 0; i < ticks; i++) { now++; listen(); } }

    @Test
    void oneSpeaksAtATime() {
        offer("two is hit", Weight.ALERT, "a");
        offer("three is hit", Weight.ALERT, "b");
        offer("four is hit", Weight.ALERT, "c");
        assertEquals(List.of("two is hit"), heard);
        pass(Radio.AIR - 1);
        assertEquals(1, heard.size(), "it cut in: " + heard);
        pass(Radio.AIR + 2);
        assertEquals(3, heard.size(), heard.toString());
    }

    @Test
    void aFallComesFirst() {
        offer("reserve is out", Weight.NEWS, "a");
        offer("three guards", Weight.NEWS, "b");
        offer("one is hit", Weight.ALERT, "c");
        offer("falling", Weight.RESCUE, "d");
        pass(Radio.CUT_IN + 1);
        assertEquals(List.of("reserve is out", "falling"), heard);
        pass(80);
        assertEquals(List.of("reserve is out", "falling", "one is hit", "three guards"), heard);
    }

    /** What is over before its turn is never said. */
    @Test
    void nothingIsSaidThatIsNotTrueAnyMore() {
        boolean[] falls = {true};
        offer("reserve is out", Weight.NEWS, "a");
        offer("on my way", Weight.RESCUE, "fall", 60, () -> falls[0]);
        falls[0] = false;
        pass(200);
        assertEquals(List.of("reserve is out"), heard);
    }

    @Test
    void newsThatCameTooLateIsNoNews() {
        offer("one", Weight.ALERT, "a");
        offer("two", Weight.ALERT, "b", 20, () -> true);
        pass(200);
        assertEquals(List.of("one"), heard);
    }

    /** "Got you" makes "on my way" pointless. */
    @Test
    void aLaterWordTakesThePlaceOfAnEarlierOne() {
        offer("one is hit", Weight.RESCUE, "x");
        offer("on my way", Weight.RESCUE, "fall");
        offer("got you", Weight.RESCUE, "fall");
        pass(200);
        assertEquals(List.of("one is hit", "got you"), heard);
    }

    @Test
    void theSameTroubleIsToldOnce() {
        for (int i = 0; i < 15; i++) { offer("low power", Weight.ALERT, "a"); pass(12); }
        assertEquals(1, heard.size(), heard.toString());
        pass(Radio.AGAIN);
        offer("low power", Weight.ALERT, "a");
        assertEquals(2, heard.size());
        for (int i = 0; i < 1250; i++) { offer("low power", Weight.ALERT, "a"); pass(1); }
        assertEquals(4, heard.size(), "a word that keeps coming back comes less and less: 20 s, then 40 s");
    }

    @Test
    void eachFallIsTold() {
        for (int i = 0; i < 5; i++) { offer("on my way", Weight.RESCUE, "fall"); pass(80); }
        assertEquals(5, heard.size());
    }

    @Test
    void smallTalkFillsOnlySilence() {
        offer("one is hit", Weight.ALERT, "a");
        assertFalse(offer("target", Weight.ASIDE, "b"));
        pass(Radio.AIR);
        assertTrue(offer("target", Weight.ASIDE, "b"));
        pass(100);
        assertEquals(List.of("one is hit", "target"), heard);
    }

    /** Forty bodies in trouble for ten minutes: the player still has pauses. */
    @Test
    void aBadDayStaysBearable() {
        java.util.Random dice = new java.util.Random(5);
        int minutes = 10;
        for (int t = 0; t < minutes * 1200; t++) {
            now++;
            if (dice.nextInt(30) == 0) { int who = dice.nextInt(4); offer("hit " + who + dice.nextInt(3), Weight.ALERT, "hit" + who); }
            if (dice.nextInt(60) == 0) offer("news " + dice.nextInt(6), Weight.NEWS, "n" + dice.nextInt(3));
            if (dice.nextInt(10) == 0) offer("aside " + dice.nextInt(9), Weight.ASIDE, "aside");
            listen();
        }
        long told = heard.stream().filter(h -> !h.startsWith("aside")).count();   // small talk is only read
        assertTrue(told < minutes * 15, told + " in " + minutes + " minutes");
        assertTrue(told > minutes * 5, "yet what matters gets through: " + told);
    }
}
