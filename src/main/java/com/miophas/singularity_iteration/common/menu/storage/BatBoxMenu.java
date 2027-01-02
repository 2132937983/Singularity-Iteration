package com.miophas.singularity_iteration.common.menu.storage;

import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.item.IItemAPI;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.FeMachineBridge;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The battery boxes and every other box of the family. The screen shows the whole bank (boxes side by side that work as one)
 * and a map of it, see {@link AbstractEnergyStorageBlockEntity#bankMap}.
 */
public class BatBoxMenu extends MachineMenu<AbstractEnergyStorageBlockEntity> {
    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 244, SLOT_Y = 142, INVENTORY_Y = 162;
    private static final int W = AbstractEnergyStorageBlockEntity.MAP_W, H = AbstractEnergyStorageBlockEntity.MAP_H;

    /** The bank's EU and room, and this box's own EU. */
    public final Wide energy = wide(AbstractEnergyStorageBlockEntity::bankAmount), maxEnergy = wide(AbstractEnergyStorageBlockEntity::bankCapacity),
        ownEnergy = wide(m -> m.getEnergyStorage().getAmount());
    public final Value redstoneMode = value(AbstractEnergyStorageBlockEntity::getRedstoneMode), bankSize = value(AbstractEnergyStorageBlockEntity::getBankSize);
    public final Wide packetSize = wide(AbstractEnergyStorageBlockEntity::getPacketSize), bankIn = wide(AbstractEnergyStorageBlockEntity::getBankIn),
        bankOut = wide(AbstractEnergyStorageBlockEntity::getBankOut), bankPackets = wide(AbstractEnergyStorageBlockEntity::bankPackets);
    public final Value tier = value(AbstractEnergyStorageBlockEntity::bankTierCode),
        outputOn = flag(AbstractEnergyStorageBlockEntity::outputOn);
    /** This box's column (x + width times z), then a byte for each column: how full it is, how many boxes stand in it. */
    public final Values map = values(1 + AbstractEnergyStorageBlockEntity.MAP_INTS, AbstractEnergyStorageBlockEntity::bankMap);

    public BatBoxMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public BatBoxMenu(int id, Inventory inventory, @Nullable AbstractEnergyStorageBlockEntity machine) {
        super(mio_icif_menus.BAT_BOX_MENU_TYPE.get(), id, inventory, machine, AbstractEnergyStorageBlockEntity::getItemHandler, 6);
        charge(0, 8, SLOT_Y, BatBoxMenu::takesPower);
        battery(1, 26, SLOT_Y, stack -> givesPower(stack) || MioIcifAPI.instance().getItemAPI().isElectricArmor(stack));
        armour(inventory, 98, SLOT_Y);
        player(inventory, INVENTORY_Y, INVENTORY_Y + 58);
    }

    private static boolean takesPower(ItemStack stack) {
        if (FeMachineBridge.chargeable(stack)) return true;
        IItemAPI api = MioIcifAPI.instance().getItemAPI();
        return api.isBattery(stack) ? !api.isBatteryFull(stack) : api.isElectricArmor(stack) && api.getElectricArmorStored(stack) < api.getElectricArmorMaxEnergy(stack);
    }

    /** How full the column at (x, z) of the map is: 1 to 15, 0 without a box. */
    public int fill(int x, int z) { return column(x, z) & 15; }
    /** How many boxes stand in the column at (x, z). */
    public int stack(int x, int z) { return column(x, z) >>> 4; }

    private int column(int x, int z) {
        int i = x + W * z;
        return x < 0 || z < 0 || x >= W || z >= H ? 0 : map.get(1 + i / 4) >>> 8 * (i % 4) & 255;
    }

    /** 0: the next redstone mode. */
    @Override
    protected boolean pressed(AbstractEnergyStorageBlockEntity machine, Player player, int button) {
        return stepped(machine, player, button, 1);
    }

    @Override
    protected boolean stepped(AbstractEnergyStorageBlockEntity machine, Player player, int setting, int by) {
        if (setting != 0) return false;
        machine.setRedstoneMode((byte) Math.floorMod(machine.getRedstoneMode() + by, AbstractEnergyStorageBlockEntity.REDSTONE_MODES));
        return true;
    }
}
