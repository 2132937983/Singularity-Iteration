// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.turret;

import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_laser_tower;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx.Pen;
import com.miophas.singularity_iteration.common.client.machine.MachineStage;
import com.miophas.singularity_iteration.common.network.LaserTowerBeamPacket;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.461: a turret that is open, or about to close: what the server said of it, and its parts on loan from the chunk. */
abstract class Turret {
    /** A turret moves in steps no longer than this (ticks), and does not catch up on more than that. */
    private static final double STEP = 0.25, LATE = 40;

    final ClientLevel level;
    final BlockPos at;
    /** The corner of the block. */
    final Vec3 corner;
    /** The ids of the targets of the next volley, or of the last one while nothing newer is known. */
    int[] plan = {};
    private double clock = Turrets.now(), heard = Turrets.now();
    private int interval = 15;
    /** Its parts are left out of the chunk; ticks since the chunk was asked to take them back (-1: it was not). */
    private boolean taken;
    private int left = -1;

    Turret(ClientLevel level, BlockPos at) {
        this.level = level;
        this.at = at;
        corner = Vec3.atLowerCornerOf(at);
    }

    void hear(LaserTowerBeamPacket packet) {
        advance(Turrets.now());
        heard = Turrets.now();
        interval = packet.interval();
        accept(packet);
    }

    abstract void accept(LaserTowerBeamPacket packet);
    abstract void idle();
    abstract void step(double dt);
    /** It stands as it does in the chunk mesh. */
    abstract boolean closed();
    abstract void show(TurretMath.Parts out, boolean powered);
    /** What shines on it while it is open. */
    abstract void draw(Pen pen, Vec3 cam, double now);

    void advance(double now) {
        if (now - clock > LATE) clock = now - LATE;
        while (now - clock > 1.0E-6) {
            double dt = Math.min(STEP, now - clock);
            clock += dt;
            step(dt);
        }
    }

    /** False when it is closed and the chunk has its parts again, or when it is gone. */
    boolean tick(double now, double distance) {
        BlockState state = level.getBlockState(at);
        if (!(state.getBlock() instanceof mio_icif_block_laser_tower)) {
            MachineStage.giveBack(at);      // another block may stand there
            return false;
        }
        if (now - heard > interval + 20) idle();    // the word that it ended may be lost
        advance(now);
        boolean moves = !closed() && distance < Turrets.REACH;
        if (moves) {
            left = -1;
            MachineStage.take(at);      // each tick: a reload, or the closing just before, gave them back
            taken = true;
        } else if (taken) {
            if (left < 0) {
                left = 0;
                MachineStage.giveBack(at);
            } else if (++left > MachineStage.OVERLAP) taken = false;
        }
        return taken || !closed();
    }

    boolean drawn() { return taken; }

    /** A place on the turret (blocks from its corner) in the world. */
    Vec3 world(Vec3 in) { return corner.add(in); }

    /** The middle of what is to be hit, as the server aims, where the body is seen now; null when it is dead or not there. */
    @Nullable
    Vec3 body(int id) {
        Entity e = level.getEntity(id);
        return e == null || e.isRemoved() || e instanceof LivingEntity l && l.isDeadOrDying() ? null : e.getPosition(Turrets.partial()).add(0, e.getBbHeight() * 0.6, 0);
    }

    /** The same also of one that has just died. */
    @Nullable
    Vec3 struck(int id) {
        Entity e = level.getEntity(id);
        return e == null ? null : e.getPosition(Turrets.partial()).add(0, e.getBbHeight() * 0.6, 0);
    }

    static Vec3 flat(Vec3 way) {
        Vec3 h = new Vec3(way.x, 0, way.z);
        return h.lengthSqr() < 1.0E-6 ? Vec3.ZERO : h.normalize();
    }
}
