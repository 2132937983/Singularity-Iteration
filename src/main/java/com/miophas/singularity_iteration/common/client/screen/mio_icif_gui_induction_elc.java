package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.ProcessRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_induction_elc;
import com.miophas.singularity_iteration.common.menu.producer.InductionElcMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.ChatFormatting;

/**
 * 感应炉界面. 0.1.11.113 (processing overhaul M6): the instrument screen (docs/gui_processing_machines.md). The figure is
 * the induction furnace from above: the crucible glowing with its temperature, the two charges in it, and the copper coil
 * around it, its turns pulsing while the heater draws power. The headline is the melt temperature with a bar; smelting
 * begins at once and gets quicker up to 1,600 °C (0.1.11.455); flat buttons switch heat hold and collect the banked experience.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_induction_elc extends ProcessInstrumentScreen<InductionElcMenu> {

    private static final int COPPER = 0xFFB87333, COPPER_HOT = 0xFFE0A060;
    private float phase;

    public mio_icif_gui_induction_elc(InductionElcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    private static final int CRUCIBLE_X = 85, CRUCIBLE_Y = 67, ARROW_LEFT = 118;

    @Override protected boolean overArrow(int rx, int ry) {
        return super.overArrow(rx, ry) || inside(rx, ry, ARROW_LEFT, MergedSlots.Induction.OUT_B_Y + 1, 22, 15);
    }

    // ---- 0.1.11.455: The crucible from above in its water-cooled coil; the field runs through the turns while power goes in.
    @Override protected Bay.Era era() { return Bay.Era.AUTOMATION; }
    @Override protected int arrowX() { return ARROW_LEFT; }
    @Override protected int arrowY() { return MergedSlots.Induction.OUT_A_Y + 1; }

    @Override
    protected void machine(Rig r, Motion m) {
        int t = menu.temperature.get();
        ProcessRigs.induction(r, m, t, menu.powerNow.get() > 0 && (menu.working.on() || menu.heatHold.on() || t < mio_icif_induction_elc.MAX_TEMPERATURE - 1));
    }

    @Override
    protected Component headline() {
        return Component.translatable(K + "melt", menu.temperature.get());
    }

    @Override
    protected int headlineColour() { return INK; }

    @Override
    protected float headlineBar() { return (float) (menu.temperature.get() / mio_icif_induction_elc.MAX_TEMPERATURE); }

    @Override
    protected List<Component> readouts() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(K + "induction_power", menu.powerNow.get(), Math.round(menu.smeltRatePermille.get() / 10.0)));
        int s = menu.secondsToFullHeat.get();
        lines.add(s > 0 ? Component.translatable(K + "to_full_heat", s) : Component.translatable(K + "at_full_heat",
            Math.round(mio_icif_induction_elc.LOSS_AT_MAX_EU * (menu.insulated.on() ? mio_icif_induction_elc.RETENTION_LOSS_SHARE : 1))));
        return lines;
    }

    @Override
    protected int status() { return menu.status.get(); }

    @Override
    protected void drawExtras(GuiGraphics g, int mouseX, int mouseY) {
        // 0.1.11.143: icons in the figure window's corner (heat hold shows pressed while on)
        iconSwitch(g, 1, ICON_FLAME, menu.heatHold.on(), InductionElcMenu.BUTTON_HEAT_HOLD, mouseX, mouseY,
            List.of(Component.translatable(K + "heat_hold"), Component.translatable(K + "tip.heat_hold.1").withStyle(ChatFormatting.GRAY),
                Component.translatable(K + "tip.heat_hold.2").withStyle(ChatFormatting.GRAY)));
        iconButton(g, 0, ICON_XP, false, InductionElcMenu.BUTTON_COLLECT_XP, mouseX, mouseY,
            List.of(Component.translatable(K + "collect_xp", f1(menu.storedXpTenths.get() / 10.0)),
                Component.translatable(K + "tip.collect_xp").withStyle(ChatFormatting.GRAY)));
    }

    @Override
    protected int buttonCount() { return 2; }

}
