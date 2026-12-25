package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.generator.NukeMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The nuke: eight stacks of industrial TNT round the nuclear material, and the power that makes. */
@OnlyIn(Dist.CLIENT)
public class NukeScreen extends CalmScreen<NukeMenu> {

    private static final String POWER = "gui.mio_icif.nuke.explosion_power";

    public NukeScreen(NukeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 219);
        bar(57, 98, 60, 8, SiGuiTheme.BAD | 0xFF000000, () -> (double) menu.explosionPower.get() / NukeMenu.FULL_POWER,
            () -> List.of(Component.translatable(POWER, menu.explosionPower.get())));
        for (int i = 0; i < 8; i++) wants(i, "mio_icif:reactor/block_ic_tnt");
    }

    /** The ring of charges leaves no room in the corner: the name stands inside the ring. */
    @Override
    protected void drawTitle(GuiGraphics g) { centred(g, title, 87, 36, 86, TITLE); }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        centred(g, Component.translatable(POWER, menu.explosionPower.get()), x + 87, y + 86, 76, MUTED);
    }
}
