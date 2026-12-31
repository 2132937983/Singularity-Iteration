package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.settings.ListSettings;
import net.minecraft.network.chat.Component;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.runtime.processing.ItemMoves;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.item.EnergyStackDiff;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_bat;
import com.miophas.singularity_iteration.core.api.upgrade.IUpgradeAPI;
import com.miophas.singularity_iteration.core.platform.neoforge.CoreDataComponents;
import com.miophas.singularity_iteration.core.runtime.energy.FeMachineBridge;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Items;

@SuppressWarnings("null")
public class mio_icif_sorter_elc extends AbstractProcessingMachineBlockEntity {

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .battery()
        .upgrade(3)
        .input(11)
        .build();

    public static final int BATTERY_SLOT = 0;
    public static final int UPGRADE_SLOT_START = 1;
    public static final int UPGRADE_SLOT_COUNT = 3;
    public static final int BUFFER_SLOT_START = 4;
    public static final int BUFFER_SLOT_COUNT = 11;
    public static final int FILTER_SLOT_START = 15;
    public static final int FILTER_SLOT_COUNT = 42;

    public static final int FILTER_SLOTS_PER_DIRECTION = 7;
    public static final Direction[] FILTER_DIRECTIONS = {
        Direction.DOWN, Direction.UP, Direction.NORTH,
        Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    public static final long DEFAULT_CAPACITY = 15000L;
    public static final long DEFAULT_MAX_RECEIVE = 128L;
    public static final long DEFAULT_MAX_EXTRACT = 0L;
    public static final int DEFAULT_COOK_TIME = 20;
    public static final long DEFAULT_ENERGY_PER_TICK = 0L;
    public static final long ENERGY_PER_ITEM = 8L;   // 20 before 0.1.11.455

    private final ItemStack[] filterStacks = new ItemStack[FILTER_SLOT_COUNT];
    private Direction defaultOutputDirection = Direction.DOWN;

    public mio_icif_sorter_elc(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.SORTER_ELC.get(),
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_COOK_TIME,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.MV);
        for (int i = 0; i < FILTER_SLOT_COUNT; i++) {
            filterStacks[i] = ItemStack.EMPTY;
        }
    }

    public Direction getDefaultOutputDirection() {
        return defaultOutputDirection;
    }

    public void setDefaultOutputDirection(Direction dir) {
        if (dir == defaultOutputDirection) return;
        this.defaultOutputDirection = dir;
        setChanged();
    }

    public ItemStack getFilterStack(int index) {
        if (index < 0 || index >= FILTER_SLOT_COUNT) return ItemStack.EMPTY;
        return filterStacks[index];
    }

    public void setFilterStack(int index, ItemStack stack) {
        if (index < 0 || index >= FILTER_SLOT_COUNT) return;
        filterStacks[index] = stack;
        setChanged();
    }

    private int getDirectionIndex(Direction dir) {
        for (int i = 0; i < FILTER_DIRECTIONS.length; i++) {
            if (FILTER_DIRECTIONS[i] == dir) return i;
        }
        return -1;
    }

    private boolean hasFilterForDirection(int dirIndex) {
        for (int j = 0; j < FILTER_SLOTS_PER_DIRECTION; j++) {
            if (!filterStacks[dirIndex * FILTER_SLOTS_PER_DIRECTION + j].isEmpty()) return true;
        }
        return false;
    }

    private boolean matchesFilter(int dirIndex, ItemStack stack) {
        for (int j = 0; j < FILTER_SLOTS_PER_DIRECTION; j++) {
            ItemStack filter = filterStacks[dirIndex * FILTER_SLOTS_PER_DIRECTION + j];
            if (!filter.isEmpty() && ic2ItemEquality(stack, filter)) return true;
        }
        return false;
    }

    /**
     * IC2 风格的物品匹配（对应原版 StackUtil.checkItemEquality）：
     * - 相同 Item
     * - 可损坏物品（含DataComponents.DAMAGE）：耐久必须完全相等
     * - 普通物品：忽略耐久
     * - 组件忽略 repair_cost（RepairCost）差异
     */
    private static boolean ic2ItemEquality(ItemStack a, ItemStack b) {
        if (!ItemStack.isSameItem(a, b)) return false;
        if (a.isComponentsPatchEmpty() && b.isComponentsPatchEmpty()) return true;   // 都没有自己的数据：不用复制两份来比
        // 0.1.9.1: an electric item matches its filter whatever its charge
        var energy = CoreDataComponents.BATTERY_ENERGY.get();
        if (a.has(energy) || b.has(energy)) {
            ItemStack x = a.copy(), y = b.copy();
            x.remove(DataComponents.REPAIR_COST);
            y.remove(DataComponents.REPAIR_COST);
            return EnergyStackDiff.sameIgnoringCharge(x, y);
        }
        boolean aDamageable = a.isDamageableItem();
        boolean bDamageable = b.isDamageableItem();
        if (aDamageable || bDamageable) {
            int aDmg = a.getDamageValue();
            int bDmg = b.getDamageValue();
            if (aDmg != bDmg) return false;
        }
        // 忽略 RepairCost 差异，其余组件需一致
        var aPatch = a.copy();
        var bPatch = b.copy();
        aPatch.remove(DataComponents.REPAIR_COST);
        bPatch.remove(DataComponents.REPAIR_COST);
        return ItemStack.isSameItemSameComponents(aPatch, bPatch);
    }

    /** 0.1.11.446: the filters of the default side do not count: they kept an item that only they name in the buffer for ever. */
    private boolean isItemInOtherFilter(ItemStack stack) {
        for (int dir = 0; dir < 6; dir++) {
            if (FILTER_DIRECTIONS[dir] != defaultOutputDirection && matchesFilter(dir, stack)) return true;
        }
        return false;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.grid("filterStacks", filterStacks);
        defaultOutputDirection = Direction.from3DDataValue(s.io("defaultOutputDir", (byte) defaultOutputDirection.get3DDataValue()));
    }

    @Override
    protected int[] getSlotsForDirection(@Nullable Direction side) {
        int[] bufferSlots = new int[BUFFER_SLOT_COUNT];
        for (int i = 0; i < BUFFER_SLOT_COUNT; i++) bufferSlots[i] = BUFFER_SLOT_START + i;
        return bufferSlots;
    }

    @Override
    protected boolean canInsertItem(int slot, ItemStack stack, @Nullable Direction side) {
        if (slot < BUFFER_SLOT_START || slot >= BUFFER_SLOT_START + BUFFER_SLOT_COUNT) {
            return super.canInsertItem(slot, stack, side);
        }
        if (side == null) return true;
 // 允许任何方向插入到缓冲区，确保物品能被该分拣机处理
        // 修复：两个分拣机串联时，不应因为物品不匹配特定方向过滤器就拒绝插入
        return true;
    }

    @Override
    protected boolean canExtractItem(int slot, @Nullable Direction side) {
        if (slot < BUFFER_SLOT_START || slot >= BUFFER_SLOT_START + BUFFER_SLOT_COUNT) {
            return super.canExtractItem(slot, side);
        }
        if (side == null) return true;

        if (energyStorage.getAmount() < energyPerTick) return false;

        ItemStack stack = itemHandler.getStackInSlot(slot);
        if (stack.isEmpty()) return false;

        if (side == defaultOutputDirection) {
            int dirIdx = getDirectionIndex(side);
            if (dirIdx >= 0 && matchesFilter(dirIdx, stack)) return false;
            for (int dir = 0; dir < 6; dir++) {
                if (FILTER_DIRECTIONS[dir] == defaultOutputDirection) continue;
                if (matchesFilter(dir, stack)) return false;
            }
            return true;
        } else {
            int dirIdx = getDirectionIndex(side);
            if (dirIdx < 0 || !hasFilterForDirection(dirIdx)) return false;
            return matchesFilter(dirIdx, stack);
        }
    }

    @Override
    protected boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (slot == BATTERY_SLOT) return isSorterBattery(stack);
        if (slot >= UPGRADE_SLOT_START && slot < UPGRADE_SLOT_START + UPGRADE_SLOT_COUNT)
            return isTransformerUpgrade(stack);
        if (slot >= BUFFER_SLOT_START && slot < BUFFER_SLOT_START + BUFFER_SLOT_COUNT) return true;
        return false;
    }

    @SuppressWarnings("deprecation")
    private boolean isSorterBattery(ItemStack stack) {
        return acceptsSorterBattery(stack, hasTransformerUpgrade());
    }

    /** Shared slot rule; callers supply their authoritative or synchronized upgrade state. */
    public static boolean acceptsSorterBattery(ItemStack stack, boolean transformerInstalled) {
        if (stack.getItem() instanceof mio_icif_bat) return true;
        return transformerInstalled && (MioIcifAPI.instance().getItemAPI().isBattery(stack)
            || stack.getItem() == Items.REDSTONE
            || FeMachineBridge.dischargeable(stack));
    }

    private boolean isTransformerUpgrade(ItemStack stack) {
        return MioIcifAPI.instance().getUpgradeAPI().getUpgradeType(stack) == IUpgradeAPI.UpgradeType.TRANSFORMER;
    }

    private boolean hasTransformerUpgrade() {
        for (int i = UPGRADE_SLOT_START; i < UPGRADE_SLOT_START + UPGRADE_SLOT_COUNT; i++) {
            ItemStack stack = itemHandler.getStackInSlot(i);
            if (isTransformerUpgrade(stack)) return true;
        }
        return false;
    }

    @Override
    protected boolean canWork() {
        if (energyStorage.getAmount() < ENERGY_PER_ITEM) return false;
        for (int i = BUFFER_SLOT_START; i < BUFFER_SLOT_START + BUFFER_SLOT_COUNT; i++) {
            if (!itemHandler.getStackInSlot(i).isEmpty()) return true;
        }
        return false;
    }

    @Override
    protected void doWork() {
        if (energyStorage.getAmount() < ENERGY_PER_ITEM) return;

        List<Route> routes = routes();
        // 对应IC2: 遍历所有buffer槽位, 每个非空槽位独立尝试路由到邻居
        for (int i = BUFFER_SLOT_START; i < BUFFER_SLOT_START + BUFFER_SLOT_COUNT; i++) {
            // 对应IC2: 每个槽位开始前检查能量门槛
            if (energyStorage.getAmount() < ENERGY_PER_ITEM) return;

            ItemStack stack = itemHandler.getStackInSlot(i);
            if (stack.isEmpty()) continue;

            if (tryOutputItem(stack, i, routes)) movedAt = level.getGameTime();
        }
    }

    /** Game time of the last item that moved (not saved). */
    private long movedAt = Long.MIN_VALUE / 2;

    /** 一个设了过滤器、旁边有库存的方向（默认输出端除外）。 */
    private record Route(int dir, Direction face, int capacity) {}

    /**
     * 对应IC2 StackUtil.getAdjacentInventories 排序: 按邻居库存容量（总槽数×每槽上限）之和降序。
     * 0.1.11.437：一刻只排一次，没设过滤器的方向不问（以前每个非空槽位都把六个邻居的每个槽位重新问一遍）。
     */
    private List<Route> routes() {
        List<Route> routes = new ArrayList<>();
        for (int dir = 0; dir < 6; dir++) {
            Direction face = FILTER_DIRECTIONS[dir];
            if (face == defaultOutputDirection || !hasFilterForDirection(dir)) continue;
            IItemHandler neighbour = getAdjacentItemHandler(worldPosition.relative(face), face.getOpposite());
            if (neighbour == null) continue;
            int capacity = 0;
            for (int s = 0; s < neighbour.getSlots(); s++) capacity += neighbour.getSlotLimit(s);
            routes.add(new Route(dir, face, capacity));
        }
        routes.sort((a, b) -> Integer.compare(b.capacity, a.capacity));
        return routes;
    }

    private boolean tryOutputItem(ItemStack stack, int slotIndex, List<Route> routes) {
        int stackSize = stack.getCount();

        // 对应IC2: 按邻居容量降序遍历方向（IC2 StackUtil.getAdjacentInventories 排序: 个人方块优先, 然后按容量降序）
        for (Route route : routes) {
            IItemHandler target = getAdjacentItemHandler(worldPosition.relative(route.face), route.face.getOpposite());
            if (target == null) continue;

            for (int j = 0; j < FILTER_SLOTS_PER_DIRECTION; j++) {
                ItemStack filter = filterStacks[route.dir * FILTER_SLOTS_PER_DIRECTION + j];
                if (filter.isEmpty()) continue;
                if (!ic2ItemEquality(stack, filter)) continue;

                int filterSize = filter.getCount();
                if (stackSize < filterSize) continue;
                if (energyStorage.getAmount() < ENERGY_PER_ITEM * filterSize) continue;

                // 对应IC2: 匹配的过滤项已确定, simulate整批
                ItemStack transferStack = stack.copyWithCount(filterSize);
                ItemStack remaining = ItemHandlerHelper.insertItemStacked(target, transferStack, true);
                // 整批全塞入-> 执行 + 返回; 否则该邻居不再尝试其它过滤(break)
                if (remaining.isEmpty()) {
                    apiUseEnergy(ENERGY_PER_ITEM * ItemMoves.push(this, itemHandler, slotIndex, target, filterSize), false);
                    return true;
                }
                // 匹配但塞不下: 跳过该邻居的其他过滤(对应IC2的break)
                break;
            }
        }

        // 默认路由: 仅当该物品未被任何过滤匹配时才走默认路由 (对应IC2的inFilter 检查)
        boolean inFilter = isItemInOtherFilter(stack);

        if (!inFilter) {
            IItemHandler target = getAdjacentItemHandler(worldPosition.relative(defaultOutputDirection), defaultOutputDirection.getOpposite());
            if (target != null) {
                int amount = ItemMoves.push(this, itemHandler, slotIndex, target, 1);   // 对齐 IC2：一次一个，按实际塞入扣电
                if (amount > 0) {
                    apiUseEnergy(ENERGY_PER_ITEM * amount, false);
                    return true;
                }
            }
        }

        return false;
    }

    /** It pays for each item that it moves. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.energy_per_item", ENERGY_PER_ITEM, SpecSheet.Unit.EU);
        out.main("spec.mio_icif.filters", FILTER_SLOTS_PER_DIRECTION, SpecSheet.Unit.COUNT);
        out.detail("spec.mio_icif.slots", BUFFER_SLOT_COUNT, SpecSheet.Unit.COUNT);
    }

    /** It takes transformer upgrades only. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.overclock");
        ListSettings.items(out, "setting.mio_icif.sorter_filters", level.registryAccess(), FILTER_SLOT_COUNT, this::getFilterStack, this::setFilterStack);
        out.choice("setting.mio_icif.default_side", defaultOutputDirection.get3DDataValue(), Direction.DOWN.get3DDataValue(), 6,
            i -> setDefaultOutputDirection(Direction.from3DDataValue(i)), i -> Component.translatable("item.mio_icif.upgrade.direction." + Direction.from3DDataValue(i).getName()));
    }

    /** The first buffer item that cannot go out; an item that can go out is no problem. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        long stored = energyStorage.getAmount();
        out.removeIf(p -> p.cause() == MachineProblem.Cause.NO_POWER);
        if (stored < ENERGY_PER_ITEM) {
            out.add(MachineProblem.of(MachineProblem.Cause.NO_POWER).amount(stored, ENERGY_PER_ITEM, MachineProblem.Unit.EU));
            return;
        }
        List<Route> routes = routes();
        for (int slot = BUFFER_SLOT_START; slot < BUFFER_SLOT_START + BUFFER_SLOT_COUNT; slot++) {
            MachineProblem problem = itemHandler.getStackInSlot(slot).isEmpty() ? null : stuck(slot, routes);
            if (problem == null) continue;
            out.add(problem);
            return;
        }
    }

    /** Why {@link #tryOutputItem} leaves the item in {@code slot}, null when it moves it. */
    @Nullable
    private MachineProblem stuck(int slot, List<Route> routes) {
        ItemStack stack = itemHandler.getStackInSlot(slot);
        MachineProblem found = null;
        for (Route route : routes) {
            IItemHandler target = getAdjacentItemHandler(worldPosition.relative(route.face), route.face.getOpposite());
            if (target == null) continue;
            for (int j = 0; j < FILTER_SLOTS_PER_DIRECTION; j++) {
                ItemStack filter = filterStacks[route.dir * FILTER_SLOTS_PER_DIRECTION + j];
                if (filter.isEmpty() || !ic2ItemEquality(stack, filter)) continue;
                int batch = filter.getCount();
                long cost = ENERGY_PER_ITEM * batch;
                if (stack.getCount() < batch) {
                    if (found == null) found = Explain.tooFew(itemHandler, slot, batch);
                } else if (energyStorage.getAmount() < cost) {
                    if (found == null) found = MachineProblem.of(MachineProblem.Cause.NO_POWER)
                        .amount(energyStorage.getAmount(), cost, MachineProblem.Unit.EU);
                } else if (ItemHandlerHelper.insertItemStacked(target, stack.copyWithCount(batch), true).isEmpty()) {
                    return null;
                } else {
                    if (found == null) found = Explain.item(MachineProblem.Cause.OUTPUT_FULL, itemHandler, slot);
                    break;
                }
            }
        }
        if (found != null) return found;
        IItemHandler target = isItemInOtherFilter(stack) ? null
            : getAdjacentItemHandler(worldPosition.relative(defaultOutputDirection), defaultOutputDirection.getOpposite());
        if (target == null) return MachineProblem.of(MachineProblem.Cause.NO_TAKER).about(Explain.about("inventory_beside")).at(slot);
        return ItemHandlerHelper.insertItemStacked(target, stack.copyWithCount(1), true).isEmpty() ? null
            : Explain.item(MachineProblem.Cause.OUTPUT_FULL, itemHandler, slot);
    }

    public boolean hasAdjacentInventory(Direction dir) {
        if (level == null) return false;
        IItemHandler handler = getAdjacentItemHandler(worldPosition.relative(dir), dir.getOpposite());
        return handler != null;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_sorter_elc blockEntity) {
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);
    }

    /** 0.1.11.448: it works while items move. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.running(level != null && level.getGameTime() - movedAt <= 20);
    }
}
