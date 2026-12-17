package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_QuantumGenerator;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The quantum generator. */
public class QuantumGeneratorMenu extends GeneratorMenu<mio_icif_QuantumGenerator> {
    /** What it made in the last tick, its tier. */
    public final Value made = value(mio_icif_QuantumGenerator::getLastGenerated), tier = value(mio_icif_QuantumGenerator::getTier);

    public QuantumGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public QuantumGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_QuantumGenerator machine) {
        super(mio_icif_menus.QUANTUM_GENERATOR_MENU_TYPE.get(), id, inventory, machine, null, 0, mio_icif_QuantumGenerator::getEnergyStorage);
        player(inventory);
    }
}
