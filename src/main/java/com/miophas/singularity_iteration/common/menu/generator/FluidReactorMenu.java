package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_fluid_reactor_handler;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import com.miophas.singularity_iteration.common.item.reactor.mio_icif_reactor;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import org.jetbrains.annotations.Nullable;

/** The reactor that heats a coolant: the fluid reactor, and since 0.1.10.36 the steam reactor. */
public class FluidReactorMenu extends ReactorGuideMenu {
    /** The config card, left of the player's inventory, after all other slots. */
    public static final int CARD_SLOT_X = 5, CARD_SLOT_Y = 164;
    private static final int SLOTS = PARTS + mio_icif_fluid_reactor_handler.TOTAL_ITEM_SLOTS;

    public final Value currentHeat = value(mio_icif_nuclear_reactor_generator::getCurrentHeat), maxHeat = value(mio_icif_nuclear_reactor_generator::getMaxHeat);
    /** The heat the coolant took up, in HU/s as IC2 shows it. */
    public final Value heatOutput = value(mio_icif_nuclear_reactor_generator::fluidOutputRate);
    public final Value inputFluidAmount = value(mio_icif_nuclear_reactor_generator::getInputFluidAmount), inputFluidCapacity = value(mio_icif_nuclear_reactor_generator::inputFluidCapacity),
        outputFluidAmount = value(mio_icif_nuclear_reactor_generator::getOutputFluidAmount), outputFluidCapacity = value(mio_icif_nuclear_reactor_generator::outputFluidCapacity);
    /** What is in the tanks: 0 coolant, 1 water, 2 the steam reactor's, -1 nothing. */
    public final Value inputCoolantKind = value(mio_icif_nuclear_reactor_generator::inputFluidKind), outputCoolantKind = value(mio_icif_nuclear_reactor_generator::outputFluidKind);

    public FluidReactorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public FluidReactorMenu(int id, Inventory inventory, @Nullable mio_icif_nuclear_reactor_generator machine) {
        super(mio_icif_menus.FLUID_REACTOR_MENU_TYPE.get(), id, inventory, machine, FluidReactorMenu::slots, SLOTS);
        for (int i = 0; i < PARTS; i++) addSlot(new SlotItemHandler(items, i, 26 + i % 9 * 18, 25 + i / 9 * 18) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof mio_icif_reactor; }
        });
        input(PARTS + mio_icif_fluid_reactor_handler.INPUT_CELL_SLOT_1, 8, 25);
        output(PARTS + mio_icif_fluid_reactor_handler.OUTPUT_EMPTY_SLOT_1, 8, 115);
        input(PARTS + mio_icif_fluid_reactor_handler.INPUT_CELL_SLOT_2, 188, 25);
        output(PARTS + mio_icif_fluid_reactor_handler.OUTPUT_EMPTY_SLOT_2, 188, 115);
        player(inventory, 26, 161, 219);
        card(CARD_SLOT_X, CARD_SLOT_Y);
    }

    /** The reactor's parts, then the slots beside the tanks. */
    private static IItemHandler slots(mio_icif_nuclear_reactor_generator machine) {
        return new CombinedInvWrapper((IItemHandlerModifiable) machine.getReactorItemHandler(), machine.getFluidHandler().getItemHandler());
    }
}
