package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.multiblock.TesuStructure;
import com.miophas.singularity_iteration.common.menu.storage.GESUCoreMenu;
import com.miophas.singularity_iteration.common.menu.storage.StorageCoreMenu;
import com.miophas.singularity_iteration.common.menu.storage.TesuControllerMenu;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import java.util.function.BooleanSupplier;

/** The core of a large storage (GESU, TESU): what it holds, its parts, and what its structure lacks. */
@OnlyIn(Dist.CLIENT)
public class StorageCoreScreen<T extends StorageCoreMenu<?>> extends CalmScreen<T> {

    private static final int TEXT_X = 84, TEXT_W = 84;
    private final Supplier<List<Component>> parts;
    private final BooleanSupplier formed;

    public static StorageCoreScreen<GESUCoreMenu> gesu(GESUCoreMenu m, Inventory inventory, Component title) {
        return new StorageCoreScreen<>(m, inventory, title, () -> m.inputModuleCount.get() > 0 || m.outputModuleCount.get() > 0, () ->
            m.inputModuleCount.get() > 0 || m.outputModuleCount.get() > 0
                ? List.of(Component.translatable("gui.mio_icif.gesu_core.input_modules", m.inputModuleCount.get()),
                    Component.translatable("gui.mio_icif.gesu_core.output_modules", m.outputModuleCount.get()))
                : List.of(Component.translatable("gui.mio_icif.gesu_core.no_structure")));
    }

    public static StorageCoreScreen<TesuControllerMenu> tesu(TesuControllerMenu m, Inventory inventory, Component title) {
        return new StorageCoreScreen<>(m, inventory, title, m.formed::on, () -> {
            if (m.formed.on()) return List.of(Component.translatable("gui.mio_icif.tesu.ports", m.inputPorts.get(), m.outputPorts.get(), m.wirelessPorts.get()),
                Component.translatable("gui.mio_icif.tesu.output_rate", Quantity.compact(m.outputRate.get(), 10_000_000L)));
            Component missing = Component.translatable("gui.mio_icif.tesu.no_structure");
            int part = m.expectedPart.get();
            if (part < 0 || part >= TesuStructure.Part.values().length) return List.of(missing);
            var at = m.wrongAt();
            return List.of(missing, Component.translatable("gui.mio_icif.tesu.wrong_at", at.getX(), at.getY(), at.getZ(),
                Component.translatable("gui.mio_icif.tesu.part." + TesuStructure.Part.values()[part].name().toLowerCase(Locale.ROOT))));
        });
    }

    private StorageCoreScreen(T menu, Inventory inventory, Component title, BooleanSupplier formed, Supplier<List<Component>> parts) {
        super(menu, inventory, title, 176, 196);
        this.formed = formed;
        this.parts = parts;
        hover(60, 37, 9, 13, this::energyLines);
        hover(TEXT_X, 18, TEXT_W, 30, this::energyLines);
        hover(TEXT_X, 50, TEXT_W, 24, parts);   // the whole text: the lines may be cut
    }

    private List<Component> energyLines() { return List.of(amount(menu.energy.get(), menu.maxEnergy.get(), "EU")); }
    private double stored() { return menu.maxEnergy.get() <= 0 ? 0 : Math.clamp((double) menu.energy.get() / menu.maxEnergy.get(), 0, 1); }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        VanillaFrame.bolt(g, x + 60, y + 37, stored());
        VanillaFrame.bigText(g, Component.literal(percent(stored())), x + TEXT_X, y + 18, TITLE);
        drawFitted(g, font, Component.literal(Quantity.compact(menu.energy.get()) + " / " + Quantity.compact(menu.maxEnergy.get()) + " EU"), x + TEXT_X, y + 38, TEXT_W, MUTED, false);
        int line = y + 52;
        for (Component part : parts.get()) {
            drawFitted(g, font, part, x + TEXT_X, line, TEXT_W, formed.getAsBoolean() ? MUTED : SiGuiTheme.BAD, false);
            line += 12;
        }
    }
}
