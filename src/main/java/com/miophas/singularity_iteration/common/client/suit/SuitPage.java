// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.screen.CutText;
import com.miophas.singularity_iteration.common.client.screen.DspUi;
import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoClient;
import com.miophas.singularity_iteration.common.suit.ModuleText;
import com.miophas.singularity_iteration.common.suit.SuitControl;
import com.miophas.singularity_iteration.common.suit.SuitEnergyPool;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitProfile;
import com.miophas.singularity_iteration.common.suit.SuitSchemes;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.UnitState;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.common.suit.rule.Autonomy;
import com.miophas.singularity_iteration.common.suit.rule.Discipline;
import com.miophas.singularity_iteration.common.suit.rule.LoadRules;
import com.miophas.singularity_iteration.common.suit.rule.Reflex;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The suit page of the equipment console (0.1.11.447): the scheme that runs, and all it is made of. On the left the four pieces
 * with their bays and units, on the right the focus, the two action keys and how much the suit does by itself. What the page shows is what runs: a
 * click changes the suit at once, and the change belongs to the scheme that is on.
 */
public final class SuitPage {
    /** Size of the page inside the window of the console. */
    public static final int W = 286, H = 171;

    private static final int TAB_W = 54, TAB_H = 15, PIECE_Y = 23, PIECE_H = 36, PIECE_W = 168, SIDE_X = 176, SIDE_W = 106;
    private static final int FOCUS_Y = 31, SECOND_Y = 53, KEYS_Y = 67, KEY_H = 11, REFLEX_Y = 98, REFLEX_H = 7, LEVEL_H = 11, SIGN_W = 16, SIGN_H = 12;

    /** Something under the mouse. */
    private enum Kind { SCHEME, ARRANGE, UNIT, FOCUS, SECOND, KEY, LEVEL, SINGLY, REFLEX }
    private record Spot(Kind kind, int index, @Nullable String key, int x, int y, int w, int h) {
        boolean has(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final Font font = Minecraft.getInstance().font;
    private final List<Spot> spots = new ArrayList<>();
    private int left, top;
    /** 0.1.11.450: the single reflexes are shown in place of the four levels. */
    private boolean singly;

    private static LocalPlayer player() { return Minecraft.getInstance().player; }

    private static ItemStack piece(int slot) {
        ItemStack s = player().getItemBySlot(SuitEnergyPool.ARMOR_SLOTS[slot]);
        return SuitModules.isSuitPiece(s) ? s : ItemStack.EMPTY;
    }

    private static boolean wears() {
        for (int i = 0; i < 4; i++) if (!piece(i).isEmpty()) return true;
        return false;
    }

    private void small(GuiGraphics g, String text, int x, int y, int color) { DspUi.small(g, font, text, x, y, color); }
    private void fitted(GuiGraphics g, Component text, int x, int y, int w, int color) { CutText.draw(g, font, text.getString(), x, y, w, 0.75F, color); }

    // ------------------------------------------------------------------ what is where

    /** Lays the page out at a corner; drawing, clicks and the arrow keys all use these places. */
    private void place(int x, int y) {
        left = x;
        top = y;
        spots.clear();
        if (player() == null || SchemeClient.profile() == null || !wears()) return;
        SuitProfile p = SchemeClient.profile();
        for (int i = 0; i < Scheme.COUNT; i++) spots.add(new Spot(Kind.SCHEME, i, null, x + 4 + i * (TAB_W + 2), y + 4, TAB_W, TAB_H));
        if (custom(p.scheme)) spots.add(new Spot(Kind.ARRANGE, 0, null, x + W - 4 - TAB_W, y + 4, TAB_W, TAB_H));
        for (int i = 0; i < 4; i++) {
            List<UnitRef> units = SuitModules.installed(piece(i)).units();
            int step = step(units.size());
            for (int k = 0; k < units.size(); k++) spots.add(new Spot(Kind.UNIT, i, units.get(k).key(), x + 25 + k * step, y + PIECE_Y + i * PIECE_H + 15, Math.min(16, step), 18));
        }
        for (Discipline d : Discipline.VALUES) spots.add(new Spot(Kind.FOCUS, d.ordinal(), null, x + SIDE_X + 2 + d.ordinal() * (SIGN_W + 1), y + FOCUS_Y, SIGN_W, SIGN_H));
        if (computes()) for (Discipline d : Discipline.VALUES)
            spots.add(new Spot(Kind.SECOND, d.ordinal(), null, x + SIDE_X + 2 + d.ordinal() * (SIGN_W + 1), y + SECOND_Y, SIGN_W, SIGN_H));
        for (int i = 0; i < 2; i++) spots.add(new Spot(Kind.KEY, i, null, x + SIDE_X + 2, y + KEYS_Y + i * KEY_H, SIDE_W - 4, KEY_H));
        spots.add(new Spot(Kind.SINGLY, 0, null, x + SIDE_X + 2, y + REFLEX_Y - 9, SIDE_W - 4, 8));
        if (singly) for (Reflex r : Reflex.VALUES) spots.add(new Spot(Kind.REFLEX, r.ordinal(), null, x + SIDE_X + 2, y + REFLEX_Y + 1 + r.ordinal() * REFLEX_H, SIDE_W - 4, REFLEX_H));
        else for (Autonomy a : Autonomy.VALUES) spots.add(new Spot(Kind.LEVEL, a.ordinal(), null, x + SIDE_X + 3 + a.ordinal() * 25, y + REFLEX_Y + 1, 25, LEVEL_H));
    }

    private static int step(int units) { return units <= 8 ? 18 : Math.max(7, 146 / units); }
    private static boolean computes() { return SuitModules.isActive(player(), SuitModuleType.COMPUTE_CORE); }

    private static boolean custom(Scheme scheme) {
        for (int i = 0; i < 4; i++) if (!piece(i).isEmpty() && SuitSchemes.custom(piece(i), scheme)) return true;
        return false;
    }

    @Nullable
    private Spot at(double mx, double my) {
        // units may overlap when a piece holds many: the last one drawn is on top
        for (int i = spots.size() - 1; i >= 0; i--) if (spots.get(i).has(mx, my)) return spots.get(i);
        return null;
    }

    public void spots(Pointer.Spots out) { for (Spot s : spots) out.add(s.x, s.y, s.w, s.h); }

    /** The armor slot whose piece the mouse is on, for the figure beside the window; null when on none. */
    @Nullable
    public EquipmentSlot pointed(double mx, double my) {
        if (mx < left + 4 || mx >= left + 4 + PIECE_W) return null;
        int i = Mth.floor((my - top - PIECE_Y) / PIECE_H);
        return i < 0 || i > 3 || player() == null || piece(i).isEmpty() ? null : SuitEnergyPool.ARMOR_SLOTS[i];
    }

    // ------------------------------------------------------------------ drawing

    public void render(GuiGraphics g, int x, int y, int mx, int my) {
        place(x, y);
        DspUi.screen(g, x, y, W, H);
        SuitProfile p = SchemeClient.profile();
        if (spots.isEmpty() || p == null) {
            int line = y + 60;
            for (var s : font.split(Component.translatable("gui.mio_icif.suit_page.empty"), W - 60)) {
                g.drawString(font, s, x + (W - font.width(s)) / 2, line, DspUi.TEXT_DIM, false);
                line += 11;
            }
            return;
        }
        Spot hot = at(mx, my);
        for (Spot s : spots) switch (s.kind) {
            case SCHEME -> scheme(g, s, p, s == hot);
            case ARRANGE -> {
                g.fill(s.x, s.y, s.x + s.w, s.y + s.h, s == hot ? 0xFF1B3346 : DspUi.BG_HI);
                g.renderOutline(s.x, s.y, s.w, s.h, DspUi.FRAME);
                fitted(g, Component.translatable("gui.mio_icif.suit_page.arrange"), s.x + 4, s.y + 5, s.w - 8, DspUi.CYAN);
            }
            default -> { }
        }
        Set<String> after = hot != null && hot.kind == Kind.UNIT ? after(hot) : null;
        for (int i = 0; i < 4; i++) bay(g, i, hot != null && hot.kind == Kind.UNIT && hot.index == i ? after : null);
        for (Spot s : spots) if (s.kind == Kind.UNIT) unit(g, s, s == hot, hot != null && hot.kind == Kind.UNIT && hot.index == s.index ? after : null);
        side(g, p, hot);
    }

    private void scheme(GuiGraphics g, Spot s, SuitProfile p, boolean hot) {
        Scheme scheme = Scheme.byIndex(s.index);
        boolean on = p.scheme == scheme;
        int c = 0xFF000000 | scheme.color;
        g.fill(s.x, s.y, s.x + s.w, s.y + s.h, on ? 0xFF1B3346 : hot ? 0xFF16283A : DspUi.BG_HI);
        g.renderOutline(s.x, s.y, s.w, s.h, on ? c : DspUi.FRAME);
        DisciplineIcon.draw(g, scheme, s.x + 4, s.y + 4, on || hot ? c : DspUi.TEXT_DIM);
        fitted(g, Component.translatable(scheme.nameKey()), s.x + 14, s.y + 5, s.w - 17, on ? DspUi.TEXT : DspUi.TEXT_DIM);
        // the line under the running scheme fills until the suit can change again
        if (on) {
            long wait = Math.max(0, p.readyAt - player().level().getGameTime());
            float ready = 1 - Mth.clamp(wait / (float) SuitSchemes.SWITCH_GAP, 0, 1);
            g.fill(s.x + 1, s.y + s.h - 2, s.x + 1 + Math.round((s.w - 2) * ready), s.y + s.h - 1, c);
        }
    }

    /** What runs in the piece after the click: the same rule as on the server. Null when the click does nothing. */
    @Nullable
    private static Set<String> after(Spot s) {
        ItemStack piece = piece(s.index);
        UnitRef unit = UnitRef.byKey(s.key);
        if (unit == null || !unit.switchable()) return null;
        if (!SuitModules.runs(piece, s.key)) return SuitSchemes.started(piece, s.key);
        Set<String> run = new LinkedHashSet<>(SuitModules.runningKeys(piece));
        run.remove(s.key);
        return run;
    }

    private void bay(GuiGraphics g, int i, @Nullable Set<String> after) {
        int x = left + 4, y = top + PIECE_Y + i * PIECE_H;
        ItemStack piece = piece(i);
        g.fill(x, y, x + PIECE_W, y + PIECE_H - 2, 0x40000000);
        if (piece.isEmpty()) {
            fitted(g, Component.translatable("gui.mio_icif.suit_page.no_piece"), x + 21, y + 14, PIECE_W - 26, 0xFF4F6472);
            return;
        }
        g.renderItem(piece, x + 2, y + 8);
        LoadRules.Bay room = SuitModules.bay(piece);
        int all = room.outer() + room.inner(), w = PIECE_W - 26, bx = x + 21, by = y + 9;
        Set<String> run = after != null ? after : SuitModules.runningKeys(piece);
        int at = 0;
        boolean nano = SuitModules.isNanoPiece(piece);
        for (UnitRef u : SuitModules.installed(piece).units()) {
            if (!run.contains(u.key())) continue;
            int size = u.load(nano).size();
            boolean fresh = after != null && !SuitModules.runs(piece, u.key());
            for (int k = 0; k < size && at < all; k++, at++) cell(g, bx, by, w, all, at, room, 0xFF000000 | tint(u), fresh);
        }
        int used = at;
        for (; at < all; at++) cell(g, bx, by, w, all, at, room, 0xFF223546, false);
        String text = used + "/" + all;
        small(g, text, x + PIECE_W - 4 - DspUi.smallWidth(font, text), y + 2, after != null ? DspUi.CYAN : DspUi.TEXT_DIM);
        fitted(g, piece.getHoverName(), bx, y + 2, w - 24, DspUi.TEXT_DIM);
    }

    /** One cell of the bay; those of the inner bay (the lining of a quantum piece) stand lower. */
    private static void cell(GuiGraphics g, int x, int y, int w, int all, int i, LoadRules.Bay room, int color, boolean fresh) {
        int from = x + w * i / all, to = x + w * (i + 1) / all - 1, down = i >= room.outer() ? 1 : 0;
        g.fill(from, y + down, to, y + 3 + down, color);
        if (fresh && System.currentTimeMillis() / 250 % 2 == 0) g.fill(from, y + down, to, y + 3 + down, 0x80FFFFFF);
    }

    private static int tint(UnitRef u) { return u.discipline() == null ? u.color() : u.discipline().color; }

    private void unit(GuiGraphics g, Spot s, boolean hot, @Nullable Set<String> after) {
        UnitRef u = UnitRef.byKey(s.key);
        if (u == null) return;
        ItemStack piece = piece(s.index);
        boolean run = SuitModules.runs(piece, s.key), will = after == null ? run : after.contains(s.key);
        UnitState state = state(u, piece);
        int c = 0xFF000000 | tint(u);
        g.fill(s.x, s.y, s.x + 16, s.y + 17, hot ? 0xFF1B3346 : run ? 0xFF15293A : 0xFF0A121B);
        g.renderOutline(s.x, s.y, 16, 17, will != run ? 0xFFFFFFFF : run ? c : DspUi.FRAME);
        g.pose().pushPose();
        g.pose().translate(s.x + 2, s.y + 1, 0);
        g.pose().scale(0.75F, 0.75F, 1);
        g.renderItem(u.unitStack(SuitModules.tier(piece, s.key)), 0, 0);
        g.pose().popPose();
        if (!run) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(s.x + 1, s.y + 1, s.x + 15, s.y + 16, 0xA00A121B);
            g.pose().popPose();
        }
        // its level: dots under the picture; hollow while it does not work
        int level = u.builtin() == null || !run ? 0 : Math.max(1, SuitModules.level(player(), u.builtin()));
        for (int k = 0; k < level; k++) g.fill(s.x + 3 + k * 4, s.y + 14, s.x + 5 + k * 4, s.y + 16, state.active() ? 0xFF000000 | u.discipline().color : 0xFF56697A);
        if (state.fault()) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(s.x + 11, s.y + 1, s.x + 15, s.y + 5, 0xFF000000 | state.color);
            g.pose().popPose();
        }
    }

    /** The state of the unit in this very piece: a second one may run in another. */
    private static UnitState state(UnitRef u, ItemStack piece) { return SuitModules.runs(piece, u.key()) ? SuitModules.state(player(), u) : UnitState.STOWED; }

    private void side(GuiGraphics g, SuitProfile p, @Nullable Spot hot) {
        int x = left + SIDE_X;
        g.fill(x, top + PIECE_Y, x + SIDE_W, top + H - 4, 0x40000000);
        Discipline first = p.focus(p.scheme), second = p.second(p.scheme);
        heading(g, Component.translatable("gui.mio_icif.suit_page.focus"), Component.translatable(first.nameKey()), first.color, FOCUS_Y - 7);
        boolean computes = computes();
        Autonomy level = Autonomy.of(p.reflexes);
        heading(g, Component.translatable("gui.mio_icif.suit_page.second"),
            Component.translatable(computes && second != null ? second.nameKey() : "gui.mio_icif.suit_page.second.locked"), computes && second != null ? second.color : 0x8296A3, SECOND_Y - 7);
        if (!computes) for (Discipline d : Discipline.VALUES) DisciplineIcon.draw(g, d, x + 2 + d.ordinal() * (SIGN_W + 1) + 4, top + SECOND_Y + 2, 0xFF2B4152);
        for (Spot s : spots) {
            boolean on = s == hot;
            switch (s.kind) {
                case FOCUS, SECOND -> {
                    Discipline d = Discipline.VALUES[s.index];
                    boolean chosen = d == (s.kind == Kind.FOCUS ? first : second), resonant = p.resonates(player(), d);
                    int c = 0xFF000000 | d.color;
                    g.fill(s.x, s.y, s.x + s.w, s.y + s.h, chosen ? 0xFF1B3346 : on ? 0xFF16283A : DspUi.BG_HI);
                    if (chosen) g.renderOutline(s.x, s.y, s.w, s.h, c);
                    DisciplineIcon.draw(g, d, s.x + 4, s.y + 2, chosen || on ? c : resonant ? 0xB0000000 | d.color : 0xFF5E7686);
                }
                case KEY -> {
                    if (on) g.fill(s.x, s.y, s.x + s.w, s.y + s.h - 1, 0xFF16283A);
                    KeyMapping key = s.index == 0 ? NanoClient.PRIMARY_KEY : NanoClient.SECONDARY_KEY;
                    String label = key == null ? s.index == 0 ? "V" : "B" : key.getTranslatedKeyMessage().getString();
                    CutText.draw(g, font, label, s.x + 2, s.y + 2, 20, 0.75F, DspUi.CYAN);
                    int from = Math.min(24, DspUi.smallWidth(font, label) + 7);
                    fitted(g, action(s.index), s.x + from, s.y + 2, s.w - 14 - from, automatic(s.index) ? 0xFFA9C4D0 : DspUi.TEXT);   // the tooltip says "automatic"
                    small(g, "\u25C0\u25B6", s.x + s.w - 12, s.y + 2, on ? DspUi.CYAN : DspUi.CYAN_DIM);
                }
                case REFLEX -> {
                    Reflex r = Reflex.VALUES[s.index];
                    boolean active = p.reflex(r);
                    if (on) g.fill(s.x, s.y, s.x + s.w, s.y + s.h, 0xFF16283A);
                    fitted(g, Component.translatable(r.nameKey()), s.x + 2, s.y + 1, s.w - 22, active ? DspUi.TEXT : DspUi.TEXT_DIM);
                    int sx = s.x + s.w - 14, sy = s.y + 1;
                    g.fill(sx, sy, sx + 12, sy + 5, active ? 0xFF1F6B55 : 0xFF24343F);
                    g.fill(active ? sx + 7 : sx, sy, active ? sx + 12 : sx + 5, sy + 5, active ? 0xFF7CFFB2 : 0xFF7B8D99);
                }
                case LEVEL -> {   // one bar in four parts, lit up to the level
                    Autonomy a = Autonomy.VALUES[s.index];
                    boolean lit = level != null && a.ordinal() <= level.ordinal();
                    int c = 0xFF000000 | (level == null ? a : level).color;
                    g.fill(s.x, s.y + 3, s.x + s.w - 1, s.y + 8, lit ? c : on ? 0xFF2B4152 : 0xFF1B2A36);
                    if (a == level) g.renderOutline(s.x - 1, s.y + 1, s.w + 1, 9, DspUi.TEXT);
                }
                case SINGLY -> {
                    String more = Component.translatable("gui.mio_icif.suit_page.singly." + (singly ? "back" : "open")).getString();
                    fitted(g, Component.translatable("gui.mio_icif.suit_page.reflexes"), s.x + 2, s.y + 2, s.w - 8 - DspUi.smallWidth(font, more), DspUi.CYAN_DIM);
                    small(g, more, s.x + s.w - 2 - DspUi.smallWidth(font, more), s.y + 2, on ? DspUi.CYAN : DspUi.CYAN_DIM);
                }
                default -> { }
            }
        }
        if (singly) return;
        // the level under the mouse is explained before it is chosen
        Autonomy shown = hot != null && hot.kind == Kind.LEVEL ? Autonomy.VALUES[hot.index] : level;
        int line = top + REFLEX_Y + LEVEL_H + 3;
        fitted(g, Component.translatable(shown == null ? "suit.mio_icif.autonomy.own" : shown.nameKey()), x + 4, line, SIDE_W - 8, shown == null ? DspUi.TEXT : 0xFF000000 | shown.color);
        g.pose().pushPose();
        g.pose().translate(x + 4, line + 9, 0);
        g.pose().scale(0.75F, 0.75F, 1);
        int row = 0;
        for (var s : font.split(Component.translatable(shown == null ? "suit.mio_icif.autonomy.own.desc" : shown.descKey()), (int) ((SIDE_W - 8) / 0.75F))) if (row < 5) g.drawString(font, s, 0, row++ * 10, DspUi.TEXT_DIM, false);
        g.pose().popPose();
    }

    private void heading(GuiGraphics g, Component name, Component value, int color, int y) {
        int x = left + SIDE_X + 4;
        String v = value.getString(), n = name.getString();
        int vw = Math.min(SIDE_W - 12 - Math.min(40, DspUi.smallWidth(font, n)), DspUi.smallWidth(font, v));
        fitted(g, name, x, top + y, SIDE_W - 12 - vw, 0xFF5FA6C0);
        CutText.draw(g, font, v, x + SIDE_W - 8 - vw, top + y, vw + 1, 0.75F, 0xFF000000 | color);
    }

    // ------------------------------------------------------------------ the action keys

    /** What an action key fires, by name. */
    private static Component action(int slot) {
        var sync = NanoClient.sync();
        String choice = sync == null ? "" : slot == 0 ? sync.primaryChoice() : sync.secondaryChoice();
        String effective = sync == null ? "" : slot == 0 ? sync.primaryKey() : sync.secondaryKey();
        if (NanoSuit.CORE_BURST.equals(choice)) return Component.translatable("gui.mio_icif.equipment_console.burst_core");
        if (NanoSuit.SQUAD_FINISHER.equals(choice)) return Component.translatable("gui.mio_icif.equipment_console.burst_finisher");
        if (effective.isEmpty()) return Component.translatable("gui.mio_icif.equipment_console.burst_none");
        return Component.translatable(actionName(effective));
    }

    private static boolean automatic(int slot) {
        var sync = NanoClient.sync();
        return sync == null || (slot == 0 ? sync.primaryChoice() : sync.secondaryChoice()).isEmpty();
    }

    /** The name of the action of a unit. */
    public static String actionName(String key) {
        UnitRef unit = UnitRef.byKey(key);
        if (unit == null) return key;
        return QuantumActions.isAction(unit) ? QuantumActions.nameKey(unit) : unit.builtin() != null ? unit.nameKey() + ".action" : unit.nameKey();
    }

    /** Takes an action key through: automatic, each action of the running units, the core, the squad, nothing. */
    private static void cycle(int slot, int direction) {
        var sync = NanoClient.sync();
        List<String> options = new ArrayList<>();
        options.add("");
        for (UnitRef unit : NanoSuit.availableBursts(player())) options.add(unit.key());
        if (NanoClient.actingCore(player()) != null) options.add(NanoSuit.CORE_BURST);
        options.add(NanoSuit.SQUAD_FINISHER);
        options.add("-");
        String current = sync == null ? "" : slot == 0 ? sync.primaryChoice() : sync.secondaryChoice();
        int i = Math.max(0, options.indexOf(current));
        NanoClient.assign(slot, options.get(Math.floorMod(i + direction, options.size())));
    }

    // ------------------------------------------------------------------ input

    /** True when the click did something. @param button 0 left, 1 right (on an action key: the choice before) */
    public boolean click(double mx, double my, int button) {
        Spot s = at(mx, my);
        SuitProfile p = SchemeClient.profile();
        if (s == null || p == null || button > 1 || button == 1 && s.kind != Kind.KEY) return false;
        switch (s.kind) {
            case SCHEME -> {
                if (Scheme.byIndex(s.index) == p.scheme) return false;
                SchemeClient.send(SuitControl.Request.scheme(Scheme.byIndex(s.index)));
            }
            case ARRANGE -> SchemeClient.send(SuitControl.Request.arrange(p.scheme));
            case UNIT -> {
                if (after(s) == null) return false;
                SchemeClient.send(SuitControl.Request.unit(s.index, s.key, !SuitModules.runs(piece(s.index), s.key)));
            }
            case FOCUS -> {
                if (Discipline.VALUES[s.index] == p.focus(p.scheme)) return false;
                SchemeClient.send(SuitControl.Request.focus(p.scheme, Discipline.VALUES[s.index]));
            }
            case SECOND -> {
                if (Discipline.VALUES[s.index] == p.focus(p.scheme) || Discipline.VALUES[s.index] == p.second(p.scheme)) return false;
                SchemeClient.send(SuitControl.Request.second(p.scheme, Discipline.VALUES[s.index]));
            }
            case KEY -> cycle(s.index, button == 1 ? -1 : 1);
            case LEVEL -> {
                if (Autonomy.VALUES[s.index] == Autonomy.of(p.reflexes)) return false;
                SchemeClient.send(SuitControl.Request.autonomy(Autonomy.VALUES[s.index]));
            }
            case SINGLY -> singly = !singly;
            case REFLEX -> SchemeClient.send(SuitControl.Request.reflex(Reflex.VALUES[s.index], !p.reflex(Reflex.VALUES[s.index])));
        }
        return true;
    }

    // ------------------------------------------------------------------ tooltips

    private void lines(List<Component> out, Component text, ChatFormatting style) {
        for (var s : font.getSplitter().splitLines(text, 210, Style.EMPTY)) out.add(Component.literal(s.getString()).withStyle(style));
    }

    public void tooltip(GuiGraphics g, int mx, int my) {
        Spot s = at(mx, my);
        SuitProfile p = SchemeClient.profile();
        if (s == null || p == null) return;
        List<Component> tip = new ArrayList<>();
        switch (s.kind) {
            case SCHEME -> {
                Scheme scheme = Scheme.byIndex(s.index);
                tip.add(Component.translatable(scheme.nameKey()).withStyle(x -> x.withColor(scheme.color)));
                lines(tip, Component.translatable(scheme.nameKey() + ".desc"), ChatFormatting.GRAY);
                MutableComponent runs = Component.empty();
                for (int i = 0; i < 4; i++) if (!piece(i).isEmpty()) for (String key : SuitSchemes.units(piece(i), scheme)) {
                    UnitRef u = UnitRef.byKey(key);
                    if (u != null) runs.append(runs.getSiblings().isEmpty() ? "" : ", ").append(Component.translatable(u.nameKey()));
                }
                if (!runs.getSiblings().isEmpty()) lines(tip, Component.translatable("gui.mio_icif.suit_page.runs", runs), ChatFormatting.DARK_AQUA);
                if (custom(scheme)) tip.add(Component.translatable("gui.mio_icif.suit_page.custom").withStyle(ChatFormatting.DARK_GRAY));
            }
            case ARRANGE -> lines(tip, Component.translatable("gui.mio_icif.suit_page.arrange.tip"), ChatFormatting.GRAY);
            case UNIT -> unitTip(tip, s);
            case FOCUS, SECOND -> {
                Discipline d = Discipline.VALUES[s.index];
                tip.add(ModuleText.discipline(d));
                lines(tip, Component.translatable(d.descKey()), ChatFormatting.GRAY);
                lines(tip, Component.translatable("gui.mio_icif.suit_page.focus.tip"), ChatFormatting.DARK_GRAY);
            }
            case KEY -> {
                tip.add(automatic(s.index) ? action(s.index).copy().append(" ").append(Component.translatable("gui.mio_icif.equipment_console.burst_auto")) : action(s.index));
                lines(tip, Component.translatable("gui.mio_icif.suit_page.key.tip"), ChatFormatting.DARK_GRAY);
            }
            case LEVEL -> {
                Autonomy a = Autonomy.VALUES[s.index];
                tip.add(Component.translatable(a.nameKey()).withStyle(x -> x.withColor(a.color)));
                lines(tip, Component.translatable(a.descKey()), ChatFormatting.GRAY);
                MutableComponent does = Component.empty();
                for (Reflex r : Reflex.VALUES) if ((a.reflexes() & r.bit()) != 0) does.append(does.getSiblings().isEmpty() ? "" : ", ").append(Component.translatable(r.nameKey()));
                if (!does.getSiblings().isEmpty()) lines(tip, does, ChatFormatting.DARK_AQUA);
            }
            case SINGLY -> lines(tip, Component.translatable("gui.mio_icif.suit_page.singly.tip"), ChatFormatting.GRAY);
            case REFLEX -> {
                Reflex r = Reflex.VALUES[s.index];
                tip.add(Component.translatable(r.nameKey()));
                lines(tip, Component.translatable(r.descKey()), ChatFormatting.GRAY);
                tip.add(Component.translatable("gui.mio_icif.suit_page.singly.from", Component.translatable(Autonomy.of(r).nameKey())).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        g.renderComponentTooltip(font, tip, mx, my);
    }

    private void unitTip(List<Component> tip, Spot s) {
        UnitRef u = UnitRef.byKey(s.key);
        if (u == null) return;
        ItemStack piece = piece(s.index);
        UnitState state = state(u, piece);
        int tier = Math.max(1, SuitModules.tier(piece, s.key)), level = state.active() && u.builtin() != null ? SuitModules.level(player(), u.builtin()) : 0;
        MutableComponent name = Component.translatable(u.nameKey()).withStyle(x -> x.withColor(tint(u)));
        if (level > 0) name.append(Component.literal("  " + "I".repeat(level)).withStyle(ChatFormatting.WHITE));
        tip.add(name);
        tip.add(Component.translatable(state.key()).withStyle(x -> x.withColor(state.color)));
        if (state.fault() || state == UnitState.STANDBY) lines(tip, Component.translatable(state.helpKey()), ChatFormatting.DARK_GRAY);
        lines(tip, u.description(), ChatFormatting.GRAY);
        if (u.builtin() != null) {
            tip.addAll(ModuleText.figures(u.builtin(), tier));
            Component action = ModuleText.action(u.builtin());
            if (action != null) lines(tip, action, ChatFormatting.AQUA);
            Component couplings = ModuleText.couplings(u.builtin());
            if (couplings != null) tip.add(couplings.copy().withStyle(ChatFormatting.DARK_AQUA));
        }
        if (u.drainPerTick() > 0) tip.add(Component.translatable("module.mio_icif.tooltip.drain", u.drainPerTick()).withStyle(ChatFormatting.DARK_GRAY));
        if (!u.switchable()) { tip.add(Component.translatable("module.mio_icif.tooltip.structural").withStyle(ChatFormatting.DARK_GRAY)); return; }
        Set<String> after = after(s);
        if (after == null) { tip.add(Component.translatable("gui.mio_icif.suit_page.too_big").withStyle(ChatFormatting.RED)); return; }
        if (SuitModules.runs(piece, s.key)) { tip.add(Component.translatable("gui.mio_icif.suit_page.stow").withStyle(ChatFormatting.DARK_GRAY)); return; }
        MutableComponent gone = Component.empty();
        for (String key : SuitModules.runningKeys(piece)) if (!after.contains(key)) {
            UnitRef other = UnitRef.byKey(key);
            if (other != null) gone.append(gone.getSiblings().isEmpty() ? "" : ", ").append(Component.translatable(other.nameKey()));
        }
        if (gone.getSiblings().isEmpty()) tip.add(Component.translatable("gui.mio_icif.suit_page.start").withStyle(ChatFormatting.DARK_GRAY));
        else lines(tip, Component.translatable("gui.mio_icif.suit_page.start_for", gone), ChatFormatting.YELLOW);
    }
}
