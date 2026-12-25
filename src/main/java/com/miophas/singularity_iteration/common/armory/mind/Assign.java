package com.miophas.singularity_iteration.common.armory.mind;

import java.util.Arrays;

/**
 * Who does what, so that the squad as a whole gains most: the best one-to-one match of rows to columns (the shortest augmenting path
 * method for the assignment problem, exact). With at most 8 Wingmen and some 30 seats it takes a few microseconds, so nothing cheaper
 * is worth its mistakes.
 */
public final class Assign {
    private Assign() {}

    /**
     * For each row the column that makes the sum of {@code gain[row][column]} largest, each column taken at most once. There must be
     * at least as many columns as rows. A gain that is not finite is a match that must not be.
     */
    public static int[] best(double[][] gain) {
        int n = gain.length;
        if (n == 0) return new int[0];
        int m = gain[0].length;
        if (m < n) throw new IllegalArgumentException("fewer columns than rows");
        final double never = 1.0E9;
        double[] u = new double[n + 1], v = new double[m + 1];
        int[] row = new int[m + 1], way = new int[m + 1];       // row[j]: the row matched to column j (1-based, 0 none)
        double[] least = new double[m + 1];
        boolean[] done = new boolean[m + 1];
        for (int i = 1; i <= n; i++) {
            row[0] = i;
            int j0 = 0;
            Arrays.fill(least, Double.POSITIVE_INFINITY);
            Arrays.fill(done, false);
            do {
                done[j0] = true;
                int i0 = row[j0], j1 = 0;
                double delta = Double.POSITIVE_INFINITY;
                for (int j = 1; j <= m; j++) {
                    if (done[j]) continue;
                    double g = gain[i0 - 1][j - 1];
                    double cost = (Double.isFinite(g) ? -g : never) - u[i0] - v[j];
                    if (cost < least[j]) { least[j] = cost; way[j] = j0; }
                    if (least[j] < delta) { delta = least[j]; j1 = j; }
                }
                for (int j = 0; j <= m; j++) {
                    if (done[j]) { u[row[j]] += delta; v[j] -= delta; }
                    else least[j] -= delta;
                }
                j0 = j1;
            } while (row[j0] != 0);
            do {
                int j1 = way[j0];
                row[j0] = row[j1];
                j0 = j1;
            } while (j0 != 0);
        }
        int[] out = new int[n];
        for (int j = 1; j <= m; j++) if (row[j] > 0) out[row[j] - 1] = Double.isFinite(gain[row[j] - 1][j - 1]) ? j - 1 : -1;
        return out;
    }
}
