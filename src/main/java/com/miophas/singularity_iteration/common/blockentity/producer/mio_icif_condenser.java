// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.blockentity.MachineConversion;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.menu.producer.CondenserMenu;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;

/**
 * Independent condenser: R50 public input/output observations, no predecessor body used.
 * 对齐 IC2 {@code TileEntityCondenser}：inputTank 同时接受蒸汽与过热蒸汽；
 * drain = 基础 100 + 每个散热片 100 mB/t（最多 4 个），每个散热片耗 2 EU/t（无散热片则完全不耗电）；
 * 散热片槽只接受普通散热片。旧存档的罐体迁移仍需单独证据。
 */
public class mio_icif_condenser extends AbstractProcessingMachineBlockEntity implements BlockEntityCapabilities.FluidOwner {
    public static final int TOTAL_SLOTS = 8;
    public static final int VENT_SLOT_1 = 0, VENT_SLOT_2 = 1, VENT_SLOT_3 = 2, VENT_SLOT_4 = 3;
    public static final int INPUT_BUCKET_SLOT = 4, EMPTY_BUCKET_SLOT = 5, BATTERY_SLOT = 6, UPGRADE_SLOT = 7;
    // Capacities and slots preserve the SI public integration contract, not measured reference maxima.
    public static final int STEAM_TANK_CAPACITY = 10000, DISTILLED_TANK_CAPACITY = 10000;
    public static final int BASE_CONDENSE_RATE = 100, MAX_PROGRESS = 10000;
    /** 固定部分为 0（IC2 的冷凝机不耗基础电），散热片开销由 {@link #getEnergyPerTick()} 叠加。 */
    public static final long ENERGY_PER_TICK = 0;
    /** IC2 coolingPerVent：每个散热片额外冷凝 100 mB/t。 */
    public static final int VENT_BONUS = 100;
    /** IC2 ventEUCost：每个散热片 2 EU/t。 */
    public static final long VENT_EU_COST = 2;
    public static final int PRODUCT_PER_BATCH = 100;
    private static final String SAVE_KEY = "scex_condenser_v1";

    /** For recipe viewers: a batch of steam or superheated steam becomes {@link #PRODUCT_PER_BATCH} mB of distilled water; vents speed it up for EU. */
    public static List<MachineConversion> conversions() {
        int ticks = MAX_PROGRESS / BASE_CONDENSE_RATE;
        return List.of(MachineConversion.of(mio_icif_blocks.CONDENSER.get())
            .fluidIn(MAX_PROGRESS, mio_icif_fluids.STEAM.get(), mio_icif_fluids.SUPERHEATEDSTEAM.get())
            .fluidOut(mio_icif_fluids.DISTILLEDWATER.get(), PRODUCT_PER_BATCH).time(ticks)
            .note("conversion.mio_icif.condenser.batch", Quantity.ticks(ticks), BASE_CONDENSE_RATE)
            .note("conversion.mio_icif.condenser.vent", VENT_BONUS, VENT_EU_COST).build());
    }
    private static final SlotLayout LAYOUT = SlotLayout.builder().extra(4).input(1).output(1).battery().upgrade(1).build();
    private final FluidTank steamTank;
    private final FluidTank distilledTank;
    private final IFluidHandler fluidPort;
    private long steamCredit;
    private boolean changing;
    private CompoundTag unmappedLegacy;

    public mio_icif_condenser(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.CONDENSER_ENTITY_TYPE.get());
    }
    public mio_icif_condenser(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        // 对齐 IC2 {@code TileEntityCondenser}（{@code super(100000, 3)} → tier 3 = HV）：
        // 耐压等级和最大输入均为 HV（512 EU/t），低于该电压的电网不会再触发过压爆炸。
        super(pos, state, type, 10000, CableTier.HV.powerRating, 0, MAX_PROGRESS, LAYOUT, ENERGY_PER_TICK, CableTier.HV);
        steamTank = new FluidTank(STEAM_TANK_CAPACITY, fluid -> isSteam(fluid.getFluid())) {
            @Override protected void onContentsChanged() { ContainerToTank.markUnsaved(mio_icif_condenser.this); }
        };
        distilledTank = new FluidTank(DISTILLED_TANK_CAPACITY, fluid -> fluid.getFluid() == distilledFluid()) {
            @Override protected void onContentsChanged() { ContainerToTank.markUnsaved(mio_icif_condenser.this); }
        };
        fluidPort = new IFluidHandler() {
            @Override public int getTanks() { return 2; }
            @Override public FluidStack getFluidInTank(int tank) { return tank(tank).getFluid().copy(); }
            @Override public int getTankCapacity(int tank) { return tank(tank).getCapacity(); }
            @Override public boolean isFluidValid(int tank, FluidStack fluid) {
                if (fluid.isEmpty() || tank < 0 || tank >= 2) return false;
                return tank == 0 ? isSteam(fluid.getFluid()) : fluid.getFluid() == distilledFluid();
            }
            @Override public int fill(FluidStack fluid, FluidAction action) {
                return changing || hasUnmappedLegacy() ? 0 : steamTank.fill(fluid, action);
            }
            @Override public FluidStack drain(FluidStack fluid, FluidAction action) {
                return changing || hasUnmappedLegacy() ? FluidStack.EMPTY : distilledTank.drain(fluid, action);
            }
            @Override public FluidStack drain(int amount, FluidAction action) {
                return changing || hasUnmappedLegacy() ? FluidStack.EMPTY : distilledTank.drain(amount, action);
            }
            private FluidTank tank(int index) {
                if (index < 0 || index > 1) throw new IndexOutOfBoundsException(index);
                return index == 0 ? steamTank : distilledTank;
            }
        };
    }
    protected Fluid steamFluid() { return mio_icif_fluids.STEAM.get(); }
    protected Fluid superheatedSteamFluid() { return mio_icif_fluids.SUPERHEATEDSTEAM.get(); }
    protected Fluid distilledFluid() { return mio_icif_fluids.DISTILLEDWATER.get(); }
    /** IC2 的 inputTank 谓词同时接受蒸汽与过热蒸汽（Fluids.fluidPredicate(steam, superheated_steam)）。 */
    protected boolean isSteam(Fluid fluid) { return fluid == steamFluid() || fluid == superheatedSteamFluid(); }
    public long getReservedSteam() { return steamCredit; }
    public boolean hasUnmappedLegacy() { return unmappedLegacy != null; }
    /** IC2 {@code getVents()}：4 个散热片槽中非空的数量。 */
    public int ventCount() {
        int vents = 0;
        for (int slot = VENT_SLOT_1; slot <= VENT_SLOT_4; slot++) if (!itemHandler.getStackInSlot(slot).isEmpty()) vents++;
        return vents;
    }
    /** IC2 冷凝机不耗基础电，只有散热片按 2 EU/t 计费（超频升级沿用 SI 既有倍率）。 */
    @Override public long getEnergyPerTick() { return VENT_EU_COST * ventCount(); }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_condenser machine) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread() || machine.hasUnmappedLegacy()) return;
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, machine);
        machine.syncLit();   // 0.1.11.361: off 20 ticks after the work
    }
    @Override protected int[] getSlotsForDirection(Direction side) { return new int[]{INPUT_BUCKET_SLOT, EMPTY_BUCKET_SLOT}; }
    @Override protected boolean canExtractItem(int slot, @Nullable Direction side) { return slot == EMPTY_BUCKET_SLOT; }
    @Override public boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (slot >= VENT_SLOT_1 && slot <= VENT_SLOT_4) {
            // IC2 只接受普通散热片（InvSlotConsumableId(..., ItemName.heat_vent)）。
            var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            return id.getNamespace().equals("mio_icif") && id.getPath().equals("reactor/item_reactor_vent");
        }
        if (slot == INPUT_BUCKET_SLOT) return stack.is(Items.BUCKET) || mio_icif_cells.isEmptyCell(stack);
        if (slot == BATTERY_SLOT) return apiIsBattery(stack);
        if (slot == UPGRADE_SLOT) {
            var type = getItemAPI().getUpgradeType(stack); return type != null && !type.isEmpty();
        }
        return false;
    }
    @Override protected boolean canWork() {
        if (changing || hasUnmappedLegacy()) return false;
        if (distilledTank.fill(new FluidStack(distilledFluid(), PRODUCT_PER_BATCH), IFluidHandler.FluidAction.SIMULATE) != PRODUCT_PER_BATCH) return false;
        return steamCredit >= MAX_PROGRESS || !steamTank.isEmpty() && isSteam(steamTank.getFluid().getFluid());
    }
    @Override protected void doWork() {
        if (!canWork()) { stopWork(); return; }
        changing = true;
        try {
            if (steamCredit >= MAX_PROGRESS) {
                var before = distilledTank.getFluid().copy();
                steamCredit -= MAX_PROGRESS;
                if (distilledTank.fill(new FluidStack(distilledFluid(), PRODUCT_PER_BATCH), IFluidHandler.FluidAction.EXECUTE) != PRODUCT_PER_BATCH) {
                    steamCredit += MAX_PROGRESS; distilledTank.setFluid(before); stopWork(); return;
                }
                isWorking = true;
            } else {
                int vents = ventCount();
                // 只有散热片耗电（每个 2 EU/t）。0.1.11.455：没电时散热片停转，机器仍以无散热片的速度冷凝；超频按倍率提高散热片
                // 那部分的冷凝量，不耗电的基础冷凝不变（以前没电就整刻不冷凝，超频只多耗电）。
                double fans = vents > 0 && consumeEnergy() ? vents * paidShare() : 0;
                int drain = (int) Math.min(MAX_PROGRESS, Math.round(BASE_CONDENSE_RATE + fans * VENT_BONUS * exactProgressPerTick()));
                int debit = (int) Math.min(MAX_PROGRESS - steamCredit, Math.min(drain, steamTank.getFluidAmount()));
                var before = steamTank.getFluid().copy();
                steamCredit += debit;
                var actual = steamTank.drain(debit, IFluidHandler.FluidAction.EXECUTE);
                if (actual.getAmount() != debit || !isSteam(actual.getFluid())) {
                    steamCredit -= debit; steamTank.setFluid(before); stopWork(); return;
                }
                if (vents == 0) noteWork(Math.min(1, debit / (double) drain));   // no power, but work
                isWorking = true;
            }
            updateProgress(); ContainerToTank.markUnsaved(this);
        } finally { changing = false; }
    }
    @Override protected void updateProgress() { progress = (int) Math.min(MAX_PROGRESS, steamCredit); }
    @Override protected boolean shouldResetProgress() { return false; }
    @Override protected void checkInputChanged() { /* Container changes cannot erase consumed steam. */ }
    @Override protected void onTick() {
        if (changing || hasUnmappedLegacy()) return;
        var input = itemHandler.getStackInSlot(INPUT_BUCKET_SLOT);
        if (input.isEmpty()) return;
        boolean cell = mio_icif_cells.isEmptyCell(input);
        if (!cell && !input.is(Items.BUCKET)) return;
        var filled = cell ? mio_icif_cells.getFilledCellForFluidStack(distilledFluid()) : new ItemStack(mio_icif_fluids.DISTILLEDWATER_BUCKET.get());
        if (filled.isEmpty()) return;
        var amount = cell ? mio_icif_cells.getCellFluid(filled.copyWithCount(1)) : new FluidStack(distilledFluid(), 1000);
        changing = true;
        try {
            if (ContainerToTank.drainToContainer(itemHandler, INPUT_BUCKET_SLOT, EMPTY_BUCKET_SLOT, distilledTank, amount, filled))
                ContainerToTank.markUnsaved(this);
        } finally { changing = false; }
    }
    @Override protected void handleAutomationUpgrades() { if (!hasUnmappedLegacy()) super.handleAutomationUpgrades(); }
    @Override public IFluidHandler getFluidHandlerCapability(@Nullable Direction side) { return fluidPort; }
    /** 对外流体端口（蒸汽只进 / 蒸馏水只出），供右击容器交互使用。 */
    public IFluidHandler getFluidPort() { return fluidPort; }
    public FluidTank getSteamTank() { return steamTank; }
    public FluidTank getDistilledTank() { return distilledTank; }
    @Override
    protected void state(StateIO s) {
        super.state(s);
        CompoundTag tag = s.tag();
        if (s.saving()) {
                    var own = new CompoundTag(); own.putLong("SteamCredit", steamCredit);
            own.put("Steam", steamTank.writeToNBT(s.registries(), new CompoundTag()));
            own.put("Distilled", distilledTank.writeToNBT(s.registries(), new CompoundTag()));
            if (unmappedLegacy != null) own.put("UnmappedLegacy", unmappedLegacy.copy());
            tag.put(SAVE_KEY, own);
        }
        if (s.loading() && !s.receiving()) {
                    steamCredit = 0; unmappedLegacy = null;
            steamTank.setFluid(FluidStack.EMPTY); distilledTank.setFluid(FluidStack.EMPTY);
            if (tag.contains(SAVE_KEY, Tag.TAG_COMPOUND)) {
                var own = tag.getCompound(SAVE_KEY);
                if (!own.contains("SteamCredit", Tag.TAG_LONG) || own.getLong("SteamCredit") < 0
                        || !own.contains("Steam", Tag.TAG_COMPOUND) || !own.contains("Distilled", Tag.TAG_COMPOUND)) {
                    unmappedLegacy = tag.copy(); isWorking = false; updateProgress(); return;
                }
                steamCredit = Math.max(0, own.getLong("SteamCredit"));
                steamTank.readFromNBT(s.registries(), own.getCompound("Steam"));
                distilledTank.readFromNBT(s.registries(), own.getCompound("Distilled"));
                if (own.contains("UnmappedLegacy", Tag.TAG_COMPOUND)) unmappedLegacy = own.getCompound("UnmappedLegacy").copy();
                if ((!own.getCompound("Steam").isEmpty() && steamTank.isEmpty())
                        || (!own.getCompound("Distilled").isEmpty() && distilledTank.isEmpty())
                        || !steamTank.isEmpty() && !isSteam(steamTank.getFluid().getFluid())
                        || !distilledTank.isEmpty() && distilledTank.getFluid().getFluid() != distilledFluid())
                    unmappedLegacy = tag.copy();
            } else if (!tag.isEmpty()) unmappedLegacy = tag.copy();
            isWorking = false; updateProgress();
        }
    }

    @Override public int getMaxProgress() { return MAX_PROGRESS; }
    @Override public Component getDisplayName() { return Component.translatable("container.mio_icif.condenser"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new CondenserMenu(id, inventory, this); }

    /** 0.1.11.446: only heat vents use energy. */
    @Override protected void explain(List<MachineProblem> out) {
        super.explain(out);
        int vents = ventCount();
        if (vents == 0) out.removeIf(p -> p.cause() == Cause.NO_POWER);
        if (hasUnmappedLegacy()) {
            out.add(MachineProblem.of(Cause.TRIPPED).about(Explain.about("saved_state")));
            return;
        }
        if (distilledTank.getSpace() < PRODUCT_PER_BATCH) out.add(Explain.tankFull(distilledTank));
        else if (!isWorking && steamTank.isEmpty() && steamCredit < MAX_PROGRESS)
            out.add(MachineProblem.of(Cause.NO_FLUID).about(Explain.name(steamFluid())));
        else if (isWorking && vents < 4 && steamTank.getSpace() == 0)
            out.add(MachineProblem.of(Cause.DERATED).about(Explain.about("few_vents"))
                .amount(BASE_CONDENSE_RATE + vents * VENT_BONUS, BASE_CONDENSE_RATE + 4 * VENT_BONUS, Unit.MILLIBUCKETS_PER_TICK));
    }

    /** The limits are those of four heat vents; without vents it uses no EU. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        int vents = VENT_SLOT_4 - VENT_SLOT_1 + 1;
        out.main("spec.mio_icif.condense_rate", BASE_CONDENSE_RATE + vents * VENT_BONUS, SpecSheet.Unit.MILLIBUCKETS_PER_TICK, SpecSheet.Sense.UP_TO);
        out.main("spec.mio_icif.use", vents * VENT_EU_COST, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.words("spec.mio_icif.conversion", Component.translatable("spec.mio_icif.conversion.value", Quantity.exact(MAX_PROGRESS) + " mB", PRODUCT_PER_BATCH + " mB"), true);
        out.detail("spec.mio_icif.condense_rate_bare", BASE_CONDENSE_RATE, SpecSheet.Unit.MILLIBUCKETS_PER_TICK);
        out.detail("spec.mio_icif.steam_tank", STEAM_TANK_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
        out.detail("spec.mio_icif.distilled_tank", DISTILLED_TANK_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    /** 0.1.11.455: a short supply slows it down instead of stopping it, and running on adds work. */
    @Override
    protected boolean followsSupply() { return true; }

    /** mB of steam a tick with its vents at full power: a batch is {@link #MAX_PROGRESS}. */
    @Override
    protected double progressRate() { return BASE_CONDENSE_RATE + ventCount() * VENT_BONUS * exactProgressPerTick(); }

    /** It condenses by its fans alone; there is nothing that runs up. */
    @Override
    protected double momentumBonus() { return 0; }
}
