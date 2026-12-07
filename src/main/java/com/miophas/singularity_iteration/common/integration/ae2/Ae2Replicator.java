// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.integration.ae2;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.StorageHelper;
import appeng.api.util.AECableType;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_replicator_elc;
import com.miophas.singularity_iteration.common.item.resource.ReplicationPatternItem;
import com.miophas.singularity_iteration.common.processing.NetworkCopies;
import com.miophas.singularity_iteration.common.processing.ReplicatorNetwork;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.263: a Replicator as a part of an AE2 network: it offers each of its patterns as "UU-matter from the network makes
 * this item", takes copies on one by one, and puts them into the network, where the crafting job waits for them. Nothing is
 * encoded by hand. Its sides only connect while the player allows AE2 orders, so a machine that happens to stand beside a
 * cable takes no channel and joins no networks. Made by {@link Ae2Plugin}, only with AE2.
 */
public final class Ae2Replicator implements ReplicatorNetwork, IInWorldGridNodeHost, ICraftingProvider, IActionHost {
    private static final IGridNodeListener<Ae2Replicator> LISTENER = new IGridNodeListener<>() {
        @Override
        public void onSaveChanges(Ae2Replicator owner, IGridNode node) { owner.machine.setChanged(); }

        @Override
        public void onStateChanged(Ae2Replicator owner, IGridNode node, State state) { owner.refresh = true; }

        @Override
        public void onGridChanged(Ae2Replicator owner, IGridNode node) { owner.refresh = true; }
    };

    private final mio_icif_replicator_elc machine;
    private final IManagedGridNode node;
    private final IActionSource source = IActionSource.ofMachine(this);
    private List<IPatternDetails> patterns = List.of();
    private List<ReplicationPatternItem.Pattern> offers = List.of();
    private int priority;
    private boolean exposed, refresh;

    Ae2Replicator(mio_icif_replicator_elc machine, CompoundTag saved) {
        this.machine = machine;
        Block block = machine.getBlockState().getBlock();
        priority = machine.network().priority();
        exposed = machine.network().enabled();
        node = GridHelper.createManagedNode(this, LISTENER).setFlags(GridFlags.REQUIRE_CHANNEL).setInWorldNode(true).setIdlePowerUsage(2)
            .setVisualRepresentation(block).setTagName("ae2").setExposedOnSides(sides()).addService(ICraftingProvider.class, this);
        node.deserialize(net.minecraft.world.level.storage.TagValueInput.create(
            net.minecraft.util.ProblemReporter.DISCARDING, machine.getLevel().registryAccess(), saved));
        offers = offers();
        patterns = details(offers);
        node.create(machine.getLevel(), machine.getBlockPos());
    }

    private EnumSet<Direction> sides() { return exposed ? EnumSet.allOf(Direction.class) : EnumSet.noneOf(Direction.class); }

    // ---- the node

    @Override
    public @Nullable IGridNode getGridNode(Direction side) { return exposed ? node.getNode() : null; }

    @Override
    public AECableType getCableConnectionType(Direction side) { return AECableType.SMART; }

    @Override
    public @Nullable IGridNode getActionableNode() { return node.getNode(); }

    @Override
    public boolean online() { return exposed && node.isActive(); }

    @Override
    public void save(CompoundTag tag) {
        var output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
            net.minecraft.util.ProblemReporter.DISCARDING, machine.getLevel().registryAccess());
        node.serialize(output);
        tag.merge(output.buildResult());
    }

    @Override
    public void destroy() { node.destroy(); }

    // ---- what it offers

    private List<ReplicationPatternItem.Pattern> offers() {
        NetworkCopies network = machine.network();
        List<ReplicationPatternItem.Pattern> list = new ArrayList<>();
        if (network.enabled()) for (ItemStack item : machine.patterns()) {
            ReplicationPatternItem.Pattern pattern = network.excluded(item) ? null : machine.networkPattern(item);
            if (pattern != null) list.add(pattern);
        }
        return list;
    }

    private static boolean same(List<ReplicationPatternItem.Pattern> a, List<ReplicationPatternItem.Pattern> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            var x = a.get(i);
            var y = b.get(i);
            if (x.count() != y.count() || x.mb() != y.mb() || !ItemStack.isSameItemSameComponents(x.item(), y.item())) return false;
        }
        return true;
    }

    private List<IPatternDetails> details(List<ReplicationPatternItem.Pattern> offers) {
        List<IPatternDetails> list = new ArrayList<>();
        for (var offer : offers) {
            Ae2ReplicationPattern details = Ae2ReplicationPattern.of(offer, machine.getLevel().registryAccess());
            if (details != null) list.add(details);
        }
        return List.copyOf(list);
    }

    @Override
    public void update() {
        NetworkCopies network = machine.network();
        if (exposed != network.enabled()) {
            exposed = network.enabled();
            node.setExposedOnSides(sides());
            machine.getLevel().updateNeighborsAt(machine.getBlockPos(), machine.getBlockState().getBlock());
            refresh = true;
        }
        List<ReplicationPatternItem.Pattern> now = offers();
        boolean changed = !same(now, offers);
        if (!refresh && !changed && priority == network.priority()) return;
        refresh = false;
        if (changed) {
            offers = now;
            patterns = details(now);
        }
        priority = network.priority();
        ICraftingProvider.requestUpdate(node);
    }

    @Override
    public List<IPatternDetails> getAvailablePatterns() { return patterns; }

    @Override
    public int getPatternPriority() { return priority; }

    @Override
    public boolean isBusy() { return !online() || !machine.canTakeNetworkCopies(); }

    /** AE2 has taken the inputs out of the job already; with {@code true} they are ours, with {@code false} it keeps them. */
    @Override
    public boolean pushPattern(IPatternDetails details, KeyCounter[] inputs) {
        if (!(details instanceof Ae2ReplicationPattern wanted) || isBusy() || !patterns.contains(details)) return false;
        long mb = 0;
        for (KeyCounter counter : inputs) for (var entry : counter) {
            if (!Ae2ReplicationPattern.uu().equals(entry.getKey())) return false;
            mb += entry.getLongValue();
        }
        return mb == wanted.pattern().mb() && machine.takeNetworkCopies(wanted.pattern());
    }

    // ---- what it gives back

    private long insert(@Nullable AEKey key, long amount) {
        if (key == null || amount <= 0 || !online()) return 0;
        var grid = node.getGrid();
        return grid == null ? 0 : StorageHelper.poweredInsert(grid.getEnergyService(), grid.getStorageService().getInventory(), key, amount, source, Actionable.MODULATE);
    }

    @Override
    public int insert(ItemStack item, int count) { return (int) insert(AEItemKey.of(item), count); }

    @Override
    public int insertUu(int mb) { return (int) insert(Ae2ReplicationPattern.uu(), mb); }
}
