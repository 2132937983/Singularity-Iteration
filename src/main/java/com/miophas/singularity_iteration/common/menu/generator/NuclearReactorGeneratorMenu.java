package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import com.miophas.singularity_iteration.common.item.reactor.ReactorConfigCardItem;
import com.miophas.singularity_iteration.common.item.reactor.mio_icif_reactor;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.reactor.ReactorLayoutGuide;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The nuclear reactor that makes EU: 0.1.11.21 the control room. */
public class NuclearReactorGeneratorMenu extends MachineMenu<mio_icif_nuclear_reactor_generator> implements ReactorGuideMenu {
    public static final int REACTOR_SLOTS_X = 14, REACTOR_SLOTS_Y = 20, SLOTS = 54;
    /** 0.1.11.76: the config card, left of the player's inventory, after all other slots. */
    public static final int CARD_SLOT_X = 27, CARD_SLOT_Y = 218;
    public final Value heat = value(m -> m.getHeatStorage().getHeatStored()), maxHeat = value(m -> m.getHeatStorage().getMaxHeatStored()),
        output = value(mio_icif_nuclear_reactor_generator::getCurrentOutput), columns = value(mio_icif_nuclear_reactor_generator::getAvailableColumns),
        feedRate = value(mio_icif_nuclear_reactor_generator::getFeedRate);
    /** 0.1.10.39: why the reactor makes nothing ({@code STATUS_*} of the reactor); the SCRAM setpoint in percent, 100 is off. */
    public final Value status = value(mio_icif_nuclear_reactor_generator::statusCode), setpoint = value(mio_icif_nuclear_reactor_generator::getScramSetpoint),
        tripped = flag(mio_icif_nuclear_reactor_generator::isTripped);
    /** The heat of the last cycle: made, taken away, left in the hull. */
    public final Value generated = value(mio_icif_nuclear_reactor_generator::getBalanceGenerated), emitted = value(mio_icif_nuclear_reactor_generator::getBalanceEmitted),
        hullChange = value(mio_icif_nuclear_reactor_generator::getBalanceHull);
    /** The slots of the hottest parts (-1 none) and how hot they are in thousandths. */
    public final Values hottest = values(3, m -> row(3, m::hottestSlot)), hottestShare = values(3, m -> row(3, m::hottestShare));
    /** The last cycles, the oldest first: the hull's heat in thousandths, EU/t. */
    public final Values hullRecord = values(mio_icif_nuclear_reactor_generator.RECORD, m -> row(mio_icif_nuclear_reactor_generator.RECORD, m::hullRecord)),
        euRecord = values(mio_icif_nuclear_reactor_generator.RECORD, m -> row(mio_icif_nuclear_reactor_generator.RECORD, m::euRecord));
    private final SimpleContainer card = new SimpleContainer(1);
    private final int cardIndex;
    private final ReactorLayoutGuide.Data guide;

    public NuclearReactorGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public NuclearReactorGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_nuclear_reactor_generator machine) {
        super(mio_icif_menus.NUCLEAR_REACTOR_GENERATOR_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getReactorItemHandler(), SLOTS);
        for (int i = 0; i < SLOTS; i++) {
            int column = i % 9;   // the client has no reactor to ask, only the number of chambers
            single(i, REACTOR_SLOTS_X + column * 18, REACTOR_SLOTS_Y + i / 9 * 18,
                stack -> stack.getItem() instanceof mio_icif_reactor && (machine != null || column < columns.get()));
        }
        player(inventory, 69, 200, 258);
        cardIndex = slots.size();
        addSlot(new ReactorLayoutGuide.CardSlot(card, CARD_SLOT_X, CARD_SLOT_Y));
        guide = new ReactorLayoutGuide.Data(machine);
        addDataSlots(guide);
    }

    private static int[] row(int count, IntUnaryOperator read) { return IntStream.range(0, count).map(read).toArray(); }

    @Override public ReactorLayoutGuide.Data guideData() { return guide; }
    @Override public int cardSlotIndex() { return cardIndex; }

    /** 0.1.11.76: the card goes back to the player (or drops at the player) when the screen closes. */
    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer) clearContainer(player, card);
    }

    /** 0.1.11.76: Shift-click moves a config card between the player inventory and the card slot. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        ItemStack stack = slots.get(index).getItem(), before = stack.copy();
        boolean fromCard = index == cardIndex;
        if (stack.isEmpty() || !fromCard && (index < SLOTS || !ReactorConfigCardItem.isCard(stack))) return super.quickMoveStack(player, index);
        if (!(fromCard ? moveItemStackTo(stack, SLOTS, cardIndex, true) : moveItemStackTo(stack, cardIndex, cardIndex + 1, false))) return ItemStack.EMPTY;
        slots.get(index).setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        return before;
    }

    /** 0, 1, 2: slower, faster, as it was; 3, 4: by 4; 10 to 13: SCRAM, reset, setpoint down and up; the rest is the card's. */
    @Override
    protected boolean pressed(mio_icif_nuclear_reactor_generator reactor, Player player, int button) {
        if (ReactorLayoutGuide.isButton(button)) return ReactorLayoutGuide.click(button, player, reactor, card, guide);
        int rate = reactor.getFeedRate(), setpoint = reactor.getScramSetpoint();
        switch (button) {
            case 0 -> reactor.setFeedRate(rate - 1);
            case 1 -> reactor.setFeedRate(rate + 1);
            case 2 -> reactor.setFeedRate(1);
            case 3 -> reactor.setFeedRate(rate - 4);
            case 4 -> reactor.setFeedRate(rate + 4);
            case 10 -> reactor.scram();
            case 11 -> reactor.resetTrip();
            case 12 -> reactor.setScramSetpoint(setpoint - 5);
            case 13 -> reactor.setScramSetpoint(setpoint + 5);
            default -> { return false; }
        }
        player.level().playSound(null, reactor.getBlockPos(), mio_icif_sounds.UI_CLICK.get(), SoundSource.BLOCKS, 0.6F, 0.8F + reactor.getFeedRate() / 20F);
        return true;
    }
}
