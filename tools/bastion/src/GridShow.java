import com.google.gson.*;
import com.miophas.singularity_iteration.common.bastion.view.*;
import com.miophas.singularity_iteration.core.runtime.energy.engine.*;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry.Position;
import com.miophas.singularity_iteration.core.runtime.energy.engine.Strokes.Stroke;
import java.util.*;
import org.joml.*;

/**
 * The grid view in an offline picture: the cables with the same {@link GridInk} as in the game, and what goes through them settled by the engine of the mod, not made up. "grid": {"clock":
 * seconds, "lines": [{"packet": EU, "cables": [[x, y, z]..], "sources": [[x, y, z, EU a tick]..], "loads": [[x, y, z, EU a tick]..], "dim": 0/1}]}; a source or load names the cable it
 * touches, then the block it is: [x, y, z, EU, dx, dy, dz].
 */
final class GridShow {
    private GridShow() { }

    interface Shown { float at(float x, float y, float z); }

    static void draw(Ink ink, JsonObject o, float[] eye, Shown shown) {
        double clock = o.get("clock").getAsDouble();
        Vector3f here = new Vector3f(eye[0], eye[1], eye[2]);
        int number = 0;
        for (JsonElement e : o.getAsJsonArray("lines")) {
            JsonObject l = e.getAsJsonObject();
            double packet = l.get("packet").getAsDouble();
            var cables = new LinkedHashSet<Position>();
            for (JsonElement c : l.getAsJsonArray("cables")) cables.add(at(Hall.nums(c)));
            var registry = new ConductorRegistry(100_000, 4096);
            for (var at : cables) registry.put(at, 200);
            var run = registry.snapshot().run(cables.getFirst());
            float[][] gives = l.getAsJsonArray("sources").asList().stream().map(Hall::nums).toArray(float[][]::new), takes = l.getAsJsonArray("loads").asList().stream().map(Hall::nums).toArray(float[][]::new);
            int[] s = Arrays.stream(gives).mapToInt(f -> run.index(at(f))).toArray(), r = Arrays.stream(takes).mapToInt(f -> run.index(at(f))).toArray(), ends = new int[s.length + r.length], own = new int[s.length];
            System.arraycopy(s, 0, ends, 0, s.length);
            System.arraycopy(r, 0, ends, s.length, r.length);
            Arrays.fill(own, -1);
            double[] out = new double[s.length], in = new double[r.length];
            double lost = 0;
            var field = new FlowField();
            if (s.length > 0 && r.length > 0) {
                var tree = FlowTree.of(run.tree(), ends);
                var plan = new IslandClearing.Plan(tree, Arrays.stream(s).map(tree::nodeAt).toArray(), Arrays.stream(r).map(tree::nodeAt).toArray(), own, new int[s.length][]);
                var give = Arrays.stream(gives).map(f -> new FairShareDistributor.Source(new EnergyAmount((long) f[3], 0), (long) packet, 0)).toList();
                var take = Arrays.stream(takes).map(f -> new FairShareDistributor.Receiver(new EnergyAmount((long) f[3], 0), null, 0)).toList();
                var result = IslandClearing.settle(plan, give, take, FairShareDistributor.LineLoss.PROPORTIONAL, 0);
                lost = result.dissipated().toDouble();
                for (int d = 0; d < result.deliveries(); d++) { out[result.source(d)] += result.arrived(d); in[result.receiver(d)] += result.arrived(d); }
                field.watch(cables, 100);
                field.sort(registry::islandAt, 1);
                field.take(run, new IslandFlow(plan, result, new double[s.length]));
                field.advance(1);
            }
            var links = new ArrayList<Stroke>();
            for (var at : cables) for (int axis = 0; axis < 3; axis++)
                if (cables.contains(new Position(at.x() + (axis == 0 ? 1 : 0), at.y() + (axis == 1 ? 1 : 0), at.z() + (axis == 2 ? 1 : 0)))) links.add(new Stroke(at.x(), at.y(), at.z(), axis, 1, number, Strokes.figures(field.flow(at, axis))));
            float alpha = l.has("dim") ? .3F : 1;
            for (var stroke : Strokes.join(links, 31)) GridInk.cable(ink, stroke, clock, alpha * shown.at(stroke.x() + .5F, stroke.y() + .5F, stroke.z() + .5F), l.has("burns") ? Ink.STOP : GridInk.colour(packet), here);
            for (int i = 0; i < gives.length; i++) joint(ink, gives[i], (float) out[i], alpha * shown.at(gives[i][0], gives[i][1], gives[i][2]), packet, here);
            for (int i = 0; i < takes.length; i++) joint(ink, takes[i], (float) -in[i], alpha * shown.at(takes[i][0], takes[i][1], takes[i][2]), packet, here);
            if (!o.has("quiet")) System.out.printf("line %d: %d cables, arrived %s of %s, lost %.2f%n", number, cables.size(), Arrays.toString(in), Arrays.toString(out), lost);
            number++;
        }
    }

    private static Position at(float[] f) { return new Position((int) f[0], (int) f[1], (int) f[2]); }
    private static void joint(Ink ink, float[] f, float flow, float alpha, double packet, Vector3f here) {
        if (f.length > 4) GridInk.joint(ink, (int) f[0], (int) f[1], (int) f[2], (int) f[4], (int) f[5], (int) f[6], flow, alpha, GridInk.colour(packet), here);
    }
}
