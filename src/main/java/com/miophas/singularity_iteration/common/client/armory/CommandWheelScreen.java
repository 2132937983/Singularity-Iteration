// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.client.suit.SchemeClient;
import com.miophas.singularity_iteration.common.client.suit.SuitWheel;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoClient;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import com.miophas.singularity_iteration.common.client.screen.CutText;
import com.miophas.singularity_iteration.common.client.screen.SmallText;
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
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import net.minecraft.sounds.SoundEvent;

/**
 * Quantum command wheel (0.1.10.2; 0.1.11.313 rework). Opens while the wheel key is held; the slot under the mouse runs when
 * the key is released (or on a click); the centre cancels.
 *
 * <p>0.1.11.313: three pages of at most eight slots turned by the mouse wheel ({@link Page#SQUAD}, {@link Page#SUIT},
 * {@link Page#GEAR}) and the mode sub-page; no fans. One cool HUD look: dark slots, one cyan for the hovered slot, grey for a
 * slot that cannot run, amber for one that misses something (the relay), red for a step that cannot be taken back, gold for
 * the finisher's charge. All text at the GUI's own scale (it was drawn at 0.4 to 0.55 and broke Chinese glyphs); the wheel's
 * size follows the screen instead. The vanilla HUD is hidden while it is open ({@link CommandWheelClient}). The chips above
 * select the squad or one Wingman (a click, or the keys 1 to 6 and 0 for all); with Shift they add to the selection or
 * take out of it (0.1.11.445).
 */
public final class CommandWheelScreen extends Screen {
    /** 0.1.11.309 (audit U2): chips in one row above the wheel. */
    static final int CHIPS_PER_ROW = 7;
    private static final float GAP = 0.03F;
    private static final int CYAN = 0x5CEBFF, TEXT = 0xDFE8EE, DIM = 0x75818A, QUIET = 0x9BA7AF, AMBER = 0xFFB84D, RED = 0xFF6A5A, GOLD = 0xFFD24D;
    private static final int CHIP_W = 46, CHIP_H = 18;
    /** The mode colours (squad panel, holo table, chips). */
    private static final int[] MODE_COLORS = {0xFF5238, 0x4DE6FF};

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
    private final HeldKeys.Repeats keys;
    /** The key that opened the wheel, and whether it is the ring of the action key (0.1.11.447). */
    private final KeyMapping key;
    private final boolean ring;
    /** The wearer sneaked as the wheel opened: the feet go on doing so while the key is down. */
    final boolean sneaking = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isShiftKeyDown();
    /** Shift was up since the wheel opened: only a new press of it means "do it anyway", not the sneaking of before. */
    private boolean shiftFree;
    /** The slots of the page, read when it is turned to: they do not move under the mouse. */
    private List<WheelSlot> slots = List.of();

    /** The ring of the suit's actions, held open by {@code key}. */
    public static CommandWheelScreen ring(CommandWheelClient.Target target, KeyMapping key) { return new CommandWheelScreen(target, key, true); }

    public CommandWheelScreen(CommandWheelClient.Target target) { this(target, CommandWheelClient.KEY, false); }

    private CommandWheelScreen(CommandWheelClient.Target target, KeyMapping key, boolean ring) {
        super(Component.translatable("gui.mio_icif.command.title"));
        this.target = target;
        this.key = key;
        this.ring = ring;
        keys = new HeldKeys.Repeats().seed(key);
        // 0.1.11.354 (bow modes): holding the Nano Bow, the wheel opens on its mode page
        show(ring ? Page.ACTIONS : WheelAction.holdingBow() ? Page.BOW
            : SquadClient.commander() && !SquadClient.orderable().isEmpty() ? Page.SQUAD
            : SuitWheel.wearsSuit() ? Page.SCHEME : ArmsWheel.linked() ? Page.ARMS : Page.SUIT);
    }

    private void show(Page to) {
        page = to;
        slots = to.slots();
        hover = -1;
    }

    private boolean shift() { return shiftFree && hasShiftDown(); }

    /** True while the wheel is the ring of the action key {@code key}. */
    public boolean isRing() { return ring; }

    @Override
    protected void init() {
        play(mio_icif_sounds.WHEEL_OPEN.get(), 1.0F, 0.55F);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void removed() {
        if (ring) NanoClient.waitForRelease();
        else CommandWheelClient.waitForRelease();   // 0.1.11.40: a held wheel key must not open the wheel again
        CommandWheelClient.keepWalking();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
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

    /** 0.1.11.427: the slots of a page share the whole ring (it had eight places, whatever the page held). */
    private float step() { return (float) (Math.PI * 2 / Math.max(1, slots.size())); }

    private float centre(int i) { return i * step(); }

    private boolean orderable() { return !WheelAction.selected().isEmpty(); }

    private boolean enabled(WheelSlot a) { return a.enabled(orderable(), target.entityId() >= 0); }

    /** 0.1.11.313 (captures): shows {@code page} (a name of {@link Page}) with {@code slot} hovered (-1: none). */
    public void previewPage(String page, int slot) {
        show(Page.valueOf(page));
        this.hover = slot;
        this.pinned = true;
    }

    private void updateHover(double mouseX, double mouseY) {
        if (pinned) return;
        float dx = (float) (mouseX - cx()), dy = (float) (mouseY - cy());
        float r = Mth.sqrt(dx * dx + dy * dy);
        hover = -1;
        if (r < r0 || slots.isEmpty()) return;
        float a = (float) Math.atan2(dx, -dy);
        if (a < 0) a += (float) (Math.PI * 2);
        hover = Math.floorMod(Math.round(a / step()), slots.size());
    }

    private void turn(Page to) {
        if (page == to) return;
        show(to);
        play(mio_icif_sounds.WHEEL_SELECT.get(), 1.15F, 0.35F);
    }

    // ------------------------------------------------------------------ render

    @Override
    public void render(GuiGraphics g, int screenX, int screenY, float partial) {
        if (!hasShiftDown()) shiftFree = true;
        renderBackground(g, screenX, screenY, partial);
        layout();
        int mouseX = (int) Math.round(lx(screenX)), mouseY = (int) Math.round(ly(screenY));
        updateHover(mouseX, mouseY);
        int key = page.ordinal() * 10 + hover;
        if (key != lastHover && hover >= 0) play(mio_icif_sounds.WHEEL_SELECT.get(), 1.4F + 0.05F * hover, 0.25F);
        lastHover = key;
        float t = SquadClient.ticks + partial;
        float ease = Mth.clamp((t - openedAt) / 3F, 0, 1);
        float cx = cx(), cy = cy();
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(fit, fit, 1);
        g.pose().translate(-cx, -cy, 0);
        header(g, cx, cy, mouseX, mouseY);
        chips.clear();
        chipIds.clear();
        if (page.squad()) unitChips(g, cx, cy - r1 - 26, mouseX, mouseY);
        for (int i = 0; i < slots.size(); i++) slot(g, i, cx, cy, ease);
        centrePanel(g, cx, cy);
        footer(g, cx, cy + r1 + 8);
        g.pose().popPose();
    }

    /** The page tabs over the chips. */
    private void header(GuiGraphics g, float cx, float cy, int mouseX, int mouseY) {
        tabs.clear();
        int y = (int) (cy - r1 - 44);
        String scroll = tr("gui.mio_icif.command.page.scroll");
        int total = 0;
        Page[] turn = Page.turn(ring);
        int[] w = new int[turn.length];
        for (int i = 0; i < w.length; i++) { w[i] = font.width(tr(turn[i].key())) + 16; total += w[i]; }
        int x = (int) (cx - total / 2F);
        for (int i = 0; i < w.length; i++) {
            Page p = turn[i];
            boolean on = p == page, hot = mouseX >= x && mouseX < x + w[i] && mouseY >= y && mouseY < y + 13;
            String s = tr(p.key());
            g.drawString(font, s, x + (w[i] - font.width(s)) / 2, y + 2, on ? 0xFFFFFF : hot ? TEXT : QUIET, true);
            if (on) g.fill(x + 5, y + 12, x + w[i] - 5, y + 13, 0xFF000000 | CYAN);
            tabs.add(new float[]{x, y, w[i], 13, i});
            x += w[i];
        }
        if (cx + (x + 6 + font.width(scroll) - cx) * fit <= width) g.drawString(font, scroll, x + 6, y + 2, QUIET, false);
        if (page.squad() && !SquadClient.units().isEmpty()) {   // the number keys, left of the tabs
            String pick = tr("gui.mio_icif.command.select_hint");
            float left = cx - total / 2F - 6 - font.width(pick);
            if (cx + (left - cx) * fit >= 2) g.drawString(font, pick, (int) left, y + 2, DIM, false);
        }
    }

    private void slot(GuiGraphics g, int i, float cx, float cy, float ease) {
        WheelSlot a = slots.get(i);
        boolean on = enabled(a), hot = hover == i;
        boolean missing = !on && a.needsRelay() && !SquadClient.full();
        float a0 = centre(i) - step() / 2 + GAP, a1 = centre(i) + step() / 2 - GAP;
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
        if (a == WheelAction.FINISHER || ring && page == Page.ACTIONS) {   // the charge as a rim
            float k = Mth.clamp(a.charged(), 0, 1);
            int rim = a == WheelAction.FINISHER ? GOLD : CYAN;
            if (k > 0) FcsDraw.arc(g, cx, cy, r1 + 3, a0, a0 + (a1 - a0) * k, 2F, FcsDraw.argb(rim, k >= 1 ? 1F : 0.55F));
        }
        // the top slot is narrow where its label sits (under the icon, toward the centre): that group moves outward
        float rm = (r0 + r1) / 2 + (i == 0 ? 9 : 3);
        int x = Math.round(cx + (float) Math.sin(centre(i)) * rm), y = Math.round(cy - (float) Math.cos(centre(i)) * rm);
        ItemStack unit = a.item();
        if (unit.isEmpty()) icon(g, a.sign(), x, y - 9, 0xFF000000 | ink);
        else {
            if (!on) RenderSystem.setShaderColor(0.45F, 0.48F, 0.52F, 1);
            g.renderItem(unit, x - 8, y - 17);
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
        // a name that would be cut or broken inside a word is written smaller
        Component name = a.text(target);
        int room = (int) (rm * 0.72F + 4);
        List<FormattedCharSequence> lines = font.split(name, room);
        float scale = lines.size() <= 2 && wholeWords(name.getString(), room) ? 1 : 0.75F;
        if (scale < 1) lines = font.split(name, (int) (room / scale));
        int n = Math.min(scale < 1 ? 3 : 2, lines.size()), step = scale < 1 ? 8 : 10;
        for (int k = 0; k < n; k++) {
            FormattedCharSequence s = lines.get(k);
            if (scale < 1) SmallText.draw(g, font, s, x - font.width(s) * scale / 2, y + 1 + k * step, scale, 0xFF000000 | ink, true);
            else g.drawString(font, s, x - font.width(s) / 2, y + 1 + k * step, 0xFF000000 | ink, true);
        }
        if (a.current()) g.fill(x - 6, y + 2 + n * step, x + 6, y + 3 + n * step, 0xFF000000 | CYAN);
    }

    private boolean wholeWords(String text, int room) {
        for (String word : text.split(" ")) if (font.width(word) > room && word.codePointAt(0) < 0x2E80) return false;
        return true;
    }

    /** A side of a slot, from its inner to its outer ring. */
    private void edge(GuiGraphics g, float cx, float cy, float a, float w, int argb) {
        float s = (float) Math.sin(a), c = (float) Math.cos(a), in = r0 + 3;
        FcsDraw.line(g, cx + s * in, cy - c * in, cx + s * r1, cy - c * r1, w, argb);
    }

    private static int scaleAlpha(int argb, float k) {
        int a = (int) (((argb >>> 24) & 0xFF) * k);
        return (a << 24) | (argb & 0xFFFFFF);
    }

    /** A 7×7 pixel icon, two GUI pixels a cell. */
    private static void icon(GuiGraphics g, String bits, int x, int y, int argb) {
        int x0 = x - 7, y0 = y - 7;
        for (int i = 0; i < 49; i++) {
            if (bits.charAt(i) != '#') continue;
            int px = x0 + (i % 7) * 2, py = y0 + (i / 7) * 2;
            g.fill(px + 1, py + 1, px + 3, py + 3, argb & 0x50000000);   // shadow
            g.fill(px, py, px + 2, py + 2, argb);
        }
    }

    private void centrePanel(GuiGraphics g, float cx, float cy) {
        FcsDraw.disc(g, cx, cy, r0, FcsDraw.argb(0x060B0E, 0.95F));
        FcsDraw.circle(g, cx, cy, r0, 0.8F, FcsDraw.argb(CYAN, 0.4F));
        String top, bottom;
        if (hover >= 0) top = slots.get(hover).text(target).getString();
        else top = tr(page.key());
        if (!page.squad()) bottom = hover >= 0 ? "" : tr("gui.mio_icif.command.cancel");
        else {
            String picked = SquadClient.selectedLabel();
            bottom = picked == null ? Component.translatable("gui.mio_icif.command.all", WheelAction.selected().size()).getString() : picked;
        }
        int max = (int) (r0 * 2 - 8);
        List<FormattedCharSequence> lines = font.split(Component.literal(top), max);
        int n = Math.min(2, lines.size()), y = (int) cy - 4 - n * 5;
        for (int k = 0; k < n; k++) {
            FormattedCharSequence s = lines.get(k);
            g.drawString(font, s, (int) (cx - font.width(s) / 2F), y + k * 10, 0xFFFFFF, true);
        }
        CutText.draw(g, font, bottom, (int) (cx - Math.min(max, font.width(bottom)) / 2F), y + n * 10 + 1, max, 1, 0xFF000000 | CYAN);
    }

    /** Selection chips above the wheel: ALL, then each Wingman (health, order, repair, rank). */
    private void unitChips(GuiGraphics g, float cx, float y0, int mouseX, int mouseY) {
        List<Unit> units = SquadClient.units();
        int n = units.size() + 1, gap = 4;
        int rows = (n + CHIPS_PER_ROW - 1) / CHIPS_PER_ROW;
        float top = y0 - (rows - 1) * (CHIP_H + gap) - 4;
        int x = 0, y = 0;
        for (int i = 0; i < n; i++) {
            if (i % CHIPS_PER_ROW == 0) {
                int inRow = Math.min(CHIPS_PER_ROW, n - i);
                x = Math.round(cx - (inRow * CHIP_W + (inRow - 1) * gap) / 2F);
                y = Math.round(top + (i / CHIPS_PER_ROW) * (CHIP_H + gap));
            }
            Unit u = i == 0 ? null : units.get(i - 1);
            UUID id = u == null ? WingmanCommandPackets.ALL : u.id();
            boolean selected = SquadClient.selected(id), usable = u == null || u.where() == 0;
            boolean hot = mouseX >= x && mouseX < x + CHIP_W && mouseY >= y && mouseY < y + CHIP_H;
            g.fill(x, y, x + CHIP_W, y + CHIP_H, selected ? 0xEB1E5462 : hot ? 0xE0162630 : 0xD80A1014);
            int border = selected ? 0xFF000000 | CYAN : 0x385CEBFF;
            g.renderOutline(x, y, CHIP_W, CHIP_H, border);
            String name = u == null ? tr("gui.mio_icif.command.chip_all") : SquadClient.label(u);
            g.drawString(font, name, x + 4, y + 3, usable ? 0xFFFFFF : 0xFF000000 | DIM, true);
            if (u != null) {
                for (int k = 0; k < u.rank(); k++) g.fill(x + CHIP_W - 4 - k * 3, y + 3, x + CHIP_W - 2 - k * 3, y + 6, 0xFF000000 | GOLD);
                if (u.where() != 0) {
                    String w = CutText.fit(font, SquadClient.whereText(u), CHIP_W - 6);
                    g.drawString(font, w, x + CHIP_W - 3 - font.width(w), y + CHIP_H - 9, 0xFF000000 | AMBER, false);
                } else {
                    g.fill(x + 3, y + CHIP_H - 4, x + CHIP_W - 3, y + CHIP_H - 2, 0x30FFFFFF);
                    g.fill(x + 3, y + CHIP_H - 4, x + 3 + Math.round((CHIP_W - 6) * Mth.clamp(u.health(), 0, 1)), y + CHIP_H - 2, 0xFF5CFF9A);
                    WingmanOrder o = SquadClient.order(u);
                    if (o != WingmanOrder.NONE) {
                        String s = tr(SquadClient.orderShortKey(o));
                        g.drawString(font, s, x + CHIP_W - 3 - font.width(s), y + 3, 0xFFFFE08A, false);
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

    /** One line under the wheel, two when it is long: what the hovered slot does, why it cannot run, or what is in the crosshair. */
    private void footer(GuiGraphics g, float cx, float y) {
        Component line;
        int ink = 0xCDD6DC;
        if (hover >= 0) {
            WheelSlot a = slots.get(hover);
            if (enabled(a)) line = a.describe();
            else if (a.needsRelay() && !SquadClient.full()) { line = Component.translatable("gui.mio_icif.command.need_relay"); ink = AMBER; }
            else { line = a.refusal(); ink = 0x8A959C; }
        } else {
            String tgt = target.entityId() >= 0 && target.entityName() != null
                ? String.format(Locale.ROOT, "%s  %.0f m", target.entityName().getString(), target.distance())
                : target.sky() ? tr("gui.mio_icif.command.sky") : String.format(Locale.ROOT, "%.0f m", target.distance());
            line = page == Page.ARMS ? Component.translatable("gui.mio_icif.command.arms.hint") : page == Page.ACTIONS ? Component.translatable("gui.mio_icif.command.ring_hint")
                : page == Page.SCHEME && SchemeClient.profile() != null ? Component.translatable("gui.mio_icif.command.scheme_now", Component.translatable(SchemeClient.profile().scheme.nameKey()))
                : Component.translatable("gui.mio_icif.command.aim", tgt);
            ink = page != Page.ACTIONS && page != Page.SCHEME && page != Page.ARMS && target.entityId() >= 0 && !target.friend() ? 0xFF8A7A : 0x9FDFFF;
            int cd = SquadClient.recallCooldown();
            if (cd > 0 && page == Page.SUIT) line = Component.translatable("gui.mio_icif.command.recall_cd", (cd + 19) / 20);
        }
        List<FormattedCharSequence> lines = font.split(line, (int) (width / fit) - 24);
        int n = Math.min(2, lines.size()), w = 14;
        for (int k = 0; k < n; k++) w = Math.max(w, font.width(lines.get(k)) + 14);
        int x = Math.round(cx - w / 2F), yy = Math.round(Math.min(y, cy() + (height - cy()) / fit - 5 - n * 10));
        g.fill(x, yy, x + w, yy + 4 + n * 10, 0xE6060B0E);
        for (int k = 0; k < n; k++) g.drawString(font, lines.get(k), Math.round(cx - font.width(lines.get(k)) / 2F), yy + 3 + k * 10, 0xFF000000 | ink, false);
    }

    private String tr(String key) { return Component.translatable(key).getString(); }

    // ------------------------------------------------------------------ input

    private void run(boolean shift) {
        if (done) return;
        done = true;
        if (hover < 0) {
            onClose();
            return;
        }
        WheelSlot a = slots.get(hover);
        onClose();
        if (!enabled(a)) {
            if (minecraft != null && minecraft.player != null) minecraft.player.displayClientMessage(a.refusal(), true);
            return;
        }
        a.run(target, shift);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        keys.release(keyCode);
        if (key != null && key.matches(keyCode, scanCode)) {
            // a quick tap leaves the wheel open for a click
            if (SquadClient.ticks - openedAt > 4 || hover >= 0) run(shift());
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (key != null && key.matches(keyCode, scanCode)) {
            if (keys.repeat(keyCode)) return true;   // 0.1.11.40 (U-1): a repeat of the held key, not a confirm
            run(shift());
            return true;
        }
        // 0.1.11.313: a number key picks that Wingman, 0 the whole squad; the mouse wheel turns the pages now.
        // 0.1.11.321: the key is the W number on the card (as on the holo table), not the place in the row
        if (page.squad() && keyCode >= GLFW.GLFW_KEY_0 && keyCode <= GLFW.GLFW_KEY_9) {
            int k = keyCode - GLFW.GLFW_KEY_0;
            Unit unit = k == 0 ? null : SquadClient.byNumber(k);
            if (k == 0) SquadClient.select(WingmanCommandPackets.ALL, false);
            else if (unit != null) SquadClient.select(unit.id(), shift() || hasControlDown());   // 0.1.11.445: more than one
            else return true;
            play(mio_icif_sounds.WHEEL_SELECT.get(), 1.0F, 0.4F);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double screenX, double screenY, int button) {
        double mouseX = lx(screenX), mouseY = ly(screenY);
        if (button == 0) {
            for (int i = 0; i < chips.size(); i++) {
                float[] c = chips.get(i);
                if (mouseX >= c[0] && mouseX < c[0] + c[2] && mouseY >= c[1] && mouseY < c[1] + c[3]) {
                    SquadClient.select(chipIds.get(i), shift() || hasControlDown());
                    play(mio_icif_sounds.WHEEL_SELECT.get(), 1.0F, 0.4F);
                    return true;
                }
            }
            for (float[] c : tabs) {
                if (mouseX >= c[0] && mouseX < c[0] + c[2] && mouseY >= c[1] && mouseY < c[1] + c[3]) {
                    turn(Page.turn(ring)[(int) c[4]]);
                    return true;
                }
            }
            updateHover(mouseX, mouseY);
            run(shift());
            return true;
        }
        if (button == 1) {
            onClose();
            return true;
        }
        return super.mouseClicked(screenX, screenY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (key != null && key.matchesMouse(button)) {
            updateHover(lx(mouseX), ly(mouseY));
            run(shift());
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int i = 0;
        Page[] turn = Page.turn(ring);
        for (int k = 0; k < turn.length; k++) if (turn[k] == page) i = k;
        turn(turn[Math.floorMod(i + (scrollY > 0 ? -1 : 1), turn.length)]);
        return true;
    }

    static int modeColor(int mode) {
        return mode >= 0 && mode < MODE_COLORS.length ? MODE_COLORS[mode] : 0xDDDDDD;
    }

    private void play(SoundEvent sound, float pitch, float volume) {
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }
}
