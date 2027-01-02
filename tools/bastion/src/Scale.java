// SPDX-License-Identifier: Apache-2.0
import com.miophas.singularity_iteration.common.bastion.plan.*;
import java.util.*;

/** PROJECT BASTION: what the thinking costs at the sizes the brief names. The algorithms alone, outside the game: this says nothing about TPS. */
public class Scale {
    static double time(int n, Runnable r) {
        for (int i = 0; i < n; i++) r.run();
        double[] t = new double[n];
        for (int i = 0; i < n; i++) { long a = System.nanoTime(); r.run(); t[i] = (System.nanoTime() - a) / 1000.0; }
        Arrays.sort(t);
        return t[n / 2];
    }

    public static void main(String[] a) {
        Random r = new Random(1);
        for (int[] q : new int[][]{{24, 6}, {24, 64}, {200, 64}}) {
            List<Bays.Suit> s = new ArrayList<>();
            List<Bays.Bay> b = new ArrayList<>();
            for (int i = 0; i < q[1]; i++) b.add(new Bays.Bay(1000 + i, 40960, 3 + r.nextInt(9), true));
            for (int i = 0; i < q[0]; i++) s.add(new Bays.Suit(i + 1, r.nextInt(40_000_000), 100000, r.nextInt(3), i < q[1] && r.nextBoolean() ? 1000 + i : 0, false));
            System.out.printf("bays %3d, suits %3d: one plan          %8.1f us%n", q[1], q[0], time(300, () -> Bays.plan(s, b, 5120)));
        }
        for (int n : new int[]{100, 1000, 5000}) {
            List<Asset> all = new ArrayList<>();
            for (int i = 0; i < n; i++) all.add(new Asset(i + 1, "t" + r.nextInt(60), "f" + r.nextInt(12), r.nextInt(3) == 0 ? Set.of("silk_touch") : Set.of(), r.nextDouble(), 1, r.nextInt(4) == 0, 1));
            List<Loadout.Want> w = new ArrayList<>();
            for (int i = 0; i < 12; i++) w.add(new Loadout.Want(i + 1, "t" + i, "f" + i, Set.of(), .5, Loadout.Swap.LIKE, true));
            Loadout l = new Loadout("x", w);
            System.out.printf("pieces %4d: one loadout of 12 wishes   %8.1f us%n", n, time(300, () -> l.fit(all, x -> Loadout.Use.FREE)));
        }
        for (int[] q : new int[][]{{1, 330}, {20, 330}, {200, 330}}) {
            List<Net.Node> nodes = new ArrayList<>();
            for (int h = 0; h < q[0]; h++) {
                int x = h % 20 * 120, z = h / 20 * 120;
                nodes.add(new Net.Node(h * 1000L + 1, h % 7, Net.Kind.STORE, 0, x, 64, z));
                for (int i = 0; i < q[1]; i++) nodes.add(new Net.Node(h * 1000L + 2 + i, h % 7, Net.Kind.CELL, 0, x + r.nextInt(50) - 25, 60 + r.nextInt(20), z + r.nextInt(50) - 25));
            }
            Collections.shuffle(nodes, r);
            double all = time(5, () -> { Net t = new Net(); nodes.forEach(t::put); });
            Net t = new Net();
            nodes.forEach(t::put);
            Net.Node one = nodes.get(7);
            System.out.printf("bases %3d, blocks %5d: all at once      %8.1f us, one block away and back %.2f us%n", q[0], nodes.size(), all, time(3000, () -> { t.remove(one.id()); t.put(one); }));
        }
        // 0.1.11.485: one look of the lattice view at an Armory with 6 suits of 4 things each and n things in its walls
        for (int n : new int[]{9, 48, 300}) {
            List<Asset> all = new ArrayList<>();
            for (int i = 0; i < n; i++) all.add(new Asset(i + 1, "t" + r.nextInt(20), "f" + r.nextInt(6), Map.of(), r.nextDouble(), 1, Nature.Care.values()[r.nextInt(3)], 1));
            List<List<Loadout.Want>> kits = new ArrayList<>();
            for (int k = 0; k < 6; k++) { List<Loadout.Want> w = new ArrayList<>(); for (int i = 0; i < Packing.MOST; i++) w.add(Loadout.Want.of(all.get(r.nextInt(n)))); kits.add(w); }
            System.out.printf("gear %3d: what six suits take along       %8.1f us%n", n, time(500, () -> { for (var w : kits) new Loadout("", w).fit(all, x -> Loadout.Use.FREE); }));
        }
        System.out.printf("nothing happens:                            0 (nothing is asked every tick)%n");
    }
}
