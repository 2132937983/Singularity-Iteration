// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import java.util.ArrayList;
import java.util.List;

/** The things that happen once and are over by themselves (a jump, a landing, a hit). Time in seconds of the game. */
public final class FieldMoments {
    /** Shows one moment. @param age seconds since its start; @param t 0..1 of its life */
    @FunctionalInterface
    public interface Act { void show(FieldFrame frame, float age, float t); }

    private record Moment(double start, float life, Act act) {}

    /** More at once than anyone can see; the oldest go first. */
    private static final int MOST = 96;
    private final List<Moment> running = new ArrayList<>();

    public void add(double start, float life, Act act) {
        if (running.size() >= MOST) running.remove(0);
        running.add(new Moment(start, life, act));
    }

    public void clear() { running.clear(); }
    public boolean isEmpty() { return running.isEmpty(); }

    public void show(FieldFrame frame, double now) {
        if (running.isEmpty()) return;
        running.removeIf(m -> now - m.start > m.life || now < m.start - 60);   // the clock of another world: out as well
        for (int i = 0; i < running.size(); i++) {
            Moment m = running.get(i);
            float age = (float) (now - m.start);
            if (age >= 0) m.act.show(frame, age, age / m.life);
        }
    }
}
