// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.lattice;

import com.miophas.singularity_iteration.common.armory.ArmorShowcaseBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryHangarBlockEntity;
import com.miophas.singularity_iteration.common.armory.Bay;
import com.miophas.singularity_iteration.common.armory.HangarRules;
import com.miophas.singularity_iteration.common.bastion.block.GateBlockEntity;
import com.miophas.singularity_iteration.common.bastion.block.DriveBlockEntity;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlockEntity;
import com.miophas.singularity_iteration.common.bastion.build.Way;
import com.miophas.singularity_iteration.common.bastion.cube.Opening;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.sight.Mark;
import com.miophas.singularity_iteration.common.bastion.view.Drum;
import com.miophas.singularity_iteration.common.bastion.view.GearWall;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): where the lattice view puts its eight corners: round the suit and not round the block that holds it, round one place of a wall and not round the wall.
 *
 * @param foot the middle of its foot, in the world; turn: degrees about it
 * @param lo   the box round it, from there; hi: the other corner
 */
record SightFrame(Vec3 foot, float turn, Vector3f lo, Vector3f hi) {
    static SightFrame person(Vec3 feet, float yaw) { return new SightFrame(feet, -yaw, new Vector3f(-.52F, 0, -.34F), new Vector3f(.52F, 1.95F, .34F)); }

    static SightFrame block(BlockPos at) { return new SightFrame(Vec3.atBottomCenterOf(at), 0, new Vector3f(-.5F, 0, -.5F), new Vector3f(.5F, 1, .5F)); }

    /** Null: this client does not have it, too far away or gone since. */
    @Nullable
    static SightFrame of(ClientLevel level, Mark m, float partial) {
        if (m.kind() == Mark.Kind.WINGMAN) {
            Entity e = level.getEntity(m.index());
            return e == null || e.isRemoved() ? null : new SightFrame(e.getPosition(partial), 0, new Vector3f(-.5F, 0, -.5F), new Vector3f(.5F, e.getBbHeight() + .1F, .5F));
        }
        BlockEntity be = level.isLoaded(m.at()) ? level.getBlockEntity(m.at()) : null;
        if (be instanceof ArmorShowcaseBlockEntity stand) {
            Bay bay = stand.bay();
            if (bay == null) return new SightFrame(Vec3.atBottomCenterOf(m.at()), 0, new Vector3f(-.55F, 0, -.55F), new Vector3f(.55F, 2.3F, .55F));
            if (!stand.isDrum() || m.kind() != Mark.Kind.SUIT) return person(bay.feet(), bay.yaw());
            float yaw = bay.yaw() - Drum.yaw(m.index(), stand.drumAt(level.getGameTime(), partial));
            double a = Math.toRadians(-yaw);
            return person(bay.feet().add((Math.sin(a) - bay.x()) * Kit.DRUM, 0, (Math.cos(a) - bay.z()) * Kit.DRUM), yaw);
        }
        if (be instanceof ArmoryHangarBlockEntity h) {
            if (h.hall()) return person(h.standPoint(m.index()), h.standYaw(m.index()));
            float s = HangarRules.SUIT_SCALE;
            return new SightFrame(h.rackPoint(m.index()).subtract(0, 1.3 * s, 0), -h.facing().toYRot(), new Vector3f(-.52F, 0, -.34F).mul(s), new Vector3f(.52F, 1.95F, .34F).mul(s));
        }
        if (be instanceof GearWallBlockEntity wall) {
            if (wall.rack()) return block(m.at());
            Stand s = wall.stand();
            float y = GearWall.middle(m.index());
            return s == null ? null : of(s, new Vector3f(-1.4F, y - .42F, -.3F), new Vector3f(1.4F, y + .42F, .3F));
        }
        if (be instanceof DriveBlockEntity drive) {
            Opening o = drive.opening();
            if (o == null) return block(m.at());
            Way w = Way.of(o);
            return new SightFrame(new Vec3(w.mx(), w.y0(), w.mz()), w.yaw(), new Vector3f(w.lo()[0], w.lo()[1], w.lo()[2]), new Vector3f(w.hi()[0], w.hi()[1], w.hi()[2]));
        }
        if (be instanceof GateBlockEntity gate) {
            Stand s = gate.stand();
            if (s == null) return null;
            Vector3f lo = new Vector3f(9), hi = new Vector3f(-9), p = new Vector3f();
            for (float[] b : s.kind().boxes()) {
                lo.min(p.set(b[0], b[1], b[2]).div(16));
                hi.max(p.set(b[3], b[4], b[5]).div(16));
            }
            float wide = s.layout().stretch();
            return of(s, lo.mul(wide, 1, 1), hi.mul(wide, 1, 1));
        }
        return be == null ? null : block(m.at());
    }

    private static SightFrame of(Stand s, Vector3f lo, Vector3f hi) { return new SightFrame(new Vec3(s.mx(), s.y(), s.mz()), s.kind().yaw(s.turn()), lo, hi); }

    Matrix4f at(double ox, double oy, double oz) { return new Matrix4f().translate((float) (foot.x - ox), (float) (foot.y - oy), (float) (foot.z - oz)).rotateY((float) Math.toRadians(turn)); }

    Vec3 middle() {
        Vector3f m = new Matrix4f().rotateY((float) Math.toRadians(turn)).transformPosition(new Vector3f(lo).add(hi).div(2));
        return foot.add(m.x, m.y, m.z);
    }

    /** From its middle to its edge, as the eye takes it: a wide gate is not meant far beside it. */
    float size() { return Math.min(1.1F, new Vector3f(hi).sub(lo).length() * .36F); }
}
