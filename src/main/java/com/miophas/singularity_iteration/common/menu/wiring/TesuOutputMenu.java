package com.miophas.singularity_iteration.common.menu.wiring;

import com.miophas.singularity_iteration.common.blockentity.batbox.TesuOutputPortBlockEntity;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.menu.generator.CreativeGeneratorMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.191: the TESU output port, after the Creative Generator: no slots; a typed output comes with {@code TesuOutputPacket}.
 * Any player within reach may set it.
 */
public class TesuOutputMenu extends MachineMenu<TesuOutputPortBlockEntity> {
    /** The buttons: the voltages' full packets 0..9 (IV..MAX), then x10, /10, the switch. */
    public static final int VOLTAGES = TesuOutputPortBlockEntity.TIERS.length, BUTTON_TIMES_TEN = VOLTAGES, BUTTON_DIVIDE_TEN = VOLTAGES + 1, BUTTON_SWITCH = VOLTAGES + 2;

    public final Wide rate = wide(TesuOutputPortBlockEntity::rate), lastSent = wide(TesuOutputPortBlockEntity::lastSent);
    public final Value enabled = flag(TesuOutputPortBlockEntity::enabled), tierIndex = value(TesuOutputPortBlockEntity::tierIndex);
    /** Whether the port is on a formed TESU, and that one's energy. */
    public final Value formed = flag(m -> m.controller() != null);
    public final Wide stored = wide(m -> m.controller() == null ? 0 : m.controller().getStoredEnergy()), capacity = wide(m -> m.controller() == null ? 0 : m.controller().getEnergyCapacity());

    public TesuOutputMenu(int id, Inventory inventory, FriendlyByteBuf opened) {
        this(id, inventory, (TesuOutputPortBlockEntity) null);
        blockPos = opened.readBlockPos();
    }

    public TesuOutputMenu(int id, Inventory inventory, @Nullable TesuOutputPortBlockEntity machine) {
        super(mio_icif_menus.TESU_OUTPUT_MENU_TYPE.get(), id, inventory, machine);
    }

    /** A typed output (digits, k/M/G suffixes as on the Creative Generator), or -1 when it is no number or over the MAX packet. */
    public static long parseRate(String text) {
        long rate = CreativeGeneratorMenu.parseRate(text);
        return rate > TesuOutputPortBlockEntity.MAX_RATE ? -1 : rate;
    }

    @Override
    protected boolean pressed(TesuOutputPortBlockEntity port, Player player, int button) {
        if (button < 0 || button > BUTTON_SWITCH) return false;
        long rate = port.rate();
        if (button < VOLTAGES) rate = TesuOutputPortBlockEntity.tierOf(button).getPowerRating();
        else if (button == BUTTON_TIMES_TEN) rate = Math.max(1, rate * 10);
        else if (button == BUTTON_DIVIDE_TEN) rate /= 10;
        port.configure(rate, port.enabled() != (button == BUTTON_SWITCH));
        return true;
    }

    /** Server: a typed output. */
    public void applyRate(long rate) {
        if (blockEntity != null && rate >= 0) blockEntity.configure(rate, blockEntity.enabled());
    }
}
