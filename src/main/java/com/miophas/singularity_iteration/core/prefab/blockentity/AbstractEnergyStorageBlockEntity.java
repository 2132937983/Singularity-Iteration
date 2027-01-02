package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.prefab.inventory.ItemHandlerContainer;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.item.IItemAPI;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.energy.grid.EnergyNetGlobal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.api.machine.IEnergyContainerBlock;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import com.miophas.singularity_iteration.core.runtime.energy.FeMachineBridge;
import java.util.Arrays;
import java.util.List;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Base class for energy container block entities.
 * It extends AbstractEnergyBlockEntity. It is the base class for energy storage block entities.
 * It gives a larger energy capacity and higher energy transfer rates.
 * It uses the EU (Energy Unit) energy system.
 * 
 * <p>Charge and discharge operations go through IItemAPI. Add-ons can register custom battery and armor types.
 * 
 * Redstone modes (based on IC2):
 * 0 - Do not emit a redstone signal.
 * 1 - Emit a signal when the energy is almost full (energy >= capacity - output*20).
 * 2 - Emit a signal when the energy is in the middle range (output < energy < capacity - output).
 * 3 - Emit a signal when the energy is not full (energy < capacity - output).
 * 4 - Emit a signal when the energy is almost empty (energy < output).
 * 5 - Stop the energy output when a redstone signal is received.
 * 6 - Stop the output when a redstone signal is received, but continue the output when the energy is full.
 * 7 - Output energy only when a redstone signal is received.
 */
@SuppressWarnings("null")
public class AbstractEnergyStorageBlockEntity extends AbstractEnergyBlockEntity implements ItemHandlerContainer, IEnergyContainerBlock {

    // ==================== API method layer ====================
    // Charge and discharge operations go through IItemAPI. Subclasses can override them to support custom battery or armor types.

    /**
     * Gets the item API instance.
     */
    protected IItemAPI getItemAPI() {
        return MioIcifAPI.instance().getItemAPI();
    }

    /**
     * Uses the API to check if the item is a battery.
     */
    protected boolean apiIsBattery(ItemStack stack) {
        return getItemAPI().isBattery(stack);
    }

    /**
     * Uses the API to check if the item is electric armor.
     */
    protected boolean apiIsElectricArmor(ItemStack stack) {
        return getItemAPI().isElectricArmor(stack);
    }

    /**
     * Uses the API to check if the item is an electric tool.
     */
    protected boolean apiIsElectricTool(ItemStack stack) {
        return getItemAPI().isElectricTool(stack);
    }

    /**
     * Uses the API to get the battery capacity (EU).
     */
    protected long apiGetBatteryCapacity(ItemStack stack) {
        return getItemAPI().getBatteryCapacity(stack);
    }

    /**
     * Uses the API to get the current battery energy (EU).
     */
    protected long apiGetBatteryStored(ItemStack stack) {
        return getItemAPI().getBatteryStored(stack);
    }

    /**
     * Uses the API to get the battery charge rate (EU/t).
     */
    protected long apiGetChargeRate(ItemStack stack) {
        return getItemAPI().getChargeRate(stack);
    }

    /**
     * Uses the API to charge a battery.
     */
    protected long apiChargeBattery(ItemStack stack, long amount, boolean simulate) {
        return getItemAPI().chargeBattery(stack, amount, simulate);
    }

    /**
     * Uses the API to discharge a battery.
     */
    protected long apiDischargeBattery(ItemStack stack, long amount, boolean simulate) {
        return getItemAPI().dischargeBattery(stack, amount, simulate);
    }

    /**
     * Uses the API to charge electric armor.
     */
    protected long apiChargeElectricArmor(ItemStack stack, long amount, boolean simulate) {
        return getItemAPI().chargeElectricArmor(stack, amount, simulate);
    }

    /**
     * Uses the API to check if the battery is full.
     */
    protected boolean apiIsBatteryFull(ItemStack stack) {
        return getItemAPI().isBatteryFull(stack);
    }

    /**
     * Uses the API to check if the electric armor is full.
     */
    protected boolean apiIsArmorFull(ItemStack stack) {
        return getItemAPI().getElectricArmorStored(stack) >= getItemAPI().getElectricArmorMaxEnergy(stack);
    }

    /**
     * Uses the API to get the maximum energy of the electric armor (EU).
     */
    protected long apiGetArmorMaxEnergy(ItemStack stack) {
        return getItemAPI().getElectricArmorMaxEnergy(stack);
    }

    /**
     * Uses the API to get the current energy of the electric armor (EU).
     */
    protected long apiGetArmorStored(ItemStack stack) {
        return getItemAPI().getElectricArmorStored(stack);
    }

    // Slot layout: charge slot + discharge slot + 4 extra slots.
    protected static final SlotLayout LAYOUT = SlotLayout.builder()
        .battery()
        .battery()
        .extra(4)
        .build();

    // Item handler.
    protected MachineItemHandler itemHandler;

    // Slot indexes (in builder order: BATTERY=0, BATTERY=1, EXTRA=2-5).
    protected static final int CHARGE_SLOT = 0;
    protected static final int BATTERY_SLOT = 1;
    
    // Redstone mode (0-7).
    protected byte redstoneMode = 0;
    public static final byte REDSTONE_MODES = 8;
    
    protected boolean hasRedstoneInput = false;

    private boolean lastRedstoneOutput = false;
    private final AABB chargepadDetectionBox;

    /**
     * Constructor.
     * @param pos block position
     * @param state block state
     * @param type block entity type
     * @param capacity energy capacity (EU)
     * @param maxReceive maximum input rate (EU/tick)
     * @param maxExtract maximum output rate (EU/tick)
     * @param cableTier cable tier
     */
    public AbstractEnergyStorageBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type,
                                     long capacity, long maxReceive, long maxExtract, CableTier cableTier) {
        super(pos, state, type, capacity, maxReceive, maxExtract, cableTier);
        this.itemHandler = createItemHandler();
        this.baseExtract = energyStorage.getMaxExtract();
        this.baseReceive = energyStorage.getMaxReceive();
        energyStorage.scexMetered();
        this.chargepadDetectionBox = createChargepadDetectionBox(pos);
    }

    /**
     * Simplified constructor (uses default values).
     */
    public AbstractEnergyStorageBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type, 100000, 1000, 1000, CableTier.MV); // Default: 100000 EU capacity, 1000 EU/t input and output, MV tier.
        this.itemHandler = createItemHandler();
        this.baseExtract = energyStorage.getMaxExtract();
        this.baseReceive = energyStorage.getMaxReceive();
        energyStorage.scexMetered();
        this.chargepadDetectionBox = createChargepadDetectionBox(pos);
    }

    private static AABB createChargepadDetectionBox(BlockPos pos) {
        return new AABB(pos.getX(), pos.getY(), pos.getZ(),
            pos.getX() + 1, pos.getY() + 2.5, pos.getZ() + 1);
    }

    /** 0.1.11.455: what goes in and out, and how long until it is full or empty. */
    @Override
    public @Nullable RunReport runReport() {
        return level == null ? null : energyStorage.scexFlow().store(level.getGameTime(), energyStorage.getMaxExtract(), energyStorage.getAmount(), energyStorage.getCapacity());
    }

    /** Reused spatial query bounds for chargepad ticks. */
    public final AABB getChargepadDetectionBox() {
        return chargepadDetectionBox;
    }

    protected MachineItemHandler createItemHandler() {
        return new MachineItemHandler(LAYOUT) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                if (slot == CHARGE_SLOT && FeMachineBridge.chargeable(stack)) return true;
                return super.isItemValid(slot, stack);
            }
            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
            }
        };
    }
    
    @Override
    public Component getDisplayName() {
        // the block's own name: CESU, chargers and the LESU family had no override and showed the
        // generic "Energy Container" key, which zh_cn translates with the BatBox name.
        return getBlockState().getBlock().getName();
    }
    
    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        // Create the BatBox GUI menu. Pass this so that the menu can read the energy data.
        return MachinePresentation.storageMenu(containerId, playerInventory, this);
    }
    
    /**
     * Update logic for each tick (server side only).
     * The IC2 energy grid system handles the energy output automatically through the IEnergySource interface.
     * A manual distributeEnergy() call is not necessary.
     * This method also uses scexFeBridge to push energy to adjacent FE energy storages (for example MI machines).
     */
    public static void tick(Level level, BlockPos pos, BlockState state, AbstractEnergyStorageBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        // 0.1.11.268: boxes of one tier side by side are one bank
        if (blockEntity.bankKind() != null) {
            if (blockEntity.bank == null || !blockEntity.bank.valid()) StorageBank.build(blockEntity);
            blockEntity.bank.balance(level.getGameTime());
            blockEntity.updateBankRates();
        }

        AbstractEnergyBlockEntity.tick(level, pos, state, blockEntity);

        // every tick: the redstone output must follow the stored energy without a delay
        blockEntity.updateRedstoneInput(level, pos);
        blockEntity.updateEnergyOutput();
        blockEntity.checkRedstoneOutputChange();

        blockEntity.processBattery();

        blockEntity.chargeItems();

        // Only legacy boxes push here. Controlled boxes are routed by IndependentSiEnergy;
        // FeMachineBridge enforces that ownership and shares the item/FE output ledger.
        blockEntity.scexFeBridge().push();
    }
    
    /**
     * Checks if the redstone output state changed. If it changed, this method notifies the neighbors.
     */
    protected void checkRedstoneOutputChange() {
        boolean currentOutput = shouldEmitRedstone();
        if (currentOutput != this.lastRedstoneOutput) {
            this.lastRedstoneOutput = currentOutput;
            notifyNeighborsRedstoneChange();
        }
    }
    
    /**
     * Reads the redstone input signal (only used by redstone modes 5, 6 and 7).
     */
    protected void updateRedstoneInput(Level level, BlockPos pos) {
        if (this.redstoneMode < 5 || this.redstoneMode > 7) {
            this.hasRedstoneInput = false;
            return;
        }
        this.hasRedstoneInput = level.hasNeighborSignal(pos);
    }
    
    /**
     * Controls the energy output from the redstone mode.
     */
    protected void updateEnergyOutput() {
        // Redstone mode 5: stop the output when a redstone signal is received.
        // Redstone mode 6: stop the output when a redstone signal is received, but continue the output when the energy is full.
        // Redstone mode 7: output energy only when a redstone signal is received.
        boolean shouldEmit = shouldEmitEnergy();
        this.energyStorage.setOutputEnabled(shouldEmit);
    }

    /** Only the four measured classic storage blocks opt into these thresholds. */
    protected boolean usesClassicRedstoneThresholds() {
        return false;
    }
    
    /**
     * Checks if the block must output energy (from the redstone mode).
     */
    public boolean shouldEmitEnergy() {
        switch (this.redstoneMode) {
            case 5: // Stop the output when a redstone signal is received.
                return !this.hasRedstoneInput;
            case 6: // With redstone input, release only the surplus near full charge.
                if (this.hasRedstoneInput) {
                    if (usesClassicRedstoneThresholds()) {
                        return bankAmount() > bankCapacity()
                                - 20L * this.baseExtract;
                    }
                    return bankAmount() >= bankCapacity();
                }
                return true;
            case 7: // Output energy only when a redstone signal is received.
                return this.hasRedstoneInput;
            default:
                return true;
        }
    }
    
    /**
     * Checks if the block must emit a redstone signal (from the redstone mode).
     */
    public boolean shouldEmitRedstone() {
        switch (this.redstoneMode) {
            case 1: // Classic-range storage blocks emit a signal when 20 packets or less of free space remain.
                if (usesClassicRedstoneThresholds()) {
                    return bankAmount() >= bankCapacity()
                            - 20L * this.baseExtract;
                }
                return bankAmount() >= bankCapacity();
            case 2: // Emit a signal when the energy is in the middle range.
                return bankAmount() > this.baseExtract && 
                       bankAmount() < bankCapacity() - this.baseExtract;
            case 3: // Emit a signal when the energy is not full.
                if (usesClassicRedstoneThresholds()) {
                    return bankAmount() < bankCapacity()
                            - this.baseExtract;
                }
                return bankAmount() < bankCapacity();
            case 4: // Classic-range storage blocks emit a signal when less than one packet remains.
                if (usesClassicRedstoneThresholds()) {
                    return bankAmount() < this.baseExtract;
                }
                return bankAmount() <= 0;
            default:
                return false;
        }
    }
    
    /**
     * Gets the current redstone signal strength (0-15).
     */
    public int getRedstoneSignalStrength() {
        return shouldEmitRedstone() ? 15 : 0;
    }
    
    /**
     * Gets the redstone mode.
     */
    public byte getRedstoneMode() {
        return this.redstoneMode;
    }
    
    /**
     * Returns true if there is a redstone input signal.
     */
    public boolean hasRedstoneInput() {
        return this.hasRedstoneInput;
    }
    
    /**
     * Sets the redstone mode. Values outside 0 to REDSTONE_MODES - 1 are ignored.
     */
    public void setRedstoneMode(byte mode) {
        if (mode >= 0 && mode < REDSTONE_MODES && mode != this.redstoneMode) {
            this.redstoneMode = mode;
            setChanged();
            // Tell the neighbor blocks that the redstone signal can change.
            notifyNeighborsRedstoneChange();
        }
    }
    
    /**
     * Changes to the next redstone mode.
     */
    public void cycleRedstoneMode() {
        byte oldMode = this.redstoneMode;
        this.redstoneMode = (byte) ((this.redstoneMode + 1) % REDSTONE_MODES);
        setChanged();
        // Tell the neighbor blocks that the redstone signal can change.
        if (this.redstoneMode != oldMode) {
            notifyNeighborsRedstoneChange();
        }
    }
    
    /**
     * Tells the neighbor blocks that the redstone signal changed (server side only).
     */
    protected void notifyNeighborsRedstoneChange() {
        if (this.level != null && !this.level.isClientSide()) {
            this.level.updateNeighborsAt(this.worldPosition, this.getBlockState().getBlock());
            // Also update this block state.
            this.level.blockUpdated(this.worldPosition, this.getBlockState().getBlock());
        }
    }
    
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.storage", getEffectiveCapacity(), SpecSheet.Unit.EU);
        out.main("spec.mio_icif.output", level == null ? getPacketSize() * Math.max(1, ownPackets()) : getDischargeRate(), SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.redstone("choice");
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.choice("setting.mio_icif.redstone_mode", redstoneMode, 0, REDSTONE_MODES, i -> setRedstoneMode((byte) i),
            i -> Component.translatable(redstoneModeName(i)));
    }

    /**
     * Gets the redstone mode name (translation key for the GUI).
     */
    public String getRedstoneModeName() { return redstoneModeName(this.redstoneMode); }

    /** The translation key of the name of a redstone mode. */
    public static String redstoneModeName(int mode) {
        return switch (mode) {
            case 0 -> "mode.redstone.none";
            case 1 -> "mode.redstone.full";
            case 2 -> "mode.redstone.partial";
            case 3 -> "mode.redstone.not_full";
            case 4 -> "mode.redstone.empty";
            case 5 -> "mode.redstone.inverted";
            case 6 -> "mode.redstone.conditional";
            case 7 -> "mode.redstone.redstone_on";
            default -> "mode.redstone.unknown";
        };
    }

    // ==================== IC2 energy grid overrides ====================
    // A storage block is both a sink (it receives energy from the sides that are not the front) and a source (it outputs energy from the front).
    // 0.1.11.272: the old grid's endpoint methods (emitsEnergyTo, acceptsEnergyFrom, getOfferedEnergy, drawEnergy) are
    // gone: the independent network reads the faces from canProvidePowerFromSide / canConsumePowerFromSide.

    /**
     * Storage variants opt in after their packet threshold has been measured. 0.1.11.272: only the old grid read this (a
     * box offered nothing below a full packet).
     * @deprecated since 0.1.11.273: nothing reads it; the independent network sets the packet rules. Kept so that addons that
     *             override it still compile.
     */
    @Deprecated(since = "0.1.11.273", forRemoval = true)
    protected boolean requiresFullOutputPacket() {
        return false;
    }

    @Override
    public int getSourceTier() {
        ICableTier tier = getEffectiveCableTier();
        if (tier instanceof CableTier cableTier) {
            return EnergyNetGlobal.cableTierToSourceTier(cableTier);
        }
        return 0;
    }
    
    /**
     * Front face is output; other sides are input.
     */
    protected Direction getOutputSide() {
        BlockState state = getBlockState();
        if (state.hasProperty(BlockStateProperties.FACING)) {
            return state.getValue(BlockStateProperties.FACING);
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        }
        return Direction.NORTH;
    }

    public boolean canProvidePowerFromSide(Direction side) {
        // 0.1.11.268: an output face against a box of its own bank is inside the bank
        return side == getOutputSide() && !bankMemberAt(side);
    }

    public boolean canConsumePowerFromSide(Direction side) {
        return side != getOutputSide();
    }

    public long getPowerOutput() {
        return Math.min(energyStorage.getAmount(), energyStorage.getMaxExtract());
    }

    public long extractPowerForConsumer(long amount, boolean simulate) {
        // Check if the energy output is allowed (redstone mode control).
        if (!energyStorage.isOutputEnabled()) return 0L;
        if (amount <= 0L) {
            return 0L;
        }
        long toExtract = Math.min(amount, energyStorage.getMaxExtract());
        return energyStorage.extract(toExtract, simulate);
    }

    /**
     * New IC2 grid system pushes energy via IEnergySink.injectEnergy().
     * This old method is no longer called; kept as no-op for compatibility.
     */
    protected void requestEnergyFromGrid() {
        // Energy is now distributed automatically by EnergyCalculator
    }

    /**
     * Drain charge-slot items into the internal buffer.
     * 
     * <p>Battery discharge goes through IItemAPI. Add-ons can register custom battery types.
     */
    protected void processBattery() {
        if (!itemHandler.getStackInSlot(BATTERY_SLOT).isEmpty()) scexFeBridge().discharge(itemHandler, BATTERY_SLOT);
    }

    /**
     * Charges the item in the charge slot.
     * Batteries and electric armor are supported.
     * 
     * <p>Charge operations go through IItemAPI. Add-ons can register custom battery and armor types.
     */
    protected void chargeItems() {
        scexFeBridge().charge(itemHandler, CHARGE_SLOT);
    }

    // Container interface implementation
    /** The container is these slots; see {@link ItemHandlerContainer}. */
    @Override
    public IItemHandlerModifiable containerItems() { return itemHandler; }

    /**
     * Gives the energy storage capability.
     * Storage block: the front outputs, the other sides input.
     */
    @Override
    @Deprecated(since = "0.1.7.14", forRemoval = false)
    @org.jetbrains.annotations.ApiStatus.Internal
    public CustomEUEnergyStorage getEnergyStorageCapability(@Nullable Direction side) {
        return super.getEnergyStorageCapability(side);
    }
    
    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.items("Items", itemHandler, syncInventoryToClient() ? StateIO.SYNC : 0);
        redstoneMode = s.io("RedstoneMode", redstoneMode, StateIO.SYNC);
    }

    /**
     * 0.1.10.17 (E-2): whether {@link #getUpdateTag} includes the inventory. Default false: no SI client
     * code reads these items outside the menu, and the menu gets them from the vanilla slot sync. Return
     * true when a client renderer (or other client code) reads the items of this block entity. The
     * loader applies an inventory only when the tag has one, so a tag without it never clears the
     * client's items.
     */
    protected boolean syncInventoryToClient() {
        return false;
    }

    // ==================== IEnergyContainerBlock interface implementation ====================

    @Override
    public IItemHandler getItemHandler() {
        return itemHandler;
    }

    @Override
    public int getBatterySlotCount() {
        return LAYOUT.getCount(SlotType.BATTERY);
    }

    // ==================== 0.1.11.268: the bank ====================

    /** The bank this box is in (server; rebuilt when it is invalid). */
    StorageBank bank;
    /** What it held after the bank's last balance (EU). */
    EnergyAmount bankAfter = EnergyAmount.ZERO;
    /** 0.1.11.295: its place in {@link #bank} (the bank checks it before use). */
    int bankIndex = -1;
    /** Its own packet size and intake a tick, before a bank multiplies them. */
    private long baseExtract, baseReceive;

    /** Whether boxes of this kind join banks. The battery boxes opt in; their charge-pad versions join the same tier. */
    protected boolean joinsBank() { return false; }

    /**
     * The kind a box banks with, or {@code null} for none: boxes of the same kind beside each other are one bank. By default
     * the highest class of its line that opts in itself (declares {@link #joinsBank()}), so a subclass joins its parent's boxes.
     *
     * <p>0.1.11.414: one class can serve several tiers: it overrides this with the tier, which must be the same object for
     * every box of the tier.
     *
     * <p>ZH: 储能方块并组用的种类；同一种类且相邻的方块组成一个储能组，{@code null} 表示不并组。默认取声明了
     * {@link #joinsBank()} 的最上层类。一个类包含多个等级时，重写本方法并返回等级对象（同一等级必须返回同一个对象）。
     *
     * <p>JA: バンクを組むときの種類。同じ種類で隣り合うブロックが一つのバンクになり、{@code null} は組まない。既定値は
     * {@link #joinsBank()} を宣言した最上位のクラス。一つのクラスで複数の等級を扱う場合は、等級のオブジェクトを返すように
     * オーバーライドする（同じ等級は必ず同じオブジェクト）。
     */
    protected @org.jetbrains.annotations.Nullable Object bankKind() {
        return joinsBank() ? BANK_KIND.get(getClass()) : null;
    }

    private static final ClassValue<Class<?>> BANK_KIND = new ClassValue<>() {
        @Override protected Class<?> computeValue(Class<?> type) {
            Class<?> kind = type;
            for (Class<?> c = type; c != null && c != AbstractEnergyStorageBlockEntity.class; c = c.getSuperclass())
                if (declaresJoinsBank(c)) kind = c;
            return kind;
        }
    };

    private static boolean declaresJoinsBank(Class<?> c) {
        try {
            c.getDeclaredMethod("joinsBank");
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    CustomEUEnergyStorage bankStorage() { return energyStorage; }
    long ownCapacity() { return energyStorage.getCapacity(); }

    private boolean pooled() { StorageBank b = bank; return b != null && b.valid() && b.size() > 1; }

    /** Whether the block on that face is a box of the same tier (so the face is inside the bank). */
    private boolean bankMemberAt(Direction side) {
        if (level == null || bankKind() == null) return false;
        BlockPos next = worldPosition.relative(side);
        return level.isLoaded(next) && level.getBlockEntity(next) instanceof AbstractEnergyStorageBlockEntity other
            && !other.isRemoved() && StorageBank.joins(this, other);
    }

    /**
     * <p><b>EN:</b> 0.1.11.476: how many packets this block alone can send (and take) in one tick. The default is 1, as in IC2.
     * A store for high power returns more. In a bank the packets of all members count together.
     * <p><b>ZH:</b> 0.1.11.476：这一个方块每 tick 能送出（和收进）几个包。默认 1 个，与 IC2 相同。大功率储能返回更大的数。
     * 并联时，全组的包数加在一起。
     * <p><b>JA:</b> 0.1.11.476：このブロック単体が 1 tick に送る（受け取る）パケットの数。既定は IC2 と同じ 1。
     * 大出力の蓄電はもっと大きい数を返す。バンクでは全員の分を合計する。
     */
    protected int ownPackets() { return 1; }

    /**
     * <p><b>EN:</b> 0.1.11.476: true for a store that is made for short, high power (a flywheel, a superconducting coil). The
     * network then uses it after every other source, and fills it up before other stores. The default is false.
     * <p><b>ZH:</b> 0.1.11.476：专门应付短时大功率的储能（飞轮、超导线圈）返回 true。电网会最后才用它，并优先把它充满。默认 false。
     * <p><b>JA:</b> 0.1.11.476：短時間の大出力のための蓄電（フライホイール、超伝導コイル）なら true。電力網はこれを最後に使い、
     * ほかの蓄電より先に満たす。既定は false。
     */
    public boolean peakStore() { return false; }

    /** The packets a tick of this block now: its own, and in a bank its part of everybody's (0.1.11.476). */
    private int packetsNow(boolean out) {
        int own = Math.max(1, ownPackets());
        if (!pooled()) return own;
        return (int) Math.min(EnergyPacketPolicy.MAX_PACKETS_PER_ROUND, (long) own * bank.packetsFor(this, out, EnergyPacketPolicy.MAX_PACKETS_PER_ROUND));
    }

    /** 0.1.11.476: the most packets that the whole bank (alone: this block) sends in one tick, for the screen. */
    public long bankPackets() { return (long) Math.max(1, ownPackets()) * getBankSize(); }

    /** In a bank on the independent network a box sends and takes one packet a tick for every box. */
    private void updateBankRates() {
        // 0.1.11.275: the bank's packets are shared by the boxes that use them (see StorageBank#packetsFor)
        long extract = baseExtract * packetsNow(true);
        long receive = baseReceive * packetsNow(false);
        if (energyStorage.getMaxExtract() != extract) energyStorage.setMaxExtract(extract);
        if (energyStorage.getMaxReceive() != receive) energyStorage.setMaxReceive(receive);
    }

    @Override
    public int getPacketCount() { return packetsNow(true); }

    /** The bank's stored EU and capacity (its own alone), for the redstone modes and the screen. */
    public long bankAmount() { return pooled() ? bank.stored() : energyStorage.getAmount(); }
    public long bankCapacity() { return pooled() ? bank.capacity() : energyStorage.getCapacity(); }
    /** How many boxes are in its bank (1 alone). */
    public int getBankSize() { StorageBank b = bank; return b != null && b.valid() ? b.size() : 1; }
    public @org.jetbrains.annotations.Nullable StorageBank getBank() { return bank; }
    /** Its own packet size (the tier's), whatever the bank does to its rates. */
    public long getPacketSize() { return baseExtract; }

    /** 0.1.11.268: EU that came into and left the bank between its last two balances (its own alone). */
    public long getBankIn() { StorageBank b = bank; return b != null ? b.inLast() : 0; }
    public long getBankOut() { StorageBank b = bank; return b != null ? b.outLast() : 0; }

    /**
     * 0.1.11.268: the tier number the storage screen shows, -1 for a kind without one (0.1.11.414: the boxes give it themselves).
     *
     * <p>ZH: 储能界面显示的等级编号；没有编号的种类返回 -1。
     *
     * <p>JA: 蓄電画面に表示する等級番号。番号のない種類は -1。
     */
    public int bankTierCode() { return -1; }

    /** 0.1.11.268: the bank map: {@link #MAP_W} by {@link #MAP_H} columns seen from above, north up. */
    public static final int MAP_W = 16, MAP_H = 5, MAP_INTS = MAP_W * MAP_H / 4;
    private long mapAt = Long.MIN_VALUE;
    private final int[] mapInts = new int[1 + MAP_INTS];

    /**
     * The bank from above for the screen, worked out at most once a tick: int 0 is this box's column (x + MAP_W z), then a
     * byte a column, four an int: the low four bits how full the boxes in it are (1 to 15, 0 none), the high four how many
     * are stacked there. The whole bank when it fits, else the columns round this box.
     */
    public int[] bankMap() {
        long now = level == null ? 0 : level.getGameTime();
        if (now == mapAt) return mapInts;
        mapAt = now;
        Arrays.fill(mapInts, 0);
        StorageBank b = bank;
        List<AbstractEnergyStorageBlockEntity> all = b != null && b.valid() ? b.members() : List.of(this);
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (var m : all) {
            minX = Math.min(minX, m.worldPosition.getX()); maxX = Math.max(maxX, m.worldPosition.getX());
            minZ = Math.min(minZ, m.worldPosition.getZ()); maxZ = Math.max(maxZ, m.worldPosition.getZ());
        }
        int ox = maxX - minX < MAP_W ? minX : worldPosition.getX() - MAP_W / 2 + 1;
        int oz = maxZ - minZ < MAP_H ? minZ : worldPosition.getZ() - MAP_H / 2;
        mapInts[0] = (worldPosition.getX() - ox) + MAP_W * (worldPosition.getZ() - oz);
        long[] held = new long[MAP_W * MAP_H], room = new long[MAP_W * MAP_H];
        int[] count = new int[MAP_W * MAP_H];
        for (var m : all) {
            int cx = m.worldPosition.getX() - ox, cz = m.worldPosition.getZ() - oz;
            if (cx < 0 || cz < 0 || cx >= MAP_W || cz >= MAP_H) continue;
            int i = cx + MAP_W * cz;
            held[i] += m.energyStorage.getAmount();
            room[i] += Math.max(1, m.energyStorage.getCapacity());
            count[i]++;
        }
        for (int i = 0; i < held.length; i++) {
            if (count[i] == 0) continue;
            int fill = (int) Math.max(1, Math.min(15, 1 + Math.round(14.0 * held[i] / room[i])));
            mapInts[1 + i / 4] |= (fill | Math.min(15, count[i]) << 4) << (8 * (i % 4));
        }
        return mapInts;
    }

    /** 0.1.11.268: whether this box's own output is on (a redstone mode can shut it). */
    public boolean outputOn() { return energyStorage.isOutputEnabled(); }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide && bankKind() != null) {
            if (bank != null) bank.invalidate();
            bank = null;
            for (Direction side : Direction.values()) {
                BlockPos next = worldPosition.relative(side);
                if (level.isLoaded(next) && level.getBlockEntity(next) instanceof AbstractEnergyStorageBlockEntity other && other.bank != null)
                    other.bank.invalidate();
            }
        }
    }

    @Override
    public void setRemoved() {
        if (bank != null) bank.invalidate();
        super.setRemoved();
    }

    @Override
    public long getChargeRate() {
        return energyStorage.getMaxReceive();
    }

    @Override
    public long getDischargeRate() {
        return energyStorage.getMaxExtract();
    }

    @Override
    public long getTotalCharged() {
        return 0; // Energy containers do not track the total charged energy.
    }

    @Override
    public long getTotalDischarged() {
        return 0; // Energy containers do not track the total discharged energy.
    }

    @Override
    public long getRunningTime() {
        return 0; // Energy containers do not track the running time.
    }

    @Override
    public String getRunningState() {
        long energy = energyStorage.getAmount();
        long capacity = energyStorage.getCapacity();
        if (energy > 0 && energy < capacity) {
            return "Working";              // plain English API text (0.1.7.36)
        } else if (energy >= capacity) {
            return "Full";
        } else {
            return "Idle";
        }
    }

    /** 0.1.11.448: one packet in and one out a tick is full load. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        // The grid knows what passes through; the bank only what stays, and what a held tool or another mod takes.
        StorageBank together = bank;
        var passed = EnergyNetGlobal.getNodeStats(level, worldPosition);
        double eu = passed == null ? 0 : passed.energyIn() + passed.energyOut();
        if (together != null) eu = Math.max(eu, (together.inLast() + together.outLast()) / (double) Math.max(1, together.size()));
        // Boxes of one bank fill as one, and show it.
        long held = together != null ? together.stored() : apiGetStoredEnergy(), room = together != null ? together.capacity() : apiGetMaxEnergy();
        out.running(eu > 0).level(room > 0 ? held / (double) room : 0);
        if (getPacketSize() > 0) out.load(eu / (2.0 * getPacketSize() * Math.max(1, ownPackets())));
    }
}
