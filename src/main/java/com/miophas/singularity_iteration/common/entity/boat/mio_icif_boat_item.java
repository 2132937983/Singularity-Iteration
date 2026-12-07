package com.miophas.singularity_iteration.common.entity.boat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.function.Supplier;

@SuppressWarnings("null")
public class mio_icif_boat_item extends Item {

    private final Supplier<EntityType<? extends mio_icif_boat>> boatEntityType;

    public mio_icif_boat_item(Properties properties, Supplier<EntityType<? extends mio_icif_boat>> boatEntityType) {
        super(properties);
        this.boatEntityType = boatEntityType;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        BlockHitResult hitResult = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (hitResult.getType() == HitResult.Type.MISS) {
            return InteractionResult.PASS;
        }
        if (hitResult.getType() != HitResult.Type.BLOCK) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            BlockPos hitPos = hitResult.getBlockPos();
            Direction hitDir = hitResult.getDirection();
            BlockPos spawnPos = hitDir != null ? hitPos.relative(hitDir) : hitPos;

            mio_icif_boat boat = boatEntityType.get().create(serverLevel, null, spawnPos, EntitySpawnReason.SPAWN_ITEM_USE, true, false);
            if (boat == null) {
                return InteractionResult.FAIL;
            }

            boat.setYRot(player.getYRot());
            if (!level.noCollision(boat, boat.getBoundingBox().inflate(-0.1))) {
                return InteractionResult.FAIL;
            }

            if (!level.addFreshEntity(boat)) {
                return InteractionResult.FAIL;
            }

            level.gameEvent(player, GameEvent.ENTITY_PLACE, hitPos);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }

            player.awardStat(Stats.ITEM_USED.get(this));
        }

        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME).heldItemTransformedTo(stack);
    }
}

