package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.client.screen.control.Recall;
import java.util.Locale;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.armory.WingmanRole;
import com.miophas.singularity_iteration.common.client.armory.WheelAction;
import com.miophas.singularity_iteration.common.armory.ArmoryConsolePacket;
import com.miophas.singularity_iteration.common.armory.ArmoryConsoleSyncPacket;
import com.miophas.singularity_iteration.common.armory.ArmoryRemoteService;
import com.miophas.singularity_iteration.common.armory.ArmorySnapshot;
import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets;
import com.miophas.singularity_iteration.common.armory.WingmanCommands;
import com.miophas.singularity_iteration.common.armory.WingmanMode;
import com.miophas.singularity_iteration.common.armory.WingmanRank;
import com.miophas.singularity_iteration.common.armory.WingmanService;
import com.miophas.singularity_iteration.common.armory.WingmanStatCard;
import com.miophas.singularity_iteration.common.client.armory.SquadClient;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.item.armor.ArmorFeatureSlots;
import com.miophas.singularity_iteration.common.item.tuning.ITunableItem;
import com.miophas.singularity_iteration.common.network.EquipmentConsolePacket;
import com.miophas.singularity_iteration.common.network.mio_icif_Network;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.item.ArmorFeatureInfo;
import com.miophas.singularity_iteration.core.api.item.ChargePriority;
import com.miophas.singularity_iteration.core.api.item.IItemAPI;
import com.miophas.singularity_iteration.core.api.tool.IToolModeProvider;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatures;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import com.miophas.singularity_iteration.common.client.suit.EntanglementScreen;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.HudLayoutScreen;
import com.miophas.singularity_iteration.common.client.suit.OreScanner;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoClient;
import com.miophas.singularity_iteration.common.client.suit.nano.QuantumClient;
import com.miophas.singularity_iteration.common.network.SuitPalettePacket;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitPalette;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumBandwidth;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumLinks;
import java.util.stream.IntStream;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Equipment console (opened with the armor-feature key).
 *
 * <p>Left: the equipment rack (armor, optional back slot, main and off hand) with
 * charge bars. Right: the selected item's energy, its <b>energy allocation</b>
 * priority for shared chargers ({@link ChargePriority}), its armor module features
 * (switches and mode selectors from {@link ArmorFeatures}) and, for tools and
 * weapons, the operating modes ({@link IToolModeProvider}) with per-mode details
 * (cost, range, area, output), and the tuning sliders of {@link ITunableItem}s (weapon
 * output, accessory efficiency...) with their live cost summary. This console is the
 * single place where equipment, tools, weapons and accessories are configured.
 *
 * <p>Everything is data driven from the item APIs, so addon equipment that declares
 * features or modes appears automatically.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_armor_features extends Screen implements Pointer.Host {
    private static final int W = 300, H = 196;
    private static final int LIST_X = 7, LIST_Y = 18, LIST_W = 112, ROW_H = 22;
    private static final int PX = 124, PW = 169;          // detail panel
    private static final int FEATURE_Y = 74, FEATURE_ROW = 13, FEATURE_ROWS = 8;
    private static final String[] PRIORITY_KEYS = {"off", "low", "normal", "high"};

    private record Entry(String id, ItemStack stack) { }

    private final List<Entry> entries = new ArrayList<>();
    private final SiButton[] priorityButtons = new SiButton[4];
    private int selected;
    private int featureScroll;
    private int rackStart;
    private int draggingTune = -1;
    private static final int RACK_ROWS = 7;
    private int left, top;

    private String preselect;

    // ---- sections: equipment settings / energy statistics / armory (summon, return, showcases)
    public static final int TAB_EQUIP = 0, TAB_ENERGY = 1, TAB_ARMORY = 2, TAB_APPEARANCE = 3;
    private static final String[] TAB_KEYS = {"equip", "energy", "armory", "appearance"};
    private static final int TAB_COUNT = TAB_KEYS.length;
    private static final int TAB_W = 50, TAB_H = 13;
    private int tab = Recall.number("console.page", TAB_EQUIP);
    private int armoryScroll;
    private int refreshTimer;

    /** Opens on the given section. */
    public mio_icif_gui_armor_features tab(int tab) {
        this.tab = Mth.clamp(tab, 0, TAB_COUNT - 1);
        return this;
    }

    public mio_icif_gui_armor_features() {
        super(Component.translatable("gui.mio_icif.equipment_console.title"));
    }

    /** Opens with the given slot id (e.g. {@code mainhand}) selected. */
    public mio_icif_gui_armor_features select(String slotId) {
        this.preselect = slotId;
        return this;
    }

    @Override
    protected void init() {
        super.init();
        left = (width - W) / 2;
        top = (height - H) / 2;
        for (int i = 0; i < 4; i++) {
            int value = i;
            priorityButtons[i] = addRenderableWidget(new SiButton(left + PX + 4 + i * 41, top + 56, 40, 11,
                Component.translatable("gui.mio_icif.equipment_console.priority." + PRIORITY_KEYS[i]), b -> setPriority(value)));
        }
        addRenderableWidget(new SiButton(left + W - 64, top + H + 3, 64, 12,
            Component.translatable("gui.mio_icif.armor_features.hud_layout"),
            b -> minecraft.setScreen(new HudLayoutScreen(this))));
        refreshEntries();
        if (preselect != null) {
            for (int i = 0; i < entries.size(); i++) if (entries.get(i).id().equals(preselect)) selected = i;
            preselect = null;
            refreshEntries();
        }
    }

    private void refreshEntries() {
        entries.clear();
        Player player = minecraft == null ? null : minecraft.player;
        if (player == null) return;
        for (var slot : ArmorFeatureSlots.equipped(player)) entries.add(new Entry(slot.id(), slot.stack()));
        entries.add(new Entry(EquipmentConsolePacket.MAINHAND, player.getMainHandItem()));
        entries.add(new Entry(EquipmentConsolePacket.OFFHAND, player.getOffhandItem()));
        selected = Mth.clamp(selected, 0, Math.max(0, entries.size() - 1));
        rackStart = Mth.clamp(rackStart, Math.max(0, selected - RACK_ROWS + 1), Math.min(selected, Math.max(0, entries.size() - RACK_ROWS)));
    }

    @Override
    public void tick() {
        super.tick();
        refreshEntries();
        ItemStack stack = current();
        boolean chargeable = isElectric(stack);
        ChargePriority p = ChargePriority.of(stack);
        for (int i = 0; i < 4; i++) {
            priorityButtons[i].visible = chargeable && tab == TAB_EQUIP;
            priorityButtons[i].selected(p.ordinal() == i);
        }
        if (tab == TAB_ARMORY && refreshTimer-- <= 0) {
            refreshTimer = 20;
            PacketDistributor.sendToServer(new ArmoryConsolePacket(
                ArmoryRemoteService.REQUEST, 0));
        }
    }

    private ItemStack current() {
        return selected < entries.size() ? entries.get(selected).stack() : ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ energy helpers
    private static boolean isElectric(ItemStack s) {
        if (s.isEmpty()) return false;
        IItemAPI api = MioIcifAPI.instance().getItemAPI();
        return api.isElectricArmor(s) || api.isElectricTool(s) || api.isBattery(s);
    }

    private static long[] energy(ItemStack s) {
        IItemAPI api = MioIcifAPI.instance().getItemAPI();
        if (api.isElectricArmor(s)) return new long[]{api.getElectricArmorStored(s), api.getElectricArmorMaxEnergy(s)};
        if (api.isElectricTool(s)) return new long[]{api.getElectricToolStored(s), api.getElectricToolMaxEnergy(s)};
        if (api.isBattery(s)) return new long[]{api.getBatteryStored(s), api.getBatteryCapacity(s)};
        return new long[]{0, 0};
    }

    // ------------------------------------------------------------------ actions
    private void setPriority(int value) {
        Entry e = selected < entries.size() ? entries.get(selected) : null;
        if (e == null || e.stack().isEmpty()) return;
        ChargePriority.set(e.stack(), ChargePriority.values()[value]);   // optimistic
        PacketDistributor.sendToServer(new EquipmentConsolePacket(e.id(), EquipmentConsolePacket.SET_PRIORITY, value));
        sound(true);
    }

    private void toggleFeature(Entry entry, ArmorFeatureInfo info) {
        if (info.isMode()) {
            ArmorFeatures.cycleMode(entry.stack(), info.featureKey());
            mio_icif_Network.sendArmorFeatureCycle(entry.id(), info.featureKey());
        } else {
            boolean state = ArmorFeatures.toggle(entry.stack(), info.featureKey());
            mio_icif_Network.sendArmorFeatureToggle(entry.id(), info.featureKey(), state);
        }
        sound(true);
    }

    private void selectMode(Entry entry, int index) {
        PacketDistributor.sendToServer(new EquipmentConsolePacket(entry.id(), EquipmentConsolePacket.SELECT_MODE, index));
        sound(true);
    }

    private void sound(boolean toggle) {
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(
            (toggle ? mio_icif_sounds.UI_TOGGLE : mio_icif_sounds.UI_CLICK).get(), 1.0F, 0.6F));
    }

    // ------------------------------------------------------------------ rendering
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        SiGuiTheme.panel(g, left, top, W, H);
        // 0.1.8.0: the title stops before the tab strip (long translations of the panel name)
        mio_icif_screen.drawFitted(g, font, title, left + 8, top + 6, tabX(0) - left - 12, SiGuiTheme.INK, false);
        renderTabs(g, mouseX, mouseY);
        switch (tab) {
            case TAB_ENERGY -> renderEnergy(g, mouseX, mouseY);
            case TAB_ARMORY -> renderArmory(g, mouseX, mouseY);
            case TAB_APPEARANCE -> {
                renderAppearance(g, mouseX, mouseY);
                renderPreview(g);                                   // 0.1.10.32 (G-1)
            }
            default -> {
                SiGuiTheme.well(g, left + LIST_X, top + LIST_Y, LIST_W, H - LIST_Y - 7);
                SiGuiTheme.well(g, left + PX, top + LIST_Y, PW, H - LIST_Y - 7);
                renderRack(g, mouseX, mouseY);
                renderDetail(g, mouseX, mouseY);
            }
        }
        // widgets only: Screen#render would draw (and blur) the background a second time over the panel
        for (var renderable : renderables) renderable.render(g, mouseX, mouseY, partialTick);
        renderTooltips(g, mouseX, mouseY);
    }

    private void renderRack(GuiGraphics g, int mouseX, int mouseY) {
        for (int i = rackStart; i < Math.min(entries.size(), rackStart + RACK_ROWS); i++) {
            Entry e = entries.get(i);
            int x = left + LIST_X + 1, y = top + LIST_Y + 1 + (i - rackStart) * ROW_H;
            boolean hot = in(mouseX, mouseY, x, y, LIST_W - 2, ROW_H);
            if (i == selected) {
                g.fill(x, y, x + LIST_W - 2, y + ROW_H - 1, 0x503A6EA5);
                g.fill(x, y, x + 2, y + ROW_H - 1, SiGuiTheme.ACCENT);
            } else if (hot) {
                g.fill(x, y, x + LIST_W - 2, y + ROW_H - 1, 0x263A6EA5);
            }
            g.renderItem(e.stack(), x + 4, y + 2);
            String name = e.stack().isEmpty()
                ? Component.translatable("gui.mio_icif.equipment_console.empty_" + (e.id().startsWith(ArmorFeatureSlots.CURIO_PREFIX) ? "accessory" : e.id())).getString()
                : e.stack().getHoverName().getString();
            CutText.draw(g, font, name, x + 24, y + 3, 104 * 0.75F, 0.75F, e.stack().isEmpty() ? SiGuiTheme.DIM : SiGuiTheme.INK);
            if (isElectric(e.stack())) {
                long[] en = energy(e.stack());
                double f = en[1] > 0 ? (double) en[0] / en[1] : 0;
                SiGuiTheme.bar(g, x + 24, y + 13, 60, 3, f, SiGuiTheme.ACCENT_LIGHT, SiGuiTheme.ACCENT);
                ChargePriority p = ChargePriority.of(e.stack());
                if (p != ChargePriority.NORMAL) small(g, Component.translatable("gui.mio_icif.equipment_console.priority_short." + PRIORITY_KEYS[p.ordinal()]).getString(),
                    x + 88, y + 12, p == ChargePriority.OFF ? SiGuiTheme.BAD : p == ChargePriority.HIGH ? SiGuiTheme.GOOD : SiGuiTheme.WARN);
            }
        }
    }

    private void renderDetail(GuiGraphics g, int mouseX, int mouseY) {
        int x = left + PX + 4, y = top + LIST_Y + 4;
        ItemStack stack = current();
        if (stack.isEmpty()) {
            g.drawString(font, Component.translatable("gui.mio_icif.equipment_console.nothing"), x, y + 4, SiGuiTheme.DIM, false);
            return;
        }
        g.renderItem(stack, x, y);
        CutText.draw(g, font, stack.getHoverName().getString(), x + 20, y + 1, PW - 30, 1, SiGuiTheme.INK);
        IItemAPI api = MioIcifAPI.instance().getItemAPI();
        String kind = api.isElectricArmor(stack) ? "armor" : stack.getItem() instanceof IToolModeProvider || api.isElectricTool(stack) ? "tool" : "item";
        small(g, Component.translatable("gui.mio_icif.equipment_console.kind." + kind).getString(), x + 20, y + 10, SiGuiTheme.DIM);

        if (isElectric(stack)) {
            long[] en = energy(stack);
            SiGuiTheme.bar(g, x, y + 20, PW - 10, 4, en[1] > 0 ? (double) en[0] / en[1] : 0, SiGuiTheme.ACCENT_LIGHT, SiGuiTheme.ACCENT);
            small(g, String.format(Locale.ROOT, "%,d / %,d EU", en[0], en[1]), x, y + 26, SiGuiTheme.INK);
            String alloc = Component.translatable("gui.mio_icif.equipment_console.allocation").getString();
            small(g, alloc, x + PW - 10 - (int) (font.width(alloc) * 0.75F), y + 10, SiGuiTheme.ACCENT);
        }

        // features, tool modes and tuning sliders share the list area below the allocation buttons
        List<Row> rows = rows(stack);
        featureScroll = Mth.clamp(featureScroll, 0, Math.max(0, rows.size() - FEATURE_ROWS));
        int ly = top + FEATURE_Y;
        if (rows.isEmpty()) {
            small(g, Component.translatable("gui.mio_icif.equipment_console.no_features").getString(), x, ly + 2, SiGuiTheme.DIM);
        }
        int currentMode = stack.getItem() instanceof IToolModeProvider tool ? tool.toolModeIndex(stack) : -1;
        for (int i = featureScroll; i < Math.min(rows.size(), featureScroll + FEATURE_ROWS); i++) {
            Row row = rows.get(i);
            int ry = ly + (i - featureScroll) * FEATURE_ROW;
            boolean hot = in(mouseX, mouseY, x - 2, ry - 1, PW - 6, FEATURE_ROW);
            switch (row.kind()) {
                case FEATURE -> {
                    ArmorFeatureInfo info = (ArmorFeatureInfo) row.ref();
                    if (hot) g.fill(x - 2, ry - 1, x + PW - 8, ry + FEATURE_ROW - 2, 0x263A6EA5);
                    CutText.draw(g, font, Component.translatable(info.featureNameKey()).getString(), x, ry + 1, 96, 1, SiGuiTheme.INK);
                    if (info.isMode()) {
                        Component mode = ArmorFeatures.find(stack, info.featureKey()) instanceof ArmorFeatureInfo live && live.currentModeName() != null
                            ? live.currentModeName() : info.currentModeName();
                        String label = "◀ " + (mode == null ? "?" : mode.getString()) + " ▶";
                        g.drawString(font, label, x + PW - 10 - font.width(label), ry + 1, SiGuiTheme.ACCENT, false);
                    } else {
                        drawSwitch(g, x + PW - 34, ry, ArmorFeatures.isEnabled(stack, info.featureKey()));
                    }
                }
                case HEADER -> small(g, ((Component) row.ref()).getString(), x, ry + 3, SiGuiTheme.ACCENT);
                case MODE -> {
                    int m = row.index();
                    if (m == currentMode) g.fill(x - 2, ry - 1, x + PW - 8, ry + FEATURE_ROW - 2, 0x403A6EA5);
                    else if (hot) g.fill(x - 2, ry - 1, x + PW - 8, ry + FEATURE_ROW - 2, 0x1E3A6EA5);
                    g.fill(x + 1, ry + 2, x + 6, ry + 7, SiGuiTheme.OUTLINE);
                    if (m == currentMode) g.fill(x + 2, ry + 3, x + 5, ry + 6, SiGuiTheme.ACCENT);
                    CutText.draw(g, font, ((Component) row.ref()).getString(), x + 10, ry + 1, PW - 24, 1, m == currentMode ? 0xFF1E3E62 : SiGuiTheme.INK);
                }
                case TUNE -> drawTune(g, stack, (ITunableItem.Spec) row.ref(), x, ry, hot || draggingTune == row.index());
                case INFO -> CutText.draw(g, font, ((Component) row.ref()).getString(), x + 2, ry + 3, PW - 12, 0.75F, SiGuiTheme.INK);
                case LATTICE -> drawLattice(g, stack, x, ry);
                case CORE -> drawCore(g, x, ry);
                case BURST -> drawBurst(g, row.index(), x, ry, hot);
                case QSLOTS -> drawQuantumSlots(g, stack, x, ry);
                case QCORE -> drawQuantumCore(g, x, ry);
                case QLINKS -> drawQuantumLinks(g, x, ry, hot);
                case ORE_FILTER -> {
                    if (hot) g.fill(x - 2, ry - 1, x + PW - 8, ry + FEATURE_ROW - 2, 0x263A6EA5);
                    CutText.draw(g, font, Component.translatable("gui.mio_icif.equipment_console.ore_filter").getString(), x, ry + 1, 70, 1, SiGuiTheme.INK);
                    String label = "\u25C0 " + OreScanner.filterName() + " \u25B6";
                    g.drawString(font, label, x + PW - 10 - font.width(label), ry + 1, SiGuiTheme.ACCENT, false);
                }
            }
        }
        if (rows.size() > FEATURE_ROWS) {
            int barH = FEATURE_ROWS * FEATURE_ROW;
            int knob = Math.max(8, barH * FEATURE_ROWS / rows.size());
            int ky = ly + (barH - knob) * featureScroll / Math.max(1, rows.size() - FEATURE_ROWS);
            g.fill(left + PX + PW - 4, ly, left + PX + PW - 2, ly + barH, SiGuiTheme.PAPER_GRID);
            g.fill(left + PX + PW - 4, ky, left + PX + PW - 2, ky + knob, SiGuiTheme.ACCENT_LIGHT);
        }
    }

    // ------------------------------------------------------------------ row model (render + hit testing)
    private enum Kind { FEATURE, HEADER, MODE, TUNE, INFO, LATTICE, CORE, BURST, QSLOTS, QCORE, QLINKS, ORE_FILTER }
    private record Row(Kind kind, int index, Object ref) { }

    private List<Row> rows(ItemStack stack) {
        List<Row> rows = new ArrayList<>();
        if (stack.isEmpty()) return rows;
        List<ArmorFeatureInfo> features = ArmorFeatures.features(stack);
        for (int i = 0; i < features.size(); i++) rows.add(new Row(Kind.FEATURE, i, features.get(i)));
        if (stack.getItem() instanceof IToolModeProvider tool) {
            List<Component> modes = tool.toolModes(stack);
            if (!modes.isEmpty()) rows.add(new Row(Kind.HEADER, 0, Component.translatable("gui.mio_icif.equipment_console.modes")));
            for (int i = 0; i < modes.size(); i++) rows.add(new Row(Kind.MODE, i, modes.get(i)));
        }
        // 0.1.8.5 nano lattice: LP bar, nano core gauges and the two burst keys
        if (SuitModules.isNanoPiece(stack)) {
            rows.add(new Row(Kind.HEADER, 0, Component.translatable("gui.mio_icif.equipment_console.nano")));
            rows.add(new Row(Kind.LATTICE, 0, null));
            rows.add(new Row(Kind.CORE, 0, null));
            rows.add(new Row(Kind.BURST, 0, null));
            rows.add(new Row(Kind.BURST, 1, null));
        }
        // 0.1.10.0 quantum core: unit slots with the expansion bay, coherence and the two action keys
        if (SuitModules.isQuantumPiece(stack)) {
            rows.add(new Row(Kind.HEADER, 0, Component.translatable("gui.mio_icif.equipment_console.quantum")));
            rows.add(new Row(Kind.QSLOTS, 0, null));
            rows.add(new Row(Kind.QCORE, 0, null));
            // 0.1.10.1: the chestplate is the link hub; the row opens the Entanglement Matrix
            if (SuitModules.slotOf(stack) == EquipmentSlot.CHEST)
                rows.add(new Row(Kind.QLINKS, 0, null));
            rows.add(new Row(Kind.BURST, 0, null));
            rows.add(new Row(Kind.BURST, 1, null));
        }
        // 0.1.10.1: the ore tag filter of a Mk.II ore scanner (client side: what the HUD shows)
        if (SuitModules.tier(stack, "ore_scanner") >= 2) rows.add(new Row(Kind.ORE_FILTER, 0, null));
        if (stack.getItem() instanceof ITunableItem tunable) {
            List<ITunableItem.Spec> specs = tunable.tuningSpecs(stack);
            if (!specs.isEmpty()) rows.add(new Row(Kind.HEADER, 0, Component.translatable("gui.mio_icif.equipment_console.tuning")));
            for (int i = 0; i < specs.size(); i++) rows.add(new Row(Kind.TUNE, i, specs.get(i)));
            for (Component line : tunable.tuningSummary(stack)) rows.add(new Row(Kind.INFO, 0, line));
        }
        return rows;
    }

    /** Visible row under the mouse, or null. */
    private Row rowAt(double mouseX, double mouseY) {
        int x = left + PX + 4, ly = top + FEATURE_Y;
        List<Row> rows = rows(current());
        for (int i = featureScroll; i < Math.min(rows.size(), featureScroll + FEATURE_ROWS); i++) {
            if (in(mouseX, mouseY, x - 2, ly + (i - featureScroll) * FEATURE_ROW - 1, PW - 6, FEATURE_ROW)) return rows.get(i);
        }
        return null;
    }

    // tuning slider geometry inside a row
    private static final int TUNE_TRACK_X = 72, TUNE_TRACK_W = 52;

    private void drawTune(GuiGraphics g, ItemStack stack, ITunableItem.Spec spec, int x, int ry, boolean hot) {
        int value = ITunableItem.get(stack, spec);
        if (hot) g.fill(x - 2, ry - 1, x + PW - 8, ry + FEATURE_ROW - 2, 0x1E3A6EA5);
        CutText.draw(g, font, spec.label().getString(), x, ry + 1, TUNE_TRACK_X - 4, 1, SiGuiTheme.INK);
        int tx = x + TUNE_TRACK_X, ty = ry + 3;
        g.fill(tx, ty, tx + TUNE_TRACK_W, ty + 5, SiGuiTheme.OUTLINE);
        g.fill(tx + 1, ty + 1, tx + TUNE_TRACK_W - 1, ty + 4, SiGuiTheme.PAPER_GRID);
        float f = (value - spec.min()) / (float) Math.max(1, spec.max() - spec.min());
        int fill = Math.round(f * (TUNE_TRACK_W - 2));
        if (fill > 0) g.fillGradient(tx + 1, ty + 1, tx + 1 + fill, ty + 4, SiGuiTheme.ACCENT_LIGHT, f > 0.75F ? SiGuiTheme.BAD : SiGuiTheme.ACCENT);
        int kx = tx + 1 + fill;
        g.fill(kx - 2, ty - 2, kx + 2, ty + 7, SiGuiTheme.OUTLINE);
        g.fill(kx - 1, ty - 1, kx + 1, ty + 6, hot ? 0xFFFFFFFF : 0xFFE8EAEC);
        String v = value + spec.unit();
        g.drawString(font, v, x + PW - 10 - font.width(v), ry + 1, value == spec.def() ? SiGuiTheme.INK : SiGuiTheme.ACCENT, false);
    }

    private void setTuneFromMouse(Row row, double mouseX) {
        Entry entry = entries.get(selected);
        ItemStack stack = entry.stack();
        if (!(stack.getItem() instanceof ITunableItem)) return;
        ITunableItem.Spec spec = (ITunableItem.Spec) row.ref();
        float f = Mth.clamp((float) (mouseX - (left + PX + 4 + TUNE_TRACK_X + 1)) / (TUNE_TRACK_W - 2), 0, 1);
        setTune(entry, row.index(), spec, spec.min() + Math.round(f * (spec.max() - spec.min())));
    }

    private void setTune(Entry entry, int index, ITunableItem.Spec spec, int raw) {
        int value = spec.clamp(raw);
        if (value == ITunableItem.get(entry.stack(), spec)) return;
        ITunableItem.set(entry.stack(), spec, value);   // optimistic; the server clamps and stores it
        PacketDistributor.sendToServer(new EquipmentConsolePacket(entry.id(), EquipmentConsolePacket.SET_TUNING,
            (index << 16) | (value & 0xFFFF)));
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(mio_icif_sounds.UI_CLICK.get(),
            0.8F + 0.6F * (value - spec.min()) / Math.max(1F, spec.max() - spec.min()), 0.35F));
    }

    // ------------------------------------------------------------------ nano lattice rows (0.1.8.5)

    private void drawLattice(GuiGraphics g, ItemStack stack, int x, int ry) {
        var units = SuitModules.installed(stack).units();
        int cap = SuitModules.latticeCapacity(stack);
        int used = SuitModules.latticeUsed(stack);
        small(g, Component.translatable("gui.mio_icif.equipment_console.lattice", used, cap).getString(), x, ry + 3, SiGuiTheme.INK);
        int bx = x + 62, bw = PW - 82, by = ry + 3;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 6, SiGuiTheme.OUTLINE);
        float cell = bw / (float) Math.max(1, cap);
        int at = 0;
        for (var u : units) for (int k = 0; k < u.latticePoints() && at < cap; k++, at++)
            g.fill(bx + Math.round(at * cell), by, bx + Math.round((at + 1) * cell) - 1, by + 5, 0xFF000000 | u.color());
        for (; at < cap; at++) g.fill(bx + Math.round(at * cell), by, bx + Math.round((at + 1) * cell) - 1, by + 5, SiGuiTheme.PAPER_GRID);
        int level = SuitModules.latticeLevel(stack);
        for (int k = 0; k < SuitModules.LATTICE_MAX_LEVEL; k++) {
            int dx = x + PW - 15 + k * 5, dy = ry + 5;
            int c = k < level ? 0xFFE0A21B : 0x60E0A21B;
            g.fill(dx - 1, dy - 2, dx + 1, dy + 2, c);
            g.fill(dx - 2, dy - 1, dx + 2, dy + 1, c);
        }
    }

    private void drawCore(GuiGraphics g, int x, int ry) {
        var sync = NanoClient.sync();
        if (sync == null || !sync.online()) {
            small(g, Component.translatable("gui.mio_icif.equipment_console.nano_offline").getString(), x, ry + 3, SiGuiTheme.DIM);
            return;
        }
        small(g, Component.translatable("gui.mio_icif.equipment_console.reserve").getString(), x, ry + 3, SiGuiTheme.INK);
        SiGuiTheme.bar(g, x + 34, ry + 4, 40, 4, sync.reserve() / 100.0, 0xFF2DB8D8, 0xFF7FE9FF);
        small(g, Component.translatable("gui.mio_icif.equipment_console.heat").getString(), x + 80, ry + 3, sync.overheated() ? SiGuiTheme.BAD : SiGuiTheme.INK);
        SiGuiTheme.bar(g, x + 104, ry + 4, PW - 116, 4, sync.heat() / Math.max(1F, sync.heatCap()), 0xFFE0A21B, sync.overheated() ? 0xFFE04030 : 0xFFF0C060);
    }

    private void drawBurst(GuiGraphics g, int slot, int x, int ry, boolean hot) {
        if (hot) g.fill(x - 2, ry - 1, x + PW - 8, ry + FEATURE_ROW - 2, 0x263A6EA5);
        var sync = NanoClient.sync();
        String key = slot == 0 ? "V" : "B";
        KeyMapping mapping = slot == 0 ? NanoClient.PRIMARY_KEY
            : NanoClient.SECONDARY_KEY;
        if (mapping != null) key = mapping.getTranslatedKeyMessage().getString();
        CutText.draw(g, font, Component.translatable("gui.mio_icif.equipment_console.burst_" + (slot == 0 ? "primary" : "secondary"), key).getString(), x, ry + 1, 70, 1, SiGuiTheme.INK);
        String choice = sync == null ? "" : slot == 0 ? sync.primaryChoice() : sync.secondaryChoice();
        String effective = sync == null ? "" : slot == 0 ? sync.primaryKey() : sync.secondaryKey();
        String name = effective.isEmpty() ? Component.translatable("gui.mio_icif.equipment_console.burst_none").getString()
            : Component.translatable(burstNameKey(effective)).getString();
        // 0.1.11.230 (key consolidation): the frame core's arc discharge on this key
        if (NanoSuit.CORE_BURST.equals(choice))
            name = Component.translatable("gui.mio_icif.equipment_console.burst_core").getString();
        if (NanoSuit.SQUAD_FINISHER.equals(choice))   // 0.1.11.311 (P8)
            name = Component.translatable("gui.mio_icif.equipment_console.burst_finisher").getString();
        if (choice.isEmpty() && !effective.isEmpty()) name = name + " " + Component.translatable("gui.mio_icif.equipment_console.burst_auto").getString();
        String label = "\u25C0 " + CutText.fit(font, name, PW - 96) + " \u25B6";
        g.drawString(font, label, x + PW - 10 - font.width(label), ry + 1, SiGuiTheme.ACCENT, false);
    }

    private static String burstNameKey(String key) {
        var unit = UnitRef.byKey(key);
        if (unit == null) return key;
        // 0.1.10.0: a quantum action shows its action name (Force Field rather than Quantum Deflector)
        return QuantumActions.isAction(unit)
            ? QuantumActions.nameKey(unit) : unit.nameKey();
    }

    // ------------------------------------------------------------------ quantum core rows (0.1.10.0)

    private void drawQuantumSlots(GuiGraphics g, ItemStack stack, int x, int ry) {
        int used = SuitModules.installed(stack).units().size();
        int cap = SuitModules.capacity(stack);
        int bays = SuitModules.bayLevel(stack);
        small(g, Component.translatable("gui.mio_icif.equipment_console.quantum_slots", used, cap).getString(), x, ry + 3, SiGuiTheme.INK);
        int base = cap - bays;
        for (int i = 0; i < cap; i++) {
            int px = x + PW - 14 - (cap - 1 - i) * 8;
            boolean bay = i >= base;
            int on = bay ? 0xFFB98CFF : 0xFF7CFFB2, off = bay ? 0x50B98CFF : 0x407CFFB2;
            g.fill(px, ry + 3, px + 6, ry + 8, i < used ? on : off);
        }
        if (bays > 0) small(g, "+BAY", x + PW - 30 - cap * 8, ry + 3, 0xFFB98CFF);
    }

    private void drawQuantumCore(GuiGraphics g, int x, int ry) {
        var q = QuantumClient.sync();
        if (q == null || !q.online()) {
            small(g, Component.translatable("gui.mio_icif.equipment_console.quantum_offline").getString(), x, ry + 3, SiGuiTheme.DIM);
            return;
        }
        boolean dec = q.decoherent() > 0;
        small(g, Component.translatable(dec ? "gui.mio_icif.equipment_console.decoherent" : "gui.mio_icif.equipment_console.coherence").getString(),
            x, ry + 3, dec ? SiGuiTheme.BAD : SiGuiTheme.INK);
        SiGuiTheme.bar(g, x + 50, ry + 4, PW - 98, 4, q.coherence() / Math.max(1F, q.max()), dec ? 0xFFE04030 : 0xFF5CEBFF, dec ? 0xFFF07060 : 0xFFB98CFF);
        String v = Math.round(q.coherence()) + "/" + Math.round(q.max());
        small(g, v, x + PW - 10 - (int) (font.width(v) * 0.75F), ry + 3, q.max() > 100 ? 0xFFFFD27A : SiGuiTheme.ACCENT);
    }

    /** 0.1.10.1: links in use, the capacity and the compute bandwidth; a click opens the Entanglement Matrix. */
    private void drawQuantumLinks(GuiGraphics g, int x, int ry, boolean hot) {
        if (hot) g.fill(x - 2, ry - 1, x + PW - 8, ry + FEATURE_ROW - 2, 0x263A6EA5);
        var player = minecraft == null ? null : minecraft.player;
        if (player == null) return;
        int cap = QuantumLinks.capacity(player);
        int on = QuantumClient.activeLinks().size();
        int load = QuantumBandwidth.load(player);
        int budget = QuantumBandwidth.budget(player);
        small(g, Component.translatable("gui.mio_icif.equipment_console.links", on, cap).getString(), x, ry + 3, SiGuiTheme.INK);
        String qb = load + "/" + budget + " QB";
        small(g, qb, x + 52, ry + 3, load > budget ? SiGuiTheme.BAD : SiGuiTheme.DIM);
        // 0.1.10.4: compute core marker: CPU (working), CPU- (switched off), CPU! (no suit energy)
        var core = QuantumLinks.computeCoreState(player);
        if (core != QuantumLinks.CoreState.NONE) {
            boolean coreOn = core == QuantumLinks.CoreState.ACTIVE;
            int cores = QuantumLinks.activeComputeCores(player);
            String tag = coreOn ? (cores > 1 ? "CPU×" + cores : "CPU") : core == QuantumLinks.CoreState.OFF ? "CPU-" : "CPU!";
            small(g, tag, x + 52 + (int) (font.width(qb) * 0.75F) + 4, ry + 3, coreOn ? SiGuiTheme.ACCENT : SiGuiTheme.BAD);
        }
        String open = Component.translatable("gui.mio_icif.equipment_console.links_open").getString() + " \u25B6";
        g.drawString(font, open, x + PW - 10 - font.width(open), ry + 1, SiGuiTheme.ACCENT, false);
    }

    /** Cycles burst key {@code slot} through: automatic, each worn burst unit, nothing. */
    private void cycleBurst(int slot, int direction) {
        if (minecraft == null || minecraft.player == null) return;
        var sync = NanoClient.sync();
        List<String> options = new ArrayList<>();
        options.add("");
        for (var unit : NanoSuit.availableBursts(minecraft.player)) options.add(unit.key());
        // 0.1.11.230 (key consolidation): the core burst, with a propulsion core in the chestplate
        var chest = minecraft.player.getItemBySlot(EquipmentSlot.CHEST);
        if (FrameCores.core(chest) == FrameCore.PROPULSION)
            options.add(NanoSuit.CORE_BURST);
        options.add(NanoSuit.SQUAD_FINISHER);   // 0.1.11.311 (P8)
        options.add("-");
        String current = sync == null ? "" : slot == 0 ? sync.primaryChoice() : sync.secondaryChoice();
        int i = Math.max(0, options.indexOf(current));
        String next = options.get(Math.floorMod(i + direction, options.size()));
        NanoClient.assign(slot, next);
        sound(true);
    }

    private void drawSwitch(GuiGraphics g, int sx, int sy, boolean on) {
        g.fill(sx, sy, sx + 22, sy + 10, SiGuiTheme.OUTLINE);
        g.fill(sx + 1, sy + 1, sx + 21, sy + 9, on ? SiGuiTheme.GOOD : 0xFFB0B4B9);
        int knob = on ? sx + 12 : sx + 1;
        g.fillGradient(knob, sy + 1, knob + 9, sy + 9, 0xFFFFFFFF, 0xFFC8CCD0);
        g.fill(on ? sx + 3 : sx + 13, sy + 4, on ? sx + 8 : sx + 18, sy + 6, on ? SiGuiTheme.GOOD : SiGuiTheme.BAD);
    }

    private void renderTooltips(GuiGraphics g, int mouseX, int mouseY) {
        for (int i = 0; i < TAB_COUNT; i++) {
            if (in(mouseX, mouseY, tabX(i), top + 4, TAB_W, TAB_H)) {
                g.renderComponentTooltip(font, List.of(Component.translatable("gui.mio_icif.equipment_console.tab." + TAB_KEYS[i]),
                    Component.translatable("gui.mio_icif.equipment_console.tab." + TAB_KEYS[i] + ".tip").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
                return;
            }
        }
        if (tab == TAB_ENERGY) { energyTooltips(g, mouseX, mouseY); return; }
        if (tab == TAB_ARMORY) { armoryTooltips(g, mouseX, mouseY); return; }
        if (tab == TAB_APPEARANCE) return;
        ItemStack stack = current();
        if (stack.isEmpty()) return;
        // tool mode details / tuning hints
        Row hover = rowAt(mouseX, mouseY);
        if (hover != null && hover.kind() == Kind.MODE && stack.getItem() instanceof IToolModeProvider tool) {
            List<Component> lines = new ArrayList<>();
            lines.add(tool.toolModes(stack).get(hover.index()).copy().withStyle(ChatFormatting.AQUA));
            for (Component c : tool.toolModeDetails(stack, hover.index())) lines.add(c.copy().withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.mio_icif.equipment_console.click_select").withStyle(ChatFormatting.DARK_GRAY));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
            return;
        }
        if (hover != null && hover.kind() == Kind.TUNE && draggingTune < 0) {
            ITunableItem.Spec spec = (ITunableItem.Spec) hover.ref();
            List<Component> lines = new ArrayList<>();
            lines.add(spec.label().copy().withStyle(ChatFormatting.AQUA));
            for (var seq : font.getSplitter().splitLines(spec.hint(), 200, Style.EMPTY))
                lines.add(Component.literal(seq.getString()).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.mio_icif.equipment_console.tuning_tip").withStyle(ChatFormatting.DARK_GRAY));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
            return;
        }
        for (int i = 0; i < 4; i++) {
            if (priorityButtons[i].visible && priorityButtons[i].isHovered()) {
                g.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.mio_icif.equipment_console.allocation"),
                    Component.translatable("gui.mio_icif.equipment_console.priority_tip." + PRIORITY_KEYS[i]).withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
                return;
            }
        }
        for (int i = rackStart; i < Math.min(entries.size(), rackStart + RACK_ROWS); i++) {
            int x = left + LIST_X + 1, y = top + LIST_Y + 1 + (i - rackStart) * ROW_H;
            if (in(mouseX, mouseY, x + 4, y + 2, 16, 16) && !entries.get(i).stack().isEmpty()) {
                g.renderTooltip(font, entries.get(i).stack(), mouseX, mouseY);
                return;
            }
        }
    }

    private void small(GuiGraphics g, String text, int x, int y, int color) {
        SmallText.draw(g, font, text, x, y, 0.75F, color);
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ------------------------------------------------------------------ input
    @Override
    public void spots(Pointer.Spots out) {
        out.widgets(this);
        for (int i = 0; i < TAB_COUNT; i++) out.add(tabX(i), top + 4, TAB_W, TAB_H);
        switch (tab) {
            case TAB_EQUIP -> {
                for (int i = rackStart; i < Math.min(entries.size(), rackStart + RACK_ROWS); i++)
                    out.add(left + LIST_X + 1, top + LIST_Y + 1 + (i - rackStart) * ROW_H, LIST_W - 2, ROW_H);
                List<Row> rows = rows(current());
                for (int i = featureScroll; i < Math.min(rows.size(), featureScroll + FEATURE_ROWS); i++) {
                    Row row = rows.get(i);
                    int x = left + PX + 2, y = top + FEATURE_Y + (i - featureScroll) * FEATURE_ROW - 1;
                    switch (row.kind()) {
                        case FEATURE, MODE, QLINKS -> out.add(x, y, PW - 6, FEATURE_ROW);
                        case BURST, ORE_FILTER -> out.add(x + PW - 32, y, 20, FEATURE_ROW);   // the right half: the next choice
                        case TUNE -> {   // on the slider's own place: a press there changes nothing, Page Up and Page Down step it
                            ITunableItem.Spec spec = (ITunableItem.Spec) row.ref();
                            float part = (ITunableItem.get(current(), spec) - spec.min()) / (float) Math.max(1, spec.max() - spec.min());
                            out.add(x + 2 + TUNE_TRACK_X + 1 + Math.round(part * (TUNE_TRACK_W - 2)), y, 0, FEATURE_ROW);
                        }
                        default -> { }
                    }
                }
            }
            case TAB_ARMORY -> armorySpots(out);
            case TAB_APPEARANCE -> appearanceSpots(out);
            default -> { }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && preview.click(mouseX, mouseY, previewBox())) return true;
        if (button == 0) {
            for (int i = 0; i < TAB_COUNT; i++) {
                if (in(mouseX, mouseY, tabX(i), top + 4, TAB_W, TAB_H)) {
                    if (tab != i) { tab = i; refreshTimer = 0; armoryScroll = 0; sound(false); }
                    return true;
                }
            }
        }
        // 0.1.11.446: the buttons first; on the other pages "HUD layout" was drawn but did nothing
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (tab == TAB_ARMORY) return button == 0 && armoryClick(mouseX, mouseY);
        if (tab == TAB_APPEARANCE) return button == 0 && appearanceClick(mouseX, mouseY);
        if (tab == TAB_ENERGY) return false;
        if (button != 0) return false;
        for (int i = rackStart; i < Math.min(entries.size(), rackStart + RACK_ROWS); i++) {
            int x = left + LIST_X + 1, y = top + LIST_Y + 1 + (i - rackStart) * ROW_H;
            if (in(mouseX, mouseY, x, y, LIST_W - 2, ROW_H)) {
                if (selected != i) { selected = i; featureScroll = 0; sound(false); }
                return true;
            }
        }
        ItemStack stack = current();
        if (stack.isEmpty()) return false;
        Entry entry = entries.get(selected);
        Row row = rowAt(mouseX, mouseY);
        if (row == null) return false;
        switch (row.kind()) {
            case FEATURE -> { toggleFeature(entry, (ArmorFeatureInfo) row.ref()); return true; }
            case MODE -> { selectMode(entry, row.index()); return true; }
            case TUNE -> { draggingTune = row.index(); setTuneFromMouse(row, mouseX); return true; }
            case BURST -> { cycleBurst(row.index(), mouseX < left + PX + 4 + PW / 2 + 10 ? -1 : 1); return true; }
            case ORE_FILTER -> {
                OreScanner.cycleFilter(mouseX < left + PX + 4 + PW / 2 + 10 ? -1 : 1);
                sound(true);
                return true;
            }
            case QLINKS -> {
                sound(false);
                if (minecraft != null) minecraft.setScreen(new EntanglementScreen(this));
                return true;
            }
            default -> { return false; }
        }
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (preview.drag(dragX)) return true;
        if (paletteDrag >= 0) { paletteSlider(mouseX); return true; }
        if (draggingTune >= 0) {
            for (Row row : rows(current())) if (row.kind() == Kind.TUNE && row.index() == draggingTune) setTuneFromMouse(row, mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        preview.release();
        draggingTune = -1;
        if (paletteDrag >= 0) { paletteDrag = -1; paletteSend(false); }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (preview.scroll(mouseX, mouseY, scrollY, previewBox())) return true;
        if (tab == TAB_ARMORY) {
            armoryScroll = Math.max(0, armoryScroll - (int) Math.signum(scrollY));
            return true;
        }
        if (tab != TAB_EQUIP) return false;
        Row row = rowAt(mouseX, mouseY);
        if (row != null && row.kind() == Kind.TUNE && mouseX >= left + PX + 4 + TUNE_TRACK_X - 4) {   // wheel over a slider steps it
            ITunableItem.Spec spec = (ITunableItem.Spec) row.ref();
            Entry entry = entries.get(selected);
            setTune(entry, row.index(), spec, ITunableItem.get(entry.stack(), spec) + (int) Math.signum(scrollY) * spec.step());
            return true;
        }
        if (in(mouseX, mouseY, left + PX, top + FEATURE_Y, PW, FEATURE_ROWS * FEATURE_ROW)) {
            featureScroll = Math.max(0, featureScroll - (int) Math.signum(scrollY));
            return true;
        }
        if (in(mouseX, mouseY, left + LIST_X, top + LIST_Y, LIST_W, Math.min(entries.size(), RACK_ROWS) * ROW_H)) {
            selected = Mth.clamp(selected - (int) Math.signum(scrollY), 0, Math.max(0, entries.size() - 1));
            featureScroll = 0;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void removed() {
        super.removed();
        Recall.keep("console.page", tab);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256 || (minecraft != null && minecraft.options.keyInventory.matches(keyCode, scanCode))) {
            onClose();
            return true;
        }
        if (keyCode == 258) {   // tab: next section
            tab = (tab + 1) % TAB_COUNT;
            refreshTimer = 0;
            sound(false);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ================================================================== section tabs
    private int tabX(int i) {
        return left + W - 7 - (TAB_COUNT - i) * (TAB_W + 2);
    }

    private void renderTabs(GuiGraphics g, int mouseX, int mouseY) {
        for (int i = 0; i < TAB_COUNT; i++) {
            int x = tabX(i), y = top + 4;
            boolean on = tab == i, hot = in(mouseX, mouseY, x, y, TAB_W, TAB_H);
            g.fill(x, y, x + TAB_W, y + TAB_H, SiGuiTheme.OUTLINE);
            if (on) {
                g.fill(x + 1, y + 1, x + TAB_W - 1, y + TAB_H - 1, DspUi.BG);
                g.fill(x + 1, y + TAB_H - 2, x + TAB_W - 1, y + TAB_H - 1, DspUi.CYAN);
            } else {
                g.fillGradient(x + 1, y + 1, x + TAB_W - 1, y + TAB_H - 1, hot ? 0xFFF3F8FC : 0xFFE6E9EC, hot ? 0xFFC9DCEE : 0xFFC4C8CD);
            }
            // pictogram: rack / bolt / suit
            int ix = x + 4, iy = y + 3, c = on ? DspUi.CYAN : 0xFF4A5560;
            switch (i) {
                case 0 -> { g.fill(ix, iy, ix + 2, iy + 7, c); g.fill(ix + 3, iy, ix + 5, iy + 7, c); g.fill(ix + 6, iy, ix + 8, iy + 7, c); }
                case 1 -> { g.fill(ix + 4, iy, ix + 6, iy + 3, c); g.fill(ix + 2, iy + 3, ix + 7, iy + 4, c); g.fill(ix + 2, iy + 4, ix + 4, iy + 7, c); }
                case 3 -> { g.fill(ix, iy, ix + 3, iy + 3, c); g.fill(ix + 5, iy, ix + 8, iy + 3, c); g.fill(ix, iy + 4, ix + 3, iy + 7, c); g.renderOutline(ix + 5, iy + 4, 3, 3, c); }
                default -> { g.fill(ix + 2, iy, ix + 6, iy + 2, c); g.fill(ix, iy + 2, ix + 8, iy + 5, c); g.fill(ix + 1, iy + 5, ix + 3, iy + 7, c); g.fill(ix + 5, iy + 5, ix + 7, iy + 7, c); }
            }
            CutText.draw(g, font, Component.translatable("gui.mio_icif.equipment_console.tab." + TAB_KEYS[i]).getString(), x + 14, y + 4, TAB_W - 16, 0.75F, on ? DspUi.TEXT : SiGuiTheme.INK);
        }
    }

    // ================================================================== ENERGY: DSP-style statistics
    private static final int EX = 7, EY = 18, EW = 286, EH = H - 18 - 7;

    private void renderEnergy(GuiGraphics g, int mouseX, int mouseY) {
        int x0 = left + EX, y0 = top + EY;
        DspUi.screen(g, x0, y0, EW, EH);
        double income = EquipmentEnergyMonitor.income(), drain = EquipmentEnergyMonitor.drain(), netRate = income - drain;
        long stored = EquipmentEnergyMonitor.stored(), cap = EquipmentEnergyMonitor.capacity();
        double peak = Math.max(1, Math.max(income, drain));
        String eus = " EU/t";   // 0.1.11.446: as everywhere else; the monitor counts per second
        // ---- KPI tiles
        kpi(g, x0 + 4, y0 + 4, "income", Quantity.compact(income / 20), eus, DspUi.GREEN, (float) (income / peak));
        kpi(g, x0 + 74, y0 + 4, "drain", Quantity.compact(drain / 20), eus, DspUi.ORANGE, (float) (drain / peak));
        kpi(g, x0 + 144, y0 + 4, "net", (netRate >= 0 ? "+" : "") + Quantity.compact(netRate / 20), eus, netRate >= 0 ? DspUi.CYAN : DspUi.RED,
            (float) (0.5 + 0.5 * Mth.clamp(netRate / peak, -1, 1)));
        double eta = EquipmentEnergyMonitor.depletionSeconds();
        boolean draining = Double.isFinite(eta);
        double full = EquipmentEnergyMonitor.fullSeconds();
        String etaKey = draining ? "depletion" : Double.isFinite(full) ? "full" : "steady";
        int etaColor = !draining ? DspUi.GREEN : eta < 60 ? DspUi.RED : eta < 600 ? DspUi.ORANGE : DspUi.TEXT;
        String etaValue = draining ? Quantity.duration(eta) : Double.isFinite(full) ? Quantity.duration(full) : "∞";
        kpi(g, x0 + 214, y0 + 4, etaKey, etaValue, "", etaColor, cap > 0 ? (float) stored / cap : 0);
        if (draining && eta < 60 && (System.currentTimeMillis() / 400) % 2 == 0) g.renderOutline(x0 + 214, y0 + 4, 68, 36, DspUi.RED);

        // ---- trend (60 s): income / drain areas, stored charge line
        int cx = x0 + 4, cy = y0 + 46, cw = 152, ch = 58;
        g.fill(cx, cy, cx + cw, cy + ch, 0x40000000);
        DspUi.small(g, font, Component.translatable("gui.mio_icif.energy_stats.trend").getString(), cx + 2, cy + 2, DspUi.CYAN_DIM);
        float[] in = EquipmentEnergyMonitor.incomeHistory(), out = EquipmentEnergyMonitor.drainHistory(), st = EquipmentEnergyMonitor.storedHistory();
        if (in.length > 1) {
            float max = 1;
            for (int i = 0; i < in.length; i++) max = Math.max(max, Math.max(in[i], out[i]));
            int gx = cx + cw - Math.round(cw * in.length / (float) EquipmentEnergyMonitor.HISTORY);
            int gw = cx + cw - gx;
            DspUi.area(g, gx, cy + 10, gw, ch - 12, in, max * 1.1F, DspUi.GREEN);
            DspUi.area(g, gx, cy + 10, gw, ch - 12, out, max * 1.1F, DspUi.ORANGE);
            DspUi.line(g, gx, cy + 10, gw, ch - 12, st, Math.max(1, cap), DspUi.CYAN);
            String peakLabel = Quantity.compact(max / 20) + eus;
            DspUi.small(g, font, peakLabel, cx + cw - 2 - DspUi.smallWidth(font, peakLabel), cy + 2, DspUi.TEXT_DIM);
        } else {
            DspUi.small(g, font, Component.translatable("gui.mio_icif.energy_stats.sampling").getString(), cx + 30, cy + 26, DspUi.TEXT_DIM);
        }
        legend(g, cx + 2, cy + ch + 2, DspUi.GREEN, "income");
        legend(g, cx + 50, cy + ch + 2, DspUi.ORANGE, "drain");
        legend(g, cx + 96, cy + ch + 2, DspUi.CYAN, "charge");

        // ---- biggest drain source
        var ranking = EquipmentEnergyMonitor.ranking();
        EquipmentEnergyMonitor.Source top = null;
        for (var src : ranking) {
            if (src.drainPerSecond() <= 0) break;
            if (!MioIcifAPI.instance().getItemAPI().isBattery(src.stack())) { top = src; break; }
            if (top == null) top = src;
        }
        int bx = x0 + 4, by = y0 + 116, bw = 152, bh = EH - 120;
        g.fill(bx, by, bx + bw, by + bh, 0x40000000);
        g.fill(bx, by, bx + 2, by + bh, DspUi.ORANGE);
        DspUi.small(g, font, Component.translatable("gui.mio_icif.energy_stats.top_drain").getString(), bx + 5, by + 3, DspUi.ORANGE);
        if (top == null) {
            DspUi.small(g, font, Component.translatable("gui.mio_icif.energy_stats.no_drain").getString(), bx + 5, by + 18, DspUi.TEXT_DIM);
        } else {
            g.renderItem(top.stack(), bx + 5, by + 12);
            CutText.draw(g, font, top.stack().getHoverName().getString(), bx + 24, by + 12, bw - 28, 1, DspUi.TEXT);
            String rate = "-" + Quantity.compact(top.drainPerSecond() / 20) + eus + "  " + Math.round(100 * top.drainPerSecond() / Math.max(1e-6, drain)) + "%";
            DspUi.small(g, font, rate, bx + 24, by + 22, DspUi.ORANGE);
            List<String> feats = activeFeatures(top.stack());
            String f = feats.isEmpty() ? Component.translatable("gui.mio_icif.energy_stats.passive").getString() : String.join(" · ", feats);
            int ly = by + 32;
            for (var line : font.getSplitter().splitLines(f, (int) ((bw - 10) / 0.75F), Style.EMPTY)) {
                if (ly > by + bh - 7) break;
                DspUi.small(g, font, line.getString(), bx + 5, ly, DspUi.TEXT_DIM);
                ly += 7;
            }
            long[] en = EquipmentEnergyMonitor.energy(top.stack());
            if (top.drainPerSecond() > top.incomePerSecond()) {
                String own = Component.translatable("gui.mio_icif.energy_stats.item_eta",
                    Quantity.duration(en[0] / (top.drainPerSecond() - top.incomePerSecond()))).getString();
                DspUi.small(g, font, own, bx + bw - 4 - DspUi.smallWidth(font, own), by + 3, DspUi.TEXT);
            }
        }

        // ---- drain ranking (worst first)
        int rx = x0 + 160, ry = y0 + 46, rw = EW - 164, rh = EH - 50;
        g.fill(rx, ry, rx + rw, ry + rh, 0x40000000);
        DspUi.small(g, font, Component.translatable("gui.mio_icif.energy_stats.ranking").getString(), rx + 3, ry + 2, DspUi.CYAN_DIM);
        double maxDrain = 1e-6;
        for (var src : ranking) maxDrain = Math.max(maxDrain, src.drainPerSecond());
        int row = 0;
        for (var src : ranking) {
            int yy = ry + 11 + row * 14;
            if (yy + 13 > ry + rh) break;
            boolean idle = src.drainPerSecond() <= 0;
            g.pose().pushPose();
            g.pose().translate(rx + 2, yy, 0);
            g.pose().scale(0.75F, 0.75F, 1);
            g.renderItem(src.stack(), 0, 0);
            g.pose().popPose();
            CutText.draw(g, font, src.stack().getHoverName().getString(), rx + 16, yy + 1, rw - 54, 0.75F, idle ? DspUi.TEXT_DIM : DspUi.TEXT);
            String v = idle ? (src.incomePerSecond() > 0 ? "+" + Quantity.compact(src.incomePerSecond() / 20) : "0") : "-" + Quantity.compact(src.drainPerSecond() / 20);
            DspUi.small(g, font, v, rx + rw - 3 - DspUi.smallWidth(font, v), yy + 1, idle ? (src.incomePerSecond() > 0 ? DspUi.GREEN : DspUi.TEXT_DIM) : DspUi.ORANGE);
            DspUi.meter(g, rx + 16, yy + 8, rw - 20, 2, (float) (src.drainPerSecond() / maxDrain), row == 0 && !idle ? DspUi.RED : DspUi.ORANGE);
            row++;
        }
        if (ranking.isEmpty()) DspUi.small(g, font, Component.translatable("gui.mio_icif.energy_stats.no_items").getString(), rx + 4, ry + 16, DspUi.TEXT_DIM);
    }

    private void kpi(GuiGraphics g, int x, int y, String key, String value, String unit, int color, float fraction) {
        g.fill(x, y, x + 68, y + 36, 0x40000000);
        g.fill(x, y, x + 68, y + 1, (color & 0x00FFFFFF) | 0x90000000);
        DspUi.small(g, font, Component.translatable("gui.mio_icif.energy_stats." + key).getString(), x + 3, y + 3, DspUi.TEXT_DIM);
        g.drawString(font, value, x + 3, y + 12, color, false);
        if (!unit.isEmpty()) DspUi.small(g, font, unit.strip(), x + 5 + font.width(value), y + 14, DspUi.TEXT_DIM);
        DspUi.meter(g, x + 3, y + 26, 62, 3, fraction, color);
    }

    private void legend(GuiGraphics g, int x, int y, int color, String key) {
        g.fill(x, y + 2, x + 5, y + 4, color);
        DspUi.small(g, font, Component.translatable("gui.mio_icif.energy_stats." + key).getString(), x + 7, y, DspUi.TEXT_DIM);
    }

    private static List<String> activeFeatures(ItemStack stack) {
        List<String> out = new ArrayList<>();
        for (ArmorFeatureInfo info : ArmorFeatures.features(stack)) {
            if (info.isMode()) continue;
            if (ArmorFeatures.isEnabled(stack, info.featureKey())) out.add(Component.translatable(info.featureNameKey()).getString());
        }
        return out;
    }

    private void energyTooltips(GuiGraphics g, int mouseX, int mouseY) {
        int x0 = left + EX, y0 = top + EY;
        String[] keys = {"income", "drain", "net", "eta"};
        for (int i = 0; i < 4; i++) {
            if (in(mouseX, mouseY, x0 + 4 + i * 70, y0 + 4, 68, 36)) {
                g.renderComponentTooltip(font, List.of(Component.translatable("gui.mio_icif.energy_stats." + keys[i] + ".tip").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
                return;
            }
        }
        int rx = x0 + 160, ry = y0 + 46;
        var ranking = EquipmentEnergyMonitor.ranking();
        for (int row = 0; row < ranking.size(); row++) {
            if (in(mouseX, mouseY, rx, ry + 11 + row * 14, EW - 164, 14)) {
                var src = ranking.get(row);
                List<Component> lines = new ArrayList<>();
                lines.add(src.stack().getHoverName().copy().withStyle(ChatFormatting.AQUA));
                lines.add(Component.translatable("gui.mio_icif.energy_stats.row", Quantity.compact(src.drainPerSecond() / 20), Quantity.compact(src.incomePerSecond() / 20),
                    String.format(Locale.ROOT, "%,d / %,d", src.stored(), src.capacity())).withStyle(ChatFormatting.GRAY));
                for (String f : activeFeatures(src.stack())) lines.add(Component.literal(" • " + f).withStyle(ChatFormatting.DARK_AQUA));
                g.renderComponentTooltip(font, lines, mouseX, mouseY);
                return;
            }
        }
    }

    // ================================================================== ARMORY: one card per suit (0.1.11.315)
    // 0.1.11.315: the page is a list of suit cards whose buttons follow the suit's state (home: wear, deploy, companion and
    // the fill-in switch; out: recall; shot down: deploy greyed with the repair time). The old wear / Wingman / companion
    // switch and the second list of Wingmen are gone; what the player wears is one row at the top with the return button.
    // One colour, one meaning (ConsoleUi): cyan main action or chosen option, grey-blue other actions, amber a missing
    // condition, grey unavailable, gold the rank.
    private static final int CARD_H = 26, SQUAD_H = 34, LINE_H = 12, SHOW_H = 20;
    // kind: 1 suit card, 2 projectors header, 3 projector, 4 no-projector line, 5 squad strip, 6 Wingman without a card,
    //       7 empty suits line
    private record ARow(int kind, int index, int h) { }
    private record Placed(ARow row, int y) { }
    // the buttons of a card
    private static final int B_WEAR = 0, B_DEPLOY = 1, B_COMPANION = 2, B_REINFORCE = 3, B_RECALL = 4;
    private record CardButton(int act, int x, int w) { }

    private List<ARow> armoryRows(ArmoryConsoleSyncPacket data) {
        List<ARow> rows = new ArrayList<>();
        var snap = data.snapshot();
        boolean ok = snap != null && snap.status() == ArmorySnapshot.OK;
        int empty = 0;
        if (ok) {
            for (int s = 0; s < snap.suits().size(); s++) {
                if (snap.pieces(s) == 0 && !snap.deployed(s)) { empty++; continue; }
                rows.add(new ARow(1, s, CARD_H));
            }
        }
        // Wingmen whose suit has no card (a suit slot that is gone, or the Armory is not ready)
        for (int i = 0; i < data.wingmen().size(); i++) {
            int set = data.wingmen().get(i).set();
            if (!ok || set < 0 || set >= snap.suits().size()) rows.add(new ARow(6, i, SHOW_H));
        }
        if (empty > 0) rows.add(new ARow(7, empty, LINE_H));
        rows.add(new ARow(5, 0, SQUAD_H));
        if (data.showcases().isEmpty()) rows.add(new ARow(4, 0, LINE_H));
        else {
            rows.add(new ARow(2, 0, LINE_H));
            for (int i = 0; i < data.showcases().size(); i++) rows.add(new ARow(3, i, SHOW_H));
        }
        return rows;
    }

    private int listTop() { return top + EY + 42; }
    private int listBottom() { return top + EY + EH - 10; }

    /** The rows on screen from the scroll position, with their top edges; clamps the scroll so the end of the list fits. */
    private List<Placed> placedRows(ArmoryConsoleSyncPacket data) {
        List<ARow> rows = armoryRows(data);
        int room = listBottom() - listTop(), maxScroll = rows.size(), sum = 0;
        while (maxScroll > 0 && sum + rows.get(maxScroll - 1).h() <= room) sum += rows.get(--maxScroll).h();
        armoryScroll = Mth.clamp(armoryScroll, 0, maxScroll);
        List<Placed> out = new ArrayList<>();
        int y = listTop();
        for (int i = armoryScroll; i < rows.size() && y + rows.get(i).h() <= listBottom(); i++) {
            out.add(new Placed(rows.get(i), y));
            y += rows.get(i).h();
        }
        return out;
    }

    private boolean scrollable(ArmoryConsoleSyncPacket data) {
        int sum = 0;
        for (ARow r : armoryRows(data)) sum += r.h();
        return sum > listBottom() - listTop();
    }

    @org.jetbrains.annotations.Nullable
    private static WingmanService.View wingmanOf(ArmoryConsoleSyncPacket data, int set) {
        for (var w : data.wingmen()) if (w.set() == set) return w;
        return null;
    }

    private int cardX() { return left + EX + 4; }
    private int cardW() { return EW - 8 - 3; }

    /** The buttons of the card of {@code set}, right-aligned on the card. */
    private List<CardButton> cardButtons(ArmorySnapshot snap, int set) {
        int r = cardX() + cardW() - 3;
        if (snap.deployed(set)) return List.of(new CardButton(B_RECALL, r - 30, 30));
        return List.of(new CardButton(B_REINFORCE, r - 110, 22), new CardButton(B_WEAR, r - 86, 26),
            new CardButton(B_DEPLOY, r - 58, 30), new CardButton(B_COMPANION, r - 26, 26));
    }

    private void renderArmory(GuiGraphics g, int mouseX, int mouseY) {
        int x0 = left + EX, y0 = top + EY;
        DspUi.screen(g, x0, y0, EW, EH);
        var data = ArmoryConsoleSyncPacket.latest();
        if (data == null) {
            DspUi.small(g, font, Component.translatable("gui.mio_icif.armory_console.connecting").getString(), x0 + 8, y0 + 10, DspUi.TEXT_DIM);
            return;
        }
        if (!data.hasRemote() || data.snapshot() == null) {
            String key = data.hasRemote() ? "gui.mio_icif.armory_console.unpaired" : "gui.mio_icif.armory_console.no_remote";
            int ly = y0 + 12;
            for (var line : font.getSplitter().splitLines(Component.translatable(key).getString(), EW - 16, Style.EMPTY)) {
                g.drawString(font, line.getString(), x0 + 8, ly, DspUi.ORANGE, false);
                ly += 10;
            }
            ly += 4;
            for (var line : font.getSplitter().splitLines(Component.translatable("gui.mio_icif.armory_console.howto").getString(), (int) ((EW - 16) / 0.75F), Style.EMPTY)) {
                DspUi.small(g, font, line.getString(), x0 + 8, ly, DspUi.TEXT_DIM);
                ly += 8;
            }
            return;
        }
        var snap = data.snapshot();
        // ---- header: link and status on the left, the Armory's charge on the right
        String where = snap.armory().pos().toShortString() + "  " + snap.armory().dimension().location().getPath();
        CutText.draw(g, font, Component.translatable("gui.mio_icif.armory_console.linked", where).getString(), x0 + 5, y0 + 4, 170, 0.75F, DspUi.CYAN);
        String status = Component.translatable("gui.mio_icif.armory_console.status." + snap.status()).getString() + (snap.busy() ? " · " + Component.translatable("gui.mio_icif.armory_console.busy").getString() : "");
        DspUi.small(g, font, status, x0 + 5, y0 + 12, snap.status() == 0 ? (snap.busy() ? DspUi.ORANGE : DspUi.GREEN) : DspUi.RED);
        String charge = Quantity.compact(snap.energy()) + " / " + Quantity.compact(snap.capacity()) + " EU";
        DspUi.meter(g, x0 + EW - 72, y0 + 5, 66, 3, snap.capacity() > 0 ? (float) snap.energy() / snap.capacity() : 0, DspUi.CYAN);
        DspUi.small(g, font, charge, x0 + EW - 6 - DspUi.smallWidth(font, charge), y0 + 12, DspUi.TEXT_DIM);

        // ---- what you wear, and the return button
        int wy = y0 + 22;
        DspUi.small(g, font, Component.translatable("gui.mio_icif.armory_console.worn").getString(), x0 + 6, wy + 4, DspUi.TEXT_DIM);
        List<ItemStack> worn = wornArmor();
        boolean wearing = worn.stream().anyMatch(s -> !s.isEmpty());
        if (wearing) miniIcons(g, worn, x0 + 34, wy + 2, false);
        else DspUi.small(g, font, Component.translatable("gui.mio_icif.armory_console.worn.none").getString(), x0 + 34, wy + 4, ConsoleUi.OFF);
        int rbx = x0 + EW - 46;
        ConsoleUi.button(g, font, rbx, wy, 40, 13, Component.translatable("gui.mio_icif.armory_console.return").getString(),
            in(mouseX, mouseY, rbx, wy, 40, 13), ConsoleUi.NORMAL, snap.status() == 0 && wearing);
        g.fill(x0 + 5, y0 + 38, x0 + EW - 5, y0 + 39, DspUi.FRAME);

        // ---- the list
        for (Placed p : placedRows(data)) {
            ARow r = p.row();
            int yy = p.y();
            switch (r.kind()) {
                case 1 -> renderCard(g, data, r.index(), yy, mouseX, mouseY);
                case 6 -> renderLoneWingman(g, data, data.wingmen().get(r.index()), yy, mouseX, mouseY);
                case 7 -> DspUi.small(g, font, Component.translatable("gui.mio_icif.armory_console.empty_slots", r.index()).getString(), x0 + 6, yy + 3, ConsoleUi.OFF);
                case 5 -> renderSquad(g, data, yy, mouseX, mouseY);
                case 2 -> {
                    String head = Component.translatable("gui.mio_icif.armory_console.showcases").getString();
                    DspUi.small(g, font, head, x0 + 6, yy + 3, DspUi.CYAN);
                    g.fill(x0 + 9 + DspUi.smallWidth(font, head), yy + 6, x0 + EW - 6, yy + 7, DspUi.FRAME);
                }
                case 4 -> {
                    String line = Component.translatable("gui.mio_icif.armory_console.no_showcases",
                        ArmoryRemoteService.PLAYER_RANGE, ArmoryRemoteService.ARMORY_RANGE).getString();
                    CutText.draw(g, font, line, x0 + 6, yy + 3, EW - 14, 0.75F, ConsoleUi.OFF);
                }
                case 3 -> {
                    var view = data.showcases().get(r.index());
                    int cx = cardX(), cw = cardW();
                    cardBox(g, cx, yy, cw, SHOW_H - 2, in(mouseX, mouseY, cx, yy, cw, SHOW_H - 2));
                    String label = view.label().isEmpty() ? Component.translatable("gui.mio_icif.armory_console.showcase").getString() : view.label();
                    CutText.draw(g, font, label, cx + 4, yy + 2, 88, 1, DspUi.TEXT);
                    double dist = minecraft != null && minecraft.player != null ? Math.sqrt(view.pos().distToCenterSqr(minecraft.player.position())) : 0;
                    DspUi.small(g, font, view.pos().toShortString() + "  " + Math.round(dist) + "m", cx + 4, yy + 11, DspUi.TEXT_DIM);
                    miniIcons(g, view.items(), cx + 96, yy + 4, true);
                    int bx = cx + cw - 3 - 36;
                    ConsoleUi.button(g, font, bx, yy + 3, 36, 12, Component.translatable("gui.mio_icif.armory_console.exchange").getString(),
                        in(mouseX, mouseY, bx, yy + 3, 36, 12), ConsoleUi.NORMAL, !snap.busy());
                }
                default -> { }
            }
        }
        if (scrollable(data)) {
            List<ARow> rows = armoryRows(data);
            int ly = listTop(), barH = listBottom() - ly, knob = Math.max(8, barH * 4 / Math.max(4, rows.size()));
            int ky = ly + (barH - knob) * armoryScroll / Math.max(1, rows.size() - 1);
            g.fill(x0 + EW - 4, ly, x0 + EW - 3, ly + barH, DspUi.FRAME);
            g.fill(x0 + EW - 4, ky, x0 + EW - 3, ky + knob, DspUi.CYAN_DIM);
        }
        String msg = data.message().getString();
        if (!msg.isEmpty()) CutText.draw(g, font, msg, x0 + 5, y0 + EH - 8, EW - 10, 0.75F, DspUi.TEXT);
    }

    private void cardBox(GuiGraphics g, int x, int y, int w, int h, boolean hot) {
        g.fill(x, y, x + w, y + h, 0xFF0F2430);
        g.renderOutline(x, y, w, h, hot ? 0xFF3D7F92 : 0xFF1F3B4A);
    }

    private void renderCard(GuiGraphics g, ArmoryConsoleSyncPacket data, int set, int y, int mouseX, int mouseY) {
        var snap = data.snapshot();
        int x = cardX(), w = cardW(), h = CARD_H - 2;
        cardBox(g, x, y, w, h, in(mouseX, mouseY, x, y, w, h));
        boolean out = snap.deployed(set);
        var wing = out ? wingmanOf(data, set) : null;
        // name and rank
        // state
        String state;
        int color;
        int repair = snap.repairLeft(set);
        if (out && wing != null && wing.unloaded()) {
            state = SquadClient.lastSeenText(wing.where());
            color = ConsoleUi.WARN;
        } else if (out && wing != null && wing.state() != 0) {
            state = Component.translatable("gui.mio_icif.wingman.state." + wing.state()).getString();
            color = ConsoleUi.MAIN;
        } else if (out) {
            String what = Component.translatable("gui.mio_icif.armory_console.deployed").getString();
            if (wing != null) {
                what += " · " + Component.translatable(WingmanMode.byId(wing.mode()).key()).getString();
                String leftText = SquadClient.enduranceText(wing.endurance());
                if (!leftText.isEmpty()) what = Component.translatable("gui.mio_icif.wingman.endurance", what, leftText).getString();
            }
            state = what;
            color = wing != null && wing.endurance() >= 0 && wing.endurance() < 60 ? ConsoleUi.DANGER : DspUi.GREEN;
        } else if (repair > 0) {
            state = Component.translatable("gui.mio_icif.armory_console.repairing", Quantity.duration((repair + 19) / 20)).getString();
            color = ConsoleUi.WARN;
        } else {
            state = Component.translatable("gui.mio_icif.armory_console.home", snap.pieces(set)).getString();
            color = ConsoleUi.NORMAL;
        }
        int stateW = CutText.draw(g, font, state, x + 4, y + 14, 88, 0.75F, color);
        // the rank in gold after the name, or after the state when a long name needs the room
        String rankText = Component.translatable(WingmanRank.key(WingmanRank.of(snap.career(set, WingmanRank.KILL)))).getString();
        int rankW = DspUi.smallWidth(font, rankText);
        int nameW = CutText.draw(g, font, snap.names().get(set), x + 4, y + 3, 88, 1, DspUi.TEXT);
        if (nameW + 3 + rankW <= 88) DspUi.small(g, font, rankText, x + 7 + nameW, y + 4, 0xFFE8C35A);
        else if (stateW + 4 + rankW <= 88) DspUi.small(g, font, rankText, x + 8 + stateW, y + 14, 0xFFE8C35A);
        // pieces, and the Wingman's health and charge
        List<ItemStack> items = out && wing != null ? wing.items() : snap.suits().get(set);
        miniIcons(g, items, x + 96, y + 3, true);
        if (out && wing != null && !wing.unloaded()) {
            DspUi.meter(g, x + 96, y + 16, 64, 2, wing.health(), wing.health() > 0.35F ? DspUi.GREEN : ConsoleUi.DANGER);
            if (wing.energy() >= 0) DspUi.meter(g, x + 96, y + 19, 64, 2, wing.energy(), DspUi.CYAN);
        }
        // buttons
        for (CardButton b : cardButtons(snap, set)) {
            int by = y + 6;
            boolean hot = in(mouseX, mouseY, b.x(), by, b.w(), 13);
            switch (b.act()) {
                case B_REINFORCE -> ConsoleUi.button(g, font, b.x(), by, b.w(), 13, Component.translatable("gui.mio_icif.armory_console.card.reinforce").getString(),
                    hot, snap.reinforce(set) ? ConsoleUi.MAIN : ConsoleUi.NORMAL, true);
                case B_WEAR -> ConsoleUi.button(g, font, b.x(), by, b.w(), 13, Component.translatable("gui.mio_icif.armory_console.card.wear").getString(),
                    hot, ConsoleUi.MAIN, cardUsable(snap, set));
                case B_DEPLOY -> ConsoleUi.button(g, font, b.x(), by, b.w(), 13, Component.translatable("gui.mio_icif.armory_console.card.deploy").getString(),
                    hot, data.wingmanCount() >= data.wingmanLimit() ? ConsoleUi.WARN : ConsoleUi.NORMAL, cardUsable(snap, set) && repair == 0);
                case B_COMPANION -> ConsoleUi.button(g, font, b.x(), by, b.w(), 13, Component.translatable("gui.mio_icif.armory_console.card.companion").getString(),
                    hot, ConsoleUi.NORMAL, cardUsable(snap, set));
                default -> ConsoleUi.button(g, font, b.x(), by, b.w(), 13, Component.translatable("gui.mio_icif.wingman.recall").getString(),
                    hot, ConsoleUi.NORMAL, wing != null && !wing.unloaded() && wing.state() != 1);
            }
        }
    }

    private static boolean cardUsable(ArmorySnapshot snap, int set) { return snap.pieces(set) > 0 && !snap.busy(); }

    /** A Wingman whose suit has no card: its name, state, bars and the recall button. */
    private void renderLoneWingman(GuiGraphics g, ArmoryConsoleSyncPacket data, WingmanService.View w, int y, int mouseX, int mouseY) {
        int x = cardX(), cw = cardW();
        cardBox(g, x, y, cw, SHOW_H - 2, in(mouseX, mouseY, x, y, cw, SHOW_H - 2));
        var snap = data.snapshot();
        String name = snap != null && w.set() >= 0 && w.set() < snap.names().size() ? snap.names().get(w.set()) : "#" + (w.set() + 1);
        CutText.draw(g, font, name, x + 4, y + 2, 88, 1, DspUi.TEXT);
        String state = w.unloaded() ? SquadClient.lastSeenText(w.where())
            : w.state() == 0 ? Component.translatable(WingmanMode.byId(w.mode()).key()).getString() : Component.translatable("gui.mio_icif.wingman.state." + w.state()).getString();
        CutText.draw(g, font, state, x + 4, y + 11, 90, 0.75F, w.unloaded() ? ConsoleUi.WARN : DspUi.GREEN);
        miniIcons(g, w.items(), x + 96, y + 2, true);
        if (!w.unloaded()) DspUi.meter(g, x + 96, y + 14, 64, 2, w.health(), w.health() > 0.35F ? DspUi.GREEN : ConsoleUi.DANGER);
        int bx = x + cw - 3 - 30;
        ConsoleUi.button(g, font, bx, y + 3, 30, 12, Component.translatable("gui.mio_icif.wingman.recall").getString(),
            in(mouseX, mouseY, bx, y + 3, 30, 12), ConsoleUi.NORMAL, !w.unloaded() && w.state() != 1);
    }

    // the squad strip: count, automatic finisher, recall all; under it (0.1.11.427) the manual settings, for whoever does not
    // want to leave them to the Wingmen: whom they are for, the stance, the role, cease fire
    private int squadAutoX() { return cardX() + 56; }
    private static final int MANUAL = 5;
    private int manualW() { return (cardW() - 6 - (MANUAL - 1) * 2) / MANUAL; }
    private int manualX(int i) { return cardX() + 3 + i * (manualW() + 2); }

    private static final String[] STANCES = {"gui.mio_icif.command.sub.stance_auto", "gui.mio_icif.command.sub.stance_air", "gui.mio_icif.command.sub.stance_ground"};

    /** The stance all the selected Wingmen have, or -1 when they differ. */
    private static int stanceOf(List<WingmanCommandPackets.Unit> sel) {
        int st = sel.isEmpty() ? 0 : sel.get(0).stance();
        for (var u : sel) if (u.stance() != st) return -1;
        return st;
    }

    private static boolean ceased(List<WingmanCommandPackets.Unit> sel) { return !sel.isEmpty() && sel.stream().allMatch(WingmanCommandPackets.Unit::holdFire); }

    private String manualText(int i, List<WingmanCommandPackets.Unit> sel) {
        var one = SquadClient.selectedUnit();
        String who = SquadClient.selectedLabel();
        String k = "gui.mio_icif.armory_console.manual.";
        String all = (switch (i) {
            case 0 -> Component.translatable(k + "who", who == null ? Component.translatable("gui.mio_icif.command.chip_all") : Component.literal(who));
            case 1 -> { int st = stanceOf(sel); yield Component.translatable(st < 0 || st >= STANCES.length ? k + "mixed" : STANCES[st]); }
            case 2 -> {
                var set = sel.stream().filter(WingmanCommandPackets.Unit::roleLocked).toList();
                WingmanRole role = one != null && !set.isEmpty() ? WingmanRole.byId(set.get(0).role()) : null;
                yield Component.translatable(k + "role", Component.translatable(role != null ? role.key() : set.isEmpty() ? "gui.mio_icif.wingman.role.auto" : k + "mixed"));
            }
            case 3 -> Component.translatable(ceased(sel) ? "gui.mio_icif.wingman.order.hold_fire" : k + "fire_auto");
            default -> Component.translatable(k + "temper", Component.translatable("gui.mio_icif.wingman.temper." + (SquadClient.temper() + 1)));   // 0.1.11.445
        }).getString();
        // too long for the button: what it is set to matters more than what is set
        int cut = DspUi.smallWidth(font, all) <= manualW() - 4 ? -1 : Math.max(all.indexOf(": "), all.indexOf('：') - 1);
        return cut < 0 ? all : all.substring(cut + 2);
    }

    private void manualClick(int i) {
        var sel = WheelAction.selected();
        if (!SquadClient.commander() || i > 0 && i < 4 && sel.isEmpty()) return;
        switch (i) {
            case 0 -> SquadClient.cycle(1);
            case 1 -> SquadClient.send(WingmanCommands.A_STANCE, (stanceOf(sel) + 1) % STANCES.length, null, -1);
            case 2 -> SquadClient.send(WingmanCommands.A_ROLE, SquadClient.selectedUnit() == null ? -1 : -2, null, -1);
            case 3 -> SquadClient.send(WingmanCommands.A_CEASE, ceased(sel) ? 0 : 1, null, -1);
            default -> SquadClient.send(WingmanCommands.A_TEMPER, SquadClient.temper() >= 1 ? -1 : SquadClient.temper() + 1);
        }
        sound(true);
    }
    private int squadRecallX() { return cardX() + cardW() - 3 - 50; }

    private void renderSquad(GuiGraphics g, ArmoryConsoleSyncPacket data, int y, int mouseX, int mouseY) {
        int x = cardX();
        g.fill(x, y + 1, x + cardW(), y + 2, DspUi.FRAME);
        DspUi.small(g, font, Component.translatable("gui.mio_icif.wingman.header", data.wingmanCount(), data.wingmanLimit()).getString(), x + 2, y + 8, DspUi.GREEN);
        boolean auto = SquadClient.finisher().auto();
        ConsoleUi.button(g, font, squadAutoX(), y + 5, 76, 13, Component.translatable(auto ? "gui.mio_icif.finisher.auto_on" : "gui.mio_icif.finisher.auto_off").getString(),
            in(mouseX, mouseY, squadAutoX(), y + 5, 76, 13), auto ? ConsoleUi.MAIN : ConsoleUi.NORMAL, SquadClient.commander());
        ConsoleUi.button(g, font, squadRecallX(), y + 5, 50, 13, Component.translatable("gui.mio_icif.wingman.recall_all").getString(),
            in(mouseX, mouseY, squadRecallX(), y + 5, 50, 13), ConsoleUi.NORMAL, data.wingmanCount() > 0);
        var sel = WheelAction.selected();
        for (int i = 0; i < MANUAL; i++) {
            boolean set = i == 1 && stanceOf(sel) != 0 || i == 2 && sel.stream().anyMatch(WingmanCommandPackets.Unit::roleLocked) || i == 3 && ceased(sel) || i == 4 && SquadClient.temper() != 0;
            ConsoleUi.button(g, font, manualX(i), y + 20, manualW(), 12, manualText(i, sel), in(mouseX, mouseY, manualX(i), y + 20, manualW(), 12),
                set ? ConsoleUi.WARN : ConsoleUi.NORMAL, SquadClient.commander() && (i == 4 || !sel.isEmpty()));
        }
    }

    /** The armour the player wears, head to feet. */
    private List<ItemStack> wornArmor() {
        List<ItemStack> out = new ArrayList<>();
        if (minecraft == null || minecraft.player == null) return out;
        for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET}) out.add(minecraft.player.getItemBySlot(slot));
        return out;
    }

    /** Items drawn at 10 pixels, 11 apart; an empty place is a faint square when {@code slots} is set. */
    private void miniIcons(GuiGraphics g, List<ItemStack> items, int x, int y, boolean slots) {
        for (int c = 0; c < items.size(); c++) {
            int ix = x + c * 11;
            if (items.get(c).isEmpty()) {
                if (slots) g.fill(ix + 1, y + 1, ix + 9, y + 9, 0x30FFFFFF);
                continue;
            }
            g.pose().pushPose();
            g.pose().translate(ix, y, 0);
            g.pose().scale(10 / 16F, 10 / 16F, 1);
            g.renderItem(items.get(c), 0, 0);
            g.pose().popPose();
        }
    }

    private void armorySpots(Pointer.Spots out) {
        var data = ArmoryConsoleSyncPacket.latest();
        if (data == null || data.snapshot() == null) return;
        out.add(left + EX + EW - 46, top + EY + 22, 40, 13);
        for (Placed p : placedRows(data)) {
            int y = p.y();
            switch (p.row().kind()) {
                case 1 -> { for (CardButton b : cardButtons(data.snapshot(), p.row().index())) out.add(b.x(), y + 6, b.w(), 13); }
                case 3 -> out.add(cardX() + cardW() - 39, y + 3, 36, 12);
                case 5 -> {
                    for (int i = 0; i < MANUAL; i++) out.add(manualX(i), y + 20, manualW(), 12);
                    out.add(squadAutoX(), y + 5, 76, 13).add(squadRecallX(), y + 5, 50, 13);
                }
                case 6 -> out.add(cardX() + cardW() - 33, y + 3, 30, 12);
                default -> { }
            }
        }
    }

    private boolean armoryClick(double mouseX, double mouseY) {
        var data = ArmoryConsoleSyncPacket.latest();
        if (data == null || data.snapshot() == null) return false;
        var snap = data.snapshot();
        int x0 = left + EX, y0 = top + EY;
        if (in(mouseX, mouseY, x0 + EW - 46, y0 + 22, 40, 13)) {
            sendArmory(ArmoryRemoteService.RETURN, 0);
            return true;
        }
        for (Placed p : placedRows(data)) {
            ARow r = p.row();
            int yy = p.y();
            switch (r.kind()) {
                case 1 -> {
                    for (CardButton b : cardButtons(snap, r.index())) {
                        if (!in(mouseX, mouseY, b.x(), yy + 6, b.w(), 13)) continue;
                        switch (b.act()) {
                            case B_REINFORCE -> sendArmory(ArmoryRemoteService.REINFORCE, r.index());
                            case B_WEAR -> sendArmory(ArmoryRemoteService.SUMMON, r.index());
                            case B_DEPLOY -> sendArmory(ArmoryRemoteService.WINGMAN_DEPLOY, r.index());
                            case B_COMPANION -> sendArmory(ArmoryRemoteService.COMPANION_EQUIP, r.index());
                            default -> {
                                var w = wingmanOf(data, r.index());
                                if (w != null && !w.unloaded()) sendArmory(ArmoryRemoteService.WINGMAN_RECALL_ID, w.entityId());   // by entity id (0.1.11.39)
                            }
                        }
                        return true;
                    }
                }
                case 6 -> {
                    var w = data.wingmen().get(r.index());
                    if (in(mouseX, mouseY, cardX() + cardW() - 33, yy + 3, 30, 12) && !w.unloaded()) {
                        sendArmory(ArmoryRemoteService.WINGMAN_RECALL_ID, w.entityId());
                        return true;
                    }
                }
                case 5 -> {
                    for (int i = 0; i < MANUAL; i++) {
                        if (!in(mouseX, mouseY, manualX(i), yy + 20, manualW(), 12)) continue;
                        manualClick(i);
                        return true;
                    }
                    if (in(mouseX, mouseY, squadAutoX(), yy + 5, 76, 13)) {   // 0.1.11.311 (P8)
                        if (!SquadClient.commander()) return true;
                        SquadClient.send(WingmanCommands.A_AUTO_FINISH, SquadClient.finisher().auto() ? 0 : 1);
                        refreshTimer = 10;
                        sound(true);
                        return true;
                    }
                    if (in(mouseX, mouseY, squadRecallX(), yy + 5, 50, 13) && data.wingmanCount() > 0) {
                        sendArmory(ArmoryRemoteService.WINGMAN_RECALL, ArmoryRemoteService.ALL);
                        return true;
                    }
                }
                case 3 -> {
                    if (in(mouseX, mouseY, cardX() + cardW() - 39, yy + 3, 36, 12)) {
                        sendArmory(ArmoryRemoteService.SHOWCASE, r.index());
                        return true;
                    }
                }
                default -> { }
            }
        }
        return false;
    }

    /** A titled tooltip of a wrapped grey text. */
    private void tipLines(GuiGraphics g, int mouseX, int mouseY, String title, String body) {
        tipText(g, mouseX, mouseY, Component.translatable(title).withStyle(ChatFormatting.WHITE), Component.translatable(body).getString());
    }

    private void tipText(GuiGraphics g, int mouseX, int mouseY, Component title, String body) {
        List<Component> lines = new ArrayList<>();
        lines.add(title);
        for (var line : font.getSplitter().splitLines(body, 220, Style.EMPTY))
            lines.add(Component.literal(line.getString()).withStyle(ChatFormatting.GRAY));
        g.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    private void sendArmory(int action, int index) {
        PacketDistributor.sendToServer(new ArmoryConsolePacket(action, index));
        refreshTimer = 10;
        sound(true);
    }

    private boolean itemTip(GuiGraphics g, List<ItemStack> items, int x, int y, int mouseX, int mouseY) {
        for (int c = 0; c < items.size(); c++) {
            if (in(mouseX, mouseY, x + c * 11, y, 10, 10) && !items.get(c).isEmpty()) {
                g.renderTooltip(font, items.get(c), mouseX, mouseY);
                return true;
            }
        }
        return false;
    }

    private void armoryTooltips(GuiGraphics g, int mouseX, int mouseY) {
        var data = ArmoryConsoleSyncPacket.latest();
        if (data == null || data.snapshot() == null) return;
        var snap = data.snapshot();
        int x0 = left + EX, y0 = top + EY;
        if (in(mouseX, mouseY, x0 + EW - 46, y0 + 22, 40, 13)) {
            tipLines(g, mouseX, mouseY, "gui.mio_icif.armory_console.return", "gui.mio_icif.armory_console.return.tip");
            return;
        }
        if (itemTip(g, wornArmor(), x0 + 34, y0 + 24, mouseX, mouseY)) return;
        for (Placed p : placedRows(data)) {
            ARow r = p.row();
            int yy = p.y();
            switch (r.kind()) {
                case 1 -> {
                    int set = r.index();
                    // 0.1.11.312 (audit P7, P12): the card of a suit on its name and state
                    if (in(mouseX, mouseY, cardX(), yy, 94, CARD_H - 2)) {
                        g.renderComponentTooltip(font, WingmanStatCard.lines(snap.names().get(set), snap.suits().get(set),
                            snap.career(set, WingmanRank.KILL), snap.career(set, WingmanRank.SORTIE), snap.career(set, WingmanRank.DOWN)), mouseX, mouseY);
                        return;
                    }
                    var wing = snap.deployed(set) ? wingmanOf(data, set) : null;
                    if (itemTip(g, wing != null ? wing.items() : snap.suits().get(set), cardX() + 96, yy + 3, mouseX, mouseY)) return;
                    for (CardButton b : cardButtons(snap, set)) {
                        if (!in(mouseX, mouseY, b.x(), yy + 6, b.w(), 13)) continue;
                        String k = "gui.mio_icif.armory_console.card.";
                        switch (b.act()) {
                            case B_REINFORCE -> tipLines(g, mouseX, mouseY, snap.reinforce(set) ? "gui.mio_icif.armory_console.reinforce_on"
                                : "gui.mio_icif.armory_console.reinforce_off", "gui.mio_icif.armory_console.reinforce.tip");
                            case B_WEAR -> tipLines(g, mouseX, mouseY, k + "wear", k + "wear.tip");
                            case B_DEPLOY -> {
                                int repair = snap.repairLeft(set);
                                String body = repair > 0 ? Component.translatable(k + "deploy.repair", Quantity.duration((repair + 19) / 20)).getString()
                                    : data.wingmanCount() >= data.wingmanLimit() ? Component.translatable(k + "deploy.full", data.wingmanLimit()).getString()
                                    : Component.translatable(k + "deploy.tip").getString();
                                tipText(g, mouseX, mouseY, Component.translatable(k + "deploy").withStyle(ChatFormatting.WHITE), body);
                            }
                            case B_COMPANION -> tipLines(g, mouseX, mouseY, k + "companion", k + "companion.tip");
                            default -> tipLines(g, mouseX, mouseY, "gui.mio_icif.wingman.recall", k + "recall.tip");
                        }
                        return;
                    }
                }
                case 6 -> {
                    if (itemTip(g, data.wingmen().get(r.index()).items(), cardX() + 96, yy + 2, mouseX, mouseY)) return;
                }
                case 3 -> {
                    if (itemTip(g, data.showcases().get(r.index()).items(), cardX() + 96, yy + 4, mouseX, mouseY)) return;
                    if (in(mouseX, mouseY, cardX() + cardW() - 39, yy + 3, 36, 12)) {
                        g.renderComponentTooltip(font, List.of(Component.translatable("gui.mio_icif.armory_console.exchange.tip").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
                        return;
                    }
                }
                case 5 -> {
                    for (int i = 0; i < MANUAL; i++) {
                        if (!in(mouseX, mouseY, manualX(i), yy + 20, manualW(), 12)) continue;
                        tipLines(g, mouseX, mouseY, "gui.mio_icif.armory_console.manual", "gui.mio_icif.armory_console.manual.tip" + i);
                        return;
                    }
                    if (in(mouseX, mouseY, squadAutoX(), yy + 5, 76, 13)) {
                        tipLines(g, mouseX, mouseY, "gui.mio_icif.finisher.name", "gui.mio_icif.finisher.auto.tip");
                        return;
                    }
                }
                default -> { }
            }
        }
    }


    // ================================================================== APPEARANCE: texture style
    private static final int AX = 7, AY = 18, AW = 286, AH = H - 18 - 7;
    // ---- 0.1.8.0: appearance pages: 0 = suit display (0.1.10.24: was the texture style), 1 = suit palette
    private int appearancePage;
    private static final int SUB_W = 52, SUB_H = 11;
    private int subX(int i) { return left + AX + AW - 4 - (2 - i) * (SUB_W + 2); }
    private int subY() { return top + AY + 4; }

    private void renderAppearanceTabs(GuiGraphics g, int mouseX, int mouseY) {
        String[] keys = {"suit", "palette"};
        for (int i = 0; i < 2; i++) {
            int x = subX(i), y = subY();
            boolean on = appearancePage == i, hot = in(mouseX, mouseY, x, y, SUB_W, SUB_H);
            g.fill(x, y, x + SUB_W, y + SUB_H, on ? 0xFF15293A : hot ? 0xFF112130 : DspUi.BG_HI);
            g.renderOutline(x, y, SUB_W, SUB_H, on ? DspUi.CYAN : DspUi.FRAME);
            DspUi.small(g, font, Component.translatable("gui.mio_icif.equipment_console.appearance.page." + keys[i]).getString(),
                x + 4, y + 3, on ? DspUi.TEXT : DspUi.TEXT_DIM);
        }
    }

    private void renderAppearance(GuiGraphics g, int mouseX, int mouseY) {
        if (appearancePage == 1) {
            renderPalette(g, mouseX, mouseY);
            renderAppearanceTabs(g, mouseX, mouseY);
            return;
        }
        int x0 = left + AX, y0 = top + AY;
        DspUi.screen(g, x0, y0, AW, AH);
        renderAppearanceTabs(g, mouseX, mouseY);
        // 0.1.10.24: the texture style cards (Default / Experimental) are gone with the built-in experimental resource pack
        // 0.1.8.0: hand cover of the nano / quantum gauntlets
        DspUi.small(g, font, Component.translatable("gui.mio_icif.equipment_console.appearance.hands").getString(), x0 + 6, handY() - 9, DspUi.CYAN);
        boolean[] states = {FcsClientConfig.handArmorFirstPerson(),
            FcsClientConfig.handArmorThirdPerson()};
        String[] keys = {"first_person", "third_person"};
        for (int i = 0; i < 2; i++) {
            int bx = x0 + 6 + i * 140, by = handY();
            g.renderOutline(bx, by, 9, 9, DspUi.FRAME);
            if (states[i]) g.fill(bx + 2, by + 2, bx + 7, by + 7, DspUi.CYAN);
            DspUi.small(g, font, Component.translatable("gui.mio_icif.equipment_console.appearance.hands." + keys[i]).getString(), bx + 13, by + 2, DspUi.TEXT);
        }
        // 0.1.9.0: frame core attachments
        int cy = coreToggleY();
        g.renderOutline(x0 + 6, cy, 9, 9, DspUi.FRAME);
        if (FcsClientConfig.coreAttachments()) g.fill(x0 + 8, cy + 2, x0 + 13, cy + 7, DspUi.CYAN);
        DspUi.small(g, font, Component.translatable("gui.mio_icif.equipment_console.appearance.core_attachments").getString(), x0 + 19, cy + 2, DspUi.TEXT);
        // 0.1.10.30: suit glow
        int gy = glowToggleY();
        g.renderOutline(x0 + 6, gy, 9, 9, DspUi.FRAME);
        if (FcsClientConfig.suitGlow()) g.fill(x0 + 8, gy + 2, x0 + 13, gy + 7, DspUi.CYAN);
        DspUi.small(g, font, Component.translatable("gui.mio_icif.equipment_console.appearance.suit_glow").getString(), x0 + 19, gy + 2, DspUi.TEXT);
        // 0.1.10.31: visor glass (off by default)
        int vy = visorToggleY();
        g.renderOutline(x0 + 6, vy, 9, 9, DspUi.FRAME);
        if (FcsClientConfig.visorGlass()) g.fill(x0 + 8, vy + 2, x0 + 13, vy + 7, DspUi.CYAN);
        DspUi.small(g, font, Component.translatable("gui.mio_icif.equipment_console.appearance.visor_glass").getString(), x0 + 19, vy + 2, DspUi.TEXT);
    }

    private int coreToggleY() { return handY() + 12; }

    private int glowToggleY() { return coreToggleY() + 12; }

    private int visorToggleY() { return glowToggleY() + 12; }

    private int handY() { return top + AY + 30; }

    private void appearanceSpots(Pointer.Spots out) {
        for (int i = 0; i < 2; i++) out.add(subX(i), subY(), SUB_W, SUB_H);
        if (appearancePage != 1) {
            for (int i = 0; i < 2; i++) out.add(left + AX + 6 + i * 140, handY(), 130, 9);
            for (int y : new int[] {coreToggleY(), visorToggleY(), glowToggleY()}) out.add(left + AX + 6, y, 200, 9);
            return;
        }
        int x0 = left + AX, y0 = top + AY, rx = x0 + PAL_RX, by = sliderY(3) + 20;
        for (int i = 0; i < 4; i++) if (SuitPalette.supports(paletteStack(i))) out.add(x0 + 6, y0 + 24 + i * PAL_ROW, PAL_LIST_W, PAL_ROW - 2);
        out.add(x0 + 6, y0 + 24 + 4 * PAL_ROW + 2, 90, 9);
        for (int t = 0; t < 2; t++) out.add(rx + t * 82, y0 + 24, 80, 12).add(rx + t * 82, by, 80, 13);
        for (int i = 0; i < SuitPalette.PRESETS.size(); i++) out.add(rx + i * 20, y0 + 42, 18, 14);
        for (int c = 0; c < 3; c++) out.add(sliderX() + Math.round(((paletteWork[paletteTarget] >> (16 - 8 * c)) & 0xFF) / 255F * PAL_TRACK), sliderY(c), 0, 9);
    }

    private boolean appearanceClick(double mouseX, double mouseY) {
        for (int i = 0; i < 2; i++) {
            if (in(mouseX, mouseY, subX(i), subY(), SUB_W, SUB_H)) {
                if (appearancePage != i) { appearancePage = i; sound(false); }
                return true;
            }
        }
        if (appearancePage == 1) return paletteClick(mouseX, mouseY);
        for (int i = 0; i < 2; i++) {
            if (in(mouseX, mouseY, left + AX + 6 + i * 140, handY(), 130, 9)) {
                boolean first = FcsClientConfig.handArmorFirstPerson();
                boolean third = FcsClientConfig.handArmorThirdPerson();
                if (i == 0) first = !first; else third = !third;
                FcsClientConfig.setHandArmor(first, third);
                sound(true);
                return true;
            }
        }
        if (in(mouseX, mouseY, left + AX + 6, coreToggleY(), 200, 9)) {
            FcsClientConfig.setCoreAttachments(
                !FcsClientConfig.coreAttachments());
            sound(true);
            return true;
        }
        if (in(mouseX, mouseY, left + AX + 6, visorToggleY(), 200, 9)) {
            FcsClientConfig.setVisorGlass(!FcsClientConfig.visorGlass());
            sound(true);
            return true;
        }
        if (in(mouseX, mouseY, left + AX + 6, glowToggleY(), 200, 9)) {
            FcsClientConfig.setSuitGlow(
                !FcsClientConfig.suitGlow());
            sound(true);
            return true;
        }
        return false;
    }

    // ================================================================== APPEARANCE: 3D preview (0.1.10.32, G-1)
    private final SuitPreview.View preview = new SuitPreview.View();
    /** The colours the preview showed last (to start the scan line when they change), -1 = none yet. */
    private final int[] previewShown = {-1, -1};
    private final int[] previewOld = {-1, -1};

    /** The preview panel beside the window on the Look page, or null (other pages, no room). */
    private int[] previewBox() {
        return tab == TAB_APPEARANCE ? SuitPreview.place(left, top, W, H, width) : null;
    }

    private void renderPreview(GuiGraphics g) {
        int[] box = previewBox();
        if (box == null || minecraft == null || minecraft.player == null) return;
        SuitPreview.background(g, font, box, Component.translatable("gui.mio_icif.preview.title").getString(),
            Component.translatable("gui.mio_icif.preview.hint").getString());
        var player = minecraft.player;
        boolean palettePage = appearancePage == 1;
        if (palettePage) {
            if (previewShown[0] >= 0 && (previewShown[0] != paletteWork[0] || previewShown[1] != paletteWork[1])) {
                previewOld[0] = previewShown[0];
                previewOld[1] = previewShown[1];
                preview.scan();
            }
            previewShown[0] = paletteWork[0];
            previewShown[1] = paletteWork[1];
        }
        try {
            if (palettePage && preview.scanning() && previewOld[0] >= 0) {
                float t = SuitPreview.scanY(preview);
                previewPalette(previewOld[0], previewOld[1]);
                SuitPreview.figure(g, box, player, preview, null);
                int[] done = SuitPreview.scanned(box, t);
                if (done[3] > 0) {
                    g.enableScissor(done[0], done[1], done[0] + done[2], done[1] + done[3]);
                    previewPalette(paletteWork[0], paletteWork[1]);
                    SuitPreview.figure(g, box, player, preview, null);
                    g.disableScissor();
                }
                SuitPreview.scanLine(g, box, t);
            } else {
                if (palettePage) previewPalette(paletteWork[0], paletteWork[1]);
                SuitPreview.figure(g, box, player, preview, null);
            }
        } finally {
            SuitPalette.PREVIEW.clear();
        }
    }

    /** Shows the working colours on the selected piece (or every piece with "apply to all") in the preview render only. */
    private void previewPalette(int primary, int accent) {
        SuitPalette.PREVIEW.clear();
        for (int i = 0; i < 4; i++) {
            if (!paletteAll && i != palettePiece) continue;
            ItemStack stack = paletteStack(i);
            if (SuitPalette.supports(stack)) SuitPalette.PREVIEW.put(stack, new SuitPalette(primary, accent));
        }
    }

    // ================================================================== APPEARANCE: suit palette (0.1.8.0)
    private static final String[] PALETTE_SLOTS = {"head", "chest", "legs", "feet"};
    private static final EquipmentSlot[] PALETTE_EQUIP = {
        EquipmentSlot.HEAD, EquipmentSlot.CHEST,
        EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final int PAL_ROW = 17, PAL_LIST_W = 106, PAL_RX = 116, PAL_TRACK = 120;
    private int palettePiece;
    /** 0 = plates (primary), 1 = light strips (accent). */
    private int paletteTarget;
    private boolean paletteAll;
    /** Working colours of the editor: primary, accent. */
    private final int[] paletteWork = {0x3A3F46, 0x37E35A};
    private int paletteLoadedFor = -1;
    private int paletteDrag = -1;

    private ItemStack paletteStack(int piece) {
        return minecraft == null || minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getItemBySlot(PALETTE_EQUIP[piece]);
    }

    /** Loads the working colours from the selected piece when the selection changes. */
    private void paletteLoad() {
        if (paletteLoadedFor == palettePiece) return;
        paletteLoadedFor = palettePiece;
        var palette = SuitPalette.of(paletteStack(palettePiece));
        var first = SuitPalette.PRESETS.get(0);
        paletteWork[0] = palette == null ? first.primary() : palette.primary();
        paletteWork[1] = palette == null ? first.accent() : palette.accent();
    }

    private int sliderY(int channel) { return top + AY + 70 + channel * 15; }
    private int sliderX() { return left + AX + PAL_RX + 14; }

    private void renderPalette(GuiGraphics g, int mouseX, int mouseY) {
        int x0 = left + AX, y0 = top + AY;
        DspUi.screen(g, x0, y0, AW, AH);
        paletteLoad();
        DspUi.small(g, font, Component.translatable("gui.mio_icif.palette.title").getString(), x0 + 6, y0 + 6, DspUi.CYAN);
        DspUi.small(g, font, Component.translatable("gui.mio_icif.palette.hint").getString(), x0 + 6, y0 + 14, DspUi.TEXT_DIM);
        // ---- piece list
        for (int i = 0; i < 4; i++) {
            int x = x0 + 6, y = y0 + 24 + i * PAL_ROW;
            ItemStack stack = paletteStack(i);
            boolean ok = SuitPalette.supports(stack);
            boolean on = palettePiece == i, hot = ok && in(mouseX, mouseY, x, y, PAL_LIST_W, PAL_ROW - 2);
            g.fill(x, y, x + PAL_LIST_W, y + PAL_ROW - 2, on ? 0xFF15293A : hot ? 0xFF112130 : DspUi.BG_HI);
            g.renderOutline(x, y, PAL_LIST_W, PAL_ROW - 2, on ? DspUi.CYAN : DspUi.FRAME);
            if (!stack.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(x + 2, y + 1, 0);
                g.pose().scale(0.8F, 0.8F, 1);
                g.renderItem(stack, 0, 0);
                g.pose().popPose();
            }
            String label = Component.translatable("gui.mio_icif.palette.piece." + PALETTE_SLOTS[i]).getString();
            DspUi.small(g, font, label, x + 17, y + 3, ok ? DspUi.TEXT : DspUi.TEXT_DIM);
            if (ok) {
                var palette = SuitPalette.of(stack);
                int p = palette == null ? 0xFF555A60 : 0xFF000000 | palette.primary(), a = palette == null ? 0xFF555A60 : 0xFF000000 | palette.accent();
                g.fill(x + PAL_LIST_W - 22, y + 3, x + PAL_LIST_W - 13, y + 11, p);
                g.fill(x + PAL_LIST_W - 12, y + 3, x + PAL_LIST_W - 3, y + 11, a);
                if (palette == null) DspUi.small(g, font, Component.translatable("gui.mio_icif.palette.original").getString(), x + 17, y + 9, DspUi.TEXT_DIM);
            } else {
                DspUi.small(g, font, Component.translatable("gui.mio_icif.palette.unsupported").getString(), x + 17, y + 9, DspUi.TEXT_DIM);
            }
        }
        // apply-to-all switch
        int ay = y0 + 24 + 4 * PAL_ROW + 2;
        g.renderOutline(x0 + 6, ay, 9, 9, DspUi.FRAME);
        if (paletteAll) g.fill(x0 + 8, ay + 2, x0 + 13, ay + 7, DspUi.CYAN);
        DspUi.small(g, font, Component.translatable("gui.mio_icif.palette.all").getString(), x0 + 18, ay + 2, DspUi.TEXT);
        // ---- right column: target, presets, sliders
        int rx = x0 + PAL_RX;
        for (int t = 0; t < 2; t++) {
            int bx = rx + t * 82, by = y0 + 24;
            boolean on = paletteTarget == t;
            g.fill(bx, by, bx + 80, by + 12, on ? 0xFF15293A : DspUi.BG_HI);
            g.renderOutline(bx, by, 80, 12, on ? DspUi.CYAN : DspUi.FRAME);
            g.fill(bx + 3, by + 3, bx + 9, by + 9, 0xFF000000 | paletteWork[t]);
            DspUi.small(g, font, Component.translatable(t == 0 ? "gui.mio_icif.palette.primary" : "gui.mio_icif.palette.accent").getString(),
                bx + 12, by + 3, on ? DspUi.TEXT : DspUi.TEXT_DIM);
        }
        var presets = SuitPalette.PRESETS;
        for (int i = 0; i < presets.size(); i++) {
            int px = rx + i * 20, py = y0 + 42;
            var preset = presets.get(i);
            g.fill(px, py, px + 18, py + 14, DspUi.FRAME);
            g.fill(px + 1, py + 1, px + 12, py + 13, 0xFF000000 | preset.primary());
            g.fill(px + 12, py + 1, px + 17, py + 13, 0xFF000000 | preset.accent());
        }
        DspUi.small(g, font, Component.translatable("gui.mio_icif.palette.presets").getString(), rx, y0 + 58, DspUi.TEXT_DIM);
        int color = paletteWork[paletteTarget];
        String[] names = {"R", "G", "B"};
        int[] channelColor = {0xFFE04A4A, 0xFF4AD06A, 0xFF4A8AF0};
        for (int c = 0; c < 3; c++) {
            int value = (color >> (16 - c * 8)) & 255, sy = sliderY(c), sx = sliderX();
            DspUi.small(g, font, names[c], rx, sy + 1, channelColor[c]);
            g.fill(sx, sy + 2, sx + PAL_TRACK, sy + 5, 0xFF0A141C);
            g.fill(sx, sy + 2, sx + value * PAL_TRACK / 255, sy + 5, channelColor[c]);
            int knob = sx + value * PAL_TRACK / 255;
            g.fill(knob - 1, sy, knob + 2, sy + 8, DspUi.TEXT);
            DspUi.small(g, font, String.valueOf(value), sx + PAL_TRACK + 5, sy + 1, DspUi.TEXT);
        }
        int hy = sliderY(3) + 2;
        g.fill(rx, hy, rx + 26, hy + 12, 0xFF000000 | paletteWork[0]);
        g.fill(rx + 26, hy, rx + 40, hy + 12, 0xFF000000 | paletteWork[1]);
        g.renderOutline(rx, hy, 40, 12, DspUi.FRAME);
        DspUi.small(g, font, String.format(Locale.ROOT, "#%06X / #%06X", paletteWork[0], paletteWork[1]), rx + 46, hy + 3, DspUi.TEXT);
        // buttons: apply, reset
        int by = hy + 18;
        String[] buttons = {"gui.mio_icif.palette.apply", "gui.mio_icif.palette.reset"};
        for (int b = 0; b < 2; b++) {
            int bx = rx + b * 82;
            boolean hot = in(mouseX, mouseY, bx, by, 80, 13);
            g.fill(bx, by, bx + 80, by + 13, hot ? 0xFF15293A : DspUi.BG_HI);
            g.renderOutline(bx, by, 80, 13, b == 0 ? DspUi.CYAN : DspUi.FRAME);
            DspUi.small(g, font, Component.translatable(buttons[b]).getString(), bx + 6, by + 4, DspUi.TEXT);
        }
        DspUi.small(g, font, Component.translatable("gui.mio_icif.palette.note").getString(), x0 + 6, y0 + AH - 10, DspUi.TEXT_DIM);
    }

    private boolean paletteClick(double mouseX, double mouseY) {
        int x0 = left + AX, y0 = top + AY, rx = x0 + PAL_RX;
        for (int i = 0; i < 4; i++) {
            if (in(mouseX, mouseY, x0 + 6, y0 + 24 + i * PAL_ROW, PAL_LIST_W, PAL_ROW - 2)
                    && SuitPalette.supports(paletteStack(i))) {
                if (palettePiece != i) { palettePiece = i; sound(false); }
                return true;
            }
        }
        int ay = y0 + 24 + 4 * PAL_ROW + 2;
        if (in(mouseX, mouseY, x0 + 6, ay, 90, 9)) { paletteAll = !paletteAll; sound(true); return true; }
        for (int t = 0; t < 2; t++) {
            if (in(mouseX, mouseY, rx + t * 82, y0 + 24, 80, 12)) { paletteTarget = t; sound(false); return true; }
        }
        var presets = SuitPalette.PRESETS;
        for (int i = 0; i < presets.size(); i++) {
            if (in(mouseX, mouseY, rx + i * 20, y0 + 42, 18, 14)) {
                paletteWork[0] = presets.get(i).primary();
                paletteWork[1] = presets.get(i).accent();
                paletteSend(false);
                sound(true);
                return true;
            }
        }
        for (int c = 0; c < 3; c++) {
            if (in(mouseX, mouseY, sliderX() - 3, sliderY(c), PAL_TRACK + 6, 9)) {
                paletteDrag = c;
                paletteSlider(mouseX);
                return true;
            }
        }
        int by = sliderY(3) + 20;
        if (in(mouseX, mouseY, rx, by, 80, 13)) { paletteSend(false); sound(true); return true; }
        if (in(mouseX, mouseY, rx + 82, by, 80, 13)) { paletteSend(true); sound(true); return true; }
        return false;
    }

    private void paletteSlider(double mouseX) {
        int c = paletteDrag;
        int value = Mth.clamp((int) Math.round((mouseX - sliderX()) * 255.0 / PAL_TRACK), 0, 255);
        int shift = 16 - c * 8;
        int color = paletteWork[paletteTarget];
        paletteWork[paletteTarget] = (color & ~(255 << shift)) | (value << shift);
        // Live preview on the client copy; the server copy follows when the drag ends.
        for (int i : paletteTargets()) {
            SuitPalette.set(paletteStack(i),
                new SuitPalette(paletteWork[0], paletteWork[1]));
        }
    }

    private int[] paletteTargets() {
        if (!paletteAll) return new int[]{palettePiece};
        return IntStream.range(0, 4)
            .filter(i -> SuitPalette.supports(paletteStack(i))).toArray();
    }

    /** Sends the working palette (or a reset) for the selected piece, or all nano pieces. */
    private void paletteSend(boolean clear) {
        for (int i : paletteTargets()) {
            ItemStack stack = paletteStack(i);
            if (!SuitPalette.supports(stack)) continue;
            SuitPalette.set(stack,
                clear ? null : new SuitPalette(paletteWork[0], paletteWork[1]));
            PacketDistributor.sendToServer(new SuitPalettePacket(
                PALETTE_SLOTS[i], paletteWork[0], paletteWork[1], clear));
        }
        if (clear) paletteLoadedFor = -1;
    }
}
