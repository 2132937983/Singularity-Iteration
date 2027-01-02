// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.lattice;


import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> Implement it on a block entity, and the lattice view can read the block (public API since 0.1.11.482). Nothing has
 * to be registered. Machines of Singularity Iteration and blocks built on its base classes are read already; then this adds to
 * what the base says, and a later word replaces an earlier one. For a block that is not yours use {@link LatticeRegistry}.
 * <p><b>ZH:</b> 在方块实体上实现它，晶格视界就能读懂这个方块（0.1.11.482 起的公开 API），不需要注册。奇点迭代的机器和使用其基类的方块已经可读；
 * 此时它在基类内容之后追加，后写的替换先写的。不是自己的方块请用 {@link LatticeRegistry}。
 * <p><b>JA:</b> ブロックエンティティに実装すると、格子ビューがそのブロックを読める（0.1.11.482 からの公開 API）。登録は不要。奇点迭代の機械と、
 * その基底クラスを使うブロックはすでに読める。その場合は後から追加し、後の値が前の値を置き換える。自分のものでないブロックには {@link LatticeRegistry} を使う。
 *
 * <pre>{@code
 * @Override public void readLattice(LatticeReport report, ServerPlayer viewer) {
 *     report.status(running ? MachineStatus.RUNNING : MachineStatus.OFF, Component.empty())
 *           .progress(done / (double) whole, left / 20.0)
 *           .row(Component.translatable("gui.mymod.pressure"), Component.literal(bar + " bar"), bar / 200.0);
 * }
 * }</pre>
 */
public interface ILatticeSubject {
    /**
     * <p><b>EN:</b> Server: what this block says to {@code viewer}. Read only what is known already; change nothing.
     * <p><b>ZH:</b> 服务端：这个方块对 {@code viewer} 说什么。只读现成的量，不要改变任何东西。
     * <p><b>JA:</b> サーバー：このブロックが {@code viewer} に伝えること。分かっている値だけを読み、何も変えない。
     */
    void readLattice(LatticeReport report, ServerPlayer viewer);

    /**
     * <p><b>EN:</b> Both sides: what the block is for. <p><b>ZH:</b> 两端：方块的用途。 <p><b>JA:</b> 両側：ブロックの用途。
     */
    default LatticeCategory latticeCategory() { return LatticeCategory.OTHER; }

    /**
     * <p><b>EN:</b> Client: what the lamp of the block shows to everybody who sees it. The view uses it for blocks that nobody
     * looks at, so it must come from data that the client has. Null: no lamp.
     * <p><b>ZH:</b> 客户端：方块的状态灯向所有看得见它的人显示什么。视界用它显示没有被注视的方块，因此只能用客户端已有的数据。null 表示没有灯。
     * <p><b>JA:</b> クライアント：見える人すべてに示す状態灯。ビューは見ていないブロックにこれを使うので、クライアントにあるデータから決める。null なら灯なし。
     */
    default @Nullable MachineStatus latticeLamp() { return null; }
}
