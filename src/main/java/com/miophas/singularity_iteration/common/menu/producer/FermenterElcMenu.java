package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fermenter_elc;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The fermenter. */
public class FermenterElcMenu extends MachineMenu<mio_icif_fermenter_elc> {

    public final Value working = flag(mio_icif_fermenter_elc::isWorking), progress = value(mio_icif_fermenter_elc::getProgress), maxProgress = value(mio_icif_fermenter_elc::getMaxProgress),
        heat = value(mio_icif_fermenter_elc::getRunHeat), maxHeat = value(mio_icif_fermenter_elc::getRunHeatRequired);
    public final Value biomassAmount = value(mio_icif_fermenter_elc::getBiomassAmount), biomassCapacity = value(mio_icif_fermenter_elc::getBiomassCapacity),
        biogasAmount = value(mio_icif_fermenter_elc::getBiogasAmount), biogasCapacity = value(mio_icif_fermenter_elc::getBiogasCapacity);

    public FermenterElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public FermenterElcMenu(int id, Inventory inventory, @Nullable mio_icif_fermenter_elc machine) {
        super(mio_icif_menus.FERMENTER_ELC_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), 7);
        input(0, 14, 46);
        slot(1, 14, 64, mio_icif_cells::isEmptyCell);
        slot(6, 148, 43, mio_icif_cells::isEmptyCell);
        output(2, 148, 61);
        output(3, 86, 83);
        upgrades(4, 2);
        addCustomMoveRule(mio_icif_cells::isEmptyCell, 2, 3);   // to the biogas side first
        player(inventory, 102, 160);
    }
}
