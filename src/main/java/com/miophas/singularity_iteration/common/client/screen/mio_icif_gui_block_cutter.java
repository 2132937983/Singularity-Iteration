package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Stuff;
import com.miophas.singularity_iteration.common.client.rig.ProcessRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_block_cutter;
import com.miophas.singularity_iteration.common.menu.producer.BlockCutterMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import java.util.Locale;
import net.minecraft.world.inventory.Slot;

/**
 * 方块切割机界面. 0.1.11.115 (processing overhaul M8): the instrument screen (docs/gui_processing_machines.md). The figure is
 * the circular saw from the side, its blade turning while it cuts (steel grey for the iron blade, pale cyan for the
 * diamond one) and the kerf going down into the block as the cut goes on. The readouts give the blade with its hardness
 * and durability, the material's hardness and the wear of a cut, the recipe's energy, power and time.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_block_cutter extends ProcessInstrumentScreen<BlockCutterMenu> {

    private static final int DIAMOND = 0xFF7FD3D8;
    private float angle;

    public mio_icif_gui_block_cutter(BlockCutterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    private ItemStack blade() { return menu.getSlot(mio_icif_block_cutter.BLADE_SLOT).getItem(); }
    private int bladeHardness() {
        ItemStack b = blade();
        return mio_icif_block_cutter.bladeHardness(b);   // 0.1.11.179: the block entity's (it knows the refined iron blade)
    }

    private static final int SAW_X = 96;

    // ---- 0.1.11.455: A saw bench: the wheel comes down into the block with the synced progress; no blade, no wheel.
    @Override protected Bay.Era era() { return Bay.Era.AUTOMATION; }
    @Override protected int arrowX() { return 120; }
    @Override protected int arrowY() { return MergedSlots.Cutter.OUT_Y + 1; }

    @Override
    protected void machine(Rig r, Motion m) {
        ProcessRigs.saw(r, m, bladeHardness(), Stuff.of(menu.getSlot(mio_icif_block_cutter.INPUT_SLOT).getItem(), ProcessRigs.ROCK));
    }

    @Override
    protected Component headline() {
        return Component.translatable(K + (running() ? "cutting" : "stopped"));
    }

    @Override
    protected int headlineColour() { return running() ? INK : DIM; }

    @Override
    protected List<Component> readouts() {
        List<Component> lines = new ArrayList<>();
        ItemStack b = blade();
        int bh = bladeHardness();
        if (bh == 0) lines.add(Component.translatable(K + "no_blade"));
        else lines.add(Component.translatable(K + "blade", bh, b.getMaxDamage() - b.getDamageValue(), b.getMaxDamage()));
        int mh = menu.materialHardness.get();
        if (mh > 0) {
            double r = bh > 0 ? (double) mh / bh : 0;
            lines.add(Component.translatable(K + "cut_wear", mh, String.format(Locale.ROOT, "%.2f", r * r)));
        }
        return lines;
    }

    @Override
    protected int status() { return menu.status.get(); }

    @Override
    protected double energyFraction() { return menu.energyPermille.get() / 1000.0; }

    // 0.1.11.143: the blade slot shows a ghost blade and says what goes there
    @Override
    protected ItemStack slotGhost(Slot slot) {
        return slot.index == BlockCutterMenu.BLADE_SLOT
            ? itemOf("mio_icif:resource/item_iron_cut_blade") : super.slotGhost(slot);
    }

    @Override
    protected Component slotHint(Slot slot) {
        return slot.index == BlockCutterMenu.BLADE_SLOT
            ? Component.translatable(K + "slot.blade") : super.slotHint(slot);
    }

}
