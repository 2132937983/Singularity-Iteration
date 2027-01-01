// SPDX-License-Identifier: Apache-2.0
import com.google.gson.*;
import com.miophas.singularity_iteration.common.client.machine.rig.*;
import java.nio.file.*;
import java.util.*;

/**
 * What the moving parts cost the render thread, with the game's own motion classes: for each number of running machines, the time of
 * one frame (clock, places, light and every corner written into an array). The graphics card and the game itself are not in it.
 * Usage: RigBench <folder of models/block> <number>...
 */
public final class RigBench {
    private record Kind(RigDef rig, RigMesh[] meshes, int quads) {}
    private static final float[] SINK = new float[1 << 20];
    private static int at;
    /** Quads of real goods: the most that a shape of goods.py has, all its tones together. */
    private static final int SHAPE = 50;

    public static void main(String[] args) throws Exception {
        List<Kind> kinds = new ArrayList<>();
        try (var files = Files.walk(Path.of(args[0]))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                String text = Files.readString(f);
                if (!text.contains("\"rig\"")) continue;
                RigDef rig = RigDef.parse(JsonParser.parseString(text).getAsJsonObject().getAsJsonObject("rig"));
                if (rig.parts().isEmpty()) continue;
                RigMesh[] meshes = new RigMesh[rig.parts().size()];
                int all = 0;
                for (int i = 0; i < meshes.length; i++) {
                    int n = 0;
                    if (rig.parts().get(i).shaped()) n = SHAPE;
                    else for (JsonElement e : rig.parts().get(i).elements()) n += e.getAsJsonObject().getAsJsonObject("faces").size();
                    float[] normal = new float[n * 3], place = new float[n * 12];
                    for (int q = 0; q < n; q++) normal[q * 3 + q % 3] = 1;
                    for (int k = 0; k < place.length; k++) place[k] = (k * 7 % 16) / 16f;
                    meshes[i] = new RigMesh(place, new float[n * 8], normal);
                    all += n;
                }
                kinds.add(new Kind(rig, meshes, all));
            }
        }
        System.out.println("kinds " + kinds.size() + ", moving quads a machine: mean " + kinds.stream().mapToInt(Kind::quads).average().orElse(0) + ", most " + kinds.stream().mapToInt(Kind::quads).max().orElse(0));
        for (int a = 1; a < args.length; a++) {
            int n = Integer.parseInt(args[a]);
            RigBody[] bodies = new RigBody[n];
            for (int i = 0; i < n; i++) {
                bodies[i] = new RigBody(kinds.get(i % kinds.size()).rig, i * 7919L);
                bodies[i].tell(true, RigBody.Fault.NONE, 1, 1, 1, 1, 0.7);
                bodies[i].tellGoods(Goods.UNKNOWN, null, Goods.UNKNOWN, 0.5);
            }
            double t = 0;
            double[] times = new double[400];
            long quads = 0;
            float[] m = new float[12], light = new float[4], turn = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0};
            for (int frame = -300; frame < times.length; frame++) {
                long start = System.nanoTime();
                t += 1 / 60.0;
                at = 0;
                quads = 0;
                for (int i = 0; i < n; i++) {
                    Kind k = kinds.get(i % kinds.size());
                    RigBody b = bodies[i];
                    b.advance(t);
                    for (int p = 0; p < k.meshes.length; p++) {
                        RigDef.Part part = k.rig.parts().get(p);
                        if (!b.shows(part, i % 4 == 0)) continue;
                        b.pose(part, m);
                        RigMesh.compose(turn, m);
                        b.light(part, light);
                        quads += k.meshes[p].quads();
                        k.meshes[p].write(m, light, (x, y, z, u, v, c, nx, ny, nz) -> {
                            int j = at;
                            at = (j + 9) & 0xFFFF;
                            SINK[j] = x; SINK[j + 1] = y; SINK[j + 2] = z; SINK[j + 3] = u; SINK[j + 4] = v; SINK[j + 5] = c; SINK[j + 6] = nx; SINK[j + 7] = ny; SINK[j + 8] = nz;
                        });
                    }
                }
                if (frame >= 0) times[frame] = (System.nanoTime() - start) / 1e6;
            }
            Arrays.sort(times);
            System.out.printf(Locale.ROOT, "%5d machines  %6d quads a frame  median %.3f ms  95%% %.3f ms%n", n, quads, times[times.length / 2], times[times.length * 95 / 100]);
        }
    }
}
