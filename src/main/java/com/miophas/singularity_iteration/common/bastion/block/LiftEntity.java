// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.bastion.view.Lift;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.470 (BASTION): the deck of a lift while it goes. Its place is where its floor is, and that follows from the time alone ({@link Lift}), so nobody has to send it.
 *
 * <p>Each client carries its own player: the deck and who stands on it take the same step at the same moment, after everything else in the tick, and until the next one it is a floor
 * like any other. The server believes a player where he is, as always; there the deck is nothing that one could bump into, for a player it hears of is a moment behind. It carries
 * the others: animals, items, Wingmen.
 */
public final class LiftEntity extends Entity {
    private static final EntityDataAccessor<Integer> FROM = SynchedEntityData.defineId(LiftEntity.class, EntityDataSerializers.INT), TO = SynchedEntityData.defineId(LiftEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(LiftEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> ACROSS = SynchedEntityData.defineId(LiftEntity.class, EntityDataSerializers.BOOLEAN);
    /** 0.1.11.488: blocks along x and z of a deck that is cut out of a floor; 0: the one of a landing. */
    private static final EntityDataAccessor<Integer> WIDE = SynchedEntityData.defineId(LiftEntity.class, EntityDataSerializers.INT), DEEP = SynchedEntityData.defineId(LiftEntity.class, EntityDataSerializers.INT);
    private static final double THICK = .5, HALF_X = 2.21, HALF_Z = 1.92, EDGE = .03;

    private int age = -1;
    /** Client: it asks the clock how far it is: it is new, or it turned round. */
    private boolean fresh = true;
    private BlockPos left = BlockPos.ZERO, goes = BlockPos.ZERO;
    private List<BlockPos> stops = List.of();

    public LiftEntity(EntityType<? extends LiftEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        blocksBuilding = false;
    }

    LiftEntity(Level level, Vec3 at, boolean across, Lift lift, BlockPos left, BlockPos goes, List<BlockPos> stops) {
        this(BastionRegistry.LIFT.get(), level);
        entityData.set(FROM, (int) lift.from());
        entityData.set(TO, (int) lift.to());
        entityData.set(SINCE, level.getGameTime());
        entityData.set(ACROSS, across);
        this.left = left;
        this.goes = goes;
        this.stops = List.copyOf(stops);
        setPos(at);
        setOldPosAndRot();
    }

    /** A deck that is cut out of a floor, blocks along x and z. wait: ticks until it starts: what covers its way opens first. */
    LiftEntity(Level level, Vec3 at, int wide, int deep, Lift lift, int wait, BlockPos left, BlockPos goes, List<BlockPos> stops) {
        this(level, at, false, lift, left, goes, stops);
        entityData.set(WIDE, wide);
        entityData.set(DEEP, deep);
        entityData.set(SINCE, level.getGameTime() + wait);
        age = -1 - wait;
        setBoundingBox(makeBoundingBox());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(FROM, 0).define(TO, 0).define(SINCE, 0L).define(ACROSS, false).define(WIDE, 0).define(DEEP, 0); }

    public Lift way() { return Lift.of(entityData.get(FROM), entityData.get(TO)); }

    /** 0.1.11.484: ticks since it was called, as far as this side has come. */
    public int age() { return Math.max(0, age); }

    /** 0.1.11.491: it waits until its way is open, and what one sees of it are still the blocks of the floor. */
    public boolean rests() { return age < 0; }

    /** It stands across: its long side along z. */
    public boolean across() { return entityData.get(ACROSS); }

    public int wide() { return entityData.get(WIDE); }
    public int deep() { return entityData.get(DEEP); }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SINCE.equals(key)) fresh = true;
        if (ACROSS.equals(key) || WIDE.equals(key) || DEEP.equals(key)) setBoundingBox(makeBoundingBox());
    }

    @Override
    protected AABB makeBoundingBox() {
        double x = wide() > 0 ? wide() / 2. - EDGE : across() ? HALF_Z : HALF_X, z = wide() > 0 ? deep() / 2. - EDGE : across() ? HALF_X : HALF_Z;
        return new AABB(getX() - x, getY() - THICK, getZ() - z, getX() + x, getY(), getZ() + z);
    }

    // ------------------------------------------------------------------ a step
    @Override
    public void tick() {
        if (level().isClientSide) return;      // there it goes when all others have gone: client.bastion.LiftRide
        age++;
        long time = level().getGameTime();
        Lift lift = way();
        if (age < lift.arrives() && !stands(goes, lift.to()) && stands(left, lift.from())) lift = turns(lift, time);
        double old = getY(), now = lift.at(age);
        setPos(getX(), now, getZ());
        for (BlockPos p : stops) {
            LiftStop e = stop(p);
            if (e == null) continue;
            if (age < lift.arrives() && lift.needs(e.floor(), age, e.ahead())) e.passes(time);
            if (age == Lift.REST && p.equals(left)) e.leaves();
            if (age == lift.arrives() && p.equals(goes)) e.arrives();
        }
        double r = Math.max(3, Math.max(wide(), deep()) / 2. + .5);
        LiftStop.soft(level(), new AABB(getX() - r, Math.min(lift.from(), lift.to()) - 1, getZ() - r, getX() + r, Math.max(lift.from(), lift.to()) + 3, getZ() + r));
        if (lift.moves(age)) for (Entity e : riders(old)) if (!(e instanceof Player)) carry(e, old, late(old));
        if (age > lift.arrives() + Lift.STAYS) {
            if (stop(goes) instanceof LiftStop l && l.here()) l.up();
            discard();
        }
    }

    @Nullable private LiftStop stop(BlockPos p) { return level().isLoaded(p) && level().getBlockEntity(p) instanceof LiftStop l ? l.works() : null; }

    /** Somebody can arrive there: it is a floor of that height. What is not loaded is what it was. */
    private boolean stands(BlockPos p, double floor) { return !level().isLoaded(p) || stop(p) instanceof LiftStop l && l.floor() == floor; }

    /** 0.1.11.491: the floor it goes to was taken apart: it goes back from where it is. */
    private Lift turns(Lift lift, long time) {
        Lift back = lift.back();
        age = lift.turned(age);
        BlockPos p = left;
        left = goes;
        goes = p;
        entityData.set(FROM, (int) back.from());
        entityData.set(TO, (int) back.to());
        entityData.set(SINCE, time - age);
        for (BlockPos q : stops) if (stop(q) instanceof LiftStop l) l.waits(time - age + back.arrives() + Lift.STAYS + 2, q.equals(goes));
        return back;
    }

    /** Client: one step, and everybody on it. mine: the player whose steps are made here. */
    public void step(Entity mine) {
        Lift lift = way();
        age = fresh ? (int) Math.max(-200, Math.min(level().getGameTime() - entityData.get(SINCE), lift.arrives())) : age + 1;
        fresh = false;
        double old = getY();
        setPos(getX(), lift.at(age), getZ());
        if (lift.moves(age) || age == lift.arrives()) for (Entity e : riders(old)) carry(e, old, e == mine ? Lift.EXACT : late(old));
    }

    /** What one hears of somebody is two or three steps old. */
    private double late(double old) { return Lift.LATE + 3 * Math.abs(getY() - old); }

    private List<Entity> riders(double old) {
        return level().getEntities(this, getBoundingBox().expandTowards(0, old - getY(), 0).inflate(0, late(old), 0), e -> !e.isPassenger() && !e.isSpectator() && !(e instanceof LiftEntity));
    }

    private void carry(Entity e, double old, double near) {
        AABB b = getBoundingBox();
        if (e.getX() < b.minX - .2 || e.getX() > b.maxX + .2 || e.getZ() < b.minZ - .2 || e.getZ() > b.maxZ + .2) return;
        double feet = e.getY(), up = e.getDeltaMovement().y;
        if (!Lift.takes(feet, up, old, getY(), near, e instanceof Player p && p.getAbilities().flying)) return;
        e.setPos(e.getX(), getY(), e.getZ());
        if (up < 0) e.setDeltaMovement(e.getDeltaMovement().multiply(1, 0, 1));
        e.setOnGround(true);
        e.resetFallDistance();
    }

    // ------------------------------------------------------------------ what it is for the game
    @Override public boolean canBeCollidedWith() { return level().isClientSide; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isAttackable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isIgnoringBlockTriggers() { return true; }
    @Override public boolean shouldBeSaved() { return false; }      // the landing it goes to knows that it comes
    @Override public boolean canUsePortal(boolean passengers) { return false; }
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) { return false; }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE; }
    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
