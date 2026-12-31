package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.storage.TransformerMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** A transformer: the packet that comes in, the packet that goes out, and its three modes. */
@OnlyIn(Dist.CLIENT)
public class TransformerScreen extends CalmScreen<TransformerMenu> {

    /** The mode buttons, in the order of their menu button ids. */
    private static final String[] MODES = {"redstone_control", "step_down", "step_up"};
    private final SiButton[] keys = new SiButton[MODES.length];

    public TransformerScreen(TransformerMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, 176, 219); }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < MODES.length; i++) {
            int id = i;
            keys[i] = addRenderableWidget(new SiButton(leftPos + 8, topPos + 66 + i * 20, 160, 18, Component.translatable("gui.mio_icif.transformer.button." + MODES[i]), b -> {
                press(id);
            }).sound(mio_icif_sounds.UI_SELECT));
        }
        containerTick();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        for (int i = 0; i < keys.length; i++) keys[i].selected(i == menu.modeButton());
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        long low = menu.lowSideLimit.get(), high = menu.highSideLimit.get(), in = menu.stepsUp() ? low : high, out = menu.stepsUp() ? high : low;
        bigCentred(g, Component.literal(Quantity.compact(in)), x + 45, y + 24, TITLE);
        bigCentred(g, Component.literal(Quantity.compact(out)), x + 131, y + 24, TITLE);
        VanillaFrame.arrow(g, x + 77, y + 24, 0);
        centred(g, Component.translatable("gui.mio_icif.transformer.input", Quantity.compact(in)), x + 45, y + 46, 78, MUTED);
        centred(g, Component.translatable("gui.mio_icif.transformer.output", Quantity.compact(out)), x + 131, y + 46, 78, MUTED);
    }
}
