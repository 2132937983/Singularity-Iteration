// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.menu.producer.CondenserMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 0.1.11.16: the condenser's mimic: steam from its tank through the cooled tubes, the vents' fans on top, the distilled water
 * into its tank.
 *
 * <p>0.1.11.181 (176 wide, merged): the condenser drawn on the panel: the steam tank on the left, the condenser body with its
 * tubes behind a window and the four vent slots on its deck, the distilled water tank on the right with the empty container
 * over its filler and the filled one under it, the battery at the lower left cabled to the fans.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class CondenserScreen extends MimicScreen<CondenserMenu> {
    private static final String K = "gui.mio_icif.steam.";
    private static final int STEAM_CAPACITY = 10000, DISTILLED_CAPACITY = 10000, MAX_PROGRESS = 10000;

    public CondenserScreen(CondenserMenu menu, Inventory inv, Component title) { super(menu, inv, title); }

    private int vents() {
        int n = 0;
        for (int i = 0; i < 4; i++) if (menu.slots.get(i).hasItem()) n++;
        return n;
    }

    /** 0.1.11.151: the four vent slots show a vent's silhouette; the others their type's (the battery). */
    @Override
    protected ItemStack slotGhost(Slot slot) {
        return slot.index < 4 ? new ItemStack(BuiltInRegistries.ITEM.get(
            ResourceLocation.fromNamespaceAndPath("mio_icif", "reactor/item_reactor_vent"))) : super.slotGhost(slot);
    }

    @Override protected boolean working() { return menu.working.on(); }

    @Override
    protected void machine(Rig r, Motion m) {
        PowerRigs.condenser(r, m, menu.steamAmount.get() / (double) STEAM_CAPACITY, menu.distilledAmount.get() / (double) DISTILLED_CAPACITY, vents(),
            menu.progress.get() / (double) MAX_PROGRESS);
    }

    @Override
    protected void readings() {
        int vents = vents();
        boolean on = menu.working.on();
        line(0, Component.translatable(K + "condenser_in", f("%,d", menu.steamAmount.get()), f("%,d", STEAM_CAPACITY),
            100 + 100 * vents), SiGuiTheme.INK);
        line(1, Component.translatable(K + "condenser_out", f("%,d", menu.distilledAmount.get()), f("%,d", DISTILLED_CAPACITY), vents, 2 * vents),
            SiGuiTheme.DIM);
        // 0.1.11.145: the condensing rate is the main readout; the state beside it
        headline(Component.literal(f("%,d mB/t", on ? 100 + 100 * vents : 0)),
            Component.translatable(K + (on ? "state.condensing" : "state.idle")), on ? SiGuiTheme.GOOD : SiGuiTheme.WARN);
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        long e = menu.energy.get(), cap = Math.max(1, menu.maxEnergy.get());
        bar(g, x, y, Component.translatable(K + "stored"), e / (double) cap, Component.literal(f("%,d / %,d EU", e, cap)));
    }

}
