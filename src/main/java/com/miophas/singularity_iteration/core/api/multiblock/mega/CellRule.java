// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.multiblock.mega;

import java.util.Set;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> Which blocks fit a cell of a large building (public API since 0.1.11.473). The state is given as the plan
 * draws it, before the building was turned. A rule must be fast, must always answer the same, and must not read the world.
 * <p><b>ZH:</b> 大型建筑的一格允许放什么方块（0.1.11.473 起的公开 API）。传入的状态是图纸朝向的，已经消除建筑的旋转。规则必须快、结果固定，
 * 不得读取世界。
 * <p><b>JA:</b> 大型建造物のマスに合うブロック（0.1.11.473 からの公開 API）。状態は図面の向きで渡され、建物の回転は取り除いてある。
 * 速く、常に同じ答えを返し、ワールドを読まないこと。
 */
@FunctionalInterface
public interface CellRule {
    /**
     * <p><b>EN:</b> Whether {@code state} fits.
     * <p><b>ZH:</b> {@code state} 是否符合。
     * <p><b>JA:</b> {@code state} が合うか。
     */
    boolean test(BlockState state);

    /**
     * <p><b>EN:</b> A block that fits, for previews and lists of material, or {@code null}.
     * <p><b>ZH:</b> 一个符合的方块，供预览和材料清单使用，没有则为 {@code null}。
     * <p><b>JA:</b> 合うブロックの例。見本や材料表に使う。なければ {@code null}。
     */
    default @Nullable BlockState example() { return null; }

    /**
     * <p><b>EN:</b> {@code test} together with an example.
     * <p><b>ZH:</b> 带示例方块的规则。
     * <p><b>JA:</b> 例の付いた規則。
     */
    static CellRule of(CellRule test, @Nullable BlockState example) {
        return new CellRule() {
            @Override public boolean test(BlockState state) { return test.test(state); }
            @Override public @Nullable BlockState example() { return example; }
        };
    }

    /**
     * <p><b>EN:</b> One of these blocks, in any state.
     * <p><b>ZH:</b> 这些方块之一，状态不限。
     * <p><b>JA:</b> これらのブロックのどれか。状態は問わない。
     */
    static CellRule block(Block... blocks) {
        var set = Set.of(blocks);
        return of(state -> set.contains(state.getBlock()), blocks[0].defaultBlockState());
    }

    /**
     * <p><b>EN:</b> Exactly this state, facing included.
     * <p><b>ZH:</b> 必须是这个状态，包括朝向。
     * <p><b>JA:</b> 向きも含めてこの状態だけ。
     */
    static CellRule state(BlockState wanted) { return of(state -> state == wanted, wanted); }

    /**
     * <p><b>EN:</b> A block of this tag.
     * <p><b>ZH:</b> 带此标签的方块。
     * <p><b>JA:</b> このタグのブロック。
     */
    static CellRule tag(TagKey<Block> tag) { return state -> state.is(tag); }

    /**
     * <p><b>EN:</b> Air: the cell must stay free.
     * <p><b>ZH:</b> 空气，这一格必须留空。
     * <p><b>JA:</b> 空気。このマスは空けておく。
     */
    static CellRule free() { return BlockState::isAir; }
}
