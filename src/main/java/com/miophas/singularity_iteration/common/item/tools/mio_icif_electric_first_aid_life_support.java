package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.core.api.tool.ToggleableElectricTool;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 电力生命维护仪
 * 手持时自动恢复生命值（需要开启自动模式）
 * G键切换自动恢复模式
 */
@SuppressWarnings("null")
public class mio_icif_electric_first_aid_life_support extends mio_icif_tool_elc implements PassiveDeviceRules.WornDevice, com.miophas.singularity_iteration.core.api.tool.IToolModeProvider {

    private static final int MAX_ENERGY = 1000000;
    private static final int TRANSFER_SPEED = 2048;
    private static final int ENERGY_COST = 1000;
    private static final String TAG_AUTO_SUPPLEMENT = "AutoSupplement";

    public mio_icif_electric_first_aid_life_support(Item.Properties properties) {
        super(properties, MAX_ENERGY, 0L, "item_electric_first_aid_life_support", TRANSFER_SPEED, ENERGY_COST, 3);
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, Entity entity, net.minecraft.world.entity.EquipmentSlot equipmentSlot) {
        super.inventoryTick(stack, level, entity, equipmentSlot);

        if (level.isClientSide() || !(entity instanceof Player player)) {
            return;
        }
        // 0.1.11.201 (T5d, decision D7): with Curios the device works from an accessory slot only (PassiveDeviceCurios ticks
        // it there); without Curios it still works from the inventory
        if (!PassiveDeviceRules.fromInventory()) {
            return;
        }
        tickWorn(stack, player);
    }

    /** One tick of the device for its wearer (an accessory slot, or the inventory without Curios). */
    @Override
    public void tickWorn(ItemStack stack, Player player) {
        if (player.level().isClientSide()) {
            return;
        }
        // 0.1.11.3: a dead player's inventory still ticks (keepInventory); one health point made the respawn button do nothing
        if (!player.isAlive() || player.isDeadOrDying()) {
            return;
        }

        if (!getAutoSupplement(stack)) {
            return;
        }

        // 0.1.11.193 (T0, U-01): one health point a second, from one copy only, through the normal heal path
        if (player.getHealth() >= player.getMaxHealth() || !PassiveDeviceRules.onInterval(player, PassiveDeviceRules.FIRST_AID_INTERVAL)) {
            return;
        }
        if (!PassiveDeviceRules.isActingCopy(player, stack, s -> getAutoSupplement(s) && hasEnoughEnergy(s, ENERGY_COST))) {
            return;
        }
        if (consumeEnergy(stack, ENERGY_COST)) {   // 0.1.11.194 (T1, I-09): shared atomic debit
            player.heal(1.0F);
            player.containerMenu.broadcastChanges();
        }
    }

    @Override
    public void toggleActive(ItemStack stack, Player player) {
        boolean autoSupplement = !getAutoSupplement(stack);
        setAutoSupplement(stack, autoSupplement);

        if (autoSupplement) {
            player.sendOverlayMessage(Component.translatable("message.siteration.electric_first_aid_life_support.auto_on"));   // 0.1.11.198 (T5, U-20)
        } else {
            player.sendOverlayMessage(Component.translatable("message.siteration.electric_first_aid_life_support.auto_off"));   // 0.1.11.198 (T5, U-20)
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag tooltipFlag) {
        java.util.List<net.minecraft.network.chat.Component> tooltipComponents = new java.util.ArrayList<>();
        super.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, tooltipFlag);
        PassiveDeviceRules.appendWornHint(tooltipComponents, "charm");   // 0.1.11.201 (T5d)
        tooltipComponents.add(Component.translatable("tooltip.siteration.electric_first_aid_life_support.mode",
            getAutoSupplement(stack)
                ? Component.translatable("tooltip.siteration.electric_first_aid_life_support.auto_on")
                : Component.translatable("tooltip.siteration.electric_first_aid_life_support.auto_off")));
        tooltipComponents.forEach(tooltipOutput);
    }

    public static boolean getAutoSupplement(ItemStack stack) {
        var customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null && !customData.isEmpty()) {
            return customData.copyTag().getBooleanOr(TAG_AUTO_SUPPLEMENT, false);
        }
        return false;
    }

    public static void setAutoSupplement(ItemStack stack, boolean value) {
        var customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.putBoolean(TAG_AUTO_SUPPLEMENT, value);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    // ---- equipment console (IToolModeProvider)
    @Override public java.util.List<net.minecraft.network.chat.Component> toolModes(ItemStack stack) {
        return java.util.List.of(net.minecraft.network.chat.Component.translatable("tool_mode.siteration.auto_off"), net.minecraft.network.chat.Component.translatable("tool_mode.siteration.auto_on"));
    }
    @Override public int toolModeIndex(ItemStack stack) { return getAutoSupplement(stack) ? 1 : 0; }
}
