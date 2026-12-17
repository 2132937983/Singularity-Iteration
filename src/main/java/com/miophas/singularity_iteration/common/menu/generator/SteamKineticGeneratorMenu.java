package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_steam_kinetic_generator;
import com.miophas.singularity_iteration.common.energy.SteamPhysics;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The steam kinetic generator. */
public class SteamKineticGeneratorMenu extends MachineMenu<mio_icif_steam_kinetic_generator> {
    /** 0.1.11.181: in the turbine casing. */
    public static final int TURBINE_X = 57, TURBINE_Y = 29;
    public final Tank steam = tank(mio_icif_steam_kinetic_generator::getSteamTank), water = tank(mio_icif_steam_kinetic_generator::getWaterTank);
    public final Value hot = flag(mio_icif_steam_kinetic_generator::isHotSteam), turbine = flag(mio_icif_steam_kinetic_generator::hasTurbine),
        waterlogged = flag(mio_icif_steam_kinetic_generator::isTurbineFilledWithWater), working = flag(mio_icif_steam_kinetic_generator::isWorking),
        throttled = flag(mio_icif_steam_kinetic_generator::isThrottled), venting = flag(mio_icif_steam_kinetic_generator::isVentingSteam),
        condensed = flag(mio_icif_steam_kinetic_generator::isExhaustCondensed);
    /** KU/t, hundredths of a KU for each mB, the steam left in the exhaust and the turbine's life in thousandths. */
    public final Value output = value(mio_icif_steam_kinetic_generator::getLastKineticOutput), kuPerMb = value(m -> Math.round(m.kuPerMb(m.isHotSteam()) * 100)),
        quality = value(m -> Math.round(SteamPhysics.exhaustQuality(m.isHotSteam() ? SteamPhysics.SUPERHEATED : SteamPhysics.STEAM,
            m.isExhaustCondensed() ? SteamPhysics.VACUUM : SteamPhysics.ATMOSPHERE, mio_icif_steam_kinetic_generator.KINETIC_TURBINE_EFFICIENCY) * 1000)),
        life = value(m -> life(m.getItemHandler().getStackInSlot(mio_icif_steam_kinetic_generator.TURBINE_SLOT)));

    public SteamKineticGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public SteamKineticGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_steam_kinetic_generator machine) {
        super(mio_icif_menus.STEAM_KINETIC_GENERATOR_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), mio_icif_steam_kinetic_generator.TOTAL_SLOTS);
        // the slots of the steam and water cells are only in the saves
        input(mio_icif_steam_kinetic_generator.TURBINE_SLOT, TURBINE_X, TURBINE_Y);
        upgrades(mio_icif_steam_kinetic_generator.UPGRADE_SLOT_START, mio_icif_steam_kinetic_generator.UPGRADE_SLOT_COUNT);
        player(inventory, 162, 220);
    }

    private static long life(ItemStack turbine) {
        if (turbine.isEmpty()) return 0;
        return turbine.isDamageableItem() ? Math.round(1000.0 * (turbine.getMaxDamage() - turbine.getDamageValue()) / turbine.getMaxDamage()) : 1000;
    }
}
