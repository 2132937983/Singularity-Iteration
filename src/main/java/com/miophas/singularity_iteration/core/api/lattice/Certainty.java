// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.lattice;

/**
 * <p><b>EN:</b> How sure a statement is (public API since 0.1.11.482). The view shows it beside every finding. Do not call
 * something confirmed that no one measured.
 * <p><b>ZH:</b> 一条说法有多可靠（0.1.11.482 起的公开 API）。视界会把它写在每条结论旁边。没有测过的事，不要写成已确认。
 * <p><b>JA:</b> その記述がどれほど確かか（0.1.11.482 からの公開 API）。ビューは各結論の横に表示する。測っていないことを確認済みとしない。
 */
public enum Certainty {
    /**
     * <p><b>EN:</b> The server measured it. <p><b>ZH:</b> 服务端直接测得。 <p><b>JA:</b> サーバーが直接測った。
     */
    CONFIRMED,
    /**
     * <p><b>EN:</b> It follows from measured values by a fixed rule. <p><b>ZH:</b> 由测得的值按固定规则推出。 <p><b>JA:</b> 測った値から決まった規則で導いた。
     */
    INFERRED,
    /**
     * <p><b>EN:</b> The conditions are there, but it was not measured. <p><b>ZH:</b> 条件具备，但没有测过。 <p><b>JA:</b> 条件はそろうが、測っていない。
     */
    POSSIBLE,
    /**
     * <p><b>EN:</b> It could not be read, for example because the chunk is not loaded. <p><b>ZH:</b> 读不到，例如区块没有加载。
     * <p><b>JA:</b> 読めない。例：チャンクが読み込まれていない。
     */
    UNKNOWN
}
