// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.lattice;


import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> The blocks that the lattice view can read (public API since 0.1.11.482). Register a {@link LatticeProbe} on both
 * sides during mod loading. It holds for the class and everything that extends it. All probes that fit a block are asked, those
 * of the more general class first, then the block itself when it is an {@link ILatticeSubject}. One probe that is registered for
 * several classes is asked once.
 * <p><b>ZH:</b> 晶格视界能读懂的方块（0.1.11.482 起的公开 API）。请在模组加载期间在两端注册 {@link LatticeProbe}，它对该类和所有子类有效。
 * 适用的探测器都会被询问：先问更一般的类，再问方块自己（如果它是 {@link ILatticeSubject}）。同一个探测器为多个类注册时只问一次。
 * <p><b>JA:</b> 格子ビューが読めるブロック（0.1.11.482 からの公開 API）。MOD の読み込み中に両側で {@link LatticeProbe} を登録する。そのクラスと
 * すべての子クラスに有効。合うプローブにはすべて尋ね、より一般的なクラスが先、最後に {@link ILatticeSubject} のブロック自身に尋ねる。
 * 同じプローブを複数のクラスに登録しても、尋ねるのは一度だけ。
 */
public final class LatticeRegistry {
    private LatticeRegistry() { }

    record Entry(Class<?> type, LatticeCategory category, LatticeProbe<?> probe) { }

    private static final List<Entry> ENTRIES = new CopyOnWriteArrayList<>();
    private static final Map<Class<?>, List<Entry>> FITTING = new ConcurrentHashMap<>();

    /**
     * <p><b>EN:</b> Lets {@code probe} read every block entity of {@code type}. Call it from both sides' common setup.
     * <p><b>ZH:</b> 让 {@code probe} 读取所有 {@code type} 类型的方块实体。请在两端共用的初始化中调用。
     * <p><b>JA:</b> {@code probe} が {@code type} のすべてのブロックエンティティを読む。両側共通の初期化で呼ぶ。
     */
    public static <B extends BlockEntity> void register(Class<B> type, LatticeCategory category, LatticeProbe<? super B> probe) {
        ENTRIES.add(new Entry(Objects.requireNonNull(type, "type"), Objects.requireNonNull(category, "category"), Objects.requireNonNull(probe, "probe")));
        FITTING.clear();
    }

    // The entries for a class, the most general class first; those of one class in the order in which they came.
    static List<Entry> fitting(Class<?> type) {
        List<Entry> known = FITTING.get(type);
        if (known != null) return known;
        List<Entry> out = new ArrayList<>();
        for (Entry e : ENTRIES) {
            if (!e.type.isAssignableFrom(type)) continue;
            int at = out.size();
            while (at > 0 && e.type != out.get(at - 1).type && e.type.isAssignableFrom(out.get(at - 1).type)) at--;
            out.add(at, e);
        }
        out = List.copyOf(out);
        FITTING.put(type, out);
        return out;
    }

    /**
     * <p><b>EN:</b> Both sides: whether the view can read this block. <p><b>ZH:</b> 两端：视界能否读懂这个方块。
     * <p><b>JA:</b> 両側：ビューがこのブロックを読めるか。
     */
    public static boolean knows(BlockEntity block) { return block instanceof ILatticeSubject || !fitting(block.getClass()).isEmpty(); }

    /**
     * <p><b>EN:</b> Both sides: what the block is for; {@link LatticeCategory#OTHER} when nobody says.
     * <p><b>ZH:</b> 两端：方块的用途；没有说明时为 {@link LatticeCategory#OTHER}。
     * <p><b>JA:</b> 両側：ブロックの用途。指定がなければ {@link LatticeCategory#OTHER}。
     */
    public static LatticeCategory category(BlockEntity block) {
        if (block instanceof ILatticeSubject subject && subject.latticeCategory() != LatticeCategory.OTHER) return subject.latticeCategory();
        List<Entry> entries = fitting(block.getClass());
        return entries.isEmpty() ? LatticeCategory.OTHER : entries.getLast().category;
    }

    /**
     * <p><b>EN:</b> Client: the status lamp of the block, or null. <p><b>ZH:</b> 客户端：方块的状态灯，没有则为 null。
     * <p><b>JA:</b> クライアント：ブロックの状態灯。なければ null。
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static @Nullable MachineStatus lamp(BlockEntity block) {
        MachineStatus lamp = block instanceof ILatticeSubject subject ? subject.latticeLamp() : null;
        List<Entry> entries = fitting(block.getClass());
        for (int i = entries.size() - 1; lamp == null && i >= 0; i--) lamp = ((LatticeProbe) entries.get(i).probe).lamp(block);
        return lamp;
    }

    /**
     * <p><b>EN:</b> The probes that read {@code block}, in the order in which they are asked. The block itself is not among them.
     * <p><b>ZH:</b> 读取 {@code block} 的探测器，按询问顺序排列；不包括方块自己。
     * <p><b>JA:</b> {@code block} を読むプローブ。尋ねる順に並ぶ。ブロック自身は含まない。
     */
    @ApiStatus.Internal
    @SuppressWarnings("unchecked")
    public static List<LatticeProbe<BlockEntity>> probes(BlockEntity block) {
        List<LatticeProbe<BlockEntity>> out = new ArrayList<>(2);
        for (Entry e : fitting(block.getClass())) if (!out.contains(e.probe)) out.add((LatticeProbe<BlockEntity>) e.probe);
        return out;
    }
}
