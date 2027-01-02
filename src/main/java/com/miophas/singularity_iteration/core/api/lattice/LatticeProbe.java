// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.lattice;


import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> Reads blocks that are not yours for the lattice view (public API since 0.1.11.482); see {@link LatticeRegistry}.
 * The rules are those of {@link ILatticeSubject}.
 * <p><b>ZH:</b> 为晶格视界读取别人的方块（0.1.11.482 起的公开 API），见 {@link LatticeRegistry}。规则与 {@link ILatticeSubject} 相同。
 * <p><b>JA:</b> 自分のものでないブロックを格子ビューのために読む（0.1.11.482 からの公開 API）。{@link LatticeRegistry} を参照。規則は {@link ILatticeSubject} と同じ。
 */
@FunctionalInterface
public interface LatticeProbe<B extends BlockEntity> {
    /**
     * <p><b>EN:</b> Server: what {@code block} says to {@code viewer}. <p><b>ZH:</b> 服务端：{@code block} 对 {@code viewer} 说什么。
     * <p><b>JA:</b> サーバー：{@code block} が {@code viewer} に伝えること。
     */
    void read(B block, LatticeReport report, ServerPlayer viewer);

    /**
     * <p><b>EN:</b> Client: see {@link ILatticeSubject#latticeLamp}. <p><b>ZH:</b> 客户端：见 {@link ILatticeSubject#latticeLamp}。
     * <p><b>JA:</b> クライアント：{@link ILatticeSubject#latticeLamp} を参照。
     */
    default @Nullable MachineStatus lamp(B block) { return null; }
}
