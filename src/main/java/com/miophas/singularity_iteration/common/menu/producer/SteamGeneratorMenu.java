package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_generator;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** The steam boiler: no slots, only readouts and the two setters. */
public class SteamGeneratorMenu extends MachineMenu<mio_icif_steam_generator> {

    public final Tank water = tank(mio_icif_steam_generator::getWaterTank);
    public final Value calcification = value(mio_icif_steam_generator::getCalcification), maxCalcification = value(mio_icif_steam_generator::getMaxCalcification),
        lastHeatInput = value(mio_icif_steam_generator::getLastHeatInput), heatTenths = value(m -> Math.round(m.getSystemHeat() * 10)),
        pressure = value(mio_icif_steam_generator::getPressure), inputMB = value(mio_icif_steam_generator::getInputMB), outputMB = value(mio_icif_steam_generator::getOutputMB);
    private final Value outputType = value(mio_icif_steam_generator::getOutputTypeOrdinal);

    public SteamGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public SteamGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_steam_generator machine) {
        super(mio_icif_menus.STEAM_GENERATOR_MENU_TYPE.get(), id, inventory, machine, null, 0);
        player(inventory, 162, 220);
    }

    public String getOutputFluidTranslationKey() {
        return switch (outputType.get()) {
            case 1 -> "gui.mio_icif.steam_generator.output.water";
            case 2 -> "gui.mio_icif.steam_generator.output.destiwater";
            case 3 -> "gui.mio_icif.steam_generator.output.steam";
            case 4 -> "gui.mio_icif.steam_generator.output.hotsteam";
            default -> "";
        };
    }

    @Override
    protected boolean pressed(mio_icif_steam_generator machine, Player player, int button) {
        machine.onButtonEvent(button);
        return true;
    }
}
