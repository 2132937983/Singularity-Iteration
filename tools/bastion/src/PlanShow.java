import com.miophas.singularity_iteration.common.bastion.build.*;
import java.util.*;

/** PROJECT BASTION: a building of {@link Plans} as the "modules" and "blocks" of a scene for {@link Hall}. PlanShow NAME. */
public final class PlanShow {
    public static void main(String[] a) {
        Plans.Base b = Plans.all().get(a[0]);
        StringJoiner m = new StringJoiner(","), p = new StringJoiner(",");
        for (Stand s : b.stands()) m.add("[\"" + s.kind() + "\"," + s.x() + "," + s.y() + "," + s.z() + "," + s.turn() + "]");
        for (Plans.Cell c : b.cells()) if (c.of() == null) p.add("[" + c.x() + "," + c.y() + "," + c.z() + "," + (c.x() + 1) + "," + (c.y() + 1) + "," + (c.z() + 1) + ",\"~" + c.block() + "\"]");
        System.out.println("{\"low\":" + Arrays.toString(b.low()) + ",\"size\":" + Arrays.toString(b.size()) + ",\"modules\":[" + m + "],\"blocks\":[" + p + "]}");
    }
}
