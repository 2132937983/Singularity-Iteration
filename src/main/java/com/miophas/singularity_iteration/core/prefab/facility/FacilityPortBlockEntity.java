// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.prefab.facility;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.EnergyNodeProfile;
import com.miophas.singularity_iteration.core.api.energy.EnergyNodeRegistry;
import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.api.energy.EnergyPortPolicy;
import com.miophas.singularity_iteration.core.api.energy.IEnergyPacketSource;
import com.miophas.singularity_iteration.core.api.energy.facility.EnergyFacility;
import com.miophas.singularity_iteration.core.api.energy.facility.EnergyFacility;
import com.miophas.singularity_iteration.core.api.energy.facility.IFacilityPort;
import com.miophas.singularity_iteration.core.api.energy.facility.PortMode;
import com.miophas.singularity_iteration.core.api.energy.facility.PortReading;
import com.miophas.singularity_iteration.core.api.energy.grid.ILoadPriority;
import com.miophas.singularity_iteration.core.api.energy.grid.LoadPriority;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.lattice.ILatticeSubject;
import com.miophas.singularity_iteration.core.api.lattice.LatticeCategory;
import com.miophas.singularity_iteration.core.api.lattice.LatticeReport;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.prefab.component.EnergyComponent;
import com.miophas.singularity_iteration.core.prefab.component.EnergyComponentHost;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.runtime.energy.facility.EnergyFacilities;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> A port of a large building: the networks fill or drain the shared account through it (since 0.1.11.473). It works with
 * EU cables, packets and voltages as every machine does, and with FE cables. It holds no energy of its own. Register the block with
 * {@link EnergyNodeRegistry}: a {@code generator} profile gives before batteries do, a {@code storage} profile behaves as a
 * battery, a {@code consumer} profile is a load. Register the capabilities with
 * {@code CoreCapabilityRegistration.registerComponent}. It needs no ticker.
 * <p><b>ZH:</b> 大型建筑的端口，电网经它给共用账户充电或取电（0.1.11.473 起）。它和普通机器一样使用 EU 导线、电力包和电压，也能接 FE 线缆，
 * 自身不存能量。方块要用 {@link EnergyNodeRegistry} 登记：{@code generator} 先于电池供电，{@code storage} 表现为电池，{@code consumer} 是用电负载。
 * 能力用 {@code CoreCapabilityRegistration.registerComponent} 注册。不需要 ticker。
 * <p><b>JA:</b> 大型建造物のポート。電力網がここから共有口座へ入れ、引き出す（0.1.11.473 から）。普通の機械と同じく EU ケーブル、パケット、
 * 電圧で動き、FE ケーブルにもつながる。自分ではエネルギーを持たない。ブロックは {@link EnergyNodeRegistry} に登録する。{@code generator} は電池より
 * 先に送り、{@code storage} は電池として、{@code consumer} は負荷として動く。機能は {@code CoreCapabilityRegistration.registerComponent} で
 * 登録する。ticker は不要。
 */
public abstract class FacilityPortBlockEntity extends StatefulBlockEntity implements EnergyComponentHost, IEnergyPacketSource, IFacilityPort, ILoadPriority, ILatticeSubject {
    private final EnergyComponent energy;
    private PortMode mode;
    private EnergyPacketPolicy output;
    private long inputLimit;
    private LoadPriority priority = LoadPriority.NORMAL;
    private @Nullable UUID facility;
    private boolean unloading;

    /**
     * <p><b>EN:</b> {@code tier}: the highest voltage that may enter. {@code output}: packet size (the voltage) and packets per tick.
     * {@code inputLimit}: EU per tick that may enter.
     * <p><b>ZH:</b> {@code tier} 是允许进入的最高电压。{@code output} 是每包大小（即电压）和每 tick 包数。{@code inputLimit} 是每 tick 最多收进的 EU。
     * <p><b>JA:</b> {@code tier}：入ってよい最高電圧。{@code output}：パケットの大きさ（電圧）と 1 tick のパケット数。
     * {@code inputLimit}：1 tick に入れる EU。
     */
    protected FacilityPortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, PortMode mode, CableTier tier,
            EnergyPacketPolicy output, long inputLimit) {
        super(type, pos, state);
        this.mode = Objects.requireNonNull(mode);
        this.output = Objects.requireNonNull(output);
        this.inputLimit = Math.max(0, inputLimit);
        energy = new EnergyComponent(this, 0, 0, 0, tier, this::ports);
    }

    @Override public final EnergyComponent energyComponent() { return energy; }
    @Override public PortMode portMode() { return mode; }
    @Override public long outputLimit() { return output.maximumTransfer(); }
    @Override public long inputLimit() { return inputLimit; }
    @Override public EnergyPacketPolicy getEnergyPacketPolicy() { return output; }
    @Override public @Nullable UUID facilityId() { return facility; }
    @Override public void setFacilityId(@Nullable UUID id) { if (!Objects.equals(facility, id)) { facility = id; setChanged(); } }
    @Override public LoadPriority loadPriority() { return priority; }
    @Override public void setLoadPriority(LoadPriority priority) { this.priority = Objects.requireNonNull(priority); setChanged(); }

    @Override public LatticeCategory latticeCategory() { return LatticeCategory.ENERGY; }

    /**
     * <p><b>EN:</b> What the port says in the lattice: whether a building uses it, and how much goes through it (since 0.1.11.482).
     * <p><b>ZH:</b> 端口在晶格中的读数：有没有建筑在使用它，以及通过了多少电（0.1.11.482 起）。
     * <p><b>JA:</b> 格子でのポートの表示。建物が使っているか、どれだけ通っているか（0.1.11.482 から）。
     */
    @Override public void readLattice(LatticeReport report, ServerPlayer viewer) {
        EnergyFacility whole = null;
        if (facility != null) for (EnergyFacility f : EnergyFacilities.INSTANCE.all(viewer.serverLevel())) if (f.id().equals(facility)) whole = f;
        if (whole == null) { report.status(MachineStatus.OFF, Component.translatable(PORT + "alone")); return; }
        for (PortReading port : whole.readPorts()) {
            if (!port.position().equals(getBlockPos())) continue;
            boolean moves = port.delivered() > 0 || port.received() > 0;
            report.status(moves ? MachineStatus.RUNNING : MachineStatus.OFF, Component.translatable(PORT + (moves ? "moves" : "idle")));
            if (mode.gives()) report.row(Component.translatable(PORT + "sends"), flow(port.delivered(), port.outputLimit()), share(port.delivered(), port.outputLimit()));
            if (mode.takes()) report.row(Component.translatable(PORT + "takes"), flow(port.received(), port.inputLimit()), share(port.received(), port.inputLimit()));
        }
    }

    private static final String PORT = "lattice.mio_icif.port.";
    private static Component flow(double now, long most) { return Component.literal(String.format(Locale.ROOT, "%,.0f / %,d EU/t", now, most)); }
    private static double share(double now, long most) { return most > 0 ? now / most : -1; }

    /**
     * <p><b>EN:</b> Turns the port around or closes it.
     * <p><b>ZH:</b> 改变端口方向或关闭它。
     * <p><b>JA:</b> ポートの向きを変える、または閉じる。
     */
    public void setPortMode(PortMode mode) {
        if (this.mode == Objects.requireNonNull(mode)) return;
        this.mode = mode;
        facesChanged();
    }

    /**
     * <p><b>EN:</b> Changes voltage and packets of the output, for example for a stronger section of the building.
     * <p><b>ZH:</b> 改变输出的电压和包数，例如建筑扩建之后。
     * <p><b>JA:</b> 出力の電圧とパケット数を変える。建物を増設したときなど。
     */
    public void setOutput(EnergyPacketPolicy output) {
        if (this.output.equals(Objects.requireNonNull(output))) return;
        this.output = output;
        facesChanged();
    }

    /**
     * <p><b>EN:</b> Changes the EU per tick that may enter.
     * <p><b>ZH:</b> 改变每 tick 最多收进的 EU。
     * <p><b>JA:</b> 1 tick に入れる EU を変える。
     */
    public void setInputLimit(long eu) { inputLimit = Math.max(0, eu); setChanged(); }

    /**
     * <p><b>EN:</b> Call this after {@link #faces} would answer differently.
     * <p><b>ZH:</b> 当 {@link #faces} 的结果会改变时调用。
     * <p><b>JA:</b> {@link #faces} の答えが変わるときに呼ぶ。
     */
    protected final void facesChanged() {
        setChanged();
        if (level instanceof ServerLevel) EnergyFacilities.INSTANCE.facesChanged(this);
        energy.portsChanged();
    }

    /**
     * <p><b>EN:</b> The faces for a mode, as direction masks. By default every face works for IN and OUT. BOTH gives through the front
     * and takes through the other five, as a storage box does.
     * <p><b>ZH:</b> 某个模式下使用的面（方向位掩码）。默认 IN 和 OUT 使用全部六面，BOTH 从正面输出，其余五面输入，和储电箱一样。
     * <p><b>JA:</b> モードごとの面（方向のビット）。標準では IN と OUT は全六面。BOTH は蓄電箱と同じく正面から出し、残り五面から入れる。
     */
    protected EnergyPortPolicy faces(PortMode mode) {
        boolean generator = EnergyNodeRegistry.profile(BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock())) instanceof EnergyNodeProfile profile
            && profile.role() == EnergyNodeProfile.Role.GENERATOR;
        return switch (mode) {
            case CLOSED -> new EnergyPortPolicy(0, 0, generator);
            case IN -> new EnergyPortPolicy(63, 0, generator);
            case OUT -> new EnergyPortPolicy(0, 63, generator);
            case BOTH -> { int front = 1 << front().ordinal(); yield new EnergyPortPolicy(63 ^ front, front, generator); }
        };
    }

    private Direction front() {
        var state = getBlockState();
        return state.hasProperty(BlockStateProperties.FACING) ? state.getValue(BlockStateProperties.FACING)
            : state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.NORTH;
    }

    private EnergyPortPolicy ports() { return faces(mode); }

    /**
     * <p><b>EN:</b> The facility behind this port, or {@code null}. Server side.
     * <p><b>ZH:</b> 此端口背后的设施，没有则为 {@code null}。服务器端。
     * <p><b>JA:</b> このポートの施設。なければ {@code null}。サーバー側。
     */
    public @Nullable EnergyFacility facility() {
        return facility != null && level instanceof ServerLevel world ? MioIcifAPI.instance().getEnergyFacilities().find(world, facility) : null;
    }

    @Override public void setLevel(Level level) { super.setLevel(level); energy.setLevel(level); }

    @Override public void onLoad() {
        super.onLoad();
        unloading = false;
        energy.onLoad();
        if (level instanceof ServerLevel) EnergyFacilities.INSTANCE.resume(this);
    }

    @Override public void onChunkUnloaded() { unloading = true; super.onChunkUnloaded(); }

    @Override public void setRemoved() {
        if (level instanceof ServerLevel world && world.getServer().isSameThread()) EnergyFacilities.INSTANCE.suspend(this, !unloading);
        energy.setRemoved();
        super.setRemoved();
    }

    @Override public void clearRemoved() {
        super.clearRemoved();
        energy.clearRemoved();
        if (level instanceof ServerLevel world && world.getServer().isSameThread()) EnergyFacilities.INSTANCE.resume(this);
    }

    @Override protected void state(StateIO s) {
        super.state(s);
        facility = s.opt("facility", facility);
        mode = s.io("port_mode", mode);
        priority = s.opt("load_priority", priority, LoadPriority.NORMAL);
        long size = s.io("packet_size", output.packetSize());
        int count = s.io("packet_count", output.packetCount());
        if (s.loading() && size > 0) output = new EnergyPacketPolicy(size, Math.clamp(count, 0, EnergyPacketPolicy.MAX_PACKETS_PER_ROUND), output.partialPackets());
        inputLimit = Math.max(0, s.io("input_limit", inputLimit));
        // the store holds a loan of the account; only what an FE neighbour left open is the port's own
        s.part("energy_port", energy::saveOpenExchange, energy::loadOpenExchange);
    }
}
