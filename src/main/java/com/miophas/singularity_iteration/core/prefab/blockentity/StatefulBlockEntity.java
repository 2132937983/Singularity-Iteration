package com.miophas.singularity_iteration.core.prefab.blockentity;

import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.prefab.inventory.StoredItems;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.ApiStatus;

/**
 * <b>EN:</b> A block entity that names its fields once, in {@link #state} (0.1.11.389). Saving, loading, sending to the clients and the
 * data on a picked-up item follow from it.
 * <p><b>ZH:</b> 在 {@link #state} 里把字段只写一遍的方块实体；保存、读取、发给客户端和拆下后写进物品的数据都由它得出。
 * <p><b>JA:</b> フィールドを {@link #state} に一度だけ書くブロックエンティティ。保存、読み込み、クライアントへの送信、外した
 * アイテムのデータはすべてここから決まる。
 */
public abstract class StatefulBlockEntity extends BlockEntity {
    private boolean receiving;

    protected StatefulBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /**
     * Names every field; call {@code super.state(s)} first. See {@link StateIO}.
     * <p><b>ZH:</b> 列出全部字段，先调用 {@code super.state(s)}。
     * <p><b>JA:</b> すべてのフィールドを書く。最初に {@code super.state(s)} を呼ぶ。
     */
    protected void state(StateIO s) {}

    /**
     * Server: what keeps this machine from working now, or from full output. Call {@code super.explain(out)} first and add to
     * {@code out}; the order does not matter. It runs only while somebody looks, thus it may read the world, but it must not
     * change anything.
     * <p><b>ZH:</b> 服务端：现在是什么使这台机器不能工作或达不到满输出。先调用 {@code super.explain(out)}，再往 {@code out} 里加；
     * 顺序无所谓。只在有人查看时调用，可以读世界，但不得改动任何东西。
     * <p><b>JA:</b> サーバー：この機械が今動かない、または全出力に届かない理由。最初に {@code super.explain(out)} を呼び、
     * {@code out} に足す。順序は問わない。誰かが見ている間だけ呼ばれる。何も変更してはならない。
     */
    protected void explain(List<MachineProblem> out) {}

    /** Server: {@link #explain} in order, the most urgent problem first; empty when the machine works or has nothing to say. */
    @ApiStatus.Internal
    public final List<MachineProblem> problems() {
        if (level == null || level.isClientSide()) return List.of();
        List<MachineProblem> found = new ArrayList<>();
        explain(found);
        found.sort(Comparator.comparing(MachineProblem::cause));
        return List.copyOf(found);
    }

    /**
     * Server: what this machine does right now; call {@code super.vitals(out)} first. Twice a second while a player is near, thus it
     * only reads what is already known. See {@link MachineVitals}.
     * <p><b>ZH:</b> 服务端：这台机器此刻在做什么，先调用 {@code super.vitals(out)}。玩家在附近时每半秒一次，因此只读取现成的量。
     * 见 {@link MachineVitals}。
     * <p><b>JA:</b> サーバー：この機械が今していること。最初に {@code super.vitals(out)} を呼ぶ。プレイヤーが近くにいる間 0.5 秒ごとに
     * 呼ばれるので、すでに分かっている値だけを読む。{@link MachineVitals} を参照。
     */
    protected void vitals(MachineVitals out) {}

    /**
     * 0.1.11.455: server: what this machine does now, in numbers: power, load, time left, output. Null when it has nothing to tell.
     * Only while a player looks; it reads and changes nothing.
     * <p><b>ZH:</b> 服务端：这台机器此刻的运行数据，包括功率、负载、剩余时间和产能；没有可说的返回 null。只在有人查看时调用，只读不改。
     * <p><b>JA:</b> サーバー：この機械の現在の運転データ（電力・負荷・残り時間・生産量）。何もなければ null。誰かが見ている間だけ呼ばれ、読むだけ。
     */
    @ApiStatus.Internal
    public @Nullable RunReport runReport() { return null; }

    /** {@link #vitals(MachineVitals)} into {@code out}. */
    @ApiStatus.Internal
    public final void readVitals(MachineVitals out) { vitals(out.clear()); }

    /**
     * Server: names the settings of this machine that a player may copy to another one; call {@code super.settings(out)} first. See
     * {@link SettingSheet} for what is a setting and what is not.
     * <p><b>ZH:</b> 服务端：列出这台机器上允许玩家复制的设置，先调用 {@code super.settings(out)}。什么算设置见 {@link SettingSheet}。
     * <p><b>JA:</b> サーバー：他の機械へ写してよい設定を書く。最初に {@code super.settings(out)} を呼ぶ。{@link SettingSheet} を参照。
     */
    protected void settings(SettingSheet out) {}

    /**
     * Names the technical data of this machine as it is new and without upgrades; call {@code super.specs(out)} first. It has no level
     * here. See {@link SpecSheet}.
     * <p><b>ZH:</b> 列出这台机器全新、无升级时的技术规格，先调用 {@code super.specs(out)}。此时没有世界。见 {@link SpecSheet}。
     * <p><b>JA:</b> 新品でアップグレードのない状態の仕様を書く。最初に {@code super.specs(out)} を呼ぶ。ワールドはない。
     * {@link SpecSheet} を参照。
     */
    protected void specs(SpecSheet out) {}

    /** {@link #specs(SpecSheet)}; ask a newly made block entity. */
    @ApiStatus.Internal
    public final SpecSheet specSheet() {
        SpecSheet sheet = new SpecSheet();
        specs(sheet);
        return sheet;
    }

    /**
     * Server: whether {@code player} may change the settings of this machine, apart from the protection of the area: a machine with an
     * owner asks here for the same right as its own window.
     * <p><b>ZH:</b> 服务端：除领地保护外，{@code player} 是否可以改这台机器的设置；有所有者的机器在这里检查与自己界面相同的权限。
     * <p><b>JA:</b> サーバー：領域保護とは別に、{@code player} がこの機械の設定を変えてよいか。所有者のいる機械は自分の画面と同じ
     * 権限をここで確かめる。
     */
    public boolean maySet(Player player) { return true; }

    /** Server: {@link #settings(SettingSheet)} as they are now; empty when there are none. */
    @ApiStatus.Internal
    public final SettingSheet settingSheet() {
        SettingSheet sheet = new SettingSheet();
        if (level != null && !level.isClientSide()) settings(sheet);
        return sheet;
    }

    /** Takes off {@code tag} what must not travel with the item; {@code pickedUp}: it comes from a machine in the world. */
    @ApiStatus.Internal
    public final void cleanItem(CompoundTag tag, HolderLookup.Provider registries, boolean pickedUp) {
        state(new StateIO(pickedUp ? StateIO.Pass.PICK_UP : StateIO.Pass.CLEAN_ITEM, tag, registries));
    }

    /** Takes out what was saved in any inventory of this block entity and has no slot now; it falls out with the block. */
    @ApiStatus.Internal
    public final List<ItemStack> takeOverflow(HolderLookup.Provider registries) {
        StateIO pass = new StateIO(StateIO.Pass.LIST_ITEMS, new CompoundTag(), registries);
        state(pass);
        List<ItemStack> items = new ArrayList<>();
        for (StoredItems inventory : pass.inventories()) items.addAll(inventory.takeOverflow(registries));
        return items;
    }

    /** Drops {@link #takeOverflow} at this block; a block that spills its own slots calls it when it is removed. */
    @ApiStatus.Internal
    public final void dropOverflow() {
        if (level == null || level.isClientSide()) return;
        for (ItemStack stack : takeOverflow(level.registryAccess())) Block.popResource(level, worldPosition, stack);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        state(new StateIO(StateIO.Pass.SAVE, tag, registries));
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        state(new StateIO(receiving ? StateIO.Pass.RECEIVE : StateIO.Pass.LOAD, tag, registries));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        state(new StateIO(StateIO.Pass.SEND, tag, registries));
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        receiving = true;
        try {
            super.handleUpdateTag(tag, registries);   // NeoForge: loadAdditional
        } finally {
            receiving = false;
        }
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        receiving = true;
        try {
            super.onDataPacket(net, packet, registries);
        } finally {
            receiving = false;
        }
    }
}
