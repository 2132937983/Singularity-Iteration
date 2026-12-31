package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.ProcessRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.menu.MergedSlots;

import com.miophas.singularity_iteration.common.machine.processing.AdvancedCompressorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedCompressorMenu;
import com.miophas.singularity_iteration.common.processing.Pressing;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 进阶高压压缩机界面. 0.1.11.112 (processing overhaul M5): the instrument screen (docs/gui_processing_machines.md). The
 * figure is the hydraulic press beside its accumulator: the ram strokes as the operation goes on, and the accumulator
 * bottle shows its oil level (the stored share) with a red line at the pressure the next stroke needs. The headline is
 * the oil pressure with a bar and the same red mark; the readouts give the input, the stroke's energy, power and time.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class AdvancedCompressorScreen extends ProcessInstrumentScreen<AdvancedCompressorMenu> {

    public AdvancedCompressorScreen(AdvancedCompressorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    private float pressure() { return (float) Math.max(0, Math.min(1, (menu.pressureTenths.get() / 10.0) / Pressing.FULL_PRESSURE_MPA)); }
    private float required() { return (float) Math.max(0, Math.min(1, (menu.requiredPressureTenths.get() / 10.0) / Pressing.FULL_PRESSURE_MPA)); }

    private static final int BOTTLE_X = 34, BOTTLE_Y = 24, BOTTLE_W = 10, BOTTLE_H = 62;

    @Override
    protected List<Component> partTooltip(int rx, int ry) {
        if (inside(rx, ry, BOTTLE_X - 2, BOTTLE_Y - 2, BOTTLE_W + 4, BOTTLE_H + 4))
            // EXPLAIN_TIP_HIDDEN (0.1.11.182): only the pressure; the accumulator's how-it-works lines are hidden for now
            // return List.of(Component.translatable(K + "accumulator", f1((menu.pressureTenths.get() / 10.0))), Component.translatable(K + "tip.accumulator.1"),
            //     Component.translatable(K + "tip.accumulator.2"));
            return List.of(Component.translatable(K + "accumulator", f1((menu.pressureTenths.get() / 10.0))));
        return super.partTooltip(rx, ry);
    }

    // ---- 0.1.11.455: The press fed from an accumulator; its oil stands at the stored pressure.
    @Override protected Bay.Era era() { return Bay.Era.AUTOMATION; }
    @Override protected int arrowX() { return 122; }
    @Override protected int arrowY() { return MergedSlots.Press.OUT_Y + 1; }

    @Override
    protected void machine(Rig r, Motion m) {
        ProcessRigs.accumulatorPress(r, m, pressure(), required());
    }

    @Override
    protected Component headline() {
        return Component.translatable(K + "accumulator", f1((menu.pressureTenths.get() / 10.0)));
    }

    @Override
    protected int headlineColour() { return INK; }

    @Override
    protected float headlineBar() { return pressure(); }

    @Override
    protected float headlineBarMarker() { return required(); }

    @Override
    protected List<Component> readouts() {
        List<Component> lines = new ArrayList<>();
        ItemStack input = menu.getSlot(AdvancedCompressorBlockEntity.INPUT_SLOT).getItem();
        if (input.isEmpty()) lines.add(Component.translatable(K + "no_material"));
        else lines.add(Component.translatable(K + "press_material", input.getHoverName(), f1((menu.requiredPressureTenths.get() / 10.0))));
        return lines;
    }

    @Override
    protected int status() { return menu.status.get(); }

    @Override
    protected double energyFraction() { return pressure(); }

}
