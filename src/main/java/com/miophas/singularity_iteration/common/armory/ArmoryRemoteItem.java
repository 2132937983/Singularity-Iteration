package com.miophas.singularity_iteration.common.armory;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;
import net.minecraft.world.level.LevelReader;

/**
 * Armory Remote Controller.
 * <ul>
 *   <li>Sneak + right-click your Armory: pair the remote with it.</li>
 *   <li>Wear it as an accessory (Curios charm / belt slot) or carry it: the Equipment Console's
 *       Armory section then summons / returns suits and exchanges suits with Armor Showcases.</li>
 *   <li>Right-click: open the Equipment Console on that section.</li>
 * </ul>
 */
public class ArmoryRemoteItem extends Item {
    /** Client hook (installed by the client setup): opens the Equipment Console on its Armory section. */
    @org.jetbrains.annotations.Nullable public static volatile Runnable OPEN_CONSOLE;

    public ArmoryRemoteItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) return InteractionResult.PASS;
        Level level = context.getLevel();
        BlockPos base = ArmoryBlock.basePos(level.getBlockState(context.getClickedPos()), context.getClickedPos());
        if (!(level.getBlockEntity(base) instanceof mio_icif_armory armory)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (armory.owner() == null) {
            Component bind = armory.tryBind(player);
            if (bind != null) player.displayClientMessage(bind, true);
            if (armory.owner() == null) return InteractionResult.CONSUME;
        }
        if (!armory.isOwner(player)) {
            player.displayClientMessage(Component.translatable("message.mio_icif.armory.owned", armory.ownerName()), true);
            return InteractionResult.CONSUME;
        }
        context.getItemInHand().set(ArmoryComponents.TARGET.get(), GlobalPos.of(level.dimension(), base.immutable()));
        player.displayClientMessage(Component.translatable("message.mio_icif.armory_remote.paired",
            base.toShortString()), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.get(ArmoryComponents.TARGET.get()) == null) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.mio_icif.armory_remote.unpaired"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (level.isClientSide) {
            Runnable open = OPEN_CONSOLE;
            if (open != null) open.run();
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        GlobalPos target = stack.get(ArmoryComponents.TARGET.get());
        if (target != null) {
            tooltip.add(Component.translatable("item.mio_icif.armory_remote.target", target.pos().toShortString(),
                target.dimension().location().toString()).withStyle(ChatFormatting.AQUA));
        } else {
            tooltip.add(Component.translatable("item.mio_icif.armory_remote.tip.pair").withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("item.mio_icif.armory_remote.tip.open").withStyle(ChatFormatting.DARK_GRAY));
        // 0.1.11.321: the way to the command wheel (players did not find it from the remote)
        tooltip.add(Component.translatable("item.mio_icif.armory_remote.tip.wheel", Component.keybind("key.mio_icif.command_wheel"))
            .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }

    /** Sneak-use on an Armor Showcase must reach the showcase (to unlink it). */
    @Override
    public boolean doesSneakBypassUse(ItemStack stack, LevelReader level, BlockPos pos,
                                      Player player) {
        return level.getBlockState(pos).getBlock() instanceof ArmorShowcaseBlock || level.getBlockState(pos).getBlock() instanceof CradleBlock || level.getBlockState(pos).getBlock() instanceof BayBlock || level.getBlockState(pos).getBlock() instanceof ArmoryHangarBlock;
    }
}
