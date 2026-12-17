package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.core.api.item.IWeedingTrowelItem;

import com.miophas.singularity_iteration.core.api.crop.IPlanter;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * Weeding trowel.
 * It removes weeds from crop sticks.
 * It uses the iron tier and has the attack damage and attack speed of an iron tool.
 */
@SuppressWarnings("null")
public class WeedingTrowelItem extends Item implements IWeedingTrowelItem {

    // Uses the iron tier.
public static final Tier TIER = Tiers.IRON;
    
    // Values from the iron hoe: attack damage +1, attack speed -2 (resulting attack speed 2.0).
public static final float ATTACK_DAMAGE_BONUS = 1.0F;
    public static final float ATTACK_SPEED = -2.0F;

    public WeedingTrowelItem(Properties properties) {
        super(properties.stacksTo(1));
    }
    
    /**
     * Creates the tool attributes. The method is based on HoeItem.createAttributes.
     */
    public static ItemAttributeModifiers createAttributes(Tier tier, float attackDamageBonus, float attackSpeed) {
        return ItemAttributeModifiers.builder()
            .add(
                Attributes.ATTACK_DAMAGE,
                new AttributeModifier(
                    BASE_ATTACK_DAMAGE_ID, 
                    attackDamageBonus + tier.getAttackDamageBonus(), 
                    AttributeModifier.Operation.ADD_VALUE
                ),
                EquipmentSlotGroup.MAINHAND
            )
            .add(
                Attributes.ATTACK_SPEED,
                new AttributeModifier(
                    BASE_ATTACK_SPEED_ID, 
                    attackSpeed, 
                    AttributeModifier.Operation.ADD_VALUE
                ),
                EquipmentSlotGroup.MAINHAND
            )
            .build();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();

        // 获取方块实体
        if (player == null || player.isSpectator() || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) return InteractionResult.FAIL;
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof IPlanter planter)) {
            return InteractionResult.PASS;
        }

        // 检查是否有杂草
        if (planter.getPlant() == null || !planter.getPlant().getTypeId().equals("weed")) {
            if (!level.isClientSide && player != null) {
                player.displayClientMessage(Component.translatable("message.mio_icif.weeding_trowel.no_weed"), true);
            }
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide) {
            var originalPlant = planter.getPlant();
            int originalGrowthStage = planter.getGrowthStage();
            int originalProgress = planter.getProgress();

            // 先获取杂草掉落物
            List<ItemStack> drops = List.of(new ItemStack(
                mio_icif_normal.WEED.get(), originalGrowthStage));

            // Keep the crop mutation and its drops transactional. Entity joins can be
            // rejected by platform hooks; consuming the weed and tool anyway would
            // silently destroy the harvest.
            List<ItemEntity> spawnedDrops = new ArrayList<>();
            for (ItemStack drop : drops) {
                if (!drop.isEmpty()) {
                    ItemEntity itemEntity = new ItemEntity(
                        level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, drop);
                    itemEntity.setDefaultPickUpDelay();
                    if (!level.addFreshEntity(itemEntity)) {
                        spawnedDrops.forEach(ItemEntity::discard);
                        planter.setPlant(originalPlant);
                        planter.setGrowthStage(originalGrowthStage);
                        planter.setProgress(originalProgress);
                        planter.updateState();
                        return InteractionResult.FAIL;
                    }
                    spawnedDrops.add(itemEntity);
                }
            }

            // 清除杂草
            planter.reset();
            // 更新方块状态以同步客户端
        planter.updateState();

            // 0.1.11.196 (T3, M-09): the result on the action bar, not in chat. No durability, as in IC2.
            player.displayClientMessage(Component.translatable("message.mio_icif.weeding_trowel.success"), true);
        }

        return InteractionResult.SUCCESS;
    }
}


