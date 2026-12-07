package com.miophas.singularity_iteration.common.entity.dynamite;

import com.miophas.singularity_iteration.common.entity.mio_icif_entities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("null")
public class mio_icif_sticky_dynamite_entity extends Entity implements TraceableEntity {

    private static final EntityDataAccessor<Integer> DATA_FUSE = SynchedEntityData.defineId(mio_icif_sticky_dynamite_entity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_STUCK = SynchedEntityData.defineId(mio_icif_sticky_dynamite_entity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_REMOTE = SynchedEntityData.defineId(mio_icif_sticky_dynamite_entity.class, EntityDataSerializers.BOOLEAN);
    private static final int DEFAULT_FUSE = 50;
    private static final float EXPLOSION_POWER = 2.0F;

    @Nullable
    private LivingEntity owner;

    public mio_icif_sticky_dynamite_entity(EntityType<? extends mio_icif_sticky_dynamite_entity> entityType, Level level) {
        super(entityType, level);
        this.blocksBuilding = true;
    }

    public mio_icif_sticky_dynamite_entity(Level level, double x, double y, double z, @Nullable LivingEntity owner, boolean remote) {
        this(mio_icif_entities.STICKY_DYNAMITE_ENTITY.get(), level);
        this.setPos(x, y, z);
        this.setFuse(DEFAULT_FUSE);
        this.setRemote(remote);
        this.owner = owner;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_FUSE, DEFAULT_FUSE);
        builder.define(DATA_STUCK, false);
        builder.define(DATA_REMOTE, false);
    }

    @Override
    protected Entity.MovementEmission getMovementEmission() {
        return Entity.MovementEmission.NONE;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    protected double getDefaultGravity() {
        return isStuck() ? 0.0 : 0.04;
    }

    @Override
    public void tick() {
        if (!isStuck()) {
            this.applyGravity();
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.98));

            if (this.horizontalCollision || this.verticalCollision) {
                this.setStuck(true);
                this.setDeltaMovement(Vec3.ZERO);
            }
        }

        if (!isRemote()) {
            int fuse = this.getFuse() - 1;
            this.setFuse(fuse);
            if (fuse <= 0) {
                this.discard();
                if (!this.level().isClientSide()) {
                    this.explode();
                }
                return;
            }
        }

        this.updateFluidInteraction();
        if (this.level().isClientSide()) {
            this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.3, this.getZ(), 0.0, 0.0, 0.0);
        }
    }

    public void detonate() {
        this.discard();
        if (!this.level().isClientSide()) {
            this.explode();
        }
    }

    protected void explode() {
        this.level().explode(
            this,
            Explosion.getDefaultDamageSource(this.level(), this),
            null,
            this.getX(),
            this.getY(0.0625),
            this.getZ(),
            EXPLOSION_POWER,
            false,
            Level.ExplosionInteraction.TNT
        );
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput compound) {
        compound.putShort("fuse", (short) this.getFuse());
        compound.putBoolean("stuck", this.isStuck());
        compound.putBoolean("remote", this.isRemote());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput compound) {
        this.setFuse(compound.getShortOr("fuse", (short) 0));
        this.setStuck(compound.getBooleanOr("stuck", false));
        this.setRemote(compound.getBooleanOr("remote", false));
    }

    @Nullable
    @Override
    public LivingEntity getOwner() {
        return this.owner;
    }

    public void setFuse(int fuse) {
        this.entityData.set(DATA_FUSE, fuse);
    }

    public int getFuse() {
        return this.entityData.get(DATA_FUSE);
    }

    public void setStuck(boolean stuck) {
        this.entityData.set(DATA_STUCK, stuck);
    }

    public boolean isStuck() {
        return this.entityData.get(DATA_STUCK);
    }

    public void setRemote(boolean remote) {
        this.entityData.set(DATA_REMOTE, remote);
    }

    public boolean isRemote() {
        return this.entityData.get(DATA_REMOTE);
    }

    @Override
    public boolean hurtServer(net.minecraft.server.level.ServerLevel level,
                              net.minecraft.world.damagesource.DamageSource source, float amount) {
        return false;
    }
}
