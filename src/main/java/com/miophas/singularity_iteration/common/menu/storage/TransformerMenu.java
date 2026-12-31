package com.miophas.singularity_iteration.common.menu.storage;

import com.miophas.singularity_iteration.common.util.WorldSounds;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** A transformer: what comes in, what goes out, and the three modes. */
public class TransformerMenu extends MachineMenu<IndependentTransformerBlockEntity> {
    private static final int UP = 0, DOWN = 1, REDSTONE = 2;
    private final Value mode = value(IndependentTransformerBlockEntity::savedMode), signal = flag(IndependentTransformerBlockEntity::hasNeighborRedstoneSignal);
    /** The packets of the low and the high side. */
    public final Wide lowSideLimit = wide(IndependentTransformerBlockEntity::lowPacket), highSideLimit = wide(IndependentTransformerBlockEntity::highPacket);

    public TransformerMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public TransformerMenu(int id, Inventory inventory, @Nullable IndependentTransformerBlockEntity machine) {
        super(mio_icif_menus.TRANSFORMER_MENU_TYPE.get(), id, inventory, machine);
        player(inventory, 137, 195);
    }

    /** Whether it steps up now; under redstone control the signal decides. */
    public boolean stepsUp() { return mode.get() == REDSTONE ? signal.on() : mode.get() == UP; }

    /** The button of the mode it is in (0: redstone control, 1: step down, 2: step up). */
    public int modeButton() { return mode.get() == REDSTONE ? 0 : mode.get() == DOWN ? 1 : 2; }

    /** 0: redstone control, 1: step down, 2: step up, as the buttons stand on the screen. */
    @Override
    protected boolean pressed(IndependentTransformerBlockEntity machine, Player player, int button) {
        if (button < 0 || button > 2) return false;
        int before = machine.savedMode();
        machine.setSavedMode(button == 0 ? REDSTONE : button == 1 ? DOWN : UP);
        if (machine.savedMode() != before) WorldSounds.at(player.level(), machine.getBlockPos(), mio_icif_sounds.SERVICE_CALIBRATE);
        return true;
    }
}
