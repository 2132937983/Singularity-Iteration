package com.miophas.singularity_iteration.common.blockentity.batbox;

import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.common.multiblock.StructureCheck;
import java.util.Locale;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.miophas.singularity_iteration.common.menu.storage.TesuControllerMenu;
import com.miophas.singularity_iteration.common.multiblock.TesuStructure;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.machine.IMultiblockStructure;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyPart;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.158: 227,000,000,000 EU (189 cells); a wireless output port in a port slot is bound too (the field of {@link TesuWireless}).
 *
 * <p>0.1.11.168: the structure is a 7 x 7 x 13 box now (still 189 cells, the same capacity).
 *
 * <p>0.1.11.157: the TESU (太级储电罐) controller: the core of the 7 x 7 x 13 storage cylinder, 200,000,000,000 EU. It works as the
 * GESU core does: it stores, and its ports move the energy in and out (input ports at any voltage, output ports at the voltage
 * set on each). Unlike the GESU core it stands in the outer ring, so it takes and gives nothing on its own faces: a cable on
 * it would go round the ports.
 *
 * <p>It checks its structure ({@link TesuStructure}) every second; when formed it binds the ports in the port slots, when broken
 * it lets them go. A check that meets an unloaded chunk changes nothing. A charge slot and a discharge slot as on the GESU.
 */
@SuppressWarnings("null")
public class TesuControllerBlockEntity extends StorageCoreBlockEntity {

    public static final long CAPACITY = 227_000_000_000L;   // 0.1.11.158: 189 cells (was 200B with 81)
    /** Ticks between structure checks (unformed vs formed). */
    public static final int CHECK_TICKS = 20;
    public static final int CHECK_FORMED_TICKS = 100;
    private static final ICableTier MAX_TIER = MioIcifAPI.instance().getEnergyNetAPI().getCableTier("max");

    private final List<BlockPos> inputs = new ArrayList<>(), outputs = new ArrayList<>(), wireless = new ArrayList<>();
    private int checkIn;
    /** The first wrong position of the last failed check (for the screen), and what belongs there. */
    @Nullable private BlockPos wrongAt;
    @Nullable private TesuStructure.Part expected;
    /** The first position in a chunk that is not loaded, when that stopped the last check. */
    @Nullable private BlockPos unloadedAt;

    public TesuControllerBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.TESU_CONTROLLER.get(), CAPACITY, 0, 0, MAX_TIER);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, TesuControllerBlockEntity be) {
        if (level.isClientSide()) return;
        AbstractEnergyBlockEntity.tick(level, pos, state, be);
        be.tickItems();
        if (--be.checkIn <= 0) {
            be.check();
            be.checkIn = be.isStructureComplete() ? CHECK_FORMED_TICKS : CHECK_TICKS;
        }
    }

    private Direction facing() {
        BlockState s = getBlockState();
        return s.hasProperty(mio_icif_entity_block.FACING) ? s.getValue(mio_icif_entity_block.FACING) : Direction.NORTH;
    }

    /** Checks the structure now and binds or lets go of the ports. */
    public void check() {
        if (level == null || level.isClientSide()) return;
        TesuStructure.Check c = TesuStructure.get().check(level, worldPosition, facing());
        unloadedAt = c.unloaded() ? c.wrongAt() : null;
        if (c.unloaded()) return;
        wrongAt = c.wrongAt();
        expected = c.expected();
        if (c.formed()) form(c.inputs(), c.outputs(), c.wireless());
        else if (isStructureComplete() || !inputs.isEmpty() || !outputs.isEmpty() || !wireless.isEmpty()) breakUp();
    }

    private void form(List<BlockPos> in, List<BlockPos> out, List<BlockPos> wl) {
        boolean same = isStructureComplete() && inputs.equals(in) && outputs.equals(out) && wireless.equals(wl);
        if (!same) {
            List<BlockPos> gone = new ArrayList<>(inputs);
            gone.addAll(outputs);
            gone.addAll(wireless);
            gone.removeAll(in);
            gone.removeAll(out);
            gone.removeAll(wl);
            for (BlockPos p : gone) detach(p);
            inputs.clear();
            inputs.addAll(in);
            outputs.clear();
            outputs.addAll(out);
            wireless.clear();
            wireless.addAll(wl);
        }
        for (BlockPos p : inputs) bind(p);
        for (BlockPos p : outputs) bind(p);
        for (BlockPos p : wireless) bind(p);
        if (!same) {
            setStructureComplete(true);
            setChanged();
        }
    }

    private void breakUp() {
        for (BlockPos p : inputs) detach(p);
        for (BlockPos p : outputs) detach(p);
        for (BlockPos p : wireless) detach(p);
        inputs.clear();
        outputs.clear();
        wireless.clear();
        setStructureComplete(false);
        setChanged();
    }

    private void bind(BlockPos p) {
        if (level.isLoaded(p) && level.getBlockEntity(p) instanceof TesuWirelessPortBlockEntity port) { port.bind(worldPosition); return; }
        if (level.isLoaded(p) && level.getBlockEntity(p) instanceof MultiblockEnergyPart part
                && (!part.isStructureCompleted() || !worldPosition.equals(part.getCorePosition()))) {
            part.setCorePosition(worldPosition);
            part.setStructureCompleted(true);
            part.setChanged();
        }
    }

    private void detach(BlockPos p) {
        if (level.isLoaded(p) && level.getBlockEntity(p) instanceof TesuWirelessPortBlockEntity port) { port.bind(null); return; }
        if (level.isLoaded(p) && level.getBlockEntity(p) instanceof MultiblockEnergyPart part && worldPosition.equals(part.getCorePosition()))
            part.detachFromCore();
    }

    /** The block is gone: let every port go. */
    public void released() { breakUp(); }

    @Override public void onMultiblockFormed(IMultiblockStructure structure) { check(); }
    @Override public void onMultiblockBroken() { breakUp(); }

    @Override
    protected void explainStructure(List<MachineProblem> out) {
        if (unloadedAt != null) out.add(StructureCheck.wrongAt(unloadedAt, null));
        else if (wrongAt != null && expected != null)
            out.add(StructureCheck.wrongAt(wrongAt, Component.translatable("gui.mio_icif.tesu.part." + expected.name().toLowerCase(Locale.ROOT))));
        else super.explainStructure(out);
    }

    /** Adds what a port of {@code core} says: it is on no formed TESU, or the TESU is empty. */
    static void explainPort(@Nullable TesuControllerBlockEntity core, List<MachineProblem> out) {
        if (core == null) out.add(MachineProblem.of(Cause.STRUCTURE).about(Component.translatable("gui.mio_icif.tesu_output.unformed")));
        else if (core.getStoredEnergy() <= 0) out.add(MachineProblem.of(Cause.NO_POWER).about(core.getDisplayName()));
    }

    // ---- readings ------------------------------------------------------------------------------------------------------

    public int inputCount() { return inputs.size(); }
    public int outputCount() { return outputs.size(); }
    public int wirelessCount() { return wireless.size(); }
    @Nullable public BlockPos wrongAt() { return wrongAt; }
    @Nullable public TesuStructure.Part expected() { return expected; }

    /** EU a tick the input ports can take in (each a MAX packet). */
    public long inputRate() { return inputs.size() * MAX_TIER.getPowerRating(); }

    /** EU a tick the output ports can send (each one packet of its voltage). */
    public long outputRate() {
        long sum = 0;
        if (level == null) return 0;
        for (BlockPos p : outputs)
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof TesuOutputPortBlockEntity port) sum += port.rate();
        return sum;
    }

    // ---- no energy through the controller's own faces ---------------------------------------------------------------

    @Override public double getDemandedEnergy() { return 0.0D; }
    /** The input ports are the load, not the controller. */
    @Override protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.priority");
    }
    @Override public double injectEnergy(Direction direction, double amount, double voltage) { return amount; }

    @Override
    public Component getDisplayName() { return Component.translatable("container.mio_icif.tesu_controller"); }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new TesuControllerMenu(containerId, playerInventory, this);
    }

    // ---- save --------------------------------------------------------------------------------------------------------

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.positions("TesuInputs", inputs);
        s.positions("TesuOutputs", outputs);
        s.positions("TesuWireless", wireless);
        s.beside(tag -> ContainerHelper.saveAllItems(tag, items, s.registries()), tag -> {
            items.clear();
            ContainerHelper.loadAllItems(tag, items, s.registries());
        });
        if (s.loading()) checkIn = 0;   // check the world on the first tick
    }

    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.storage", energyStorage.getCapacity(), SpecSheet.Unit.EU);
    }
}
