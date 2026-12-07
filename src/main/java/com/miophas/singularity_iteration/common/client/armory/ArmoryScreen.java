package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.client.screen.GuiInk;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import com.miophas.singularity_iteration.common.armory.ArmoryActionPacket;
import com.miophas.singularity_iteration.common.armory.ArmoryMenu;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.client.screen.ConsoleUi;
import com.miophas.singularity_iteration.common.client.screen.DspUi;
import com.miophas.singularity_iteration.common.client.screen.SiGuiTheme;
import com.miophas.singularity_iteration.common.client.screen.VanillaFrame;
import com.miophas.singularity_iteration.common.client.screen.mio_icif_screen;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Armory block screen (0.1.11.314 rework): one vanilla frame. Left: the six suit rows (click a name to select the suit,
 * double-click to rename it), the battery and the energy bar with its numbers and the maintenance state. Right: a side panel
 * with three pages behind console tabs: Preview (the selected suit as a hologram, inside the frame), Modify (the selected
 * piece, its lattice, its modules, the module slot and Install) and Settings (access mode, upgrades, owner, Unbind). The power
 * answer of the grid sits in the title row. Buttons and tabs are the equipment console's ({@link ConsoleUi}).
 */
@SuppressWarnings("null")
public class ArmoryScreen extends mio_icif_screen<ArmoryMenu> {
    static final int W = 284;
    private static final int NAME_X = 7, NAME_W = 57, ROW_Y = 18;
    private static final int BAR_X = 27, BAR_Y = 130, BAR_W = 147, BAR_H = 8;
    private static final int TEXT_Y = 140, COLUMN_RIGHT = 173;
    /** The side panel. */
    private static final int SX = 180, SW = 98, SY = 20, TAB_Y = 4, TAB_W = 32, TAB_H = 13;
    private static final int PREVIEW_H = 176, FIGURE_H = 136;
    private static final int LIST_Y = 54, LIST_ROW = 12, LIST_END = 192;
    private static final int INSTALL_X = 200, INSTALL_Y = 199, INSTALL_W = 40;
    private static final int IO_Y = 29, UNBIND_Y = 160, UNBIND_W = 36;
    private static final String[] IO_KEYS = {"locked", "deposit", "open"};

    private int side = ArmoryMenu.SIDE_VIEW;
    private int selectedRow = -1;
    private int selectedModSlot = -1;
    private int lastClickRow = -1;
    private long lastClickAt;

    private EditBox renameBox;
    private int renaming = -1;

    // ---- 0.1.10.32 (G-2): the hologram preview of a stored suit
    private final com.miophas.singularity_iteration.common.client.screen.SuitPreview.View preview = new com.miophas.singularity_iteration.common.client.screen.SuitPreview.View();
    private net.minecraft.world.entity.decoration.ArmorStand previewStand;

    public ArmoryScreen(ArmoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = W;
        imageHeight = ArmoryMenu.GUI_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = 8;
        titleLabelY = 6;
        menu.sideTab = side;
        renameBox = new EditBox(font, leftPos + NAME_X + 3, topPos, NAME_W - 6, 10, Component.empty());
        renameBox.setMaxLength(mio_icif_armory.NAME_LENGTH);
        renameBox.setTextColor(0xFFE8EEF2);
        renameBox.setBordered(false);
        renameBox.visible = false;
        addRenderableWidget(renameBox);
    }

    /** Opens a page of the side panel (also for the capture scenes). */
    public void showSide(int page) {
        side = page;
        menu.sideTab = page;
    }

    /** Selects a suit row (also for the capture scenes). */
    public void select(int row) {
        selectRow(row);
    }

    @Override
    protected boolean showUpgradeHint() { return false; }

    @Override
    protected int[] powerInTitle() {
        int x = 8 + font.width(title) + 8;
        return new int[]{x, titleLabelY, COLUMN_RIGHT - x};
    }

    /** The Armory shows its own state under the energy bar. */
    @Override
    protected int statusLampColor() { return 0; }

    private boolean showMana() {
        return net.neoforged.fml.ModList.get().isLoaded("botania") || menu.mana() > 0;
    }

    private Component maintenanceText() {
        return switch (menu.maintenanceState()) {
            case com.miophas.singularity_iteration.common.armory.ArmoryMaintenance.WORKING ->
                Component.translatable("gui.siteration.armory.maint.eta", formatTicks(menu.etaTicks()));
            case com.miophas.singularity_iteration.common.armory.ArmoryMaintenance.NEED_POWER ->
                Component.translatable("gui.siteration.armory.maint.power");
            case com.miophas.singularity_iteration.common.armory.ArmoryMaintenance.NEED_MANA ->
                Component.translatable("gui.siteration.armory.maint.mana");
            default -> Component.translatable("gui.siteration.armory.maint.ready");
        };
    }

    /** Colours that read on the light panel: blue while working, amber when short, green when ready. */
    private int maintenanceColor() {
        return switch (menu.maintenanceState()) {
            case com.miophas.singularity_iteration.common.armory.ArmoryMaintenance.WORKING -> 0xFF1F6F8A;
            case com.miophas.singularity_iteration.common.armory.ArmoryMaintenance.NEED_POWER,
                 com.miophas.singularity_iteration.common.armory.ArmoryMaintenance.NEED_MANA -> 0xFF9A5F00;
            default -> 0xFF1F7A3A;
        };
    }

    public static String formatTicks(int ticks) {
        if (ticks < 0) return "--:--";
        int seconds = (ticks + 19) / 20;
        return seconds >= 3600 ? String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
            : String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private void send(int action, int index, String text) {
        ClientPacketDistributor.sendToServer(new ArmoryActionPacket(menu.containerId, action, index, text));
    }

    private void click() {
        if (minecraft != null) minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
            com.miophas.singularity_iteration.common.registry.mio_icif_sounds.UI_TOGGLE.get(), 1.0F, 0.8F));
    }

    private mio_icif_armory armory() {
        if (minecraft == null || minecraft.level == null || menu.pos() == null) return null;
        return minecraft.level.getBlockEntity(menu.pos()) instanceof mio_icif_armory a ? a : null;
    }

    private String setName(int row) {
        mio_icif_armory armory = armory();
        return armory != null ? armory.setName(row) : mio_icif_armory.defaultName(row);
    }

    private ItemStack piece(int row, int col) {
        return menu.getSlot(1 + row * mio_icif_armory.PIECES + col).getItem();
    }

    /** 0.1.11.314: counted from the menu's own slots (the block entity on the client is not kept in step). */
    private int pieceCount(int row) {
        int n = 0;
        for (int c = 0; c < mio_icif_armory.PIECES; c++) if (!piece(row, c).isEmpty()) n++;
        return n;
    }

    private int selectedRow() {
        if (selectedRow >= 0) return selectedRow;
        for (int r = 0; r < mio_icif_armory.SETS; r++) if (pieceCount(r) > 0) return selectedRow = r;
        return 0;
    }

    private void selectRow(int row) {
        if (row == selectedRow) return;
        selectedRow = row;
        selectedModSlot = -1;
    }

    // ------------------------------------------------------------------ background

    @Override
    protected void extractMachineBackground(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        // the groove between the suits and the side panel
        g.fill(x + SX - 4, y + 4, x + SX - 3, y + imageHeight - 4, 0xFF8B8B8B);
        g.fill(x + SX - 3, y + 4, x + SX - 2, y + imageHeight - 4, 0xFFFFFFFF);
        for (Slot slot : menu.slots) {
            if (slot.isActive()) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        }
        int sel = selectedRow();
        for (int r = 0; r < mio_icif_armory.SETS; r++) {
            int ry = y + ROW_Y + r * 18;
            VanillaFrame.inset(g, x + NAME_X, ry, NAME_W, 18, r == sel ? 0xFF163844 : 0xFF1D2327);
            if (r != renaming && over(NAME_X, ROW_Y + r * 18, NAME_W, 18, mouseX, mouseY)) g.fill(x + NAME_X + 1, ry + 1, x + NAME_X + NAME_W - 1, ry + 17, 0x305CEBFF);
            if (suitNeedsService(r)) g.fill(x + NAME_X + NAME_W - 5, ry + 12, x + NAME_X + NAME_W - 2, ry + 15, SiGuiTheme.WARN);
        }
        // energy (and mana) bar
        VanillaFrame.inset(g, x + BAR_X, y + BAR_Y, BAR_W, BAR_H, 0xFF1D2327);
        int inner = BAR_W - 2;
        boolean mana = showMana();
        int eh = mana ? 3 : BAR_H - 2;
        int ew = (int) Math.round(inner * Math.min(1.0, (double) menu.energy() / mio_icif_armory.CAPACITY));
        if (ew > 0) g.fill(x + BAR_X + 1, y + BAR_Y + 1, x + BAR_X + 1 + ew, y + BAR_Y + 1 + eh, 0xFF3FB8D0);
        if (mana) {
            int mw = (int) Math.round(inner * Math.min(1.0, (double) menu.mana() / mio_icif_armory.MANA_CAPACITY));
            if (mw > 0) g.fill(x + BAR_X + 1, y + BAR_Y + 5, x + BAR_X + 1 + mw, y + BAR_Y + BAR_H - 1, 0xFF4E9FE0);
        }
        chargeFrames(g);
        renderTabs(g, mouseX, mouseY);
        switch (side) {
            case ArmoryMenu.SIDE_MOD -> renderModify(g, mouseX, mouseY);
            case ArmoryMenu.SIDE_SET -> renderSettings(g, mouseX, mouseY);
            default -> renderPreview(g);
        }
    }

    private void renderTabs(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        String[] keys = {"view", "mod", "set"};
        ConsoleUi.Icon[] icons = {ConsoleUi::figureIcon, ConsoleUi::spannerIcon, ConsoleUi::cogIcon};
        for (int i = 0; i < 3; i++) {
            int tx = leftPos + tabX(i), ty = topPos + TAB_Y;
            ConsoleUi.tab(g, font, tx, ty, TAB_W, TAB_H, side == i, over(tabX(i), TAB_Y, TAB_W, TAB_H, mouseX, mouseY), icons[i],
                Component.translatable("gui.siteration.armory.tab." + keys[i]).getString());
        }
    }

    private static int tabX(int i) { return SX + i * (TAB_W + 1); }

    // ---- Preview page

    private int[] previewBox() {
        return new int[]{leftPos + SX, topPos + SY, SW, PREVIEW_H};
    }

    private void renderPreview(GuiGraphicsExtractor g) {
        if (minecraft == null || minecraft.level == null) return;
        int row = selectedRow();
        int[] box = previewBox();
        com.miophas.singularity_iteration.common.client.screen.SuitPreview.background(g, font, box, font.plainSubstrByWidth(setName(row), box[2] - 8),
            Component.translatable("gui.siteration.preview.hint").getString());
        int n = pieceCount(row);
        int ty = topPos + SY + PREVIEW_H + 5;
        small(g, Component.translatable("gui.siteration.armory.pieces", n).getString(), leftPos + SX + 1, ty, n == 6 ? 0xFF1F7A3A : 0xFF404040);
        boolean service = suitNeedsService(row);
        if (n > 0) small(g, Component.translatable(service ? "gui.siteration.armory.suit_service" : "gui.siteration.armory.maint.ready").getString(),
            leftPos + SX + 1, ty + 9, service ? 0xFF9A5F00 : 0xFF1F7A3A);
        if (n == 0) return;
        if (previewStand == null || previewStand.level() != minecraft.level) {
            previewStand = new net.minecraft.world.entity.decoration.ArmorStand(net.minecraft.world.entity.EntityType.ARMOR_STAND, minecraft.level);
            previewStand.setShowArms(true);
            previewStand.setNoBasePlate(true);
            previewStand.setInvisible(true);
        }
        for (int c = 0; c < mio_icif_armory.PIECES; c++) {
            var stack = piece(row, c);
            var equip = com.miophas.singularity_iteration.common.armory.ArmoryPiece.COLUMNS[c].slot;
            if (!ItemStack.matches(stack, previewStand.getItemBySlot(equip))) previewStand.setItemSlot(equip, stack.copy());
        }
        previewStand.tickCount = (int) (minecraft.level.getGameTime() & 0x3FFFFFFF);
        float time = minecraft.level.getGameTime();
        var holo = new ArmorShowcaseRenderer.Holo(new org.joml.Matrix4f(), 0.92F + 0.08F * (float) Math.sin(time * 0.37F), time, -1F, new float[0]);
        // the figure keeps the size it had in the old 124-pixel panel, standing on the floor grid of the taller one
        int[] fig = {box[0], box[1] + box[3] - FIGURE_H, box[2], FIGURE_H};
        com.miophas.singularity_iteration.common.client.screen.SuitPreview.figure(g, fig, previewStand, preview, b -> new ArmorShowcaseRenderer.HoloSource(b, holo, false));
        com.miophas.singularity_iteration.common.client.screen.SuitPreview.figure(g, fig, previewStand, preview, b -> new ArmorShowcaseRenderer.HoloSource(b, holo, true));
    }

    // ---- Modify page

    private void ensureSelectedModSlot() {
        if (selectedModSlot >= mio_icif_armory.FIRST_SUIT_SLOT && selectedModSlot < mio_icif_armory.SUIT_SLOT_END
                && SuitModules.isSuitPiece(menu.getSlot(selectedModSlot).getItem())) return;
        selectedModSlot = -1;
        int row = selectedRow();
        for (int c = 0; c < mio_icif_armory.PIECES; c++) {
            int i = 1 + row * mio_icif_armory.PIECES + c;
            if (SuitModules.isSuitPiece(menu.getSlot(i).getItem())) { selectedModSlot = i; return; }
        }
    }

    /** One line of the module list: the core (unit -1) or a module, with its eject button. */
    private record ModLine(int y, int unit, String name, int color) { }

    private List<ModLine> modLines(ItemStack suit) {
        List<ModLine> lines = new ArrayList<>();
        int ly = LIST_Y;
        var core = com.miophas.singularity_iteration.common.suit.core.FrameCores.core(suit);
        if (core != null) {
            lines.add(new ModLine(ly, -1, Component.translatable(core.nameKey()).getString(), 0xFF000000 | core.color()));
            ly += LIST_ROW;
        }
        var units = SuitModules.installed(suit).units();
        for (int i = 0; i < units.size() && ly + LIST_ROW <= LIST_END; i++) {
            var u = units.get(i);
            String name = Component.translatable(u.nameKey()).getString();
            if (SuitModules.tier(suit, u.key()) >= 2) name = "II " + name;
            lines.add(new ModLine(ly, i, name, 0xFF000000 | u.color()));
            ly += LIST_ROW;
        }
        return lines;
    }

    private void renderModify(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        ensureSelectedModSlot();
        int x = leftPos + SX, y = topPos + SY;
        boolean installable = selectedModSlot >= 0;
        // the install row: module slot (a menu slot), Install, the price
        ConsoleUi.button(g, font, leftPos + INSTALL_X, topPos + INSTALL_Y, INSTALL_W, 13, Component.translatable("gui.siteration.armory.mod.install").getString(),
            over(INSTALL_X, INSTALL_Y, INSTALL_W, 13, mouseX, mouseY), ConsoleUi.MAIN, installable && !menu.getSlot(modSlotIndex()).getItem().isEmpty());
        small(g, DspUi.compact(mio_icif_armory.MOD_INSTALL_EU) + " EU", leftPos + INSTALL_X + INSTALL_W + 4, topPos + INSTALL_Y + 4, 0xFF404040);
        if (!installable) {
            var hint = font.split(Component.translatable("gui.siteration.armory.mod.select_piece"), (int) (SW / 0.75F));
            for (int i = 0; i < hint.size() && i < 5; i++) {
                g.pose().pushMatrix();
                g.pose().translate(x, y + 2 + i * 8);
                g.pose().scale(0.75F, 0.75F);
                g.text(font, hint.get(i), 0, 0, 0xFF5A5A5A, false);
                g.pose().popMatrix();
            }
            return;
        }
        var sel = menu.getSlot(selectedModSlot);
        // the selected piece, framed in cyan in the grid and shown at the top of the page
        int gx = leftPos + sel.x, gy = topPos + sel.y;
        g.outline(gx - 2, gy - 2, 20, 20, 0xFF5CEBFF);
        ItemStack suit = sel.getItem();
        VanillaFrame.slot(g, x, y);
        g.item(suit, x + 1, y + 1);
        small(g, font.plainSubstrByWidth(setName(selectedRow()), (int) ((SW - 22) / 0.75F)), x + 21, y + 2, 0xFF202020);
        small(g, font.plainSubstrByWidth(suit.getHoverName().getString(), (int) ((SW - 22) / 0.75F)), x + 21, y + 10, 0xFF404040);
        boolean nano = SuitModules.isNanoPiece(suit);
        boolean lined = !nano && SuitModules.hasLivingLining(suit);
        int cap = nano ? SuitModules.latticeCapacity(suit) : SuitModules.capacity(suit);
        int used = nano ? SuitModules.latticeUsed(suit) : SuitModules.quantumUnitsUsed(suit);
        Component capTxt = nano
            ? Component.translatable("gui.siteration.station.lattice", used, cap)
            : lined
                ? Component.translatable("gui.siteration.station.units_lined", used, cap, SuitModules.liningLatticeUsed(suit), SuitModules.LIVING_LINING_LP)
                : Component.translatable("gui.siteration.station.units", used, cap);
        small(g, font.plainSubstrByWidth(capTxt.getString(), (int) (SW / 0.75F)), x, y + 22, 0xFF202020);
        VanillaFrame.inset(g, x, y + 29, SW, 5, 0xFF1D2327);
        int fill = cap <= 0 ? 0 : (int) Math.round((SW - 2) * Math.min(1.0, used / (double) cap));
        if (fill > 0) g.fill(x + 1, y + 30, x + 1 + fill, y + 33, used >= cap ? 0xFFF5A23C : 0xFF5CEBFF);
        List<ModLine> lines = modLines(suit);
        if (lines.isEmpty()) small(g, Component.translatable("gui.siteration.armory.mod.empty").getString(), x, topPos + LIST_Y + 2, 0xFF5A5A5A);
        for (ModLine line : lines) {
            int ry = topPos + line.y();
            VanillaFrame.inset(g, x, ry, SW, LIST_ROW - 1, 0xFF1D2327);
            g.fill(x + 1, ry + 1, x + 3, ry + LIST_ROW - 2, line.color());
            small(g, font.plainSubstrByWidth(line.name(), (int) ((SW - 18) / 0.75F)), x + 5, ry + 3, 0xFFE8EEF2);
            int ex = x + SW - 10, ey = ry + 1;
            ConsoleUi.button(g, font, ex, ey, 9, 9, "×", mouseX >= ex && mouseX < ex + 9 && mouseY >= ey && mouseY < ey + 9, ConsoleUi.DANGER, true);
        }
    }

    private int modSlotIndex() { return mio_icif_armory.MOD_SLOT; }

    // ---- Settings page

    private void renderSettings(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = leftPos + SX, y = topPos + SY;
        small(g, Component.translatable("gui.siteration.armory.io").getString(), x, y + 1, 0xFF202020);
        int mode = menu.automation().ordinal();
        for (int i = 0; i < 3; i++) {
            int bx = SX + i * (TAB_W + 1);
            ConsoleUi.button(g, font, leftPos + bx, topPos + IO_Y, TAB_W, 13, Component.translatable("gui.siteration.armory.io." + IO_KEYS[i]).getString(),
                over(bx, IO_Y, TAB_W, 13, mouseX, mouseY), mode == i ? ConsoleUi.MAIN : ConsoleUi.NORMAL, true);
        }
        var tip = font.split(Component.translatable("gui.siteration.armory.automation." + IO_KEYS[mode] + ".tip"), (int) (SW / 0.75F));
        for (int i = 0; i < tip.size() && i < 4; i++) {
            g.pose().pushMatrix();
            g.pose().translate(x, topPos + IO_Y + 17 + i * 8);
            g.pose().scale(0.75F, 0.75F);
            g.text(font, tip.get(i), 0, 0, 0xFF404040, false);
            g.pose().popMatrix();
        }
        small(g, Component.translatable("gui.siteration.armory.upgrades").getString(), x, topPos + ArmoryMenu.UPGRADE_Y - 9, 0xFF202020);
        int transformers = 0, storage = 0, overclockers = 0;
        for (int i = 0; i < mio_icif_armory.UPGRADES; i++) {
            var stack = menu.getSlot(mio_icif_armory.UPGRADE_SLOT + i).getItem();
            if (stack.getItem() instanceof com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrade up) {
                switch (up.getLocalUpgradeType()) {
                    case TRANSFORMER -> transformers += stack.getCount();
                    case ENERGY_STORAGE -> storage += stack.getCount();
                    case OVERCLOCKER -> overclockers += stack.getCount();
                    default -> { }
                }
            }
        }
        var nf = java.text.NumberFormat.getIntegerInstance();
        int ry = topPos + ArmoryMenu.UPGRADE_Y + 20;
        small(g, Component.translatable("gui.siteration.armory.upgrade_input", nf.format(com.miophas.singularity_iteration.common.armory.ArmoryRules.inputRating(transformers))).getString(), x, ry, 0xFF404040);
        small(g, Component.translatable("gui.siteration.armory.upgrade_buffer", nf.format(com.miophas.singularity_iteration.common.armory.ArmoryRules.capacity(storage))).getString(), x, ry + 8, 0xFF404040);
        small(g, Component.translatable("gui.siteration.armory.upgrade_repair", com.miophas.singularity_iteration.common.armory.ArmoryRules.repairPerTick(overclockers)).getString(), x, ry + 16, 0xFF404040);
        mio_icif_armory armory = armory();
        String owner = armory != null && !armory.ownerName().isEmpty() ? armory.ownerName() : "-";
        small(g, Component.translatable("gui.siteration.armory.owner", owner).getString(), x, topPos + UNBIND_Y - 10, 0xFF202020);
        ConsoleUi.button(g, font, x, topPos + UNBIND_Y, UNBIND_W, 13, Component.translatable("gui.siteration.armory.unbind").getString(),
            over(SX, UNBIND_Y, UNBIND_W, 13, mouseX, mouseY), ConsoleUi.DANGER, menu.bound());
        small(g, Component.translatable("gui.siteration.armory.unbind.shift").getString(), x + UNBIND_W + 4, topPos + UNBIND_Y + 4, 0xFF8A3030);
    }

    /** 0.1.10.32 (G-2): a frame round each stored electric armour piece in the colour of its charge. */
    private void chargeFrames(GuiGraphicsExtractor g) {
        for (int i = mio_icif_armory.FIRST_SUIT_SLOT; i < mio_icif_armory.SUIT_SLOT_END; i++) {
            var slot = menu.getSlot(i);
            var stack = slot.getItem();
            if (!(stack.getItem() instanceof com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor armor)) continue;
            long max = armor.getMaxEnergy(stack);
            float charge = max <= 0 ? 0F : (float) Math.min(1.0, armor.getEnergy(stack) / (double) max);
            int rgb = charge >= 0.5F ? 0x46E070 : charge >= 0.25F ? 0xFFA838 : 0xFF3B30;
            int a = charge > 0.98F ? 0x70 : 0xB0;
            int c = a << 24 | rgb, x = leftPos + slot.x, y = topPos + slot.y;
            g.fill(x - 1, y - 1, x + 17, y, c);
            g.fill(x - 1, y + 16, x + 17, y + 17, c);
            g.fill(x - 1, y, x, y + 16, c);
            g.fill(x + 16, y, x + 17, y + 16, c);
        }
    }

    // ------------------------------------------------------------------ labels

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, GuiInk.text(VanillaFrame.TITLE), false);
        for (int r = 0; r < mio_icif_armory.SETS; r++) {
            if (r == renaming) continue;
            int n = pieceCount(r);
            smallRel(g, font.plainSubstrByWidth(setName(r), (int) ((NAME_W - 8) / 0.75F)), NAME_X + 3, ROW_Y + r * 18 + 3, 0xFFE8EEF2);
            smallRel(g, n + "/6", NAME_X + 3, ROW_Y + r * 18 + 10, n == 6 ? 0xFF7FE0A0 : 0xFF9AA8B2);
        }
        String energy = DspUi.compact(menu.energy()) + " / " + DspUi.compact(mio_icif_armory.CAPACITY) + " EU";
        smallRel(g, energy, BAR_X, TEXT_Y, 0xFF404040);
        String status = maintenanceText().getString();
        int sw = DspUi.smallWidth(font, status);
        smallRel(g, status, COLUMN_RIGHT - sw, TEXT_Y, maintenanceColor());
    }

    private boolean suitNeedsService(int set) {
        for (int col = 0; col < mio_icif_armory.PIECES; col++) {
            var stack = piece(set, col);
            if (stack.isEmpty()) continue;
            if (stack.isDamageableItem() && stack.isDamaged()) return true;
            if (com.miophas.singularity_iteration.common.armory.ArmoryItemEnergy.room(stack) > 0) return true;
        }
        return false;
    }

    /** Small text at absolute screen coordinates. */
    private void small(GuiGraphicsExtractor g, String text, int x, int y, int color) {
        DspUi.small(g, font, text, x, y, color);
    }

    /** Small text in window coordinates (inside renderLabels). */
    private void smallRel(GuiGraphicsExtractor g, String text, int x, int y, int color) {
        DspUi.small(g, font, text, x, y, color);
    }

    private boolean over(int x, int y, int w, int h, double mouseX, double mouseY) {
        double mx = mouseX - leftPos, my = mouseY - topPos;
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ------------------------------------------------------------------ tooltips

    @Override
    protected void renderCustomTooltips(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (over(BAR_X, BAR_Y, BAR_W, BAR_H, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.siteration.armory.energy", String.format("%,d", menu.energy()), String.format("%,d", mio_icif_armory.CAPACITY)));
            if (showMana()) lines.add(Component.translatable("gui.siteration.armory.mana", String.format("%,d", menu.mana()),
                String.format("%,d", mio_icif_armory.MANA_CAPACITY)).withStyle(ChatFormatting.AQUA));
            g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
            return;
        }
        if (over(BAR_X + 70, TEXT_Y - 1, COLUMN_RIGHT - BAR_X - 70, 8, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.siteration.armory.maint.title").withStyle(ChatFormatting.WHITE));
            lines.add(Component.translatable("gui.siteration.armory.maint.pieces", menu.pendingPieces()).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.siteration.armory.maint.eu", String.format("%,d", menu.euNeeded())).withStyle(ChatFormatting.GRAY));
            if (showMana()) lines.add(Component.translatable("gui.siteration.armory.maint.mana_need",
                String.format("%,d", menu.manaNeeded())).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.siteration.armory.maint.time", formatTicks(menu.etaTicks())).withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("gui.siteration.armory.maint.reserve",
                String.format("%,d", com.miophas.singularity_iteration.common.armory.ArmoryMaintenance.SUMMON_RESERVE)).withStyle(ChatFormatting.DARK_GRAY));
            g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
            return;
        }
        for (int r = 0; r < mio_icif_armory.SETS; r++) {
            if (r != renaming && over(NAME_X, ROW_Y + r * 18, NAME_W, 18, mouseX, mouseY)) {
                g.setTooltipForNextFrame(font, Component.translatable("gui.siteration.armory.rename").withStyle(ChatFormatting.GRAY), mouseX, mouseY);
                return;
            }
        }
        if (side == ArmoryMenu.SIDE_MOD && over(INSTALL_X, INSTALL_Y, INSTALL_W, 13, mouseX, mouseY)) {
            tip(g, mouseX, mouseY, Component.translatable("gui.siteration.armory.mod.install.tip", String.format("%,d", mio_icif_armory.MOD_INSTALL_EU)));
            return;
        }
        if (side == ArmoryMenu.SIDE_SET) {
            for (int i = 0; i < 3; i++) {
                if (over(SX + i * (TAB_W + 1), IO_Y, TAB_W, 13, mouseX, mouseY)) {
                    tip(g, mouseX, mouseY, Component.translatable("gui.siteration.armory.automation." + IO_KEYS[i] + ".tip"));
                    return;
                }
            }
            if (over(SX, UNBIND_Y, UNBIND_W, 13, mouseX, mouseY)) {
                tip(g, mouseX, mouseY, Component.translatable("gui.siteration.armory.unbind.tip"));
            }
        }
    }

    private void tip(GuiGraphicsExtractor g, int mouseX, int mouseY, Component text) {
        List<Component> lines = new ArrayList<>();
        for (var line : font.getSplitter().splitLines(text.getString(), 200, net.minecraft.network.chat.Style.EMPTY))
            lines.add(Component.literal(line.getString()).withStyle(ChatFormatting.GRAY));
        g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(MouseButtonEvent mouseEvent, boolean doubleClick) {
        double mouseX = mouseEvent.x();
        double mouseY = mouseEvent.y();
        int button = mouseEvent.button();
        if (button == 0) {
            for (int i = 0; i < 3; i++) {
                if (over(tabX(i), TAB_Y, TAB_W, TAB_H, mouseX, mouseY)) {
                    if (side != i) { showSide(i); click(); }
                    return true;
                }
            }
            if (side == ArmoryMenu.SIDE_VIEW && preview.click(mouseX, mouseY, previewBox())) return true;
            if (side == ArmoryMenu.SIDE_MOD && modClick(mouseX, mouseY)) return true;
            if (side == ArmoryMenu.SIDE_SET && settingsClick(mouseX, mouseY)) return true;
        }
        // a click on a stored piece selects its suit (and the piece for the Modify page); the slot click goes on as usual
        for (int i = mio_icif_armory.FIRST_SUIT_SLOT; i < mio_icif_armory.SUIT_SLOT_END; i++) {
            var slot = menu.getSlot(i);
            if (over(slot.x, slot.y, 16, 16, mouseX, mouseY)) {
                selectRow((i - mio_icif_armory.FIRST_SUIT_SLOT) / mio_icif_armory.PIECES);
                if (SuitModules.isSuitPiece(slot.getItem())) selectedModSlot = i;
                break;
            }
        }
        for (int r = 0; r < mio_icif_armory.SETS; r++) {
            if (button == 0 && over(NAME_X, ROW_Y + r * 18, NAME_W, 18, mouseX, mouseY)) {
                long now = net.minecraft.util.Util.getMillis();
                if (r == lastClickRow && now - lastClickAt < 400) {
                    startRename(r);
                    lastClickRow = -1;
                } else {
                    if (renaming >= 0) commitRename();
                    selectRow(r);
                    lastClickRow = r;
                    lastClickAt = now;
                }
                return true;
            }
        }
        if (renaming >= 0 && !renameBox.isMouseOver(mouseX, mouseY)) commitRename();
        return super.mouseClicked(mouseEvent, doubleClick);
    }

    private boolean modClick(double mouseX, double mouseY) {
        ensureSelectedModSlot();
        if (over(INSTALL_X, INSTALL_Y, INSTALL_W, 13, mouseX, mouseY)) {
            if (selectedModSlot >= 0) { send(ArmoryActionPacket.MOD_INSTALL, selectedModSlot, ""); click(); }
            return true;
        }
        if (selectedModSlot < 0) return false;
        var suit = menu.getSlot(selectedModSlot).getItem();
        for (ModLine line : modLines(suit)) {
            if (over(SX + SW - 10, line.y() + 1, 9, 9, mouseX, mouseY)) {
                if (line.unit() < 0) send(ArmoryActionPacket.MOD_REMOVE_CORE, selectedModSlot, "");
                else send(ArmoryActionPacket.MOD_REMOVE_UNIT, (selectedModSlot << 8) | line.unit(), "");
                click();
                return true;
            }
        }
        return false;
    }

    private boolean settingsClick(double mouseX, double mouseY) {
        for (int i = 0; i < 3; i++) {
            if (over(SX + i * (TAB_W + 1), IO_Y, TAB_W, 13, mouseX, mouseY)) {
                if (menu.automation().ordinal() != i) { send(ArmoryActionPacket.AUTOMATION, i + 1, ""); click(); }
                return true;
            }
        }
        if (over(SX, UNBIND_Y, UNBIND_W, 13, mouseX, mouseY)) {
            if (net.minecraft.client.Minecraft.getInstance().hasShiftDown()) send(ArmoryActionPacket.UNBIND, 0, "");
            click();
            return true;
        }
        return false;
    }

    private void startRename(int row) {
        if (renaming >= 0) commitRename();
        renaming = row;
        renameBox.setValue(setName(row));
        renameBox.setY(topPos + ROW_Y + row * 18 + 5);
        renameBox.visible = true;
        setFocused(renameBox);
        renameBox.setFocused(true);
    }

    private void commitRename() {
        if (renaming < 0) return;
        send(ArmoryActionPacket.RENAME, renaming, renameBox.getValue());
        renaming = -1;
        renameBox.visible = false;
        renameBox.setFocused(false);
    }

    @Override
    public boolean keyPressed(KeyEvent keyEvent) {
        int keyCode = keyEvent.key();
        if (renaming >= 0) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) { commitRename(); return true; }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) { renaming = -1; renameBox.visible = false; return true; }
            return renameBox.keyPressed(keyEvent) || true;
        }
        return super.keyPressed(keyEvent);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent mouseEvent, double dragX, double dragY) {
        if (side == ArmoryMenu.SIDE_VIEW && preview.drag(dragX)) return true;
        return super.mouseDragged(mouseEvent, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent mouseEvent) {
        preview.release();
        return super.mouseReleased(mouseEvent);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (side == ArmoryMenu.SIDE_VIEW && preview.scroll(mouseX, mouseY, scrollY, previewBox())) return true;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void removed() {
        commitRename();
        super.removed();
    }
}
