package com.miophas.singularity_iteration.common.entity.boat;

import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

@SuppressWarnings("null")
public class mio_icif_rubber_boat extends mio_icif_boat {

    private static final double BREAK_RUBBER_THRESHOLD = 0.26;

    public mio_icif_rubber_boat(EntityType<? extends mio_icif_rubber_boat> entityType, Level level) {
        super(entityType, level, mio_icif_normal.ENTITY_RUBBER_BOAT::get);
    }


    @Override
    public double getTopSpeed() {
        return 0.35;
    }

    @Override
    public double getBreakMotion() {
        return 0.23;
    }

    @Override
    public double getAccelerationFactor() {
        return 1.0;
    }

    @Override
    protected void destroy(net.minecraft.server.level.ServerLevel level, DamageSource source) {
        this.kill(level);
        if (level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.ENTITY_DROPS)) {
            double speed = getDeltaMovement().horizontalDistance();
            level.playSound(null, blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.BLOCKS, 1.0F, 2.0F);
            if (speed > BREAK_RUBBER_THRESHOLD) {
                this.spawnAtLocation(level, mio_icif_normal.BROKEN_RUBBER_BOAT.get());
            } else {
                this.spawnAtLocation(level, mio_icif_normal.ENTITY_RUBBER_BOAT.get());
            }
        }
        this.gameEvent(GameEvent.ENTITY_DIE);
    }
}

