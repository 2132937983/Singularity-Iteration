// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.item;

import com.miophas.singularity_iteration.core.api.item.IBatteryItem;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.item.IElectricArmorItem;
import com.miophas.singularity_iteration.core.api.item.IElectricToolItem;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.world.item.ItemStack;
import com.miophas.singularity_iteration.core.api.energy.storage.ILongEnergyStorage;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * <p><b>EN:</b> Energy accounting for SI electric items. The caller sets the rates. Each result is the real change of the item.
 * <p><b>ZH:</b> SI 电力物品的能量记账。速率由调用方决定。每个结果都是物品的实际变化量。
 * <p><b>JA:</b> SI 電気アイテムのエネルギー勘定。レートは呼び出し側が決める。各結果はアイテムの実際の変化量である。
 */
public final class BatteryTransfer {
    private BatteryTransfer() { }

    public static boolean isEquipment(ItemStack stack) {
        return !stack.isEmpty() && stack.getCount() == 1
            && (stack.getItem() instanceof IElectricToolItem || stack.getItem() instanceof IElectricArmorItem);
    }

    /** External supply is distinct from a tool spending its own charge. Addon declarations take precedence. */
    public static boolean canProvideExternally(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getCount() != 1) return false;
        try {
            var electric = stack.getCapability(IMioIcifCapabilities.ELECTRIC_ITEM);
            return electric != null ? electric.canProvideEnergy(stack) : !isEquipment(stack);
        } catch (RuntimeException | LinkageError unavailable) {
            return false;
        }
    }

    /** Stage both owned items before a manual equipment charge; a refusing or throwing provider cannot mint energy. */
    public static long move(ItemStack source, IBatteryItem from, ItemStack target, IBatteryItem to, long amount) {
        if (source == target || source.isEmpty() || target.isEmpty() || source.getCount() != 1 || target.getCount() != 1 || amount <= 0) return 0;
        long available = from.getEnergy(source), stored = to.getEnergy(target), capacity = to.getMaxEnergy(target);
        if (available <= 0 || available > from.getMaxEnergy(source) || stored < 0 || stored > capacity) return 0;
        long offered = Math.min(amount, Math.min(available, capacity - stored));
        if (offered <= 0) return 0;
        var oldSource = source.copy();
        var oldTarget = target.copy();
        var nextSource = oldSource.copy();
        var nextTarget = oldTarget.copy();
        long accepted = transfer(nextTarget, to, offered, true, false);
        if (accepted <= 0 || from.extractEnergy(nextSource, accepted) != accepted
                || from.getEnergy(nextSource) != available - accepted || to.getEnergy(nextTarget) != stored + accepted
                || nextSource.getItem() != oldSource.getItem() || nextTarget.getItem() != oldTarget.getItem()
                || nextSource.getCount() != 1 || nextTarget.getCount() != 1
                || !ItemStack.matches(oldSource, source) || !ItemStack.matches(oldTarget, target)) return 0;
        commit(source, oldSource, nextSource);
        if (!ItemStack.matches(oldTarget, target)) throw new IllegalStateException("Electric charging destination changed during debit commit");
        commit(target, oldTarget, nextTarget);
        if (from.getEnergy(source) != available - accepted || to.getEnergy(target) != stored + accepted)
            throw new IllegalStateException("Electric charging item changed a committed balance");
        return accepted;
    }

    private static void commit(ItemStack stack, ItemStack before, ItemStack after) {
        var patch = DataComponentPatch.builder();
        for (var component : before.getComponents()) if (!after.has(component.type())) patch.remove(component.type());
        for (var component : after.getComponents()) patch.set(component);
        stack.applyComponents(patch.build());
    }

    /** Paid actions either get their full debit or leave the original item untouched. */
    public static boolean consume(ItemStack stack, IBatteryItem battery, long amount) {
        if (stack.isEmpty() || stack.getCount() != 1 || amount < 0) return false;
        amount = EnergySaving.apply(stack, amount);
        if (amount == 0) return true;
        long before = battery.getEnergy(stack), capacity = battery.getMaxEnergy(stack);
        if (before < amount || before > capacity) return false;
        var snapshot = stack.copy();
        var staged = snapshot.copy();
        long removed = battery.extractEnergy(staged, amount);
        if (removed != amount || battery.getEnergy(staged) != before - amount
                || staged.getItem() != snapshot.getItem() || staged.getCount() != 1
                || battery.getMaxEnergy(staged) != capacity || !ItemStack.matches(snapshot, stack)) return false;
        commit(stack, snapshot, staged);
        if (battery.getEnergy(stack) != before - amount) throw new IllegalStateException("Electric item changed a committed action debit");
        return true;
    }

    public static long transfer(ItemStack stack, IBatteryItem battery, long amount, boolean charging, boolean simulate) {
        if (stack.isEmpty() || stack.getCount() != 1 || amount <= 0) return 0;
        long capacity = battery.getMaxEnergy(stack), before = battery.getEnergy(stack);
        if (capacity <= 0 || before < 0 || before > capacity) return 0;
        long offered = Math.min(amount, charging ? capacity - before : before);
        if (offered <= 0 || simulate) return offered;
        long reported = charging ? battery.addEnergy(stack, offered) : battery.extractEnergy(stack, offered);
        long after = battery.getEnergy(stack);
        if (after < 0 || after > capacity) throw new IllegalStateException("Electric item returned an out-of-range balance");
        long changed = charging ? after - before : before - after;
        if (changed < 0 || changed > offered || reported != changed)
            throw new IllegalStateException("Electric item transfer disagrees with its stored energy change");
        return changed;
    }

    /**
     * <p><b>EN:</b> 0.1.11.359: true when {@code stack} is one item of another mod that takes FE (an item energy capability that can receive).
     * The API JAR needs it without the runtime classes.
     * <p><b>ZH:</b> 0.1.11.359：{@code stack} 是单个、能接收 FE 的其他模组物品（物品能量能力可接收）时返回 true。API JAR 不依赖运行时类也要用到它。
     * <p><b>JA:</b> 0.1.11.359：{@code stack} が FE を受け取れる他 Mod のアイテム 1 個（受け取り可能なアイテムエネルギー能力）なら true。API JAR はランタイムクラスなしでこれを使う。
     *
     * @param stack the stack to test
     * @return true when the stack can take FE
     */
    public static boolean canChargeForeign(ItemStack stack) {
        if (stack.isEmpty() || stack.getCount() != 1 || stack.getItem() instanceof IBatteryItem) return false;
        IEnergyStorage cap = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        return cap != null && cap.canReceive();
    }

    /**
     * <p><b>EN:</b> 0.1.11.359: puts up to {@code maxEu} into an FE item of another mod, in whole EU (4 FE each).
     * Returns the EU it took. A partial EU counts as a whole EU.
     * <p><b>ZH:</b> 0.1.11.359：向其他模组的 FE 物品充入最多 {@code maxEu}，按整 EU 计（每 EU 4 FE）。返回它收下的 EU。不足一 EU 的部分按一整 EU 计。
     * <p><b>JA:</b> 0.1.11.359：他 Mod の FE アイテムに最大 {@code maxEu} を整数 EU 単位（1 EU = 4 FE）で充電する。受け取った EU を返す。1 EU に満たない分は 1 EU として数える。
     *
     * @param stack the FE item, one item
     * @param maxEu the most EU to give
     * @return the EU the item took
     */
    public static long chargeForeign(ItemStack stack, long maxEu) {
        if (stack.isEmpty() || stack.getCount() != 1 || maxEu <= 0) return 0;
        IEnergyStorage cap = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        if (cap == null || !cap.canReceive()) return 0;
        int perEu = ILongEnergyStorage.FE_PER_EU;
        int fe = (int) Math.min(Integer.MAX_VALUE / perEu, maxEu) * perEu;
        long eu = cap.receiveEnergy(fe, true) / perEu;   // whole EU only
        if (eu <= 0) return 0;
        int accepted = cap.receiveEnergy((int) eu * perEu, false);
        return (Math.max(0, accepted) + perEu - 1) / perEu;
    }
}
