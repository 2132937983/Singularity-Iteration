// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.bastion.view.Lamps;
import com.miophas.singularity_iteration.common.bastion.build.Gleam;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Face;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.492 (BASTION IV): the light that a piece of a wall has while it is a part of it, corner by corner, as the mesh of the wall has it ({@link CubeModel}). What begins to move is drawn
 * with it, so one does not see that somebody else draws it now: a plate keeps it, what turns goes over to the light of the room on the way ({@link CubePen}).
 */
final class WallLight {
    private WallLight() { }

    /** A corner that was not to be seen in the wall. */
    static final int NONE = -1;
    /** Ticks until it is asked again: lamps wake while a gate opens. */
    static final int AGAIN = 20;

    /**
     * Two numbers for each corner, its colour and its light.
     *
     * @param front which side of the faces belongs to the wall, as the faces say it
     * @param base  faces are counted from here
     * @param rest  from the space of the faces to that of base while it is shut; null: they are the same
     * @param side  where the wall looks
     */
    static int[] of(ClientLevel level, List<Face> faces, int front, BlockPos base, @Nullable Matrix4f rest, int side) {
        int[] out = new int[faces.size() * 8];
        Arrays.fill(out, NONE);
        Direction d = Direction.from3DDataValue(side);
        Vector3f[] v = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
        float[] l = new float[5];
        int i = -8;
        for (Face f : faces) {
            i += 8;
            if (f.side() != front || f.what() != Face.PLAIN) continue;
            float mx = -d.getStepX() * 1.2F, my = -d.getStepY() * 1.2F, mz = -d.getStepZ() * 1.2F;      // a little into the block it belongs to
            for (int k = 0; k < 4; k++) {
                v[k].set(f.p()[k * 3], f.p()[k * 3 + 1], f.p()[k * 3 + 2]);
                if (rest != null) rest.transformPosition(v[k]);
                mx += v[k].x; my += v[k].y; mz += v[k].z;
            }
            BlockPos cell = base.offset(Mth.floor(mx / 4), Mth.floor(my / 4), Mth.floor(mz / 4)), before = cell.relative(d);
            int block = Math.max(level.getBrightness(LightLayer.BLOCK, cell), level.getBrightness(LightLayer.BLOCK, before)), sky = Math.max(level.getBrightness(LightLayer.SKY, cell), level.getBrightness(LightLayer.SKY, before));
            Gleam gleam = ThingLight.gleam(level, cell);
            int x = base.getX() - SectionPos.sectionToBlockCoord(cell.getX() >> 4), y = base.getY() - SectionPos.sectionToBlockCoord(cell.getY() >> 4), z = base.getZ() - SectionPos.sectionToBlockCoord(cell.getZ() >> 4);
            for (int k = 0; k < 4; k++) {
                float open = f.open()[k];
                gleam.at(x + v[k].x, y + v[k].y, z + v[k].z, Cell.step(side, 0), Cell.step(side, 1), Cell.step(side, 2), Math.min(1, open), block, sky, l);
                if (open > 1) Gleam.own((open - 1) * Lamps.face(HouseLamps.level(cell.getX(), cell.getY(), cell.getZ())), l);
                out[i + k * 2] = CubeModel.colour(l, 255);
                out[i + k * 2 + 1] = CubeModel.light(l);
            }
        }
        return out;
    }
}
