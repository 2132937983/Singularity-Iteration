package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.gui.components.Tooltip;
import com.miophas.singularity_iteration.common.client.screen.control.Steps;
import com.miophas.singularity_iteration.common.client.screen.control.Fields;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.network.GridPackets;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentSpecialCableBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ProtectionRelay;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.ChatFormatting;

/**
 * 0.1.10.22 (G5): settings of a breaker or fuse cable: state, last cause, rated flow (EU/t), rated voltage (off or a
 * tier), delay (ticks at twice the rated flow) and, for a breaker, automatic reclosing; Apply and Reset. The values
 * come from the block entity on the client (the update tag carries them); the server checks the packet again.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class ProtectionSettingsScreen extends Screen {
    private static final String K = "gui.mio_icif.protection.";
    /** 0.1.11.34: automatic (the line's packet limit), off, then fixed values. */
    private static final long[] VOLTAGES = {ProtectionRelay.VOLTAGE_AUTO, ProtectionRelay.VOLTAGE_OFF, 32, 128, 512, 2048, 8192, 32768};
    private static final int W = 240, H = 232;   // 0.1.11.34: taller for the longer help text

    private final BlockPos pos;
    /** The largest rating the field takes (twelve digits fit it). */
    private static final long MAX_FLOW = 999_999_999_999L;

    private NumberBox flowBox, delayBox;
    private SiButton voltageButton, recloseButton, resetButton;
    private int voltageIndex;
    private boolean reclose;

    private ProtectionSettingsScreen(BlockPos pos) {
        super(Component.translatable(K + "title"));
        this.pos = pos.immutable();
    }

    /** Opens the screen for the protective cable at {@code pos} (client thread). */
    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new ProtectionSettingsScreen(pos));
        UiSound.play(mio_icif_sounds.UI_OPEN);
    }

    @Override
    public void onClose() {
        UiSound.play(mio_icif_sounds.UI_CLOSE);
        leave();
    }

    /** Closes without the sound (a key has its own). */
    private void leave() { super.onClose(); }

    private ProtectionRelay relay() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof IndependentSpecialCableBlockEntity cable && cable.protective() ? cable.relay() : null;
    }

    @Override
    protected void init() {
        var relay = relay();
        if (relay == null) { leave(); return; }
        int x = (width - W) / 2, y = (height - H) / 2;
        flowBox = new NumberBox(font, 0, MAX_FLOW, relay.ratedFlow());
        flowBox.setX(x + W - 96);
        flowBox.setY(y + 52);
        flowBox.setWidth(80);
        flowBox.setHeight(14);
        if (relay.ratedFlow() <= 0) flowBox.setValue("");   // 0.1.11.34: empty = not set
        flowBox.setHint(Component.translatable(K + "not_set").withStyle(ChatFormatting.GRAY));
        addRenderableWidget(flowBox);
        voltageIndex = 0;
        for (int i = 0; i < VOLTAGES.length; i++) if (VOLTAGES[i] == relay.ratedVoltage()) voltageIndex = i;
        voltageButton = addRenderableWidget(SiButton.choice(x + W - 96, y + 70, 80, 14, voltageLabel(), by -> {
            voltageIndex = Math.floorMod(voltageIndex + by, VOLTAGES.length);
            voltageButton.setMessage(voltageLabel());
        }));
        voltageButton.setTooltip(Tooltip.create(Steps.choiceHint()));
        delayBox = new NumberBox(font, 1, ProtectionRelay.MAX_DELAY, relay.delay());
        delayBox.setX(x + W - 96);
        delayBox.setY(y + 88);
        delayBox.setWidth(80);
        delayBox.setHeight(14);
        addRenderableWidget(delayBox);
        reclose = relay.autoReclose();
        if (relay.kind() == ProtectionRelay.Kind.BREAKER) {
            recloseButton = addRenderableWidget(new SiButton(x + W - 96, y + 106, 80, 14, recloseLabel(), b -> {
                reclose = !reclose;
                b.setMessage(recloseLabel());
            }).sound(mio_icif_sounds.UI_TOGGLE));
        }
        addRenderableWidget(new SiButton(x + 8, y + H - 22, 70, 14, Component.translatable(K + "apply"), b -> apply(false)).sound(null));   // 0.1.11.451: the server answers
        resetButton = addRenderableWidget(new SiButton(x + 85, y + H - 22, 70, 14, Component.translatable(K + "reset"), b -> apply(true)).sound(null));
        addRenderableWidget(new SiButton(x + W - 78, y + H - 22, 70, 14, Component.translatable("gui.cancel"), b -> leave()).sound(mio_icif_sounds.UI_CANCEL));
    }

    private Component voltageLabel() {
        long v = VOLTAGES[voltageIndex];
        if (v == ProtectionRelay.VOLTAGE_AUTO) {
            var level = Minecraft.getInstance().level;
            long line = level != null && level.getBlockEntity(pos) instanceof IndependentSpecialCableBlockEntity cable ? cable.refreshLineVoltage() : 0;
            return line > 0 ? Component.translatable(K + "voltage_auto", Quantity.exact(line)) : Component.translatable(K + "voltage_auto_none");
        }
        return v == ProtectionRelay.VOLTAGE_OFF ? Component.translatable(K + "voltage_off") : Component.literal(Quantity.exact(v) + " EU/p");
    }

    private Component recloseLabel() {
        return Component.translatable(reclose ? K + "reclose_on" : K + "reclose_off");
    }

    private void apply(boolean reset) {
        long flow = parse(flowBox.getValue(), 0);   // 0.1.11.34: empty = not set
        int delay = (int) parse(delayBox.getValue(), 20);
        PacketDistributor.sendToServer(new GridPackets.ProtectionSettings(pos, Math.max(0, flow), VOLTAGES[voltageIndex],
            Math.max(1, Math.min(ProtectionRelay.MAX_DELAY, delay)), reclose, reset));
        if (!reset) leave();
    }

    private static long parse(String text, long fallback) {
        try { return text.isEmpty() ? fallback : Long.parseLong(text); } catch (NumberFormatException e) { return fallback; }
    }

    @Override
    public void tick() {
        super.tick();
        var relay = relay();
        var player = Minecraft.getInstance().player;
        if (relay == null || player == null || player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64.0) { leave(); return; }
        if (resetButton != null) resetButton.active = relay.state() != ProtectionRelay.State.CLOSED
            && relay.kind() == ProtectionRelay.Kind.BREAKER;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return Fields.plainKey(this, key, scan, modifiers) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return Fields.clicked(this, mx, my, button) || super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    /** The panel goes with the background (one blur per frame), the widgets on top. */
    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt);
        VanillaFrame.panel(g, (width - W) / 2, (height - H) / 2, W, H);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        var relay = relay();
        int x = (width - W) / 2, y = (height - H) / 2;
        if (relay == null) return;
        Component name = Component.translatable(relay.kind() == ProtectionRelay.Kind.FUSE
            ? "block.mio_icif.wiring.block_eu_fuse_cable" : "block.mio_icif.wiring.block_eu_breaker_cable");
        g.drawString(font, name, x + 8, y + 7, VanillaFrame.TITLE, false);
        int colour = switch (relay.state()) {
            case CLOSED -> SiGuiTheme.GOOD;
            case TRIPPED -> SiGuiTheme.WARN;
            default -> SiGuiTheme.BAD;
        };
        String state = Component.translatable(K + "state." + relay.state().name().toLowerCase(Locale.ROOT)).getString();
        if (relay.state() == ProtectionRelay.State.TRIPPED && relay.autoReclose())
            state += " · " + Component.translatable(K + "recloses", String.format(Locale.ROOT, "%.1f", relay.recloseIn() / 20.0)).getString();
        g.drawString(font, state, x + 8, y + 20, colour, false);
        if (relay.lastCause() != ProtectionRelay.Cause.NONE) {
            String cause = Component.translatable(K + "cause." + relay.lastCause().name().toLowerCase(Locale.ROOT)).getString();
            if (relay.kind() == ProtectionRelay.Kind.BREAKER && relay.recentTrips() > 0)
                cause += " · " + Component.translatable(K + "trips", relay.recentTrips()).getString();
            CutText.draw(g, font, Component.translatable(K + "last", cause).getString(), x + 8, y + 32, W - 16, 1, SiGuiTheme.DIM);
        }
        g.drawString(font, Component.translatable(K + "flow"), x + 8, y + 55, SiGuiTheme.INK, false);
        g.drawString(font, Component.translatable(K + "voltage"), x + 8, y + 73, SiGuiTheme.INK, false);
        g.drawString(font, Component.translatable(K + "delay", String.format(Locale.ROOT, "%.2f", parse(delayBox.getValue(), 20) / 20.0)),
            x + 8, y + 91, SiGuiTheme.INK, false);
        if (recloseButton != null) mio_icif_screen.drawFitted(g, font, Component.translatable(K + "reclose"), x + 8, y + 109, W - 108, SiGuiTheme.INK, false);
        int ty = y + 126;
        for (var line : font.split(Component.translatable(relay.kind() == ProtectionRelay.Kind.FUSE ? K + "help_fuse" : K + "help"), W - 16)) {
            if (ty > y + H - 30) break;
            g.drawString(font, line, x + 8, ty, SiGuiTheme.DIM, false);
            ty += 9;
        }
    }
}
