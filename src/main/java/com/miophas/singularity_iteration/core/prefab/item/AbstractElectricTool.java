package com.miophas.singularity_iteration.core.prefab.item;

import com.miophas.singularity_iteration.core.platform.neoforge.LegacyNbt;

import com.miophas.singularity_iteration.core.api.item.IElectricToolItem;
import com.miophas.singularity_iteration.core.runtime.energy.EnergyPackCharging;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * Base class for electric tools. It gives complete default energy storage and energy use.
 *
 * <p>An addon developer extends this class and sets the constructor parameters.
 * This makes a fully working electric tool. No access to siteration internal classes is necessary.
 *
 * <h3>Energy storage</h3>
 * <p>The tool uses the shared DataComponent energy storage of {@link AbstractBattery} ({@code siteration:battery_energy}).
 * It does not use the durability system.
 *
 * <h3>Example</h3>
 * <pre>{@code
 * public class MyElectricDrill extends AbstractElectricTool {
 *     public MyElectricDrill() {
 *         super(new Properties(), 30000, 0, 128, 100, 3);
 *     }
 * }
 * }</pre>
 *
 * <h3>Features that you get automatically</h3>
 * <ul>
 *   <li>Energy storage (on the shared DataComponent)</li>
 *   <li>Energy bar rendering (green to red gradient)</li>
 *   <li>Energy tooltip, with the tier, the cost per use and the uses left (0.1.11.194)</li>
 *   <li>Energy pulled from a worn energy pack before a use (IC2 chargeFromArmor)</li>
 *   <li>Never stacks (0.1.11.194)</li>
 *   <li>Charger compatibility (through the IBatteryItem interface)</li>
 *   <li>No vanilla durability loss</li>
 *   <li>Energy use and energy checks</li>
 *   <li>Save and load of a hand-held inventory</li>
 * </ul>
 */
public class AbstractElectricTool extends AbstractBattery implements IElectricToolItem {

    private final long energyPerUse;
    private final int toolTier;

    /**
     * Makes an electric tool (not stackable).
     *
     * @param properties    the item properties
     * @param maxEnergy     the maximum energy capacity (EU)
     * @param initialEnergy the initial energy (EU)
     * @param chargeRate    the charge rate (EU/tick)
     * @param energyPerUse  the energy used for each use (EU)
     * @param toolTier      the tool tier
     */
    protected AbstractElectricTool(Properties properties, long maxEnergy, long initialEnergy,
                                   long chargeRate, long energyPerUse, int toolTier) {
        super(properties, maxEnergy, initialEnergy, chargeRate);
        this.energyPerUse = energyPerUse;
        this.toolTier = toolTier;
    }

    // ==================== Equivalent of IC2 chargeFromArmor ====================

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, Entity entity, net.minecraft.world.entity.EquipmentSlot slot) {
        super.inventoryTick(stack, level, entity, slot);
        EnergyPackCharging.trackHolder(stack, entity);
    }

    /**
     * In original IC2 1.12.2, tools call {@code chargeFromArmor()} first in {@code ElectricItemManager.use()}.
     * Before a tool reads or uses energy, it takes energy from the worn charging pack.
     * In this project, tools use different patterns ("read getEnergy to check, then consumeEnergy").
     * Thus, this method pulls energy at the read point. Every use path reads the energy first.
     *
     * <p>Side effect: each call can move energy from the worn armor into {@code stack}.
     */
    @Override
    public long getEnergy(ItemStack stack) {
        EnergyPackCharging.pullFromArmor(stack);
        return super.getEnergy(stack);
    }

    /**
     * 0.1.11.194 (T1, I-03): the usual charge rate of a tool of {@code tier} (EU/t): 100, 128, 512, 2,048, 8,192 for
     * tiers 1 to 5. Several tools used their capacity as the rate, so any source filled them in one tick.
     */
    public static long standardChargeRate(int tier) {
        return switch (Math.max(1, Math.min(5, tier))) {
            case 1 -> 100L;
            case 2 -> 128L;
            case 3 -> 512L;
            case 4 -> 2_048L;
            default -> 8_192L;
        };
    }

    // ==================== IElectricToolItem implementation ====================

    @Override
    public long getEnergyPerUse() {
        return energyPerUse;
    }

    @Override
    public int getToolTier() {
        return toolTier;
    }

    @Override
    public boolean hasEnoughEnergy(ItemStack stack) {
        // 0.1.10.5: the cost after Energy Saving, as the debit takes it
        return getEnergy(stack) >= com.miophas.singularity_iteration.core.api.item.EnergySaving.maxCost(stack, energyPerUse);
    }

    // ==================== Tooltip ====================

    /**
     * 0.1.11.194 (T1): every electric tool shows its tier and, when a use costs energy, the cost per use (after Energy
     * Saving) and the uses left, under the energy line. Before, only the futures terminal showed its cost.
     */
    @Override
    protected void appendEnergyTooltip(ItemStack stack, java.util.List<net.minecraft.network.chat.Component> tooltipComponents) {
        super.appendEnergyTooltip(stack, tooltipComponents);
        long cost = com.miophas.singularity_iteration.core.api.item.EnergySaving.apply(stack, getEnergyPerUse());
        net.minecraft.network.chat.Component line = cost > 0
            ? net.minecraft.network.chat.Component.translatable("tooltip.siteration.tool.stats", getToolTier(), formatEu(cost),
                formatEu(getEnergy(stack) / cost))
            : net.minecraft.network.chat.Component.translatable("tooltip.siteration.tool.tier", getToolTier());
        tooltipComponents.add(line.copy().withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }

    // ==================== Energy use ====================

    /**
     * Checks if the tool has enough energy for the given amount.
     * 0.1.10.5: Energy Saving of the stack applies, as it does to {@link #consumeEnergy}.
     *
     * @param stack  the item stack
     * @param amount the necessary energy (EU) before Energy Saving
     * @return true if the stored energy covers {@code amount} after Energy Saving; false if {@code amount} is negative
     */
    public boolean hasEnoughEnergy(ItemStack stack, long amount) {
        return amount >= 0 && getEnergy(stack) >= com.miophas.singularity_iteration.core.api.item.EnergySaving.maxCost(stack, amount);
    }

    /**
     * Uses the energy for one use ({@link #getEnergyPerUse()}).
     *
     * @param stack the item stack
     * @return true if the energy was used
     */
    public boolean consumeEnergy(ItemStack stack) {
        return consumeEnergy(stack, energyPerUse);
    }

    /**
     * Uses the given amount of energy.
     *
     * @param stack  the item stack
     * @param amount the amount to use (EU)
     * @return true if the energy was used
     */
    public boolean consumeEnergy(ItemStack stack, long amount) {
        return com.miophas.singularity_iteration.core.api.item.BatteryTransfer.consume(stack, this, amount);
    }

    /**
     * Gets the remaining energy as a fraction (0.0 to 1.0).
     */
    public float getDurabilityPercent(ItemStack stack) {
        long max = getMaxEnergy(stack);   // 0.1.11.194 (T1, I-11): the stack's own capacity
        return max <= 0 ? 0F : (float) getEnergy(stack) / max;   // no NaN for a zero capacity
    }

    /**
     * Gets the number of uses left. Returns 0 if the energy per use is 0 or less.
     */
    public long getRemainingUses(ItemStack stack) {
        return energyPerUse <= 0 ? 0 : getEnergy(stack) / energyPerUse;
    }

    /**
     * Checks if the tool can be used (it has energy).
     */
    public boolean canUse(ItemStack stack) {
        return !isEmpty(stack);
    }

    // ==================== Prevent vanilla durability loss ====================

    @Override
    public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, T entity, java.util.function.Consumer<Item> onBroken) {
        return 0;
    }

    // ==================== Hand-held inventory serialization ====================

    /**
     * Saves the hand-held inventory to the CUSTOM_DATA of the item.
     * Use it for electric tools with a built-in inventory, for example the drill.
     * Empty and null entries are not saved. Does nothing if {@code containerStack} is empty.
     *
     * @param containerStack the container item stack
     * @param inventory      the inventory array
     * @param registries     the registry access
     */
    public static void saveHandHeldInventory(ItemStack containerStack, ItemStack[] inventory, net.minecraft.core.HolderLookup.Provider registries) {
        if (containerStack.isEmpty()) return;

        CompoundTag rootTag;
        CustomData customData = containerStack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            rootTag = customData.copyTag();
        } else {
            rootTag = new CompoundTag();
        }

        ListTag contentList = new ListTag();
        for (int i = 0; i < inventory.length; i++) {
            if (inventory[i] != null && !inventory[i].isEmpty()) {
                CompoundTag slotNbt = new CompoundTag();
                slotNbt.putInt("Slot", i);
                Tag itemTag = LegacyNbt.saveItemStack(registries, inventory[i]);
                if (itemTag instanceof CompoundTag compound) {
                    slotNbt.put("Item", compound);
                }
                contentList.add(slotNbt);
            }
        }
        rootTag.put("HandHeldItems", contentList);

        containerStack.set(DataComponents.CUSTOM_DATA, CustomData.of(rootTag));
    }

    /**
     * Loads the hand-held inventory from the CUSTOM_DATA of the item.
     * First fills the array with ItemStack.EMPTY. Slots out of range are ignored.
     *
     * @param containerStack the container item stack
     * @param inventory      the inventory array (output parameter)
     * @param registries     the registry access
     */
    public static void loadHandHeldInventory(ItemStack containerStack, ItemStack[] inventory, net.minecraft.core.HolderLookup.Provider registries) {
        java.util.Arrays.fill(inventory, ItemStack.EMPTY);
        if (containerStack.isEmpty()) return;

        CustomData customData = containerStack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return;

        CompoundTag rootTag = customData.copyTag();
        if (!LegacyNbt.hasList(rootTag, "HandHeldItems")) return;

        ListTag contentList = LegacyNbt.compounds(rootTag, "HandHeldItems");
        for (int i = 0; i < contentList.size(); i++) {
            CompoundTag slotNbt = contentList.getCompoundOrEmpty(i);
            if (!LegacyNbt.hasByte(slotNbt, "Slot") && !LegacyNbt.hasInt(slotNbt, "Slot")) continue;
            int slot = LegacyNbt.hasByte(slotNbt, "Slot") ? Byte.toUnsignedInt(slotNbt.getByteOr("Slot", (byte) 0)) : slotNbt.getIntOr("Slot", 0);
            if (slot >= 0 && slot < inventory.length) {
                inventory[slot] = LegacyNbt.parseOptionalItemStack(registries, slotNbt.getCompoundOrEmpty("Item"));
            }
        }
    }
}