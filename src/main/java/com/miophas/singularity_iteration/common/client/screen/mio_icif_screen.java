package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;
import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import org.jetbrains.annotations.Nullable;
import java.util.function.BooleanSupplier;
import com.miophas.singularity_iteration.common.client.screen.control.Twice;
import com.miophas.singularity_iteration.common.client.screen.control.Steps;
import net.neoforged.neoforge.items.SlotItemHandler;
import com.miophas.singularity_iteration.common.client.screen.control.Fields;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.energy.MachineDiagnosis;
import com.miophas.singularity_iteration.common.client.diagnosis.PlanText;
import com.miophas.singularity_iteration.common.client.diagnosis.ProblemText;
import com.miophas.singularity_iteration.common.energy.OverclockPlan;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.menu.base.OverclockInfo;
import com.miophas.singularity_iteration.common.settings.SettingsPackets;
import com.miophas.singularity_iteration.common.client.settings.SettingsKeys;
import com.miophas.singularity_iteration.common.client.help.MachineHelp;
import org.lwjgl.glfw.GLFW;
import com.miophas.singularity_iteration.common.util.mio_icif_gui_global_variables;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import com.miophas.singularity_iteration.common.client.area.PlaceMarker;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import java.util.ArrayList;
import java.util.List;
import com.miophas.singularity_iteration.common.client.energy.PowerReasonText;
import com.miophas.singularity_iteration.common.client.machine.MachineRunState;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.network.MachineOverclockPacket;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 能量发电机的GUI基类
 */
@SuppressWarnings("null")
public abstract class mio_icif_screen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> implements Pointer.Host {

    /** Presses button {@code id} of the menu: the game sends it with its own packet, the menu's clickMenuButton does it. */
    protected void press(int id) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    /** 0.1.11.446: a number or a choice on the panel that the wheel turns; a choice also goes on with a click, back with a right click. */
    private record Dial(int x, int y, int w, int h, int setting, int unit, boolean choice, BooleanSupplier on) {}
    private final List<Dial> dials = new ArrayList<>();
    /** The question of this screen's keys whose work cannot be undone. */
    protected final Twice twice = new Twice();

    /** The wheel over this part of the panel changes the number {@code setting} by {@code unit} times {@link Steps#factor}; name it in {@link #init}. */
    protected void dial(int x, int y, int w, int h, int setting, int unit, BooleanSupplier on) { dials.add(new Dial(x, y, w, h, setting, unit, false, on)); }

    /** This part of the panel is a choice: left click and wheel down go on, right click and wheel up back. */
    protected void choice(int x, int y, int w, int h, int setting) { dials.add(new Dial(x, y, w, h, setting, 1, true, () -> true)); }

    /**
     * 0.1.11.446: every place where a click does something, for the arrow keys ({@link Pointer}). A screen that draws its own
     * controls adds them after calling this; the corner is then the window's.
     */
    @Override
    public void spots(Pointer.Spots out) {
        out.widgets(this).from(leftPos, topPos);
        for (Dial d : dials) if (d.on.getAsBoolean()) out.add(d.x, d.y, d.w, d.h);
        for (int i = 0; i < dockButtons.size(); i++) out.add(2 - DOCK_W, dockButtonY(i) - topPos, DOCK_BUTTON, DOCK_BUTTON);
        if (strip != null && wrongPlace() != null) out.add(strip[0] - leftPos, strip[1] - topPos, strip[2], strip[3]);
    }

    private @Nullable Dial dialAt(double mouseX, double mouseY) {
        double x = mouseX - leftPos, y = mouseY - topPos;
        for (Dial d : dials) if (x >= d.x && x < d.x + d.w && y >= d.y && y < d.y + d.h && d.on.getAsBoolean()) return d;
        return null;
    }

    /** 0.1.11.446: changes setting {@code setting} of the menu by {@code by} ({@code MachineMenu#stepped}). */
    protected void step(int setting, int by) {
        if (by != 0) press(MachineMenu.step(setting, by));
    }

    // 引用全局常量
    protected static final ResourceLocation ATLAS_TEXTURE = mio_icif_gui_global_variables.ATLAS_TEXTURE;
    protected static final int ATLAS_WIDTH = mio_icif_gui_global_variables.ATLAS_WIDTH;
    protected static final int ATLAS_HEIGHT = mio_icif_gui_global_variables.ATLAS_HEIGHT;

    protected static final int ENERGY_BAR_BG_WIDTH = mio_icif_gui_global_variables.ENERGY_BAR_BG_WIDTH;
    protected static final int ENERGY_BAR_BG_HEIGHT = mio_icif_gui_global_variables.ENERGY_BAR_BG_HEIGHT;
    protected static final int ENERGY_BAR_BG_TEXTURE_X = mio_icif_gui_global_variables.ENERGY_BAR_BG_TEXTURE_X;
    protected static final int ENERGY_BAR_BG_TEXTURE_Y = mio_icif_gui_global_variables.ENERGY_BAR_BG_TEXTURE_Y;

    protected static final int ENERGY_BAR_WIDTH = mio_icif_gui_global_variables.ENERGY_BAR_WIDTH;
    protected static final int ENERGY_BAR_HEIGHT = mio_icif_gui_global_variables.ENERGY_BAR_HEIGHT;
    protected static final int ENERGY_BAR_TEXTURE_X = mio_icif_gui_global_variables.ENERGY_BAR_TEXTURE_X;
    protected static final int ENERGY_BAR_TEXTURE_Y = mio_icif_gui_global_variables.ENERGY_BAR_TEXTURE_Y;

    protected static final int KINETIC_ENERGY_BAR_WIDTH = mio_icif_gui_global_variables.KINETIC_ENERGY_BAR_WIDTH;
    protected static final int KINETIC_ENERGY_BAR_HEIGHT = mio_icif_gui_global_variables.KINETIC_ENERGY_BAR_HEIGHT;
    protected static final int KINETIC_ENERGY_BAR_TEXTURE_X = mio_icif_gui_global_variables.KINETIC_ENERGY_BAR_TEXTURE_X;
    protected static final int KINETIC_ENERGY_BAR_TEXTURE_Y = mio_icif_gui_global_variables.KINETIC_ENERGY_BAR_TEXTURE_Y;

    protected static final int KINETIC_ENERGY_BAR2_WIDTH = mio_icif_gui_global_variables.KINETIC_ENERGY_BAR2_WIDTH;
    protected static final int KINETIC_ENERGY_BAR2_HEIGHT = mio_icif_gui_global_variables.KINETIC_ENERGY_BAR2_HEIGHT;
    protected static final int KINETIC_ENERGY_BAR2_TEXTURE_X = mio_icif_gui_global_variables.KINETIC_ENERGY_BAR2_TEXTURE_X;
    protected static final int KINETIC_ENERGY_BAR2_TEXTURE_Y = mio_icif_gui_global_variables.KINETIC_ENERGY_BAR2_TEXTURE_Y;

    protected static final int LIGHTNING_BG_WIDTH = mio_icif_gui_global_variables.LIGHTNING_BG_WIDTH;
    protected static final int LIGHTNING_BG_HEIGHT = mio_icif_gui_global_variables.LIGHTNING_BG_HEIGHT;
    protected static final int LIGHTNING_BG_TEXTURE_X = mio_icif_gui_global_variables.LIGHTNING_BG_TEXTURE_X;
    protected static final int LIGHTNING_BG_TEXTURE_Y = mio_icif_gui_global_variables.LIGHTNING_BG_TEXTURE_Y;

    protected static final int LIGHTNING_WIDTH = mio_icif_gui_global_variables.LIGHTNING_WIDTH;
    protected static final int LIGHTNING_HEIGHT = mio_icif_gui_global_variables.LIGHTNING_HEIGHT;
    protected static final int LIGHTNING_TEXTURE_X = mio_icif_gui_global_variables.LIGHTNING_TEXTURE_X;
    protected static final int LIGHTNING_TEXTURE_Y = mio_icif_gui_global_variables.LIGHTNING_TEXTURE_Y;

    protected static final int ARROW_WIDTH = mio_icif_gui_global_variables.ARROW_WIDTH;
    protected static final int ARROW_HEIGHT = mio_icif_gui_global_variables.ARROW_HEIGHT;
    protected static final int ARROW_U = mio_icif_gui_global_variables.ARROW_U;
    protected static final int ARROW_V = mio_icif_gui_global_variables.ARROW_V;

    // 金属成型机专属进度条
    // 背景纹理位置 xy=(208,304)
    // 进度纹理位置 xy=(160,304)

    protected static final int ENERGY_BAR2_WIDTH = mio_icif_gui_global_variables.ENERGY_BAR2_WIDTH;
    protected static final int ENERGY_BAR2_HEIGHT = mio_icif_gui_global_variables.ENERGY_BAR2_HEIGHT;
    protected static final int ENERGY_BAR2_U = mio_icif_gui_global_variables.ENERGY_BAR2_U;
    protected static final int ENERGY_BAR2_V = mio_icif_gui_global_variables.ENERGY_BAR2_V;

    protected static final int KINETIC_BAR_WIDTH = mio_icif_gui_global_variables.KINETIC_BAR_WIDTH;
    protected static final int KINETIC_BAR_HEIGHT = mio_icif_gui_global_variables.KINETIC_BAR_HEIGHT;
    protected static final int KINETIC_BAR_U = mio_icif_gui_global_variables.KINETIC_BAR_U;
    protected static final int KINETIC_BAR_V = mio_icif_gui_global_variables.KINETIC_BAR_V;

    protected static final int WORK_ICON_WIDTH = mio_icif_gui_global_variables.WORK_ICON_WIDTH;
    protected static final int WORK_ICON_HEIGHT = mio_icif_gui_global_variables.WORK_ICON_HEIGHT;
    protected static final int WORK_ACTIVE_U = mio_icif_gui_global_variables.WORK_ACTIVE_U;
    protected static final int WORK_ACTIVE_V = mio_icif_gui_global_variables.WORK_ACTIVE_V;
    protected static final int WORK_INACTIVE_U = mio_icif_gui_global_variables.WORK_INACTIVE_U;
    protected static final int WORK_INACTIVE_V = mio_icif_gui_global_variables.WORK_INACTIVE_V;

    protected static final int HEAT_BAR_WIDTH = mio_icif_gui_global_variables.HEAT_BAR_WIDTH;
    protected static final int HEAT_BAR_HEIGHT = mio_icif_gui_global_variables.HEAT_BAR_HEIGHT;
    protected static final int HEAT_BAR_U = mio_icif_gui_global_variables.HEAT_BAR_U;
    protected static final int HEAT_BAR_V = mio_icif_gui_global_variables.HEAT_BAR_V;

    protected static final int HEAT_OK_WIDTH = mio_icif_gui_global_variables.HEAT_OK_WIDTH;
    protected static final int HEAT_OK_HEIGHT = mio_icif_gui_global_variables.HEAT_OK_HEIGHT;
    protected static final int HEAT_OK_U = mio_icif_gui_global_variables.HEAT_OK_U;
    protected static final int HEAT_OK_V = mio_icif_gui_global_variables.HEAT_OK_V;

    protected static final int AIR_OK_WIDTH = mio_icif_gui_global_variables.AIR_OK_WIDTH;
    protected static final int AIR_OK_HEIGHT = mio_icif_gui_global_variables.AIR_OK_HEIGHT;
    protected static final int AIR_OK_U = mio_icif_gui_global_variables.AIR_OK_U;
    protected static final int AIR_OK_V = mio_icif_gui_global_variables.AIR_OK_V;

    protected static final int BLAST_PROGRESS_WIDTH = mio_icif_gui_global_variables.BLAST_PROGRESS_WIDTH;
    protected static final int BLAST_PROGRESS_HEIGHT = mio_icif_gui_global_variables.BLAST_PROGRESS_HEIGHT;
    protected static final int BLAST_PROGRESS_U = mio_icif_gui_global_variables.BLAST_PROGRESS_U;
    protected static final int BLAST_PROGRESS_V = mio_icif_gui_global_variables.BLAST_PROGRESS_V;

    protected static final int PROGRESS_BAR_BG_WIDTH = mio_icif_gui_global_variables.PROGRESS_BAR_BG_WIDTH;
    protected static final int PROGRESS_BAR_BG_HEIGHT = mio_icif_gui_global_variables.PROGRESS_BAR_BG_HEIGHT;
    protected static final int PROGRESS_BAR_BG_U = mio_icif_gui_global_variables.PROGRESS_BAR_BG_TEXTURE_X;
    protected static final int PROGRESS_BAR_BG_V = mio_icif_gui_global_variables.PROGRESS_BAR_BG_TEXTURE_Y;

    protected static final int HEAT_ENERGY_CENTRIFUGE_U = mio_icif_gui_global_variables.HEAT_ENERGY_CENTRIFUGE_U;
    protected static final int HEAT_ENERGY_CENTRIFUGE_V = mio_icif_gui_global_variables.HEAT_ENERGY_CENTRIFUGE_V;

    // 滑块纹理
    protected static final int SCROLLBAR_TEXTURE_X = mio_icif_gui_global_variables.SCROLLBAR_TEXTURE_X;
    protected static final int SCROLLBAR_TEXTURE_Y = mio_icif_gui_global_variables.SCROLLBAR_TEXTURE_Y;
    protected static final int SCROLLBAR_TEXTURE_WIDTH = mio_icif_gui_global_variables.SCROLLBAR_TEXTURE_U;
    protected static final int SCROLLBAR_TEXTURE_HEIGHT = mio_icif_gui_global_variables.SCROLLBAR_TEXTURE_V;
    
    // 红石模式按钮纹理
    protected static final int REDSTONE_BUTTON_TEXTURE_X = mio_icif_gui_global_variables.REDSTONE_BUTTON_TEXTURE_X;
    protected static final int REDSTONE_BUTTON_TEXTURE_Y = mio_icif_gui_global_variables.REDSTONE_BUTTON_TEXTURE_Y;
    protected static final int REDSTONE_BUTTON_TEXTURE_WIDTH = mio_icif_gui_global_variables.REDSTONE_BUTTON_TEXTURE_U;
    protected static final int REDSTONE_BUTTON_TEXTURE_HEIGHT = mio_icif_gui_global_variables.REDSTONE_BUTTON_TEXTURE_V;
    
    protected static final int REDSTONE_BUTTON_CLICKED_TEXTURE_X = mio_icif_gui_global_variables.REDSTONE_BUTTON_CLICKED_TEXTURE_X;
    protected static final int REDSTONE_BUTTON_CLICKED_TEXTURE_Y = mio_icif_gui_global_variables.REDSTONE_BUTTON_CLICKED_TEXTURE_Y;
    protected static final int REDSTONE_BUTTON_CLICKED_TEXTURE_WIDTH = mio_icif_gui_global_variables.REDSTONE_BUTTON_CLICKED_TEXTURE_U;
    protected static final int REDSTONE_BUTTON_CLICKED_TEXTURE_HEIGHT = mio_icif_gui_global_variables.REDSTONE_BUTTON_CLICKED_TEXTURE_V;

    public mio_icif_screen(T menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void init() {
        dockButtons.clear();
        dials.clear();
        super.init();
        this.titleLabelX = (this.imageWidth - this.font.width(this.title)) / 2;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = this.imageHeight - 94;
        offerHelp();
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        drawTitle(guiGraphics);
    }

    /** Left edge (GUI-relative) and scale of the title so it never overflows the panel. */
    private float[] titleLayout() {
        int margin = hasUpgradeHint() ? 18 : 6;
        // slots sharing the title row on the right (e.g. an upgrade column starting at y=8) end the title early
        int right = this.imageWidth - 6;
        for (var slot : this.menu.slots) {
            if (slot.x > this.imageWidth / 2 && slot.y <= this.titleLabelY + 8 && slot.y + 17 >= this.titleLabelY) right = Math.min(right, slot.x - 3);
        }
        int avail = right - margin - 10;                           // leave room for the status lamp
        int w = this.font.width(this.title);
        if (this.titleLabelX >= margin + 9 && this.titleLabelX + w <= right) {
            return new float[]{this.titleLabelX, 1F};
        }
        float scale = w > avail ? Math.max(0.5F, (float) avail / w) : 1F;
        return new float[]{Math.max(margin + 10, (margin + right - w * scale) / 2F + 5F), scale};
    }

    private boolean hasUpgradeHint() {
        return this.menu instanceof MachineMenu<?> machine
                && machine.hasUpgradeHint() && showUpgradeHint() && !calmChrome();
    }

    /**
     * 0.1.11.144: the calm chrome of the premium-feel layout (docs/gui_processing_machines.md): the title on the left as in
     * the vanilla containers, no status lamp and no upgrade hint (the empty upgrade slots' tooltip says the same).
     */
    protected boolean calmChrome() { return false; }

    /** 0.1.11.401: where the calm title begins (a screen with a slot in the upper left corner moves it). */
    protected int calmTitleX() { return 8; }

    /** Draws the GUI title in the theme text colour, scaled down if it would overflow. */
    protected void drawTitle(GuiGraphics guiGraphics) {
        if (calmChrome()) {
            int left = calmTitleX(), right = this.imageWidth - 8;
            for (Slot slot : this.menu.slots)   // 0.1.11.401: the title ends before a slot of its row
                if (slot.x > left && slot.x < right && slot.y <= this.titleLabelY + 8 && slot.y + 17 >= this.titleLabelY) right = slot.x - 4;
            drawFitted(guiGraphics, this.font, this.title, left, this.titleLabelY, right - left, VanillaFrame.TITLE, false);
            return;
        }
        float[] l = titleLayout();
        if (l[1] >= 1F) {
            guiGraphics.drawString(this.font, this.title, (int) l[0], this.titleLabelY, titleColor(), false);
            return;
        }
        SmallText.draw(guiGraphics, this.font, this.title.getVisualOrderText(), l[0], this.titleLabelY + (8 - 8 * l[1]) / 2F, l[1], titleColor(), false);
    }

    /**
     * Draws {@code text} inside a box {@code maxWidth} wide: scaled down to at most 70 % when it is
     * too long, then cut with an ellipsis. Returns the drawn width. Every label sitting next to a
     * slot, bar or panel edge goes through here so a longer translation cannot spill over it.
     */
    public static int drawFitted(GuiGraphics g, Font font, Component text, int x, int y, int maxWidth, int color, boolean shadow) {
        return drawFitted(g, font, text.getVisualOrderText(), text, x, y, maxWidth, color, shadow);
    }

    private static int drawFitted(GuiGraphics g, Font font, FormattedCharSequence seq,
                                  Component text, int x, int y, int maxWidth, int color, boolean shadow) {
        int w = font.width(seq);
        if (maxWidth <= 0 || w <= maxWidth) {
            g.drawString(font, seq, x, y, color, shadow);
            return w;
        }
        float scale = Math.max(0.7F, (float) maxWidth / w);
        FormattedCharSequence shown = seq;
        if (w * scale > maxWidth) {
            CutText.note(g, x, y, maxWidth, 8, text);
            int room = (int) (maxWidth / scale) - font.width("…");
            shown = Language.getInstance().getVisualOrder(
                FormattedText.composite(font.substrByWidth(text, Math.max(0, room)), Component.literal("…")));
        }
        SmallText.draw(g, font, shown, x, y + (8 - 8 * scale) / 2F, scale, color, shadow);
        return Math.min(maxWidth, (int) Math.ceil(font.width(shown) * scale));
    }

    /** Right-aligned variant: the text ends at {@code right}. */
    public static void drawFittedRight(GuiGraphics g, Font font, Component text, int right, int y, int maxWidth, int color, boolean shadow) {
        int w = font.width(text);
        int drawn = w <= maxWidth ? w : Math.min(maxWidth, (int) Math.ceil(w * Math.max(0.7F, (float) maxWidth / w)));
        drawFitted(g, font, text, right - drawn, y, maxWidth, color, shadow);
    }

    /** Title ink. */
    protected int titleColor() {
        return SiGuiTheme.INK;
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        problems = ProblemText.entries(diagnosis());
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick);   // blur + renderBg
        renderSlotSilhouettes(guiGraphics);
        renderProblemSlots(guiGraphics);
        renderStatusLamp(guiGraphics);
        renderDock(guiGraphics, mouseX, mouseY);
    }

    /**
     * 0.1.11.151: what goes into each empty machine slot, drawn as its silhouette (as vanilla's armour slots show armour) over the
     * slot's frame, before the items. The item comes from {@link #slotGhost}; a slot {@link #slotShown} hides gets none, nor do
     * the player's slots and the dock's.
     */
    protected void renderSlotSilhouettes(GuiGraphics g) {
        for (Slot slot : this.menu.slots) {
            if (slot.container instanceof Inventory || !slot.isActive() || slot.hasItem()) continue;
            if (slot.x < 0 || slot.y < 0 || slot.x > this.imageWidth || slot.y > this.imageHeight || !slotShown(slot)) continue;
            VanillaFrame.ghost(g, slotGhost(slot), this.leftPos + slot.x, this.topPos + slot.y);
        }
    }

    /**
     * 0.1.11.151 (from the 0.1.11.142 process screens): the item an empty machine slot takes, or empty. By default the item of
     * its type in the machine's slot layout (battery, cell, rotor, turbine, coil...: {@link SlotSilhouettes#forType}); a screen
     * names the others (vents, cans, blades...).
     */
    protected ItemStack slotGhost(Slot slot) {
        return this.menu instanceof MachineMenu<?> machine
            ? SlotSilhouettes.forType(machine.machineSlotType(slot)) : ItemStack.EMPTY;
    }

    /** 0.1.11.142 (0.1.11.151 here): whether a machine slot is drawn (a slot the current mode does not use can hide). */
    protected boolean slotShown(Slot slot) { return true; }

    // ================================================================ left utility dock
    /*
     * Machine-specific controls (upgrade slots, work-area toggle, XP collector, ...) sit in a
     * slim dock outside the panel's LEFT edge. Inventory-sorting mods (Inventory Profiles Next,
     * Mouse Tweaks, ...) put their buttons around the panel's upper-right corner, which is
     * therefore kept completely clear.
     */
    public interface DockIcon { void draw(GuiGraphics g, int x, int y, boolean hovered); }

    public record DockButton(DockIcon icon, Supplier<List<Component>> tooltip, Runnable onClick) { }

    private final List<DockButton> dockButtons = new ArrayList<>();
    public static final int DOCK_W = 24, DOCK_BUTTON = 18;

    /** Adds a utility button to the dock (call from init(), or from a ScreenEvent.Init.Post listener). */
    public void addDockButton(DockButton button) { dockButtons.add(button); }

    // ---- 0.1.11.446: the way to the handbook and to the recipes, the same in every window
    private MachineHelp help = MachineHelp.NONE;

    /** The first button of the dock is "?", when there is a page or a recipe and room beside the window. */
    private void offerHelp() {
        if (help.any() && leftPos > DOCK_W + 1) dockButtons.addFirst(helpButton);
    }

    private final DockButton helpButton = new DockButton((g, x, y, hovered) ->
        g.drawString(font, "?", x + 6, y + 4, hovered ? SiGuiTheme.ACCENT : SiGuiTheme.INK, false), () -> help.tooltip(), () -> {
            playClick();
            if (!help.openPage()) help.openRecipes();
        });

    /** Where the machine's progress arrow is (x, y, w, h in the window): a click there shows the recipes. Null: no arrow. */
    protected int @Nullable [] recipeArea() { return null; }

    /** {@code lines} of the arrow's hover text, with the click it offers. */
    protected final List<Component> withRecipes(List<Component> lines) {
        if (!help.recipes()) return lines;
        List<Component> all = new ArrayList<>(lines);
        all.add(MachineHelp.recipeLine(false));
        return all;
    }

    private boolean recipesAt(double mouseX, double mouseY) {
        int[] a = help.recipes() ? recipeArea() : null;
        return a != null && mouseX >= leftPos + a[0] && mouseX < leftPos + a[0] + a[2] && mouseY >= topPos + a[1] && mouseY < topPos + a[1] + a[3];
    }

    /** The parts of this screen outside the window (x, y, w, h): the dock and the strip. A recipe viewer keeps its lists off them. */
    public List<int[]> outerAreas() {
        List<int[]> areas = new ArrayList<>();
        int[] dock = dockBounds();
        if (dock[2] > 0) areas.add(new int[]{dock[0], dock[1], dock[2] + 2, dock[3]});
        if (strip != null) areas.add(strip);
        return areas;
    }

    private int @Nullable [] strip;

    private int dockSlots() {
        return this.menu instanceof MachineMenu<?> m ? m.dockedUpgradeSlots() : 0;
    }

    public boolean hasDock() { return dockSlots() > 0 || !dockButtons.isEmpty() || overclock() != null; }

    /** Dock bounds in screen coordinates: x, y, w, h (w = 0 when there is no dock). */
    public int[] dockBounds() {
        if (!hasDock()) return new int[]{leftPos, topPos, 0, 0};
        int slots = dockSlots();
        int h = 4 + slots * 18 + (slots > 0 && !dockButtons.isEmpty() ? 4 : 0) + dockButtons.size() * (DOCK_BUTTON + 2) + 2;
        if (overclock() != null) h = ocTop() - topPos - 3 + OC_H + 2;
        return new int[]{leftPos - DOCK_W - 1, topPos + 3, DOCK_W, h};
    }

    // ================================================================ 0.1.10.6: overclock slider
    /*
     * With at least one overclocker in the upgrade slots, the dock ends with a vertical slider:
     * how many of the installed overclockers work. Click or drag on the bar, or scroll over it.
     * The tooltip shows the throttle, the speed (progress per tick, ticks per operation) and the
     * energy use; while the new value is on its way to the server it shows estimates ("~").
     */
    private static final int OC_H = 66, OC_TRACK_Y = 10, OC_TRACK_H = 44;
    private boolean ocDragging;
    private int ocPending = -1;
    private long ocPendingAt;

    @org.jetbrains.annotations.Nullable
    private OverclockInfo overclock() {
        return this.menu instanceof MachineMenu<?> m ? m.overclockInfo() : null;
    }

    /** Top of the overclock section of the dock (screen coordinates). */
    private int ocTop() {
        int slots = dockSlots();
        if (!dockButtons.isEmpty()) return dockButtonY(dockButtons.size()) + 2;
        return topPos + 7 + slots * 18 + (slots > 0 ? 4 : 0);
    }

    private boolean overOcTrack(double mx, double my) {
        int bx = leftPos - DOCK_W + 2, y = ocTop();
        return mx >= bx && mx < bx + DOCK_BUTTON && my >= y + OC_TRACK_Y - 2 && my < y + OC_TRACK_Y + OC_TRACK_H + 2;
    }

    private boolean overOcSection(double mx, double my) {
        int bx = leftPos - DOCK_W + 2, y = ocTop();
        return mx >= bx && mx < bx + DOCK_BUTTON && my >= y && my < y + OC_H;
    }

    /** Overclockers shown: the value sent last until the server confirms it, else the active ones. */
    private int ocShown(OverclockInfo info) {
        if (ocPending >= 0) {
            boolean confirmed = info.active() == ocPending;
            boolean stale = this.minecraft != null && this.minecraft.level != null && this.minecraft.level.getGameTime() - ocPendingAt > 40;
            if (confirmed || stale) ocPending = -1;
        }
        return ocPending >= 0 ? Math.min(ocPending, info.installed()) : info.active();
    }

    private void ocSet(int active, boolean send) {
        var info = overclock();
        if (info == null) return;
        int k = Math.max(0, Math.min(info.installed(), active));
        if (k == ocShown(info) && !send) return;
        if (k != ocShown(info)) UiSound.step();
        ocPending = k;
        ocPendingAt = this.minecraft != null && this.minecraft.level != null ? this.minecraft.level.getGameTime() : 0;
        if (send) {
            int percent = (int) Math.round(k * 100.0 / info.installed());
            PacketDistributor.sendToServer(
                new MachineOverclockPacket(this.menu.containerId, percent));
        }
    }

    private int ocFromMouse(double my) {
        var info = overclock();
        if (info == null) return 0;
        int ty = ocTop() + OC_TRACK_Y;
        double f = 1.0 - (my - ty) / OC_TRACK_H;
        return (int) Math.round(Math.max(0, Math.min(1, f)) * info.installed());
    }

    private void renderOverclock(GuiGraphics g, int mouseX, int mouseY) {
        var info = overclock();
        if (info == null) return;
        int bx = leftPos - DOCK_W + 2, y = ocTop();
        int k = ocShown(info);
        float f = info.installed() == 0 ? 0F : (float) k / info.installed();
        if (!dockButtons.isEmpty() || dockSlots() > 0) SiGuiTheme.groove(g, bx + 2, y - 2, DOCK_BUTTON - 4);
        String label = "OC";
        DspUi.small(g, this.font, label, bx + (DOCK_BUTTON - DspUi.smallWidth(this.font, label)) / 2, y + 2, 0xFF2A4A63);
        int tx = bx + 6, tw = 6, ty = y + OC_TRACK_Y, th = OC_TRACK_H;
        boolean hov = overOcTrack(mouseX, mouseY) || ocDragging;
        g.fill(tx - 1, ty - 1, tx + tw + 1, ty + th + 1, hov ? SiGuiTheme.ACCENT : SiGuiTheme.OUTLINE);
        g.fill(tx, ty, tx + tw, ty + th, 0xFF20262C);
        int fill = Math.round(th * f);
        if (fill > 0) {
            // cool cyan at low throttle, warm orange near full power
            int top = f > 0.66F ? DspUi.ORANGE : f > 0.33F ? 0xFF8FE3A0 : DspUi.CYAN;
            g.fillGradient(tx, ty + th - fill, tx + tw, ty + th, top, 0xFF2F8FB8);
        }
        int ky = ty + th - fill;
        g.fill(tx - 2, ky - 1, tx + tw + 2, ky + 1, 0xFFF4F7FA);
        g.renderOutline(tx - 2, ky - 2, tw + 4, 4, SiGuiTheme.INK);
        String n = k + "/" + info.installed();
        DspUi.small(g, this.font, n, bx + (DOCK_BUTTON - DspUi.smallWidth(this.font, n)) / 2, ty + th + 4, SiGuiTheme.INK);
    }

    /**
     * 0.1.11.261: what the tooltip of the overclock slider says about speed and EU with {@code shown} overclockers, when the
     * machine has rules of its own; null for the usual ones.
     */
    protected @org.jetbrains.annotations.Nullable List<Component> overclockLines(int shown, int active, int energyPerTick) { return null; }

    private void renderOverclockTooltip(GuiGraphics g, int mouseX, int mouseY) {
        var info = overclock();
        if (info == null || !(overOcSection(mouseX, mouseY) || ocDragging)) return;
        int k = ocShown(info);
        boolean estimate = k != info.active();
        int percent = (int) Math.round(k * 100.0 / info.installed());
        int perTick = info.progressPerTick(), ticks = info.ticksPerOperation(), eu = info.energyPerTick();
        double energyFactor = Math.pow(MachineUpgradeStats.OVERCLOCKER_ENERGY_MULTIPLIER, k);
        if (estimate) {
            // same rules as the machine: progress per tick = ceil(1 / 0.7^k), EU x 1.5^k
            int maxProgress = Math.max(1, ticks * Math.max(1, perTick));
            perTick = Math.max(1, (int) Math.ceil(1.0 / Math.pow(0.7, k)));
            ticks = Math.max(1, (maxProgress + perTick - 1) / perTick);
            eu = (int) Math.min(Integer.MAX_VALUE, Math.max(1, Math.round(eu * Math.pow(MachineUpgradeStats.OVERCLOCKER_ENERGY_MULTIPLIER, k - info.active()))));
        }
        String approx = estimate ? "~" : "";
        List<Component> lines = new ArrayList<>();
        List<Component> own = overclockLines(k, info.active(), info.energyPerTick());
        lines.add(Component.translatable("gui.mio_icif.overclock.title", percent, k, info.installed()).withStyle(ChatFormatting.AQUA));
        if (own != null) lines.addAll(own);
        else if (info.baseMilliTicks() > 0 && info.baseEnergyPerTick() > 0) lines.addAll(overclockPlan(info, k));   // 0.1.11.287
        else {
            lines.add(Component.translatable("gui.mio_icif.overclock.speed", approx + perTick, approx + ticks));
            lines.add(Component.translatable("gui.mio_icif.overclock.energy", approx + String.format(Locale.ROOT, "%.1f", energyFactor), approx + eu));
        }
        lines.add(Component.translatable("gui.mio_icif.overclock.hint").withStyle(ChatFormatting.GRAY));
        g.renderComponentTooltip(this.font, lines, mouseX, mouseY);
    }

    /** 0.1.11.287 / 455: now against {@code k} overclockers, and whether the voltage and the grid allow it ({@link PlanText}). */
    private List<Component> overclockPlan(OverclockInfo info, int k) {
        double ticks = info.baseMilliTicks() / 1000.0, power = info.baseEnergyPerTick();
        var answer = diagnosis();
        return PlanText.lines(OverclockPlan.of(ticks, power, info.active()), OverclockPlan.of(ticks, power, k), info.baseTier(), info.transformers(),
            answer == null ? null : answer.power());
    }

    /**
     * 0.1.11.455: what overclockers that are not in yet would change: over them in the inventory, and with them in the hand over
     * an upgrade slot. {@code stack} counts as far as the slots have room, as a Shift-click would put them in.
     */
    private List<Component> upgradePlan(ItemStack stack) {
        if (stack.isEmpty() || !(this.menu instanceof MachineMenu<?> machine)) return List.of();
        if (!"overclocker".equals(MioIcifAPI.instance().getItemAPI().getUpgradeType(stack))) return List.of();
        int room = 0;
        for (var slot : machine.slots) {
            if (!machine.isUpgradeSlot(slot.index) || !slot.mayPlace(stack)) continue;
            var in = slot.getItem();
            if (in.isEmpty() || ItemStack.isSameItemSameComponents(in, stack)) room += Math.max(0, slot.getMaxStackSize(stack) - in.getCount());
        }
        var answer = diagnosis();
        int more = Math.min(room, stack.getCount());
        if (more <= 0 || answer == null || answer.basis() == null || overclockLines(1, 0, 1) != null) return List.of();
        var basis = answer.basis();
        var lines = new ArrayList<Component>();
        lines.add(Component.translatable("gui.mio_icif.plan.more", more).withStyle(ChatFormatting.AQUA));
        lines.addAll(PlanText.lines(basis.plan(0), basis.plan(more), basis.tier(), basis.transformers(), answer.power()));
        return lines;
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        var lines = super.getTooltipFromContainerItem(stack);
        if (this.hoveredSlot == null || this.menu instanceof MachineMenu<?> machine && machine.isUpgradeSlot(this.hoveredSlot.index)) return lines;
        var plan = upgradePlan(stack);
        if (plan.isEmpty()) return lines;
        var all = new ArrayList<>(lines);
        all.addAll(plan);
        return all;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (ocDragging) {
            ocSet(ocFromMouse(mouseY), false);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (ocDragging) {
            ocDragging = false;
            ocSet(ocFromMouse(mouseY), true);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        var info = overclock();
        if (info != null && scrollY != 0 && overOcSection(mouseX, mouseY)) {
            ocSet(ocShown(info) + (scrollY > 0 ? 1 : -1), true);
            return true;
        }
        if (Fields.scrolled(this, mouseX, mouseY, scrollX, scrollY)) return true;
        Dial dial = scrollY == 0 || !menu.getCarried().isEmpty() ? null : dialAt(mouseX, mouseY);
        if (dial == null) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        UiSound.step();
        step(dial.setting, dial.choice ? -Steps.wheel(scrollY) : Steps.wheel(scrollY) * dial.unit * Steps.factor());
        return true;
    }

    private int dockButtonY(int i) {
        int slots = dockSlots();
        return topPos + 7 + slots * 18 + (slots > 0 ? 4 : 0) + i * (DOCK_BUTTON + 2);
    }

    private int dockButtonAt(double mx, double my) {
        int bx = leftPos - DOCK_W + 2;
        for (int i = 0; i < dockButtons.size(); i++) {
            int by = dockButtonY(i);
            if (mx >= bx && mx < bx + DOCK_BUTTON && my >= by && my < by + DOCK_BUTTON) return i;
        }
        return -1;
    }

    private void renderDock(GuiGraphics g, int mouseX, int mouseY) {
        if (!hasDock()) return;
        int[] b = dockBounds();
        int x = b[0], y = b[1], w = b[2], h = b[3];
        // slim tab hugging the panel (0.1.11.183: the vanilla panel's outline, white upper-left and dark lower bevel)
        g.fill(x, y, x + w + 2, y + h, VanillaFrame.OUTLINE);
        g.fill(x + 1, y + 1, x + w + 1, y + h - 1, VanillaFrame.PANEL);
        g.fill(x + 1, y + 1, x + w + 1, y + 3, VanillaFrame.LIGHT);
        g.fill(x + 1, y + 1, x + 3, y + h - 3, VanillaFrame.LIGHT);
        g.fill(x + 3, y + h - 3, x + w + 1, y + h - 1, VanillaFrame.SHADOW);
        int slots = dockSlots();
        for (int i = 0; i < slots; i++) {
            SiGuiTheme.slot(g, leftPos + MachineMenu.DOCK_SLOT_X - 1,
                topPos + MachineMenu.DOCK_SLOT_Y - 1 + i * 18);
        }
        if (slots > 0 && !dockButtons.isEmpty()) SiGuiTheme.groove(g, x + 4, topPos + 7 + slots * 18 + 1, w - 6);
        int hovered = dockButtonAt(mouseX, mouseY);
        int bx = leftPos - DOCK_W + 2;
        for (int i = 0; i < dockButtons.size(); i++) {
            int by = dockButtonY(i);
            boolean hov = i == hovered;
            SiButton.face(g, bx, by, DOCK_BUTTON, DOCK_BUTTON, false, hov, true);
            dockButtons.get(i).icon().draw(g, bx + 1, by + 1, hov);
        }
        renderOverclock(g, mouseX, mouseY);
    }

    private void renderDockTooltip(GuiGraphics g, int mouseX, int mouseY) {
        int i = dockButtonAt(mouseX, mouseY);
        if (i >= 0) g.renderComponentTooltip(this.font, dockButtons.get(i).tooltip().get(), mouseX, mouseY);
    }

    /** What is typed in a field counts when the screen closes. */
    @Override
    public void onClose() {
        Fields.leave(this);
        super.onClose();
    }

    /** 0.1.11.446: the fields come first; their rules are the same in every screen ({@link Fields}). */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return Fields.key(this, key, scan, modifiers) || key == GLFW.GLFW_KEY_F1 && help.openPage() || diagnosed() instanceof StatefulBlockEntity && powerTargetOverride() == null && SettingsKeys.pressed(key)
            || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        return Fields.typed(this, c, modifiers) || super.charTyped(c, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (Fields.clicked(this, mouseX, mouseY, button)) return true;
        int i = dockButtonAt(mouseX, mouseY);
        if (i >= 0 && button == 0) {
            dockButtons.get(i).onClick().run();
            return true;
        }
        BlockPos wrong = button == 0 && stripHover ? wrongPlace() : null;
        if (wrong != null) {
            playClick();
            onClose();
            PlaceMarker.show(wrong);
            if (minecraft.player != null) minecraft.player.displayClientMessage(Component.translatable("gui.mio_icif.why.marked",
                wrong.getX(), wrong.getY(), wrong.getZ()), true);
            return true;
        }
        if ((i >= 0 && button == 1 && dockButtons.get(i) == helpButton || button == 0 && recipesAt(mouseX, mouseY)) && help.openRecipes()) return true;
        if (button == 0 && overclock() != null && overOcTrack(mouseX, mouseY)) {
            ocDragging = true;
            ocSet(ocFromMouse(mouseY), false);
            return true;
        }
        Dial dial = Steps.choice(button) == 0 ? null : dialAt(mouseX, mouseY);
        if (dial != null && dial.choice) {
            step(dial.setting, Steps.choice(button));
            UiSound.play(mio_icif_sounds.UI_SELECT);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        int[] b = dockBounds();
        if (b[2] > 0 && mouseX >= b[0] && mouseX < b[0] + b[2] + 2 && mouseY >= b[1] && mouseY < b[1] + b[3]) return false;
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, mouseButton);
    }

    /** The click of a key that a screen draws itself. */
    protected void playClick() {
        if (this.minecraft == null) return;
        UiSound.play(mio_icif_sounds.UI_CLICK);
    }

    /**
     * Theme chrome shared by every machine GUI: a small round status lamp left of the
     * title (green = running, amber = no energy, grey = idle). Drawn after the
     * background and before slots/labels, so subclass layouts are untouched.
     */
    private void renderStatusLamp(GuiGraphics guiGraphics) {
        int color = calmChrome() ? 0 : statusLampColor();
        if (color == 0) return;
        float[] l = titleLayout();
        int lx = leftPos + (int) l[0] - 8;
        int ly = topPos + titleLabelY + 1;
        if ((int) l[0] - 8 < (hasUpgradeHint() ? 17 : 4)) return;   // keep clear of the upgrade hint at (5,5)
        SiGuiTheme.led(guiGraphics, lx, ly, color);
    }

    // ------------------------------------------------------------------ 0.1.11.446: why it stands (0.1.11.277: why no power)

    private BlockEntity diagnosed;
    private boolean diagnosedResolved;
    private int diagnosedTries;
    private List<ProblemText.Entry> problems = List.of();

    /** The machine of this screen, when it can explain itself (else null). */
    @org.jetbrains.annotations.Nullable
    private BlockEntity diagnosed() {
        // the client menu learns its machine from the synced binding a few frames after opening: look until it is there
        if (diagnosedResolved || diagnosedTries > 400) return diagnosed;
        diagnosedTries++;
        Object be = powerTargetOverride();
        if (be == null && this.menu instanceof MachineMenu<?> base) be = base.boundBlockEntity();
        if (be instanceof BlockEntity blockEntity) {
            diagnosedResolved = true;
            if (blockEntity instanceof StatefulBlockEntity || PowerDiagnosis.applies(blockEntity)) diagnosed = blockEntity;
            if (powerTargetOverride() == null) {
                help = MachineHelp.of(new ItemStack(blockEntity.getBlockState().getBlock()));
                offerHelp();
            }
        }
        return diagnosed;
    }

    /** A screen that shows another block's supply (the EU meter) names it here. */
    @org.jetbrains.annotations.Nullable
    protected Object powerTargetOverride() { return null; }

    /** The EU meter reads the supply of another block: the strip gives this reading, also when the supply is fine. */
    protected boolean alwaysShowPower() { return false; }

    /** Whether the strip says what a healthy machine waits for (no material yet); a screen with its own status line does not need it. */
    protected boolean tellsWaits() { return true; }

    /**
     * 0.1.11.314: {x, y, width} (relative to the window) of a place in the screen's title row for the answer, instead
     * of the strip above the window; null keeps the strip.
     */
    @org.jetbrains.annotations.Nullable
    protected int[] powerInTitle() { return null; }

    /** The server's answer why this screen's machine does what it does (null: it cannot say, or no answer yet). */
    @org.jetbrains.annotations.Nullable
    protected MachineDiagnosis.Answer diagnosis() {
        if (staged != null) return staged;
        var be = diagnosed();
        return be == null ? null : ProblemText.poll(be.getBlockPos());
    }

    /** 0.1.11.455: the answer that a picture of this window is made with, without a server (the GUI lab). */
    private MachineDiagnosis.@Nullable Answer staged;

    /** The server's answer why this screen's machine has the power it has (null: no such machine, or no answer yet). */
    @org.jetbrains.annotations.Nullable
    protected PowerDiagnosis.Result powerReason() {
        var answer = diagnosis();
        return answer == null ? null : answer.power();
    }

    /** 0.1.11.455: what the machine of this window does now, in the server's figures (null: it cannot say, or no answer yet). */
    protected final @Nullable RunReport runReport() {
        var answer = diagnosis();
        return answer == null ? null : answer.run();
    }

    /** Why it runs below its rating: the server's first reason, or null when nothing holds it back. */
    protected final @Nullable Component runLimit(RunReport run) {
        if (run.kind() == RunReport.Kind.STORES || (run.kind() == RunReport.Kind.USES ? !run.limited() : RunPanel.share(run) >= RunReport.FULL)) return null;
        // a machine that its supply holds back: that reason, whatever else it reports
        if (run.limited()) for (ProblemText.Entry entry : problems) if (entry.supply()) return entry.title();
        return problems.isEmpty() ? null : problems.getFirst().title();
    }

    /** The power lines for an energy tooltip (empty when there is no answer): 0.1.11.455: what the machine does with its power, then the grid. */
    protected List<Component> powerLines() {
        var out = new ArrayList<Component>();
        RunReport run = runReport();
        if (run != null) out.addAll(RunPanel.details(run, runLimit(run)));
        var r = powerReason();
        if (r != null) out.addAll(PowerReasonText.lines(r));
        return out;
    }

    /** {@code lines} followed by the power lines. */
    protected List<Component> withPowerLines(List<Component> lines) {
        var power = powerLines();
        if (power.isEmpty()) return lines;
        var out = new ArrayList<Component>(lines);
        out.addAll(power);
        return out;
    }

    /**
     * 0.1.11.446: the first line of a readout, the output and the state beside it. The screen works its state out from a few
     * synced figures; when the server knows a reason why the machine stands still, that reason takes the place of the guess.
     */
    protected final void headline(Component output, Component state, int color) {
        for (ProblemText.Entry entry : problems) {
            boolean stopped = entry.severity() == MachineProblem.Severity.OFF || entry.severity() == MachineProblem.Severity.FAULT;
            if (!stopped && (entry.severity() != MachineProblem.Severity.WAIT || (color & 0xFFFFFF) != (SiGuiTheme.DIM & 0xFFFFFF))) continue;
            ReadoutPanel.headline(output, entry.title(), entry.ink());
            return;
        }
        ReadoutPanel.headline(output, state, color);
    }

    /** What the server says keeps the machine from working; null when it says nothing. */
    protected final @Nullable ProblemText.Entry halted() {
        for (ProblemText.Entry entry : problems) if (entry.severity() != MachineProblem.Severity.NOTE) return entry;
        return null;
    }

    /** Whether the strip shows {@code entry} by itself (the others are in its tooltip). */
    private boolean told(ProblemText.Entry entry) {
        return entry.supply() || switch (entry.severity()) {
            case OFF, FAULT -> true;
            case WAIT, NOTE -> tellsWaits();
        };
    }

    /** A frame round each slot that keeps the machine from working. Before the items. */
    private void renderProblemSlots(GuiGraphics g) {
        for (ProblemText.Entry entry : problems) {
            if (entry.slot() < 0 || entry.severity() != MachineProblem.Severity.FAULT) continue;
            for (Slot slot : this.menu.slots) {
                if (!(slot instanceof SlotItemHandler own) || own.getSlotIndex() != entry.slot() || !slot.isActive()) continue;
                g.renderOutline(leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18, entry.color());
                break;
            }
        }
    }

    /**
     * What keeps the machine from working, in one line: a strip above the window, below it when there is no room, or in the
     * title row of a window that fills the screen. Returns whether the mouse is over it (or over the status lamp), for the
     * tooltip with all of it.
     */
    private boolean renderProblemStrip(GuiGraphics g, int mouseX, int mouseY) {
        boolean lampHover = false;
        strip = null;
        if (!calmChrome()) {
            float[] l = titleLayout();
            int lx = leftPos + (int) l[0] - 8, ly = topPos + titleLabelY + 1;
            lampHover = (int) l[0] - 8 >= (hasUpgradeHint() ? 17 : 4) && mouseX >= lx - 1 && mouseX < lx + 7 && mouseY >= ly - 1 && mouseY < ly + 7;
        }
        ProblemText.Entry main = problems.stream().filter(this::told).findFirst().orElse(null);
        var reading = alwaysShowPower() ? powerReason() : null;
        var note = SettingsPackets.note(NOTE_MS);   // what became of a settings key, for a moment
        if (main == null && reading == null && note == null) return lampHover && !problems.isEmpty();
        int color = note != null ? note.good() ? SiGuiTheme.GOOD : SiGuiTheme.WARN : reading != null ? PowerReasonText.color(reading) : main.color();
        String text;
        if (note != null) text = note.text().getString();
        else if (reading != null) {
            text = Component.translatable("gui.mio_icif.power.meter", PowerReasonText.line(reading)).getString();
            if (reading.reason() == PowerDiagnosis.Reason.OK) text += " · " + PowerReasonText.eu(reading.got()) + " EU/t";
        } else {
            text = main.line().getString();
            if (problems.size() > 1) text = "(" + problems.size() + ") " + text;
        }
        int[] title = powerInTitle();
        if (title != null) {
            // 0.1.11.314: the answer in the screen's own title row, a lamp and one line in the vanilla font
            int tx = leftPos + title[0], ty = topPos + title[1];
            SiGuiTheme.led(g, tx, ty + 1, color);
            CutText.draw(g, this.font, text, tx + 9, ty + 1, title[2] - 9, 0.75F, SiGuiTheme.WARN);
            return (reading != null || !problems.isEmpty()) && (lampHover || mouseX >= tx && mouseX < tx + title[2] && mouseY >= ty - 1 && mouseY < ty + 9);
        }
        boolean low = topPos >= 9 && topPos < 15;   // a tall window in a small game window: a strip without margins still fits over it
        int h = low ? 10 : 14, w = imageWidth, x = leftPos, y = low ? topPos - h : topPos - h - 1;
        if (y < -1) y = topPos + imageHeight + 1;
        boolean inside = y + h > this.height;   // a window as high as the screen: the strip takes the title's place
        if (inside) {
            x = leftPos + 4;
            y = topPos + 3;
            w = titleEnd() - 4;
            h = 12;
        } else strip = new int[]{x, y, w, h};
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        if (inside) g.fill(x, y, x + w, y + h, VanillaFrame.PANEL);
        else {
            g.fill(x, y, x + w, y + h, VanillaFrame.OUTLINE);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, VanillaFrame.PANEL);
            if (!low) {
                g.fill(x + 1, y + 1, x + w - 1, y + 2, VanillaFrame.LIGHT);
                g.fill(x + 1, y + 1, x + 2, y + h - 1, VanillaFrame.LIGHT);
                g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, VanillaFrame.SHADOW);
                g.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, VanillaFrame.SHADOW);
            }
        }
        SiGuiTheme.led(g, x + (inside ? 4 : 5), y + (h - 6) / 2, color);
        drawFitted(g, this.font, Component.literal(text), x + (inside ? 13 : 15), y + (low ? 1 : 3), w - (inside ? 15 : 22), 0xFF404040, false);
        g.pose().popPose();
        return (reading != null || !problems.isEmpty()) && (lampHover || mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h);
    }

    /** 0.1.11.446: over the title: that the machine's settings can be copied, and with which keys. */
    private void renderTitleTooltip(GuiGraphics g, int mouseX, int mouseY) {
        int x = calmChrome() ? calmTitleX() : (int) titleLayout()[0];
        if (mouseY < topPos + titleLabelY - 1 || mouseY >= topPos + titleLabelY + 9 || mouseX < leftPos + x
            || mouseX >= leftPos + Math.min(titleEnd(), x + font.width(title))) return;
        var answer = powerTargetOverride() == null ? diagnosis() : null;
        if (answer != null && answer.settings() > 0) g.renderComponentTooltip(font, SettingsKeys.tooltip(title, answer.settings()), mouseX, mouseY);
    }

    /** How long the strip shows what became of a settings key. */
    private static final long NOTE_MS = 3000;

    @Override
    public void removed() {
        SettingsPackets.forget();
        super.removed();
    }

    /** Where the title row ends: before a slot that stands in it (relative to the window). */
    private int titleEnd() {
        int right = this.imageWidth - 4;
        for (Slot slot : this.menu.slots)
            if (slot.x > this.imageWidth / 4 && slot.x < right && slot.y <= 14 && slot.y + 17 >= 3) right = slot.x - 3;
        return right;
    }

    /** All that keeps the machine from working and what to do; the EU meter adds its reading. */
    private List<Component> problemTooltip() {
        if (alwaysShowPower()) return powerLines();
        List<Component> lines = ProblemText.tooltip(problems);
        if (wrongPlace() != null) lines.add(Component.translatable("gui.mio_icif.why.mark").withStyle(ChatFormatting.GRAY));
        return lines;
    }

    private boolean stripHover;

    /** The block that the most urgent problem with a place names. */
    private @Nullable BlockPos wrongPlace() {
        for (ProblemText.Entry entry : problems) if (entry.place() != null) return entry.place();
        return null;
    }

    /** ARGB lamp colour for the machine state, or 0 to hide the lamp. */
    protected int statusLampColor() {
        Object be = null;
        Boolean working = null;
        long energy = -1, maxEnergy = -1;
        if (this.menu instanceof ElectricMenu<?> m) {
            be = m.boundBlockEntity(); working = m.working.on(); energy = m.energy.get(); maxEnergy = m.maxEnergy.get();
        } else if (this.menu instanceof MachineMenu<?> m) {
            be = m.boundBlockEntity();
        }
        Boolean active = null;
        if (be instanceof BlockEntity blockEntity) {
            BlockState state = blockEntity.getBlockState();
            if (MachineRunState.hasRunState(state)) {
                active = MachineRunState.isRunning(state);
            }
        }
        if (active == null && working == null) return 0;
        if (Boolean.TRUE.equals(active) || (active == null && Boolean.TRUE.equals(working))) return SiGuiTheme.GOOD;
        if (!problems.isEmpty()) return problems.getFirst().color();   // the lamp says what the strip says
        if (maxEnergy > 0 && energy == 0) return SiGuiTheme.WARN;
        return SiGuiTheme.LED_OFF;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        WindRoseView.vanillaText = calmChrome();   // 0.1.11.145: window text in the vanilla font on the calm screens
        try {
            super.render(guiGraphics, mouseX, mouseY, partialTick);
        } finally {
            WindRoseView.vanillaText = false;
        }
        renderUpgradeHint(guiGraphics, mouseX, mouseY);
        stripHover = renderProblemStrip(guiGraphics, mouseX, mouseY);
        // 子类可以通过重写 renderCustomTooltips 来添加自定义悬浮提示
        renderCustomTooltips(guiGraphics, mouseX, mouseY);
        // 最后渲染物品栏的默认 tooltip
        this.renderTooltip(guiGraphics, mouseX, mouseY);
        if (stripHover) guiGraphics.renderComponentTooltip(this.font, problemTooltip(), mouseX, mouseY);
        else renderTitleTooltip(guiGraphics, mouseX, mouseY);
        // 空格子的升级槽默认提示该机器支持的升级（放在最后以覆盖在物品 tooltip 之上）
        renderUpgradeSlotTooltip(guiGraphics, mouseX, mouseY);
        renderDockTooltip(guiGraphics, mouseX, mouseY);
        renderOverclockTooltip(guiGraphics, mouseX, mouseY);
    }

    /**
     * Vanilla-like compact upgrade marker.  It stays in the GUI's upper-left
     * corner and only appears for menus with a real upgrade-slot range.
     */
    /** Screens with their own upgrade panel can hide the corner marker. */
    protected boolean showUpgradeHint() { return true; }

    private void renderUpgradeHint(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (!(this.menu instanceof MachineMenu<?> machine)
                || !machine.hasUpgradeHint() || !showUpgradeHint() || calmChrome()) return;

        final int hintX = leftPos + 5;
        final int hintY = topPos + 5;
        final int hintSize = 10;
        boolean hovered = mouseX >= hintX && mouseX < hintX + hintSize
                && mouseY >= hintY && mouseY < hintY + hintSize;
        guiGraphics.fill(hintX, hintY, hintX + hintSize, hintY + hintSize,
                hovered ? 0xffdde6f0 : 0xffeef0f1);
        guiGraphics.renderOutline(hintX, hintY, hintSize, hintSize,
                hovered ? SiGuiTheme.ACCENT : 0xff8a9096);
        guiGraphics.drawString(this.font, Component.literal("i"), hintX + 4, hintY + 1,
                hovered ? SiGuiTheme.ACCENT : SiGuiTheme.INK, false);

        if (!hovered) return;
        guiGraphics.renderTooltip(this.font, buildUpgradeHintTooltip(machine),
                Optional.empty(), mouseX, mouseY);
    }

    /**
     * Default tooltip for an empty upgrade slot: hovering the slot itself lists
     * the upgrades this machine accepts.  Occupied slots keep the vanilla item
     * tooltip so the installed upgrade's own description is not shadowed.
     */
    private void renderUpgradeSlotTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (!(this.menu instanceof MachineMenu<?> machine)) return;
        if (this.hoveredSlot == null || !machine.isUpgradeSlot(this.hoveredSlot.index)) return;
        var plan = upgradePlan(machine.getCarried());
        if (!plan.isEmpty()) { guiGraphics.renderComponentTooltip(this.font, plan, mouseX, mouseY); return; }
        if (this.hoveredSlot.hasItem()) return;

        guiGraphics.renderTooltip(this.font, buildUpgradeHintTooltip(machine),
                Optional.empty(), mouseX, mouseY);
    }

    /**
     * Builds the shared "compatible upgrades" tooltip used by both the corner
     * hint icon and the upgrade-slot hover tooltip.
     */
    private static List<Component> buildUpgradeHintTooltip(
            MachineMenu<?> machine) {
        List<Component> tooltip = new ArrayList<>();
        tooltip.add(Component.translatable("gui.mio_icif.upgrades.compatible")
                .withStyle(ChatFormatting.AQUA));
        List<ItemStack> compatible = machine.getCompatibleUpgradeHints();
        if (compatible.isEmpty()) {
            tooltip.add(Component.translatable("gui.mio_icif.upgrades.none")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            for (ItemStack stack : compatible) {
                tooltip.add(Component.literal(" • ").append(stack.getHoverName())
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        return tooltip;
    }

    /**
     * 渲染自定义悬浮提示，子类可以重写此方法添加机器特有的 tooltip
     * 在绝对屏幕坐标系中渲染
     */
    protected void renderCustomTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        // 默认空实现，子类重写
    }

    // === banked smelting XP: readout + "collect" button (points go straight into the XP bar) ===

    // === 动能条（从左往右填充）===
    protected void drawKineticBar(GuiGraphics guiGraphics, int x, int y, int kinetic, int maxKinetic) {
        if (kinetic <= 0 || maxKinetic <= 0) return;
        int kineticWidth = (int) Math.max(0, Math.min((long) kinetic * KINETIC_BAR_WIDTH / maxKinetic, KINETIC_BAR_WIDTH));
        if (kineticWidth <= 0) return;
        guiGraphics.blit(ATLAS_TEXTURE, x, y, 0,
            (float) KINETIC_BAR_U, (float) KINETIC_BAR_V,
            kineticWidth, KINETIC_BAR_HEIGHT, ATLAS_WIDTH, ATLAS_HEIGHT);
    }

    // === 动能条（从左往右填充，使用已计算的像素值）===
    protected void drawKineticBar(GuiGraphics guiGraphics, int x, int y, int progressPixels) {
        if (progressPixels <= 0) return;
        int progressToDraw = Math.min(progressPixels, KINETIC_BAR_WIDTH);
        guiGraphics.blit(ATLAS_TEXTURE, x, y, 0,
            (float) KINETIC_BAR_U, (float) KINETIC_BAR_V,
            progressToDraw, KINETIC_BAR_HEIGHT, ATLAS_WIDTH, ATLAS_HEIGHT);
    }

    // === 悬浮提示工具方法 ===
    protected boolean isHovering(int mouseX, int mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    // === 红石模式按钮渲染 ===
    /**
     * 绘制红石模式按钮
     * @param guiGraphics GUI图形上下文
     * @param x 按钮X坐标（相对于GUI左上角）
     * @param y 按钮Y坐标（相对于GUI左上角）
     * @param isPressed 是否被按下（鼠标按下状态）
     */
    protected void drawRedstoneButton(GuiGraphics guiGraphics, int x, int y, boolean isPressed) {
        if (isPressed) {
            // 绘制被点击的纹理
            guiGraphics.blit(ATLAS_TEXTURE, x, y, 0,
                (float) REDSTONE_BUTTON_CLICKED_TEXTURE_X, (float) REDSTONE_BUTTON_CLICKED_TEXTURE_Y,
                REDSTONE_BUTTON_CLICKED_TEXTURE_WIDTH, REDSTONE_BUTTON_CLICKED_TEXTURE_HEIGHT, 
                ATLAS_WIDTH, ATLAS_HEIGHT);
        } else {
            // 绘制未被点击的纹理
            guiGraphics.blit(ATLAS_TEXTURE, x, y, 0,
                (float) REDSTONE_BUTTON_TEXTURE_X, (float) REDSTONE_BUTTON_TEXTURE_Y,
                REDSTONE_BUTTON_TEXTURE_WIDTH, REDSTONE_BUTTON_TEXTURE_HEIGHT, 
                ATLAS_WIDTH, ATLAS_HEIGHT);
        }
    }
    
    /**
     * 检查鼠标是否悬停在红石按钮上
     * @param mouseX 鼠标X坐标（屏幕坐标）
     * @param mouseY 鼠标Y坐标（屏幕坐标）
     * @param buttonX 按钮X坐标（GUI坐标）
     * @param buttonY 按钮Y坐标（GUI坐标）
     * @return 是否悬停
     */
    protected boolean isHoveringRedstoneButton(int mouseX, int mouseY, int buttonX, int buttonY) {
        int guiLeft = (this.width - this.imageWidth) / 2;
        int guiTop = (this.height - this.imageHeight) / 2;
        int actualButtonX = guiLeft + buttonX;
        int actualButtonY = guiTop + buttonY;
        return mouseX >= actualButtonX && mouseX < actualButtonX + REDSTONE_BUTTON_TEXTURE_WIDTH &&
               mouseY >= actualButtonY && mouseY < actualButtonY + REDSTONE_BUTTON_TEXTURE_HEIGHT;
    }
    
    /**
     * 渲染红石模式的工具提示
     * @param guiGraphics GUI图形上下文
     * @param mouseX 鼠标X坐标
     * @param mouseY 鼠标Y坐标
     * @param redstoneMode 当前红石模式（0-7）
     */
    protected void renderRedstoneModeTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY, int redstoneMode) {
        guiGraphics.renderTooltip(this.font, Component.translatable("gui.mio_icif.settings.pair",
            Component.translatable("setting.mio_icif.redstone_mode"), Component.translatable(AbstractEnergyStorageBlockEntity.redstoneModeName(redstoneMode))), mouseX, mouseY);
    }

    public static class AtlasComponent {
        public final int u;
        public final int v;
        public final int w;
        public final int h;

        public AtlasComponent(int u, int v, int w, int h) {
            this.u = u;
            this.v = v;
            this.w = w;
            this.h = h;
        }
    }

    // === 绘制滑块（用于存储箱等可滚动GUI）===
    protected void drawScrollbar(GuiGraphics guiGraphics, int x, int y) {
        guiGraphics.blit(ATLAS_TEXTURE, x, y, 0,
            (float) SCROLLBAR_TEXTURE_X, (float) SCROLLBAR_TEXTURE_Y,
            SCROLLBAR_TEXTURE_WIDTH, SCROLLBAR_TEXTURE_HEIGHT, ATLAS_WIDTH, ATLAS_HEIGHT);
    }
}
