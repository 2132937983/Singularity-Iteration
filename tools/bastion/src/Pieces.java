// SPDX-License-Identifier: Apache-2.0
import com.miophas.singularity_iteration.common.armament.ArmsModel;



/** What a model is made of: Pieces NAME: one line for each component: name, bone, parent, level, its middle and half its size. */
public class Pieces {
    public static void main(String[] a) throws Exception {
        for (ArmsModel.Part p : Hall.model(a[0]).parts)
            System.out.printf("%s %s %d %d %.3f %.3f %.3f %.3f %.3f %.3f %s %.3f %.3f %.3f%n", p.name, p.bone, p.parent, p.level, p.middle.x, p.middle.y, p.middle.z, p.half.x, p.half.y, p.half.z, p.kind, p.pivot.x, p.pivot.y, p.pivot.z);
    }
}
