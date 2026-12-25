package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import com.miophas.singularity_iteration.common.item.reactor.mio_icif_reactor;
import com.miophas.singularity_iteration.common.reactor.ReactorLayoutGuide;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** The nuclear reactor that makes EU: 0.1.11.21 the control room. */
public class NuclearReactorGeneratorMenu extends ReactorGuideMenu {
    public static final int REACTOR_SLOTS_X = 14, REACTOR_SLOTS_Y = 16;
    /** 0.1.11.76: the config card, left of the player's inventory, after all other slots. */
    public static final int CARD_SLOT_X = 27, CARD_SLOT_Y = 178;
    public final Value heat = value(m -> m.getHeatStorage().getHeatStored()), maxHeat = value(m -> m.getHeatStorage().getMaxHeatStored()),
        output = value(mio_icif_nuclear_reactor_generator::getCurrentOutput), columns = value(mio_icif_nuclear_reactor_generator::getAvailableColumns),
        feedRate = value(mio_icif_nuclear_reactor_generator::getFeedRate);
    /** The heat of the last cycle: made, taken away, left in the hull. */
    public final Value generated = value(mio_icif_nuclear_reactor_generator::getBalanceGenerated), emitted = value(mio_icif_nuclear_reactor_generator::getBalanceEmitted),
        hullChange = value(mio_icif_nuclear_reactor_generator::getBalanceHull);
    /** The slots of the hottest parts (-1 none) and how hot they are in thousandths. */
    public final Values hottest = values(3, m -> row(3, m::hottestSlot)), hottestShare = values(3, m -> row(3, m::hottestShare));
    /** The last cycles, the oldest first: the hull's heat in thousandths, EU/t. */
    public final Values hullRecord = values(mio_icif_nuclear_reactor_generator.RECORD, m -> row(mio_icif_nuclear_reactor_generator.RECORD, m::hullRecord)),
        euRecord = values(mio_icif_nuclear_reactor_generator.RECORD, m -> row(mio_icif_nuclear_reactor_generator.RECORD, m::euRecord));

    public NuclearReactorGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public NuclearReactorGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_nuclear_reactor_generator machine) {
        super(mio_icif_menus.NUCLEAR_REACTOR_GENERATOR_MENU_TYPE.get(), id, inventory, machine, mio_icif_nuclear_reactor_generator::getReactorItemHandler, PARTS);
        for (int i = 0; i < PARTS; i++) {
            int column = i % 9;   // the client has no reactor to ask, only the number of chambers
            single(i, REACTOR_SLOTS_X + column * 18, REACTOR_SLOTS_Y + i / 9 * 18,
                stack -> stack.getItem() instanceof mio_icif_reactor && (machine != null || column < columns.get()));
        }
        player(inventory, 69, 160, 218);
        card(CARD_SLOT_X, CARD_SLOT_Y);
    }

    private static int[] row(int count, IntUnaryOperator read) { return IntStream.range(0, count).map(read).toArray(); }

    /** The setting of {@link #stepped} besides {@link #SETPOINT}: the feed rate. */
    public static final int FEED = 0;

    @Override
    protected boolean stepped(mio_icif_nuclear_reactor_generator reactor, Player player, int setting, int by) {
        if (setting == FEED) reactor.setFeedRate(reactor.getFeedRate() + by);
        else if (!super.stepped(reactor, player, setting, by)) return false;
        click(reactor, player);
        return true;
    }

    private static void click(mio_icif_nuclear_reactor_generator reactor, Player player) {
        player.level().playSound(null, reactor.getBlockPos(), mio_icif_sounds.UI_CLICK.get(), SoundSource.BLOCKS, 0.6F, 0.8F + reactor.getFeedRate() / 20F);
    }

    /** 0, 1, 2: slower, faster, as it was; 3, 4: by 4; every button but the card's clicks. */
    @Override
    protected boolean pressed(mio_icif_nuclear_reactor_generator reactor, Player player, int button) {
        switch (button) {
            case 0 -> reactor.setFeedRate(reactor.getFeedRate() - 1);
            case 1 -> reactor.setFeedRate(reactor.getFeedRate() + 1);
            case 2 -> reactor.setFeedRate(1);
            case 3 -> reactor.setFeedRate(reactor.getFeedRate() - 4);
            case 4 -> reactor.setFeedRate(reactor.getFeedRate() + 4);
            default -> { if (!super.pressed(reactor, player, button)) return false; }
        }
        if (!ReactorLayoutGuide.isButton(button)) click(reactor, player);
        return true;
    }
}
