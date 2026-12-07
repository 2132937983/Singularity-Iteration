package com.miophas.singularity_iteration.common.item.normal;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class ThoriumBatteryItem extends mio_icif_bat {
    private static final int AUTO_CHARGE_RATE = 9;

    public ThoriumBatteryItem(Properties properties) {
        super(properties, Integer.MAX_VALUE, Integer.MAX_VALUE, "item_thorium_battery", AUTO_CHARGE_RATE);
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, Entity entity, net.minecraft.world.entity.EquipmentSlot equipmentSlot) {
        super.inventoryTick(stack, level, entity, equipmentSlot);   // inventory auto-charge mode
        if (level.isClientSide() || !(entity instanceof Player player)) return;   // server only: a client-side top-up was overwritten by the next sync (charge bar jitter)
        if (level.getGameTime() % 20 != 0) return; // 每20tick(1秒)执行一次，而不是每tick
        if (getEnergy(stack) < getMaxEnergy()) {
            addEnergy(stack, AUTO_CHARGE_RATE * 20); // 补偿：每次充20倍的量
            // 只在玩家打开容器界面时才广播变化，避免每tick发送网络包
            if (player.containerMenu != player.inventoryMenu) {
                player.containerMenu.broadcastChanges();
            }
        }
    }
}