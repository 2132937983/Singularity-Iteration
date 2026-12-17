package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_sorter_elc;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.network.mio_icif_KeyboardManager;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** The sorter: its buffer and seven filters for each side. */
public class SorterElcMenu extends ElectricMenu<mio_icif_sorter_elc> {

    private static final int FIRST_UPGRADE = 1, UPGRADES = 3;

    public final Value defaultOutputDirection = value(m -> m.getDefaultOutputDirection().get3DDataValue());

    public SorterElcMenu(int id, Inventory inventory, FriendlyByteBuf opened) {
        this(id, inventory, (mio_icif_sorter_elc) null);
        blockPos = opened.readBlockPos();
    }

    public SorterElcMenu(int id, Inventory inventory, @Nullable mio_icif_sorter_elc machine) {
        super(mio_icif_menus.SORTER_ELC_MENU_TYPE.get(), id, inventory, machine, 15);
        single(0, 188, 219, stack -> mio_icif_sorter_elc.acceptsSorterBattery(stack, hasTransformer()));
        for (int i = 0; i < UPGRADES; i++) addSlot(new MachineSlot(FIRST_UPGRADE + i, 188, 161 + i * 18, Integer.MAX_VALUE, this::isTransformerUpgrade) {
            @Override public boolean mayPickup(Player player) {
                return isTransformerUpgrade(getItem()) ? mio_icif_KeyboardManager.mayTakeTransformerUpgrade(player) : super.mayPickup(player);
            }
        });
        for (int i = 0; i < 11; i++) input(4 + i, 8 + i * 18, 141);
        for (int i = 0; i < 42; i++) {
            int filter = i;
            mark(80 + i % 7 * 18, 19 + i / 7 * 20, m -> m.getFilterStack(filter), (m, stack) -> m.setFilterStack(filter, stack));
        }
        player(inventory, 161, 219);
    }

    private boolean hasTransformer() {
        for (int i = 0; i < UPGRADES; i++) if (isTransformerUpgrade(slots.get(FIRST_UPGRADE + i).getItem())) return true;
        return false;
    }

    @Override protected int getUpgradeSlotStart() { return FIRST_UPGRADE; }
    @Override protected int getUpgradeSlotCount() { return UPGRADES; }
}
