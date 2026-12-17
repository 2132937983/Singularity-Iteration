package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.kuentity.mio_icif_lathe;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.core.api.item.ILatheItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** The lathe; a button turns one segment. */
public class LatheMenu extends MachineMenu<mio_icif_lathe> {

    public static final int TOOL_SLOT = mio_icif_lathe.TOOL_SLOT, LATHE_SLOT = mio_icif_lathe.LATHE_SLOT;

    public LatheMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public LatheMenu(int id, Inventory inventory, @Nullable mio_icif_lathe machine) {
        super(mio_icif_menus.LATHE_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), mio_icif_lathe.TOTAL_SLOTS);
        slot(TOOL_SLOT, 10, 30, stack -> stack.getItem() instanceof ILatheItem.ILatheTool);
        slot(LATHE_SLOT, 10, 12, stack -> stack.getItem() instanceof ILatheItem);
        output(mio_icif_lathe.OUTPUT_SLOT, 10, 57);
        player(inventory, 84, 142);
    }

    @Override protected boolean pressed(mio_icif_lathe machine, Player player, int button) { return machine.process(button); }
}
