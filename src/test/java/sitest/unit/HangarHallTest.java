// SPDX-License-Identifier: Apache-2.0
package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.armory.HangarHall;
import com.miophas.singularity_iteration.common.armory.HangarHall.Cell;
import com.miophas.singularity_iteration.common.armory.HangarHall.Kind;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 0.1.11.445: the plan of the full-size hangar ({@link HangarHall}) against the plan the models were made from. */
class HangarHallTest {
    private static final List<String> SIDES = List.of("north", "east", "south", "west");

    /** tools/hangar/build.py writes its plan here: kind, part, x, y, z, the side it looks to, slanted or not. */
    private static List<String[]> drawn() throws IOException {
        try (InputStream in = HangarHallTest.class.getResourceAsStream("/hangar/hall_plan.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.isBlank()).map(l -> l.split(" ")).toList();
        }
    }

    @Test
    void theGameChecksWhatTheModelsWereMadeFor() throws IOException {
        List<String> game = new ArrayList<>(), art = new ArrayList<>();
        for (Cell c : HangarHall.cells()) {
            String part = switch (c.kind()) { case DECK -> "deck_" + c.number(); case BAY -> "bay_" + c.part(); default -> c.part(); };
            game.add(String.join(" ", c.kind().name().toLowerCase(java.util.Locale.ROOT), part, "" + c.x(), "" + c.y(), "" + c.z(), SIDES.get(c.turn()), c.slant() ? "True" : "False"));
        }
        for (String[] l : drawn()) art.add(String.join(" ", l));
        for (int i = 0; i < Math.min(art.size(), game.size()); i++) assertEquals(art.get(i), game.get(i));      // in the same order too: the block states count the parts
        assertEquals(art.size(), game.size());
    }

    @Test
    void everyCellIsUsedOnceAndNumbersCountUp() {
        Set<List<Integer>> seen = new HashSet<>();
        for (Cell c : HangarHall.cells()) assertTrue(seen.add(List.of(c.x(), c.y(), c.z())), "two parts at " + c);
        assertEquals(HangarHall.TILES, HangarHall.DECK.size());
        assertEquals(HangarHall.FRAMES, HangarHall.FRAME.size());
        assertEquals(HangarHall.BAYS * 3, HangarHall.BAY_CELLS.size());
        for (int i = 0; i < HangarHall.DECK.size(); i++) assertEquals(i + 1, HangarHall.DECK.get(i).number());
        for (int i = 0; i < HangarHall.FRAME.size(); i++) assertEquals(i + 1, HangarHall.FRAME.get(i).number());
        for (int i = 0; i < HangarHall.BAY_CELLS.size(); i++) {
            assertEquals(i / 3 + 1, HangarHall.BAY_CELLS.get(i).number());
            assertEquals(i % 3 + 1, HangarHall.BAY_CELLS.get(i).y());
        }
    }

    /** Suits and Wingmen go up from the pad through the ring; nothing of the plan stands in that shaft, and every part has a floor or a neighbour. */
    @Test
    void theShaftIsFreeAndNothingFloats() {
        Set<List<Integer>> solid = new HashSet<>();
        for (Cell c : HangarHall.cells()) {
            assertTrue(c.y() == 0 || Math.abs(c.x()) > 1 || Math.abs(c.z()) > 1, "in the shaft: " + c);
            solid.add(List.of(c.x(), c.y(), c.z()));
        }
        for (Cell c : HangarHall.cells()) {
            if (c.y() == 0) continue;
            boolean held = false;
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++)
                held |= (dx != 0 || dy != 0 || dz != 0) && solid.contains(List.of(c.x() + dx, c.y() + dy, c.z() + dz));
            assertTrue(held, "floats: " + c);
        }
    }

    @Test
    void theHallIsTheSameOnBothSides() {
        Set<String> all = new HashSet<>();
        for (Cell c : HangarHall.cells()) all.add(c.kind() + " " + c.x() + " " + c.y() + " " + c.z());
        for (Cell c : HangarHall.cells()) assertTrue(all.contains(c.kind() + " " + -c.x() + " " + c.y() + " " + c.z()), "no partner for " + c);
        for (int i = 0; i < HangarHall.BAYS; i++) {
            HangarHall.Bay a = HangarHall.bay(i), b = HangarHall.bay(HangarHall.BAYS - 1 - i);
            assertEquals(-a.x(), b.x());
            assertEquals(a.z(), b.z());
            assertEquals(360F, a.degrees() + b.degrees() + (a.degrees() + b.degrees() == 0 ? 360F : 0F), 1e-6F);
        }
    }

    @Test
    void quarterTurnsGoRound() {
        for (int x = -4; x <= 4; x++) for (int z = -2; z <= 3; z++) for (int t = 0; t < 4; t++) {
            int[] there = HangarHall.turned(x, z, t), back = HangarHall.turned(there[0], there[1], 4 - t);
            assertEquals(x, back[0]);
            assertEquals(z, back[1]);
        }
        assertEquals(1, HangarHall.turned(0, -1, 1)[0]);     // north turns to east
    }

    /** Every suit looks into the hall, stands in its own cell and has the mouth of its bay between itself and the pad. */
    @Test
    void suitsLookIntoTheHall() {
        for (int i = 0; i < HangarHall.BAYS; i++) {
            double[] look = HangarHall.look(HangarHall.bay(i)), stand = HangarHall.stand(i), mouth = HangarHall.before(i, HangarHall.MOUTH, 2);
            assertEquals(1, Math.hypot(look[0], look[1]), 1e-9);
            double toPad = -(stand[0] * look[0] + stand[2] * look[1]);
            assertTrue(toPad > 2, "bay " + i + " looks away from the pad");
            assertTrue(Math.hypot(mouth[0], mouth[2]) < Math.hypot(stand[0], stand[2]), "mouth " + i);
            assertEquals(HangarHall.bay(i).x(), Math.round(stand[0]), "bay " + i);
            assertEquals(HangarHall.bay(i).z(), Math.round(stand[2]), "bay " + i);
            for (int j = 0; j < i; j++) {
                double[] other = HangarHall.stand(j);
                assertTrue(Math.hypot(stand[0] - other[0], stand[2] - other[2]) > 1.6, "suits " + i + " and " + j + " are too close");
            }
        }
        for (Cell c : HangarHall.cells()) if (c.kind() == Kind.BAY) assertTrue(c.y() >= 1 && c.y() <= 3);
    }
}
