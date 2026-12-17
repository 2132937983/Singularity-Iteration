package com.miophas.singularity_iteration.common.menu.oilrig;

import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** The oil rig: where it drills and how it goes; the same on the two cores and on the panel. */
public class OilRigPanelMenu extends MachineMenu<BlockEntity> {

    /** A block entity whose menu this is. */
    public interface Rig {
        BlockPos getDrillCoordinate();
        int getCoreState();
    }

    public final Value drillX = value(m -> ((Rig) m).getDrillCoordinate().getX()), drillY = value(m -> ((Rig) m).getDrillCoordinate().getY()),
        drillZ = value(m -> ((Rig) m).getDrillCoordinate().getZ()), coreState = value(m -> ((Rig) m).getCoreState());

    public OilRigPanelMenu(int id, Inventory inventory) { this(id, inventory, null); }

    /** @param rig a {@link Rig} */
    public OilRigPanelMenu(int id, Inventory inventory, @Nullable BlockEntity rig) {
        super(mio_icif_menus.OIL_RIG_PANEL_MENU_TYPE.get(), id, inventory, rig);
        player(inventory, 84, 142);
    }
}
