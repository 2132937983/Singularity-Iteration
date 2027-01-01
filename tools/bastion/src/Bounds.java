// SPDX-License-Identifier: Apache-2.0
import com.miophas.singularity_iteration.common.armament.*;
import com.miophas.singularity_iteration.common.kinesis.*;
import java.nio.file.*;
import org.joml.*;

/** PROJECT BASTION: how large a model is, and where its sockets are, in pixels: what a rack or a fork has to take hold of. */
public class Bounds {
    public static void main(String[] a) throws Exception {
        for (String n : a) {
            Path p = Path.of("build/bastion/assets", n + ".arms");
            if (!Files.exists(p)) p = Path.of("build/kinesis/assets", n + ".arms");
            ArmsModel m;
            try (var in = Files.newInputStream(p)) { m = ArmsModel.read(in); }
            Matrix4f[] at = new Matrix4f[m.parts.size()];
            m.pose(Hull.still(), at);
            Vector3f lo = new Vector3f(1e9F), hi = new Vector3f(-1e9F), v = new Vector3f();
            for (var q : m.parts) for (int k = 0; k < q.faces.length; k++) {
                if ((q.flags[k] & ArmsModel.HIDDEN) != 0) continue;
                for (int c = 0; c < 4; c++) { at[q.index].transformPosition(q.faces[k][c * 5], q.faces[k][c * 5 + 1], q.faces[k][c * 5 + 2], v); lo.min(v); hi.max(v); }
            }
            System.out.printf("%-16s x %.1f..%.1f  y %.1f..%.1f  z %.1f..%.1f  %s%n", n, lo.x, hi.x, lo.y, hi.y, lo.z, hi.z, m.sockets.keySet());
        }
    }
}
