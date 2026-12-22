package com.miophas.singularity_iteration.common.blockentity.batbox;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.machine.IStorageMember;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyCore;
import com.miophas.singularity_iteration.core.prefab.inventory.ItemHandlerContainer;
import com.miophas.singularity_iteration.core.runtime.energy.DirectItemCharging;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The core of a large storage (GESU, TESU) with a charge slot, whose item is filled from the core, and a discharge slot, whose
 * battery or redstone is emptied into it (0.1.11.440: both cores had a copy of this).
 */
public abstract class StorageCoreBlockEntity extends MultiblockEnergyCore implements ItemHandlerContainer, IStorageMember {
    public static final int CHARGE_SLOT = 0, DISCHARGE_SLOT = 1;

    protected final NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
    private final ItemStackHandler slots = new ItemStackHandler(items) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };

    protected StorageCoreBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type,
                                     long capacity, long maxReceive, long maxExtract, ICableTier tier) {
        super(pos, state, type, capacity, maxReceive, maxExtract, tier);
    }

    @Override public final BlockEntity storageOwner() { return this; }

    /** EU a tick for each slot (an LuV line: the core is the end of the ladder). */
    public static long itemRate() { return MioIcifAPI.instance().getEnergyNetAPI().getCableTier("luv").getPowerRating(); }

    /** Charges the item in the charge slot from the core and empties the one in the discharge slot into it. */
    public final void tickItems() {
        ItemStack charge = items.get(CHARGE_SLOT), discharge = items.get(DISCHARGE_SLOT);
        long given = charge.isEmpty() ? 0 : DirectItemCharging.charge(charge, Math.min(itemRate(), energyStorage.getAmount()));
        if (given > 0) energyStorage.useEnergy(given, false);
        long room = energyStorage.getCapacity() - energyStorage.getAmount();
        long taken = discharge.isEmpty() || room <= 0 ? 0 : DirectItemCharging.discharge(discharge, Math.min(itemRate(), room));
        if (taken > 0) energyStorage.generateEnergy(taken, false);
        if (given > 0 || taken > 0) setChanged();
    }

    @Override public final IItemHandlerModifiable containerItems() { return slots; }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == CHARGE_SLOT ? DirectItemCharging.canCharge(stack) : slot == DISCHARGE_SLOT && DirectItemCharging.canDischarge(stack);
    }
}
