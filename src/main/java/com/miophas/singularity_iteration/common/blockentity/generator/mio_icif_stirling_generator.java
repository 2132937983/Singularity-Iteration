// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.api.energy.IRemoteSwitchable;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.common.energy.StirlingMachine;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.machine.IGeneratorBlock;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.energy.storage.IEUEnergyStorage;
import com.miophas.singularity_iteration.core.api.energy.grid.IEnergySource;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.miophas.singularity_iteration.core.runtime.energy.DemandEnergySource;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import com.miophas.singularity_iteration.common.energy.GeneratorOutput;
import com.miophas.singularity_iteration.common.energy.StirlingPhysics;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.api.energy.grid.DispatchClass;
import com.miophas.singularity_iteration.core.api.energy.grid.IGridDispatch;
import com.miophas.singularity_iteration.core.api.machine.IComparatorSource;
import com.miophas.singularity_iteration.core.runtime.ComparatorSignals;
import com.miophas.singularity_iteration.core.runtime.diagnostics.QuietFailures;
import com.miophas.singularity_iteration.core.runtime.processing.LostReceipt;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;
import java.util.function.Predicate;
import com.miophas.singularity_iteration.core.runtime.energy.ThermalOutput;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Independently authored from normal R102 HU/EU receipts. No predecessor implementation was inspected. */
public class mio_icif_stirling_generator extends AbstractHeatBlockEntity
        implements StirlingMachine, IComparatorSource, IGridDispatch, IRemoteSwitchable, IEnergySource, IGeneratorBlock, DemandEnergySource, BlockEntityCapabilities.HeatOwner, BlockEntityCapabilities.EnergyOwner {
    private final CustomEUEnergyStorage energy=new CustomEUEnergyStorage(200000,0,MAX_OUTPUT,CableTier.MV);
    /** Two MV packets a tick. */
    private static final long MAX_OUTPUT=256;
    private long lastFrame=Long.MIN_VALUE,frameHu,generatedFrame,uncertainHu;
    private long generatedAt=Long.MIN_VALUE,lastOutput;
    private boolean acquiring;
    private CompoundTag legacyHold=new CompoundTag();
    private String failure="";
    private final LostReceipt lost=new LostReceipt("stirling-heat-receipt","Stirling generator heat from a neighbour");   // 0.1.11.384
    public mio_icif_stirling_generator(BlockPos pos,BlockState state){
        super(mio_icif_block_entities.STIRLING_GENERATOR_ENTITY_TYPE.get(),pos,state,20000,1000,0,20,1000,0);
        energy.scexSetNetworkControlled(IndependentSiEnergy.controls(state));energy.setAsPowerSource(MAX_OUTPUT);
    }
    private void dirty(){setChanged();if(level!=null && !level.isClientSide)ContainerToTank.markUnsaved(this);}
    private boolean live(){
        if(!(level instanceof ServerLevel server) || !server.getServer().isSameThread() || isRemoved())return false;
        var chunk=server.getChunkSource().getChunkNow(worldPosition.getX()>>4,worldPosition.getZ()>>4);
        return chunk!=null && chunk.getBlockEntity(worldPosition,LevelChunk.EntityCreationType.CHECK)==this;
    }
    private void frame(){long now=level==null?0:level.getGameTime();if(lastFrame!=now){prevFrameHu=lastFrame==now-1?generatedFrame:0;lastFrame=now;frameHu=0;generatedFrame=0;}}
    /** 0.1.11.17: the heater and cooler (StirlingPhysics); rated flow 256 HU/t (about 154 EU/t at the design point). */
    public static final double RATED_HU=256;
    private final StirlingPhysics.Head head=new StirlingPhysics.Head(RATED_HU);
    private long prevFrameHu;
    public StirlingPhysics.Head head(){return head;}
    public static final double EU_PER_HU=0.6;   // 0.5 before 0.1.11.455
    /** EU per HU now: {@link #EU_PER_HU} at the design point, times the heater factor and the output multiplier. */
    public double ratio(){return EU_PER_HU*GeneratorOutput.multiplier(this)*head.factor();}
    /** The back face: a heat input face, and the only face without EU output (as before 0.1.10.9). */
    private Direction input(){return getBlockState().getValue(BlockStateProperties.FACING).getOpposite();}
    /** 0.1.10.9: the front face (the copper plate, toward the player at placement) takes heat too; it still outputs EU. */
    private Direction front(){return getBlockState().getValue(BlockStateProperties.FACING);}
    /** The heat input faces in the order they are asked: the back first (the old face), then the front. */
    private Direction[] heatFaces(){return new Direction[]{input(),front()};}
    private boolean heatFace(Direction side){return side==input() || side==front();}
    private IMioIcifCapabilities.IHeatStorage supplier(Direction side){
        if(!(level instanceof ServerLevel server))return null;
        var at=worldPosition.relative(side);
        if(server.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)==null)return null;
        return server.getCapability(IMioIcifCapabilities.HEAT_STORAGE_BLOCK,at,side.getOpposite());
    }
    /** EU for {@code hu} heat: {@link #EU_PER_HU}, times the output multiplier (0.1.8.4, config GeneratorOutput). */
    private EnergyAmount eu(long hu){
        return EnergyAmount.fromDouble(hu*ratio());
    }
    /** Whole HU whose EU fits into {@code room} at the current ratio (0.1.8.4). */
    private long huFor(EnergyAmount room){
        double r=ratio();
        return r<=0?0:(long)Math.floor(room.toDouble()/r);
    }
    private long availableHeat(){
        if(!live() || acquiring || uncertainHu!=0 || !legacyHold.isEmpty())return 0;
        frame();long limit=Math.max(0,1000-frameHu);long owned=Math.min(limit,heatStorage.getHeatStored());
        if(owned==limit)return owned;
        // 0.1.10.9: the back, then the front; a source seen at both faces is asked once
        long total=owned;IMioIcifCapabilities.IHeatStorage first=null;
        for(var side:heatFaces()){
            if(total>=limit||lost.paused(level))break;
            try{
                var source=supplier(side);if(source==null || source==this || source==first || !source.canExtractHeat())continue;
                if(first==null)first=source;
                long reply=source.extractHeat(limit-total,true);
                if(reply>=0 && reply<=limit-total)total+=reply;
            }catch(RuntimeException unavailable){QuietFailures.report("stirling-heat-pull","Stirling generator heat from a neighbour",unavailable);}
        }
        return total;
    }
    @Override public CustomEUEnergyStorage ownedEnergy(){return energy;}
    @Override public int outputFaces(){return 63 ^ (1 << input().get3DDataValue());}
    @Override public EnergyAmount potentialEnergy(){
        return energy.scexExactAmount().add(eu(availableHeat()).min(energy.scexExactAmount().roomBelow(energy.getCapacity())));
    }
    @Override public void prepareEnergy(EnergyAmount requested){
        if(!live() || acquiring || uncertainHu!=0 || !legacyHold.isEmpty())return;
        var balance=energy.scexExactAmount();if(requested.compareTo(balance)<=0)return;
        frame();var need=requested.subtract(balance).min(balance.roomBelow(energy.getCapacity()));
        // At most 1000 integer HU per frame.
        double ratio=ratio();
        long count=ratio<=0?0:(long)Math.min(1000,Math.ceil(need.toDouble()/ratio));
        count=Math.min(count,Math.max(0,1000-frameHu));
        count=Math.min(count,huFor(balance.roomBelow(energy.getCapacity())));
        if(count==0)return;
        count-=convertOwnedHeat(count);
        if(count==0||lost.paused(level))return;
        acquiring=true;
        try{
            // 0.1.10.9: the back first, then the front for what is still needed (one receipt at a time)
            IMioIcifCapabilities.IHeatStorage first=null;
            for(var side:heatFaces()){
                if(count<=0)break;
                var source=supplier(side);if(source==null || source==this || source==first || !source.canExtractHeat())continue;
                if(first==null)first=source;
                long proposed=source.extractHeat(count,true);if(proposed<=0 || proposed>count)continue;
                uncertainHu=proposed;dirty();
                long actual=source.extractHeat(proposed,false);
                if(actual<0 || actual>proposed){failure="Invalid external HU extraction receipt";lost.invalid(level,actual,proposed);return;}
                uncertainHu=0;credit(actual);failure="";dirty();
                count-=actual;
            }
        }catch(RuntimeException problem){failure=problem.getClass().getName();lost.report(level,problem);}
        finally{acquiring=false;if(uncertainHu!=0){uncertainHu=0;dirty();}}
    }
    private void credit(long hu){
        var value=eu(hu);
        energy.scexGenerateEnergy(value,false);   // room was reserved (huFor); only the last fraction of an EU can be rounded
        frameHu+=hu;generatedFrame+=hu;if(hu>0){generatedAt=level.getGameTime();lastOutput=Math.round(generatedFrame*ratio());}dirty();
    }
    /**
     * 把自身 HU 缓冲里的热量转成 EU（见 {@link #ratio}），上限同时受本帧预算、内部 EU 剩余空间与缓冲实有量约束。
     * @return 实际消耗的 HU
     */
    private long convertOwnedHeat(long maxHu){
        if(maxHu<=0)return 0;
        var room=energy.scexExactAmount().roomBelow(energy.getCapacity());
        if(room.isZero())return 0;
        long roomHu=huFor(room);
        long owned=Math.min(Math.min(maxHu,roomHu),heatStorage.getHeatStored());
        if(owned<=0)return 0;
        heatStorage.consumeHeatInternal(owned,false);credit(owned);return owned;
    }
    /**
     * IC2 {@code TileEntityConversionGenerator} 的行为：每 tick 主动把缓冲热量换成 EU 存进内部缓冲，
     * 不等电网索电（存储起来的 EU 由电网或线缆自行抽走）。高级斯特林同样是每 tick 主动转换，
     * 否则"热交换机推热 → 缓冲满 → 却永远不出电"。
     */
    private void selfConvert(){
        // 这里只消费【自身 HU 缓冲】里的热，与"对外抽热是否不确定（uncertainHu）"、旧存档残留（legacyHold）
        // 无关：这两者只应保守地限制【对外抽取】那条路径（availableHeat/prepareEnergy）。
        // 原先把它们也写进本方法的守卫，会让一台机器彻底停机，而且这两个标志随存档保存，
        // 玩家除了拆掉重放别无他法（缓存抽空也不会恢复）—— 现仅保留存活/事务中判定。
        if(!live() || acquiring)return;
        frame();convertOwnedHeat(Math.max(0,1000-frameHu));
    }
    public static void tick(Level level,BlockPos pos,BlockState state,mio_icif_stirling_generator m){
        ComparatorSignals.refresh(m);   // 0.1.11.13
        if(!m.live())return;m.frame();
        m.head.tick(level,pos,m.prevFrameHu,false);   // 0.1.11.17: the heat of the last tick sets the heater
        m.selfConvert();
        var actual=m.getBlockState();boolean active=m.isWorking();
        if(actual.getValue(StandardMachineBlock.ACTIVE)!=active)
            level.setBlock(pos,actual.setValue(StandardMachineBlock.ACTIVE,active),3);
    }
    @Override public void setLevel(Level level){super.setLevel(level);energy.setBlockContext(level,worldPosition);}
    @Override public void onLoad(){super.onLoad();IndependentSiEnergy.changed(this);}
    @Override public void setRemoved(){super.setRemoved();IndependentSiEnergy.changed(this);}
    @Override public void clearRemoved(){super.clearRemoved();IndependentSiEnergy.changed(this);}
    public CustomEUEnergyStorage getEnergyStorage(){return energy;}
    public IEUEnergyStorage getEnergyStorageCapability(Direction side){return side==input()?null:energy;}
    // 基类按构造参数 (capacity=20000, maxReceive=1000, maxExtract=0) 已给出正确语义：
    // 背面与正面（0.1.10.9 起）可被动接收 HU（≤1000/t、缓冲 20000），但任何设备都不能从它抽取热量。
    // 这里曾经用四个覆写把接收/抽取全部掐死，导致 getHeatStorageCapability 暴露的背面入口形同虚设
    // （注册处是侧面感知的 lambda，只有 input() 面会拿到它），同时让 availableHeat()/prepareEnergy()
    // 里"优先消耗自身缓冲"的分支永远空跑。现直接沿用基类实现。
    // 真正的"按需抽取"仍由 supplier(side)（先背面、后正面）在电网需要电力时执行，两条路径互补。
    public IMioIcifCapabilities.IHeatStorage getHeatStorageCapability(Direction side){return side==null?this:heatFace(side)?this:null;}
    public long getHeatBuffer(){return heatStorage.getHeatStored();}
    public long getEnergyStored(){return energy.getAmount();}
    public long getEnergyCapacity(){return energy.getCapacity();}
    public long getEnergyOutput(){return isWorking()?lastOutput:0;}
    public boolean isWorking(){return level!=null && generatedAt!=Long.MIN_VALUE && level.getGameTime()-generatedAt<=1;}
    public long getUncertainHeat(){return uncertainHu;}
    public boolean hasLegacyHold(){return !legacyHold.isEmpty();}
    public long extractPowerForConsumer(long request,boolean simulate){return live()?energy.extract(request,simulate):0;}
    // ABI retained; all actual grid traffic belongs to IndependentSiEnergy.
    @Override public double getOfferedEnergy(){return 0;}
    @Override public int getSourceTier(){return CableTier.MV.getTier();}
    /** 0.1.11.455: up to two packets a tick, for what it makes above 128 EU/t; the voltage stays as it was. */
    @Override public int getPacketCount(){return 2;}
    @Override public CableTier getCableTier(){return CableTier.MV;}
    @Override public boolean isBurning(){return isWorking();}
    @Override public int getBurnTime(){return 0;}
    @Override public int getMaxBurnTime(){return 0;}
    @Override public long getPowerOutput(){return getEnergyOutput();}   // the real output; it said 128 whenever it ran
    @Override public ItemStack getFuelSlotItem(){return ItemStack.EMPTY;}
    @Override public ItemStack getChargeSlotItem(){return ItemStack.EMPTY;}
    @Override public int getDefaultBurnTime(){return 0;}
    @Override public void setBurnTime(int ticks){}

    /** 0.1.11.475: the energy terminal can cut it from the grid, as every other generator. Its store fills, then it stops. */
    private boolean remoteOff;
    @Override public boolean isRemotelyDisabled() { return remoteOff; }
    @Override public void setRemotelyDisabled(boolean disabled) {
        if (remoteOff == disabled) return;
        remoteOff = disabled;
        setChanged();
        IndependentSiEnergy.conductorPortsChanged(this);
        IndependentSiEnergy.changed(this);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        remoteOff = s.opt("remote_disabled", remoteOff, false, StateIO.PLACE);
        CompoundTag tag = s.tag();
        if (s.saving()) {
            tag.putLong("Energy",energy.getAmount());tag.putLong("scex_energy_fraction",energy.scexSavedFraction());
            var saved=new CompoundTag();saved.putInt("version",1);saved.putLong("uncertain",uncertainHu);saved.putString("failure",failure);
            saved.put("legacy_hold",legacyHold.copy());tag.put("scex_stirling",saved);head.save(tag);
        }
        if (s.loading() && !s.receiving()) {
            energy.setEnergy(Math.max(0,tag.getLong("Energy")));energy.scexLoadFraction(tag.getLong("scex_energy_fraction"));
            legacyHold=new CompoundTag();uncertainHu=0;failure="";
            if(tag.contains("scex_stirling",Tag.TAG_COMPOUND)){
                var saved=tag.getCompound("scex_stirling");
                if(saved.getInt("version")==1){legacyHold=saved.getCompound("legacy_hold").copy();failure=saved.getString("failure");}
                else legacyHold.put("unknown_stirling_version",saved.copy());
            }else if(tag.contains("HeatBuffer") && tag.getLong("HeatBuffer")!=0)legacyHold.put("HeatBuffer",tag.get("HeatBuffer").copy());
            head.load(tag);
            acquiring=false;lastFrame=Long.MIN_VALUE;frameHu=0;generatedFrame=0;
        }
    }

    /** 0.1.10.22 (G3): burns fuel only while the grid takes its energy, so the merit order uses it after the must-run sources. */
    @Override
    public DispatchClass dispatchClass() { return DispatchClass.DISPATCHABLE; }

    /** 0.1.11.13: comparator by the share of the energy storage filled. */
    @Override
    public int comparatorSignal() {
        return IComparatorSource.fill(energy.getAmount(), energy.getCapacity());
    }

    /** The conversion is that at the rated heat; a colder or a crowded heater gives less. */
    @Override
    protected void specs(SpecSheet out) {
        out.voltage("spec.mio_icif.voltage_out", CableTier.MV);
        out.main("spec.mio_icif.output", energy.getMaxExtract(), SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        super.specs(out);
        out.words("spec.mio_icif.conversion", Component.translatable("spec.mio_icif.conversion.value", "1 HU",
            Quantity.exact(EU_PER_HU * GeneratorOutput.multiplier(this), 2) + " EU"), true);
        out.detail("spec.mio_icif.heat_rated", RATED_HU, SpecSheet.Unit.HU_PER_TICK);
        out.detail("spec.mio_icif.storage", energy.getCapacity(), SpecSheet.Unit.EU);
    }

    /** 0.1.11.446: a full store, no heat, or no demand (it takes heat out of a source only for the energy that is asked for). */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (remoteOff) out.add(MachineProblem.of(Cause.REMOTE_OFF));
        if (isWorking()) {
            explainHeater(out, head);
            return;
        }
        if (ratio() <= 0) return;   // off by the output multiplier
        if (huFor(energy.scexExactAmount().roomBelow(energy.getCapacity())) == 0) {
            out.add(MachineProblem.of(Cause.STORE_FULL).amount(energy.getAmount(), energy.getCapacity(), Unit.EU));
            return;
        }
        if (heatStorage.getHeatStored() > 0) return;
        for (Direction side : heatFaces()) {
            var source = supplier(side);
            if (legacyHold.isEmpty() && source != null && source.canExtractHeat() && source.extractHeat(1000, true) > 0) {
                out.add(MachineProblem.of(Cause.NO_TAKER).about(Explain.about("no_demand")));
                return;
            }
        }
        out.add(noHeat(this, this::heatFace));
    }

    /** No heat comes in: the source on an {@code open} side gives none, or there is no heat source beside {@code machine}. */
    public static MachineProblem noHeat(BlockEntity machine, Predicate<Direction> open) {
        for (Direction side : Direction.values()) {
            if (!open.test(side)) continue;
            var heat = ThermalOutput.neighbour(machine, side);
            // a machine that takes heat is no source
            if (heat != null && !heat.canReceiveHeat()) return MachineProblem.of(Cause.NO_HEAT).about(Explain.about("heat_source_idle"));
        }
        return MachineProblem.of(Cause.NO_HEAT).about(Explain.about("no_heat_source"));
    }

    /** The Stirling engines: under 0.6 of the temperature that its heat flow drives it to, a heater gives less than about 80 %. */
    public static void explainHeater(List<MachineProblem> out, StirlingPhysics.Head head) {
        if (head.share() <= 0.002) return;
        double target = StirlingPhysics.heaterTarget(head.cold(), head.share());
        if (head.hot() < target * 0.6) out.add(MachineProblem.of(Cause.WARMING).amount(head.hot(), target, Unit.CELSIUS));
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.load(head.share()).heat((head.hot() - 20) / 630);
    }

    /** 0.1.11.455: rated at the design point of the heater. */
    @Override public RunReport runReport() {
        return level == null ? null : energy.scexFlow().maker(level.getGameTime(), head.rated() * EU_PER_HU * GeneratorOutput.multiplier(this), -1);
    }
}
