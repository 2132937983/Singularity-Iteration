package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Stuff;
import com.miophas.singularity_iteration.common.client.rig.ProcessRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.menu.producer.CannerElcMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.fluids.FluidStack;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.ItemStack;

/**
 * 装罐机界面. 0.1.11.116 (processing overhaul M9): the instrument screen (docs/gui_processing_machines.md). The headline is
 * the mode; the buttons switch the mode, swap the tanks or clear either tank.
 *
 * <p>0.1.11.175: the first merged screen. The figure window took the panel's right two thirds for a bare drawing while the
 * slots that matter stood small in the corner; now the machine is drawn on the panel with its slots in it, in pixel art:
 * the input tank on the left and the output tank on the right as full-height gauges, the hopper with the material slot on
 * top, the filler head over the can slot, the progress arrow to the output slot, the energy bolt over the battery slot at
 * the far left. The pipes the mode works carry water (with running light while it runs): "tank to cell" and mixing from
 * the left tank into the filler, "cell to tank" and mixing from the filler into the right tank.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_canner_elc extends ProcessInstrumentScreen<CannerElcMenu> {

    private static final String[] MODES = {"mode_canning", "mode_empty_to_tank", "mode_fill_from_tank", "mode_mix"};
    private static final String[] ICON_CLEAR_TANK = {"..###..", "#######", ".#.#.#.", ".#.#.#.", ".#.#.#.", ".#...#.", ".#####."};

    public mio_icif_gui_canner_elc(CannerElcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    private int mode() { return Math.max(0, Math.min(3, menu.mode.get())); }

    // ---- 0.1.11.175: the merged layout (panel coordinates; the slots are CannerElcMenu's) ----
    // 0.1.11.180: 176 wide (the tanks narrower, the machine between them closer)
    private static final int TANK_IN_X = 34, TANK_OUT_X = 152, TANK_Y = 20, TANK_W = 12, TANK_H = 70;
    // 0.1.11.176: the bolt stands right on the battery slot (no gap), as in every merged screen
    private static final int MERGED_BOLT_X = MergedSlots.BOLT_X,
        MERGED_BOLT_Y = MergedSlots.BOLT_Y, MERGED_ARROW_X = 100, MERGED_ARROW_Y = 56;

    @Override protected int boltX() { return MERGED_BOLT_X; }
    @Override protected int boltY() { return MERGED_BOLT_Y; }
    @Override protected int arrowX() { return MERGED_ARROW_X; }
    @Override protected int arrowY() { return MERGED_ARROW_Y; }
    @Override protected int iconButtonX(int index) {
        return switch (index) {
            case CannerElcMenu.BUTTON_CLEAR_INPUT -> TANK_IN_X + TANK_W + 4;
            case CannerElcMenu.BUTTON_CLEAR_OUTPUT -> TANK_OUT_X - ICON - 4;
            case CannerElcMenu.BUTTON_SWITCH_MODE -> 106;
            default -> 119;
        };
    }

    @Override protected int iconButtonY(int index) {
        return index == CannerElcMenu.BUTTON_CLEAR_INPUT || index == CannerElcMenu.BUTTON_CLEAR_OUTPUT
            ? TANK_Y + TANK_H - ICON - 3 : 19;
    }

    // ---- 0.1.11.455: a filling line. The carriage under the filler holds the can; the tanks' pipes carry what the mode moves.
    @Override protected Bay.Era era() { return Bay.Era.AUTOMATION; }

    @Override
    protected void machine(Rig r, Motion m) {
        ProcessRigs.cannery(r, m, mode(), Stuff.of(menu.getSlot(CannerElcMenu.MATERIAL_SLOT).getItem(), 0xFFC98F52), menu.inputFluidAmount.get() > 0, menu.outputFluidAmount.get() > 0);
    }

    @Override
    protected void overMachine(GuiGraphics g, int x, int y) {
        glass(g, x + TANK_IN_X, y + TANK_Y, menu.getInputFluid(), menu.inputFluidCapacity.get());
        glass(g, x + TANK_OUT_X, y + TANK_Y, menu.getOutputFluid(), menu.outputFluidCapacity.get());
    }

    /** The fluid's own texture up to its level, the glass over it. */
    private static void glass(GuiGraphics g, int x, int y, FluidStack fluid, int capacity) {
        int level = fluid.isEmpty() || capacity <= 0 ? 0 : Math.max(1, Math.round(TANK_H * Math.min(1F, fluid.getAmount() / (float) capacity)));
        if (level > 0) VanillaFrame.fluid(g, x, y + TANK_H - level, TANK_W, level, fluid);
        for (int k = 5; k < TANK_H; k += 6) g.fill(x + TANK_W - 3, y + k, x + TANK_W, y + k + 1, 0x90FFFFFF);
        g.fill(x + 1, y + 1, x + 2, y + TANK_H - 1, 0x50FFFFFF);
    }

    /** The tanks tell their fluid and amount. */
    @Override
    protected List<Component> partTooltip(int rx, int ry) {
        if (inside(rx, ry, TANK_IN_X - 2, TANK_Y - 2, TANK_W + 4, TANK_H + 4))
            return List.of(tankLine("tank_in", menu.getInputFluid(), menu.inputFluidAmount.get(), menu.inputFluidCapacity.get()));
        if (inside(rx, ry, TANK_OUT_X - 2, TANK_Y - 2, TANK_W + 4, TANK_H + 4))
            return List.of(tankLine("tank_out", menu.getOutputFluid(), menu.outputFluidAmount.get(), menu.outputFluidCapacity.get()));
        return null;
    }

    @Override
    protected Component headline() {
        return Component.translatable("gui.mio_icif.canner." + MODES[mode()]);
    }

    @Override
    protected int headlineColour() { return INK; }   // 0.1.11.141: the mode always leads; the state is beside it

    private static Component tankLine(String key, FluidStack fluid, int amount, int capacity) {
        Component name = fluid.isEmpty() ? Component.literal("") : fluid.getHoverName();
        return Component.translatable(K + key, Quantity.exact(amount), Quantity.exact(capacity), name);
    }

    @Override
    protected List<Component> readouts() {
        // 0.1.11.141: a tank's line only when it holds something or the mode works it (an empty idle tank says nothing)
        List<Component> lines = new ArrayList<>();
        int m = mode();
        if (!menu.getInputFluid().isEmpty() || m == 2 || m == 3)
            lines.add(tankLine("tank_in", menu.getInputFluid(), menu.inputFluidAmount.get(), menu.inputFluidCapacity.get()));
        if (!menu.getOutputFluid().isEmpty() || m == 1 || m == 3)
            lines.add(tankLine("tank_out", menu.getOutputFluid(), menu.outputFluidAmount.get(), menu.outputFluidCapacity.get()));
        return lines;
    }

    @Override
    protected int status() { return menu.status.get(); }

    @Override
    protected double energyFraction() { return menu.energyPermille.get() / 1000.0; }

    @Override
    protected void drawExtras(GuiGraphics g, int mouseX, int mouseY) {
        // 0.1.11.141: two icons in the figure window's corner (the names move to the tooltips)
        // 0.1.11.150: the canner's own modes (it showed the metal former's "rolling, cutting, extruding")
        Component[] modes = new Component[MODES.length + 1];
        for (int i = 0; i < MODES.length; i++) modes[i] = Component.translatable("gui.mio_icif.canner." + MODES[i]);
        modes[MODES.length] = Component.translatable("gui.mio_icif.canner." + MODES[mode()]);
        iconChoice(g, CannerElcMenu.BUTTON_SWITCH_MODE, ICON_CYCLE, CannerElcMenu.MODE, mouseX, mouseY,
            List.of(Component.translatable(K + "switch_mode"),
                Component.translatable("gui.mio_icif.canner.tip.switch_mode", (Object[]) modes).withStyle(ChatFormatting.GRAY)));
        iconButton(g, CannerElcMenu.BUTTON_SWAP_TANKS, ICON_SWAP, false, CannerElcMenu.BUTTON_SWAP_TANKS, mouseX, mouseY,
            List.of(Component.translatable(K + "swap"), Component.translatable("gui.mio_icif.canner.swap_fluids").withStyle(ChatFormatting.GRAY)));
        iconQuestion(g, CannerElcMenu.BUTTON_CLEAR_INPUT, ICON_CLEAR_TANK, CannerElcMenu.BUTTON_CLEAR_INPUT, mouseX, mouseY,
            List.of(Component.translatable("gui.mio_icif.canner.clear_input_tank")));
        iconQuestion(g, CannerElcMenu.BUTTON_CLEAR_OUTPUT, ICON_CLEAR_TANK, CannerElcMenu.BUTTON_CLEAR_OUTPUT, mouseX, mouseY,
            List.of(Component.translatable("gui.mio_icif.canner.clear_output_tank")));
    }

    // the material slot is used only for canning and mixing (0.1.11.142: hidden, frame and all, in both cell modes)
    private boolean materialUsed() { int m = mode(); return m == 0 || m == 3; }

    private boolean hiddenSlot(Slot slot) { return slot.index == CannerElcMenu.MATERIAL_SLOT && !materialUsed() && !slot.hasItem(); }

    @Override
    protected boolean slotShown(Slot slot) { return !hiddenSlot(slot); }

    @Override
    protected void renderSlot(GuiGraphics g, Slot slot) {
        if (hiddenSlot(slot)) return;
        super.renderSlot(g, slot);
    }

    @Override
    protected void renderSlotHighlight(GuiGraphics g, Slot slot, int mouseX, int mouseY, float partialTick) {
        if (hiddenSlot(slot)) return;
        super.renderSlotHighlight(g, slot, mouseX, mouseY, partialTick);
    }

    // ---- 0.1.11.142: what goes in each slot (the empty slots were all alike); the battery is the base class's ----

    @Override
    protected ItemStack slotGhost(Slot slot) {
        int m = mode();
        return switch (slot.index) {
            case CannerElcMenu.INPUT_SLOT -> itemOf(switch (m) {
                case 0 -> "mio_icif:normal/item_tin_empty_can";
                case 1 -> "mio_icif:cell/item_cell_water";
                default -> "mio_icif:cell/item_cell_empty";
            });
            case CannerElcMenu.MATERIAL_SLOT -> m == 0 ? itemOf("minecraft:bread") : ItemStack.EMPTY;
            // 0.1.11.175: the battery moved off the furnace block's place, where the base screen looks for it
            case CannerElcMenu.BATTERY_SLOT -> itemOf("mio_icif:normal/item_chargebat_lev0");
            default -> super.slotGhost(slot);
        };
    }

    @Override
    protected Component slotHint(Slot slot) {
        String k = "gui.mio_icif.canner.slot.";
        int m = mode();
        return switch (slot.index) {
            case CannerElcMenu.INPUT_SLOT -> Component.translatable(k + switch (m) {
                case 0 -> "can";
                case 1 -> "full_cell";
                case 2 -> "empty_cell";
                default -> "mix_container";
            });
            case CannerElcMenu.MATERIAL_SLOT -> materialUsed() ? Component.translatable(k + (m == 0 ? "food" : "additive")) : null;
            case CannerElcMenu.BATTERY_SLOT -> Component.translatable(K + "slot.battery");   // 0.1.11.175: see slotGhost
            default -> super.slotHint(slot);
        };
    }
}
