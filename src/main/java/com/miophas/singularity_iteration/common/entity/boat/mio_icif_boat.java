package com.miophas.singularity_iteration.common.entity.boat;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.Item;
import java.util.function.Supplier;
import net.minecraft.world.level.Level;

@SuppressWarnings("null")
public abstract class mio_icif_boat extends Boat {

    public mio_icif_boat(EntityType<? extends Boat> entityType, Level level, Supplier<Item> dropItem) {
        super(entityType, level, dropItem);
    }


    public abstract double getTopSpeed();

    public abstract double getBreakMotion();

    public abstract double getAccelerationFactor();

}
