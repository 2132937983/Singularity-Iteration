package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu.Value;
import com.miophas.singularity_iteration.common.menu.producer.BlastFurnaceAdvancedMenu;
import com.miophas.singularity_iteration.common.menu.producer.BlastFurnaceMenu;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The blast furnace and the advanced one: ore from the left, compressed air from below, the metal and the slag on the right. */
@OnlyIn(Dist.CLIENT)
public class BlastFurnaceScreen<T extends MachineMenu<?>> extends CalmScreen<T> {

    private static final int AIR = 0xFFB9D7E6;
    private final Value heat, maxHeat, progress, maxProgress, air;

    public static BlastFurnaceScreen<BlastFurnaceMenu> plain(BlastFurnaceMenu m, Inventory inventory, Component title) {
        return new BlastFurnaceScreen<>(m, inventory, title, m.heat, m.maxHeat, m.progress, m.maxProgress, m.airAmount, m.airCapacity);
    }

    public static BlastFurnaceScreen<BlastFurnaceAdvancedMenu> advanced(BlastFurnaceAdvancedMenu m, Inventory inventory, Component title) {
        return new BlastFurnaceScreen<>(m, inventory, title, m.heat, m.maxHeat, m.progress, m.maxProgress, m.airAmount, m.airCapacity);
    }

    private BlastFurnaceScreen(T menu, Inventory inventory, Component title, Value heat, Value maxHeat, Value progress, Value maxProgress, Value air, Value airCapacity) {
        super(menu, inventory, title, 176, 166);
        this.heat = heat;
        this.maxHeat = maxHeat;
        this.progress = progress;
        this.maxProgress = maxProgress;
        this.air = air;
        wants(3, 1, SlotSilhouettes.forType(SlotType.FLUID_INPUT), () -> mio_icif_fluids.AIR.get().getFluidType().getDescription());
        progress(109, 57, progress, maxProgress);
        bar(77, 69, 32, 8, MachineArt.GLOW, () -> share(heat, maxHeat), () -> heatTip(heat, maxHeat));
        hover(78, 18, 30, 50, () -> List.of(mio_icif_fluids.AIR.get().getFluidType().getDescription(), amount(air.get(), airCapacity.get(), "mB")));
        hover(113, 18, 58, 34, () -> heatTip(heat, maxHeat));
    }

    private static List<Component> heatTip(Value heat, Value maxHeat) {
        Component now = Component.translatable("gui.mio_icif.gauge.heat", String.format("%,d", heat.get()), String.format("%,d", maxHeat.get()));
        return heat.get() >= maxHeat.get() ? List.of(now) : List.of(now, Component.translatable("gui.mio_icif.blast_furnace.needs_heat"));
    }

    private boolean hot() { return heat.get() >= maxHeat.get(); }
    private boolean running() { return hot() && air.get() > 0 && progress.get() > 0; }

    @Override
    protected void drawMachine(GuiGraphics g, int x, int y) {
        boolean running = running();
        float flow = MachineArt.phase(Util.getMillis() / 50.0, running ? 1 : 0);
        MachineArt.pipe(g, x + 62, x + 79, y + 64, air.get() > 0 ? AIR : 0, flow);
        // the shaft: a neck, the casing, its window
        MachineArt.iron(g, x + 85, y + 17, 16, 6);
        MachineArt.iron(g, x + 81, y + 22, 24, 6);
        MachineArt.iron(g, x + 78, y + 27, 30, 41);
        MachineArt.sunk(g, x + 83, y + 31, 20, 32, MachineArt.WINDOW);
        int glow = (int) Math.round(30 * share(heat, maxHeat) / 3);   // the hearth glows as it heats up
        if (glow > 0) g.fill(x + 84, y + 62 - glow, x + 102, y + 62, 0xFF7A2E12);
        int melt = (int) Math.round(30 * share(progress, maxProgress));
        if (running && melt > 0) {
            g.fill(x + 84, y + 62 - melt, x + 102, y + 62, MachineArt.GLOW);
            g.fill(x + 84, y + 62 - melt, x + 102, y + 63 - melt, 0xFFF9C05A);
        }
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        VanillaFrame.arrow(g, x + 54, y + 34, 0);
        boolean running = running();
        VanillaFrame.bigText(g, Component.literal(percent(running ? share(progress, maxProgress) : share(heat, maxHeat))), x + 114, y + 19, TITLE);
        Component state = running ? Component.translatable("gui.mio_icif.process.status.running")
            : !hot() ? Component.translatable(heat.get() > 0 ? "gui.mio_icif.process.status.heating" : "gui.mio_icif.blast_furnace.no_heat")
            : Component.translatable(air.get() <= 0 ? "gui.mio_icif.blast_furnace.no_air" : "gui.mio_icif.process.status.no_input");
        drawFitted(g, font, state, x + 114, y + 38, 57, running ? SiGuiTheme.GOOD : MUTED, false);
    }
}
