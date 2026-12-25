package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_metal_former;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** The metal former. */
public class MetalFormerMenu extends ProcessingMenu<mio_icif_metal_former> {
    public static final int INPUT_SLOT = 0;

    /** The number of the mode ({@link #getMode}). */
    public final Value modeIndex = value(m -> m.getMode().ordinal()), power = power();

    public MetalFormerMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public MetalFormerMenu(int id, Inventory inventory, @Nullable mio_icif_metal_former machine) {
        super(mio_icif_menus.METAL_FORMER_MENU_TYPE.get(), id, inventory, machine, 7, mio_icif_metal_former::processStatus);
        input(INPUT_SLOT, MergedSlots.Former.IN_X, MergedSlots.Former.IN_Y);
        battery(1);
        output(2, MergedSlots.Former.OUT_X, MergedSlots.Former.OUT_Y);
        upgrades(3, 4);
        player(inventory);
    }

    public mio_icif_metal_former.MetalFormerMode getMode() { return mio_icif_metal_former.MetalFormerMode.values()[Math.floorMod(modeIndex.get(), 3)]; }

    /** The button goes to the next mode. */
    @Override
    protected boolean pressed(mio_icif_metal_former machine, Player player, int button) { return stepped(machine, player, button, 1); }

    /** 0: the mode. */
    @Override
    protected boolean stepped(mio_icif_metal_former machine, Player player, int setting, int by) {
        if (setting != 0) return false;
        machine.setMode(mio_icif_metal_former.MetalFormerMode.values()[Math.floorMod(machine.getMode().ordinal() + by, 3)]);
        var mode = mio_icif_block_metal_former.MetalFormerMode.valueOf(machine.getMode().name());
        machine.getLevel().setBlockAndUpdate(machine.getBlockPos(), machine.getBlockState().setValue(mio_icif_block_metal_former.MODE, mode));
        machine.getLevel().playSound(null, machine.getBlockPos(), mio_icif_sounds.METAL_FORMER_SWITCH.get(), SoundSource.BLOCKS, 0.9F, 0.95F + player.getRandom().nextFloat() * 0.1F);
        return true;
    }
}
