package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.core.api.item.ILighterItem;

import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * 电力光源产生器
 * 右键点击方块侧面放置电力光源方块
 * 对齐原版打火石逻辑
 */
@SuppressWarnings("null")
public class mio_icif_electric_lighter extends mio_icif_tool_elc implements ILighterItem {

    private static final int MAX_ENERGY = 200000;
    private static final int TRANSFER_SPEED = 128;
    private static final int ENERGY_COST = 500;

    public mio_icif_electric_lighter(Item.Properties properties) {
        super(properties, MAX_ENERGY, 0L, "item_electric_lighter", TRANSFER_SPEED, ENERGY_COST, 1);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();

        if (player == null) {
            return InteractionResult.FAIL;
        }

        if (context.getClickedFace() == null) {
            return InteractionResult.FAIL;
        }

        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            clearArea(level, player);
            return InteractionResult.SUCCESS;
        }

        BlockState clickedState = level.getBlockState(pos);
        // clicking an existing electric light switches it off (removes it); 0.1.11.193 (T0, U-11): needs no charge,
        // but needs the right to change the block
        if (clickedState.is(mio_icif_blocks.ELECTRIC_LIGHT.get())) {
            if (!com.miophas.singularity_iteration.common.util.BlockEditPermission.canEdit(player, level, pos, context.getClickedFace(), stack)) return InteractionResult.FAIL;
            level.removeBlock(pos, false);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 0.8F, 1.6F);
            return InteractionResult.SUCCESS;
        }
        if (!hasEnoughEnergy(stack, ENERGY_COST)) {
            player.sendOverlayMessage(Component.translatable("message.siteration.electric_lighter.no_energy"));
            return InteractionResult.FAIL;
        }
        BlockPos placePos = pos;
        if (!clickedState.canBeReplaced()) {
            placePos = pos.relative(context.getClickedFace());
        }

        if (!com.miophas.singularity_iteration.common.util.BlockEditPermission.canEdit(player, level, placePos, context.getClickedFace(), stack)) {
            return InteractionResult.FAIL;
        }

        BlockState placeState = level.getBlockState(placePos);
        if (!placeState.canBeReplaced()) {
            return InteractionResult.FAIL;
        }

        BlockState lightState = mio_icif_blocks.ELECTRIC_LIGHT.get().defaultBlockState();
        if (!lightState.canSurvive(level, placePos)) {
            return InteractionResult.FAIL;
        }

        // 0.1.11.194 (T1, I-09): the debit comes first, through the shared atomic path
        if (consumeEnergy(stack, ENERGY_COST) && level.setBlockAndUpdate(placePos, lightState)) {
            level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 0.5F);   // 0.1.11.193: the user hears it too
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.FAIL;
    }

    public static final int CLEAR_RADIUS = 8;

    /** Shift + right-click (on a block or in the air): removes every electric light within 8 blocks. */
    @Override
    public net.minecraft.world.InteractionResult use(Level level, Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) return net.minecraft.world.InteractionResult.PASS;
        if (!level.isClientSide()) clearArea(level, player);
        return (level.isClientSide() ? net.minecraft.world.InteractionResult.SUCCESS : net.minecraft.world.InteractionResult.CONSUME).heldItemTransformedTo(stack);
    }

    public static int clearArea(Level level, Player player) {
        BlockPos center = player.blockPosition();
        int removed = 0;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-CLEAR_RADIUS, -CLEAR_RADIUS, -CLEAR_RADIUS),
                center.offset(CLEAR_RADIUS, CLEAR_RADIUS, CLEAR_RADIUS))) {
            if (level.getBlockState(p).is(mio_icif_blocks.ELECTRIC_LIGHT.get()) && com.miophas.singularity_iteration.common.util.BlockEditPermission.canEdit(player, level, p, null, ItemStack.EMPTY)) {
                level.removeBlock(p, false);
                removed++;
            }
        }
        level.playSound(null, center, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.6F, 1.6F);
        player.sendOverlayMessage(Component.translatable("message.siteration.electric_lighter.cleared", removed));
        return removed;
    }

    @Override
    public boolean canPerformAction(net.minecraft.world.item.ItemInstance instance, net.neoforged.neoforge.common.ItemAbility itemAbility) {
        if (!(instance instanceof ItemStack stack)) return false;
        // 0.1.11.198 (T5, U-10): a fire starter only; it answered yes to every ability (shears, axe stripping, hoe tilling)
        return net.neoforged.neoforge.common.ItemAbilities.DEFAULT_FLINT_ACTIONS.contains(itemAbility);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, tooltipFlag);
        tooltipOutput.accept(Component.translatable("tooltip.siteration.electric_lighter.desc"));
        tooltipOutput.accept(Component.translatable("tooltip.siteration.electric_lighter.remove").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
