package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanLog;
import com.miophas.singularity_iteration.common.armory.WingmanStatCard;
import com.miophas.singularity_iteration.common.suit.SuitSchemes;
import com.miophas.singularity_iteration.common.suit.SuitModuleItem;
import com.miophas.singularity_iteration.common.suit.FitPreview;
import com.miophas.singularity_iteration.common.client.suit.FitPanel;
import java.util.Set;
import java.util.HashSet;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.armory.ArmoryActionPacket;
import com.miophas.singularity_iteration.common.armory.ArmoryHangarBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryItemEnergy;
import com.miophas.singularity_iteration.common.armory.ArmoryLayout;
import com.miophas.singularity_iteration.common.armory.ArmoryLayout.Box;
import com.miophas.singularity_iteration.common.armory.ArmoryMaintenance;
import com.miophas.singularity_iteration.common.armory.ArmoryMenu;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryRemoteService;
import com.miophas.singularity_iteration.common.armory.ArmoryRules;
import com.miophas.singularity_iteration.common.armory.HangarMotion;
import com.miophas.singularity_iteration.common.armory.HangarMotion.Work;
import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets;
import com.miophas.singularity_iteration.common.armory.WingmanRank;
import com.miophas.singularity_iteration.common.armory.WingmanUpkeep;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.client.screen.SuitPreview;
import com.miophas.singularity_iteration.common.client.screen.VanillaFrame;
import com.miophas.singularity_iteration.common.client.screen.mio_icif_screen;
import com.miophas.singularity_iteration.common.client.suit.SuitShell;
import com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrade;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.core.api.suit.SuitClass;
import com.mojang.blaze3d.systems.RenderSystem;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Rotations;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * The window of the Armory. 0.1.11.445: the window is the hangar. At the top the six bays with the suits in them, their phase heads
 * moving as in the world; under them the chosen suit: its pieces, what goes on with it, and four keys (wear, sortie, take in, service
 * first), each of which says why it would be refused; at the right one of three pages: the suit in a large bay, its modules and cores,
 * the settings of the Armory.
 *
 * <p>This class reads the menu, the block entity and the squad view, and turns clicks into packets. Where things are is in
 * {@link ArmoryLayout}, how they look in {@link ArmoryPanel}, what is refused in {@link ArmoryAdvice}.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class ArmoryScreen extends mio_icif_screen<ArmoryMenu> {
    private static final ResourceLocation WINDOW = ResourceLocation.fromNamespaceAndPath("mio_icif", "textures/gui/armory/window.png");
    private static final String GUI = "gui.mio_icif.armory.", HALL = "hud.mio_icif.hangar.", CARD = "gui.mio_icif.armory_console.card.";
    private static final String[] IO_KEYS = {"locked", "deposit", "open"}, ACTIONS = {CARD + "wear", CARD + "deploy", GUI + "action.take_in", GUI + "action.first"};
    private static final int WEAR = 0, SORTIE = 1, TAKE_IN = 2, FIRST = 3;

    /** Draws the panel with the game's graphics. */
    private final class Ink implements ArmoryPanel.Ui {
        GuiGraphics g;

        @Override public void fill(int x, int y, int w, int h, int argb) { g.fill(leftPos + x, topPos + y, leftPos + x + w, topPos + y + h, argb); }

        @Override
        public void part(int x, int y, int u, int v, int w, int h, int rgb) {
            boolean tinted = (rgb & 0xFFFFFF) != 0xFFFFFF;
            if (tinted) g.setColor((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, 1F);
            RenderSystem.enableBlend();
            g.blit(WINDOW, leftPos + x, topPos + y, u, v, w, h);
            if (tinted) g.setColor(1F, 1F, 1F, 1F);
        }

        @Override public void panel(int x, int y, int w, int h) { VanillaFrame.panel(g, leftPos + x, topPos + y, w, h); }
        @Override public void slot(int x, int y) { VanillaFrame.slot(g, leftPos + x, topPos + y); }

        @Override
        public void text(String text, float x, float y, float size, int argb) {
            if (text.isEmpty()) return;
            g.pose().pushPose();
            g.pose().translate(leftPos + x, topPos + y, 0);
            g.pose().scale(size, size, 1F);
            g.drawString(font, text, 0, 0, argb, false);
            g.pose().popPose();
        }

        @Override public float width(String text, float size) { return font.width(text) * size; }
        @Override public String say(String key, Object... args) { return I18n.get(key, args); }
    }

    private final ArmoryPanel panel = new ArmoryPanel();
    private final Ink ink = new Ink();
    private final SuitPreview.View view = new SuitPreview.View();
    private final ArmorStand[] stands = new ArmorStand[mio_icif_armory.SETS];
    private final ItemStack[][] worn = new ItemStack[mio_icif_armory.SETS][mio_icif_armory.PIECES];
    /** How far each small figure has turned (degrees), and when a suit that left was last seen (ticks of this window). */
    private final float[] turn = new float[mio_icif_armory.SETS], left = new float[mio_icif_armory.SETS];
    private final ArmoryAdvice.No[] refusals = new ArmoryAdvice.No[ACTIONS.length];
    private ArmoryAdvice.Facts facts = new ArmoryAdvice.Facts();
    @Nullable private Component modRefusal;

    private int ticks;
    private float lastFrame;
    /** The page and the suit; kept when the window is resized. */
    private int page = ArmoryLayout.VIEW, chosen = -1;
    private int piece = -1;
    private boolean comparing;
    private int lastBay = -1;
    private long lastClick;
    private EditBox renameBox;

    public ArmoryScreen(ArmoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = ArmoryLayout.W;
        imageHeight = ArmoryLayout.H;
        for (ItemStack[] row : worn) Arrays.fill(row, ItemStack.EMPTY);
        Arrays.fill(left, Float.NEGATIVE_INFINITY);
        view.yaw = 200F;
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = 8;
        titleLabelY = 6;
        Box n = ArmoryLayout.NAME;
        renameBox = new EditBox(font, leftPos + n.x() + 2, topPos + n.y() + 1, n.w() - 4, 9, Component.translatable(GUI + "rename.tip"));
        renameBox.setMaxLength(mio_icif_armory.NAME_LENGTH);
        renameBox.setTextColor(0xFFE8EEF2);
        renameBox.setBordered(false);
        renameBox.visible = false;
        addRenderableWidget(renameBox);
        panel.renaming = false;
        showSide(page);
        if (chosen < 0) select(menu.openedAt >= 0 ? menu.openedAt : firstWithPieces());
        else tell(chosen);
        read();
    }

    private int firstWithPieces() {
        mio_icif_armory a = armory();      // the slots of the window are still empty when it opens: what the block shows is known already
        if (a != null) for (int set = 0; set < mio_icif_armory.SETS; set++) for (int c = 0; c < mio_icif_armory.PIECES; c++) if (!a.shownPiece(set, c).isEmpty()) return set;
        return 0;
    }

    /** Opens a page (also for the capture scenes). */
    public void showSide(int side) {
        page = side;
        menu.page = side;
        panel.scroll = 0;
        comparing = false;
        read();
    }

    /** Chooses a suit (also for the capture scenes). */
    public void select(int set) {
        if (set == chosen) return;
        endRename(true);
        chosen = set;
        panel.scroll = 0;
        comparing = false;
        tell(set);
        read();
    }

    /** The menu shows that suit's slots, and a shift-click fills it first on both sides. */
    private void tell(int set) {
        menu.shown = set;
        menu.choose(set);
        press(set);
    }

    @Override protected boolean showUpgradeHint() { return false; }

    @Override
    protected int[] powerInTitle() {
        int x = 8 + font.width(title) + 8;
        return new int[]{x, titleLabelY, ArmoryLayout.ENERGY.x() - 4 - x};
    }

    /** The bays show the state themselves. */
    @Override protected int statusLampColor() { return 0; }

    public static String formatTicks(int ticks) { return ArmoryAdvice.clock(ticks); }

    // ------------------------------------------------------------------ what the window shows

    @Nullable
    private mio_icif_armory armory() {
        if (minecraft == null || minecraft.level == null || menu.blockPos == null) return null;
        return minecraft.level.getBlockEntity(menu.blockPos) instanceof mio_icif_armory a ? a : null;
    }

    private static int slotIndex(int set, int column) { return mio_icif_armory.FIRST_SUIT_SLOT + set * mio_icif_armory.PIECES + column; }

    private ItemStack stack(int set, int column) { return menu.getSlot(slotIndex(set, column)).getItem(); }

    private boolean showMana() { return ModList.get().isLoaded("botania") || menu.mana.get() > 0; }

    private static String count(long n) { return NumberFormat.getIntegerInstance().format(n); }

    @Override
    protected void containerTick() {
        super.containerTick();
        ticks++;
        read();
    }

    /** Reads everything again: once a tick, and at once after a click. */
    private void read() {
        if (minecraft == null || minecraft.player == null || chosen < 0) return;
        mio_icif_armory armory = armory();
        panel.chosen = chosen;
        panel.page = page;
        panel.energy = menu.energy.get();
        panel.capacity = Math.max(1, menu.maxEnergy.get());
        panel.mana = showMana() ? menu.mana.get() : -1;
        panel.manaCapacity = mio_icif_armory.MANA_CAPACITY;
        panel.first = menu.first.get();
        for (int set = 0; set < mio_icif_armory.SETS; set++) suit(set, armory);
        advice(armory);
        panel.lacks.clear();
        ArmoryPanel.Suit s = panel.suit();
        for (int c = 0; c < mio_icif_armory.PIECES; c++)
            if (s.there != 0 && (s.there >> c & 1) == 0 && ArmoryPiece.COLUMNS[c].isArmor()) panel.lacks.add(I18n.get(GUI + "lacks", pieceName(c)));
        panel.notes.clear();
        if (s.there == 0) {
            WingmanCommandPackets.Unit unit = s.cue.out ? unit(chosen) : null;
            if (unit != null) {
                panel.notes.addAll(SquadHud.brief(unit, minecraft.player));
                panel.notes.add(I18n.get(GUI + "unit.state", Math.round(unit.health() * 100F), Math.round(unit.energy() * 100F)));
                if (unit.where() == 0) panel.notes.add(I18n.get(GUI + "unit.flight", Math.round(SquadClient.position(unit, 1F).distanceTo(minecraft.player.position())), SquadClient.enduranceText(unit.endurance())));
                panel.notes.add(I18n.get(GUI + "unit.kills", unit.kills()));
            } else if (!s.cue.out) panel.notes.addAll(ArmoryPanel.wrap(ink, I18n.get(GUI + "bay.empty"), 92));
        }
        panel.reinforce.label = I18n.get(CARD + "reinforce");
        panel.reinforce.down = armory != null && armory.reinforce(chosen);
        panel.reinforce.can = facts.owner;
        if (page == ArmoryLayout.MODIFY) readModify();
        if (page == ArmoryLayout.SETTINGS) readSettings(armory);
    }

    private static String pieceName(int column) { return I18n.get(GUI + "piece." + ArmoryPiece.COLUMNS[column].name().toLowerCase(Locale.ROOT)); }

    private void suit(int set, @Nullable mio_icif_armory armory) {
        ArmoryPanel.Suit s = panel.suits[set];
        HangarMotion.Cue cue = s.cue;
        s.name = armory != null ? armory.setName(set) : mio_icif_armory.defaultName(set);
        boolean had = s.there != 0;
        s.there = s.worn = 0;
        cue.worn = 0;
        cue.charging = false;
        int repair = armory == null ? 0 : armory.repairLeft(set), cells = 0;
        float energy = 0F;
        ItemStack type = ItemStack.EMPTY;
        for (int c = 0; c < mio_icif_armory.PIECES; c++) {
            ItemStack stack = stack(set, c);
            s.charge[c] = -1F;
            s.wear[c] = 0F;
            if (stack.isEmpty()) continue;
            s.there |= 1 << c;
            if (type.isEmpty() || ArmoryPiece.COLUMNS[c] == ArmoryPiece.CHEST) type = stack;
            if (stack.isDamageableItem()) s.wear[c] = (float) stack.getDamageValue() / Math.max(1, stack.getMaxDamage());
            if (s.wear[c] > 0F || repair > 0) {
                s.worn |= 1 << c;
                cue.worn |= 1 << ArmoryPiece.COLUMNS[c].ordinal();
            }
            float e = ArmoryItemEnergy.fraction(stack);
            s.charge[c] = e;
            if (e < 0F) continue;
            energy += e;
            cells++;
            cue.charging |= ArmoryItemEnergy.room(stack) > 0;
        }
        long now = minecraft.level == null ? 0 : minecraft.level.getGameTime();
        cue.power = menu.energy.get() > 0;
        cue.any = s.there != 0;
        cue.out = armory != null && (armory.shownDeployed() >> set & 1) != 0;
        if (had && !cue.any && (cue.out || menu.busy.get() > 0)) left[set] = ticks;
        cue.launching = !cue.any && ticks - left[set] < 24;
        cue.energy = cells > 0 ? energy / cells : 1F;
        cue.starved = menu.maintenanceState.get() >= ArmoryMaintenance.NEED_POWER;
        cue.installing = armory != null && armory.installSet() == set && now >= armory.installTime() && now - armory.installTime() < HangarMotion.INSTALL_TICKS;
        if (cue.any) cue.tech = HangarMotion.Tech.of(BuiltInRegistries.ITEM.getKey(type.getItem()).getPath(), SuitShell.apexChest(stack(set, ArmoryPiece.CHEST.column())));
        s.sorties = armory == null ? 0 : armory.career(set, WingmanRank.SORTIE);
        s.kills = armory == null ? 0 : armory.career(set, WingmanRank.KILL);
        Work work = s.bay.work();
        s.state = state(work, set, s, repair);
        s.stateColour = ArmoryPanel.colour(work);
    }

    /** The words the crown of the bay has for it in the hall, and how long it takes. */
    private String state(Work work, int set, ArmoryPanel.Suit s, int repair) {
        int eta = menu.suitEta.get(set);
        String time = eta > 0 ? " · " + ArmoryAdvice.clock(eta) : "";
        WingmanCommandPackets.Unit way = work == Work.EMPTY ? null : unit(set);
        if (way != null && way.where() == WingmanCommandPackets.WHERE_COMING) return SquadClient.whereText(way);
        return switch (work) {
            case DARK -> I18n.get(HALL + "dark");
            case EMPTY -> I18n.get(HALL + "empty");
            case LAUNCH -> I18n.get(HALL + "launch");
            case RETURN -> I18n.get(HALL + "return");
            case OUT -> {
                WingmanCommandPackets.Unit unit = unit(set);
                yield unit == null ? I18n.get(HALL + "out") : I18n.get(GUI + "state.out", Math.round(unit.health() * 100F));
            }
            case FAULT -> I18n.get(HALL + (menu.maintenanceState.get() == ArmoryMaintenance.NEED_MANA ? "need_mana" : "need_power"));
            case INSTALL -> I18n.get(HALL + "install");
            case SCAN -> I18n.get(HALL + "scan");
            case REPAIR -> repair > 0 ? I18n.get(HALL + "repair_time", ArmoryAdvice.clock(repair)) : I18n.get(HALL + "repair", Integer.bitCount(s.worn)) + time;
            case CHARGE -> I18n.get(HALL + "charge", Math.round(s.cue.energy * 100F)) + time;
            case READY -> I18n.get(HALL + "ready");
        };
    }

    /** The Wingman that wears suit {@code set}, as far as the squad view knows it. */
    @Nullable
    private WingmanCommandPackets.Unit unit(int set) {
        if (!facts.owner) return null;
        WingmanCommandPackets.Unit found = null;
        for (WingmanCommandPackets.Unit u : SquadClient.units()) {
            if (u.set() != set) continue;
            if (found != null) return null;      // two Armories: which one it is, nobody told us
            found = u;
        }
        return found;
    }

    private void advice(@Nullable mio_icif_armory armory) {
        var player = minecraft.player;
        ArmoryPanel.Suit s = panel.suit();
        ArmoryAdvice.Facts f = new ArmoryAdvice.Facts();
        f.owner = armory != null && armory.isOwner(player);
        f.out = s.cue.out;
        f.busy = menu.busy.get();
        f.pieces = Integer.bitCount(s.there);
        f.repair = armory == null ? 0 : armory.repairLeft(chosen);
        f.wingmen = menu.wingmen.get();
        f.wingmenMax = menu.wingmenMax.get();
        f.energy = menu.energy.get();
        f.name = s.name;
        List<ItemStack> suit = new ArrayList<>();
        for (int c = 0; c < mio_icif_armory.PIECES; c++) {
            suit.add(stack(chosen, c));
            if (ArmoryPiece.COLUMNS[c].isArmor() && !stack(chosen, c).isEmpty()) f.armor++;
        }
        ItemStack bad = WingmanUpkeep.wornPiece(suit);
        f.worn = bad.isEmpty() ? null : bad.getHoverName().getString();
        double distance = armory == null ? 0 : player.position().distanceTo(Vec3.atCenterOf(armory.getBlockPos()));
        f.cost = mio_icif_armory.cost(f.pieces, distance, true);
        f.wearing = ArmoryRemoteService.returnable(player).size();
        f.home = mio_icif_armory.cost(f.wearing, distance, true) / 2;
        facts = f;
        refusals[WEAR] = ArmoryAdvice.wear(f);
        refusals[SORTIE] = ArmoryAdvice.sortie(f);
        refusals[TAKE_IN] = ArmoryAdvice.takeIn(f);
        refusals[FIRST] = ArmoryAdvice.first(f);
        for (int i = 0; i < ACTIONS.length; i++) {
            panel.actions[i].label = I18n.get(i == SORTIE && f.out ? GUI + "action.recall" : ACTIONS[i]);
            panel.actions[i].can = refusals[i] == null;
            panel.actions[i].down = i == FIRST && menu.first.get() == chosen;
        }
    }

    /** The line under the keys: about the key the mouse is on, else about the Armory. */
    private void line() {
        int hot = action(panel.mx, panel.my);
        panel.lineColour = ArmoryPanel.SOFT;
        if (hot >= 0) {
            ArmoryAdvice.No no = refusals[hot];
            if (no != null) {
                panel.line = say(no);
                panel.lineColour = ArmoryPanel.INK_AMBER;
            } else panel.line = switch (hot) {
                case WEAR -> I18n.get(GUI + "line.cost", count(facts.cost));
                case SORTIE -> facts.out ? I18n.get(CARD + "recall.tip") : I18n.get(GUI + "line.sortie", count(facts.cost), facts.wingmen, facts.wingmenMax);
                case TAKE_IN -> I18n.get(GUI + "line.cost", count(facts.home));
                default -> I18n.get(GUI + "action.first.tip");
            };
            return;
        }
        int state = menu.maintenanceState.get();
        panel.line = switch (state) {
            case ArmoryMaintenance.WORKING -> I18n.get(GUI + "line.work", menu.pendingPieces.get(), ArmoryAdvice.clock(menu.etaTicks.get()));
            case ArmoryMaintenance.NEED_POWER -> I18n.get(GUI + "line.need_power", count(menu.euNeeded.get()));
            case ArmoryMaintenance.NEED_MANA -> I18n.get(GUI + "line.need_mana", count(menu.manaNeeded.get()));
            default -> menu.bound.on() ? I18n.get(GUI + "maint.ready") : I18n.get(GUI + "line.unbound");
        };
        if (state >= ArmoryMaintenance.NEED_POWER || !menu.bound.on()) panel.lineColour = ArmoryPanel.INK_AMBER;
    }

    private static String say(ArmoryAdvice.No no) { return I18n.get(no.key(), no.args()); }

    // ---- the page for the modules

    private void readModify() {
        panel.pieces = 0;
        for (int c = 0; c < mio_icif_armory.PIECES; c++) if (SuitModules.isSuitPiece(stack(chosen, c))) panel.pieces |= 1 << c;
        if (piece < 0 || (panel.pieces >> piece & 1) == 0) {
            piece = (panel.pieces >> 1 & 1) != 0 ? 1 : panel.pieces == 0 ? -1 : Integer.numberOfTrailingZeros(panel.pieces);
            comparing = false;
        }
        panel.piece = piece;
        panel.none = I18n.get(GUI + "mod.none");
        panel.rows.clear();
        panel.table.clear();
        panel.install.label = I18n.get(GUI + "mod.install");
        panel.price = Quantity.compact(mio_icif_armory.MOD_INSTALL_EU) + " EU";
        ItemStack mod = menu.getSlot(mio_icif_armory.MOD_SLOT).getItem();
        modRefusal = piece < 0 ? null : mod.isEmpty() ? Component.translatable(GUI + "mod.put") : mio_icif_armory.modRefusal(stack(chosen, piece), mod, menu.energy.get());
        panel.install.can = piece >= 0 && modRefusal == null;
        panel.why = modRefusal == null ? "" : modRefusal.getString();
        if (piece < 0) return;
        ItemStack suit = stack(chosen, piece);
        // 0.1.11.447: every unit that fits goes in; the bay limits what runs. The numbers are those of the station and the console
        int[] load = FitPreview.load(suit);
        panel.used = load[0];
        panel.room = load[1];
        panel.capacityText = I18n.get(GUI + "mod.load", load[0], load[1], I18n.get(SuitSchemes.book(suit).scheme().nameKey()));
        List<FrameCore> cores = cores(suit);
        FrameCore core = FrameCores.core(suit);
        if (!cores.isEmpty()) panel.rows.add(core == null ? new ArmoryPanel.Row(I18n.get(GUI + "core.none"), 0x3B4A55, true, false)
            : new ArmoryPanel.Row(I18n.get(core.nameKey()), core.color(), true, true));
        for (UnitRef u : SuitModules.installed(suit).units())
            panel.rows.add(new ArmoryPanel.Row((SuitModules.tier(suit, u.key()) >= 2 ? "II " : "") + I18n.get(u.nameKey()), u.color(), false, true, SuitModules.runs(suit, u.key())));
        panel.scroll = Math.max(0, Math.min(panel.scroll, panel.rows.size() - ArmoryLayout.ROWS));
        if (comparing && !cores.isEmpty()) table(cores, core);
    }

    /** The cores that fit into {@code suit}. */
    private static List<FrameCore> cores(ItemStack suit) {
        SuitClass type = SuitModules.suitClass(suit);
        List<FrameCore> out = new ArrayList<>();
        if (type != null) for (FrameCore core : FrameCore.VALUES) if (core.allows(type) && core.slot() == SuitModules.slotOf(suit)) out.add(core);
        return out;
    }

    /** What the cores do, side by side: every number is the one the core works with. */
    private void table(List<FrameCore> cores, @Nullable FrameCore now) {
        panel.tableNow = cores.indexOf(now);
        panel.tableColours = cores.stream().mapToInt(FrameCore::color).toArray();
        boolean head = cores.get(0).slot() == EquipmentSlot.HEAD;
        String[] rows = head ? new String[]{"", "day", "night", "rate"} : new String[]{"", "capacity", "thrust", "ceiling", "armor", "knockback", "heal", "anchor"};
        for (String row : rows) {
            String[] line = new String[cores.size() + 1];
            line[0] = row.isEmpty() ? "" : I18n.get(GUI + "core." + row);
            for (int i = 0; i < cores.size(); i++) line[i + 1] = cell(row, cores.get(i));
            panel.table.add(line);
        }
    }

    private static String cell(String row, FrameCore core) {
        boolean propulsion = core == FrameCore.PROPULSION;
        return switch (row) {
            case "" -> core.isSolar() ? "I".repeat(core.tier()) : I18n.get(GUI + "core." + core.id() + "_short");
            case "day" -> count(core.solarDay());
            case "night" -> count(core.solarNight());
            case "rate" -> count(core.transferLimit());
            case "capacity" -> propulsion ? "+" + Quantity.compact(FrameCores.PROPULSION_CAPACITY) : "—";
            case "thrust" -> propulsion ? "+" + Math.round((FrameCores.PROPULSION_THRUST - 1) * 100) + "%" : "—";
            case "ceiling" -> I18n.get(GUI + (propulsion ? "core.none_short" : "core.usual"));
            case "armor" -> "+1";
            case "knockback" -> propulsion ? "50%" : "100%";
            case "heal" -> propulsion ? I18n.get(GUI + "core.heal_steady", 2) : I18n.get(GUI + "core.heal_low", Math.round(FrameCores.GRAVITON_HEAL_THRESHOLD * 100));
            default -> propulsion ? "—" : "✔";
        };
    }

    // ---- the page for the settings

    private void readSettings(@Nullable mio_icif_armory armory) {
        for (int i = 0; i < 3; i++) panel.access[i] = I18n.get(GUI + "io." + IO_KEYS[i]);
        panel.accessMode = menu.automation().ordinal();
        panel.accessTip.clear();
        panel.accessTip.addAll(ArmoryPanel.wrap(ink, I18n.get(GUI + "io." + IO_KEYS[panel.accessMode] + ".tip"), ArmoryLayout.ACCESS_TIP.w()));
        int transformers = 0, storage = 0, overclockers = 0;
        for (int i = 0; i < mio_icif_armory.UPGRADES; i++) {
            ItemStack stack = menu.getSlot(mio_icif_armory.UPGRADE_SLOT + i).getItem();
            if (stack.getItem() instanceof mio_icif_upgrade up) switch (up.getLocalUpgradeType()) {
                case TRANSFORMER -> transformers += stack.getCount();
                case ENERGY_STORAGE -> storage += stack.getCount();
                case OVERCLOCKER -> overclockers += stack.getCount();
                default -> { }
            }
        }
        panel.upgrades.clear();
        panel.upgrades.add(I18n.get(GUI + "upgrade_input", count(ArmoryRules.inputRating(transformers))));
        panel.upgrades.add(I18n.get(GUI + "upgrade_buffer", Quantity.compact(ArmoryRules.capacity(storage))));
        panel.upgrades.add(I18n.get(GUI + "line.repair_rate", ArmoryRules.repairPerTick(overclockers) * 20));
        panel.places.clear();
        ArmoryHangarBlockEntity hangar = armory == null || armory.hangarPos() == null ? null
            : minecraft.level.getBlockEntity(armory.hangarPos()) instanceof ArmoryHangarBlockEntity h ? h : null;
        boolean works = hangar != null && hangar.formed();
        place("place.hangar", hangar == null ? I18n.get(GUI + (armory != null && armory.hangarPos() != null ? "place.far" : "place.none"))
            : !works ? I18n.get(GUI + "place.broken") : hangar.hall() ? I18n.get(GUI + "place.hall", Integer.bitCount(hangar.bays())) : I18n.get(GUI + "place.small"), works, hangar != null && !works);
        int pods = 0;
        if (armory != null) for (int set = 0; set < mio_icif_armory.SETS; set++) if (armory.podOf(set) != null) pods++;
        place("place.pods", pods == 0 ? I18n.get(GUI + "place.none") : String.valueOf(pods), pods > 0, false);
        place("place.wingmen", menu.wingmen.get() + "/" + menu.wingmenMax.get(), menu.wingmen.get() > 0, false);
        panel.owner = I18n.get(GUI + "owner", armory != null && !armory.ownerName().isEmpty() ? armory.ownerName() : "—");
        panel.unbind.label = twice.asks("unbind") ? I18n.get("gui.mio_icif.control.again") : I18n.get(GUI + "unbind");
        panel.unbind.can = menu.bound.on() && facts.busy == 0 && (armory == null || armory.shownDeployed() == 0);
        panel.unbindHint = !menu.bound.on() ? I18n.get(GUI + "line.unbound") : armory != null && armory.shownDeployed() != 0 ? I18n.get(GUI + "unbind.out")
            : "";
    }

    private void place(String what, String text, boolean on, boolean bad) {
        panel.places.add(new ArmoryPanel.Row(I18n.get(GUI + what, text), bad ? 0xC0602A : on ? 0x2F7FA8 : 0x8E9498, false, false));
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        if (minecraft == null || minecraft.level == null || chosen < 0) return;
        // not partial: a screen is handed the length of the frame there
        float time = ticks + minecraft.getTimer().getGameTimeDeltaPartialTick(true), dt = Math.max(0F, Math.min(4F, time - lastFrame));
        lastFrame = time;
        ink.g = g;
        panel.time = time;
        panel.mx = mouseX - leftPos;
        panel.my = mouseY - topPos;
        for (ArmoryPanel.Suit s : panel.suits) s.bay.step(s.cue, time);
        panel.look = looked();
        panel.lookName = panel.look < 0 ? "" : pieceName(panel.look);
        line();
        panel.back(ink);
        for (int set = 0; set < mio_icif_armory.SETS; set++) {
            boolean hot = ArmoryLayout.bay(set).has(panel.mx, panel.my);
            turn[set] = hot ? (turn[set] + 4F * dt) % 360F : turn[set] > 180F ? Math.min(360F, turn[set] + 14F * dt) % 360F : Math.max(0F, turn[set] - 14F * dt);
            figure(g, set, ArmoryPanel.small(set), 200F + turn[set], 1F);
        }
        if (page == ArmoryLayout.VIEW) figure(g, chosen, ArmoryPanel.LARGE, view.yaw, view.zoom);
        if (page == ArmoryLayout.MODIFY) for (int c = 0; c < mio_icif_armory.PIECES; c++) {
            Box b = ArmoryLayout.choice(c);
            if ((panel.pieces >> c & 1) != 0) g.renderItem(stack(chosen, c), leftPos + b.x() + 2, topPos + b.y() + 1);
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);      // over the figures and the items on the keys, under the item on the mouse
        panel.front(ink);
        g.pose().popPose();
    }

    /** The column of the piece the mouse is on: its slot, or its key on the page for the modules. */
    private int looked() {
        for (int c = 0; c < mio_icif_armory.PIECES; c++) if (ArmoryLayout.piece(c).has(panel.mx, panel.my)) return c;
        return -1;
    }

    private void figure(GuiGraphics g, int set, ArmoryPanel.Stand at, float yaw, float zoom) {
        if (panel.suits[set].there == 0) return;
        ArmorStand stand = stands[set];
        if (stand == null || stand.level() != minecraft.level) {
            stands[set] = stand = new ArmorStand(EntityType.ARMOR_STAND, minecraft.level);
            stand.setShowArms(true);
            stand.setNoBasePlate(true);
            stand.setInvisible(true);
            Rotations none = new Rotations(0, 0, 0);
            stand.setLeftArmPose(none);
            stand.setRightArmPose(none);
            stand.setLeftLegPose(none);
            stand.setRightLegPose(none);
            Arrays.fill(worn[set], ItemStack.EMPTY);
        }
        for (int c = 0; c < mio_icif_armory.PIECES; c++) {
            ItemStack stack = stack(set, c);
            if (stack == worn[set][c]) continue;
            worn[set][c] = stack;
            stand.setItemSlot(ArmoryPiece.COLUMNS[c].slot, stack.copy());
        }
        stand.tickCount = (int) (minecraft.level.getGameTime() & 0x3FFFFFFF);
        Box b = at.box();
        float feet = topPos + at.feet() - panel.suits[set].bay.lift() * at.scale() / 16F;
        SuitPreview.figure(g, new int[]{leftPos + b.x(), topPos + b.y(), b.w(), b.h()}, stand, yaw, feet, at.scale() * zoom, null);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) { g.drawString(font, title, titleLabelX, titleLabelY, VanillaFrame.TITLE, false); }

    // ------------------------------------------------------------------ what a thing is

    @Override
    protected void renderCustomTooltips(GuiGraphics g, int mouseX, int mouseY) {
        double x = mouseX - leftPos, y = mouseY - topPos;
        List<Component> lines = new ArrayList<>();
        if (ArmoryLayout.ENERGY.has(x, y)) energyTip(lines);
        else if (ArmoryLayout.HALL.has(x, y)) bayTip(bayAt(x, y), lines);
        else if (ArmoryLayout.STATE.has(x, y)) serviceTip(lines);
        else if (ArmoryLayout.NAME.has(x, y) && !panel.renaming) tip(lines, GUI + "rename.tip");
        else if (action(x, y) >= 0) actionTip(action(x, y), lines);
        else if (page == ArmoryLayout.MODIFY) {
            ItemStack shown = modTip(x, y, lines);
            if (!shown.isEmpty()) {
                g.renderTooltip(font, shown, mouseX, mouseY);
                return;
            }
        } else if (page == ArmoryLayout.SETTINGS) {
            for (int i = 0; i < 3; i++) if (ArmoryLayout.access(i).has(x, y)) tip(lines, GUI + "io." + IO_KEYS[i] + ".tip");
            if (ArmoryLayout.UNBIND.has(x, y)) tip(lines, GUI + "unbind.tip");
            if (ArmoryLayout.PLACES.has(x, y)) tip(lines, GUI + "place.tip");
        } else if (ArmoryLayout.REINFORCE.has(x, y)) tip(lines, "gui.mio_icif.armory_console.reinforce.tip");
        else if (ArmoryLayout.PAGE.has(x, y) && !ArmoryPanel.LARGE.box().has(x, y)) tip(lines, GUI + "heads.tip");
        if (!lines.isEmpty()) g.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    private void energyTip(List<Component> lines) {
        lines.add(Component.translatable(GUI + "energy", count(menu.energy.get()), count(menu.maxEnergy.get())));
        if (showMana()) lines.add(Component.translatable(GUI + "mana", count(menu.mana.get()), count(mio_icif_armory.MANA_CAPACITY)).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(GUI + "maint.reserve", count(ArmoryMaintenance.SUMMON_RESERVE)).withStyle(ChatFormatting.DARK_GRAY));
        lines.addAll(powerLines());
    }

    private void bayTip(int set, List<Component> lines) {
        if (set < 0) return;
        ArmoryPanel.Suit s = panel.suits[set];
        lines.add(Component.literal(s.name));
        lines.add(Component.literal(s.state).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(GUI + "pieces", Integer.bitCount(s.there)).withStyle(ChatFormatting.GRAY));
        for (int c = 0; c < mio_icif_armory.PIECES; c++)
            if ((s.worn >> c & 1) != 0 && s.wear[c] > 0) lines.add(Component.translatable(GUI + "worn", pieceName(c), Math.round(100 - s.wear[c] * 100)).withStyle(ChatFormatting.GOLD));
        WingmanStatCard.service(lines, WingmanLog.read(stack(set, ArmoryPiece.CHEST.column())), hasShiftDown(), minecraft == null || minecraft.level == null ? 0 : minecraft.level.getGameTime(), false);
        tip(lines, GUI + (menu.getCarried().isEmpty() ? "bay.tip" : "bay.drop"));
    }

    private void serviceTip(List<Component> lines) {
        lines.add(Component.literal(panel.suit().state));
        lines.add(Component.translatable(GUI + "maint.pieces", menu.pendingPieces.get()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(GUI + "maint.eu", count(menu.euNeeded.get())).withStyle(ChatFormatting.GRAY));
        if (showMana()) lines.add(Component.translatable(GUI + "maint.mana_need", count(menu.manaNeeded.get())).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(GUI + "maint.time", ArmoryAdvice.clock(menu.etaTicks.get())).withStyle(ChatFormatting.AQUA));
    }

    private void actionTip(int i, List<Component> lines) {
        boolean recall = i == SORTIE && facts.out;
        lines.add(Component.literal(panel.actions[i].label));
        tip(lines, (recall ? CARD + "recall" : ACTIONS[i]) + ".tip");
        if (refusals[i] != null) split(lines, say(refusals[i]), ChatFormatting.GOLD);
    }

    /** Fills {@code lines}, or returns the item whose own tooltip says it better. */
    private ItemStack modTip(double x, double y, List<Component> lines) {
        for (int c = 0; c < mio_icif_armory.PIECES; c++)
            if (ArmoryLayout.choice(c).has(x, y)) {
                if ((panel.pieces >> c & 1) != 0) return stack(chosen, c);
                lines.add(Component.literal(pieceName(c)));
                tip(lines, GUI + (stack(chosen, c).isEmpty() ? "mod.no_piece" : "mod.other_gear"));
                return ItemStack.EMPTY;
            }
        if (piece < 0) return ItemStack.EMPTY;
        if (ArmoryLayout.INSTALL.has(x, y)) {
            tip(lines, GUI + "mod.install.tip", count(mio_icif_armory.MOD_INSTALL_EU));
            if (modRefusal != null) split(lines, modRefusal.getString(), ChatFormatting.GOLD);
            else changes(lines);
            return ItemStack.EMPTY;
        }
        ItemStack suit = stack(chosen, piece);
        if (comparing) {
            List<FrameCore> cores = cores(suit);
            Box t = ArmoryLayout.TABLE;
            if (!t.has(x, y) || cores.isEmpty()) return ItemStack.EMPTY;
            int i = (int) ((x - t.x() - ArmoryPanel.TABLE_FIRST) / ArmoryPanel.tableColumn(cores.size()));
            if (x >= t.x() + ArmoryPanel.TABLE_FIRST && i < cores.size()) return new ItemStack(SuitRegistry.coreItem(cores.get(i)));
            tip(lines, GUI + "core.back");
            return ItemStack.EMPTY;
        }
        int row = rowAt(x, y);
        if (row < 0) return ItemStack.EMPTY;
        boolean core = panel.rows.get(row).core();
        if (core && ArmoryPanel.compare(row - panel.scroll).has(x, y)) {
            tip(lines, GUI + "core.compare.tip");
            return ItemStack.EMPTY;
        }
        if (core) {
            FrameCore c = FrameCores.core(suit);
            if (c != null) return new ItemStack(SuitRegistry.coreItem(c));
            tip(lines, "gui.mio_icif.station.core_empty");
            return ItemStack.EMPTY;
        }
        UnitRef u = unitOf(suit, row);
        return u == null ? ItemStack.EMPTY : u.unitStack(Math.max(1, SuitModules.tier(suit, u.key())));
    }

    /** What the unit in the slot changes on the chosen piece: the lines of the station ({@link FitPanel#changes}). */
    private void changes(List<Component> lines) {
        ItemStack mod = menu.getSlot(mio_icif_armory.MOD_SLOT).getItem(), suit = stack(chosen, piece);
        UnitRef unit = UnitRef.ofItem(mod);
        if (unit == null) return;
        Set<String> others = new HashSet<>();
        for (int c = 0; c < mio_icif_armory.PIECES; c++) if (c != piece && SuitModules.isSuitPiece(stack(chosen, c))) others.addAll(SuitModules.runningKeys(stack(chosen, c)));
        int tier = SuitModuleItem.tierOf(mod);
        for (FitPanel.Line l : FitPanel.changes(suit, unit, tier, FitPreview.of(suit, unit, tier, others))) lines.add(l.text().copy().withColor(l.color() & 0xFFFFFF));
    }

    /** The unit in line {@code row} of the list (the core has the first line when there is a socket). */
    @Nullable
    private UnitRef unitOf(ItemStack suit, int row) {
        int i = row - (!panel.rows.isEmpty() && panel.rows.get(0).core() ? 1 : 0);
        var units = SuitModules.installed(suit).units();
        return i < 0 || i >= units.size() ? null : units.get(i);
    }

    private int rowAt(double x, double y) {
        for (int i = 0; i < ArmoryLayout.ROWS; i++) if (ArmoryLayout.row(i).has(x, y)) return panel.scroll + i < panel.rows.size() ? panel.scroll + i : -1;
        return -1;
    }

    private void tip(List<Component> lines, String key, Object... args) { split(lines, I18n.get(key, args), ChatFormatting.GRAY); }

    private void split(List<Component> lines, String text, ChatFormatting colour) {
        for (var line : font.getSplitter().splitLines(text, 200, Style.EMPTY)) lines.add(Component.literal(line.getString()).withStyle(colour));
    }

    // ------------------------------------------------------------------ input

    private static int bayAt(double x, double y) {
        for (int i = 0; i < ArmoryLayout.BAYS; i++) if (ArmoryLayout.bay(i).has(x, y)) return i;
        return -1;
    }

    private static int action(double x, double y) {
        for (int i = 0; i < ArmoryLayout.ACTIONS; i++) if (ArmoryLayout.action(i).has(x, y)) return i;
        return -1;
    }

    private void send(int action, int index, String text) {
        PacketDistributor.sendToServer(new ArmoryActionPacket(menu.containerId, action, index, text));
        click();
    }

    private void click() {
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(mio_icif_sounds.UI_TOGGLE.get(), 1.0F, 0.8F));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double x = mouseX - leftPos, y = mouseY - topPos;
        if (panel.renaming && !ArmoryLayout.NAME.has(x, y)) endRename(true);
        int bay = bayAt(x, y);
        if (bay >= 0 && button <= 1) {
            if (!menu.getCarried().isEmpty()) drop(bay);
            else if (button == 0) choose(bay);
            return true;
        }
        if (button == 0 && press(x, y, mouseX, mouseY)) return true;
        // the places of a suit that flies are kept for it: the server would hand the piece back a moment later
        if (panel.suit().cue.out && !menu.getCarried().isEmpty() && looked(x, y)) return refused = true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** The last press was not passed on; an item is put down when the button comes up again, so that must not be passed on either. */
    private boolean refused;

    private static boolean looked(double x, double y) {
        for (int c = 0; c < ArmoryLayout.PIECES; c++) if (ArmoryLayout.piece(c).has(x, y)) return true;
        return false;
    }

    private void choose(int bay) {
        long now = Util.getMillis();
        boolean twice = bay == lastBay && now - lastClick < 400;
        lastBay = twice ? -1 : bay;
        lastClick = now;
        if (bay != chosen) {
            select(bay);
            click();
        }
        if (twice) startRename();
    }

    /** The item on the mouse goes into the suit of that bay: into a free place for it, else in exchange for what is there. */
    private void drop(int bay) {
        select(bay);
        Slot target = null;
        for (int c = 0; c < mio_icif_armory.PIECES; c++) {
            Slot slot = menu.getSlot(slotIndex(bay, c));
            if (!slot.mayPlace(menu.getCarried())) continue;
            if (!slot.hasItem()) {
                target = slot;
                break;
            }
            if (target == null) target = slot;
        }
        if (target != null && !panel.suits[bay].cue.out) slotClicked(target, target.index, 0, ClickType.PICKUP);
        read();
    }

    private boolean press(double x, double y, double mouseX, double mouseY) {
        for (int i = 0; i < ArmoryLayout.PAGES; i++) if (ArmoryLayout.tab(i).has(x, y)) {
            if (page != i) {
                showSide(i);
                click();
            }
            return true;
        }
        if (ArmoryLayout.NAME.has(x, y)) {
            if (!panel.renaming) {
                startRename();
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, 0);
        }
        int act = action(x, y);
        if (act >= 0) {
            if (refusals[act] == null) send(switch (act) {
                case WEAR -> ArmoryActionPacket.SUMMON;
                case SORTIE -> facts.out ? ArmoryActionPacket.RECALL : ArmoryActionPacket.SORTIE;
                case TAKE_IN -> ArmoryActionPacket.TAKE_IN;
                default -> ArmoryActionPacket.FIRST;
            }, chosen, "");
            return true;
        }
        return switch (page) {
            case ArmoryLayout.MODIFY -> pressModify(x, y);
            case ArmoryLayout.SETTINGS -> pressSettings(x, y);
            default -> {
                if (ArmoryLayout.REINFORCE.has(x, y)) {
                    if (panel.reinforce.can) send(ArmoryActionPacket.REINFORCE, chosen, "");
                    yield true;
                }
                yield menu.getCarried().isEmpty() && view.click(mouseX, mouseY, largeBox());
            }
        };
    }

    private int[] largeBox() {
        Box p = ArmoryLayout.PAGE;
        return new int[]{leftPos + p.x(), topPos + p.y(), p.w(), p.h()};
    }

    /** 0.1.11.446: the arrow keys go to the bays, pages and buttons (they changed the bay only). */
    @Override
    public void spots(Pointer.Spots out) {
        super.spots(out);
        for (int i = 0; i < ArmoryLayout.BAYS; i++) spot(out, ArmoryLayout.bay(i));
        for (int i = 0; i < ArmoryLayout.PAGES; i++) spot(out, ArmoryLayout.tab(i));
        for (int i = 0; i < ArmoryLayout.ACTIONS; i++) spot(out, ArmoryLayout.action(i));
        spot(out, ArmoryLayout.NAME);
        if (page == ArmoryLayout.SETTINGS) {
            for (int i = 0; i < 3; i++) spot(out, ArmoryLayout.access(i));
            spot(out, ArmoryLayout.UNBIND);
        } else if (page != ArmoryLayout.MODIFY) spot(out, ArmoryLayout.REINFORCE);
        else {
            for (int c = 0; c < mio_icif_armory.PIECES; c++) spot(out, ArmoryLayout.choice(c));
            if (piece >= 0) spot(out, ArmoryLayout.INSTALL);
            if (piece >= 0 && comparing) spot(out, ArmoryLayout.TABLE);
            else if (piece >= 0) for (int i = 0; i < ArmoryLayout.ROWS && panel.scroll + i < panel.rows.size(); i++) {
                ArmoryPanel.Row row = panel.rows.get(panel.scroll + i);
                if (row.out()) spot(out, ArmoryLayout.eject(i));
                if (row.core()) spot(out, ArmoryPanel.compare(i));
            }
        }
    }

    private static void spot(Pointer.Spots out, Box box) { out.add(box.x(), box.y(), box.w(), box.h()); }

    private boolean pressModify(double x, double y) {
        for (int c = 0; c < mio_icif_armory.PIECES; c++) if (ArmoryLayout.choice(c).has(x, y)) {
            if ((panel.pieces >> c & 1) != 0 && c != piece) {
                piece = c;
                panel.scroll = 0;
                comparing = false;
                read();
                click();
            }
            return true;
        }
        if (piece < 0) return false;
        if (ArmoryLayout.INSTALL.has(x, y)) {
            if (panel.install.can) send(ArmoryActionPacket.MOD_INSTALL, slotIndex(chosen, piece), "");
            return true;
        }
        if (comparing) {
            if (!ArmoryLayout.TABLE.has(x, y)) return false;
            comparing = false;
            read();
            click();
            return true;
        }
        int row = rowAt(x, y);
        if (row < 0) return false;
        ArmoryPanel.Row r = panel.rows.get(row);
        int at = row - panel.scroll, slot = slotIndex(chosen, piece);
        if (r.out() && ArmoryLayout.eject(at).has(x, y)) {
            if (r.core()) send(ArmoryActionPacket.MOD_REMOVE_CORE, slot, "");
            else send(ArmoryActionPacket.MOD_REMOVE_UNIT, slot << 8 | row - (panel.rows.get(0).core() ? 1 : 0), "");
        } else if (r.core() && ArmoryPanel.compare(at).has(x, y)) {
            comparing = true;
            read();
            click();
        }
        return true;
    }

    private boolean pressSettings(double x, double y) {
        for (int i = 0; i < 3; i++) if (ArmoryLayout.access(i).has(x, y)) {
            if (menu.automation().ordinal() != i) send(ArmoryActionPacket.AUTOMATION, i + 1, "");
            return true;
        }
        if (!ArmoryLayout.UNBIND.has(x, y)) return false;
        read();
        if (panel.unbind.can && twice.press("unbind")) send(ArmoryActionPacket.UNBIND, 0, "");
        return true;
    }

    private void startRename() {
        panel.renaming = true;
        renameBox.setValue(panel.suit().name);
        renameBox.visible = true;
        setFocused(renameBox);
        renameBox.setFocused(true);
        renameBox.moveCursorToEnd(false);
    }

    private void endRename(boolean keep) {
        if (!panel.renaming) return;
        panel.renaming = false;
        if (keep && !renameBox.getValue().equals(panel.suit().name)) send(ArmoryActionPacket.RENAME, chosen, renameBox.getValue());
        renameBox.visible = false;
        renameBox.setFocused(false);
        setFocused(null);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (panel.renaming) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_ESCAPE) endRename(key != GLFW.GLFW_KEY_ESCAPE);
            else renameBox.keyPressed(key, scan, modifiers);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return page == ArmoryLayout.VIEW && view.drag(dragX) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        view.release();
        if (refused) {
            refused = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double x = mouseX - leftPos, y = mouseY - topPos;
        if (page == ArmoryLayout.VIEW && view.scroll(mouseX, mouseY, scrollY, largeBox())) return true;
        if (page == ArmoryLayout.MODIFY && !comparing && ArmoryLayout.TABLE.has(x, y) && scrollY != 0) {
            panel.scroll -= (int) Math.signum(scrollY);
            read();
            return true;
        }
        if (ArmoryLayout.HALL.has(x, y) && scrollY != 0) {
            select(Math.floorMod(chosen - (int) Math.signum(scrollY), mio_icif_armory.SETS));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void removed() {
        endRename(true);
        super.removed();
    }
}
