// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.445: a Wingman between its bay in the full-size hall and the sky over the ring ({@link HangarPassage}). Its suit is with it
 * all the way: it leaves the Armory when the Wingman stands in the bay and goes back when it stands there again. When the hall
 * breaks under it, it flies on by itself. 0.1.11.483: the same for a bay or a dock of a base ({@link BerthWay}), which has one Wingman and so no turns to wait for. Not saved: a Wingman that is loaded in a bay just flies out.
 */
final class WingmanPassage {
    private final WingmanEntity self;
    @Nullable private BlockPos pad;
    private int bay, wait;
    private boolean home, quick;
    private HangarPassage.Exit exit = HangarPassage.Exit.RING;
    private double t;
    /** A bay of a base, and where he was when he began to back into it. */
    @Nullable private Bay berth;
    private double[] from = {0, 0, 0};

    WingmanPassage(WingmanEntity self) { this.self = self; }

    boolean running() { return pad != null; }

    /** 0.1.11.484: ticks until it stands in its bay; -1: it is not on its way in. */
    double homeLeft() { return pad == null || !home ? -1 : Math.max(0, (berth != null ? BerthWay.homeTicks() : HangarPassage.homeTicks()) - t); }

    /** It stands in bay {@code bay} and leaves by {@code exit} when the way is free. */
    void leave(ArmoryHangarBlockEntity hall, int bay, boolean quick, HangarPassage.Exit exit) {
        ServerLevel world = (ServerLevel) self.level();
        begin(hall, bay, false, exit);
        this.quick = quick;
        wait = hall.ringForLaunch(world.getGameTime(), quick);
        face(hall.standYaw(bay));
        self.show(WingmanEntity.DATA_LANDED, true);
        Vec3 at = hall.standPoint(bay);
        WingmanSoundQueue.play(world, at.add(0, 1, 0), mio_icif_sounds.ARMORY_ARM_RELEASE.get(), SoundSource.BLOCKS, 1, 0.9F, wait);
        WingmanSoundQueue.play(world, at.add(0, 1, 0), mio_icif_sounds.ARMORY_LAUNCH.get(), SoundSource.BLOCKS, 1.0F, 0.9F + 0.04F * bay,
            wait + (int) (HangarPassage.unlock(quick) * 1.6));
    }

    /** On its way home: it takes the way in when it is before it and nobody else uses it; true once it is under way. */
    boolean enter(ArmoryHangarBlockEntity hall, int bay) {
        if (running()) return true;
        HangarPassage.Exit exit = hall.exit();
        if (exit == null || hall.gate(exit).distanceToSqr(self.position()) > 1.4 * 1.4 || !hall.ringForHome(self.level().getGameTime())) return false;
        begin(hall, bay, true, exit);
        return true;
    }

    /** He stands in a bay of a base and steps out of it after {@code wait} ticks. */
    void leave(BlockPos at, Bay bay, boolean quick, int wait) {
        begin(at, bay, false);
        this.quick = quick;
        this.wait = wait;
        face(bay.yaw());
        self.show(WingmanEntity.DATA_LANDED, true);
    }

    /** On his way home and before his bay: he backs into it. */
    boolean enter(BlockPos at, Bay bay) {
        if (running()) return true;
        if (bay.mouth().distanceToSqr(self.position()) > 2 * 2) return false;
        begin(at, bay, true);
        from = bay.from(self.position());
        return true;
    }

    private void begin(BlockPos at, Bay bay, boolean home) {
        pad = at.immutable();
        berth = bay;
        this.home = home;
        quick = false;
        t = 0;
        wait = 0;
    }

    private boolean berth(ServerLevel world, @Nullable Player owner) {
        if (!(world.isLoaded(pad) && world.getBlockEntity(pad) instanceof ArmorShowcaseBlockEntity store && berth.equals(store.berth()))) {      // it was broken, or turned, or is used otherwise
            end();
            return false;
        }
        self.footing.setGround(false);
        self.footing.idleThisTick = true;
        self.fallDistance = 0;
        self.target = null;
        if (wait > 0) {
            wait--;
            go(berth.feet());
            return true;
        }
        t++;
        if (!home && self.state() == WingmanEntity.RETURNING && t < BerthWay.unlock(quick)) {      // called back before he left
            home = true;
            from = new double[]{0, 0, 0};
            t = BerthWay.homeTicks();
        }
        boolean stands = home ? BerthWay.stands(t) : t < BerthWay.unlock(quick);
        if (stands != self.landed()) self.show(WingmanEntity.DATA_LANDED, stands);
        go(berth.at(home ? BerthWay.home(from, t) : BerthWay.out(t, quick)));
        if (home) {
            face(Mth.rotLerp(Math.min(1F, (float) t / 12F), self.getYRot(), berth.yaw()));
            if (t < BerthWay.homeTicks()) return true;
            Vec3 at = berth.feet();
            world.playSound(null, at.x, at.y + 1, at.z, mio_icif_sounds.ARMORY_LATCH.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            self.homeward.secure();
            self.discard();
            return true;
        }
        self.show(WingmanEntity.DATA_BRACE, stands && t > BerthWay.unlock(quick) * .4);
        face(berth.yaw());
        if (t >= BerthWay.ticks(quick)) {
            end();
            self.setDeltaMovement(0, 1.1, 0);
        }
        return true;
    }

    private void begin(ArmoryHangarBlockEntity hall, int bay, boolean home, HangarPassage.Exit exit) {
        this.exit = exit;
        pad = hall.getBlockPos();
        this.bay = bay;
        this.home = home;
        t = 0;
        wait = 0;
        self.show(WingmanEntity.DATA_PASSAGE, bay + 1 | (home ? 8 : 0) | (exit == HangarPassage.Exit.FRONT ? 16 : 0));
    }

    /** One tick of the way; false when there is none, or no longer. */
    boolean tick(ServerLevel world, @Nullable Player owner) {
        if (pad == null) return false;
        if (berth != null) return berth(world, owner);
        if (!(world.isLoaded(pad) && world.getBlockEntity(pad) instanceof ArmoryHangarBlockEntity hall && hall.hall() && hall.holds(bay))) {
            end();
            return false;
        }
        self.footing.setGround(false);
        self.footing.idleThisTick = true;      // it decides itself when it stands
        self.fallDistance = 0;
        self.target = null;
        if (wait > 0) {
            wait--;
            go(hall.standPoint(bay));
            return true;
        }
        t++;
        float stand = hall.standYaw(bay);
        if (!home && self.state() == WingmanEntity.RETURNING && t < HangarPassage.unlock(quick)) {      // called back before it left
            home = true;
            t = HangarPassage.homeTicks();
        }
        if (home) {
            double all = HangarPassage.homeTicks();
            go(hall.hallPoint(HangarPassage.home(bay, t, exit)));
            face(Mth.rotLerp(Math.min(1F, (float) t / 14F), self.getYRot(), stand));
            boolean stands = t > all - HangarPassage.unlock(false);
            if (stands != self.landed()) self.show(WingmanEntity.DATA_LANDED, stands);
            if (t >= all) {
                Vec3 at = hall.standPoint(bay);
                world.playSound(null, at.x, at.y + 1, at.z, mio_icif_sounds.ARMORY_LATCH.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                self.homeward.secure();
                self.discard();
            }
            return true;
        }
        go(hall.hallPoint(HangarPassage.out(bay, t, quick, exit)));
        boolean stands = t < HangarPassage.unlock(quick);
        if (stands != self.landed()) self.show(WingmanEntity.DATA_LANDED, stands);
        boolean brace = stands && t > HangarPassage.unlock(quick) * 0.4;
        self.show(WingmanEntity.DATA_BRACE, brace);
        face(Mth.rotLerp((float) HangarPassage.turned(t, quick), stand, owner == null ? stand : owner.getYRot()));
        if (t >= HangarPassage.ticks(quick)) {
            end();
            double v = HangarPassage.speed(quick, exit);
            self.setDeltaMovement(exit == HangarPassage.Exit.RING ? new Vec3(0, v, 0) : Vec3.atLowerCornerOf(hall.facing().getNormal()).scale(v));
        }
        return true;
    }

    /** Leaves the way where it is (the hall broke, it was shot down). */
    void end() {
        if (pad != null && !home) self.helm.inbound();      // 0.1.11.450: its way to its owner begins here
        pad = null;
        berth = null;
        self.noPhysics = false;
        self.show(WingmanEntity.DATA_PASSAGE, 0);
        self.show(WingmanEntity.DATA_LANDED, false);
        self.show(WingmanEntity.DATA_BRACE, false);
    }

    /** The movement of this tick ends at {@code to}. The frame of the hall is not in the way: the path is clear by its plan. */
    private void go(Vec3 to) {
        self.noPhysics = true;
        self.setDeltaMovement(to.subtract(self.position()));
    }

    private void face(float yaw) {
        self.setYRot(yaw);
        self.yBodyRot = yaw;
        self.yHeadRot = yaw;
        self.setXRot(0);
    }
}
