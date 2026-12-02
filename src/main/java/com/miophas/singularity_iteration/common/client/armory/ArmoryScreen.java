package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.ArmoryActionPacket;
import com.miophas.singularity_iteration.common.armory.ArmoryMenu;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.client.screen.SiGuiTheme;
import com.miophas.singularity_iteration.common.client.screen.mio_icif_screen;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Armory console: six suit rows (click a name to rename it), battery, energy gauge,
 * owner line and an unbind button. Drawn in the shared Modern-IC theme.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class ArmoryScreen extends mio_icif_screen<ArmoryMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.parse("mio_icif:textures/gui/gui_armory.png");
    private static final int NAME_X = 7, NAME_W = 56;
    private static final int BAR_X = 30, BAR_Y = 130, BAR_W = 138, BAR_H = 4;
    private static final int MANA_Y = 135, MANA_H = 2;
    private static final int STATUS_RIGHT = 157;
    private static final int MOD_X = -118, MOD_Y = 14, MOD_W = 114, MOD_H = 152;

    private SiButton automationButton;
    private SiButton modInstallButton;
    private int selectedModSlot = -1;

    private EditBox renameBox;
    private int renaming = -1;

    // ---- 0.1.10.32 (G-2): the hologram preview of a stored suit
    private final com.miophas.singularity_iteration.common.client.screen.SuitPreview.View preview = new com.miophas.singularity_iteration.common.client.screen.SuitPreview.View();
    private net.minecraft.world.entity.decoration.ArmorStand previewStand;
    private int previewSet = -1;

    public ArmoryScreen(ArmoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = ArmoryMenu.GUI_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = 8;
        titleLabelY = 5;
        inventoryLabelY = 139;
        renameBox = new EditBox(font, leftPos + NAME_X + 2, topPos, NAME_W - 4, 10, Component.empty());
        renameBox.setMaxLength(mio_icif_armory.NAME_LENGTH);
        renameBox.setTextColor(0x2A2E33);
        renameBox.setBordered(false);
        renameBox.visible = false;
        addRenderableWidget(renameBox);
        SiButton unbind = addRenderableWidget(new SiButton(leftPos + 128, topPos + 3, 41, 11,
            Component.translatable("gui.mio_icif.armory.unbind"), b -> {
                if (hasShiftDown()) send(ArmoryActionPacket.UNBIND, 0, "");
            }));
        unbind.setTooltip(Tooltip.create(Component.translatable("gui.mio_icif.armory.unbind.tip")));
        automationButton = addRenderableWidget(new SiButton(leftPos + 70, topPos + 3, 56, 11, automationLabel(), b -> {
            send(ArmoryActionPacket.AUTOMATION, 0, "");
            if (minecraft != null) minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                com.miophas.singularity_iteration.common.registry.mio_icif_sounds.UI_TOGGLE.get(), 1.0F, 0.8F));
        }));
        modInstallButton = addRenderableWidget(new SiButton(leftPos + MOD_X + 28, topPos + MOD_Y + 21, 52, 13,
            Component.translatable("gui.mio_icif.armory.mod.install"), b -> {
                ensureSelectedModSlot();
                if (selectedModSlot >= mio_icif_armory.FIRST_SUIT_SLOT) {
                    send(ArmoryActionPacket.MOD_INSTALL, selectedModSlot, "");
                }
            }));
        modInstallButton.setTooltip(Tooltip.create(Component.translatable("gui.mio_icif.armory.mod.install.tip", mio_icif_armory.MOD_INSTALL_EU)));
    }

    private Component automationLabel() {
        return Component.translatable("gui.mio_icif.armory.automation." + menu.automation().name().toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (automationButton != null) {
            automationButton.setMessage(automationLabel());
            automationButton.setTooltip(Tooltip.create(Component.translatable("gui.mio_icif.armory.automation."
                + menu.automation().name().toLowerCase(java.util.Locale.ROOT) + ".tip")));
        }
    }

    private boolean showMana() {
        return net.neoforged.fml.ModList.get().isLoaded("botania") || menu.mana() > 0;
    }

    /** Short maintenance read-out: ready / time left / what it is waiting for. */
    private Component maintenanceText() {
        return switch (menu.maintenanceState()) {
            case com.miophas.singularity_iteration.common.armory.ArmoryMaintenance.WORKING ->
                Component.translatable("gui.mio_icif.armory.maint.eta", formatTicks(menu.etaTicks()));
            case com.miophas.singularity_iteration.common.armory.ArmoryMaintenance.NEED_POWER ->
                Component.translatable("gui.mio_icif.armory.maint.power");
            case com.miophas.singularity_iteration.common.armory.ArmoryMaintenance.NEED_MANA ->
                Component.translatable("gui.mio_icif.armory.maint.mana");
            default -> Component.translatable("gui.mio_icif.armory.maint.ready");
        };
    }

    private int maintenanceColor() {
        return switch (menu.maintenanceState()) {
            case com.miophas.singularity_iteration.common.armory.ArmoryMaintenance.WORKING -> SiGuiTheme.ACCENT;
            case com.miophas.singularity_iteration.common.armory.ArmoryMaintenance.NEED_POWER,
                 com.miophas.singularity_iteration.common.armory.ArmoryMaintenance.NEED_MANA -> SiGuiTheme.WARN;
            default -> SiGuiTheme.GOOD;
        };
    }

    public static String formatTicks(int ticks) {
        if (ticks < 0) return "--:--";
        int seconds = (ticks + 19) / 20;
        return seconds >= 3600 ? String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
            : String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private void send(int action, int index, String text) {
        PacketDistributor.sendToServer(new ArmoryActionPacket(menu.containerId, action, index, text));
    }

    private mio_icif_armory armory() {
        if (minecraft == null || minecraft.level == null || menu.pos() == null) return null;
        return minecraft.level.getBlockEntity(menu.pos()) instanceof mio_icif_armory a ? a : null;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.blit(TEXTURE, x, y, 0, 0, imageWidth, imageHeight);
        double fill = (double) menu.energy() / mio_icif_armory.CAPACITY;
        SiGuiTheme.bar(g, x + BAR_X, y + BAR_Y, BAR_W, BAR_H, fill, SiGuiTheme.BAR_FROM, SiGuiTheme.BAR_TO);
        if (showMana()) {
            double manaFill = (double) menu.mana() / mio_icif_armory.MANA_CAPACITY;
            SiGuiTheme.bar(g, x + BAR_X, y + MANA_Y, BAR_W, MANA_H, manaFill, 0xFF7FD0F5, 0xFF2E8FD8);
        }
        // amber marker on suits that still need repair or charge
        for (int r = 0; r < mio_icif_armory.SETS; r++) {
            if (suitNeedsService(r)) g.fill(x + NAME_X + NAME_W - 6, y + 18 + r * 18 + 12, x + NAME_X + NAME_W - 3, y + 18 + r * 18 + 15, SiGuiTheme.WARN);
        }
        for (int r = 0; r < mio_icif_armory.SETS; r++) {
            int ry = y + 18 + r * 18;
            if (r != renaming && mouseX >= x + NAME_X && mouseX < x + NAME_X + NAME_W && mouseY >= ry && mouseY < ry + 18) {
                g.fill(x + NAME_X + 1, ry + 1, x + NAME_X + NAME_W - 1, ry + 17, 0x303A6EA5);
            }
        }
        chargeFrames(g);
        renderModBay(g, mouseX, mouseY);
        renderUpgrades(g);
        renderPreview(g, mouseX, mouseY);
    }

    /** 0.1.11.291: the upgrade panel under the modification bay: three slots, then input, buffer and repair speed. */
    private void renderUpgrades(GuiGraphics g) {
        int px = leftPos + MOD_X, py = topPos + MOD_Y + MOD_H + 4, h = 58;
        g.fill(px - 1, py - 1, px + MOD_W + 1, py + h + 1, 0xFF3A4E5E);
        g.fill(px, py, px + MOD_W, py + h, 0xEE141A22);
        g.fill(px, py, px + MOD_W, py + 13, 0xFF1E2834);
        g.drawString(font, Component.translatable("gui.mio_icif.armory.upgrades"), px + 5, py + 3, 0xFF78EEFF, false);
        int transformers = 0, storage = 0, overclockers = 0;
        for (int i = 0; i < mio_icif_armory.UPGRADES; i++) {
            int sx = leftPos + ArmoryMenu.UPGRADE_X + i * 18, sy = topPos + ArmoryMenu.UPGRADE_Y;
            g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF4A6274);
            g.fill(sx, sy, sx + 16, sy + 16, 0xFF0C1218);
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
        long input = com.miophas.singularity_iteration.common.armory.ArmoryRules.inputRating(transformers);
        long buffer = com.miophas.singularity_iteration.common.armory.ArmoryRules.capacity(storage);
        int repair = com.miophas.singularity_iteration.common.armory.ArmoryRules.repairPerTick(overclockers);
        String n = java.text.NumberFormat.getIntegerInstance().format(input);
        small(g, Component.translatable("gui.mio_icif.armory.upgrade_input", n).getString(), px + 5, py + 36, 0xFFBFE6F2);
        small(g, Component.translatable("gui.mio_icif.armory.upgrade_buffer",
            java.text.NumberFormat.getIntegerInstance().format(buffer)).getString(), px + 5, py + 44, 0xFFBFE6F2);
        small(g, Component.translatable("gui.mio_icif.armory.upgrade_repair", repair).getString(), px + 5, py + 52 - 1, 0xFFBFE6F2);
    }

    private void ensureSelectedModSlot() {
        if (selectedModSlot >= mio_icif_armory.FIRST_SUIT_SLOT && selectedModSlot < mio_icif_armory.SUIT_SLOT_END) {
            if (com.miophas.singularity_iteration.common.suit.SuitModules.isSuitPiece(menu.getSlot(selectedModSlot).getItem())) return;
        }
        selectedModSlot = -1;
        for (int i = mio_icif_armory.FIRST_SUIT_SLOT; i < mio_icif_armory.SUIT_SLOT_END; i++) {
            if (com.miophas.singularity_iteration.common.suit.SuitModules.isSuitPiece(menu.getSlot(i).getItem())) {
                selectedModSlot = i;
                return;
            }
        }
    }

    /** Left-side integrated Suit Modification Bay panel: modifies any stored suit piece directly inside the Armory. */
    private void renderModBay(GuiGraphics g, int mouseX, int mouseY) {
        ensureSelectedModSlot();
        int px = leftPos + MOD_X, py = topPos + MOD_Y;
        // Dark modern-IC chassis panel
        g.fill(px - 1, py - 1, px + MOD_W + 1, py + MOD_H + 1, 0xFF3A4E5E);
        g.fill(px, py, px + MOD_W, py + MOD_H, 0xEE141A22);
        g.fill(px, py, px + MOD_W, py + 13, 0xFF1E2834);
        g.drawString(font, Component.translatable("gui.mio_icif.armory.mod.title"), px + 5, py + 3, 0xFF78EEFF, false);

        // Slot frame around MOD_SLOT (at ArmoryMenu.MOD_SLOT_X, MOD_SLOT_Y)
        int sx = leftPos + ArmoryMenu.MOD_SLOT_X, sy = topPos + ArmoryMenu.MOD_SLOT_Y;
        g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF4A6274);
        g.fill(sx, sy, sx + 16, sy + 16, 0xFF0C1218);

        // Highlight selected suit slot in the main grid
        if (selectedModSlot >= mio_icif_armory.FIRST_SUIT_SLOT && selectedModSlot < mio_icif_armory.SUIT_SLOT_END) {
            var sel = menu.getSlot(selectedModSlot);
            int gx = leftPos + sel.x, gy = topPos + sel.y;
            g.fill(gx - 2, gy - 2, gx + 18, gy - 1, 0xFF5CEBFF);
            g.fill(gx - 2, gy + 17, gx + 18, gy + 18, 0xFF5CEBFF);
            g.fill(gx - 2, gy - 1, gx - 1, gy + 17, 0xFF5CEBFF);
            g.fill(gx + 17, gy - 1, gx + 18, gy + 17, 0xFF5CEBFF);

            var suit = sel.getItem();
            // Selected piece mini display at top-right of mod bay
            g.fill(px + MOD_W - 22, py + 19, px + MOD_W - 4, py + 37, 0xFF22303D);
            g.renderItem(suit, px + MOD_W - 21, py + 20);

            boolean nano = com.miophas.singularity_iteration.common.suit.SuitModules.isNanoPiece(suit);
            boolean lined = !nano && com.miophas.singularity_iteration.common.suit.SuitModules.hasLivingLining(suit);
            int cap = nano ? com.miophas.singularity_iteration.common.suit.SuitModules.latticeCapacity(suit)
                : com.miophas.singularity_iteration.common.suit.SuitModules.capacity(suit);
            int used = nano ? com.miophas.singularity_iteration.common.suit.SuitModules.latticeUsed(suit)
                : com.miophas.singularity_iteration.common.suit.SuitModules.quantumUnitsUsed(suit);
            Component capTxt = nano
                ? Component.translatable("gui.mio_icif.station.lattice", used, cap)
                : lined
                    ? Component.translatable("gui.mio_icif.station.units_lined", used, cap,
                        com.miophas.singularity_iteration.common.suit.SuitModules.liningLatticeUsed(suit),
                        com.miophas.singularity_iteration.common.suit.SuitModules.LIVING_LINING_LP)
                    : Component.translatable("gui.mio_icif.station.units", used, cap);
            int capColor = nano ? 0xFF6FE6FF : lined ? 0xFF44EE98 : 0xFF7CFFB2;
            if (font.width(capTxt) > MOD_W - 10) {
                small(g, font.plainSubstrByWidth(capTxt.getString(), (int) ((MOD_W - 10) / 0.75F)), px + 5, py + 42, capColor);
            } else {
                g.drawString(font, capTxt, px + 5, py + 41, capColor, false);
            }

            // Frame Core badge + eject button
            int listTop = py + 53;
            var core = com.miophas.singularity_iteration.common.suit.core.FrameCores.core(suit);
            if (core != null) {
                g.fill(px + 4, listTop, px + MOD_W - 4, listTop + 12, 0x40000000 | (core.color() & 0xFFFFFF));
                g.drawString(font, font.plainSubstrByWidth(Component.translatable(core.nameKey()).getString(), MOD_W - 24),
                    px + 7, listTop + 2, 0xFFE8F6FF, false);
                int ex = px + MOD_W - 14, ey = listTop + 1;
                boolean hover = mouseX >= ex && mouseX < ex + 9 && mouseY >= ey && mouseY < ey + 9;
                g.fill(ex, ey, ex + 9, ey + 9, hover ? 0xFFFF5A4C : 0xFF8A3A34);
                g.drawString(font, "×", ex + 2, ey + 1, 0xFFFFFFFF, false);
                listTop += 14;
            }

            // Installed module rows with [x] eject buttons
            var units = com.miophas.singularity_iteration.common.suit.SuitModules.installed(suit).units();
            for (int i = 0; i < units.size() && listTop + (i + 1) * 12 <= py + MOD_H - 4; i++) {
                var u = units.get(i);
                int ry = listTop + i * 12;
                g.fill(px + 4, ry, px + MOD_W - 4, ry + 11, 0x28FFFFFF);
                g.fill(px + 4, ry, px + 6, ry + 11, 0xFF000000 | u.color());
                String name = Component.translatable(u.nameKey()).getString();
                if (com.miophas.singularity_iteration.common.suit.SuitModules.tier(suit, u.key()) >= 2) name = "II " + name;
                g.drawString(font, font.plainSubstrByWidth(name, MOD_W - 24), px + 8, ry + 2, 0xFFE8F4F8, false);
                int ex = px + MOD_W - 14, ey = ry + 1;
                boolean hover = mouseX >= ex && mouseX < ex + 9 && mouseY >= ey && mouseY < ey + 9;
                g.fill(ex, ey, ex + 9, ey + 9, hover ? 0xFFFF5A4C : 0xFF8A3A34);
                g.drawString(font, "×", ex + 2, ey + 1, 0xFFFFFFFF, false);
            }
        } else {
            var hint = font.split(Component.translatable("gui.mio_icif.armory.mod.select_piece"), MOD_W - 10);
            for (int i = 0; i < hint.size() && i < 4; i++) {
                g.drawString(font, hint.get(i), px + 5, py + 44 + i * 10, 0xFF8FA4AE, false);
            }
        }
    }

    /** 0.1.10.32 (G-2): a frame round each stored electric armour piece in the colour of its charge. */
    private void chargeFrames(GuiGraphics g) {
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

    /** The suit row under the mouse (slots of the row), or -1. */
    private int rowAt(double mouseX, double mouseY) {
        for (int r = 0; r < mio_icif_armory.SETS; r++) {
            if (over(NAME_X, 18 + r * 18, imageWidth - NAME_X - 6, 18, mouseX, mouseY)) return r;
        }
        return -1;
    }

    private int[] previewBox() {
        return com.miophas.singularity_iteration.common.client.screen.SuitPreview.place(leftPos, topPos, imageWidth, 140, width);
    }

    /** 0.1.10.32 (G-2): the suit under the mouse (or the last one shown) as a hologram on a stand beside the window. */
    private void renderPreview(GuiGraphics g, int mouseX, int mouseY) {
        int[] box = previewBox();
        if (box == null || minecraft == null || minecraft.level == null) return;
        int row = rowAt(mouseX, mouseY);
        if (row >= 0) previewSet = row;
        if (previewSet < 0) {
            for (int r = 0; r < mio_icif_armory.SETS && previewSet < 0; r++) {
                for (int c = 0; c < mio_icif_armory.PIECES; c++) if (!menu.getSlot(1 + r * mio_icif_armory.PIECES + c).getItem().isEmpty()) previewSet = r;
            }
        }
        mio_icif_armory armory = armory();
        String name = previewSet < 0 ? "-" : armory != null ? armory.setName(previewSet) : mio_icif_armory.defaultName(previewSet);
        com.miophas.singularity_iteration.common.client.screen.SuitPreview.background(g, font, box, font.plainSubstrByWidth(name, box[2] - 8),
            Component.translatable("gui.mio_icif.preview.hint").getString());
        if (previewSet < 0) return;
        if (previewStand == null || previewStand.level() != minecraft.level) {
            previewStand = new net.minecraft.world.entity.decoration.ArmorStand(net.minecraft.world.entity.EntityType.ARMOR_STAND, minecraft.level);
            previewStand.setShowArms(true);
            previewStand.setNoBasePlate(true);
            previewStand.setInvisible(true);
        }
        for (int c = 0; c < mio_icif_armory.PIECES; c++) {
            var stack = menu.getSlot(1 + previewSet * mio_icif_armory.PIECES + c).getItem();
            var equip = com.miophas.singularity_iteration.common.armory.ArmoryPiece.COLUMNS[c].slot;
            if (!net.minecraft.world.item.ItemStack.matches(stack, previewStand.getItemBySlot(equip))) previewStand.setItemSlot(equip, stack.copy());
        }
        previewStand.tickCount = (int) (minecraft.level.getGameTime() & 0x3FFFFFFF);
        float time = minecraft.level.getGameTime();
        var holo = new ArmorShowcaseRenderer.Holo(new org.joml.Matrix4f(), 0.92F + 0.08F * (float) Math.sin(time * 0.37F), time, -1F, new float[0]);
        com.miophas.singularity_iteration.common.client.screen.SuitPreview.figure(g, box, previewStand, preview, b -> new ArmorShowcaseRenderer.HoloSource(b, holo, false));
        com.miophas.singularity_iteration.common.client.screen.SuitPreview.figure(g, box, previewStand, preview, b -> new ArmorShowcaseRenderer.HoloSource(b, holo, true));
    }

    /** The Armory shows its own bind/energy lamp beside the owner line. */
    @Override
    protected int statusLampColor() { return 0; }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, SiGuiTheme.TEXT, false);
        mio_icif_armory armory = armory();
        for (int r = 0; r < mio_icif_armory.SETS; r++) {
            if (r == renaming) continue;
            String name = armory != null ? armory.setName(r) : mio_icif_armory.defaultName(r);
            small(g, font.plainSubstrByWidth(name, (int) ((NAME_W - 6) / 0.75F)), NAME_X + 3, 18 + r * 18 + 4, SiGuiTheme.TEXT_SCREEN);
            if (armory != null) small(g, armory.pieceCount(r) + "/6", NAME_X + 3, 18 + r * 18 + 11, SiGuiTheme.TEXT_SCREEN_DIM);
        }
        String owner = armory != null && !armory.ownerName().isEmpty() ? armory.ownerName() : "-";
        int state = menu.busy() ? SiGuiTheme.WARN : menu.bound() && menu.energy() >= mio_icif_armory.BIND_ENERGY ? SiGuiTheme.GOOD : SiGuiTheme.LED_OFF;
        SiGuiTheme.led(g, 161, 138, state);
        small(g, Component.translatable("gui.mio_icif.armory.owner", owner).getString(), BAR_X, 138, SiGuiTheme.TEXT_SCREEN);
        String status = maintenanceText().getString();
        small(g, status, STATUS_RIGHT - (int) (font.width(status) * 0.75F), 138, maintenanceColor());
    }

    private boolean suitNeedsService(int set) {
        for (int col = 0; col < mio_icif_armory.PIECES; col++) {
            var stack = menu.getSlot(1 + set * mio_icif_armory.PIECES + col).getItem();
            if (stack.isEmpty()) continue;
            if (stack.isDamageableItem() && stack.isDamaged()) return true;
            if (com.miophas.singularity_iteration.common.armory.ArmoryItemEnergy.room(stack) > 0) return true;
        }
        return false;
    }

    private void small(GuiGraphics g, String text, int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75F, 0.75F, 1);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    /**
     * Hover test in GUI-relative coordinates. Do not call isHovering(int...) here: the base screen
     * has an int overload with the mouse position first, and int arguments bind to it (0.1.7.35:
     * the maintenance tooltip covered most of the screen and the other tooltips never showed).
     */
    private boolean over(int x, int y, int w, int h, double mouseX, double mouseY) {
        double mx = mouseX - leftPos, my = mouseY - topPos;
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    protected void renderCustomTooltips(GuiGraphics g, int mouseX, int mouseY) {
        if (over(BAR_X, BAR_Y - 1, BAR_W, BAR_H + 2, mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("gui.mio_icif.armory.energy",
                String.format("%,d", menu.energy()), String.format("%,d", mio_icif_armory.CAPACITY)), mouseX, mouseY);
            return;
        }
        if (showMana() && over(BAR_X, MANA_Y - 1, BAR_W, MANA_H + 2, mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("gui.mio_icif.armory.mana",
                String.format("%,d", menu.mana()), String.format("%,d", mio_icif_armory.MANA_CAPACITY)), mouseX, mouseY);
            return;
        }
        if (over(BAR_X + 60, 137, STATUS_RIGHT - BAR_X - 60, 8, mouseX, mouseY)) {
            java.util.List<Component> lines = new java.util.ArrayList<>();
            lines.add(Component.translatable("gui.mio_icif.armory.maint.title").withStyle(ChatFormatting.WHITE));
            lines.add(Component.translatable("gui.mio_icif.armory.maint.pieces", menu.pendingPieces()).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.mio_icif.armory.maint.eu", String.format("%,d", menu.euNeeded())).withStyle(ChatFormatting.GRAY));
            if (showMana()) lines.add(Component.translatable("gui.mio_icif.armory.maint.mana_need",
                String.format("%,d", menu.manaNeeded())).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.mio_icif.armory.maint.time", formatTicks(menu.etaTicks())).withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("gui.mio_icif.armory.maint.reserve",
                String.format("%,d", com.miophas.singularity_iteration.common.armory.ArmoryMaintenance.SUMMON_RESERVE)).withStyle(ChatFormatting.DARK_GRAY));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
            return;
        }
        for (int r = 0; r < mio_icif_armory.SETS; r++) {
            if (r != renaming && over(NAME_X, 18 + r * 18, NAME_W, 18, mouseX, mouseY)) {
                g.renderTooltip(font, Component.translatable("gui.mio_icif.armory.rename").withStyle(ChatFormatting.GRAY), mouseX, mouseY);
                return;
            }
        }
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        if (over(MOD_X, MOD_Y, MOD_W, MOD_H, mouseX, mouseY)) return false;
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, mouseButton);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && preview.click(mouseX, mouseY, previewBox())) return true;
        // Handle clicks inside the left-side Integrated Modification Bay (eject core / eject module)
        if (button == 0 && selectedModSlot >= mio_icif_armory.FIRST_SUIT_SLOT && selectedModSlot < mio_icif_armory.SUIT_SLOT_END) {
            var suit = menu.getSlot(selectedModSlot).getItem();
            if (com.miophas.singularity_iteration.common.suit.SuitModules.isSuitPiece(suit)) {
                int px = leftPos + MOD_X, py = topPos + MOD_Y;
                int listTop = py + 53;
                if (com.miophas.singularity_iteration.common.suit.core.FrameCores.core(suit) != null) {
                    int ex = px + MOD_W - 14, ey = listTop + 1;
                    if (mouseX >= ex && mouseX < ex + 9 && mouseY >= ey && mouseY < ey + 9) {
                        send(ArmoryActionPacket.MOD_REMOVE_CORE, selectedModSlot, "");
                        return true;
                    }
                    listTop += 14;
                }
                var units = com.miophas.singularity_iteration.common.suit.SuitModules.installed(suit).units();
                for (int i = 0; i < units.size() && listTop + (i + 1) * 12 <= py + MOD_H - 4; i++) {
                    int ex = px + MOD_W - 14, ey = listTop + i * 12 + 1;
                    if (mouseX >= ex && mouseX < ex + 9 && mouseY >= ey && mouseY < ey + 9) {
                        send(ArmoryActionPacket.MOD_REMOVE_UNIT, (selectedModSlot << 8) | i, "");
                        return true;
                    }
                }
            }
        }
        // Clicking any stored Nano/Quantum armor slot selects it for modification (while still allowing normal slot click)
        for (int i = mio_icif_armory.FIRST_SUIT_SLOT; i < mio_icif_armory.SUIT_SLOT_END; i++) {
            var slot = menu.getSlot(i);
            if (over(slot.x, slot.y, 16, 16, mouseX, mouseY)
                    && com.miophas.singularity_iteration.common.suit.SuitModules.isSuitPiece(slot.getItem())) {
                selectedModSlot = i;
                break;
            }
        }
        for (int r = 0; r < mio_icif_armory.SETS; r++) {
            if (over(NAME_X, 18 + r * 18, NAME_W, 18, mouseX, mouseY)) {
                startRename(r);
                return true;
            }
        }
        if (renaming >= 0 && !renameBox.isMouseOver(mouseX, mouseY)) commitRename();
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void startRename(int row) {
        if (renaming >= 0) commitRename();
        renaming = row;
        mio_icif_armory armory = armory();
        renameBox.setValue(armory != null ? armory.setName(row) : mio_icif_armory.defaultName(row));
        renameBox.setY(topPos + 18 + row * 18 + 5);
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
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (renaming >= 0) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) { commitRename(); return true; }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) { renaming = -1; renameBox.visible = false; return true; }
            return renameBox.keyPressed(keyCode, scanCode, modifiers) || true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (preview.drag(dragX)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        preview.release();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (preview.scroll(mouseX, mouseY, scrollY, previewBox())) return true;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void removed() {
        commitRename();
        super.removed();
    }
}
