import com.miophas.singularity_iteration.common.bastion.cube.*;
import java.util.*;
/** What every drive of every building opens, once all of them are shut openings. */
final class Check { public static void main(String[] a) { for (String id : Works.ALL) { Works.Plan p = Works.of(id); System.out.println("== " + id + " " + p.wide() + "x" + p.high() + "x" + p.deep() + " low " + p.low() + " " + p.needs());
    Map<Long, Integer> gap = new HashMap<>(); List<Opening> all = new ArrayList<>();
    Field f = (x, y, z) -> gap.getOrDefault((long) x << 40 | (long) y << 20 | z, p.at(x, y, z));
    for (int[] d : Works.find(p, Cell.DRIVE)) { Finder g = Finder.of(f, d[0], d[1], d[2]); if (g.opening() == null) { System.out.println("  " + Arrays.toString(d) + " -> " + g); continue; } Opening o = g.opening(); if (Cell.gap(f.at(o.x(), o.y(), o.z())) == 0) all.add(o);
        for (int i = 0; i < o.wide(); i++) for (int j = 0; j < o.high(); j++) { int x = o.cell(i, j, 0), y = o.cell(i, j, 1), z = o.cell(i, j, 2); gap.put((long) x << 40 | (long) y << 20 | z, Cell.of(Cell.what(p.at(x, y, z)), Cell.side(o.normal(), true), Cell.SHUT, o.axis())); } }
    for (Opening o : all) { Opening n = Opening.of(f, o.x(), o.y(), o.z()); if (n == null || n.ends() != 3) System.out.println("  " + o + " -> " + n); } } } }
