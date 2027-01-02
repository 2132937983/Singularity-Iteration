// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.energy.facility;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> One energy account of a large building with any number of ports (public API since 0.1.11.473). The account is kept
 * with the dimension, not in a block. Every tick it lends its balance to the ports and books what they really moved.
 * Several ports, several networks and FE cables together never spend the same EU twice. Get one from
 * {@link IEnergyFacilities}. Use it on the server thread only.
 * <p><b>ZH:</b> 大型建筑的能源账户，端口数量不限（0.1.11.473 起的公开 API）。账户随维度保存，不在某个方块里。它每 tick 把余额借给各端口，
 * 再按实际收送结账，所以多个端口、多张电网和 FE 线缆同时取用也不会重复花掉同一份 EU。从 {@link IEnergyFacilities} 取得，只能在服务器线程使用。
 * <p><b>JA:</b> 大型建造物のエネルギー口座。ポートの数は自由（0.1.11.473 からの公開 API）。口座はブロックではなくディメンションに保存する。
 * 毎 tick、残高を各ポートに貸し、実際に動いた分だけを記帳する。複数のポート、電力網、FE ケーブルが同時に使っても同じ EU は二度使えない。
 * {@link IEnergyFacilities} から得る。サーバースレッド専用。
 */
@ApiStatus.NonExtendable
public interface EnergyFacility {
    /**
     * <p><b>EN:</b> The identity. The controller saves it.
     * <p><b>ZH:</b> 身份编号，由控制器保存。
     * <p><b>JA:</b> 識別子。制御装置が保存する。
     */
    UUID id();

    /**
     * <p><b>EN:</b> The kind of facility, from {@link FacilitySpec#type()}.
     * <p><b>ZH:</b> 设施种类，来自 {@link FacilitySpec#type()}。
     * <p><b>JA:</b> 施設の種類。{@link FacilitySpec#type()} の値。
     */
    ResourceLocation type();

    /**
     * <p><b>EN:</b> The dimension of the facility. Ports and controller stand in it.
     * <p><b>ZH:</b> 设施所在的维度，端口和控制器都在其中。
     * <p><b>JA:</b> 施設のあるディメンション。ポートと制御装置はこの中にある。
     */
    ServerLevel level();

    /**
     * <p><b>EN:</b> The position of the controller, or {@code null} after it was removed.
     * <p><b>ZH:</b> 控制器的位置，控制器被拆除后为 {@code null}。
     * <p><b>JA:</b> 制御装置の位置。撤去後は {@code null}。
     */
    @Nullable BlockPos controller();

    /**
     * <p><b>EN:</b> Whether the controller is there.
     * <p><b>ZH:</b> 控制器是否在场。
     * <p><b>JA:</b> 制御装置があるかどうか。
     */
    FacilityStatus status();

    /**
     * <p><b>EN:</b> The balance in whole EU, with everything that the ports moved until now.
     * <p><b>ZH:</b> 余额（整 EU），已计入各端口到此刻为止的收送。
     * <p><b>JA:</b> 残高（EU、整数）。各ポートが今までに動かした分を含む。
     */
    long stored();

    /**
     * <p><b>EN:</b> The capacity in EU.
     * <p><b>ZH:</b> 容量（EU）。
     * <p><b>JA:</b> 容量（EU）。
     */
    long capacity();

    /**
     * <p><b>EN:</b> Sets the capacity, for example when a storage section is finished. A capacity below the balance destroys
     * nothing. The account then takes nothing until there is room.
     * <p><b>ZH:</b> 设置容量，例如一个储能分区建成时。容量低于余额不会销毁能量，账户只是在有空位之前不再收电。
     * <p><b>JA:</b> 容量を設定する。蓄電区画が完成したときなど。残高より小さくしても消えない。空きができるまで受け取らないだけ。
     */
    void setCapacity(long eu);

    /**
     * <p><b>EN:</b> EU that the ports never give away. The facility itself may use them, for example to start again after a
     * blackout.
     * <p><b>ZH:</b> 端口永远不会送出的 EU。设施自己可以使用，例如停电后重新启动。
     * <p><b>JA:</b> ポートが決して送らない EU。施設自身は使える。停電後の再起動などに。
     */
    void setReserve(long eu);

    /**
     * <p><b>EN:</b> The value of {@link #setReserve}.
     * <p><b>ZH:</b> {@link #setReserve} 的值。
     * <p><b>JA:</b> {@link #setReserve} の値。
     */
    long reserve();

    /**
     * <p><b>EN:</b> Puts energy that the facility made into the account. {@code at} is the block that does the work, a turbine
     * or a converter. Returns 0 when its chunk is not loaded and ticking, or while the controller is removed. Thus an
     * unloaded section cannot make energy.
     * <p><b>ZH:</b> 把设施发出的能量存入账户。{@code at} 是做功的方块，例如涡轮或转换器。它所在区块没有加载运行，或控制器已被拆除时返回 0，
     * 所以没加载的分区不会发电。
     * <p><b>JA:</b> 施設が発電した分を口座に入れる。{@code at} は仕事をするブロック（タービンや変換器など）。そのチャンクが動いていない、
     * または制御装置が撤去されているときは 0 を返す。読み込まれていない区画は発電できない。
     *
     * @return the EU that fitted
     */
    long generate(BlockPos at, long eu, boolean simulate);

    /**
     * <p><b>EN:</b> Pays for the own need of the facility, the reserve included. {@code at} is the block that uses the energy, under
     * the same conditions as {@link #generate}.
     * <p><b>ZH:</b> 支付设施自身的用电，可以动用预留。{@code at} 是用电的方块，条件与 {@link #generate} 相同。
     * <p><b>JA:</b> 施設自身の消費を払う。予備も使える。{@code at} は消費するブロックで、条件は {@link #generate} と同じ。
     *
     * @return the EU that was paid
     */
    long consume(BlockPos at, long eu, boolean simulate);

    /**
     * <p><b>EN:</b> Moves energy to another account of the same server, in one step.
     * <p><b>ZH:</b> 把能量一次转入同一服务器上的另一个账户。
     * <p><b>JA:</b> 同じサーバーの別の口座へ、一度にエネルギーを移す。
     *
     * @return the EU that was moved
     */
    long transfer(EnergyFacility target, long eu);

    /**
     * <p><b>EN:</b> What the account did in the last tick.
     * <p><b>ZH:</b> 账户上一 tick 的收支。
     * <p><b>JA:</b> 前の tick の収支。
     */
    FacilityFlow lastTick();

    /**
     * <p><b>EN:</b> The mean of the last 20 ticks, for displays.
     * <p><b>ZH:</b> 最近 20 tick 的平均值，供显示使用。
     * <p><b>JA:</b> 直近 20 tick の平均。表示用。
     */
    FacilityFlow average();

    /**
     * <p><b>EN:</b> Whether a port could have given more in the last tick if the account had had more. A generator that
     * follows the load asks this.
     * <p><b>ZH:</b> 上一 tick 是否有端口因账户余额不足而少送了电。跟随负载的发电机用它判断。
     * <p><b>JA:</b> 前の tick に、残高が足りずに送れなかったポートがあるか。負荷に追従する発電機が使う。
     */
    boolean wantsMore();

    /**
     * <p><b>EN:</b> Makes {@code port} a port of this facility. It must be an {@link IFacilityPort} in the same dimension that
     * belongs to no other facility. Returns false if it is not.
     * <p><b>ZH:</b> 把 {@code port} 接入本设施。它必须是同一维度里的 {@link IFacilityPort}，并且不属于别的设施，否则返回 false。
     * <p><b>JA:</b> {@code port} をこの施設のポートにする。同じディメンションの {@link IFacilityPort} で、他の施設に属していないこと。
     * 違えば false を返す。
     */
    boolean connect(BlockEntity port);

    /**
     * <p><b>EN:</b> Takes the port at {@code position} off this facility. What it moved is booked first.
     * <p><b>ZH:</b> 让 {@code position} 处的端口离开本设施，先结清它的收送。
     * <p><b>JA:</b> {@code position} のポートを施設から外す。動かした分は先に記帳する。
     */
    void disconnect(BlockPos position);

    /**
     * <p><b>EN:</b> The positions of all ports, the unloaded ones included.
     * <p><b>ZH:</b> 所有端口的位置，包括没加载的。
     * <p><b>JA:</b> すべてのポートの位置。読み込まれていないものも含む。
     */
    Collection<BlockPos> ports();

    /**
     * <p><b>EN:</b> A reading of every port.
     * <p><b>ZH:</b> 每个端口的读数。
     * <p><b>JA:</b> 各ポートの読み取り値。
     */
    List<PortReading> readPorts();

    /**
     * <p><b>EN:</b> The controller leaves for good: call it when its block is broken, not when its chunk unloads. The energy stays in
     * the account. A controller of the same kind gets it back by the saved id, or by standing at the same position.
     * <p><b>ZH:</b> 控制器被永久移除：在方块被拆时调用，区块卸载时不要调用。能量留在账户里，同种控制器凭保存的编号，或放回原来的位置，即可取回。
     * <p><b>JA:</b> 制御装置がなくなるときに呼ぶ。ブロックが壊れたときだけで、チャンクのアンロードでは呼ばない。エネルギーは口座に残る。
     * 同じ種類の制御装置が、保存した識別子か同じ位置で取り戻せる。
     */
    void release();

    /**
     * <p><b>EN:</b> Deletes the account and everything in it.
     * <p><b>ZH:</b> 删除账户及其中的全部能量。
     * <p><b>JA:</b> 口座と中身をすべて削除する。
     *
     * @return the EU that was lost with it
     */
    long dissolve();
}
