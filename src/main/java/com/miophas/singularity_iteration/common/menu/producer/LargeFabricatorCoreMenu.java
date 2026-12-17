package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_large_fabricator_core_entity;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The core of the large fabricator: what the modules on its six faces hold. */
public class LargeFabricatorCoreMenu extends MachineMenu<mio_icif_large_fabricator_core_entity> {
    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240;

    public final Wide energy = wide(mio_icif_large_fabricator_core_entity::getStoredEnergy), maxEnergy = wide(mio_icif_large_fabricator_core_entity::getEnergyCapacity),
        inputEnergy = wide(mio_icif_large_fabricator_core_entity::getInputEnergy), inputCapacity = wide(mio_icif_large_fabricator_core_entity::getInputCapacity);
    public final Value fluidAmount = value(mio_icif_large_fabricator_core_entity::getTotalUuMatterAmount),
        fluidCapacity = value(mio_icif_large_fabricator_core_entity::getTotalUuMatterCapacity), scrapValue = value(m -> (long) m.getScrapValue());
    public final Value inputModuleCount = value(mio_icif_large_fabricator_core_entity::getInputModuleCount),
        tankModuleCount = value(mio_icif_large_fabricator_core_entity::getTankModuleCount), scrapModuleCount = value(mio_icif_large_fabricator_core_entity::getScrapModuleCount);
    public final Value formed = flag(mio_icif_large_fabricator_core_entity::isStructureComplete), running = flag(mio_icif_large_fabricator_core_entity::isRunning);
    private final Values kinds = values(6, m -> faces(m::faceKind)), fills = values(6, m -> faces(m::faceFill));

    public LargeFabricatorCoreMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public LargeFabricatorCoreMenu(int id, Inventory inventory, @Nullable mio_icif_large_fabricator_core_entity machine) {
        super(mio_icif_menus.LARGE_FABRICATOR_CORE_MENU_TYPE.get(), id, inventory, machine);
        player(inventory, 160, 218);
    }

    private static int[] faces(ToIntFunction<Direction> read) { return IntStream.range(0, 6).map(i -> read.applyAsInt(Direction.from3DDataValue(i))).toArray(); }

    /** What is on that face, see the core's {@code FACE_} values. */
    public int getFaceKind(Direction face) { return kinds.get(face.get3DDataValue()); }
    /** How full the module on that face is, 0 to 1000. */
    public int getFaceFill(Direction face) { return fills.get(face.get3DDataValue()); }
}
