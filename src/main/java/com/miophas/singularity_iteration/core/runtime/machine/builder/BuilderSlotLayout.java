package com.miophas.singularity_iteration.core.runtime.machine.builder;

import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.ISlotLayout;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.ISlotLayout.SlotType;

import java.util.Arrays;
import java.util.stream.IntStream;

/**
 * The slots of a built machine: inputs, outputs, the battery, the upgrades, then the special slots in their own order.
 *
 * <p>0.1.11.423: one class instead of two, read from the type of each slot. Before, a special slot of an ordinary type
 * (a third input, say) was counted, but the list of slots named its neighbour.
 */
record BuilderSlotLayout(int inputs, int outputs, boolean battery, int upgrades, SlotType[] special, int tanks, int tankCapacity)
        implements ISlotLayout {

    BuilderSlotLayout {
        special = special == null ? new SlotType[0] : special.clone();
    }

    private int specialStart() { return getUpgradeSlotStart() + upgrades; }

    @Override public int getTotalSlots() { return specialStart() + special.length; }
    @Override public int getInputSlotCount() { return inputs; }
    @Override public int getOutputSlotCount() { return outputs; }
    @Override public int getUpgradeSlotCount() { return upgrades; }
    @Override public int getBatterySlotIndex() { return battery ? inputs + outputs : -1; }
    @Override public int getUpgradeSlotStart() { return inputs + outputs + (battery ? 1 : 0); }
    @Override public boolean hasBatterySlot() { return battery; }
    @Override public boolean hasFluidTanks() { return tanks > 0; }
    @Override public int getFluidTankCount() { return tanks; }
    @Override public int getFluidTankCapacity() { return tankCapacity; }

    @Override
    public SlotType getSlotType(int slot) {
        if (slot < 0 || slot >= getTotalSlots()) return null;
        if (slot < inputs) return SlotType.INPUT;
        if (slot < inputs + outputs) return SlotType.OUTPUT;
        if (slot < getUpgradeSlotStart()) return SlotType.BATTERY;
        return slot < specialStart() ? SlotType.UPGRADE : special[slot - specialStart()];
    }

    @Override public boolean isType(int slot, SlotType type) { return getSlotType(slot) == type; }

    /** The place of the first slot of this type; inputs, outputs and upgrades have their place even when there are none. */
    @Override
    public int getStart(SlotType type) {
        return switch (type) {
            case INPUT -> 0;
            case OUTPUT -> inputs;
            case UPGRADE -> getUpgradeSlotStart();
            default -> Arrays.stream(getSlotsOfBuilderType(type)).findFirst().orElse(-1);
        };
    }

    @Override public int getCountByBuilderType(SlotType type) { return getSlotsOfBuilderType(type).length; }

    @Override
    public int[] getSlotsOfBuilderType(SlotType type) {
        return IntStream.range(0, getTotalSlots()).filter(slot -> getSlotType(slot) == type).toArray();
    }
}
