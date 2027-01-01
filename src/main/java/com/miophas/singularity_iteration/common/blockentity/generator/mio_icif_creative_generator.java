// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_block_creative_generator;
import com.miophas.singularity_iteration.common.menu.generator.CreativeGeneratorMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.api.energy.IEnergyPacketSource;
import com.miophas.singularity_iteration.core.api.energy.IOverloadFreeEnergySource;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;

/**
 * 0.1.10.11: Creative Generator, a debug source for creative mode.
 *
 * <ul>
 *   <li>Every tick it offers exactly the set output (EU/t) on all six faces: its buffer is refilled to
 *       the output and holds nothing more.</li>
 *   <li>One packet of the whole output per tick, also below one full packet. The packet size has no
 *       tier limit.</li>
 *   <li>Its deliveries never melt cables, strip insulation, shock or explode receivers
 *       ({@link IOverloadFreeEnergySource}). Receivers still take only what they have room for and
 *       what their rated input allows.</li>
 *   <li>Output 0 to {@link #MAX_RATE} EU/t, switchable off. Only a creative player (or an operator)
 *       can open its screen and change it; see the block.</li>
 * </ul>
 */
public class mio_icif_creative_generator extends AbstractEnergyBlockEntity implements IEnergyPacketSource, IOverloadFreeEnergySource {
    public static final long DEFAULT_RATE = 8192L;
    /** Highest output: one trillion EU/t (exact in double meters, far above any tier). */
    public static final long MAX_RATE = 1_000_000_000_000L;

    private long rate = DEFAULT_RATE;
    private boolean enabled = true;
    /** Balance after the last refill, and the EU that left the buffer since (shown in the screen). */
    private long refilledTo;
    private long lastSent;

    public mio_icif_creative_generator(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.CREATIVE_GENERATOR_ENTITY_TYPE.get(), DEFAULT_RATE, 0, DEFAULT_RATE, CableTier.MAX);
        setAsPowerSource(DEFAULT_RATE);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_creative_generator generator) {
        if (level.isClientSide()) return;
        generator.lastSent = Math.max(0, generator.refilledTo - generator.energyStorage.getAmount());
        generator.refill();
        boolean active = generator.enabled && generator.rate > 0;
        if (state.hasProperty(mio_icif_block_creative_generator.ACTIVE) && state.getValue(mio_icif_block_creative_generator.ACTIVE) != active)
            level.setBlock(pos, state.setValue(mio_icif_block_creative_generator.ACTIVE, active), 3);
    }

    /** Fills the buffer to the output (or empties it while off). */
    private void refill() {
        long target = enabled ? rate : 0;
        long stored = energyStorage.getAmount();
        if (stored > target) {
            energyStorage.setEnergy(target);
        } else if (stored < target) {
            energyStorage.scexGenerateEnergy(EnergyAmount.of(target - stored), false);
        }
        refilledTo = energyStorage.getAmount();
    }

    public long rate() { return rate; }
    public boolean enabled() { return enabled; }
    public long lastSent() { return lastSent; }

    /** Sets the output (clamped to 0 .. {@link #MAX_RATE}) and the switch; server side. */
    public void configure(long newRate, boolean on) {
        long clamped = Math.max(0, Math.min(MAX_RATE, newRate));
        if (clamped == rate && on == enabled) return;
        rate = clamped;
        enabled = on;
        long limit = Math.max(1, rate);
        energyStorage.setCapacity(limit);
        energyStorage.setMaxExtract(limit);
        setAsPowerSource(limit);
        refill();
        setChanged();
    }

    @Override
    public EnergyPacketPolicy getEnergyPacketPolicy() {
        return new EnergyPacketPolicy(Math.max(1, rate), 1, true);
    }

    @Override
    public boolean ignoresOverload() {
        return true;
    }

    @Override
    public long getPowerOutput() {
        return enabled ? rate : 0;
    }

    // ------------------------------------------------------------------ screen

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.mio_icif.generator.block_creative_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new CreativeGeneratorMenu(id, playerInventory, this);
    }

    // ------------------------------------------------------------------ save

    @Override
    protected void state(StateIO s) {
        super.state(s);
        rate = Math.clamp(s.io("CreativeRate", rate), 0, MAX_RATE);
        enabled = s.io("CreativeEnabled", enabled);
        if (s.has("CreativeRate")) {
            long limit = Math.max(1, rate);
            energyStorage.setCapacity(limit);
            energyStorage.setMaxExtract(limit);
            setAsPowerSource(limit);
        }
    }

    /** 0.1.11.458: its window shows a lamp for each voltage that the output reaches, LV to ZPMV; black while it is off. */
    public static double volts(long output) {
        int lamps = 0;
        for (CableTier tier : VOLTS) if (output > 0 && output >= tier.powerRating) lamps++;
        return output > 0 ? Math.max(1, lamps) / (double) VOLTS.length : 0;
    }
    private static final CableTier[] VOLTS = {CableTier.LV, CableTier.MV, CableTier.HV, CableTier.EV, CableTier.IV, CableTier.LuV, CableTier.ZPMV};

    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        long output = getPowerOutput();
        out.running(output > 0);
        if (output > 0) out.level(volts(output));
    }

    /** Its store is always one tick of the output that the player sets. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.without("spec.mio_icif.storage");
        out.main("spec.mio_icif.output", MAX_RATE, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.priority");
        out.flag("setting.mio_icif.output_on", enabled, true, on -> configure(rate, on));
        out.number("setting.mio_icif.output_rate", rate, DEFAULT_RATE, 0, MAX_RATE, v -> configure(v, enabled),
            v -> Component.literal(Quantity.exact(v) + " EU/t"));
    }

    /** Only who may open its window. */
    @Override
    public boolean maySet(Player player) { return mio_icif_block_creative_generator.allowed(player); }

    /** 0.1.11.446 */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        long stored = energyStorage.getAmount();
        if (!enabled) out.add(MachineProblem.of(Cause.SWITCHED_OFF));
        else if (rate <= 0) out.add(MachineProblem.of(Cause.SETTING).about(Explain.about("output_zero")));
        else if (stored >= rate) out.add(MachineProblem.of(Cause.STORE_FULL).amount(stored, rate, Unit.EU));
    }
}
