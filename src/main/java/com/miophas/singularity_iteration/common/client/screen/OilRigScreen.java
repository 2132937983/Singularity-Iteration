package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.oilrig.OilRigPanelMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The oil rig: where it drills and what it does. */
@OnlyIn(Dist.CLIENT)
public class OilRigScreen extends CalmScreen<OilRigPanelMenu> {

    private static final String K = "gui.mio_icif.oil_rig.";

    public OilRigScreen(OilRigPanelMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, 176, 166); }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        g.drawString(font, Component.translatable(K + "coordinate"), x + 8, y + 22, MUTED, false);
        drawFitted(g, font, Component.literal(menu.drillX.get() + ", " + menu.drillY.get() + ", " + menu.drillZ.get()), x + 8, y + 33, 160, TITLE, false);
        g.drawString(font, Component.translatable(K + "state"), x + 8, y + 50, MUTED, false);
        int state = menu.coreState.get();
        String key = state == -1 ? "state.no_energy" : state == 4 ? "state.tanks_full" : state == 2 ? "state.finished" : state == 3 ? "state.working" : "state.incomplete";
        drawFitted(g, font, Component.translatable(K + key), x + 8, y + 61, 160, state == -1 ? SiGuiTheme.BAD : state == 2 || state == 3 ? SiGuiTheme.GOOD : SiGuiTheme.WARN, false);
    }
}
