package com.miophas.singularity_iteration.common.armory;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * 0.1.11.293: rules of the Armory hangar, a 3 x 3 x 3 multiblock: a floor of eight hangar decks round the hangar pad (the
 * controller, in the middle), four hangar posts two high on the corners, and air inside. Six racks stand in an arc round the
 * back of the pad; each rack carries the suit of the same number unless that suit has a display pod. Suits on the racks are
 * repaired and charged eight times faster and launch from their rack; Wingmen take off from and land on the pad.
 *
 * <p>0.1.11.445: the small hangar. The full-size one stands round the same pad ({@link HangarHall}); both do the same work.
 *
 * <p>Model space: the pad centre is the origin, x east, z south, the front of the hangar (where the pad faces) north.
 */
public final class HangarRules {
    private HangarRules() {}

    public static final int RACKS = mio_icif_armory.SETS;
    /** Repair and charge speed of a suit on a rack (times the Armory's own). */
    public static final int BOOST = 8;
    /** The hangar links to an Armory within this many blocks in the same dimension. */
    public static final int RANGE = 16;
    /** Distance of a rack from the pad centre, and the angle between two racks (radians). 0.1.11.306 (AR2 b): 17 px, 0.78. */
    public static final double RACK_RADIUS = 17.0 / 16.0, RACK_STEP = 0.78;
    /** Size of the suit on a rack, height of the rack (AR2 b: 28 px), height of the suit's feet on the rack floor (1.6 px). */
    public static final float SUIT_SCALE = 0.55F, RACK_HEIGHT = 28F / 16F, SUIT_FEET = 1.6F / 16F;
    /** Height of the deck surface above the pad block's bottom. */
    public static final double FLOOR = 1.0;

    /** Angle of rack {@code i} round the pad: 0 straight behind the pad, positive towards the east (model space). */
    public static double rackAngle(int i) {
        return (i - (RACKS - 1) / 2.0) * RACK_STEP;
    }

    /** Model-space {x, z} of rack {@code i} from the pad centre. */
    public static double[] rackOffset(int i) {
        double a = rackAngle(i);
        return new double[]{Math.sin(a) * RACK_RADIUS, Math.cos(a) * RACK_RADIUS};
    }

    /** A model-space {x, z} turned to the world for a hangar that faces {@code facing} (north: unchanged). */
    public static double[] toWorld(double x, double z, Direction facing) {
        double t = Math.toRadians(-(facing.toYRot() + 180F));
        double c = Math.cos(t), s = Math.sin(t);
        return new double[]{x * c + z * s, -x * s + z * c};
    }

    /** 0.1.11.445: the way back: a world {x, z} in the model space of a hangar that faces {@code facing}. */
    public static double[] toLocal(double x, double z, Direction facing) {
        double t = Math.toRadians(facing.toYRot() + 180F), c = Math.cos(t), s = Math.sin(t);
        return new double[]{x * c + z * s, -x * s + z * c};
    }

    /** Quarter turns of a hangar that opens to {@code facing} (north 0, east 1, south 2, west 3), and back. */
    public static int turn(Direction facing) { return facing.get2DDataValue() + 2 & 3; }

    public static Direction facing(int turn) { return Direction.from2DDataValue(turn + 2 & 3); }

    /** Where {@code cell} of a full-size hangar is, from its pad. */
    public static BlockPos cellPos(BlockPos pad, HangarHall.Cell cell, Direction facing) {
        int[] at = HangarHall.turned(cell.x(), cell.z(), turn(facing));
        return pad.offset(at[0], cell.y(), at[1]);
    }

    /** Where the pad is, from {@code cell} of its hangar. */
    static BlockPos padOf(BlockPos pos, HangarHall.Cell cell, Direction facing) {
        int[] at = HangarHall.turned(cell.x(), cell.z(), turn(facing));
        return pos.offset(-at[0], -cell.y(), -at[1]);
    }

    /** What must stay clear in a full-size hangar: the shaft over the pad, up through the ring. */
    static final int SHAFT = 5;

    /** The eight deck positions round the pad. */
    public static List<BlockPos> decks(BlockPos pad) {
        List<BlockPos> out = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) if (dx != 0 || dz != 0) out.add(pad.offset(dx, 0, dz));
        return out;
    }

    /** The eight post positions: the corners, one and two above the deck. */
    public static List<BlockPos> posts(BlockPos pad) {
        List<BlockPos> out = new ArrayList<>();
        for (int dy = 1; dy <= 2; dy++)
            for (int dx = -1; dx <= 1; dx += 2)
                for (int dz = -1; dz <= 1; dz += 2) out.add(pad.offset(dx, dy, dz));
        return out;
    }

    /** The ten positions inside that must stay clear (no collision): everything above the deck but the posts. */
    public static List<BlockPos> inside(BlockPos pad) {
        List<BlockPos> out = new ArrayList<>();
        for (int dy = 1; dy <= 2; dy++)
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) if (dx == 0 || dz == 0) out.add(pad.offset(dx, dy, dz));
        return out;
    }
}
