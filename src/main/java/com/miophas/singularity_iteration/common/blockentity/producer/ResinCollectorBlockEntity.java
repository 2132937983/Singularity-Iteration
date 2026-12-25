package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import java.util.List;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.producer.ResinCollectorBlock;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.menu.producer.ResinCollectorMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.block.IRubberWood;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;

/** Unpowered one-slot collector. Full storage never consumes a resin spot. */
public class ResinCollectorBlockEntity extends StatefulBlockEntity implements MenuProvider {
    private final MachineItemHandler items = createInventory(this::inventoryChanged);

    public ResinCollectorBlockEntity(BlockPos pos, BlockState state) { super(mio_icif_block_entities.RESIN_COLLECTOR.get(), pos, state); }
    public static MachineItemHandler createInventory(Runnable changed) {
        return new MachineItemHandler(SlotLayout.builder().extra(1).build()) {
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                return slot == 0 && (stack.isEmpty() || stack.is(mio_icif_resources.HARZ.get()));
            }
            @Override public void setStackInSlot(int slot, ItemStack stack) {
                if (isItemValid(slot, stack) && stack.getCount() <= getSlotLimit(slot)) super.setStackInSlot(slot, stack);
            }
            @Override protected void onContentsChanged(int slot) { changed.run(); }
        };
    }
    public MachineItemHandler getItemHandler() { return items; }
    private void inventoryChanged() {
        setChanged();
        if (level != null && !level.isClientSide && !isRemoved() && level.getBlockState(worldPosition).is(getBlockState().getBlock())) {
            level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
            // 0.1.8.0: the renderer shows the resin level in the tray (one update per change, which is rare)
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
    }

    // ---- 0.1.8.0 fluid animation: client copies of the resin count and of the last collection time
    private long lastCollect = Long.MIN_VALUE;
    private int clientCount;
    private long clientLastCollect = Long.MIN_VALUE;
    /** Client: resin items in the tray (0..64). */
    public int clientCount() { return clientCount; }
    /** Client: game time of the last collection (the stream runs for a short time after it). */
    public long clientLastCollect() { return clientLastCollect; }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider provider) {
        handleUpdateTag(packet.getTag(), provider);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
    public static void serverTick(Level level, BlockPos pos, BlockState state, ResinCollectorBlockEntity collector) {
        // Covers chunk loads and neighbor changes that external blocks do not notify. The check
        // is one modulo per tick; the log is only read every 20 ticks (staggered by position).
        if ((level.getGameTime() + pos.asLong()) % 20 == 0) collector.collectResin();
    }

    /** A loaded chunk collects at once instead of waiting for the next 20-tick poll. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }
    public boolean collectResin() {
        if (level == null || level.isClientSide || isRemoved()) return false;
        BlockState own = level.getBlockState(worldPosition);
        if (!(own.getBlock() instanceof ResinCollectorBlock)) return false;
        Direction front = own.getValue(ResinCollectorBlock.FACING);
        BlockPos logPos = worldPosition.relative(front.getOpposite());
        if (!level.isLoaded(logPos)) return false;   // chunk border: wait for the poll
        BlockState log = level.getBlockState(logPos);
        if (!tappable(log, front) || !(log.getBlock() instanceof IRubberWood wood) || !wood.hasResin(log)) return false;
        ItemStack resin = new ItemStack(mio_icif_resources.HARZ.get());
        if (!items.insertItem(0, resin, true).isEmpty()) return false;
        // Server-thread operation: clear the wet state once before notifying storage observers.
        if (!level.setBlock(logPos, wood.withResin(log, false), 3)) return false;
        lastCollect = level.getGameTime();                   // set before the insert: its change event syncs the clients
        ItemStack remaining = items.insertItem(0, resin, false);
        if (!remaining.isEmpty()) {
            level.setBlock(logPos, log, 3);
            return false;
        }
        return true;
    }
    /** A rubber log with a resin hole on the side of the collector; the hole may be dry. */
    private static boolean tappable(BlockState log, Direction front) {
        return log.getBlock() instanceof IRubberWood wood && log.hasProperty(ResinCollectorBlock.FACING)
            && log.getValue(ResinCollectorBlock.FACING) == front && wood.isTappable(log);
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        BlockState own = getBlockState();
        if (level == null || !(own.getBlock() instanceof ResinCollectorBlock)) return;
        Direction front = own.getValue(ResinCollectorBlock.FACING);
        BlockPos logPos = worldPosition.relative(front.getOpposite());
        if (level.isLoaded(logPos)) {
            BlockState log = level.getBlockState(logPos);
            if (!tappable(log, front)) out.add(MachineProblem.of(MachineProblem.Cause.PLACE).about(Explain.about("rubber_log")));
            else if (!((IRubberWood) log.getBlock()).hasResin(log))
                out.add(MachineProblem.of(MachineProblem.Cause.NO_TARGET).about(Explain.about("resin_growing")));
        }
        if (!items.insertItem(0, new ItemStack(mio_icif_resources.HARZ.get()), true).isEmpty()) out.add(Explain.outputFull(items, 0));
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.items("Inventory", items);
        int count = s.io("Count", items.getStackInSlot(0).getCount(), StateIO.SYNC_ONLY);
        long collected = s.io("LastCollect", lastCollect, StateIO.SYNC_ONLY);
        if (s.receiving()) {
            clientCount = count;
            clientLastCollect = collected;
        }
    }

    @Override public Component getDisplayName() { return Component.translatable("block.mio_icif.producer.block_resin_collector"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new ResinCollectorMenu(id, inventory, this); }
}
