package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_reactor_nuke;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The nuke: eight stacks of industrial TNT around the nuclear material. */
public class NukeMenu extends MachineMenu<mio_icif_reactor_nuke> {
    /** The power at which the bar on the screen is full. */
    public static final int FULL_POWER = 1000;
    private static final int[][] TNT = {{52, 8}, {26, 35}, {26, 89}, {52, 116}, {106, 116}, {133, 89}, {133, 35}, {106, 8}};
    public final Value explosionPower = value(m -> (long) m.calculateExplosionPower());

    public NukeMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public NukeMenu(int id, Inventory inventory, @Nullable mio_icif_reactor_nuke machine) {
        super(mio_icif_menus.NUKE_MENU_TYPE.get(), id, inventory, machine, mio_icif_reactor_nuke::getItemHandler, mio_icif_reactor_nuke.SLOT_COUNT);
        for (int i = 0; i < TNT.length; i++) input(i, TNT[i][0], TNT[i][1]);
        input(mio_icif_reactor_nuke.NUCLEAR_SLOT, 79, 62);
        player(inventory, 137, 195);
    }

    /** What the nuke does not take moves between the inventory and the hotbar. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack moved = super.quickMoveStack(player, index);
        return moved.isEmpty() && index >= mio_icif_reactor_nuke.SLOT_COUNT && index < slots.size() ? tidy(index) : moved;
    }
}
