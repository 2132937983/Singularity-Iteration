import com.miophas.singularity_iteration.common.bastion.build.*;
import java.util.*;

/** PROJECT BASTION: a building of {@link Plans} as the "modules" and "blocks" of a scene for {@link Hall}. PlanShow NAME. */
public final class PlanShow {
    public static void main(String[] a) {
        Plans.Base b = Plans.all().get(a[0]);
        StringJoiner m = new StringJoiner(","), p = new StringJoiner(","), cells = new StringJoiner(","), bays = new StringJoiner(","), mids = new StringJoiner(",");
        Set<String> seen = new HashSet<>();
        for (Stand s : b.stands()) {
            m.add("[\"" + s.kind() + "\"," + s.x() + "," + s.y() + "," + s.z() + "," + s.turn() + "]");
            if (!seen.add(s.kind() + "/" + s.turn())) continue;
            StringJoiner c = new StringJoiner(",", "[", "]");
            for (int[] q : s.layout().cells()) c.add(Arrays.toString(q));
            mids.add("\"" + s.kind() + "/" + s.turn() + "\":[" + s.layout().cx() + "," + s.layout().cz() + "," + s.kind().yaw(s.turn()) + "]");
            cells.add("\"" + s.kind() + "/" + s.turn() + "\":" + c);
        }
        for (Kit.Kind k : Kit.all()) if (Set.of("cradle", "magazine", "dock").contains(k.name())) bays.add("\"" + k + "\":{\"w\":" + k.w() + "}");
        for (Plans.Cell c : b.cells()) if (c.of() == null) p.add("[" + c.x() + "," + c.y() + "," + c.z() + "," + (c.x() + 1) + "," + (c.y() + 1) + "," + (c.z() + 1) + ",\"~" + c.block() + "\"]");
        System.out.println("{\"low\":" + Arrays.toString(b.low()) + ",\"size\":" + Arrays.toString(b.size()) + ",\"modules\":[" + m + "],\"blocks\":[" + p + "],\"cells\":{" + cells + "},\"mids\":{" + mids + "},\"bays\":{" + bays + "}}");
    }
}
