package com.miophas.singularity_iteration.core.platform.neoforge;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * Adapts SI's simulate/execute machine ports to NeoForge's transactional capabilities.
 * Legacy block ports reserve transfers first and execute them only after the root transaction commits.
 * Item ports operate on a copy and publish the resulting stack through the contextual item access.
 */
@SuppressWarnings("removal")
public final class LegacyTransfer {
    private LegacyTransfer() {}

    public static @Nullable IEnergyStorage legacyEnergy(@Nullable EnergyHandler handler) {
        return handler == null ? null : IEnergyStorage.of(handler);
    }

    public static @Nullable IItemHandler legacyItem(@Nullable ResourceHandler<ItemResource> handler) {
        return handler == null ? null : IItemHandler.of(handler);
    }

    public static @Nullable IFluidHandler legacyFluid(@Nullable ResourceHandler<FluidResource> handler) {
        return handler == null ? null : IFluidHandler.of(handler);
    }

    public static @Nullable IEnergyStorage itemEnergy(ItemStack stack) {
        if (stack.isEmpty()) return null;
        return legacyEnergy(ItemAccess.forStack(stack).getCapability(Capabilities.Energy.ITEM));
    }

    public static @Nullable IFluidHandlerItem itemFluid(ItemStack stack) {
        return net.neoforged.neoforge.fluids.FluidUtil.getFluidHandler(stack).orElse(null);
    }

    public static @Nullable EnergyHandler energy(@Nullable IEnergyStorage storage) {
        return storage == null ? null : new EnergyPort(storage);
    }

    public static @Nullable ResourceHandler<ItemResource> item(@Nullable IItemHandler inventory) {
        return inventory == null ? null : new ItemPort(inventory);
    }

    public static @Nullable ResourceHandler<FluidResource> fluid(@Nullable IFluidHandler tanks) {
        return tanks == null ? null : new FluidPort(tanks);
    }

    public static EnergyHandler energyItem(ItemAccess access, Function<ItemStack, IEnergyStorage> factory) {
        return new EnergyHandler() {
            @Override
            public long getAmountAsLong() {
                return factory.apply(access.getResource().toStack(access.getAmount())).getEnergyStored();
            }

            @Override
            public long getCapacityAsLong() {
                return factory.apply(access.getResource().toStack(access.getAmount())).getMaxEnergyStored();
            }

            @Override
            public int insert(int amount, TransactionContext transaction) {
                return move(amount, true, transaction);
            }

            @Override
            public int extract(int amount, TransactionContext transaction) {
                return move(amount, false, transaction);
            }

            private int move(int amount, boolean insert, TransactionContext transaction) {
                if (amount <= 0 || access.getAmount() != 1) return 0;
                ItemStack stack = access.getResource().toStack();
                IEnergyStorage storage = factory.apply(stack);
                int moved = insert ? storage.receiveEnergy(amount, false) : storage.extractEnergy(amount, false);
                return moved > 0 && replaceItem(access, stack, transaction) ? moved : 0;
            }
        };
    }

    public static ResourceHandler<FluidResource> fluidItem(ItemAccess access, Function<ItemStack, IFluidHandlerItem> factory) {
        return new ResourceHandler<>() {
            private IFluidHandlerItem current() {
                return factory.apply(access.getResource().toStack(access.getAmount()));
            }

            @Override
            public int size() {
                return current().getTanks();
            }

            @Override
            public FluidResource getResource(int index) {
                return FluidResource.of(current().getFluidInTank(index));
            }

            @Override
            public long getAmountAsLong(int index) {
                return current().getFluidInTank(index).getAmount();
            }

            @Override
            public long getCapacityAsLong(int index, FluidResource resource) {
                return current().getTankCapacity(index);
            }

            @Override
            public boolean isValid(int index, FluidResource resource) {
                return !resource.isEmpty() && current().isFluidValid(index, resource.toStack(1));
            }

            @Override
            public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
                if (amount <= 0 || access.getAmount() != 1 || !isValid(index, resource)) return 0;
                IFluidHandlerItem handler = current();
                int moved = handler.fill(resource.toStack(amount), FluidAction.EXECUTE);
                return moved > 0 && replaceItem(access, handler.getContainer(), transaction) ? moved : 0;
            }

            @Override
            public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
                if (amount <= 0 || access.getAmount() != 1 || !getResource(index).equals(resource)) return 0;
                IFluidHandlerItem handler = current();
                int moved = handler.drain(resource.toStack(amount), FluidAction.EXECUTE).getAmount();
                return moved > 0 && replaceItem(access, handler.getContainer(), transaction) ? moved : 0;
            }
        };
    }

    private static boolean replaceItem(ItemAccess access, ItemStack replacement, TransactionContext transaction) {
        ItemResource previous = access.getResource();
        ItemResource next = ItemResource.of(replacement);
        if (previous.equals(next) && access.getAmount() == replacement.getCount()) return true;
        try (var exchange = Transaction.open(transaction)) {
            if (access.extract(previous, 1, exchange) != 1) return false;
            if (!next.isEmpty() && access.insert(next, replacement.getCount(), exchange) != replacement.getCount()) return false;
            exchange.commit();
            return true;
        }
    }

    private static final class EnergyPort implements EnergyHandler {
        private final IEnergyStorage storage;
        private final PendingTransfers pending = new PendingTransfers();

        private EnergyPort(IEnergyStorage storage) {
            this.storage = storage;
        }

        @Override
        public long getAmountAsLong() {
            return storage.getEnergyStored() + pending.delta(0);
        }

        @Override
        public long getCapacityAsLong() {
            return storage.getMaxEnergyStored();
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            return pending.reserve(0, null, amount, true, value -> storage.receiveEnergy(value, true),
                value -> storage.receiveEnergy(value, false), transaction);
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return pending.reserve(0, null, amount, false, value -> storage.extractEnergy(value, true),
                value -> storage.extractEnergy(value, false), transaction);
        }
    }

    private static final class ItemPort implements ResourceHandler<ItemResource> {
        private final IItemHandler inventory;
        private final PendingTransfers pending = new PendingTransfers();

        private ItemPort(IItemHandler inventory) {
            this.inventory = inventory;
        }

        @Override
        public int size() {
            return inventory.getSlots();
        }

        @Override
        public ItemResource getResource(int index) {
            if (getAmountAsLong(index) == 0) return ItemResource.EMPTY;
            Object inserted = pending.insertion(index);
            return inserted instanceof ItemResource resource ? resource : ItemResource.of(inventory.getStackInSlot(index));
        }

        @Override
        public long getAmountAsLong(int index) {
            return inventory.getStackInSlot(index).getCount() + pending.delta(index);
        }

        @Override
        public long getCapacityAsLong(int index, ItemResource resource) {
            return inventory.getSlotLimit(index);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return !resource.isEmpty() && inventory.isItemValid(index, resource.toStack());
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            if (!isValid(index, resource)) return 0;
            return pending.reserve(index, resource, amount, true,
                value -> value - inventory.insertItem(index, resource.toStack(value), true).getCount(),
                value -> value - inventory.insertItem(index, resource.toStack(value), false).getCount(), transaction);
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            if (resource.isEmpty() || !getResource(index).equals(resource)) return 0;
            return pending.reserve(index, resource, amount, false,
                value -> inventory.extractItem(index, value, true).getCount(),
                value -> inventory.extractItem(index, value, false).getCount(), transaction);
        }
    }

    private static final class FluidPort implements ResourceHandler<FluidResource> {
        private final IFluidHandler tanks;
        private final PendingTransfers pending = new PendingTransfers();

        private FluidPort(IFluidHandler tanks) {
            this.tanks = tanks;
        }

        @Override
        public int size() {
            return tanks.getTanks();
        }

        @Override
        public FluidResource getResource(int index) {
            return FluidResource.of(tanks.getFluidInTank(index));
        }

        @Override
        public long getAmountAsLong(int index) {
            return tanks.getFluidInTank(index).getAmount();
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return tanks.getTankCapacity(index);
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return !resource.isEmpty() && tanks.isFluidValid(index, resource.toStack(1));
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (!isValid(index, resource)) return 0;
            FluidResource current = getResource(index);
            if (!current.isEmpty() && !current.equals(resource)) return 0;
            return insert(resource, (int) Math.min(amount, Math.max(0, getCapacityAsLong(index, resource) - getAmountAsLong(index))), transaction);
        }

        @Override
        public int insert(FluidResource resource, int amount, TransactionContext transaction) {
            if (resource.isEmpty()) return 0;
            return pending.reserve(0, resource, amount, true,
                value -> tanks.fill(resource.toStack(value), FluidAction.SIMULATE),
                value -> tanks.fill(resource.toStack(value), FluidAction.EXECUTE), transaction);
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (!getResource(index).equals(resource)) return 0;
            return extract(resource, (int) Math.min(amount, getAmountAsLong(index)), transaction);
        }

        @Override
        public int extract(FluidResource resource, int amount, TransactionContext transaction) {
            if (resource.isEmpty()) return 0;
            return pending.reserve(0, resource, amount, false,
                value -> tanks.drain(resource.toStack(value), FluidAction.SIMULATE).getAmount(),
                value -> tanks.drain(resource.toStack(value), FluidAction.EXECUTE).getAmount(), transaction);
        }
    }

    private record Transfer(int index, @Nullable Object resource, boolean insert, int amount, IntUnaryOperator execute) {}

    private static final class PendingTransfers extends SnapshotJournal<Integer> {
        private final List<Transfer> operations = new ArrayList<>();

        private int reserve(int index, @Nullable Object resource, int amount, boolean insert,
                            IntUnaryOperator simulate, IntUnaryOperator execute, TransactionContext transaction) {
            if (amount <= 0) return 0;
            int reserved = 0;
            for (Transfer transfer : operations) {
                if (transfer.index != index) continue;
                if (transfer.insert != insert || !java.util.Objects.equals(transfer.resource, resource)) return 0;
                reserved += transfer.amount;
            }
            int request = reserved + Math.min(amount, Integer.MAX_VALUE - reserved);
            int accepted = Math.min(amount, simulate.applyAsInt(request) - reserved);
            if (accepted <= 0) return 0;
            updateSnapshots(transaction);
            operations.add(new Transfer(index, resource, insert, accepted, execute));
            return accepted;
        }

        private long delta(int index) {
            long amount = 0;
            for (Transfer transfer : operations) {
                if (transfer.index == index) amount += transfer.insert ? transfer.amount : -transfer.amount;
            }
            return amount;
        }

        private @Nullable Object insertion(int index) {
            for (Transfer transfer : operations) {
                if (transfer.index == index && transfer.insert) return transfer.resource;
            }
            return null;
        }

        @Override
        protected Integer createSnapshot() {
            return operations.size();
        }

        @Override
        protected void revertToSnapshot(Integer size) {
            operations.subList(size, operations.size()).clear();
        }

        @Override
        protected void onRootCommit(Integer originalSize) {
            List<Transfer> committed = List.copyOf(operations);
            operations.clear();
            for (Transfer transfer : committed) {
                int moved = transfer.execute.applyAsInt(transfer.amount);
                if (moved != transfer.amount) {
                    com.mojang.logging.LogUtils.getLogger().warn("SI transfer executed {} of {} reserved units", moved, transfer.amount);
                }
            }
        }
    }
}
