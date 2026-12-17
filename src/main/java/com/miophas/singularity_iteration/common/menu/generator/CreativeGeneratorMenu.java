package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.block.generator.mio_icif_block_creative_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_creative_generator;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** 0.1.10.11: the creative generator. Only a creative player or an operator may change it, see {@link mio_icif_block_creative_generator#allowed}. */
public class CreativeGeneratorMenu extends MachineMenu<mio_icif_creative_generator> {
    /** Button ids: presets 0..PRESETS.length-1, then x10, /10, switch. */
    public static final long[] PRESETS = {32L, 128L, 512L, 2048L, 8192L, 32768L, 131072L, 1_000_000L};
    public static final int BUTTON_TIMES_TEN = PRESETS.length, BUTTON_DIVIDE_TEN = PRESETS.length + 1, BUTTON_SWITCH = PRESETS.length + 2;
    /** EU/t: the output that is set, and what the last tick sent. */
    public final Wide rate = wide(mio_icif_creative_generator::rate), lastSent = wide(mio_icif_creative_generator::lastSent);
    public final Value enabled = flag(mio_icif_creative_generator::enabled);

    public CreativeGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public CreativeGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_creative_generator machine) {
        super(mio_icif_menus.CREATIVE_GENERATOR_MENU_TYPE.get(), id, inventory, machine);
    }

    /**
     * Parses a typed output: digits with optional {@code ,}, {@code _} or spaces and an optional
     * suffix k (10^3), M (10^6), G (10^9) or T (10^12), also with one decimal part ("2.5M").
     * Returns -1 for text that is not a number or exceeds {@link mio_icif_creative_generator#MAX_RATE}.
     */
    public static long parseRate(String text) {
        if (text == null) return -1;
        String s = text.replace(",", "").replace("_", "").replace(" ", "").trim();
        if (s.isEmpty()) return -1;
        long scale = 1;
        char last = s.charAt(s.length() - 1);
        switch (Character.toLowerCase(last)) {
            case 'k' -> scale = 1_000L;
            case 'm' -> scale = 1_000_000L;
            case 'g' -> scale = 1_000_000_000L;
            case 't' -> scale = 1_000_000_000_000L;
            default -> { }
        }
        if (scale != 1) s = s.substring(0, s.length() - 1);
        if (s.isEmpty() || !s.matches("\\d{1,13}(\\.\\d{1,12})?")) return -1;
        try {
            var value = new BigDecimal(s).multiply(BigDecimal.valueOf(scale));
            if (value.compareTo(BigDecimal.valueOf(mio_icif_creative_generator.MAX_RATE)) > 0) return -1;
            return value.setScale(0, RoundingMode.DOWN).longValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            return -1;
        }
    }

    /** Server side: a validated typed output. */
    public void applyRate(Player player, long rate) {
        if (blockEntity != null && mio_icif_block_creative_generator.allowed(player)) blockEntity.configure(rate, blockEntity.enabled());
    }

    @Override
    protected boolean pressed(mio_icif_creative_generator generator, Player player, int button) {
        long rate = generator.rate(), most = mio_icif_creative_generator.MAX_RATE;
        boolean on = generator.enabled();
        if (button >= 0 && button < PRESETS.length) generator.configure(PRESETS[button], true);
        else if (button == BUTTON_TIMES_TEN) generator.configure(rate > most / 10 ? most : Math.max(1, rate * 10), on);
        else if (button == BUTTON_DIVIDE_TEN) generator.configure(rate / 10, on);
        else if (button == BUTTON_SWITCH) generator.configure(rate, !on);
        else return false;
        return true;
    }

    @Override public boolean stillValid(Player player) { return super.stillValid(player) && (blockEntity == null || mio_icif_block_creative_generator.allowed(player)); }
}
