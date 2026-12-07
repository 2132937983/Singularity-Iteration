package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_teleporter_elc;
import com.miophas.singularity_iteration.core.api.item.IFrequencyTransmitterItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;

@SuppressWarnings("null")
public class mio_icif_frequency_transmitter extends Item implements IFrequencyTransmitterItem {

    private static final String TAG_TARGET_SET = "targetSet";
    private static final String TAG_TARGET_X = "targetX";
    private static final String TAG_TARGET_Y = "targetY";
    private static final String TAG_TARGET_Z = "targetZ";
    /** 0.1.11.193 (T0, U-03): the dimension of the first teleporter; a copy without it is from before and counts as this one. */
    private static final String TAG_TARGET_DIM = "targetDim";

    public mio_icif_frequency_transmitter(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = player.getItemInHand(context.getHand());

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof mio_icif_teleporter_elc teleporter)) {
            return InteractionResult.PASS;
        }

        // 0.1.11.193 (T0, U-04): linking changes the teleporters, so it is asked for as any edit is (claims)
        if (!com.miophas.singularity_iteration.common.util.BlockEditPermission.canEdit(player, level, pos, context.getClickedFace(), stack)) {
            player.sendOverlayMessage(Component.translatable("message.siteration.tool.no_permission"));
            return InteractionResult.FAIL;
        }

        CompoundTag tag = getOrCreateTag(stack);
        boolean targetSet = tag.getBooleanOr(TAG_TARGET_SET, false);
        String dimension = level.dimension().identifier().toString();

        if (!targetSet) {
            tag.putBoolean(TAG_TARGET_SET, true);
            tag.putString(TAG_TARGET_DIM, dimension);
            tag.putInt(TAG_TARGET_X, pos.getX());
            tag.putInt(TAG_TARGET_Y, pos.getY());
            tag.putInt(TAG_TARGET_Z, pos.getZ());
            saveTag(stack, tag);
            player.sendOverlayMessage(Component.translatable("item.siteration.normal.item_freq.linked_first",
                pos.getX(), pos.getY(), pos.getZ()));
        } else {
            BlockPos firstPos = new BlockPos(
                tag.getIntOr(TAG_TARGET_X, 0),
                tag.getIntOr(TAG_TARGET_Y, 0),
                tag.getIntOr(TAG_TARGET_Z, 0)
            );

            if (firstPos.equals(pos)) {
                player.sendOverlayMessage(Component.translatable("item.siteration.normal.item_freq.same_teleporter"));
                return InteractionResult.CONSUME;
            }
            // 0.1.11.193 (T0, U-03): a link only joins two teleporters of one dimension
            if (tag.contains(TAG_TARGET_DIM) && !tag.getStringOr(TAG_TARGET_DIM, "").equals(dimension)) {
                player.sendOverlayMessage(Component.translatable("message.siteration.tool.other_dimension"));
                return InteractionResult.CONSUME;
            }
            // 0.1.11.193 (T0, U-05): reading a teleporter in an unloaded chunk loaded that chunk
            if (!level.isLoaded(firstPos)) {
                player.sendOverlayMessage(Component.translatable("message.siteration.tool.target_unloaded"));
                return InteractionResult.CONSUME;
            }
            if (!com.miophas.singularity_iteration.common.util.BlockEditPermission.canEdit(player, level, firstPos, null, stack)) {
                player.sendOverlayMessage(Component.translatable("message.siteration.tool.no_permission"));
                return InteractionResult.CONSUME;
            }

            BlockEntity firstBlockEntity = level.getBlockEntity(firstPos);
            if (!(firstBlockEntity instanceof mio_icif_teleporter_elc firstTeleporter)) {
                player.sendOverlayMessage(Component.translatable("item.siteration.normal.item_freq.first_invalid"));
                tag.putBoolean(TAG_TARGET_SET, false);
                saveTag(stack, tag);
                return InteractionResult.CONSUME;
            }

            firstTeleporter.setTargetPos(pos);
            teleporter.setTargetPos(firstPos);

            firstTeleporter.setChanged();
            teleporter.setChanged();

            player.sendOverlayMessage(Component.translatable("item.siteration.normal.item_freq.link_established",
                firstPos.getX(), firstPos.getY(), firstPos.getZ(),
                pos.getX(), pos.getY(), pos.getZ()));

            tag.putBoolean(TAG_TARGET_SET, false);
            saveTag(stack, tag);
        }

        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (level.isClientSide()) {
            return InteractionResult.SUCCESS.heldItemTransformedTo(stack);
        }

        CompoundTag tag = getOrCreateTag(stack);
        boolean targetSet = tag.getBooleanOr(TAG_TARGET_SET, false);

        if (targetSet) {
            tag.putBoolean(TAG_TARGET_SET, false);
            saveTag(stack, tag);
            player.sendOverlayMessage(Component.translatable("item.siteration.normal.item_freq.cleared"));
        } else {
            player.sendOverlayMessage(Component.translatable("item.siteration.normal.item_freq.help"));
        }

        return InteractionResult.SUCCESS.heldItemTransformedTo(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, tooltipFlag);

        CompoundTag tag = getTag(stack);
        if (tag != null && tag.getBooleanOr(TAG_TARGET_SET, false)) {
            BlockPos pos = new BlockPos(
                tag.getIntOr(TAG_TARGET_X, 0),
                tag.getIntOr(TAG_TARGET_Y, 0),
                tag.getIntOr(TAG_TARGET_Z, 0)
            );
            tooltipOutput.accept(Component.translatable("item.siteration.normal.item_freq.tooltip_linked",
                pos.getX(), pos.getY(), pos.getZ()));
        } else {
            tooltipOutput.accept(Component.translatable("item.siteration.normal.item_freq.tooltip_unlinked"));
        }
    }

    private CompoundTag getOrCreateTag(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag existing = customData.copyTag();
            if (existing != null && !existing.isEmpty()) {
                return existing;
            }
        }
        return new CompoundTag();
    }

    private CompoundTag getTag(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        return customData != null ? customData.copyTag() : null;
    }

    private void saveTag(ItemStack stack, CompoundTag tag) {
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }
}