// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.tools;

import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 0.1.11.328 (bow audit, the demo choice "both": real arrows, and an energy arrow when there are none): the hard-light arrow
 * a nano bow makes from EU when the player carries no arrow. It flies and hits as an arrow of the bow (Power, Punch, Flame,
 * the overcharge), cannot be picked up, and breaks into sparks where it strikes a block instead of sticking.
 */
public class NanoEnergyArrow extends AbstractArrow {
    public NanoEnergyArrow(EntityType<? extends NanoEnergyArrow> type, Level level) {
        super(type, level);
    }

    public NanoEnergyArrow(EntityType<? extends NanoEnergyArrow> type, LivingEntity owner, Level level, @Nullable ItemStack weapon) {
        super(type, owner, level, new ItemStack(Items.ARROW), weapon);
        this.pickup = Pickup.DISALLOWED;
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.ARROW);
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (this.level() instanceof ServerLevel server) {
            var at = hit.getLocation();
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.2);
            server.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, 0.05, 0.05, 0.05, 0.03);
        }
        this.discard();
    }
}
