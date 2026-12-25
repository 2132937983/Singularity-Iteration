package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import com.miophas.singularity_iteration.common.item.reactor.ReactorConfigCardItem;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.reactor.ReactorLayoutGuide;
import java.util.function.Function;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.76: a nuclear reactor with the config card slot and the layout guide ({@link ReactorLayoutGuide}), and the SCRAM
 * controls. Menu slots 0..53 are the reactor slots.
 */
public abstract class ReactorGuideMenu extends MachineMenu<mio_icif_nuclear_reactor_generator> {
    public static final int PARTS = 54;
    /** Why the reactor makes nothing ({@code STATUS_*} of the reactor); the SCRAM setpoint in percent, 100 is off. */
    public final Value status = value(mio_icif_nuclear_reactor_generator::statusCode), setpoint = value(mio_icif_nuclear_reactor_generator::getScramSetpoint),
        tripped = flag(mio_icif_nuclear_reactor_generator::isTripped);
    private final SimpleContainer card = new SimpleContainer(1);
    private final ReactorLayoutGuide.Data guide;
    private final int machineSlots;
    private int cardIndex;

    protected ReactorGuideMenu(MenuType<?> type, int id, Inventory inventory, @Nullable mio_icif_nuclear_reactor_generator machine,
            Function<mio_icif_nuclear_reactor_generator, IItemHandler> items, int machineSlots) {
        super(type, id, inventory, machine, items, machineSlots);
        this.machineSlots = machineSlots;
        guide = new ReactorLayoutGuide.Data(machine);
        addDataSlots(guide);
    }

    /** The card slot, after all other slots. */
    protected final void card(int x, int y) {
        cardIndex = slots.size();
        addSlot(new ReactorLayoutGuide.CardSlot(card, x, y));
    }

    /** The synced guide and the result of the last card button. */
    public final ReactorLayoutGuide.Data guideData() { return guide; }
    /** The menu index of the card slot. */
    public final int cardSlotIndex() { return cardIndex; }

    /** The card goes back to the player (or drops at the player) when the screen closes. */
    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer) clearContainer(player, card);
    }

    /** A shift-click moves a config card between the player's inventory and the card slot only. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        if (index == cardIndex) return move(index, machineSlots, cardIndex);
        return index >= machineSlots && ReactorConfigCardItem.isCard(slots.get(index).getItem()) ? move(index, cardIndex, cardIndex + 1) : super.quickMoveStack(player, index);
    }

    /** The setting of {@link #stepped}: the heat, in percent, at which the reactor trips. */
    public static final int SETPOINT = 1;

    @Override
    protected boolean stepped(mio_icif_nuclear_reactor_generator reactor, Player player, int setting, int by) {
        if (setting != SETPOINT) return false;
        reactor.setScramSetpoint(reactor.getScramSetpoint() + by);
        return true;
    }

    /** 10 to 13: SCRAM, reset, setpoint down and up; the rest is the card's. */
    @Override
    protected boolean pressed(mio_icif_nuclear_reactor_generator reactor, Player player, int button) {
        if (ReactorLayoutGuide.isButton(button)) return ReactorLayoutGuide.click(button, player, reactor, card, guide);
        switch (button) {
            case 10 -> reactor.scram();
            case 11 -> reactor.resetTrip();
            case 12 -> reactor.setScramSetpoint(reactor.getScramSetpoint() - 5);
            case 13 -> reactor.setScramSetpoint(reactor.getScramSetpoint() + 5);
            default -> { return false; }
        }
        return true;
    }
}
