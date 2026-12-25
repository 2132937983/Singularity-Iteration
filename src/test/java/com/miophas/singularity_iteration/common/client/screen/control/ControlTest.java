package com.miophas.singularity_iteration.common.client.screen.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import org.junit.jupiter.api.Test;

/** 0.1.11.446: the rules that every screen shares (docs/dev/nexus/interaction.md). */
class ControlTest {
    private long now = 10_000;

    @Test
    void steps() {
        assertEquals(1, Steps.factor(false, false));
        assertEquals(10, Steps.factor(true, false));
        assertEquals(100, Steps.factor(false, true));
        assertEquals(1000, Steps.factor(true, true));
        assertEquals(1, Steps.wheel(0.25));   // a touch pad sends small parts of a notch
        assertEquals(-1, Steps.wheel(-3));
        assertEquals(1, Steps.choice(0));
        assertEquals(-1, Steps.choice(1));
        assertEquals(0, Steps.choice(2));
    }

    /** Two rows of buttons and a narrow one below: the arrow keys keep to the row or column and stop at the edge. */
    @Test
    void theArrowKeysGoToTheNextControl() {
        Pointer.Spots spots = new Pointer.Spots().from(100, 50);
        for (int i = 0; i < 6; i++) spots.add(i % 3 * 30, i / 3 * 20, 28, 14);
        spots.add(2, 40, 10, 10);
        var all = spots.all();
        assertSame(all.get(1), Pointer.next(all, 114, 57, 1, 0));
        assertSame(all.get(3), Pointer.next(all, 114, 57, 0, 1));
        assertSame(all.get(6), Pointer.next(all, 114, 77, 0, 1));
        assertSame(all.get(3), Pointer.next(all, 107, 95, 0, -1));
        assertNull(Pointer.next(all, 114, 57, -1, 0));
        assertNull(Pointer.next(all, 114, 57, 0, -1));
        assertSame(all.get(0), Pointer.next(all, 20, 57, 1, 0), "from outside the window");
    }

    /** A list that knows only which row is under a point still gives one place for each row. */
    @Test
    void aListIsScannedForItsRows() {
        var rows = new Pointer.Spots().from(10, 20).scan(0, 0, 60, 36, (x, y) -> y < 44 ? (int) (y - 20) / 12 : -1).all();
        assertEquals(2, rows.size());
        assertTrue(rows.get(0)[1] >= 20 && rows.get(0)[1] + rows.get(0)[3] <= 32);
        assertTrue(rows.get(1)[1] >= 32 && rows.get(1)[1] + rows.get(1)[3] <= 44);
    }

    @Test
    void theSecondPressConfirms() {
        Twice twice = new Twice(() -> now);
        assertFalse(twice.press("clear 1"));
        assertTrue(twice.asks("clear 1"));
        now += 100;
        assertFalse(twice.press("clear 1"), "a double click is one press");
        now += 400;
        assertTrue(twice.press("clear 1"));
        assertFalse(twice.asks("clear 1"));
    }

    @Test
    void theQuestionIsAboutOneThing() {
        Twice twice = new Twice(() -> now);
        twice.press("clear 1");
        now += 400;
        assertFalse(twice.press("clear 2"), "another line is another question");
        now += Twice.ASK;
        assertFalse(twice.asks("clear 2"), "the question ends by itself");
        assertFalse(twice.press("clear 2"));
        twice.forget();
        now += 400;
        assertFalse(twice.press("clear 2"));
    }

    @Test
    void oneRequestAtATime() {
        Pending pending = new Pending(() -> now);
        int[] sent = {0};
        assertTrue(pending.send("buy", () -> sent[0]++));
        assertTrue(pending.waits());
        now += 1000;
        assertFalse(pending.send("buy", () -> sent[0]++), "no answer yet");
        assertTrue(pending.send("sell", () -> sent[0]++), "another request");
        pending.answered();
        assertFalse(pending.waits());
        assertFalse(pending.send("sell", () -> sent[0]++), "too soon after the first");
        now += Pending.DOUBLE_CLICK;
        assertTrue(pending.send("sell", () -> sent[0]++));
        now += Pending.LOST;
        assertTrue(pending.send("sell", () -> sent[0]++), "the answer was lost");
        assertEquals(4, sent[0]);
    }

    /** What {@code MachineMenu#clickMenuButton} takes out of the button number. */
    @Test
    void aStepIsOneButtonNumber() {
        for (int setting : new int[] {0, 7, 255}) for (int by : new int[] {1, -1, 1000, -1000, Short.MAX_VALUE, Short.MIN_VALUE}) {
            int button = MachineMenu.step(setting, by);
            assertEquals(1, button >>> 24);
            assertEquals(setting, button >> 16 & 0xFF);
            assertEquals(by, (short) button);
        }
        assertEquals(Short.MAX_VALUE, (short) MachineMenu.step(3, 1_000_000), "a step too large is cut, not turned round");
    }
}
