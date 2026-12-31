package com.miophas.singularity_iteration.common.client.settings;

import com.miophas.singularity_iteration.common.client.screen.CutText;
import com.miophas.singularity_iteration.common.client.screen.SiGuiTheme;
import com.miophas.singularity_iteration.common.client.screen.UiSound;
import com.miophas.singularity_iteration.common.client.screen.VanillaFrame;
import com.miophas.singularity_iteration.common.client.screen.control.Fields;
import com.miophas.singularity_iteration.common.client.screen.control.Steps;
import com.miophas.singularity_iteration.common.client.screen.control.Twice;
import com.miophas.singularity_iteration.common.client.screen.mio_icif_screen;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.settings.SettingsCard;
import com.miophas.singularity_iteration.common.settings.SettingsCardItem;
import com.miophas.singularity_iteration.common.settings.SettingsPackets;
import com.miophas.singularity_iteration.common.settings.SettingsPackets.Change;
import com.miophas.singularity_iteration.common.settings.SettingsRecord;
import com.miophas.singularity_iteration.common.settings.SettingsService;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.446: the settings card, opened by using it in the air. Left: the records and the first settings of a machine; the chosen
 * one is pasted. Right: its settings, each with a tick that leaves it out of the paste. Below: the name, how far round the clicked
 * machine it pastes, and undo. The card in the hand is the only state; the server makes every change.
 */
public class SettingsCardScreen extends Screen {
    private static final String K = "gui.mio_icif.settings.";
    private static final int W = 310, H = 226, LEFT = 96, RX = 110, RW = W - RX - 8, ROWS = 12, ROW_H = 11, LIST_Y = 31;
    /** The server's card comes a moment after a change; until then the change is shown. */
    private static final long AHEAD_MS = 800;

    private final InteractionHand hand;
    private final Twice twice = new Twice();
    private final List<SiButton> records = new ArrayList<>();
    private NameBox name;
    private SiButton remove, reach, undo;
    private int scroll;
    private SettingsCard ahead;
    private long aheadUntil;

    public SettingsCardScreen(InteractionHand hand) {
        super(Component.translatable("item.mio_icif.normal.item_settings_card"));
        this.hand = hand;
    }

    private ItemStack stack() {
        var player = Minecraft.getInstance().player;
        return player == null ? ItemStack.EMPTY : player.getItemInHand(hand);
    }

    private SettingsCard card() { return ahead != null && Util.getMillis() < aheadUntil ? ahead : SettingsCardItem.read(stack()); }

    private void change(Change change, int index, int line, String text) {
        if (change != Change.UNDO) {
            ahead = SettingsPackets.changed(card(), change, index, line, text);
            aheadUntil = Util.getMillis() + AHEAD_MS;
        }
        PacketDistributor.sendToServer(new SettingsPackets.Edit(hand == InteractionHand.OFF_HAND, change.ordinal(), index, line, text));
        update();
    }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        records.clear();
        for (int i = 0; i <= SettingsCard.MAX_RECORDS; i++) {
            int index = i == SettingsCard.MAX_RECORDS ? SettingsCard.FACTORY : i;
            records.add(addRenderableWidget(new SiButton(x + 8, y + 20 + i * 16, LEFT, 15, Component.empty(), b -> {
                twice.forget();
                scroll = 0;
                Fields.leave(this);
                change(Change.CHOOSE, index, 0, "");
            }).sound(mio_icif_sounds.UI_SELECT)));
        }
        records.getLast().setTooltip(Tooltip.create(Component.translatable(K + "factory.help")));
        name = addRenderableWidget(new NameBox(x + 8, y + 136, LEFT, 14));
        remove = addRenderableWidget(new SiButton(x + 8, y + 153, LEFT, 14, Component.translatable(K + "remove"), b -> change(Change.REMOVE, card().chosen(), 0, "")).asks(twice));
        for (int i = 0; i < ROWS; i++) addRenderableWidget(new Row(x + RX + 2, y + LIST_Y + 2 + i * ROW_H, RW - 4, i));
        reach = addRenderableWidget(SiButton.choice(x + 8, y + 173, 180, 14, Component.empty(),
            by -> change(Change.REACH, Math.floorMod(card().reach() + by, SettingsCard.REACHES.length), 0, "")));
        reach.setTooltip(Tooltip.create(Component.translatable(K + "reach.help").append("\n").append(Steps.choiceHint())));
        undo = addRenderableWidget(new SiButton(x + W - 8 - 106, y + 173, 106, 14, Component.translatable(K + "undo"), b -> change(Change.UNDO, 0, 0, "")).sound(null));   // 0.1.11.451: the server answers
        undo.setTooltip(Tooltip.create(Component.translatable(K + "undo.help")));
        update();
    }

    /** The widgets say what the card holds now. */
    private void update() {
        if (name == null) return;
        SettingsCard card = card();
        SettingsRecord chosen = card.current();
        for (int i = 0; i < records.size(); i++) {
            boolean factory = i == SettingsCard.MAX_RECORDS;
            SettingsRecord record = !factory && i < card.records().size() ? card.records().get(i) : null;
            SiButton key = records.get(i);
            key.active = factory || record != null;
            key.selected(factory ? card.factory() : record != null && i == card.chosen());
            key.setMessage(factory ? Component.translatable(K + "factory") : record != null ? record.title() : Component.translatable(K + "empty"));
        }
        name.show(chosen);
        remove.visible = chosen != null;
        reach.setMessage(Component.translatable(K + "reach", card.blocks() == 0 ? Component.translatable(K + "reach.one") : Component.translatable(K + "reach.blocks", card.blocks())));
        scroll = Math.max(0, Math.min(scroll, (chosen == null ? 0 : chosen.lines().size()) - ROWS));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(stack().getItem() instanceof SettingsCardItem)) onClose();
        else update();
    }

    @Override
    public void onClose() {
        Fields.leave(this);
        super.onClose();
    }

    @Override
    public void removed() { SettingsPackets.forget(); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (Fields.plainKey(this, key, scan, modifiers)) return true;
        if (SettingsKeys.of(key) == SettingsService.Key.UNDO) {
            change(Change.UNDO, 0, 0, "");
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) { return Fields.typed(this, c, modifiers) || super.charTyped(c, modifiers); }

    @Override
    public boolean mouseClicked(double mx, double my, int button) { return Fields.clicked(this, mx, my, button) || super.mouseClicked(mx, my, button); }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int x = (width - W) / 2 + RX, y = (height - H) / 2 + LIST_Y;
        if (mx >= x && mx < x + RW && my >= y && my < y + ROWS * ROW_H + 4) {
            scroll -= Steps.wheel(sy);
            update();
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt);
        int x = (width - W) / 2, y = (height - H) / 2;
        VanillaFrame.panel(g, x, y, W, H);
        VanillaFrame.inset(g, x + RX, y + LIST_Y, RW, ROWS * ROW_H + 4, VanillaFrame.WELL);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int x = (width - W) / 2, y = (height - H) / 2;
        g.drawString(font, title, x + 8, y + 7, VanillaFrame.TITLE, false);
        SettingsCard card = card();
        SettingsRecord record = card.current();
        if (record != null) {
            String count = Component.translatable(K + "count", record.used(), record.lines().size()).getString();
            int cw = font.width(count);
            CutText.draw(g, font, record.machineName(), x + RX, y + 20, RW - cw - 6, SiGuiTheme.INK);
            g.drawString(font, count, x + RX + RW - cw, y + 20, SiGuiTheme.DIM, false);
            int more = record.lines().size() - ROWS;
            if (more > 0) {   // where in the list
                int track = ROWS * ROW_H + 2, thumb = Math.max(10, track * ROWS / record.lines().size());
                int ty = y + LIST_Y + 1 + (track - thumb) * scroll / more;
                g.fill(x + RX + RW - 3, ty, x + RX + RW - 1, ty + thumb, VanillaFrame.SHADOW);
            }
        } else {
            paragraph(g, Component.translatable(card.factory() ? K + "factory.help" : K + "blank.help"), x + RX + 5, y + LIST_Y + 6, RW - 10, ROWS);
        }
        var note = SettingsPackets.note(4000);
        paragraph(g, note != null ? note.text() : Component.translatable(card.blocks() > 0 ? K + "help_area" : K + "help"), x + 8, y + 192, W - 16, 3);
    }

    private void paragraph(GuiGraphics g, Component text, int x, int y, int w, int most) {
        var lines = font.split(text, w);
        for (int i = 0; i < Math.min(most, lines.size()); i++) g.drawString(font, lines.get(i), x, y + i * 9, SiGuiTheme.DIM, false);
    }

    /** The name of the chosen record; empty: the machine's own name. */
    private final class NameBox extends EditBox implements Fields.Entry {
        private String before = "";
        private int of = -2;

        NameBox(int x, int y, int w, int h) {
            super(SettingsCardScreen.this.font, x, y, w, h, Component.translatable(K + "name"));
            setMaxLength(SettingsRecord.MAX_NAME);
            setHint(Component.translatable(K + "name").withStyle(ChatFormatting.GRAY));
            setTooltip(Tooltip.create(Component.translatable(K + "name.help")));
        }

        void show(@Nullable SettingsRecord record) {
            visible = record != null;
            if (record == null || isFocused()) return;
            of = card().chosen();
            before = record.name();
            if (!getValue().equals(before)) setValue(before);
        }

        @Override public void undo() { setValue(before); }

        @Override
        public void setFocused(boolean focused) {
            boolean was = isFocused();
            super.setFocused(focused);
            if (!was || isFocused() || getValue().strip().equals(before)) return;
            before = getValue().strip();
            change(Change.NAME, of, 0, before);
        }
    }

    /** One setting of the chosen record: a click takes it out of the paste or back in. */
    private final class Row extends AbstractButton {
        private final int place;

        Row(int x, int y, int w, int place) {
            super(x, y, w, ROW_H, Component.empty());
            this.place = place;
        }

        private @Nullable SettingsRecord.Line line() {
            SettingsRecord record = card().current();
            return record != null && scroll + place < record.lines().size() ? record.lines().get(scroll + place) : null;
        }

        @Override
        protected boolean clicked(double mx, double my) { return line() != null && super.clicked(mx, my); }

        @Override
        public void onPress() { if (line() != null) change(Change.LINE, card().chosen(), scroll + place, ""); }

        @Override
        public void playDownSound(SoundManager sounds) { UiSound.play(mio_icif_sounds.UI_TOGGLE); }

        @Override
        public boolean isActive() { return super.isActive() && line() != null; }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            SettingsRecord.Line line = line();
            if (line == null) return;
            int x = getX(), y = getY(), ink = line.used() ? SiGuiTheme.INK : SiGuiTheme.DIM;
            if (isHoveredOrFocused()) g.fill(x, y, x + width - 2, y + height, 0x30FFFFFF);
            VanillaFrame.inset(g, x + 1, y + 1, 9, 9, line.used() ? SiGuiTheme.GOOD : VanillaFrame.WELL);
            int room = width - 18, nw = font.width(line.title()), vw = font.width(line.shown());
            // both in full when they fit; else the name gives way first, because the value is what a player compares
            int value = Math.min(vw, Math.max(room - 6 - (int) Math.ceil(nw * 0.7), room * 2 / 5));
            mio_icif_screen.drawFitted(g, font, line.title(), x + 13, y + 2, room - 6 - value, ink, false);
            mio_icif_screen.drawFittedRight(g, font, line.shown(), x + width - 4, y + 2, value, line.used() ? SiGuiTheme.ACCENT : SiGuiTheme.DIM, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            SettingsRecord.Line line = line();
            if (line != null) out.add(NarratedElementType.TITLE, Component.empty().append(line.title()).append(": ").append(line.shown()));
        }
    }
}
