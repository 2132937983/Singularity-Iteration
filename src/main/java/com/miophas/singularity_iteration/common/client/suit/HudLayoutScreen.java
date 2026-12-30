// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.screen.control.Fields;
import com.miophas.singularity_iteration.common.client.hud.Brow;
import com.miophas.singularity_iteration.common.client.hud.Horizon;
import com.miophas.singularity_iteration.common.client.hud.HudFocus;
import com.miophas.singularity_iteration.common.client.hud.HudIcon;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.HudView;
import com.miophas.singularity_iteration.common.client.hud.Roster;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * The visor on the bench: every movable part is drawn as in flight, with made-up values, and dragged where the wearer wants it; size,
 * strength, tone, how much it says and how it swings are set in the middle and seen at once. Places are kept as fractions of the
 * screen in the client config.
 */
public class HudLayoutScreen extends Screen {
    private static final String KEY = "screen.mio_icif.hud_layout.";
    @Nullable private final Screen parent;
    @Nullable private FcsClientConfig.Panel dragging;
    private double grabDx, grabDy;

    public HudLayoutScreen(@Nullable Screen parent) {
        super(Component.translatable("screen.mio_icif.hud_layout"));
        this.parent = parent;
    }

    // ------------------------------------------------------------------ controls

    private static final int WIDE = 118, ROW = 22;

    @Override
    protected void init() {
        int l = width / 2 - WIDE - 2, r = width / 2 + 2, y = height / 2 - 3 * ROW + 6;   // clear of the sight, which stands below the middle
        addRenderableWidget(new Slide(l, y, "hud_scale", 0.7, 1.5, FcsClientConfig.hudScale(), v -> FcsClientConfig.HUD_SCALE.set(v)));
        addRenderableWidget(new Slide(r, y, "hud_opacity", 0.4, 1, FcsClientConfig.hudOpacity(), v -> FcsClientConfig.HUD_OPACITY.set(v)));
        addRenderableWidget(new Slide(l, y + ROW, "hud_motion", 0, 1, FcsClientConfig.hudMotion(), v -> FcsClientConfig.HUD_MOTION.set(v)));
        addRenderableWidget(CycleButton.builder((HudFocus.Density d) -> Component.translatable(KEY + "density." + lower(d))).withValues(HudFocus.Density.values())
            .withInitialValue(FcsClientConfig.hudDensity()).withTooltip(d -> Tooltip.create(Component.translatable(KEY + "density." + lower(d) + ".tip")))
            .create(r, y + ROW, WIDE, 20, Component.translatable("mio_icif.configuration.hud_density"), (b, d) -> { if (FcsClientConfig.loaded()) FcsClientConfig.HUD_DENSITY.set(d); }));
        addRenderableWidget(CycleButton.builder((FcsClientConfig.Tone t) -> Component.translatable(KEY + "tone." + lower(t))).withValues(FcsClientConfig.Tone.values())
            .withInitialValue(FcsClientConfig.loaded() ? FcsClientConfig.HUD_TONE.get() : FcsClientConfig.Tone.FIELD)
            .create(l, y + 2 * ROW, WIDE, 20, Component.translatable("mio_icif.configuration.hud_tone"), (b, t) -> { if (FcsClientConfig.loaded()) FcsClientConfig.HUD_TONE.set(t); }));
        addRenderableWidget(Button.builder(compassLabel(), b -> {
            FcsClientConfig.setShowCompass(!FcsClientConfig.showCompass());
            b.setMessage(compassLabel());
        }).bounds(r, y + 2 * ROW, WIDE, 20).build());
        addRenderableWidget(Button.builder(Component.translatable(KEY + "reset"), b -> {
            for (FcsClientConfig.Panel p : FcsClientConfig.Panel.values()) p.reset();
            if (FcsClientConfig.loaded()) {
                FcsClientConfig.HOLOMAP_SCALE.set(1.0);
                FcsClientConfig.HUD_SCALE.set(1.0);
                FcsClientConfig.HUD_OPACITY.set(1.0);
                FcsClientConfig.HUD_MOTION.set(1.0);
                FcsClientConfig.HUD_DENSITY.set(HudFocus.Density.ADAPTIVE);
                FcsClientConfig.HUD_TONE.set(FcsClientConfig.Tone.FIELD);
            }
            FcsClientConfig.save();
            rebuildWidgets();
        }).bounds(l, y + 3 * ROW, WIDE, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(r, y + 3 * ROW, WIDE, 20).build());
    }

    private static String lower(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }

    private static Component compassLabel() {
        return Component.translatable("screen.mio_icif.hud_layout.compass", Component.translatable(FcsClientConfig.showCompass() ? "options.on" : "options.off"));
    }

    /** A number of the visor, in percent. */
    private static final class Slide extends AbstractSliderButton {
        private final Component name;
        private final double low, high;
        private final DoubleConsumer to;

        Slide(int x, int y, String key, double low, double high, double now, DoubleConsumer to) {
            super(x, y, WIDE, 20, Component.empty(), (now - low) / (high - low));
            this.name = Component.translatable("mio_icif.configuration." + key);
            this.low = low;
            this.high = high;
            this.to = to;
            updateMessage();
        }

        private double now() { return Math.round((low + value * (high - low)) * 20) / 20.0; }

        @Override
        protected void updateMessage() { setMessage(Component.translatable("options.percent_value", name, Math.round(now() * 100))); }

        @Override
        protected void applyValue() { if (FcsClientConfig.loaded()) to.accept(now()); }
    }

    // ------------------------------------------------------------------ the parts

    /** Where a part stands, in units: left, top, width, height. */
    private static float[] rect(FcsClientConfig.Panel p, HudView v) {
        float x = (float) p.x() * v.w(), y = (float) p.y() * v.h();
        return switch (p) {
            case HOLOMAP -> {
                float w = DetailHud.MAP * FcsClientConfig.holomapScale(), h = w * HoloMap.TALLNESS;
                yield new float[]{Mth.clamp(x - w / 2, 4, Math.max(4, v.w() - w - 4)), Mth.clamp(y - h / 2, 4, Math.max(4, v.h() - h - 4)), w, h};
            }
            case BALLISTIC -> new float[]{x - AimHud.SHOT_W / 2, y - AimHud.SHOT_H / 2, AimHud.SHOT_W, AimHud.SHOT_H};
            case MESSAGES -> new float[]{x - 70, y - 3, 140, 34};
            case SQUAD -> new float[]{x, y, Roster.WIDTH + 4, 62};
        };
    }

    @Nullable
    private FcsClientConfig.Panel at(double mx, double my) {
        HudView v = Visor.view();
        FcsClientConfig.Panel[] panels = FcsClientConfig.Panel.values();
        for (int i = panels.length - 1; i >= 0; i--) {
            float[] r = rect(panels[i], v);
            float x = v.gui((float) mx), y = v.gui((float) my);
            if (x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3]) return panels[i];
        }
        return null;
    }

    private static final List<Roster.Card> SQUAD = squad();

    private static List<Roster.Card> squad() {
        Roster.Card a = new Roster.Card(), b = new Roster.Card(), c = new Roster.Card();
        a.number = "1";
        a.distance = "12";
        a.shield = a.shieldMax = 3;
        a.rank = 2;
        a.selected = true;
        b.number = "2";
        b.health = 0.55F;
        b.ghost = 0.7F;
        b.distance = "31";
        b.shield = 1;
        b.shieldMax = 3;
        c.number = "3";
        c.health = 0.28F;
        c.help = true;
        c.distance = "48";
        for (Roster.Card x : List.of(a, b, c)) x.rgb = HudInk.BLUE;
        return List.of(a, b, c);
    }

    private static void sample(HudInk ink, int order, FcsClientConfig.Panel hot, float yaw) {
        HudView v = ink.view;
        Horizon.Gauge store = new Horizon.Gauge(), wave = new Horizon.Gauge();
        store.order = wave.order = order;
        store.full = store.next = 0.72F;
        store.number = "72%";
        store.name = Component.translatable("hud.mio_icif.gauge.energy");
        wave.full = wave.next = 0.4F;
        wave.number = "40";
        wave.name = Component.translatable(order == HudInk.WAVE ? "hud.mio_icif.gauge.coherence" : "hud.mio_icif.gauge.heat");
        Horizon.Slot one = new Horizon.Slot(), two = new Horizon.Slot();
        one.icon = order == HudInk.WAVE ? HudIcon.BLINK : HudIcon.DASH;
        two.icon = order == HudInk.WAVE ? HudIcon.FIELD : HudIcon.EMP;
        one.order = two.order = order;
        one.ready = true;
        two.charged = 0.45F;
        two.seconds = 6;
        Horizon.draw(ink, new Horizon.Side(List.of(one), List.of(store)), new Horizon.Side(List.of(two), List.of(wave)), false, false, false, true);
        float[] m = rect(FcsClientConfig.Panel.MESSAGES, v), s = rect(FcsClientConfig.Panel.SQUAD, v), b = rect(FcsClientConfig.Panel.BALLISTIC, v), h = rect(FcsClientConfig.Panel.HOLOMAP, v);
        Brow.draw(ink, m[0] + m[2] / 2, m[1] + 3, Float.MAX_VALUE, List.of(new Brow.Line(Brow.NOTE, Component.translatable(KEY + "messages"), null, 2, 2)), List.of(), order, true);
        Roster.draw(ink, s[0], s[1], v.h(), SQUAD, null, null, true);
        AimHud.shot(ink, b[0], b[1], order, "on_target", 42, 0.6F, 1.8F);
        HoloMap.draw(ink, h[0] + h[2] / 2, h[1] + h[3] / 2, h[2], yaw, order, false);
        ink.over();
        for (FcsClientConfig.Panel p : FcsClientConfig.Panel.values()) {
            float[] r = rect(p, v);
            boolean on = p == hot;
            ink.corners(r[0] - 3, r[1] - 3, r[2] + 6, r[3] + 6, 7, 1, on ? HudInk.BLUE : HudInk.DIM, on ? 1 : 0.55F);
            if (on) ink.text(Component.translatable(KEY + p.id), r[0] + r[2] / 2, r[1] + r[3] + 5, 6, 0.5F, HudInk.BLUE, 1);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, width, height, 0x50000000);
        var player = minecraft.player;
        int order = player == null ? HudInk.WAVE : Visor.order(player);
        FcsClientConfig.Panel hot = dragging != null ? dragging : at(mouseX, mouseY);
        HudView v = Visor.view();
        Visor.draw(g, partial, ink -> {
            if (dragging != null) {   // the middle lines it catches on
                float x = (float) dragging.x() * v.w(), y = (float) dragging.y() * v.h();
                boolean across = Math.abs(x - v.w() / 2) < 0.5F, down = Math.abs(y - v.h() / 2) < 0.5F;
                ink.hair(v.w() / 2, 0, v.w() / 2, v.h(), 0.7F, HudInk.BLUE, across ? 0.8F : 0.2F);
                ink.hair(0, v.h() / 2, v.w(), v.h() / 2, 0.7F, HudInk.BLUE, down ? 0.8F : 0.2F);
            }
            sample(ink, order, hot, player == null ? 0 : player.getYRot());
        });
        var hint = font.split(Component.translatable("screen.mio_icif.hud_layout.hint"), Math.min(width - 16, 2 * WIDE + 4));
        int y = height / 2 - 3 * ROW - 12 - 10 * hint.size();
        g.fill(width / 2 - WIDE - 6, y - 4, width / 2 + WIDE + 6, y + 12 + 10 * hint.size(), 0x90000000);   // the sample instruments lie behind it
        g.drawCenteredString(font, title, width / 2, y, 0xFFFFFF);
        for (int i = 0; i < hint.size(); i++) g.drawCenteredString(font, hint.get(i), width / 2, y + 12 + 10 * i, 0xB9CBDB);
        super.render(g, mouseX, mouseY, partial);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) { }

    // ------------------------------------------------------------------ the hand

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return Fields.plainKey(this, key, scan, modifiers) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        dragging = at(mx, my);
        if (dragging == null) return false;
        grabDx = mx - dragging.x() * width;
        grabDy = my - dragging.y() * height;
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(mx, my, button, dx, dy);
        HudView v = Visor.view();
        double cx = mx - grabDx, cy = my - grabDy;
        if (Math.abs(cx - width / 2.0) < 4) cx = width / 2.0;   // the middle lines catch it
        if (Math.abs(cy - height / 2.0) < 4) cy = height / 2.0;
        dragging.set(cx / width, cy / height);
        // back inside when it hangs over the edge
        float[] r = rect(dragging, v);
        double ox = Math.max(0, -r[0]) - Math.max(0, r[0] + r[2] - v.w()), oy = Math.max(0, -r[1]) - Math.max(0, r[1] + r[3] - v.h());
        if (ox != 0 || oy != 0) dragging.set(dragging.x() + ox / v.w(), dragging.y() + oy / v.h());
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging == null) return super.mouseReleased(mx, my, button);
        dragging = null;
        FcsClientConfig.save();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (!FcsClientConfig.loaded() || at(mx, my) != FcsClientConfig.Panel.HOLOMAP) return super.mouseScrolled(mx, my, sx, sy);
        FcsClientConfig.HOLOMAP_SCALE.set(Mth.clamp(FcsClientConfig.HOLOMAP_SCALE.get() + sy * 0.1, 0.6, 1.8));
        FcsClientConfig.save();
        return true;
    }

    @Override
    public void onClose() {
        FcsClientConfig.save();
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
