// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;
import com.miophas.singularity_iteration.common.multiblock.StructureCheck;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_multiblock_validation_result;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_Block_Nuclear_Reactor_Generator;
import com.miophas.singularity_iteration.common.item.reactor.mio_icif_reactor;
import com.miophas.singularity_iteration.common.menu.generator.NuclearReactorGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.generator.FluidReactorMenu;
import com.miophas.singularity_iteration.core.api.reactor.IReactorController;
import com.miophas.singularity_iteration.core.api.reactor.IReactorAPI;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.energy.grid.IEnergyTile;
import com.miophas.singularity_iteration.core.runtime.heat.HeatStorage;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_multiblock_manager;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_fluid_reactor_validator;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.miophas.singularity_iteration.core.runtime.energy.DemandEnergySource;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.PlatformHeatStorage;
import com.miophas.singularity_iteration.core.runtime.reactor.ReactorCycle;
import com.miophas.singularity_iteration.common.reactor.ReactorInventory;
import com.miophas.singularity_iteration.core.runtime.reactor.FluidReactorCycle;
import com.miophas.singularity_iteration.core.runtime.reactor.SteamReactorCycle;
import com.miophas.singularity_iteration.core.runtime.reactor.ReactorAccidentLatch;
import com.miophas.singularity_iteration.common.Singularity_Iteration_Config;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.blockentity.producer.AbstractReactorCoolantInjector;
import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_reactor_chamber;
import com.miophas.singularity_iteration.common.energy.GeneratorOutput;
import com.miophas.singularity_iteration.common.energy.LoadFollowing;
import com.miophas.singularity_iteration.common.event.mio_icif_DamageTypes;
import com.miophas.singularity_iteration.common.item.component.ReactorLayout;
import com.miophas.singularity_iteration.common.reactor.ReactorBlastEffects;
import com.miophas.singularity_iteration.common.reactor.audit.ReactorBlackbox;
import com.miophas.singularity_iteration.common.reactor.audit.ReactorIncidents;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.common.util.RadiationProtectionUtil;
import com.miophas.singularity_iteration.common.util.RadiationShielding;
import com.miophas.singularity_iteration.core.api.advancement.MioAchievements;
import com.miophas.singularity_iteration.core.api.energy.IEnergyEmissionSource;
import com.miophas.singularity_iteration.core.api.machine.IComparatorSource;
import com.miophas.singularity_iteration.core.runtime.ComparatorSignals;
import com.miophas.singularity_iteration.core.runtime.reactor.GuardedReactorHeat;
import com.miophas.singularity_iteration.core.runtime.reactor.ReactorBlastProfile;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Containers;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;

/** Independently authored from R116/R117 finite reference behavior and SI public factory/save contracts. */
public class mio_icif_nuclear_reactor_generator extends AbstractGeneratorBlockEntity implements IReactorController,DemandEnergySource, IEnergyEmissionSource, BlockEntityCapabilities.ItemOwner, BlockEntityCapabilities.HeatOwner, BlockEntityCapabilities.FluidOwner {
    public static final int SLOT_COUNT=54,BASE_COLUMNS=3,MAX_COLUMNS=9,ROWS=6,HEAT_CAPACITY_BASE=10000,
        HEAT_CAPACITY_PER_CHAMBER=0,HEAT_MAX_RECEIVE=0,HEAT_MAX_EXTRACT=1000,HEAT_BASE_TEMP=20,HEAT_MAX_TEMP=5000;
    public static final float HEAT_LOSS_FACTOR=0;
    /**
     * 0.1.10.38: the reactor sends up to MAX_PACKETS IV packets (8192 EU, the packet of its energy profile) per tick, so an output
     * above 8192 EU/t (feed rate, output multiplier, big layouts) reaches the grid instead of being lost while the fuel burns. Each
     * packet stays at IV voltage, so IV cables and machines are as safe as before. MAX_EXTRACT is the per-tick budget.
     * <p>0.1.11.88: the budget is the capacity (1,000,000 EU/t; it was 64 IV packets, 524,288 EU/t). 64 packets is the engine's
     * limit per source, so an output above IV_CEILING goes out in LuV packets (REACTOR_PACKET_HIGH, 31 of them cover the
     * budget): {@link #getSourceTier} follows the output, as the kinetic generators do (a dynamic-tier generator in
     * BuiltinEnergyProfiles). A reactor at or below 524,288 EU/t still sends IV packets only.
     */
    public static final long REACTOR_PACKET=8192,REACTOR_PACKET_HIGH=32768;
    public static final int MAX_PACKETS=64;
    /** 0.1.11.88: the most the reactor sends in IV packets in one tick (64 x 8,192 EU); above it the packets are LuV. */
    public static final long IV_CEILING=REACTOR_PACKET*MAX_PACKETS;
    public static final long ENERGY_GENERATION_RATE=0,ENERGY_CAPACITY=1000000,MAX_RECEIVE=0,MAX_EXTRACT=ENERGY_CAPACITY;
    /** 0.1.10.38: a saved rate above this is corrupt (it was 8192, which held every reactor that ran faster after a reload). */
    private static final long MAX_SAVED_RATE=Integer.MAX_VALUE;
    private final PlatformHeatStorage heat=new PlatformHeatStorage(10000,0,1000,20,5000,0);
    private final GuardedReactorHeat heatPort=new GuardedReactorHeat(heat,this::operational);
    private final mio_icif_fluid_reactor_handler fluid=new mio_icif_fluid_reactor_handler(this::fluidAvailable,this::dirty);
    // 0.1.11.4: the liquid cooling of the generator-mode reactor (coolant piped into the reactor itself) is removed.
    private mio_icif_multiblock_manager<mio_icif_fluid_reactor_validator> structure;
    private mio_icif_reactor_mode mode=mio_icif_reactor_mode.GENERATOR;
    private int cycleRemaining=19,lastHeat;
    /** IC2 的 HeatEffectModifier：每循环重置为 1，再由隔板累乘（ItemReactorPlating.processChamber），
     *  在 explode() 里作为 boomMod 之外的第二重减免，并放大高温阶段效应的触发概率与伤害。 */
    private float hem=1.0F;
    private EnergyAmount rate=EnergyAmount.ZERO,frameUsed=EnergyAmount.ZERO;
    private long frameAt=Long.MIN_VALUE;
    /**
     * 0.1.11.475: what the grid took of the last cycle. {@code credited}: EU that went into the store in this cycle; {@code stockAt}:
     * the store at its start. {@code following}: the network is in the smart order, so the reactor keeps what is left of a cycle in
     * its store and burns no more feeds than that store and the grid can take ({@code feeds}; 0 while it rests). See {@link LoadFollowing}.
     */
    private double credited,stockAt=-1,madeLast,tookLast,perFeed;
    private boolean following;
    private int feeds=1;
    private long ranAt=Long.MIN_VALUE;
    /** A pause shorter than this does not darken the block: the lamp and the sound would go on and off with every cycle. */
    private static final int LINGER=100;
    private boolean ready,cycleVerified;
    private ReactorAccidentLatch accident=new ReactorAccidentLatch();
    private static final String LEGACY_ACCIDENT_FAILURE="Reactor heat reached capacity; accident integration pending";
    private CompoundTag hold=new CompoundTag();
    private String failure="";
    private final IItemHandler automation=new Automation();
    // 0.1.10.12 accident audit: the flight recorder of the last 40 cycles (memory only), the incident of a
    // pending accident, and the player who placed the reactor
    private final ReactorBlackbox blackbox=new ReactorBlackbox();
    private int incidentId;
    /** A meltdown with the explosions off in the config was logged (until the hull is below 90 % again). */
    private boolean containedLogged;
    @org.jetbrains.annotations.Nullable private UUID auditOwner;
    private String auditOwnerName="";
    public ReactorBlackbox blackbox(){return blackbox;}
    public void setAuditOwner(Player player){auditOwner=player.getUUID();auditOwnerName=player.getGameProfile().getName();dirty();}
    public mio_icif_nuclear_reactor_generator(BlockPos pos,BlockState state){this(pos,state,mio_icif_block_entities.NUCLEAR_REACTOR_GENERATOR_ENTITY_TYPE.get());}
    public mio_icif_nuclear_reactor_generator(BlockPos pos,BlockState state,BlockEntityType<?> type){
        super(pos,state,type,SlotLayout.builder().extra(54).build(),0,ENERGY_CAPACITY,0,MAX_EXTRACT,CableTier.EV);
        setAsPowerSource(REACTOR_PACKET);
        energyStorage.setOutputEnabled(false);
    }
    @Override protected MachineItemHandler createItemHandler(SlotLayout layout){return new ReactorItems(layout);}
    private final class ReactorItems extends MachineItemHandler {
        ReactorItems(SlotLayout layout){super(layout);}
        NonNullList<ItemStack> contents(){return stacks;}
        @Override public int getSlotLimit(int slot){return 1;}
        @Override public boolean isItemValid(int slot,ItemStack stack){return slot>=0&&slot<54&&slot%9<getAvailableColumns()&&(stack.isEmpty()||(stack.getItem() instanceof mio_icif_reactor&&acceptsInFluidMode(stack)));}
        @Override protected void onContentsChanged(int slot){dirty();}
    }
    private boolean live(){
        if(!(level instanceof ServerLevel server)||!server.getServer().isSameThread()||isRemoved())return false;
        var chunk=server.getChunkSource().getChunkNow(worldPosition.getX()>>4,worldPosition.getZ()>>4);
        return chunk!=null&&chunk.getBlockState(worldPosition).is(getBlockState().getBlock())
            &&chunk.getBlockEntity(worldPosition,LevelChunk.EntityCreationType.CHECK)==this;
    }
    private void dirty(){setChanged();if(level!=null&&!level.isClientSide)ContainerToTank.markUnsaved(this);}
    private boolean operational(){return live()&&ready&&hold.isEmpty()&&accident.mayOperateOrExport();}
    private boolean exportAllowed(){return operational()&&cycleVerified&&mode==mio_icif_reactor_mode.GENERATOR&&!steamMode();}
    // ---- 0.1.10.36: steam reactor hooks (mio_icif_steam_reactor); the electric reactor keeps these defaults
    /** A steam reactor: no EU, no 5x5x5 fluid structure, steam vents make steam ({@link SteamReactorCycle}). */
    protected boolean steamMode(){return false;}
    /** True for a steam reactor (its chambers are steam chambers). */
    public boolean isSteamReactor(){return steamMode();}
    /** Water for the steam of this cycle (mB). */
    protected int steamWater(){return 0;}
    /** Free room of the steam tank (mB). */
    protected int steamRoom(){return 0;}
    /** Commits the tanks of a committed cycle. */
    protected void commitSteam(int waterUsed,int steamMade){}
    /** The fluid handler of a steam reactor (water in, steam out). */
    protected @org.jetbrains.annotations.Nullable IFluidHandler steamFluids(){return null;}
    /** GUI fluid kinds (0 coolant, 1 water, 2 water and steam; -1 empty) and capacities. */
    public int inputFluidKind(){return fluid.getInputCoolantOrdinal();}
    public int outputFluidKind(){return fluid.getOutputCoolantOrdinal();}
    public int inputFluidCapacity(){return fluid.getInputCapacity();}
    public int outputFluidCapacity(){return fluid.getOutputCapacity();}
    /** HU (fluid reactor) or mB of steam (steam reactor) of the last cycle, for the GUI. */
    public int fluidOutputRate(){return fluid.getEmitHeat();}
    private void syncOutputGate(){energyStorage.setOutputEnabled(exportAllowed());}
    private void closeAccess(){ready=false;cycleVerified=false;rate=EnergyAmount.ZERO;lastHeat=0;frameUsed=EnergyAmount.ZERO;energyStorage.setOutputEnabled(false);}
    private String accidentFailure(){return "Reactor accident "+accident.state().name().toLowerCase(Locale.ROOT)
        +": "+(accident.trigger().effect()==ReactorAccidentLatch.Effect.LOCAL_MACHINE?"local machine":"nuclear terrain");}
    public boolean hasReactorAccident(){return !accident.mayOperateOrExport();}
    /** IC2 IReactor#getHeatEffectModifier。 */
    /** Feed / burn rate multiplier, 1x..16x (see {@link #excessHeat}). */
    public static final int MIN_FEED=1,MAX_FEED=16;
    private int feedRate=1;
    public int getFeedRate(){return feedRate;}
    public void setFeedRate(int value){int v=Math.max(MIN_FEED,Math.min(MAX_FEED,value));if(v!=feedRate){feedRate=v;dirty();}}
    /** Total heat factor at a feed rate: n^1.6 (1x -> 1, 2x -> 3.0, 4x -> 9.2, 8x -> 27.9, 16x -> 84.4), EU stays n. */
    public static double heatFactor(int n){return Math.pow(Math.max(1,n),1.6);}
    /** Heat added to the hull on top of n normal cycles so total fuel heat follows {@link #heatFactor}. */
    public static long excessHeat(long generatedOverFeeds,int n){
        if(n<=1||generatedOverFeeds<=0)return 0;
        return Math.round(generatedOverFeeds/(double)n*(heatFactor(n)-n));
    }
    public float getHeatEffectModifier(){return hem;}
    /** IC2 IReactor#setHeatEffectModifier；每循环开始时重置为 1。 */
    public void setHeatEffectModifier(float value){hem=value>0?value:0;}
    public String getAccidentState(){return accident.state().name();}
    private void updateActive(){
        if(!live())return;
        var server=(ServerLevel)level;
        var chunk=server.getChunkSource().getChunkNow(worldPosition.getX()>>4,worldPosition.getZ()>>4);
        if(chunk==null||chunk.getBlockEntity(worldPosition,LevelChunk.EntityCreationType.CHECK)!=this)return;
        var current=chunk.getBlockState(worldPosition);boolean running=operational()&&cycleVerified&&(isRunning()||resting()&&ranAt!=Long.MIN_VALUE&&level.getGameTime()-ranAt<LINGER);
        if(current.hasProperty(mio_icif_Block_Nuclear_Reactor_Generator.ACTIVE)
            &&current.getValue(mio_icif_Block_Nuclear_Reactor_Generator.ACTIVE)!=running){
            server.setBlock(worldPosition,current.setValue(mio_icif_Block_Nuclear_Reactor_Generator.ACTIVE,running),3);
            if(running)MioAchievements
                .at(server, worldPosition, "clean_energy", "reactor_started");
        }
    }
    private void frame(){long now=level.getGameTime();if(frameAt!=now){frameAt=now;frameUsed=EnergyAmount.ZERO;}}
    /**
     * 0.1.11.21: SCRAM. A tripped reactor runs no fuel (as with no redstone signal) until it is reset: by the button, or by
     * a redstone signal that comes back on, and only while the hull is below the setpoint. The setpoint (30 to 100 %,
     * 100 = off) trips it at the start of a cycle whose hull heat has reached it.
     */
    private boolean tripped,lastSignal;
    private int scramSetpoint=100;
    public static final int MIN_SETPOINT=30,MAX_SETPOINT=100;
    public boolean isTripped(){return tripped;}
    public int getScramSetpoint(){return scramSetpoint;}
    public void setScramSetpoint(int percent){int v=Math.max(MIN_SETPOINT,Math.min(MAX_SETPOINT,percent));if(v!=scramSetpoint){scramSetpoint=v;dirty();}}
    /** The feed only where the window has it: not in fluid mode and not in a steam reactor. */
    @Override protected void settings(SettingSheet out){
        super.settings(out);
        if(!steamMode()&&!isFluidMode())out.number("setting.mio_icif.fission_feed",feedRate,MIN_FEED,MIN_FEED,MAX_FEED,v->setFeedRate((int)v),v->Component.literal("x"+v));
        out.number("setting.mio_icif.scram_setpoint",scramSetpoint,MAX_SETPOINT,MIN_SETPOINT,MAX_SETPOINT,v->setScramSetpoint((int)v),
            v->v>=MAX_SETPOINT?Component.translatable("gui.mio_icif.reactor.control.setpoint_off"):Component.literal(v+"%"));
    }
    public void scram(){if(!tripped){tripped=true;lastSignal=true;dirty();}}
    private boolean belowSetpoint(){long max=heat.getMaxHeatStored();return scramSetpoint>=MAX_SETPOINT||max<=0||heat.getHeatStored()*100<max*scramSetpoint;}
    /** Resets a trip when the hull is below the setpoint; true when the reactor may run again. */
    public boolean resetTrip(){if(tripped&&belowSetpoint()){tripped=false;dirty();}return !tripped;}
    private void scramTick(){
        if(!tripped)return;
        boolean signal=signal();
        if(signal&&!lastSignal)resetTrip();   // a redstone signal coming back on resets the trip
        lastSignal=signal;
    }
    private void scramCheck(){if(!tripped&&scramSetpoint<MAX_SETPOINT&&!belowSetpoint()){tripped=true;lastSignal=true;dirty();}}

    // ---- 0.1.11.21: the heat balance of the last cycle and the record of the last 60 cycles (the control-room screen)
    public static final int RECORD=60;
    private final int[] hullRecord=new int[RECORD],euRecord=new int[RECORD];
    private int recordHead;
    private long balanceGenerated,balanceEmitted,balanceHull;
    private final int[] hottest={-1,-1,-1},hottestShare=new int[3];
    public long getBalanceGenerated(){return balanceGenerated;}
    public long getBalanceEmitted(){return balanceEmitted;}
    public long getBalanceHull(){return balanceHull;}
    public int hottestSlot(int i){return hottest[i];}
    public int hottestShare(int i){return hottestShare[i];}
    /** Hull heat (per mille of the maximum) and EU/t of the {@code i}-th cycle counted from the oldest. */
    public int hullRecord(int i){return hullRecord[(recordHead+i)%RECORD];}
    public int euRecord(int i){return euRecord[(recordHead+i)%RECORD];}
    public int getCycleRemaining(){return cycleRemaining;}
    private void record(long generated,long emitted,long hullBefore,long hullAfter,long max,ReactorCycle.Part[] parts,int columns,double eu){
        balanceGenerated=generated;balanceEmitted=emitted;balanceHull=hullAfter-hullBefore;
        hullRecord[recordHead]=max>0?(int)Math.min(1000,hullAfter*1000/max):0;
        euRecord[recordHead]=(int)Math.min(Integer.MAX_VALUE,Math.round(eu));
        recordHead=(recordHead+1)%RECORD;
        Arrays.fill(hottest,-1);Arrays.fill(hottestShare,0);
        for(int i=0;i<54;i++){
            var p=parts[i];if(p==null||i%9>=columns||!p.profile().storesHeat()||p.profile().capacity()<=0)continue;
            int share=(int)Math.min(1000,(long)p.stored()*1000/p.profile().capacity());
            for(int k=0;k<3;k++)if(hottest[k]<0||share>hottestShare[k]){
                for(int m=2;m>k;m--){hottest[m]=hottest[m-1];hottestShare[m]=hottestShare[m-1];}
                hottest[k]=i;hottestShare[k]=share;break;
            }
        }
    }

    /** 0.1.11.446: the remote switch stops the reaction too; before, it only cut the cable and the rods burned on for nothing. */
    private boolean resting(){return feeds==0;}
    private boolean enabled(){return !resting()&&allowed();}
    /** What the player says: the trip, the remote switch and the signal. */
    private boolean allowed(){return !tripped&&!isRemotelyDisabled()&&signal();}
    /** At the start of a cycle: the books of the last one, and how many feeds this one has. */
    private void follow(){
        double stock=energyStorage.scexExactAmount().toDouble();
        boolean known=stockAt>=0;
        tookLast=known?Math.max(0,stockAt+credited-stock):0;
        madeLast=known&&cycleVerified?20*rate.toDouble():0;
        if(!rate.isZero()){perFeed=20*rate.toDouble()/Math.max(1,feeds);ranAt=level.getGameTime();}
        credited=0;stockAt=stock;
        following=mode==mio_icif_reactor_mode.GENERATOR&&!steamMode()&&LoadFollowing.asked(level,List.of(worldPosition));
        feeds=following&&allowed()?LoadFollowing.feeds(feeds,feedRate,perFeed,stock,ENERGY_CAPACITY,tookLast):feedRate;
    }
    /** On a network that it follows, what nobody took in this tick stays in the store. */
    private void keep(){
        if(!following)return;
        var left=allowance().min(energyStorage.scexExactAmount().roomBelow(ENERGY_CAPACITY));
        if(!left.isZero())credit(left);
    }
    private void credit(EnergyAmount amount){
        var accepted=energyStorage.scexGenerateEnergy(amount,false);
        frameUsed=frameUsed.add(accepted);credited+=accepted.toDouble();
        if(!accepted.isZero())dirty();
    }
    /** 0.1.11.475: a reactor that holds back for the grid can give its full feed. */
    @Override public double availableOutput(){return following&&feeds<feedRate?perFeed*feedRate/20:rate.toDouble();}
    /** Amber while it rests: a full store is what it waits with, not a blocked output. */
    @Override public MachineStatus machineStatus(){return resting()?MachineStatus.NO_POWER:super.machineStatus();}
    /** A redstone signal on the reactor, a chamber or a redstone port. */
    private boolean signal(){
        if(level.hasNeighborSignal(worldPosition))return true;
        for(Direction side:Direction.values()){
            var at=worldPosition.relative(side);if(isChamber(at)&&level.hasNeighborSignal(at))return true;
        }
        if(structure!=null&&structure.isValid())for(var at:structure.getRedstonePorts())if(level.hasNeighborSignal(at))return true;
        return false;
    }
    public boolean isLiveReactor(){return live();}
    private boolean isChamber(BlockPos at){
        if(!(level instanceof ServerLevel w)||!w.getServer().isSameThread())return false;
        var c=w.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
        return c!=null&&c.getBlockEntity(at,LevelChunk.EntityCreationType.CHECK) instanceof mio_icif_reactor_chamber chamber&&chamber.getConnectedReactor()==this;
    }
    /** Coolant injectors serving this reactor: next to it or to one of its chambers (see {@link com.miophas.singularity_iteration.common.blockentity.producer.AbstractReactorCoolantInjector#reactor()}). */
    public List<AbstractReactorCoolantInjector> coolantInjectors(){
        var out=new ArrayList<AbstractReactorCoolantInjector>();
        for(var contact:electricalContactPositions())for(var side:Direction.values()){
            var at=contact.relative(side);
            if(level.isLoaded(at)&&level.getBlockEntity(at) instanceof AbstractReactorCoolantInjector injector&&!out.contains(injector)&&injector.reactor()==this)out.add(injector);
        }
        return out;
    }
    public List<BlockPos> electricalContactPositions(){
        if(!live())return List.of();var out=new ArrayList<BlockPos>();out.add(worldPosition);
        for(var side:Direction.values()){var at=worldPosition.relative(side);if(isChamber(at))out.add(at);}return List.copyOf(out);
    }
    private boolean fluidAvailable(){return operational()&&mode==mio_icif_reactor_mode.FLUID&&isValidFluidReactorStructure();}
    /** Why the last check of the 5x5x5 fluid structure failed (null: it did not, or there was no check yet). */
    @org.jetbrains.annotations.Nullable private mio_icif_multiblock_validation_result structureFailure;
    /**
     * 0.1.11.446: for a hatch or a fluid port that no fluid reactor serves: the wrong block of the structure. The reactor itself
     * does not say it, because without the structure it is a complete electric reactor.
     */
    public MachineProblem structureProblem(){return StructureCheck.of(structureFailure);}
    /** True when a slot of the reactor holds a part of this kind (a fuel rod only while it has fuel). */
    protected final boolean holds(ReactorCycle.Kind kind){
        int columns=getAvailableColumns();
        for(int i=0;i<SLOT_COUNT;i++){
            if(i%9>=columns)continue;
            try{
                var part=ReactorInventory.read(itemHandler.getStackInSlot(i));
                if(part!=null&&part.profile().kind()==kind&&(kind!=ReactorCycle.Kind.FUEL||part.remaining()>0))return true;
            }catch(IllegalArgumentException unreadable){/* the cycle stops on it and the status says so */}
        }
        return false;
    }
    /** {@link #statusCode}, then what the cycle lacks: fuel; in fluid mode also cold coolant and room for the hot coolant. */
    @Override protected void explainSource(List<MachineProblem> out){
        int status=statusCode();
        if(status==STATUS_OFF)out.add(MachineProblem.of(Cause.REDSTONE_WAIT));
        else if(status!=STATUS_OK){
            var stop=MachineProblem.of(Cause.TRIPPED).about(Component.translatable(statusKey(status)));
            // above the setpoint a reset does nothing yet: show the heat and the setpoint
            if(status==STATUS_TRIPPED&&!belowSetpoint())stop=stop.amount(heat.getHeatStored(),heat.getMaxHeatStored()*scramSetpoint/100.0,Unit.HU);
            out.add(stop);
            if(status!=STATUS_TRIPPED)return;
        }
        if(!holds(ReactorCycle.Kind.FUEL)){out.add(MachineProblem.of(Cause.NO_FUEL).about(Explain.about("fuel_rod")));return;}
        if(!isFluidMode()){
            // 0.1.11.475: the rods burn whether somebody takes the energy or not: say what happens to the rest
            if(following)out.removeIf(p->p.cause()==Cause.STORE_FULL);
            if(following&&feeds<feedRate)out.add(MachineProblem.of(Cause.FOLLOWING).about(feedRate==1?Component.empty():Component.translatable("setting.mio_icif.fission_feed").append(" "+feeds+" / "+feedRate)));
            else if(!rate.isZero()&&madeLast-tookLast>Math.max(20,0.02*madeLast))out.add(MachineProblem.of(Cause.SURPLUS).amount(tookLast/20,madeLast/20,Unit.EU_PER_TICK));
            return;
        }
        out.removeIf(p->p.cause()==Cause.STORE_FULL);   // it makes hot coolant, not EU
        if(!fluid.isOutputCompatible())out.add(MachineProblem.of(Cause.WRONG_FLUID).about(fluid.getOutputTank().getFluid().getHoverName()));
        else if(fluid.getOutputFluidAmount()>=fluid.getOutputCapacity())out.add(Explain.tankFull(fluid.getOutputTank()));
        if(fluid.getInputFluidAmount()<=0)out.add(MachineProblem.of(Cause.NO_FLUID).about(Explain.name(mio_icif_fluid_reactor_handler.COOLANT.cold())));
    }
    private void refreshStructure(){
        if(steamMode())return;   // 0.1.10.36: a steam reactor has no 5x5x5 structure
        var validator=new mio_icif_fluid_reactor_validator();var checked=validator.validate(level,worldPosition);boolean valid=checked.isValid();
        structureFailure=valid?null:checked;
        if(structure!=null&&structure.isValid()){
            if(!valid)structure.invalidateStructure(level);
        }else if(valid){new mio_icif_multiblock_manager<>(worldPosition,validator).tryForm(level);}
        else if(mode==mio_icif_reactor_mode.FLUID)setReactorMode(mio_icif_reactor_mode.GENERATOR);
    }
    public static void tick(Level world,BlockPos pos,BlockState state,mio_icif_nuclear_reactor_generator m){
        ComparatorSignals.refresh(m);   // 0.1.11.13
        if(!m.live())return;m.ready=true;
        if(!m.operational()){m.dispatchAccident();if(m.live()){m.syncOutputGate();m.updateActive();}return;}
        m.frame();
        m.scramTick();   // 0.1.11.21
        if(!m.operational())return;
        if(m.fluidAvailable())m.fluid.processContainers();
        if(!m.operational())return;
        if(--m.cycleRemaining<0){m.cycleRemaining=19;m.dropUnfittingComponents();if(!m.operational())return;m.operate();}
        if(!m.live())return;
        m.syncOutputGate();m.keep();m.updateActive();
        if(m.live())m.dirty();
    }
    /**
     * 对齐 IC2 {@code dropAllUnfittingStuff()}：每个循环开始时弹出所有不再适用的元件，
     * 包括非反应堆元件，以及落在当前可用列数之外的槽位物品（IC2 里这些槽位会被直接清空并丢出）。
     */
    private void dropUnfittingComponents(){
        if(!live())return;
        int columns=getAvailableColumns();
        for(int i=0;i<54;i++){
            ItemStack stack=itemHandler.getStackInSlot(i);if(stack.isEmpty())continue;
            // IC2 dropAllUnfittingStuff() 用的是 isUsefulItem(stack, false)：只按"是否反应堆元件 / 是否落在可用列内"
            // 判定，不会因为"流体模式 + 冷却单元已吸热"就把元件丢出反应堆——那只是插入时(isUsefulItem(stack,true))
            // 才拒绝的条件。原先这里复用了插入判定，导致流体反应堆每循环把已吸热的冷却单元弹回世界。
            if(i%9<columns&&(stack.getItem() instanceof mio_icif_reactor||ReactorInventory.staysInReactor(stack)))continue;
            itemHandler.setStackInSlot(i,ItemStack.EMPTY);
            dropOutside(stack);
            blackbox.dropped(1);   // 0.1.10.12: a lost chamber column throws its components out
        }
    }
    /**
     * 0.1.10.38: drops a stack that left the reactor (a lost chamber column) at a free neighbouring position (the face of the
     * removed chamber, usually), not inside the reactor block, where a reactor walled in by chambers lost it. Inventory
     * contents, so it drops whatever doTileDrops says (as a container's contents do).
     */
    private void dropOutside(ItemStack stack){
        BlockPos at=worldPosition;
        for(Direction side:Direction.values()){
            BlockPos p=worldPosition.relative(side);
            if(level.isLoaded(p)&&level.getBlockState(p).getCollisionShape(level,p).isEmpty()){at=p;break;}
        }
        Containers.dropItemStack(level,at.getX()+0.5,at.getY()+0.5,at.getZ()+0.5,stack);
    }
    /** The saved EU/t of a reactor; IllegalArgumentException when it is negative or above MAX_SAVED_RATE. */
    private static EnergyAmount savedRate(CompoundTag own){
        var saved=new EnergyAmount(own.getLong("rate"),own.getLong("rate_fraction"));
        if(saved.whole()>MAX_SAVED_RATE)throw new IllegalArgumentException("Invalid saved rate");
        return saved;
    }
    /** 对齐 IC2 {@code isUsefulItem(stack,true)}：流体模式拒绝已经吸过热的冷却单元，其余一律放行。 */
    private boolean acceptsInFluidMode(ItemStack stack){
        if(mode!=mio_icif_reactor_mode.FLUID)return true;
        try{
            var part=ReactorInventory.read(stack);
            return part==null||part.profile().kind()!=ReactorCycle.Kind.CELL||part.stored()<=0;
        }catch(IllegalArgumentException error){return true;}
    }
    private void operate(){
        if(!operational())return;
        follow();
        rate=EnergyAmount.ZERO;lastHeat=0;hem=1.0F;cycleVerified=false;syncOutputGate();
        scramCheck();   // 0.1.11.21
        refreshStructure();
        if(!operational())return;
        boolean steam=steamMode();   // 0.1.10.36
        boolean liquid=!steam&&mode==mio_icif_reactor_mode.FLUID;
        if(liquid&&!fluid.canConvert()){failure="Saved fluid state requires recovery";return;}
        int columns=getAvailableColumns();ItemStack[] expected=new ItemStack[54],replacement=new ItemStack[54];int[] slots=new int[54];
        ReactorCycle.Part[] parts=new ReactorCycle.Part[54];
        try{
            for(int i=0;i<54;i++){slots[i]=i;expected[i]=itemHandler.getStackInSlot(i).copy();if(i%9<columns)parts[i]=ReactorInventory.read(expected[i]);}
            var coolant=liquid?fluid.activeCoolant():null;
            // Feed rate: the cycle runs feedRate times per 20-tick period on item copies (fuel burn, component
            // heat/wear and EU all scale linearly); the hull additionally takes super-linear excess heat.
            int feeds=Math.max(1,this.feeds);   // 0.1.11.475: the player's feed, or less; a resting reactor still cools
            ItemStack[] current=new ItemStack[54];for(int i=0;i<54;i++)current[i]=expected[i].copy();
            long hull=heat.getHeatStored();int coldIn=liquid?fluid.getInputFluidAmount():0,hotOut=liquid?fluid.getOutputFluidAmount():0,convertedSum=0;
            double euSum=0;long generatedSum=0;
            final long coolBudget=0;   // 0.1.11.4: no liquid cooling (the blackbox keeps the field)
            int water=steam?steamWater():0,steamRoom=steam?steamRoom():0,waterUsed=0,steamMade=0;
            // 0.1.10.12 blackbox: the hull before the cycle, the vented heat, the parts that melted
            final long hullBefore=hull;long emittedSum=0;final boolean poweredOn=enabled();
            var melts=new ArrayList<ReactorBlackbox.Melt>();
            FluidReactorCycle.Result converted=null;ReactorCycle.Result result=null;
            // 0.1.10.14: coolant injectors refill between the feeds of one operation, as between two IC2 cycles
            var injectors=feeds>1?coolantInjectors():List.<AbstractReactorCoolantInjector>of();
            for(int feed=0;feed<feeds;feed++){
                if(feed>0){
                    for(var injector:injectors)injector.refillBetweenFeeds(current);
                    for(int i=0;i<54;i++)parts[i]=i%9<columns?ReactorInventory.read(current[i]):null;
                }
                converted=liquid?FluidReactorCycle.step(parts,columns,hull,enabled(),coldIn,hotOut,fluid.FLUID_CAPACITY,coolant.huPerMB(),fluid.isOutputCompatible()):null;
                if(steam){
                    var s=SteamReactorCycle.step(parts,columns,hull,enabled(),water-waterUsed,steamRoom-steamMade);
                    result=s.cycle();waterUsed+=s.waterUsed();steamMade+=s.steamMade();
                }else result=liquid?converted.cycle():ReactorCycle.step(parts,columns,hull,enabled());
                var next=result.parts();var depleted=result.depletedFuel();
                emittedSum+=result.emittedHeat();
                for(int i=0;i<54;i++)if(parts[i]!=null&&next[i]==null)
                    melts.add(new ReactorBlackbox.Melt(i,
                        ReactorBlackbox.Slot.of(current[i],parts[i]),level.getGameTime()));
                for(int i=0;i<54;i++)replacement[i]=i%9<columns?ReactorInventory.write(current[i],parts[i],next[i],depleted[i]):current[i].copy();
                euSum+=result.euPerTick();generatedSum+=result.generatedHeat();hull=result.hullHeat();
                if(liquid){convertedSum+=converted.converted();coldIn=converted.coolant();hotOut=converted.hotCoolant();}
                if(hull>=result.maxHullHeat())break;   // meltdown: no further feeds
                if(feed<feeds-1){current=replacement;replacement=new ItemStack[54];}
            }
            long excessHeat=excessHeat(generatedSum,feeds);
            long hullAfter=Math.addExact(hull,excessHeat);
            final long finalHull=hullAfter;final long finalCoolUsed=0;
            final double finalEu=euSum*GeneratorOutput.multiplier(this);   // 0.1.8.4 output multiplier (EU only, not heat)
            final long finalGenerated=Math.addExact(generatedSum,excessHeat);
            final int finalCold=coldIn,finalHot=hotOut,finalConverted=convertedSum,finalWater=waterUsed,finalSteam=steamMade;
            // Decide from the final fluid-adjusted result. Never reject the pre-cooling input heat.
            // Freeze the post-cycle inventory and configured scale in the same accident transaction.
            // Legacy SI single/dual/quad rods contribute 1/2/4 cells; spent fuel contributes none.
            var accidentParts = new ReactorCycle.Part[54];
            for (int i = 0; i < 54; i++) if (i % 9 < columns) accidentParts[i] = ReactorInventory.read(replacement[i]);
            var blastProfile = ReactorBlastProfile.calculate(
                accidentParts, Singularity_Iteration_Config.REACTOR_EXPLOSION_MULTIPLIER.get(),
                Singularity_Iteration_Config.REACTOR_EXPLOSION_POWER_LIMIT.get());
            hem = blastProfile.heatEffectModifier();
            var trigger = blastProfile.disabled() ? null : ReactorAccidentLatch.decide(
                finalHull, result.maxHullHeat(), level.getGameTime(),
                Singularity_Iteration_Config.ENABLE_NUCLEAR_EXPLOSION.get(), blastProfile.powerMillis());
            int committedHeat=Math.toIntExact(finalGenerated);
            var committedRate=trigger==null&&!steam?EnergyAmount.fromDouble(finalEu):EnergyAmount.ZERO;   // 0.1.10.36: a steam reactor makes no EU
            final var finalResult=result;final var finalConverted2=converted;
            if(!operational())return;
            if(!itemHandler.scexCommitSlots(slots,expected,replacement,()->{
                heat.setCapacity(finalResult.maxHullHeat());heat.setHeat(Math.min(finalHull,finalResult.maxHullHeat()));lastHeat=committedHeat;
                if(finalConverted2!=null)fluid.commitCycle(finalCold,finalHot,finalConverted,coolant.huPerMB());
                if(steam)commitSteam(finalWater,finalSteam);
                accident.armAfterCommit(trigger);cycleVerified=true;rate=committedRate;
                if(hasReactorAccident())frameUsed=EnergyAmount.ZERO;
                failure=hasReactorAccident()?accidentFailure():"";syncOutputGate();
            })){failure="Reactor inventory changed during cycle";rate=EnergyAmount.ZERO;cycleVerified=false;syncOutputGate();}
            else{
                // 0.1.10.12: one blackbox sample per committed cycle
                long partHeat=0,partCapacity=0;int rods=0,coolingParts=0,meltedCount=0,expired=0;
                var after=new ReactorBlackbox.Slot[54];
                for(int i=0;i<54;i++){
                    var p=accidentParts[i];
                    after[i]=i%9<columns?ReactorBlackbox.Slot.of(replacement[i],p)
                        :ReactorBlackbox.Slot.EMPTY.withFlags(ReactorBlackbox.FLAG_OUTSIDE);
                    if(p==null)continue;
                    if(p.profile().storesHeat()){partHeat+=p.stored();partCapacity+=p.profile().capacity();}
                    if(p.profile().kind()==ReactorCycle.Kind.FUEL&&p.remaining()>0)rods++;
                    if(p.profile().storesHeat()||p.profile().kind()==ReactorCycle.Kind.COMPONENT_VENT)coolingParts++;
                }
                for(var m:melts)if(m.component().kind()==ReactorCycle.Kind.REFLECTOR.ordinal())expired++;else meltedCount++;
                int unloaded=0;
                for(var side:Direction.values()){var at=worldPosition.relative(side);
                    if(((ServerLevel)level).getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)==null)unloaded++;}
                blackbox.record(new ReactorBlackbox.Sample(level.getGameTime(),
                    hullBefore,Math.min(finalHull,finalResult.maxHullHeat()),finalResult.maxHullHeat(),generatedSum,emittedSum,excessHeat,
                    finalEu,feeds,columns,unloaded,poweredOn,liquid,finalCold,finalHot,liquid?fluid.FLUID_CAPACITY:0,finalConverted,
                    coolBudget,finalCoolUsed,0,0,partHeat,partCapacity,
                    rods,coolingParts,meltedCount,expired,blackbox.pendingDropped(),blackbox.pendingAutomationIn(),blackbox.pendingAutomationOut()),
                    after,melts);
                record(generatedSum+excessHeat,emittedSum,hullBefore,Math.min(finalHull,finalResult.maxHullHeat()),finalResult.maxHullHeat(),accidentParts,columns,finalEu);   // 0.1.11.21
                // explosions off in the config: no accident is armed and the hull stops at its limit; log that
                // meltdown once (it does not take incidentId, so a later real accident is still recorded)
                if(blastProfile.disabled()&&finalHull>=finalResult.maxHullHeat()){
                    if(!containedLogged&&live()){containedLogged=true;recordIncident(null);}
                }else if(finalHull*10<finalResult.maxHullHeat()*9)containedLogged=false;
            }
            if(hasReactorAccident()&&live()){
                IndependentSiEnergy.changed(this);
                if(trigger!=null&&incidentId==0)incidentId=recordIncident(trigger);
            }
            if(!hasReactorAccident()&&live())applyHeatEffects();
        }catch(IllegalArgumentException|ArithmeticException error){failure=error.getMessage();rate=EnergyAmount.ZERO;cycleVerified=false;syncOutputGate();}
        if(live())dirty();
    }
    /**
     * 对齐 IC2 {@code calculateHeatEffects()}：堆温 ≥4000 HU 后按 堆温/上限 分档产生地面引燃、
     * 积水蒸发、生物辐射伤害与火/岩浆喷发。power ≥ 1 的爆炸由事故闩锁负责，这里不重复处理。
     */
    private void applyHeatEffects(){
        long stored=heat.getHeatStored(),capacity=heat.getMaxHeatStored();
        if(stored<4000||capacity<=0||hem<=0||Singularity_Iteration_Config.REACTOR_EXPLOSION_POWER_LIMIT.get()<=0
                ||Singularity_Iteration_Config.REACTOR_EXPLOSION_MULTIPLIER.get()<=0
                ||!(level instanceof ServerLevel server))return;
        float power=(float)stored/(float)capacity;
        var random=server.random;
        if(power>=0.85F&&random.nextFloat()<=0.2F*hem)igniteOrLava(server,randomCoord(server,2));
        if(power>=0.7F){
            // 7x7x7 around the reactor. 0.1.10.4: radiation damage (the nano toxin filter applies), and a
            // full hazmat suit or a full quantum suit protects completely (was magic damage nothing stopped)
            var area=new AABB(worldPosition.getX()-3,worldPosition.getY()-3,worldPosition.getZ()-3,
                worldPosition.getX()+4,worldPosition.getY()+4,worldPosition.getZ()+4);
            for(var entity:server.getEntitiesOfClass(LivingEntity.class,area)){
                int dose=(int)(random.nextInt(4)*hem);
                if(dose<=0||RadiationProtectionUtil.isRadiationProtected(entity))continue;
                // 0.1.10.5: lead (and weaker shielding blocks) between the reactor and the creature
                double through=RadiationShielding.transmission(server,
                    RadiationShielding.centre(worldPosition),entity,worldPosition);
                float damage=(float)(dose*through);
                if(damage<0.25F)continue;
                entity.hurt(new DamageSource(server.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(mio_icif_DamageTypes.RADIATION)),damage);
            }
        }
        if(power>=0.5F&&random.nextFloat()<=hem)evaporate(server,randomCoord(server,2));
        if(power>=0.4F&&random.nextFloat()<=hem){
            var at=randomCoord(server,2);
            var state=server.getBlockState(at);
            if(server.getBlockEntity(at)==null&&!state.is(HEAT_IMMUNE)&&flammable(state))
                server.setBlockAndUpdate(at,Blocks.FIRE.defaultBlockState());
        }
    }
    /**
     * 0.1.10.4: blocks the heat stages never change (data tag {@code mio_icif:reactor_heat_immune}): bedrock,
     * construction foam and its walls, the reactor, its chambers, the pressure vessel and its interface
     * blocks, the coolant injectors. Blocks with a block entity and unbreakable blocks are skipped as before.
     */
    public static final TagKey<Block> HEAT_IMMUNE=TagKey.create(
        Registries.BLOCK,ResourceLocation.fromNamespaceAndPath("mio_icif","reactor_heat_immune"));
    /**
     * 50 % stage: water at the spot boils away. 0.1.10.4: a waterlogged block only loses its water (before,
     * removeBlock replaced a waterlogged block, e.g. stairs, with a water source); kelp, seagrass and bubble
     * columns dry up; protected blocks keep their water.
     */
    private static void evaporate(ServerLevel server,BlockPos at){
        var state=server.getBlockState(at);
        if(!state.getFluidState().is(Fluids.WATER)||state.is(HEAT_IMMUNE))return;
        if(state.getBlock() instanceof LiquidBlock){
            server.setBlockAndUpdate(at,Blocks.AIR.defaultBlockState());
        }else if(state.hasProperty(BlockStateProperties.WATERLOGGED)){
            if(state.getValue(BlockStateProperties.WATERLOGGED))
                server.setBlockAndUpdate(at,state.setValue(BlockStateProperties.WATERLOGGED,false));
        }else if(server.getBlockEntity(at)==null&&state.getDestroySpeed(server,at)>=0){
            server.setBlockAndUpdate(at,Blocks.AIR.defaultBlockState());
        }
    }
    /** IC2 getRandCoord：2 格半径内的随机坐标，且不等于反应堆自身位置。 */
    private BlockPos randomCoord(ServerLevel server,int radius){
        var random=server.random;BlockPos at;
        do{at=worldPosition.offset(random.nextInt(2*radius+1)-radius,random.nextInt(2*radius+1)-radius,random.nextInt(2*radius+1)-radius);}
        while(at.equals(worldPosition));
        return at;
    }
    /**
     * IC2 的高温喷发：空气 → 火；可破坏且无方块实体的方块按材质给出岩浆或火。
     * 0.1.10.4: protected blocks ({@link #HEAT_IMMUNE}) and liquids stay as they are. Lava placed next to
     * water turns into obsidian (a flowing edge into cobblestone) by the vanilla fluid rules; the
     * protected blocks themselves never change.
     */
    private void igniteOrLava(ServerLevel server,BlockPos at){
        var state=server.getBlockState(at);
        if(state.isAir()){server.setBlockAndUpdate(at,Blocks.FIRE.defaultBlockState());return;}
        if(state.is(HEAT_IMMUNE)||state.getBlock() instanceof LiquidBlock)return;
        if(state.getDestroySpeed(server,at)<0||server.getBlockEntity(at)!=null)return;
        server.setBlockAndUpdate(at,lavaMaterial(state)
            ?Blocks.LAVA.defaultBlockState()
            :Blocks.FIRE.defaultBlockState());
    }
    /** IC2 用 Material 判定金属/岩石等硬方块为岩浆源；1.21 以方块标签近似。 */
    private static boolean lavaMaterial(BlockState state){
        return state.is(BlockTags.BASE_STONE_OVERWORLD)||state.is(BlockTags.BASE_STONE_NETHER)
            ||state.is(BlockTags.STONE_BRICKS)||state.is(BlockTags.BEACON_BASE_BLOCKS)
            ||state.is(BlockTags.IMPERMEABLE)||state.is(BlockTags.MINEABLE_WITH_PICKAXE);
    }
    /** IC2 的 Material.wood / leaves / plants 等价物，对应 0.4 档的引燃集合。 */
    private static boolean flammable(BlockState state){
        return state.is(BlockTags.PLANKS)||state.is(BlockTags.LOGS)
            ||state.is(BlockTags.LEAVES)||state.is(BlockTags.SAPLINGS)
            ||state.is(BlockTags.FLOWERS)||state.is(BlockTags.CROPS)
            ||state.is(BlockTags.REPLACEABLE_BY_TREES);
    }
    // ---- 0.1.10.12 accident audit

    /**
     * Saves the incident of the accident that {@code trigger} armed (null: a meltdown with the explosions
     * off in the config); returns its id.
     */
    private int recordIncident(@org.jetbrains.annotations.Nullable ReactorAccidentLatch.Trigger trigger){
        if(!(level instanceof ServerLevel server))return 0;
        try{
            boolean blastsOff=Singularity_Iteration_Config.REACTOR_EXPLOSION_POWER_LIMIT.get()<=0||Singularity_Iteration_Config.REACTOR_EXPLOSION_MULTIPLIER.get()<=0;
            String type=blastsOff?ReactorIncidents.CONTAINED
                :trigger!=null&&trigger.effect()==ReactorAccidentLatch.Effect.NUCLEAR_TERRAIN&&Singularity_Iteration_Config.ENABLE_NUCLEAR_EXPLOSION.get()
                ?ReactorIncidents.NUCLEAR
                :ReactorIncidents.LOCAL;
            return ReactorIncidents.record(server,worldPosition,blackbox,
                new ReactorIncidents.Facts(type,server.getGameTime(),auditOwner,auditOwnerName,
                    trigger==null?0:trigger.powerMillis(),mode.getName(),feedRate,heat.getHeatStored(),heat.getMaxHeatStored()));
        }catch(RuntimeException error){
            // the audit must never stop the accident itself
            Singularity_Iteration.LOGGER.error("Reactor incident record failed at {}",worldPosition,error);
            return 0;
        }
    }

    /**
     * The reactor block is being removed (not by its own accident): a reactor that was running or held
     * at least 10 % of its hull heat leaves an incident of the kind "removed".
     */
    public void recordRemoval(){
        if(!(level instanceof ServerLevel)||hasReactorAccident())return;
        long max=heat.getMaxHeatStored();
        if(!isRunning()&&(max<=0||heat.getHeatStored()*10<max))return;
        try{
            ReactorIncidents.record((ServerLevel)level,worldPosition,blackbox,
                new ReactorIncidents.Facts(ReactorIncidents.REMOVED,
                    level.getGameTime(),auditOwner,auditOwnerName,0,mode.getName(),feedRate,heat.getHeatStored(),max));
        }catch(RuntimeException error){
            Singularity_Iteration.LOGGER.error("Reactor removal record failed at {}",worldPosition,error);
        }
    }

    /** After the effect: the blackbox drops at the site (an accident restored from a save gets its incident now). */
    private void dropBlackbox(ServerLevel server){
        try{
            if(incidentId==0)incidentId=recordIncident(accident.trigger());
            ReactorIncidents.dropBlackbox(server,worldPosition,incidentId);
        }catch(RuntimeException error){
            Singularity_Iteration.LOGGER.error("Reactor blackbox drop failed at {}",worldPosition,error);
        }
    }

    private void dispatchAccident(){
        if(accident.state()!=ReactorAccidentLatch.State.PENDING||!live())return;
        if(Singularity_Iteration_Config.REACTOR_EXPLOSION_POWER_LIMIT.get()<=0
                ||Singularity_Iteration_Config.REACTOR_EXPLOSION_MULTIPLIER.get()<=0)return;
        var trigger=accident.trigger();var server=(ServerLevel)level;
        if(trigger.effect()==ReactorAccidentLatch.Effect.NUCLEAR_TERRAIN
                &&Singularity_Iteration_Config.ENABLE_NUCLEAR_EXPLOSION.get()){
            dispatchNuclearAccident(server,trigger);
            return;
        }
        if(!accident.claimEffect())return;
        failure=accidentFailure();rate=EnergyAmount.ZERO;frameUsed=EnergyAmount.ZERO;cycleVerified=false;syncOutputGate();dirty();
        try{
            server.explode(null,worldPosition.getX()+.5,worldPosition.getY()+.5,worldPosition.getZ()+.5,1.5F,Level.ExplosionInteraction.NONE);
            if(live())server.removeBlock(worldPosition,false);
            accident.closeEffect();
            dropBlackbox(server);   // 0.1.10.12
            MioAchievements.at(server,worldPosition,"meltdown","reactor_meltdown");
        }catch(RuntimeException|Error effectFailure){
            if(accident.state()==ReactorAccidentLatch.State.DISPATCHING)accident.markUncertain();
            if(live()){failure=accidentFailure()+": "+effectFailure.getClass().getSimpleName();dirty();}
        }
    }
    private void dispatchNuclearAccident(ServerLevel server,ReactorAccidentLatch.Trigger trigger){
        ReactorBlastEffects.Prepared blast;
        ItemStack[] contents=new ItemStack[54];
        try{
            for(int i=0;i<54;i++)contents[i]=itemHandler.getStackInSlot(i).copy();
            blast=ReactorBlastEffects.tryPrepare(server,worldPosition,trigger.terrainPower());
        }catch(RuntimeException admissionFailure){
            failure="Reactor blast admission deferred: "+admissionFailure.getClass().getSimpleName();dirty();
            return;
        }
        if(blast==null)return;
        if(!live()||!accident.claimEffect()){blast.cancel();return;}
        boolean removed=false;
        try{
            failure=accidentFailure();rate=EnergyAmount.ZERO;frameUsed=EnergyAmount.ZERO;cycleVerified=false;syncOutputGate();dirty();
            // Consume components only after successful admission; do not scatter radioactive fuel as drops.
            for(int i=0;i<54;i++)if(!contents[i].isEmpty())itemHandler.setStackInSlot(i,ItemStack.EMPTY);
            if(!server.setBlock(worldPosition,Blocks.AIR.defaultBlockState(),3))
                throw new IllegalStateException("Reactor block removal rejected");
            removed=true;
            accident.closeEffect();
        }catch(RuntimeException failure){
            if(!removed){
                blast.cancel();
                if(live()){
                    try{
                        for(int i=0;i<54;i++)itemHandler.setStackInSlot(i,contents[i]);
                        accident.releaseEffect();dirty();
                    }catch(RuntimeException restoreFailure){
                        if(accident.state()==ReactorAccidentLatch.State.DISPATCHING)accident.markUncertain();
                        Singularity_Iteration.LOGGER.error("Reactor blast rollback failed at {}",worldPosition,restoreFailure);
                    }
                }else if(accident.state()==ReactorAccidentLatch.State.DISPATCHING)accident.markUncertain();
                Singularity_Iteration.LOGGER.error("Reactor blast source commit failed at {}",worldPosition,failure);
                return;
            }
            if(accident.state()==ReactorAccidentLatch.State.DISPATCHING)accident.markUncertain();
        }
        blast.present();
        dropBlackbox(server);   // 0.1.10.12
        try{
            MioAchievements.at(server,worldPosition,"meltdown","reactor_meltdown");
        }catch(RuntimeException presentationFailure){
            Singularity_Iteration.LOGGER.error("Reactor meltdown advancement failed at {}",worldPosition,presentationFailure);
        }
    }
    @Override public CustomEUEnergyStorage ownedEnergy(){return energyStorage;}
    @Override public int outputFaces(){return exportAllowed()?63:0;}
    private EnergyAmount allowance(){if(!exportAllowed())return EnergyAmount.ZERO;frame();return frameUsed.compareTo(rate)>=0?EnergyAmount.ZERO:rate.subtract(frameUsed);}
    @Override public EnergyAmount potentialEnergy(){if(!exportAllowed())return EnergyAmount.ZERO;var balance=energyStorage.scexExactAmount();return balance.add(allowance().min(balance.roomBelow(ENERGY_CAPACITY)));}
    @Override public void prepareEnergy(EnergyAmount requested){
        if(!exportAllowed())return;var available=allowance();var balance=energyStorage.scexExactAmount();
        if(requested.compareTo(balance)<=0||available.isZero())return;
        var credit=requested.subtract(balance).min(available).min(balance.roomBelow(ENERGY_CAPACITY));
        credit(credit);
    }
    @Override public void onLoad(){ready=false;cycleVerified=false;energyStorage.setOutputEnabled(false);super.onLoad();IndependentSiEnergy.changed(this);}
    @Override public void setRemoved(){closeAccess();super.setRemoved();IndependentSiEnergy.changed(this);}
    @Override public void clearRemoved(){ready=false;cycleVerified=false;energyStorage.setOutputEnabled(false);super.clearRemoved();IndependentSiEnergy.changed(this);}
    @Override public void onChunkUnloaded(){closeAccess();super.onChunkUnloaded();IndependentSiEnergy.changed(this);}
    // the independent network takes the energy through the demand path above
    @Override public double getOfferedEnergy(){return 0;}
    public long extractPowerForConsumer(long amount,boolean simulate){return 0;}
    public int getPacketCount(){return MAX_PACKETS;}   // 0.1.10.38: was 1 (8192 EU/t at most)
    /** 0.1.11.88: IV (tier 5, 8,192 EU packets) up to IV_CEILING EU/t of output, LuV (tier 6, 32,768 EU) above it. */
    @Override public int getSourceTier(){return rate.compareTo(EnergyAmount.of(IV_CEILING))>0?6:5;}
    @Override public long getPowerOutput(){return MAX_EXTRACT;}
    @Override public int getFuelBurnTime(ItemStack stack){return 0;}
    public HeatStorage getHeatStorage(){return heat;}
    public GuardedReactorHeat getHeatStorageCapability(Direction side){return heatPort;}
    /** EU/t of a good reactor, for its sound only. */
    private static final double LOUD_OUTPUT = 420;

    @Override public long getCurrentHeat(){return heat.getHeatStored();}
    @Override public long getMaxHeat(){return heat.getMaxHeatStored();}
    @Override public double getCurrentTemperature(){return heat.getTemperature();}
    public int getCurrentHeatGeneration(){return lastHeat;}
    @Override public long getCurrentEnergyGeneration(){return rate.whole();}
    public double getExactEnergyGeneration(){return rate.toDouble();}
    public int getCurrentOutput(){return (int)Math.min(Integer.MAX_VALUE,rate.whole());}
    @Override public boolean isBurning(){return isRunning();}
    public boolean isRunning(){return !hasReactorAccident()&&!isRemoved()&&(!rate.isZero()||(mode==mio_icif_reactor_mode.FLUID||steamMode())&&lastHeat>0)&&failure.isEmpty();}
    public String getReactorFailure(){return failure;}
    /**
     * 0.1.10.39: why the reactor makes nothing, for its screens and Jade (a player saw 0 EU/t at 5,567 heat and could not tell):
     * {@link #STATUS_OFF} no redstone signal on the reactor, a chamber or a redstone port (it never runs without one);
     * {@link #STATUS_STOPPED} the last cycle failed ({@link #getReactorFailure}); {@link #STATUS_HOLD} a saved state that needs
     * recovery; {@link #STATUS_ACCIDENT} shut down after an accident; {@link #STATUS_OK} otherwise (running, or simply no fuel).
     */
    public static final int STATUS_OK=0,STATUS_OFF=1,STATUS_STOPPED=2,STATUS_HOLD=3,STATUS_ACCIDENT=4,STATUS_TRIPPED=5;
    public int statusCode(){
        if(hasReactorAccident())return STATUS_ACCIDENT;
        if(!hold.isEmpty())return STATUS_HOLD;
        if(!failure.isEmpty())return STATUS_STOPPED;
        if(tripped)return STATUS_TRIPPED;   // 0.1.11.21
        if(level instanceof ServerLevel&&live()&&!allowed())return STATUS_OFF;
        return STATUS_OK;
    }
    /** The lang key of a status line, or null for {@link #STATUS_OK}. */
    public static @org.jetbrains.annotations.Nullable String statusKey(int status){
        return switch(status){case STATUS_OFF->"gui.mio_icif.reactor.status.off";case STATUS_STOPPED->"gui.mio_icif.reactor.status.stopped";
            case STATUS_HOLD->"gui.mio_icif.reactor.status.hold";case STATUS_ACCIDENT->"gui.mio_icif.reactor.status.accident";
            case STATUS_TRIPPED->"gui.mio_icif.reactor.status.tripped";default->null;};
    }
    /** True in fluid mode (not a steam reactor): the heat leaves as hot coolant, no EU. */
    public boolean isFluidMode(){return mode==mio_icif_reactor_mode.FLUID&&!steamMode();}
    /** HU of the last cycle that went into hot coolant (fluid mode), as the fluid screen shows it. */
    public int getFluidHeatOutput(){return fluidOutputRate();}
    public boolean hasLegacyHold(){return !hold.isEmpty();}
    @Override public int getAvailableColumns(){int n=3;for(var side:Direction.values())if(isChamber(worldPosition.relative(side)))n++;return n;}
    public int getCurrentSlotCount(){return 6*getAvailableColumns();}
    @Override public List<IEnergyTile> getSubTiles(){
        var out=new ArrayList<IEnergyTile>();out.add(this);
        if(level!=null)for(var side:Direction.values()){var at=worldPosition.relative(side);if(isChamber(at)&&level.getBlockEntity(at) instanceof IEnergyTile tile)out.add(tile);}return List.copyOf(out);
    }
    public NonNullList<ItemStack> getReactorItems(){return ((ReactorItems)itemHandler).contents();}
    // ---- 0.1.11.76: the layout guide exported from a reactor config card (see ReactorLayoutGuide). Slot -> item id, null = no
    // guide for the slot. It is only shown and used by the one-click fill; it never changes what the reactor accepts.
    private final ResourceLocation[] layoutGuide=new ResourceLocation[SLOT_COUNT];
    private static final String LAYOUT_GUIDE_TAG="scex_layout_guide";
    /** The guided item id of a slot, or null. */
    public @org.jetbrains.annotations.Nullable ResourceLocation layoutGuideAt(int slot){return slot>=0&&slot<SLOT_COUNT?layoutGuide[slot]:null;}
    public boolean hasLayoutGuide(){for(var id:layoutGuide)if(id!=null)return true;return false;}
    /** Replaces the guide with a layout (null or empty clears it). */
    public void setLayoutGuide(@org.jetbrains.annotations.Nullable ReactorLayout layout){
        Arrays.fill(layoutGuide,null);
        if(layout!=null)for(var e:layout.entries())layoutGuide[e.slot()]=e.item();
        dirty();
    }
    public ReactorLayout layoutGuide(){
        var out=new ArrayList<ReactorLayout.Entry>();
        for(int i=0;i<SLOT_COUNT;i++)if(layoutGuide[i]!=null)out.add(new ReactorLayout.Entry(i,layoutGuide[i]));
        return new ReactorLayout(out);
    }
    @Override public int getMaxStackSize(){return 1;}
    @Override public int[] getSlotsForFace(Direction side){return IntStream.range(0,54).toArray();}
    @Override public boolean canPlaceItemThroughFace(int slot,ItemStack stack,Direction side){return operational()&&itemHandler.isItemValid(slot,stack);}
    @Override public boolean canTakeItemThroughFace(int slot,ItemStack stack,Direction side){return operational();}
    @Override public IItemHandler getItemHandlerCapability(Direction side){return automation;}
    public IItemHandler getReactorItemHandler(){return itemHandler;}
    private final class Automation implements IItemHandler {
        @Override public int getSlots(){return 54;}
        @Override public ItemStack getStackInSlot(int slot){return itemHandler.getStackInSlot(slot).copy();}
        @Override public ItemStack insertItem(int slot,ItemStack stack,boolean simulate){
            if(!operational())return stack;var rest=itemHandler.insertItem(slot,stack,simulate);
            if(!simulate&&rest.getCount()<stack.getCount())blackbox.automation(true);   // 0.1.10.12
            return rest;}
        @Override public ItemStack extractItem(int slot,int amount,boolean simulate){
            if(!operational())return ItemStack.EMPTY;var out=itemHandler.extractItem(slot,amount,simulate);
            if(!simulate&&!out.isEmpty())blackbox.automation(false);   // 0.1.10.12
            return out;}
        @Override public int getSlotLimit(int slot){return 1;}
        @Override public boolean isItemValid(int slot,ItemStack stack){return operational()&&itemHandler.isItemValid(slot,stack);}
    }
    public void setFluidReactorMultiblock(mio_icif_multiblock_manager<mio_icif_fluid_reactor_validator> manager){
        boolean wasFluid=mode==mio_icif_reactor_mode.FLUID;
        structure=manager;setReactorMode(manager!=null&&manager.isValid()?mio_icif_reactor_mode.FLUID:mio_icif_reactor_mode.GENERATOR);
        // 0.1.11.79: a reactor that just became a fluid reactor (not one loaded in fluid mode) grants "A More Advanced Reactor" nearby
        if(!wasFluid&&mode==mio_icif_reactor_mode.FLUID&&level!=null&&!level.isClientSide)MioAchievements.at(level,worldPosition,"fluid_reactor","formed");
    }
    public void onMultiblockBroken(){structure=null;setReactorMode(mio_icif_reactor_mode.GENERATOR);}
    public mio_icif_multiblock_manager<mio_icif_fluid_reactor_validator> getFluidReactorMultiblock(){return structure;}
    public mio_icif_reactor_mode getReactorMode(){return mode;}
    @Override public IReactorAPI.ReactorMode getApiReactorMode(){return mode==mio_icif_reactor_mode.FLUID?IReactorAPI.ReactorMode.FLUID:IReactorAPI.ReactorMode.GENERATOR;}
    public void setReactorMode(mio_icif_reactor_mode next){var before=mode;mode=Objects.requireNonNull(next);rate=EnergyAmount.ZERO;syncOutputGate();dirty();if(before!=next&&level!=null)level.invalidateCapabilities(worldPosition);}
    // the full block scan runs in refreshStructure() once per 20-tick cycle and block edits invalidate the
    // structure through the multiblock manager; this is called every tick and per fluid capability query
    @Override public boolean isValidFluidReactorStructure(){return structure!=null&&structure.isValid()&&level!=null;}
    @Override public mio_icif_fluid_reactor_handler getFluidHandler(){return fluid;}
    public IFluidHandler getFluidHandlerCapability(Direction side){if(steamMode())return steamFluids();if(fluidAvailable())return fluid;return null;}   // 0.1.11.4: generator mode takes no coolant
    public int getInputFluidAmount(){return fluid.getInputFluidAmount();}
    public int getOutputFluidAmount(){return fluid.getOutputFluidAmount();}
    @Override public Component getDisplayName(){return Component.translatable("block.mio_icif.generator.block_nuclear_reactor_generator");}
    @Override public AbstractContainerMenu createMenu(int id,Inventory inventory,Player player){return mode==mio_icif_reactor_mode.FLUID||steamMode()?new FluidReactorMenu(id,inventory,this):new NuclearReactorGeneratorMenu(id,inventory,this);}
    @Override
    protected void state(StateIO s) {
        super.state(s);
        CompoundTag tag = s.tag();
        if (s.saving()) {
            tag.putLong("HeatStored",heat.getHeatStored());tag.putLong("MaxHeatStored",heat.getMaxHeatStored());
            tag.putInt("CurrentHeatGeneration",lastHeat);tag.putLong("CurrentEnergyGeneration",rate.whole());tag.putBoolean("IsRunning",isRunning());tag.putInt("ReactorCycleTicks",cycleRemaining);tag.putString("ReactorMode",mode.getName());tag.putInt("FeedRate",feedRate);
            ListTag legacy=new ListTag();for(int i=0;i<54;i++)if(!getItem(i).isEmpty()){CompoundTag item=(CompoundTag)getItem(i).save(s.registries());item.putByte("Slot",(byte)i);legacy.add(item);}tag.put("ReactorItems",legacy);
            CompoundTag fluidTag=new CompoundTag();fluid.saveToNBT(fluidTag,s.registries());tag.put("FluidHandler",fluidTag);
            if(auditOwner!=null){tag.putUUID("AuditOwner",auditOwner);tag.putString("AuditOwnerName",auditOwnerName);}   // 0.1.10.12
            CompoundTag saved=new CompoundTag();saved.putInt("version",2);saved.putLong("rate",rate.whole());saved.putLong("rate_fraction",rate.fraction());saved.put("hold",hold.copy());saved.putString("failure",failure);saved.put("accident",saveAccident());tag.put("scex_reactor",saved);
            tag.putInt("scex_scram_setpoint",scramSetpoint);tag.putBoolean("scex_scram_tripped",tripped);   // 0.1.11.21
            if(hasLayoutGuide()){   // 0.1.11.76: the layout guide, only when there is one
                ListTag guide=new ListTag();
                for(int i=0;i<SLOT_COUNT;i++)if(layoutGuide[i]!=null){CompoundTag entry=new CompoundTag();entry.putByte("Slot",(byte)i);entry.putString("Item",layoutGuide[i].toString());guide.add(entry);}
                tag.put(LAYOUT_GUIDE_TAG,guide);
            }
        }
        if (s.loading() && !s.receiving()) {
            hold=new CompoundTag();failure="";lastHeat=0;accident=new ReactorAccidentLatch();closeAccess();frameAt=Long.MIN_VALUE;
            scramSetpoint=tag.contains("scex_scram_setpoint")?Math.max(MIN_SETPOINT,Math.min(MAX_SETPOINT,tag.getInt("scex_scram_setpoint"))):MAX_SETPOINT;   // 0.1.11.21
            tripped=tag.getBoolean("scex_scram_tripped");
            // 0.1.11.76: the layout guide; a bad entry is skipped (the guide is advice, never a reason to hold the reactor)
            Arrays.fill(layoutGuide,null);
            for(Tag raw:tag.getList(LAYOUT_GUIDE_TAG,Tag.TAG_COMPOUND)){CompoundTag entry=(CompoundTag)raw;int slot=entry.getByte("Slot")&255;
                var id=ResourceLocation.tryParse(entry.getString("Item"));if(slot<SLOT_COUNT&&id!=null)layoutGuide[slot]=id;}
            auditOwner=tag.hasUUID("AuditOwner")?tag.getUUID("AuditOwner"):null;auditOwnerName=tag.getString("AuditOwnerName");   // 0.1.10.12
            long stored=tag.getLong("HeatStored");if(stored<0){hold.put("invalid_heat",tag.get("HeatStored").copy());stored=0;}heat.setHeat(stored);
            long max=tag.getLong("MaxHeatStored");heat.setCapacity(max>0?max:10000);
            cycleRemaining=tag.contains("ReactorCycleTicks")?tag.getInt("ReactorCycleTicks"):19;
            if(cycleRemaining<0||cycleRemaining>19){hold.put("invalid_cycle",tag.get("ReactorCycleTicks").copy());cycleRemaining=19;}
            // 0.1.11.4: a saved "LiquidCooling" tank (removed feature) is ignored; its coolant is gone
            feedRate=tag.contains("FeedRate")?Math.max(MIN_FEED,Math.min(MAX_FEED,tag.getInt("FeedRate"))):1;
            String savedMode=tag.getString("ReactorMode");mode=mio_icif_reactor_mode.fromString(savedMode);
            if(!savedMode.isEmpty()&&!savedMode.equals("generator")&&!savedMode.equals("fluid"))hold.putString("unknown_mode",savedMode);
            if(tag.contains("FluidHandler",Tag.TAG_COMPOUND))fluid.loadFromNBT(tag.getCompound("FluidHandler"),s.registries());
            if(!tag.contains("Items",Tag.TAG_COMPOUND)&&tag.contains("ReactorItems",Tag.TAG_LIST)){
                boolean[] seen=new boolean[54];ListTag items=tag.getList("ReactorItems",Tag.TAG_COMPOUND);
                for(int i=0;i<items.size();i++){CompoundTag entry=items.getCompound(i);int slot=entry.getByte("Slot")&255;var stack=ItemStack.parse(s.registries(),entry);
                    if(slot>=54||seen[slot]||stack.isEmpty()){hold.put("legacy_inventory",items.copy());continue;}seen[slot]=true;itemHandler.setStackInSlot(slot,stack.get());}
            }
            if(tag.contains("Items",Tag.TAG_COMPOUND)){
                CompoundTag inventory=tag.getCompound("Items");ListTag entries=inventory.getList("Items",Tag.TAG_COMPOUND);boolean[] seen=new boolean[54];
                if(inventory.getInt("Size")!=54||!inventory.getAllKeys().stream().allMatch(k->k.equals("Size")||k.equals("Items")))hold.put("unknown_inventory",inventory.copy());
                for(int i=0;i<entries.size();i++){var entry=entries.getCompound(i);int slot=entry.getInt("Slot");var parsed=ItemStack.parse(s.registries(),entry.getCompound("Item"));
                    if(slot<0||slot>=54||seen[slot]||parsed.isEmpty()){hold.put("invalid_inventory",inventory.copy());continue;}seen[slot]=true;
                }
                if(tag.contains("ReactorItems",Tag.TAG_LIST)){
                    ItemStack[] legacy=new ItemStack[54];Arrays.fill(legacy,ItemStack.EMPTY);ListTag items=tag.getList("ReactorItems",Tag.TAG_COMPOUND);boolean valid=true;boolean[] legacySeen=new boolean[54];
                    for(int i=0;i<items.size();i++){var entry=items.getCompound(i);int slot=entry.getByte("Slot")&255;var parsed=ItemStack.parse(s.registries(),entry);
                        if(slot>=54||legacySeen[slot]||parsed.isEmpty()){valid=false;continue;}legacySeen[slot]=true;legacy[slot]=parsed.get();}
                    for(int i=0;i<54;i++)valid&=ItemStack.matches(legacy[i],itemHandler.getStackInSlot(i));
                    if(!valid){hold.put("conflicting_legacy_inventory",items.copy());hold.put("primary_inventory",inventory.copy());}
                }
            }
            if(tag.contains("scex_reactor",Tag.TAG_COMPOUND)){
                CompoundTag own=tag.getCompound("scex_reactor");
                int version=own.getInt("version");
                if(version==1||version==2){
                    hold.merge(own.getCompound("hold").copy());failure=own.getString("failure");
                    try{rate=savedRate(own);}
                    catch(IllegalArgumentException error){hold.put("invalid_rate",own.copy());rate=EnergyAmount.ZERO;}
                    // 0.1.10.38: a reactor held only because it ran above 8192 EU/t before a reload is freed (its rate is valid now)
                    if(hold.contains("invalid_rate",Tag.TAG_COMPOUND)&&!own.getCompound("hold").isEmpty()){
                        try{var freed=savedRate(hold.getCompound("invalid_rate"));hold.remove("invalid_rate");rate=freed;}
                        catch(IllegalArgumentException stillInvalid){/* keeps the hold */}
                    }
                    if(version==2){
                        if(!own.getAllKeys().equals(Set.of("version","rate","rate_fraction","hold","failure","accident")))hold.put("unknown_reactor_fields",own.copy());
                        if(!own.contains("version",Tag.TAG_INT)||!own.contains("rate",Tag.TAG_LONG)||!own.contains("rate_fraction",Tag.TAG_LONG)
                            ||!own.contains("hold",Tag.TAG_COMPOUND)||!own.contains("failure",Tag.TAG_STRING))hold.put("invalid_reactor_fields",own.copy());
                        try{
                            if(!own.contains("accident",Tag.TAG_COMPOUND))throw new IllegalArgumentException("Missing accident state");
                            accident=loadAccident(own.getCompound("accident"));
                            var trigger=accident.trigger();
                            if(trigger!=null&&(Math.min(trigger.finalHeat(),trigger.finalCapacity())!=stored||trigger.finalCapacity()!=heat.getMaxHeatStored()))throw new IllegalArgumentException("Conflicting accident thermal state");
                        }catch(IllegalArgumentException error){hold.put("invalid_accident",own.copy());accident=new ReactorAccidentLatch();}
                    }else if(LEGACY_ACCIDENT_FAILURE.equals(failure)){
                        if(hold.isEmpty()&&rate.isZero()&&max>0&&stored>=max){
                            accident.armAfterCommit(ReactorAccidentLatch.decide(stored,max,0,Singularity_Iteration_Config.ENABLE_NUCLEAR_EXPLOSION.get()));
                        }else hold.put("inconsistent_legacy_accident",own.copy());
                    }
                }else hold.put("future_reactor",own.copy());
            }else if(tag.contains("scex_reactor"))hold.put("invalid_reactor_tag",tag.get("scex_reactor").copy());
            if(hasReactorAccident()){rate=EnergyAmount.ZERO;failure=accidentFailure();}
            if(!hold.isEmpty()){rate=EnergyAmount.ZERO;failure="Saved reactor state requires recovery";}
            setAsPowerSource(REACTOR_PACKET);energyStorage.setOutputEnabled(false);
        }
    }

    private CompoundTag saveAccident(){
        CompoundTag tag=new CompoundTag();tag.putInt("version",3);tag.putString("state",accident.state().name());
        var trigger=accident.trigger();
        if(trigger!=null){tag.putLong("final_heat",trigger.finalHeat());tag.putLong("final_capacity",trigger.finalCapacity());
            tag.putLong("game_time",trigger.gameTime());tag.putString("effect",trigger.effect().name());
            tag.putInt("power_millis",trigger.powerMillis());}
        return tag;
    }
    private static ReactorAccidentLatch loadAccident(CompoundTag tag){
        if(!tag.contains("version",Tag.TAG_INT)||tag.getInt("version")<1||tag.getInt("version")>3||!tag.contains("state",Tag.TAG_STRING))throw new IllegalArgumentException("Invalid accident schema");
        int version=tag.getInt("version");
        var state=ReactorAccidentLatch.State.valueOf(tag.getString("state"));
        if(state==ReactorAccidentLatch.State.OPEN){
            if(!tag.getAllKeys().equals(Set.of("version","state")))throw new IllegalArgumentException("Unexpected open accident payload");
            return new ReactorAccidentLatch();
        }
        var expected=switch(version){
            case 1->Set.of("version","state","final_heat","final_capacity","game_time","effect");
            case 2->Set.of("version","state","final_heat","final_capacity","game_time","effect","explosive_cells","containment_plates");
            default->Set.of("version","state","final_heat","final_capacity","game_time","effect","power_millis");};
        if(!tag.getAllKeys().equals(expected)
            ||!tag.contains("final_heat",Tag.TAG_LONG)||!tag.contains("final_capacity",Tag.TAG_LONG)
            ||!tag.contains("game_time",Tag.TAG_LONG)||!tag.contains("effect",Tag.TAG_STRING))throw new IllegalArgumentException("Invalid accident trigger payload");
        if(version==2&&(!tag.contains("explosive_cells",Tag.TAG_INT)||!tag.contains("containment_plates",Tag.TAG_INT)))throw new IllegalArgumentException("Invalid accident profile payload");
        if(version==3&&!tag.contains("power_millis",Tag.TAG_INT))throw new IllegalArgumentException("Invalid accident power payload");
        // v1/v2 的旧威力公式= max(1, min(32, 4 + cells - plates))，迁移时按千分之一精度保留原表现。
        int powerMillis=switch(version){
            case 1->ReactorAccidentLatch.DEFAULT_POWER_MILLIS;
            case 2->Math.round(Math.max(1,Math.min(32,4+tag.getInt("explosive_cells")-tag.getInt("containment_plates")))*1000);
            default->tag.getInt("power_millis");};
        var trigger=new ReactorAccidentLatch.Trigger(tag.getLong("final_heat"),tag.getLong("final_capacity"),tag.getLong("game_time"),
            ReactorAccidentLatch.Effect.valueOf(tag.getString("effect")),powerMillis);
        return ReactorAccidentLatch.restore(new ReactorAccidentLatch.Saved(state,trigger));
    }
    /** 0.1.11.13: comparator by the hull heat (the share of the maximum). */
    @Override
    public int comparatorSignal() {
        return IComparatorSource.fill(getCurrentHeat(), getMaxHeat());
    }

    /** 0.1.11.13: rated output = the output of the current layout (its nameplate rate is 0). */
    @Override
    public long ratedOutput() {
        return Math.round(rate.toDouble());
    }

    /** The layout sets the output; each chamber adds a column of slots. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.redstone("starts");
        out.main("spec.mio_icif.output", MAX_EXTRACT, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.words("spec.mio_icif.reactor_slots", Component.literal(ROWS * BASE_COLUMNS + "–" + ROWS * MAX_COLUMNS), true);
        out.main("spec.mio_icif.hull_heat", getMaxHeat(), SpecSheet.Unit.HU);
    }

    /** 0.1.11.448: a reactor has no rated output; a good design without enrichment makes about 420 EU/t. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.load(getExactEnergyGeneration() / LOUD_OUTPUT).flow(fluidOutputRate() / 1200.0);
        if (getMaxHeat() > 0) out.heat((double) getCurrentHeat() / getMaxHeat());
    }
}
