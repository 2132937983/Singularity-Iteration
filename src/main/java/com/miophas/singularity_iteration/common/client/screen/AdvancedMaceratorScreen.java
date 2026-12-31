package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Stuff;
import com.miophas.singularity_iteration.common.client.rig.ProcessRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.ChatFormatting;

/**
 * 进阶旋风打粉机界面. 0.1.11.110 (processing overhaul M3): the instrument screen (docs/gui_processing_machines.md). The
 * figure is the air-swept mill seen from above: the grinding ring with three rollers and, in the middle, the classifier
 * rotor with its blades, all turning at the synced rotor speed. The readouts give the speed (with a bar), the input, the
 * energy, the cut size d50 and the circulating load; a flat button switches hold speed.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class AdvancedMaceratorScreen extends ProcessInstrumentScreen<AdvancedMaceratorMenu> {

    private static final float CLASSIFIER_TURNS_PER_SECOND = 1.4F, ROLLER_ORBITS_PER_SECOND = 0.35F;
    private float classifier, orbit;

    public AdvancedMaceratorScreen(AdvancedMaceratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    private float speed() { return Math.max(0, Math.min(1, menu.rotorSpeedPermille.get() / 1000F)); }

    private static final int MILL_X = 79, MILL_Y = 67, CYCLONE_X = 141;
    private float swirl;

    @Override
    protected List<Component> partTooltip(int rx, int ry) {
        // EXPLAIN_TIP_HIDDEN (0.1.11.182): the cyclone's how-it-works text, hidden for now
        // return inside(rx, ry, CYCLONE_X - 11, 20, 22, 47) ? figureTooltip() : super.partTooltip(rx, ry);
        return super.partTooltip(rx, ry);
    }

    // ---- 0.1.11.455: A ring mill with its classifier; the cyclone winds the flour down into the tray.
    @Override protected Bay.Era era() { return Bay.Era.AUTOMATION; }
    @Override protected int arrowX() { return 106; }
    @Override protected int arrowY() { return 40; }

    @Override
    protected void machine(Rig r, Motion m) {
        ProcessRigs.cycloneMill(r, m, speed(), Stuff.of(menu.getSlot(AdvancedMaceratorBlockEntity.INPUT_SLOT).getItem(), ProcessRigs.ROCK));
    }

    @Override
    protected Component headline() {
        return Component.translatable(K + "speed", Math.round(speed() * 100));
    }

    @Override
    protected int headlineColour() { return INK; }

    @Override
    protected List<Component> readouts() {
        List<Component> lines = new ArrayList<>();
        ItemStack input = menu.getSlot(AdvancedMaceratorBlockEntity.INPUT_SLOT).getItem();
        if (input.isEmpty()) lines.add(Component.translatable(K + "no_material"));
        else lines.add(Component.translatable(K + "material", input.getHoverName(), f1(menu.workIndexTenths.get() / 10.0)));
        float s = speed();
        lines.add(s > 0
            ? Component.translatable(K + "cyclone", Math.round(AdvancedMaceratorBlockEntity.FULL_SPEED_D50 / Math.sqrt(s)),
                Math.round(AdvancedMaceratorBlockEntity.FULL_SPEED_CIRCULATING_LOAD * s))
            : Component.translatable(K + "cyclone_idle"));
        return lines;
    }

    @Override
    protected int status() { return menu.status.get(); }

    @Override
    protected void drawExtras(GuiGraphics g, int mouseX, int mouseY) {
        // 0.1.11.143: an icon in the figure window's corner, pressed while the speed is held
        iconSwitch(g, 0, ICON_LOCK, menu.holdSpeedOn.on(), AdvancedMaceratorMenu.BUTTON_HOLD_SPEED, mouseX, mouseY,
            List.of(Component.translatable(K + "hold"), Component.translatable(K + "tip.hold.1").withStyle(ChatFormatting.GRAY),
                Component.translatable(K + "tip.hold.2").withStyle(ChatFormatting.GRAY)));
    }

    @Override
    protected float headlineBar() { return speed(); }

    @Override
    protected int buttonCount() { return 1; }

}
