// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.client.screen.GuiInk;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets;
import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets.Unit;
import com.miophas.singularity_iteration.common.armory.WingmanOrder;
import com.miophas.singularity_iteration.common.client.armory.WheelAction.Page;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * Quantum command wheel (0.1.10.2; 0.1.11.313 rework). Opens while the wheel key is held; the slot under the mouse runs when
 * the key is released (or on a click); the centre cancels.
 *
 * <p>0.1.11.313: three pages of at most eight slots turned by the mouse wheel ({@link Page#SQUAD}, {@link Page#SUIT},
 * {@link Page#GEAR}) and the mode sub-page; no fans. One cool HUD look: dark slots, one cyan for the hovered slot, grey for a
 * slot that cannot run, amber for one that misses something (the relay), red for a step that cannot be taken back, gold for
 * the finisher's charge. All text at the GUI's own scale (it was drawn at 0.4 to 0.55 and broke Chinese glyphs); the wheel's
 * size follows the screen instead. The vanilla HUD is hidden while it is open ({@link CommandWheelClient}). The chips above
 * select the squad or one Wingman (a click, or the keys 1 to 6 and 0 for all).
 */
public final class CommandWheelScreen extends Screen {
    /** 0.1.11.309 (audit U2): chips in one row above the wheel. */
    static final int CHIPS_PER_ROW = 7;
    private static final int SECTORS = 8;
    private static final float STEP = (float) (Math.PI * 2 / SECTORS), GAP = 0.03F;
    private static final int CYAN = 0x5CEBFF, TEXT = 0xDFE8EE, DIM = 0x75818A, AMBER = 0xFFB84D, RED = 0xFF6A5A, GOLD = 0xFFD24D;
    private static final int CHIP_W = 46, CHIP_H = 18;
    /** The mode colours (squad panel, holo table, chips). */
    private static final int[] MODE_COLORS = {0xFF5238, 0xFFB333, 0x4DE6FF};

    private final CommandWheelClient.Target target;
    private final int openedAt = SquadClient.ticks;
    private Page page;
    private int hover = -1, lastHover = -2;
    private boolean done, pinned;
    /** Layout of this frame: the radii, the scale (below 1 only on a very small screen) and the centre. */
    private float r0 = 34, r1 = 96, fit = 1;
    /** Chip and tab rectangles of the last frame (x, y, w, h), in wheel space. */
    private final List<float[]> chips = new ArrayList<>(), tabs = new ArrayList<>();
    private final List<UUID> chipIds = new ArrayList<>();
    /** 0.1.11.40 (U-1): the wheel key that opened the wheel is down; its repeats are not new presses. */
    private final HeldKeys.Repeats keys = new HeldKeys.Repeats().seed(CommandWheelClient.KEY);

    public CommandWheelScreen(CommandWheelClient.Target target) {
        super(Component.translatable("gui.siteration.command.title"));
        this.target = target;
        // 0.1.11.354 (bow modes): holding the Nano Bow, the wheel opens on its mode page
        this.page = WheelAction.holdingBow() ? Page.BOW
            : SquadClient.commander() && !SquadClient.orderable().isEmpty() ? Page.SQUAD : Page.SUIT;
    }

    @Override
    protected void init() {
        play(mio_icif_sounds.WHEEL_OPEN.get(), 1.0F, 0.55F);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void removed() {
        CommandWheelClient.waitForRelease();   // 0.1.11.40: a held wheel key must not open the wheel again
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, width, height, 0x9E04090C);
    }

    // ------------------------------------------------------------------ layout and state

    private float cx() { return width / 2F; }
    private float cy() { return height / 2F + 12; }

    /** The radii from the screen's height (the tabs and chips above, the line below); scaled only when it is too small. */
    private void layout() {
        float room = height / 2F - 36;
        if (room >= 56) {
            r1 = Math.min(96, (int) room);
            fit = 1;
        } else {
            r1 = 56;
            fit = Mth.clamp((height / 2F - 4) / (56 + 36), 0.5F, 1F);
        }
        r0 = Math.round(r1 * 0.36F);
    }

    private double lx(double mouseX) { return cx() + (mouseX - cx()) / fit; }
    private double ly(double mouseY) { return cy() + (mouseY - cy()) / fit; }

    private static float centre(int i) { return i * STEP; }

    private List<WheelAction> slots() { return page.slots; }

    private boolean orderable() { return !WheelAction.selected().isEmpty(); }

    private boolean enabled(WheelAction a) { return a.enabled(orderable(), target.entityId() >= 0); }

    /** 0.1.11.313 (captures): shows {@code page} ("SQUAD", "SUIT", "GEAR" or "MODE") with {@code slot} hovered (-1: none). */
    public void previewPage(String page, int slot) {
        this.page = Page.valueOf(page);
        this.hover = slot;
        this.pinned = true;
    }

    private void updateHover(double mouseX, double mouseY) {
        if (pinned) return;
        float dx = (float) (mouseX - cx()), dy = (float) (mouseY - cy());
        float r = Mth.sqrt(dx * dx + dy * dy);
        hover = -1;
        if (r < r0) return;
        float a = (float) Math.atan2(dx, -dy);
        if (a < 0) a += (float) (Math.PI * 2);
        int i = Math.floorMod(Math.round(a / STEP), SECTORS);
        if (i < slots().size()) hover = i;
    }

    private void turn(Page to) {
        if (page == to) return;
        page = to;
        hover = -1;
        play(mio_icif_sounds.WHEEL_SELECT.get(), 1.15F, 0.35F);
    }

    // ------------------------------------------------------------------ render

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int screenX, int screenY, float partial) {
        extractBackground(g, screenX, screenY, partial);
        layout();
        int mouseX = (int) Math.round(lx(screenX)), mouseY = (int) Math.round(ly(screenY));
        updateHover(mouseX, mouseY);
        int key = page.ordinal() * 10 + hover;
        if (key != lastHover && hover >= 0) play(mio_icif_sounds.WHEEL_SELECT.get(), 1.4F + 0.05F * hover, 0.25F);
        lastHover = key;
        float t = SquadClient.ticks + partial;
        float ease = Mth.clamp((t - openedAt) / 3F, 0, 1);
        float cx = cx(), cy = cy();
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(fit, fit);
        g.pose().translate(-cx, -cy);
        header(g, cx, cy, mouseX, mouseY);
        if (page != Page.GEAR && page != Page.BOW) unitChips(g, cx, cy - r1 - 26, mouseX, mouseY);
        for (int i = 0; i < slots().size(); i++) slot(g, i, cx, cy, ease);
        for (int i = slots().size(); i < SECTORS; i++)
            FcsDraw.sector(g, cx, cy, r0 + 3, r1, centre(i) - STEP / 2 + GAP, centre(i) + STEP / 2 - GAP, FcsDraw.argb(0x0A1014, 0.4F * ease));
        centrePanel(g, cx, cy);
        footer(g, cx, cy + r1 + 8);
        g.pose().popMatrix();
    }

    /** The page tabs (or the way back from the mode page) over the chips. */
    private void header(GuiGraphicsExtractor g, float cx, float cy, int mouseX, int mouseY) {
        tabs.clear();
        int y = (int) (cy - r1 - 44);
        if (page == Page.MODE) {
            String s = tr(Page.SQUAD.key()) + "  ›  " + tr(Page.MODE.key());
            g.text(font, s, (int) (cx - font.width(s) / 2F), y + 2, GuiInk.text(TEXT), true);
            return;
        }
        String scroll = tr("gui.siteration.command.page.scroll");
        int total = 0;
        Page[] turn = Page.turn();
        int[] w = new int[turn.length];
        for (int i = 0; i < w.length; i++) { w[i] = font.width(tr(turn[i].key())) + 16; total += w[i]; }
        int x = (int) (cx - total / 2F);
        for (int i = 0; i < w.length; i++) {
            Page p = turn[i];
            boolean on = p == page, hot = mouseX >= x && mouseX < x + w[i] && mouseY >= y && mouseY < y + 13;
            String s = tr(p.key());
            g.text(font, s, x + (w[i] - font.width(s)) / 2, y + 2, GuiInk.text(on ? 0xFFFFFF : hot ? TEXT : DIM), true);
            if (on) g.fill(x + 5, y + 12, x + w[i] - 5, y + 13, 0xFF000000 | CYAN);
            tabs.add(new float[]{x, y, w[i], 13, i});
            x += w[i];
        }
        g.text(font, scroll, x + 6, y + 2, GuiInk.text(DIM), false);
        if (page != Page.GEAR && page != Page.BOW && !SquadClient.units().isEmpty()) {   // the number keys, left of the tabs
            String pick = tr("gui.siteration.command.select_hint");
            g.text(font, pick, (int) (cx - total / 2F) - 6 - font.width(pick), y + 2, GuiInk.text(DIM), false);
        }
    }

    private void slot(GuiGraphicsExtractor g, int i, float cx, float cy, float ease) {
        WheelAction a = slots().get(i);
        boolean on = enabled(a), hot = hover == i;
        boolean missing = !on && a.needsRelay() && !SquadClient.full();
        float a0 = centre(i) - STEP / 2 + GAP, a1 = centre(i) + STEP / 2 - GAP;
        int fill, edge, ink;
        if (missing) { fill = FcsDraw.argb(0x281E0C, 0.9F); edge = FcsDraw.argb(AMBER, hot ? 0.9F : 0.45F); ink = AMBER; }
        else if (!on) { fill = FcsDraw.argb(0x0E1215, 0.86F); edge = FcsDraw.argb(0xFFFFFF, 0.08F); ink = DIM; }
        else if (hot) { fill = FcsDraw.argb(0x1E5462, 0.94F); edge = FcsDraw.argb(CYAN, 1F); ink = 0xFFFFFF; }
        else { fill = FcsDraw.argb(0x0A1014, 0.9F); edge = FcsDraw.argb(CYAN, 0.24F); ink = TEXT; }
        if (on && a.dangerous()) { edge = FcsDraw.argb(RED, hot ? 1F : 0.7F); if (!hot) ink = RED; }
        fill = scaleAlpha(fill, ease);
        FcsDraw.sector(g, cx, cy, r0 + 3, r1, a0, a1, fill);
        float w = hot ? 1.4F : 0.8F;
        FcsDraw.arc(g, cx, cy, r1, a0, a1, w, edge);
        FcsDraw.arc(g, cx, cy, r0 + 3, a0, a1, w, edge);
        edge(g, cx, cy, a0, w, edge);
        edge(g, cx, cy, a1, w, edge);
        if (a == WheelAction.FINISHER) {   // the charge as a gold rim
            var f = SquadClient.finisher();
            float k = Mth.clamp(f.charge() / 100F, 0, 1);
            if (k > 0) FcsDraw.arc(g, cx, cy, r1 + 3, a0, a0 + (a1 - a0) * k, 2F, FcsDraw.argb(GOLD, WheelAction.finisherReady() ? 1F : 0.55F));
        }
        // the top slot is narrow where its label sits (under the icon, toward the centre): that group moves outward
        float rm = (r0 + r1) / 2 + (i == 0 ? 9 : 3);
        int x = Math.round(cx + (float) Math.sin(centre(i)) * rm), y = Math.round(cy - (float) Math.cos(centre(i)) * rm);
        icon(g, a.icon, x, y - 9, 0xFF000000 | ink);
        List<FormattedCharSequence> lines = font.split(Component.translatable(a.label()), (int) (rm * 0.72F + 4));
        int n = Math.min(2, lines.size());
        for (int k = 0; k < n; k++) {
            FormattedCharSequence s = lines.get(k);
            g.text(font, s, x - font.width(s) / 2, y + 1 + k * 10, 0xFF000000 | ink, true);
        }
        if (a.current()) g.fill(x - 6, y + 2 + n * 10, x + 6, y + 3 + n * 10, 0xFF000000 | CYAN);
    }

    /** A side of a slot, from its inner to its outer ring. */
    private void edge(GuiGraphicsExtractor g, float cx, float cy, float a, float w, int argb) {
        float s = (float) Math.sin(a), c = (float) Math.cos(a), in = r0 + 3;
        FcsDraw.line(g, cx + s * in, cy - c * in, cx + s * r1, cy - c * r1, w, argb);
    }

    private static int scaleAlpha(int argb, float k) {
        int a = (int) (((argb >>> 24) & 0xFF) * k);
        return (a << 24) | (argb & 0xFFFFFF);
    }

    /** A 7×7 pixel icon, two GUI pixels a cell. */
    private static void icon(GuiGraphicsExtractor g, String bits, int x, int y, int argb) {
        int x0 = x - 7, y0 = y - 7;
        for (int i = 0; i < 49; i++) {
            if (bits.charAt(i) != '#') continue;
            int px = x0 + (i % 7) * 2, py = y0 + (i / 7) * 2;
            g.fill(px + 1, py + 1, px + 3, py + 3, argb & 0x50000000);   // shadow
            g.fill(px, py, px + 2, py + 2, argb);
        }
    }

    private void centrePanel(GuiGraphicsExtractor g, float cx, float cy) {
        FcsDraw.disc(g, cx, cy, r0, FcsDraw.argb(0x060B0E, 0.95F));
        FcsDraw.circle(g, cx, cy, r0, 0.8F, FcsDraw.argb(CYAN, 0.4F));
        String top, bottom;
        int bottomInk = CYAN;
        if (hover >= 0) top = tr(slots().get(hover).label());
        else top = tr(page.key());
        if (page == Page.MODE) { bottom = "◂ " + tr("gui.siteration.command.back"); bottomInk = DIM; }
        else if (page == Page.GEAR || page == Page.BOW) bottom = hover >= 0 ? "" : tr("gui.siteration.command.cancel");
        else {
            Unit one = SquadClient.selectedUnit();
            bottom = one == null ? Component.translatable("gui.siteration.command.all", WheelAction.selected().size()).getString() : SquadClient.label(one);
        }
        int max = (int) (r0 * 2 - 8);
        List<FormattedCharSequence> lines = font.split(Component.literal(top), max);
        int n = Math.min(2, lines.size()), y = (int) cy - 4 - n * 5;
        for (int k = 0; k < n; k++) {
            FormattedCharSequence s = lines.get(k);
            g.text(font, s, (int) (cx - font.width(s) / 2F), y + k * 10, 0xFFFFFFFF, true);
        }
        bottom = font.plainSubstrByWidth(bottom, max);
        g.text(font, bottom, (int) (cx - font.width(bottom) / 2F), y + n * 10 + 1, 0xFF000000 | bottomInk, false);
    }

    /** Selection chips above the wheel: ALL, then each Wingman (health, order, repair, rank). */
    private void unitChips(GuiGraphicsExtractor g, float cx, float y0, int mouseX, int mouseY) {
        chips.clear();
        chipIds.clear();
        List<Unit> units = SquadClient.units();
        int n = units.size() + 1, gap = 4;
        int rows = (n + CHIPS_PER_ROW - 1) / CHIPS_PER_ROW;
        float top = y0 - (rows - 1) * (CHIP_H + gap) - 4;
        int x = 0, y = 0;
        UUID sel = SquadClient.selected();
        for (int i = 0; i < n; i++) {
            if (i % CHIPS_PER_ROW == 0) {
                int inRow = Math.min(CHIPS_PER_ROW, n - i);
                x = Math.round(cx - (inRow * CHIP_W + (inRow - 1) * gap) / 2F);
                y = Math.round(top + (i / CHIPS_PER_ROW) * (CHIP_H + gap));
            }
            Unit u = i == 0 ? null : units.get(i - 1);
            UUID id = u == null ? WingmanCommandPackets.ALL : u.id();
            boolean selected = id.equals(sel), usable = u == null || u.where() == 0;
            boolean hot = mouseX >= x && mouseX < x + CHIP_W && mouseY >= y && mouseY < y + CHIP_H;
            g.fill(x, y, x + CHIP_W, y + CHIP_H, selected ? 0xEB1E5462 : hot ? 0xE0162630 : 0xD80A1014);
            int border = selected ? 0xFF000000 | CYAN : 0x385CEBFF;
            g.outline(x, y, CHIP_W, CHIP_H, border);
            String name = u == null ? tr("gui.siteration.command.chip_all") : SquadClient.label(u);
            g.text(font, name, x + 4, y + 3, GuiInk.text(usable ? 0xFFFFFF : 0xFF000000 | DIM), true);
            if (u != null) {
                for (int k = 0; k < u.rank(); k++) g.fill(x + CHIP_W - 4 - k * 3, y + 3, x + CHIP_W - 2 - k * 3, y + 6, 0xFF000000 | GOLD);
                if (u.where() != 0) {
                    String w = font.plainSubstrByWidth(SquadClient.whereText(u), CHIP_W - 6);
                    g.text(font, w, x + CHIP_W - 3 - font.width(w), y + CHIP_H - 9, 0xFF000000 | AMBER, false);
                } else {
                    g.fill(x + 3, y + CHIP_H - 4, x + CHIP_W - 3, y + CHIP_H - 2, 0x30FFFFFF);
                    g.fill(x + 3, y + CHIP_H - 4, x + 3 + Math.round((CHIP_W - 6) * Mth.clamp(u.health(), 0, 1)), y + CHIP_H - 2, 0xFF5CFF9A);
                    WingmanOrder o = SquadClient.order(u);
                    if (o != WingmanOrder.NONE) {
                        String s = tr(SquadClient.orderShortKey(o));
                        g.text(font, s, x + CHIP_W - 3 - font.width(s), y + 3, 0xFFFFE08A, false);
                    }
                }
            }
            if (usable) {
                chips.add(new float[]{x, y, CHIP_W, CHIP_H});
                chipIds.add(id);
            }
            x += CHIP_W + gap;
        }
    }

    /** One line under the wheel: what the hovered slot does, why it cannot run, or what is in the crosshair. */
    private void footer(GuiGraphicsExtractor g, float cx, float y) {
        Component line;
        int ink = 0xCDD6DC;
        if (hover >= 0) {
            WheelAction a = slots().get(hover);
            if (enabled(a)) line = a.describe();
            else if (a.needsRelay() && !SquadClient.full()) { line = Component.translatable("gui.siteration.command.need_relay"); ink = AMBER; }
            else { line = a.refusal(); ink = 0x8A959C; }
        } else {
            String tgt = target.entityId() >= 0 && target.entityName() != null
                ? String.format(Locale.ROOT, "%s  %.0fm", target.entityName().getString(), target.distance())
                : target.sky() ? tr("gui.siteration.command.sky") : String.format(Locale.ROOT, "%.0fm", target.distance());
            line = Component.translatable("gui.siteration.command.aim", tgt);
            ink = target.entityId() >= 0 ? 0xFF8A7A : 0x9FDFFF;
            int cd = SquadClient.recallCooldown();
            if (cd > 0 && page == Page.SUIT) line = Component.translatable("gui.siteration.command.recall_cd", (cd + 19) / 20);
        }
        String text = font.plainSubstrByWidth(line.getString(), (int) (width / fit) - 24);
        int w = font.width(text) + 14;
        int x = Math.round(cx - w / 2F), yy = Math.round(y);
        g.fill(x, yy, x + w, yy + 14, 0xE6060B0E);
        g.text(font, text, x + 7, yy + 3, 0xFF000000 | ink, false);
    }

    private String tr(String key) { return Component.translatable(key).getString(); }

    // ------------------------------------------------------------------ input

    private void run(boolean shift) {
        if (done) return;
        done = true;
        if (hover < 0) {
            if (page == Page.MODE) { turn(Page.SQUAD); done = false; return; }
            onClose();
            return;
        }
        WheelAction a = slots().get(hover);
        if (a == WheelAction.MODE_MENU && enabled(a)) { turn(Page.MODE); done = false; return; }
        UUID unit = SquadClient.selected();
        onClose();
        if (!enabled(a)) {
            if (minecraft != null && minecraft.player != null) minecraft.player.sendOverlayMessage(a.refusal());
            return;
        }
        a.run(unit, target, shift);
    }

    @Override
    public boolean keyReleased(KeyEvent keyEvent) {
        int keyCode = keyEvent.key();
        keys.release(keyCode);
        if (CommandWheelClient.KEY != null && CommandWheelClient.KEY.matches(keyEvent)) {
            // a quick tap leaves the wheel open for a click
            if (SquadClient.ticks - openedAt > 4 || hover >= 0) run(net.minecraft.client.Minecraft.getInstance().hasShiftDown());
            return true;
        }
        return super.keyReleased(keyEvent);
    }

    @Override
    public boolean keyPressed(KeyEvent keyEvent) {
        int keyCode = keyEvent.key();
        if (CommandWheelClient.KEY != null && CommandWheelClient.KEY.matches(keyEvent)) {
            if (keys.repeat(keyCode)) return true;   // 0.1.11.40 (U-1): a repeat of the held key, not a confirm
            run(net.minecraft.client.Minecraft.getInstance().hasShiftDown());
            return true;
        }
        // 0.1.11.313: a number key picks that Wingman, 0 the whole squad; the mouse wheel turns the pages now.
        // 0.1.11.321: the key is the W number on the card (as on the holo table), not the place in the row
        if (keyCode >= GLFW.GLFW_KEY_0 && keyCode <= GLFW.GLFW_KEY_9) {
            int k = keyCode - GLFW.GLFW_KEY_0;
            Unit unit = k == 0 ? null : SquadClient.byNumber(k);
            if (k == 0) SquadClient.select(WingmanCommandPackets.ALL);
            else if (unit != null) {
                UUID id = unit.id();
                SquadClient.select(id.equals(SquadClient.selected()) ? WingmanCommandPackets.ALL : id);
            } else return true;
            play(mio_icif_sounds.WHEEL_SELECT.get(), 1.0F, 0.4F);
            return true;
        }
        return super.keyPressed(keyEvent);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent mouseEvent, boolean doubleClick) {
        double screenX = mouseEvent.x();
        double screenY = mouseEvent.y();
        int button = mouseEvent.button();
        double mouseX = lx(screenX), mouseY = ly(screenY);
        if (button == 0) {
            for (int i = 0; i < chips.size(); i++) {
                float[] c = chips.get(i);
                if (mouseX >= c[0] && mouseX < c[0] + c[2] && mouseY >= c[1] && mouseY < c[1] + c[3]) {
                    SquadClient.select(chipIds.get(i));
                    play(mio_icif_sounds.WHEEL_SELECT.get(), 1.0F, 0.4F);
                    return true;
                }
            }
            for (float[] c : tabs) {
                if (mouseX >= c[0] && mouseX < c[0] + c[2] && mouseY >= c[1] && mouseY < c[1] + c[3]) {
                    turn(Page.turn()[(int) c[4]]);
                    return true;
                }
            }
            updateHover(mouseX, mouseY);
            run(net.minecraft.client.Minecraft.getInstance().hasShiftDown());
            return true;
        }
        if (button == 1) {   // back from the mode page, else close
            if (page == Page.MODE) turn(Page.SQUAD);
            else onClose();
            return true;
        }
        return super.mouseClicked(mouseEvent, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent mouseEvent) {
        double mouseX = mouseEvent.x();
        double mouseY = mouseEvent.y();
        if (CommandWheelClient.KEY != null && CommandWheelClient.KEY.matchesMouse(mouseEvent)) {
            updateHover(lx(mouseX), ly(mouseY));
            run(net.minecraft.client.Minecraft.getInstance().hasShiftDown());
            return true;
        }
        return super.mouseReleased(mouseEvent);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int i = 0;
        Page[] turn = Page.turn();
        for (int k = 0; k < turn.length; k++) if (turn[k] == page) i = k;
        turn(turn[Math.floorMod(i + (scrollY > 0 ? -1 : 1), turn.length)]);
        return true;
    }

    static int modeColor(int mode) {
        return mode >= 0 && mode < MODE_COLORS.length ? MODE_COLORS[mode] : 0xDDDDDD;
    }

    private void play(net.minecraft.sounds.SoundEvent sound, float pitch, float volume) {
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }
}
