import com.miophas.singularity_iteration.common.bastion.build.*;

/** PROJECT BASTION: one layer of a building as letters. PlanMap NAME Y... */
public final class PlanMap {
    public static void main(String[] a) {
        Plans.Base b = Plans.all().get(a[0]);
        int[] lo = b.low(), s = b.size();
        for (int i = 1; i < a.length; i++) {
            int y = Integer.parseInt(a[i]);
            System.out.println("y " + y + ", x from " + lo[0] + ", z from " + lo[2]);
            for (int z = lo[2]; z < lo[2] + s[2]; z++) {
                StringBuilder o = new StringBuilder(String.format("%4d ", z));
                for (int x = lo[0]; x < lo[0] + s[0]; x++) {
                    Plans.Cell c = b.at(x, y, z);
                    o.append(c == null ? '.' : c.of() == null ? c.block().startsWith("hull") ? '%' : ':' : switch (c.of().kind().family()) { case WALL -> c.block().equals("door") || c.block().equals("gate") ? 'D' : 'W'; case COLUMN -> 'O'; case WALK -> '='; case WALK_TURN -> '+'; case ROOF -> '#'; case SMALL -> 's'; });
                }
                System.out.println(o);
            }
        }
    }
}
