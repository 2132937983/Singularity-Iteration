// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.lattice;


import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> What a block says to a player who looks at it in the lattice view (public API since 0.1.11.482). Call the methods
 * for what the block really knows; what is not written is not shown. The report is made on the server for one player, at most
 * twice a second, and only while that player looks at the block. Reading must change nothing.
 * <p>More than the view can show is left out, the last first: 10 rows, 8 findings, 24 relations, 64 zones, 16 motions, 16 marks,
 * 4 forecasts, 4 actions.
 * <p><b>ZH:</b> 方块对正在晶格视界中注视它的玩家所说的内容（0.1.11.482 起的公开 API）。只写方块真正知道的量；没写的就不显示。报告在服务端为一位玩家生成，
 * 每半秒最多一次，并且只在玩家注视时生成。读取不得改变任何东西。
 * <p>超出视界能显示的部分从后面开始省略：10 行读数、8 条结论、24 条联系、64 个分区、16 个运动、16 个标记、4 条预测、4 个操作。
 * <p><b>JA:</b> 格子ビューでブロックを見ているプレイヤーに、そのブロックが伝える内容（0.1.11.482 からの公開 API）。本当に知っている値だけを書く。
 * 書かないものは表示しない。サーバーが一人のために作り、0.5 秒に 1 回まで、見ている間だけ。読み取りで何も変えてはならない。
 * <p>表示できる数を超えた分は後ろから省く：10 行、結論 8、つながり 24、区画 64、動き 16、印 16、予測 4、操作 4。
 */
public interface LatticeReport {
    /**
     * <p><b>EN:</b> The player keeps looking and wants all of it. False: only name, status, progress and the first finding are
     * shown, so leave out what costs time to find. Actions are offered only in depth.
     * <p><b>ZH:</b> 玩家持续注视，想看全部。为假时只显示名字、状态、进度和第一条结论，费时间的内容可以不写。操作只在此时提供。
     * <p><b>JA:</b> プレイヤーが見続けていて全部を見たい。偽なら名前・状態・進み・最初の結論だけを表示するので、時間のかかる内容は省く。操作はこのときだけ出す。
     */
    boolean inDepth();

    /**
     * <p><b>EN:</b> The name; without it the name of the block. <p><b>ZH:</b> 名字；不填则用方块名。 <p><b>JA:</b> 名前。書かなければブロック名。
     */
    LatticeReport name(Component name);

    /**
     * <p><b>EN:</b> Whether it works, and one or two words on how it is; {@code words} may be empty.
     * <p><b>ZH:</b> 是否在工作，以及一两个词的说明；{@code words} 可以为空。
     * <p><b>JA:</b> 働いているか、そして一言。{@code words} は空でもよい。
     */
    LatticeReport status(MachineStatus status, Component words);

    /**
     * <p><b>EN:</b> How far the task is, 0 to 1, and the seconds until it is done (-1: nobody knows).
     * <p><b>ZH:</b> 任务进度，0 到 1，以及预计剩余秒数（未知为 -1）。
     * <p><b>JA:</b> 作業の進み（0〜1）と残り秒数（不明なら -1）。
     */
    LatticeReport progress(double share, double secondsLeft);

    /**
     * <p><b>EN:</b> A value with its name: "Input", "2,048 EU/t". <p><b>ZH:</b> 一个带名字的读数：“输入”“2,048 EU/t”。
     * <p><b>JA:</b> 名前付きの値：「入力」「2,048 EU/t」。
     */
    default LatticeReport row(Component label, Component value) { return row(label, value, -1); }

    /**
     * <p><b>EN:</b> A value with a bar: {@code share} of its most, 0 to 1; -1 for none. <p><b>ZH:</b> 带进度条的读数：{@code share} 是占最大值的比例，0 到 1；-1 表示不画条。
     * <p><b>JA:</b> 棒付きの値。{@code share} は最大に対する割合（0〜1）。-1 なら棒なし。
     */
    LatticeReport row(Component label, Component value, double share);

    /**
     * <p><b>EN:</b> A reason from the list that every machine uses; its words and advice are translated already. The place of the
     * problem ({@link MachineProblem#where}) is marked in the world.
     * <p><b>ZH:</b> 所有机器共用的原因，文字和建议已经翻译好。问题所在位置（{@link MachineProblem#where}）会在世界中标出。
     * <p><b>JA:</b> すべての機械が使う共通の理由。文と助言は翻訳済み。問題の場所（{@link MachineProblem#where}）は世界の中に印が付く。
     */
    LatticeReport finding(Certainty certainty, MachineProblem problem);

    /**
     * <p><b>EN:</b> A reason in your own words, with what to do about it (may be empty) and where (may be null).
     * <p><b>ZH:</b> 用自己的话写的原因，附处理建议（可为空）和位置（可为 null）。
     * <p><b>JA:</b> 自分の言葉で書く理由。対処（空でもよい）と場所（null でもよい）を添える。
     */
    LatticeReport finding(Certainty certainty, MachineProblem.Severity severity, Component what, Component advice, @Nullable BlockPos where);

    /**
     * <p><b>EN:</b> A tie to another block. <p><b>ZH:</b> 与另一个方块的联系。 <p><b>JA:</b> 他のブロックとのつながり。
     */
    LatticeReport relation(LatticeRelation relation);

    /**
     * <p><b>EN:</b> A part of a large structure; null is ignored. <p><b>ZH:</b> 大型结构的一个分区；null 会被忽略。
     * <p><b>JA:</b> 大型構造物の一区画。null は無視する。
     */
    LatticeReport zone(@Nullable LatticeZone zone);

    /**
     * <p><b>EN:</b> A part that moves now. <p><b>ZH:</b> 正在运动的部件。 <p><b>JA:</b> 動作中の部品。
     */
    LatticeReport motion(LatticeMotion motion);

    /**
     * <p><b>EN:</b> What will happen and in how many seconds, when it goes on as in the last minute. It is always shown as inferred.
     * <p><b>ZH:</b> 照最近的速度继续下去，会发生什么、还要多少秒。显示时总是注明“推断”。
     * <p><b>JA:</b> このままの調子で何が起こるか、あと何秒か。常に「推定」として表示する。
     */
    LatticeReport forecast(Component what, double seconds);

    /**
     * <p><b>EN:</b> A box in the world with a word on it, for what nothing else here says. {@code severity} null: white.
     * <p><b>ZH:</b> 世界中的一个方框，可带文字，用于其他方法表达不了的内容。{@code severity} 为 null 时是白色。
     * <p><b>JA:</b> 世界の中の箱と短い文字。ほかの方法で表せないものに使う。{@code severity} が null なら白。
     */
    LatticeReport mark(AABB box, Component label, @Nullable MachineProblem.Severity severity);

    /**
     * <p><b>EN:</b> Something the player may do from here. {@code id} is unique in the report. {@code run} runs on the server when
     * the player chose it. The block is read again first. The action runs only if it is still offered, and if the player is near,
     * sees the block and may change it. It returns what to tell the player (may be empty). {@code confirm}: a second click is
     * needed; use it for everything that stops or spends something.
     * <p><b>ZH:</b> 玩家可以在这里执行的操作。{@code id} 在报告中唯一。{@code run} 在玩家选择后于服务端执行：先重新读取方块，只有操作仍然提供、
     * 玩家在附近、看得见且有权修改时才执行。返回要告诉玩家的话（可为空）。{@code confirm} 表示需要再点一次；会停止或消耗东西的操作都应使用。
     * <p><b>JA:</b> ここからできる操作。{@code id} はレポート内で一意。{@code run} は選んだ後にサーバーで動く。先にブロックを読み直し、操作がまだあり、
     * プレイヤーが近くで見ていて、変更の権限を持つときだけ実行する。伝える言葉を返す（空でもよい）。{@code confirm} は二度目のクリックを求める。
     * 何かを止める、消費する操作には必ず使う。
     */
    LatticeReport action(String id, Component label, boolean confirm, Supplier<Component> run);
}
