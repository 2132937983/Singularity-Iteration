// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.lattice;


import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

/**
 * <p><b>EN:</b> A part that moves now and whose end is settled (public API since 0.1.11.482). The view draws the outline of the
 * place where it will stop, and the seconds left. Report only a motion that runs by a plan; a guess is not a motion.
 * <p><b>ZH:</b> 正在运动、且终点已经确定的部件（0.1.11.482 起的公开 API）。视界画出它将停下的位置的轮廓和剩余秒数。只报告按程序进行的运动，不要报告猜测。
 * <p><b>JA:</b> 動作中で、終点が決まっている部品（0.1.11.482 からの公開 API）。ビューは止まる場所の輪郭と残り秒数を描く。計画どおりの動きだけを書き、推測は書かない。
 *
 * @param name what moves / 运动的部件 / 動くもの
 * @param now where it is, in world coordinates / 现在的位置（世界坐标） / 今の位置（ワールド座標）
 * @param end where it will stop / 将停下的位置 / 止まる位置
 * @param secondsLeft until then, or -1 when nobody knows / 剩余秒数，未知为 -1 / 残り秒数。不明なら -1
 */
public record LatticeMotion(Component name, AABB now, AABB end, double secondsLeft) { }
