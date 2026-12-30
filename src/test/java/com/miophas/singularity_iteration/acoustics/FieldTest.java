// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.acoustics;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.client.acoustics.field.Route;
import com.miophas.singularity_iteration.common.client.acoustics.field.Substance;
import com.miophas.singularity_iteration.common.client.acoustics.model.Machine;
import java.io.IOException;
import org.junit.jupiter.api.Test;

/** 0.1.11.448: walls, doors and corners do to a sound what they do in a real building. */
class FieldTest {
    /** A hall (x 0..12) and an office (x 12..18) with a door between them at z = 5. */
    private static Building house(Substance wall, Substance door, boolean closed) {
        return new Building().room(0, 0, 0, 12, 6, 10, Substance.MASONRY).room(12, 0, 0, 18, 5, 10, Substance.MASONRY)
            .box(12, 1, 1, 12, 4, 9, wall).door(12, 1, 5, door, closed);
    }

    /** dB per band that reach a listener in the office from a machine in the hall, everything added up. */
    private static double[] heard(Building house, double x, double y, double z) {
        house.listen(x, y, z);
        Route route = house.route(4, 1, 3);
        float[] power = new float[com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame.POWERS];
        house.field.lookInto(4.5, 1.5, 3.5);
        route.add(power, 4.5, 1.5, 3.5, x, y, z, new float[] {1, 1, 1}, 0.9, 0, new Route.Rooms(house.field.here, house.field.there));
        double[] sum = new double[3];
        for (int i = 0; i < power.length; i++) sum[i % 3] += power[i];
        for (int b = 0; b < 3; b++) sum[b] = 10 * Math.log10(sum[b] + 1e-12);
        return sum;
    }

    @Test
    void aClosedDoorTakesTheDetailsAndLeavesTheHum() {
        double[] open = heard(house(Substance.MASONRY, Substance.WOOD, false), 15.5, 2.6, 7.5);
        double[] shut = heard(house(Substance.MASONRY, Substance.WOOD, true), 15.5, 2.6, 7.5);
        double low = open[0] - shut[0], mid = open[1] - shut[1], high = open[2] - shut[2];
        assertTrue(low > 0.5 && low < 9, "low " + low);
        assertTrue(mid > low + 1.5, "mid " + mid + " low " + low);
        assertTrue(high > mid + 1.5 && high < 30, "high " + high + " mid " + mid);
    }

    @Test
    void heavyWallsKeepMoreThanLightOnes() {
        double[] glass = heard(house(Substance.GLASS, Substance.GLASS, true), 15.5, 2.6, 7.5);
        double[] brick = heard(house(Substance.MASONRY, Substance.MASONRY, true), 15.5, 2.6, 7.5);
        double[] bunker = heard(house(Substance.REINFORCED, Substance.REINFORCED, true), 15.5, 2.6, 7.5);
        for (int b = 0; b < 3; b++) {
            assertTrue(glass[b] > brick[b] + 3, "band " + b + ": " + glass[b] + " " + brick[b]);
            assertTrue(brick[b] >= bunker[b], "band " + b + ": " + brick[b] + " " + bunker[b]);
        }
    }

    @Test
    void soundComesOutOfTheDoor() {
        Building house = house(Substance.MASONRY, Substance.WOOD, false).listen(15.5, 2.6, 8.5);
        Route route = house.route(4, 1, 1);
        assertTrue(route.around(1) > route.direct[1], "the way round is the louder one");
        assertTrue(Math.abs(route.opening().x - 12.5) < 2.5 && Math.abs(route.opening().z - 5.5) < 2.5, "it turns at " + route.opening().x + " " + route.opening().z);
    }

    /** Stairs, a gallery and three corners: whatever way the search takes, an open door lets at least as much through as a closed one. */
    @Test
    void anOpenDoorNeverMakesItQuieter() throws IOException {
        Audition.Works works = new Audition.Works();
        for (double[] ear : new double[][] {{27, 6.62, 19}, {29.4, 6.62, 17.4}, {20.5, 6.62, 20.8}}) {
            works.b.door(30, 5, 19, Substance.WOOD, true).listen(ear[0], ear[1], ear[2]);
            java.util.List<Route> shut = new java.util.ArrayList<>();
            for (Machine m : works.a.studio.plant.machines()) shut.add(works.b.route((int) Math.floor(m.x), (int) m.y, (int) Math.floor(m.z)));
            works.b.door(30, 5, 19, Substance.WOOD, false).listen(ear[0], ear[1], ear[2]);
            int i = 0;
            double allNow = 0, allThen = 0;
            for (Machine m : works.a.studio.plant.machines()) {
                Route open = works.b.route((int) Math.floor(m.x), (int) m.y, (int) Math.floor(m.z)), before = shut.get(i++);
                double now = 10 * Math.log10(open.around(1) + open.direct[1]), then = 10 * Math.log10(before.around(1) + before.direct[1]);
                double near = 1 / ((m.x - ear[0]) * (m.x - ear[0]) + (m.z - ear[2]) * (m.z - ear[2]) + 9);
                allNow += near * Math.pow(10, now / 10);
                allThen += near * Math.pow(10, then / 10);
                // One machine may change to a way that is a little worse; the hall as a whole may not.
                assertTrue(now > then - 4, m.kind.name() + " at " + m.x + " " + m.z + ": open " + now + ", closed " + then);
            }
            assertTrue(allNow > allThen, "the hall at " + ear[0] + " " + ear[2] + ": open " + allNow + ", closed " + allThen);
        }
    }

    @Test
    void theWayThereIsTheWayBack() {
        Building house = house(Substance.MASONRY, Substance.WOOD, false);
        Route there = house.listen(15.5, 1.5, 7.5).route(4, 1, 3), back = house.listen(4.5, 1.5, 3.5).route(15, 1, 7);
        for (int b = 0; b < 3; b++)
            assertEquals(10 * Math.log10(there.around(b) + there.direct[b] + 1e-9), 10 * Math.log10(back.around(b) + back.direct[b] + 1e-9), 3);
    }

    @Test
    void openAirHasNoRoom() {
        Building field = new Building().box(-30, 0, -30, 30, 0, 30, Substance.EARTH).listen(0.5, 2.6, 0.5);
        assertTrue(field.field.here.gain[1] < 0.01, "gain " + field.field.here.gain[1]);
        Building hall = new Building().room(-10, 0, -10, 10, 9, 10, Substance.MASONRY).listen(0.5, 2.6, 0.5);
        Building study = new Building().room(-3, 0, -3, 3, 4, 3, Substance.WOOL).listen(0.5, 2.6, 0.5);
        assertTrue(hall.field.here.decay[1] > 3 * study.field.here.decay[1], hall.field.here.decay[1] + " and " + study.field.here.decay[1]);
    }

    @Test
    void theFloorCarriesAMachineIntoTheNextRoom() {
        Building house = house(Substance.MASONRY, Substance.MASONRY, true);
        house.set(8, 1, 5, house.palette.full(Substance.CASING)).set(1, 1, 5, house.palette.full(Substance.CASING)).listen(15.5, 1.6, 5.5);
        assertTrue(house.route(8, 1, 5).floor > 0);
        assertTrue(house.route(8, 1, 5).floor > house.route(1, 1, 5).floor);
    }

    /** From the outside in: a listener who walks through the door never hears a jump. */
    @Test
    void walkingThroughTheDoorIsSmooth() throws IOException {
        Studio studio = new Studio(house(Substance.MASONRY, Substance.WOOD, false));
        studio.machine("generator/block_diesel_generator", 4, 1, 4, true);
        studio.stand(16.5, 2.6, 5.5, Math.PI);
        studio.run(2, null);
        double before = Double.NaN;
        for (double x = 16.5; x > 8; x -= 0.215 * 2) {
            studio.stand(x, 2.6, 5.5, Math.PI);
            var out = new java.util.ArrayList<float[][]>();
            studio.run(0.1, out);
            double[] got = Studio.measure(out);
            double all = 10 * Math.log10(Math.pow(10, got[0] / 10) + Math.pow(10, got[1] / 10));
            if (!Double.isNaN(before)) assertEquals(before, all, 5, "at x = " + x);
            before = all;
        }
    }

    /** Through the works: halls, gallery, stairs, landing, the door. No step on the way may jump. */
    @Test
    void theWalkThroughTheWorksIsSmooth() throws IOException {
        Audition.Works works = new Audition.Works();
        works.running();
        works.way(0);
        Studio studio = works.a.studio;
        works.a.place(0);
        studio.run(2, null);
        double before = Double.NaN;
        for (double time = 0; time < 36; time += 0.25) {
            works.a.place(time);
            var out = new java.util.ArrayList<float[][]>();
            studio.run(0.25, out);
            double[] got = Studio.measure(out);
            double all = 10 * Math.log10(Math.pow(10, got[0] / 10) + Math.pow(10, got[1] / 10));
            if (!Double.isNaN(before)) assertEquals(before, all, 6, "after " + time + " s at " + studio.x + " " + studio.y + " " + studio.z);
            before = all;
        }
    }

    @Test
    void aMachineInTheWallIsStillAMachine() throws IOException {
        Studio studio = new Studio(house(Substance.MASONRY, Substance.WOOD, true));
        Machine machine = studio.machine("producer/block_powder_elc", 12, 1, 2, true);
        studio.stand(15.5, 2.6, 3.5, 0);
        studio.run(0.5, null);
        assertTrue(machine.weight() > 1e-3, "weight " + machine.weight());
    }
}
