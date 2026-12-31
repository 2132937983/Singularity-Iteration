// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.game;

import com.miophas.singularity_iteration.common.client.acoustics.field.Field;
import com.miophas.singularity_iteration.common.client.acoustics.field.Palette;
import com.miophas.singularity_iteration.common.client.acoustics.field.Room;
import com.miophas.singularity_iteration.common.client.acoustics.field.Route;
import com.miophas.singularity_iteration.common.client.acoustics.field.Space;
import com.miophas.singularity_iteration.common.client.acoustics.model.Emitter;
import com.miophas.singularity_iteration.common.client.acoustics.model.Machine;
import com.miophas.singularity_iteration.common.client.acoustics.model.Stage;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

/** The thread that searches the building. The game thread asks with a view and takes the answer a tick or two later. */
final class Listening {
    /** Without a view only the sources have moved: the last search of the building still holds. */
    private record Question(Surroundings.View view, double x, double y, double z, Emitter[] from, double[] places, float[] weights) {}
    private record Answer(Emitter[] from, Route[] routes, Room here, Room there, double millis) {}

    private final Palette palette;
    private final AtomicReference<Question> question = new AtomicReference<>();
    private final AtomicReference<Answer> answer = new AtomicReference<>();
    private volatile boolean busy, ended;
    private final Thread thread;
    double millis;

    Listening(Palette palette) {
        this.palette = palette;
        thread = new Thread(this::work, "SI acoustics field");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 2);
        thread.start();
    }

    void end() {
        ended = true;
        LockSupport.unpark(thread);
    }

    boolean busy() { return busy; }

    void ask(@javax.annotation.Nullable Surroundings.View view, double x, double y, double z, List<Emitter> emitters) {
        int n = emitters.size();
        Emitter[] from = emitters.toArray(new Emitter[0]);
        double[] places = new double[n * 3];
        float[] weights = new float[n];
        for (int i = 0; i < n; i++) {
            places[i * 3] = from[i].x;
            places[i * 3 + 1] = from[i].y;
            places[i * 3 + 2] = from[i].z;
            weights[i] = from[i] instanceof Machine machine ? (float) Math.pow(10, machine.kind.level() / 10) : 0;
        }
        busy = true;
        question.set(new Question(view, x, y, z, from, places, weights));
        LockSupport.unpark(thread);
    }

    /** Puts the last answer into the machines and everything else that sounds. */
    boolean take(Stage stage) {
        Answer got = answer.getAndSet(null);
        if (got == null) return false;
        for (int i = 0; i < got.from.length; i++) {
            got.from[i].route.set(got.routes[i]);
            got.from[i].routed = true;
        }
        if (got.here != null) {
            stage.rooms().here().set(got.here);
            if (got.there != null) stage.rooms().there().set(got.there);
            millis = got.millis;
        }
        return true;
    }

    private void work() {
        Field field = new Field();
        Space space = new Space(palette);
        while (!ended) {
            Question ask = question.getAndSet(null);
            if (ask == null) {
                LockSupport.park(this);
                continue;
            }
            try {
                answer.set(search(field, space, ask));
            } catch (RuntimeException failed) {
                Acoustics.failed("field", failed);
            }
            busy = false;
        }
    }

    private static Answer search(Field field, Space space, Question ask) {
        long from = System.nanoTime();
        Route[] routes = new Route[ask.from.length];
        if (ask.view == null) {
            for (int i = 0; i < routes.length; i++) field.route(ask.places[i * 3], ask.places[i * 3 + 1], ask.places[i * 3 + 2], routes[i] = new Route());
            return new Answer(ask.from, routes, null, null, 0);
        }
        ask.view.copy(space);
        field.listen(space, ask.x, ask.y, ask.z);
        Room there = field.survey(ask.places, ask.weights, routes) ? new Room().set(field.there) : null, here = new Room().set(field.here);
        return new Answer(ask.from, routes, here, there, (System.nanoTime() - from) / 1e6);
    }
}
