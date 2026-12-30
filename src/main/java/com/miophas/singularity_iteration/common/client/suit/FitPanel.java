// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.screen.CutText;
import com.miophas.singularity_iteration.common.client.screen.DspUi;
import com.miophas.singularity_iteration.common.client.screen.SuitPreview;
import com.miophas.singularity_iteration.common.suit.Couplings;
import com.miophas.singularity_iteration.common.suit.FitPreview;
import com.miophas.singularity_iteration.common.suit.ModuleText;
import com.miophas.singularity_iteration.common.suit.SuitEnergyPool;
import com.miophas.singularity_iteration.common.suit.SuitModuleItem;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Rotations;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The panel beside the modification station (0.1.11.447): the piece as it stands, or with the unit in the slot or under the
 * mouse already in it, and what that changes: the bay, the figures, what has to stow and what begins to work together.
 */
public final class FitPanel {
    private static final int FIGURE_H = 116, GAP = 3, LINE = 8;

    public final SuitPreview.View view = new SuitPreview.View();
    private ArmorStand stand;
    private ItemStack piece = ItemStack.EMPTY, unitItem = ItemStack.EMPTY, shown = ItemStack.EMPTY;
    @Nullable private UnitRef unit;
    private int tier;
    @Nullable private FitPreview fit;
    private long readAt = Long.MIN_VALUE;

    /** Reads what is compared; the same stacks are read again once a tick. */
    public void read(ItemStack suit, ItemStack incoming) {
        long now = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime();
        if (suit == piece && incoming == unitItem && now == readAt) return;
        boolean changed = incoming.getItem() != unitItem.getItem();
        piece = suit;
        unitItem = incoming;
        readAt = now;
        unit = SuitModules.isSuitPiece(suit) ? UnitRef.ofItem(incoming) : null;
        tier = unit == null ? 0 : SuitModuleItem.tierOf(incoming);
        fit = unit == null ? null : FitPreview.of(suit, unit, tier, others(suit));
        ItemStack next = fit == null ? suit : fit.after();
        if (!ItemStack.isSameItemSameComponents(next, shown)) {
            shown = next;
            stand = null;
        }
        if (changed && unit != null) view.scan();
    }

    /** What runs in the other pieces the player wears: a coupling reaches over the whole suit. */
    private static Set<String> others(ItemStack suit) {
        Set<String> out = new LinkedHashSet<>();
        var player = Minecraft.getInstance().player;
        EquipmentSlot own = SuitModules.slotOf(suit);
        if (player != null) for (EquipmentSlot slot : SuitEnergyPool.ARMOR_SLOTS) if (slot != own) out.addAll(SuitModules.runningKeys(player.getItemBySlot(slot)));
        return out;
    }

    @Nullable public FitPreview fit() { return fit; }
    @Nullable public UnitRef unit() { return unit; }

    // ------------------------------------------------------------------ drawing

    private static int[] figureBox(int[] box) { return new int[] {box[0], box[1], box[2], FIGURE_H}; }

    public void render(GuiGraphics g, Font font, int[] box) {
        int[] top = figureBox(box);
        SuitPreview.background(g, font, top, "", "");
        CutText.draw(g, font, piece.isEmpty() ? Component.translatable("gui.mio_icif.fit.title").getString() : piece.getHoverName().getString(), top[0] + 4, top[1] + 4, top[2] - 8, 0.75F, 0xFF8FEFFF);
        if (SuitModules.isSuitPiece(piece)) figure(g, top);
        if (view.scanning()) SuitPreview.scanLine(g, top, SuitPreview.scanY(view));
        int y = box[1] + FIGURE_H + GAP, h = box[3] - FIGURE_H - GAP;
        DspUi.screen(g, box[0], y, box[2], h);
        text(g, font, box[0] + 5, y + 5, box[2] - 10, y + h - 4);
    }

    /** A stand wears the piece; the view goes to the part of the body it belongs to. */
    private void figure(GuiGraphics g, int[] box) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        EquipmentSlot slot = SuitModules.slotOf(piece);
        if (stand == null || stand.level() != level) {
            stand = new ArmorStand(EntityType.ARMOR_STAND, level);
            stand.setShowArms(true);
            stand.setNoBasePlate(true);
            stand.setInvisible(true);
            Rotations none = new Rotations(0, 0, 0);
            stand.setLeftArmPose(none);
            stand.setRightArmPose(none);
            stand.setLeftLegPose(none);
            stand.setRightLegPose(none);
            stand.setItemSlot(slot, shown.copy());
        }
        stand.tickCount = (int) (level.getGameTime() & 0x3FFFFFFF);
        // the middle of the piece above the soles, and how high it is, in blocks
        float middle = switch (slot) { case HEAD -> 1.70F; case CHEST -> 1.12F; case LEGS -> 0.62F; default -> 0.22F; };
        float high = switch (slot) { case HEAD -> 0.75F; case CHEST -> 1.05F; case LEGS -> 0.95F; default -> 0.65F; };
        float scale = (box[3] - 26) / high * 0.9F * view.zoom;
        SuitPreview.figure(g, box, stand, view.yaw, box[1] + 14 + (box[3] - 26) / 2F + middle * scale, scale, null);
    }

    private int line(GuiGraphics g, Font font, Component text, int x, int y, int w, int bottom, int color, int most) {
        int n = 0;
        for (var s : font.split(text, Math.round(w / 0.75F))) {
            if (n++ >= most || y + 6 > bottom) break;
            com.miophas.singularity_iteration.common.client.screen.SmallText.draw(g, font, s, x, y, 0.75F, color, false);
            y += LINE;
        }
        return y;
    }

    private static Component names(List<String> keys, boolean couplings) {
        MutableComponent out = Component.empty();
        for (String key : keys) {
            UnitRef u = couplings ? null : UnitRef.byKey(key);
            if (!couplings && u == null) continue;
            out.append(out.getSiblings().isEmpty() ? "" : ", ").append(Component.translatable(couplings ? Couplings.nameKey(key) : u.nameKey()));
        }
        return out;
    }

    private void text(GuiGraphics g, Font font, int x, int y, int w, int bottom) {
        if (!SuitModules.isSuitPiece(piece)) {
            line(g, font, Component.translatable("gui.mio_icif.fit.empty"), x, y, w, bottom, DspUi.TEXT_DIM, 6);
            return;
        }
        int[] before = FitPreview.load(piece);
        if (unit == null || fit == null) {
            int runs = SuitModules.runningKeys(piece).size(), all = SuitModules.installed(piece).units().size();
            y = line(g, font, Component.translatable("gui.mio_icif.fit.bay", before[0], before[1]), x, y, w, bottom, DspUi.TEXT, 1);
            y = line(g, font, Component.translatable("gui.mio_icif.fit.running", runs, all), x, y, w, bottom, DspUi.TEXT_DIM, 1);
            y = line(g, font, Component.translatable("gui.mio_icif.fit.drain", FitPreview.drain(piece)), x, y, w, bottom, DspUi.TEXT_DIM, 1);
            List<String> now = Couplings.of(SuitModules.runningKeys(piece));
            if (!now.isEmpty()) y = line(g, font, Component.translatable("gui.mio_icif.fit.couplings", names(now, true)), x, y + 2, w, bottom, DspUi.CYAN, 3);
            line(g, font, Component.translatable("gui.mio_icif.fit.hint"), x, Math.max(y + 2, bottom - 3 * LINE), w, bottom, DspUi.TEXT_DIM, 3);
            return;
        }
        int tint = 0xFF000000 | (unit.discipline() == null ? unit.color() : unit.discipline().color);
        CutText.draw(g, font, Component.translatable(unit.nameKey()).getString() + (tier >= 2 ? " II" : ""), x, y, w, 0.75F, tint);
        y += LINE + 1;
        List<Line> lines = changes(piece, unit, tier, fit);
        // when all of it does not fit, figures give way to what the piece does
        int rest = (int) lines.stream().filter(l -> !l.figure()).count(), figures = Math.max(1, (bottom - y) / LINE - rest - 1);
        for (Line l : lines) if (!l.figure() || figures-- > 0) y = line(g, font, l.text(), x, y, w, bottom, l.color(), l.most());
    }

    /** One line of what a unit changes; {@code most}: how many rows it may take. */
    public record Line(Component text, int color, int most, boolean figure) {}

    /** What {@code unit} changes in {@code piece}: the bay, its figures, new couplings, what gives way. The armory shows the same. */
    public static List<Line> changes(ItemStack piece, UnitRef unit, int tier, FitPreview fit) {
        List<Line> out = new ArrayList<>();
        if (fit.check() != SuitModules.InstallCheck.OK) {
            out.add(new Line(Component.translatable("gui.mio_icif.fit.no." + fit.check().name().toLowerCase(java.util.Locale.ROOT), ModuleText.slots(unit)), DspUi.ORANGE, 5, false));
            return out;
        }
        int[] before = FitPreview.load(piece), after = FitPreview.load(fit.after());
        out.add(new Line(Component.translatable("gui.mio_icif.fit.bay_change", before[0], after[0], after[1]), DspUi.TEXT, 1, false));
        Integer old = FitPreview.replaces(piece, unit, tier);
        if (unit.builtin() != null) for (Figure f : Figure.of(unit.builtin().blueprint())) {
            double now = f.at(tier), was = old == null ? 0 : f.at(old);
            if (now == 0 || now == was) continue;
            MutableComponent value = old == null ? ModuleText.value(f, tier) : ModuleText.change(f, old, tier);
            out.add(new Line(Component.translatable("figure.mio_icif.line", Component.translatable(f.key()), value), DspUi.TEXT_DIM, 1, true));
        }
        if (!fit.couplings().isEmpty()) out.add(new Line(Component.translatable("gui.mio_icif.fit.couplings_new", names(fit.couplings(), true)), DspUi.CYAN, 2, false));
        if (!fit.stowed().isEmpty()) out.add(new Line(Component.translatable("gui.mio_icif.fit.stows", names(fit.stowed(), false)), DspUi.ORANGE, 2, false));
        if (!fit.runs()) out.add(new Line(Component.translatable("gui.mio_icif.fit.stays_stowed"), DspUi.ORANGE, 2, false));
        return out;
    }
}
