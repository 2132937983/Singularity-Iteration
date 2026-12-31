package com.miophas.singularity_iteration.common.item.tools;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.miophas.singularity_iteration.common.Singularity_Iteration_Config;
import java.util.Optional;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;

@SuppressWarnings("null")
public class mio_icif_rocket_entity extends ThrowableProjectile {
    /** 0.1.11.193 (T0, W-13): passes through the shooter's allies and a Wingman's owner. */
    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && !ProjectileFriendlyFire.spares(getOwner(), target);
    }

    private float damage = 0.0F;
    private float explosionPower = mio_icif_rocket_launcher.EXPLOSION_POWER;
    private int maxLife = 200;
    private int life = 0;
    private final Set<Entity> hitEntities = new HashSet<>();

    public mio_icif_rocket_entity(EntityType<? extends mio_icif_rocket_entity> entityType, Level level) {
        super(entityType, level);
        this.setNoGravity(false);
    }

    public mio_icif_rocket_entity(EntityType<? extends mio_icif_rocket_entity> entityType, LivingEntity owner, Level level) {
        super(entityType, owner, level);
        this.setNoGravity(false);
        this.setPos(owner.getX(), owner.getEyeY() - 0.1, owner.getZ());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    public void setDamage(float damage) {
        this.damage = damage;
    }

    /** 0.1.8.4: false for AI shooters (Wingman): the blast breaks no blocks. Saved since 0.1.11.3. */
    private boolean terrainDamage = true;

    public void setTerrainDamage(boolean terrain) {
        this.terrainDamage = terrain;
    }

    public void setExplosionPower(float power) {
        this.explosionPower = power;
    }

    @Override
    public void tick() {
        // 0.1.11.3: the collision check runs before the move. It used to run after super.tick() had already moved the
        // rocket, and then moved it again (setPos(end)): twice the velocity per tick, with every other segment never
        // checked, so rockets went through walls and mobs; the client, which moved it once, drifted.
        if (!this.level().isClientSide && this.life < this.maxLife) {
            Vec3 start = this.position();
            Vec3 velocity = this.getDeltaMovement();
            Vec3 end = start.add(velocity);

            BlockHitResult blockHit = this.level().clip(
                new ClipContext(start, end,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, this)
            );

            boolean hitBlock = blockHit.getType() != HitResult.Type.MISS;

            AABB searchBox = this.getBoundingBox().expandTowards(velocity).inflate(1.0D);
            List<Entity> entitiesInPath = this.level().getEntities(this, searchBox,
                entity -> entity != this.getOwner() && entity.isPickable() && entity.isAlive() && !ProjectileFriendlyFire.spares(this.getOwner(), entity)
            );

            Entity closestHitEntity = null;
            double closestEntityDist = Double.MAX_VALUE;

            for (Entity entity : entitiesInPath) {
                AABB entityBox = entity.getBoundingBox().inflate(0.3D);
                Optional<Vec3> hitVec = entityBox.clip(start, end);
                if (hitVec.isPresent() && !this.hitEntities.contains(entity)) {
                    double dist = start.distanceTo(hitVec.get());
                    if (dist < closestEntityDist) {
                        closestHitEntity = entity;
                        closestEntityDist = dist;
                    }
                }
            }

            if (hitBlock) {
                double blockDist = start.distanceTo(blockHit.getLocation());
                if (blockDist < closestEntityDist) {
                    this.setPos(blockHit.getLocation());
                    onImpact(blockHit);
                    this.discard();
                    return;
                }
            }

            if (closestHitEntity != null) {
                this.setPos(start.add(velocity.normalize().scale(closestEntityDist)));
                onEntityHit(closestHitEntity);
                this.discard();
                return;
            }
        }

        super.tick();   // the one move of this tick
        this.life++;
        if (this.life > this.maxLife) {
            this.discard();
            return;
        }

        if (this.level().isClientSide) {
            // 0.1.11.325 (gun audit G-02): the smoke stays where the rocket passed, a few puffs along this tick's step, and a
            // flame at the nozzle. It was one puff flung back at the speed squared (12 blocks a tick): no trail to be seen.
            for (int i = 0; i < SMOKE_PUFFS; i++) {
                double t = (double) i / SMOKE_PUFFS;
                this.level().addParticle(ParticleTypes.SMOKE,
                    Mth.lerp(t, this.xo, this.getX()), Mth.lerp(t, this.yo, this.getY()),
                    Mth.lerp(t, this.zo, this.getZ()),
                    (this.random.nextDouble() - 0.5) * SMOKE_DRIFT, (this.random.nextDouble() - 0.5) * SMOKE_DRIFT + 0.01,
                    (this.random.nextDouble() - 0.5) * SMOKE_DRIFT);
            }
            this.level().addParticle(ParticleTypes.SMALL_FLAME, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
        }
    }

    /** 0.1.11.325 (G-02): smoke puffs per tick along the step, and their drift (blocks per tick). */
    public static final int SMOKE_PUFFS = 3;
    public static final double SMOKE_DRIFT = 0.02;

    // 0.1.11.3: the shot's settings are saved. A rocket in a chunk that unloaded came back with the defaults: terrain
    // damage on and power 5, so a Wingman rocket (no terrain damage) made a TNT-class blast; its life started again.
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Damage", damage);
        tag.putFloat("ExplosionPower", explosionPower);
        tag.putInt("MaxLife", maxLife);
        tag.putInt("Life", life);
        tag.putBoolean("TerrainDamage", terrainDamage);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Damage")) damage = tag.getFloat("Damage");
        if (tag.contains("ExplosionPower")) explosionPower = tag.getFloat("ExplosionPower");
        if (tag.contains("MaxLife")) maxLife = tag.getInt("MaxLife");
        if (tag.contains("Life")) life = tag.getInt("Life");
        if (tag.contains("TerrainDamage")) terrainDamage = tag.getBoolean("TerrainDamage");
    }

    protected void onEntityHit(Entity entity) {
        LivingEntity owner = this.getOwner() instanceof LivingEntity living ? living : null;
        DamageSource source = owner != null ? this.damageSources().mobProjectile(this, owner) : this.damageSources().explosion(null, this);

        if (entity instanceof LivingEntity living) {
            living.hurt(source, this.damage);
            this.hitEntities.add(entity);
        }

        explode(source, owner);
        GunImpact.onEntity(this, this.position(), GunImpact.HEAVY, mio_icif_rocket_launcher.FX_COLOR, entity);   // 0.1.11.327
    }

    protected void onImpact(BlockHitResult result) {
        LivingEntity owner = this.getOwner() instanceof LivingEntity living ? living : null;
        DamageSource source = owner != null ? this.damageSources().mobProjectile(this, owner) : this.damageSources().explosion(null, this);

        explode(source, owner);
        GunImpact.onBlock(this, result, GunImpact.HEAVY, mio_icif_rocket_launcher.FX_COLOR);   // 0.1.11.327
    }

    private void explode(DamageSource source, LivingEntity owner) {
        if (this.explosionPower > 0.0F && owner != null) {
            // 0.1.11.197 (T4, D5): the blast alone (the extra ring of 2 × power damage is gone); D6: terrain by config
            // 0.1.11.453: a blast of its own; the game would play it a third slower and as TNT
            this.level().explode(owner, Explosion.getDefaultDamageSource(this.level(), owner), null, this.getX(), this.getY(), this.getZ(), this.explosionPower, false,
                terrainDamage && Singularity_Iteration_Config.weaponsDamageTerrain()
                    ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE,
                ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, Holder.direct(SoundEvents.EMPTY));
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), mio_icif_sounds.COMBAT_BLAST_LARGE.get(), SoundSource.BLOCKS, 4.0F,
                0.95F + this.random.nextFloat() * 0.1F);
        }

        spawnImpactParticles();
    }

    @Override
    protected void onHit(HitResult result) {
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
    }

    private void spawnImpactParticles() {
        // 爆炸火焰粒子效果已移除
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double d0 = this.getBoundingBox().getSize() * 10.0;
        if (Double.isNaN(d0)) d0 = 1.0;
        d0 *= 64.0 * getViewScale();
        return distance < d0 * d0;
    }
}