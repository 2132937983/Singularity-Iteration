package com.miophas.singularity_iteration.common.armory.mind;

import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** The match of the squad to its work is the best there is: checked against trying every one. */
class AssignTest {
    @Test void agreesWithTryingEveryMatch() {
        Random r = new Random(7);
        for (int round = 0; round < 3000; round++) {
            int n = 1 + r.nextInt(5), m = n + r.nextInt(3);
            double[][] g = new double[n][m];
            for (double[] row : g) for (int j = 0; j < m; j++) row[j] = r.nextInt(6) == 0 ? Double.NEGATIVE_INFINITY : Math.rint(r.nextGaussian() * 40);
            int[] got = Assign.best(g);
            boolean[] used = new boolean[m];
            double sum = 0;
            for (int i = 0; i < n; i++) {
                if (got[i] < 0) { sum -= 1.0E9; continue; }
                assertFalse(used[got[i]], "one column twice");
                used[got[i]] = true;
                assertTrue(Double.isFinite(g[i][got[i]]), "a match that must not be");
                sum += g[i][got[i]];
            }
            assertEquals(every(g, 0, new boolean[m]), sum, 1.0E-3, "round " + round);
        }
    }

    private static double every(double[][] g, int i, boolean[] used) {
        if (i == g.length) return 0;
        double best = Double.NEGATIVE_INFINITY;
        for (int j = 0; j < used.length; j++) {
            if (used[j]) continue;
            used[j] = true;
            best = Math.max(best, (Double.isFinite(g[i][j]) ? g[i][j] : -1.0E9) + every(g, i + 1, used));
            used[j] = false;
        }
        return best;
    }

    @Test void nobodyIsNoWork() { assertEquals(0, Assign.best(new double[0][0]).length); }
    @Test void refusesTooFewColumns() { assertThrows(IllegalArgumentException.class, () -> Assign.best(new double[][] {{1}, {2}})); }
}
