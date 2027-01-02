// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.prefab.facility;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.facility.EnergyFacility;
import com.miophas.singularity_iteration.core.api.energy.facility.FacilitySpec;
import com.miophas.singularity_iteration.core.api.energy.facility.IFacilityPort;
import com.miophas.singularity_iteration.core.api.lattice.Certainty;
import com.miophas.singularity_iteration.core.api.lattice.ILatticeSubject;
import com.miophas.singularity_iteration.core.api.lattice.LatticeCategory;
import com.miophas.singularity_iteration.core.api.lattice.LatticeRelation;
import com.miophas.singularity_iteration.core.api.lattice.LatticeReport;
import com.miophas.singularity_iteration.core.api.lattice.LatticeTrend;
import com.miophas.singularity_iteration.core.api.lattice.LatticeZone;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.multiblock.mega.MegaPlan;
import com.miophas.singularity_iteration.core.api.multiblock.mega.MegaSite;
import com.miophas.singularity_iteration.core.api.multiblock.mega.ZoneReading;
import com.miophas.singularity_iteration.core.api.multiblock.mega.ZoneState;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.runtime.multiblock.SiteWatch;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> The controller of a large building: one account, one plan made of zones, and the ports in it (since 0.1.11.473). Call
 * {@link #serverTick} from the ticker of the block. It looks after the structure, connects the ports of every zone that is
 * whole, and disconnects them when the zone is damaged. Put the work of the building into {@link #work}. It forces no chunk to stay
 * loaded.
 * <p><b>ZH:</b> 大型建筑的控制器：一个账户、一张由分区组成的图纸和其中的端口（0.1.11.473 起）。在方块的 ticker 里调用 {@link #serverTick}。
 * 它检查结构，接入完好分区的端口，分区损坏时断开。建筑自己的工作写在 {@link #work} 里。它不会强制加载任何区块。
 * <p><b>JA:</b> 大型建造物の制御装置。口座一つ、区画から成る図面一枚、その中のポートを持つ（0.1.11.473 から）。ブロックの ticker から
 * {@link #serverTick} を呼ぶ。構造を見守り、そろった区画のポートをつなぎ、損傷したら外す。建物の仕事は {@link #work} に書く。
 * チャンクを強制的に読み込むことはない。
 */
public abstract class FacilityControllerBlockEntity extends StatefulBlockEntity implements ILatticeSubject {
    /** What the lattice view says of the structure; the trend of the blocks that stand tells when it will be whole. */
    private static final String SITE = "lattice.mio_icif.site.";
    private final LatticeTrend building = new LatticeTrend();
    private @Nullable UUID saved;
    private @Nullable EnergyFacility facility;
    private @Nullable MegaSite site;
    private @Nullable CompoundTag savedSite;
    private boolean unloading;

    protected FacilityControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    /**
     * <p><b>EN:</b> The kind of facility and the capacity that a new one starts with.
     * <p><b>ZH:</b> 设施种类，以及新设施的初始容量。
     * <p><b>JA:</b> 施設の種類と、新しい施設の最初の容量。
     */
    protected abstract FacilitySpec facilitySpec();

    /**
     * <p><b>EN:</b> The plan now. Return the same object while it does not change. A different object rebuilds the survey, that is how an
     * upgrade adds zones.
     * <p><b>ZH:</b> 当前图纸。没有变化时返回同一个对象。返回不同对象会重建检查，升级就是这样加入分区的。
     * <p><b>JA:</b> 現在の図面。変わらない間は同じオブジェクトを返す。別のオブジェクトを返すと確認をやり直す。増設はこの方法で区画を加える。
     */
    protected abstract MegaPlan plan();

    /**
     * <p><b>EN:</b> The work of one tick, after the structure was looked at: generate, consume, set the capacity.
     * <p><b>ZH:</b> 每 tick 的工作，在检查结构之后调用：发电、用电、设置容量。
     * <p><b>JA:</b> 構造の確認後に行う 1 tick の仕事。発電、消費、容量の設定など。
     */
    protected void work(ServerLevel level, EnergyFacility facility, MegaSite site) { }

    /**
     * <p><b>EN:</b> A zone was finished, damaged, repaired, unloaded or loaded again.
     * <p><b>ZH:</b> 有分区建成、损坏、修复、卸载或重新加载。
     * <p><b>JA:</b> 区画が完成、損傷、修理、アンロード、再読み込みのいずれかになった。
     */
    protected void zoneChanged(ServerLevel level, ZoneReading zone) { }

    /**
     * <p><b>EN:</b> The turn of the building. By default it follows the facing of the block. North is the plan as drawn.
     * <p><b>ZH:</b> 建筑的旋转。默认跟随方块朝向，朝北即图纸原样。
     * <p><b>JA:</b> 建物の回転。標準ではブロックの向きに従う。北向きが図面どおり。
     */
    protected Rotation rotation() {
        var state = getBlockState();
        var facing = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.getValue(BlockStateProperties.HORIZONTAL_FACING)
            : state.hasProperty(BlockStateProperties.FACING) ? state.getValue(BlockStateProperties.FACING) : Direction.NORTH;
        return switch (facing) { case EAST -> Rotation.CLOCKWISE_90; case SOUTH -> Rotation.CLOCKWISE_180; case WEST -> Rotation.COUNTERCLOCKWISE_90; default -> Rotation.NONE; };
    }

    /**
     * <p><b>EN:</b> The account, or {@code null} before the block is loaded and on the client.
     * <p><b>ZH:</b> 账户。方块加载之前以及客户端上为 {@code null}。
     * <p><b>JA:</b> 口座。ブロックの読み込み前とクライアントでは {@code null}。
     */
    public final @Nullable EnergyFacility facility() { return facility; }

    /**
     * <p><b>EN:</b> The structure, or {@code null} before the first tick and on the client.
     * <p><b>ZH:</b> 结构。第一个 tick 之前以及客户端上为 {@code null}。
     * <p><b>JA:</b> 構造。最初の tick の前とクライアントでは {@code null}。
     */
    public final @Nullable MegaSite site() { return site; }

    /**
     * <p><b>EN:</b> Call this once per tick on the server.
     * <p><b>ZH:</b> 服务器上每 tick 调用一次。
     * <p><b>JA:</b> サーバーで毎 tick 一回呼ぶ。
     */
    public final void serverTick() {
        if (!(level instanceof ServerLevel world) || facility == null) return;
        var plan = plan();
        var turn = rotation();
        if (site == null || site.rotation() != turn) {
            dropSite(world);
            site = new MegaSite(plan, getBlockPos(), turn);
            if (savedSite != null) { site.load(savedSite); savedSite = null; }
            SiteWatch.add(world, site);
        } else if (site.plan() != plan) {
            SiteWatch.remove(world, site);
            site.setPlan(plan);
            SiteWatch.add(world, site);
        }
        for (var zone : site.tick(world)) {
            setChanged();
            if (zone.state() == ZoneState.WHOLE || zone.state() == ZoneState.DAMAGED || zone.state() == ZoneState.BUILDING) ports(world, zone);
            zoneChanged(world, zone);
        }
        if (world.getGameTime() % 40 == 0 && !site.isWorking()) building.add(world.getGameTime(), standing());
        work(world, facility, site);
    }

    /** The blocks that stand in the zones somebody has begun. */
    private long standing() {
        long good = 0;
        for (var zone : site.zones()) good += zone.good();
        return good;
    }

    /**
     * <p><b>EN:</b> The name of a zone for the player (since 0.1.11.482). By default the translation of
     * {@code zone.<namespace>.<plan>.<zone>}, with a dot for every slash; without a translation the id.
     * <p><b>ZH:</b> 分区显示给玩家的名字（0.1.11.482 起）。默认取 {@code zone.<命名空间>.<图纸>.<分区>} 的翻译，斜杠写成点；没有翻译时显示 id。
     * <p><b>JA:</b> プレイヤーに見せる区画名（0.1.11.482 から）。標準では {@code zone.<名前空間>.<図面>.<区画>} の翻訳。スラッシュは点にする。翻訳がなければ id。
     */
    protected Component zoneName(String zone) {
        var id = site == null ? facilitySpec().type() : site.plan().id();
        return Component.translatableWithFallback("zone." + id.getNamespace() + "." + (id.getPath() + "." + zone).replace('/', '.'), zone);
    }

    @Override public LatticeCategory latticeCategory() { return LatticeCategory.STRUCTURE; }

    /**
     * <p><b>EN:</b> The structure, its zones, what is missing, the account and the ports (since 0.1.11.482). Override it to add what
     * your building does, and call {@code super} first.
     * <p><b>ZH:</b> 结构、分区、缺口、账户和端口（0.1.11.482 起）。重写时先调用 {@code super}，再加上建筑自己的内容。
     * <p><b>JA:</b> 構造・区画・不足・口座・ポート（0.1.11.482 から）。上書きするときは先に {@code super} を呼び、建物自身の内容を加える。
     */
    @Override public void readLattice(LatticeReport report, ServerPlayer viewer) {
        if (site == null || facility == null) { report.status(MachineStatus.OFF, Component.translatable(SITE + "checking")); return; }
        boolean works = site.isWorking(), away = false, hurt = false, looks = false;
        long good = 0, cells = 0;
        for (var zone : site.zones()) {
            var plan = site.plan().zone(zone.id());
            if (plan.optional() && zone.good() == 0 && !zone.finished() && zone.state() != ZoneState.AWAY) continue;   // nobody has begun it
            good += zone.good();
            cells += zone.cells();
            away |= zone.state() == ZoneState.AWAY;
            looks |= zone.state() == ZoneState.CHECKING;
            hurt |= zone.state() == ZoneState.DAMAGED;
            report.zone(LatticeZone.of(site, zone.id(), zoneName(zone.id())));
            boolean damaged = zone.state() == ZoneState.DAMAGED;
            if (!damaged && zone.state() != ZoneState.BUILDING) continue;
            var gaps = site.gaps(zone.id(), 1);
            report.finding(Certainty.CONFIRMED, damaged ? MachineProblem.Severity.FAULT : MachineProblem.Severity.WAIT,
                Component.translatable(SITE + (damaged ? "hurt" : "missing"), zoneName(zone.id()), String.format(Locale.ROOT, "%,d", zone.cells() - zone.good())),
                Component.translatable(SITE + (damaged ? "hurt.hint" : "missing.hint")), gaps.isEmpty() ? null : gaps.getFirst().position());
        }
        report.status(works ? MachineStatus.RUNNING : hurt ? MachineStatus.BLOCKED : MachineStatus.OFF,
            Component.translatable(SITE + (works ? "working" : hurt ? "damaged" : looks ? "checking" : away ? "away" : "building")));
        if (!works && cells > 0) {
            double left = building.secondsTo(cells);
            report.progress((double) good / cells, left);
            report.row(Component.translatable(SITE + "blocks"), Component.literal(String.format(Locale.ROOT, "%,d / %,d", good, cells)));
            if (left >= 0) report.forecast(Component.translatable(SITE + "whole"), left);
        }
        var flow = facility.average();
        long capacity = facility.capacity();
        if (capacity > 0) report.row(Component.translatable(SITE + "stored"), Component.literal(String.format(Locale.ROOT, "%,d EU", facility.stored())), (double) facility.stored() / capacity);
        if (flow.generated() > 0) report.row(Component.translatable(SITE + "made"), rate(flow.generated()));
        if (flow.consumed() > 0) report.row(Component.translatable(SITE + "used"), rate(flow.consumed()));
        if (flow.delivered() > 0) report.row(Component.translatable(SITE + "sent"), rate(flow.delivered()));
        if (flow.received() > 0) report.row(Component.translatable(SITE + "got"), rate(flow.received()));
        if (!report.inDepth()) return;
        for (var port : facility.readPorts()) {
            boolean gives = port.mode().gives();
            long most = gives ? port.outputLimit() : port.inputLimit();
            report.relation(new LatticeRelation(gives ? LatticeRelation.Kind.FEEDS : LatticeRelation.Kind.FED_BY, LatticeRelation.Medium.ENERGY, port.position(), Component.empty(),
                port.loaded() && most > 0 ? (gives ? port.delivered() : port.received()) / most : -1, false, List.of()));
        }
    }

    private static Component rate(double eu) { return Component.literal(String.format(Locale.ROOT, "%,.0f EU/t", eu)); }

    private void ports(ServerLevel world, ZoneReading zone) {
        boolean whole = zone.state() == ZoneState.WHOLE;
        for (var cell : site.plan().zone(zone.id()).ports()) {
            var at = site.toWorld(cell);
            if (!whole) { facility.disconnect(at); continue; }
            var chunk = world.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
            if (chunk != null && chunk.getBlockEntity(at, LevelChunk.EntityCreationType.IMMEDIATE) instanceof BlockEntity port && port instanceof IFacilityPort) facility.connect(port);
        }
    }

    private void dropSite(ServerLevel world) {
        if (site == null) return;
        SiteWatch.remove(world, site);
        savedSite = site.save();
        site = null;
    }

    @Override public void onLoad() {
        super.onLoad();
        unloading = false;
        claim();
    }

    private void claim() {
        if (!(level instanceof ServerLevel world) || !world.getServer().isSameThread()) return;
        facility = MioIcifAPI.instance().getEnergyFacilities().claim(this, saved, facilitySpec());
        if (!facility.id().equals(saved)) { saved = facility.id(); setChanged(); }
    }

    @Override public void onChunkUnloaded() { unloading = true; super.onChunkUnloaded(); }

    @Override public void setRemoved() {
        if (level instanceof ServerLevel world && world.getServer().isSameThread()) {
            dropSite(world);
            if (facility != null && !unloading) facility.release();
            facility = null;
        }
        super.setRemoved();
    }

    @Override protected void state(StateIO s) {
        super.state(s);
        saved = s.opt("facility", saved);
        s.part("site", () -> site != null ? site.save() : savedSite == null ? new CompoundTag() : savedSite, tag -> savedSite = tag);
    }
}
