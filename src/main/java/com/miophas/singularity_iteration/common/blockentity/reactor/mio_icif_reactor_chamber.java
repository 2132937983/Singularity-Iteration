// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.reactor;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.common.multiblock.StructureCheck;
import java.util.List;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.item.IReactorChamber;
import com.miophas.singularity_iteration.core.api.energy.storage.IEUEnergyStorage;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.energy.grid.IEnergySource;
import com.miophas.singularity_iteration.core.api.heat.IHeatStorage;
import com.miophas.singularity_iteration.core.runtime.reactor.GuardedReactorHeat;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.items.IItemHandler;
import com.miophas.singularity_iteration.common.reactor.ChamberTopology;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import java.util.Objects;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** A live contact of exactly one adjacent core; owns neither heat nor EU nor items. */
public class mio_icif_reactor_chamber extends StatefulBlockEntity implements MenuProvider,IEnergySource,IReactorChamber, BlockEntityCapabilities.ItemOwner, BlockEntityCapabilities.FluidOwner, BlockEntityCapabilities.EnergyOwner {
 private BlockPos savedConnection;private long lastValidationTick;
 public mio_icif_reactor_chamber(BlockPos pos,BlockState state){super(mio_icif_block_entities.REACTOR_CHAMBER_ENTITY_TYPE.get(),pos,state);}
 /** 0.1.10.36: for the steam reactor chamber. */
 protected mio_icif_reactor_chamber(BlockEntityType<?> type,BlockPos pos,BlockState state){super(type,pos,state);}
 /** 0.1.10.36: an electric chamber serves electric reactors only, a steam chamber steam reactors only (IC2C). */
 protected boolean accepts(mio_icif_nuclear_reactor_generator core){return !core.isSteamReactor();}
 /**
  * The reactor's fluid handler, or null without a connected reactor (0.1.10.38: electric chambers too, so pipes can inject
  * coolant into any chamber; a steam chamber gives the steam reactor's water and steam tanks).
  */
 public @org.jetbrains.annotations.Nullable IFluidHandler getFluidHandlerCapability(@org.jetbrains.annotations.Nullable Direction side){
  var core=getConnectedReactor();return core==null?null:core.getFluidHandlerCapability(side);
 }
 private boolean live(){
  if(!(level instanceof ServerLevel w)||!w.getServer().isSameThread()||isRemoved())return false;
  var c=w.getChunkSource().getChunkNow(worldPosition.getX()>>4,worldPosition.getZ()>>4);
  return c!=null&&c.getBlockState(worldPosition).is(getBlockState().getBlock())&&c.getBlockEntity(worldPosition,LevelChunk.EntityCreationType.CHECK)==this;
 }
 public mio_icif_nuclear_reactor_generator getConnectedReactor(){
  if(!live())return null;var w=(ServerLevel)level;mio_icif_nuclear_reactor_generator result=null;
  for(var side:Direction.values()){
   var at=worldPosition.relative(side);var c=w.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);if(c==null)continue;
   if(c.getBlockEntity(at,LevelChunk.EntityCreationType.CHECK) instanceof mio_icif_nuclear_reactor_generator core&&core.isLiveReactor()&&accepts(core)){
    if(result!=null)return null;result=core;
   }
  }return result;
 }
 /** The chamber opens the reactor's window, thus it says what the reactor says. */
 @Override protected void explain(List<MachineProblem> out){
  super.explain(out);var core=getConnectedReactor();
  if(core==null)out.add(StructureCheck.of("no_reactor"));else out.addAll(core.problems());
 }
 public BlockPos getConnectedReactorPos(){var core=getConnectedReactor();return core==null?null:core.getBlockPos();}
 private void refresh(){var next=getConnectedReactorPos();if(!Objects.equals(next,savedConnection)){savedConnection=next;setChanged();}lastValidationTick=level==null?0:level.getGameTime();}
 @Override public void onLoad(){super.onLoad();refresh();IndependentSiEnergy.changed(this);}
 @Override public void setRemoved(){super.setRemoved();IndependentSiEnergy.changed(this);}
 @Override public void clearRemoved(){super.clearRemoved();IndependentSiEnergy.changed(this);}
 public static void tick(Level world,BlockPos pos,BlockState state,mio_icif_reactor_chamber chamber){if(!chamber.live())return;if(world.getGameTime()%20==0)ChamberTopology.checkAndDrop(world,pos);if(!chamber.live())return;chamber.refresh();chamber.spawnHeatParticles(world,pos);}
 @Override public Component getDisplayName(){var core=getConnectedReactor();return core==null?Component.translatable("container.mio_icif.reactor_chamber"):core.getDisplayName();}
 @Override public AbstractContainerMenu createMenu(int id,Inventory inventory,Player player){var core=getConnectedReactor();return core==null?null:core.createMenu(id,inventory,player);}
 @Override protected void state(StateIO s){
  super.state(s);
  var at=s.pos("Reactor",s.saving()?getConnectedReactorPos():null);
  s.io("ConnectionValidated",at!=null);
  lastValidationTick=s.io("LastValidationTick",lastValidationTick);
  if(s.loading())savedConnection=at;
 }
 public IEUEnergyStorage getEnergyStorageCapability(Direction side){
  var expected=getConnectedReactor();if(expected==null)return null;var delegate=expected.getEnergyStorageCapability(side);
  if(delegate==null)return null;
  return new IEUEnergyStorage(){
   private boolean available(){return getConnectedReactor()==expected&&expected.outputFaces()!=0;}
   @Override public long receive(long n,boolean simulate){return 0;}
   @Override public long extract(long n,boolean simulate){return available()?delegate.extract(n,simulate):0;}
   @Override public long getAmount(){return available()?delegate.getAmount():0;}
   @Override public long getCapacity(){return available()?delegate.getCapacity():0;}
   @Override public boolean canReceive(){return false;}
   @Override public boolean canExtract(){return available()&&delegate.canExtract();}
   @Override public boolean canConnect(CableTier tier){return available()&&delegate.canConnect(tier);}
   @Override public long generateEnergy(long n,boolean simulate){return 0;}
   @Override public long useEnergy(long n,boolean simulate){return 0;}
  };
 }
 public IHeatStorage getHeatStorageCapability(Direction side){
  var expected=getConnectedReactor();if(expected==null)return null;
  var delegate=expected.getHeatStorageCapability(side);if(delegate==null)return null;
  return new GuardedReactorHeat(expected.getHeatStorage(),()->getConnectedReactor()==expected);
 }
 public IItemHandler getItemHandlerCapability(Direction side){
  var expected=getConnectedReactor();if(expected==null)return null;var delegate=expected.getItemHandlerCapability(side);
  if(delegate==null)return null;
  return new IItemHandler(){
   private boolean available(){return getConnectedReactor()==expected;}
   @Override public int getSlots(){return delegate.getSlots();}
   @Override public ItemStack getStackInSlot(int slot){return available()?delegate.getStackInSlot(slot):ItemStack.EMPTY;}
   @Override public ItemStack insertItem(int slot,ItemStack stack,boolean simulate){return available()?delegate.insertItem(slot,stack,simulate):stack;}
   @Override public ItemStack extractItem(int slot,int n,boolean simulate){return available()?delegate.extractItem(slot,n,simulate):ItemStack.EMPTY;}
   @Override public int getSlotLimit(int slot){return delegate.getSlotLimit(slot);}
   @Override public boolean isItemValid(int slot,ItemStack stack){return available()&&delegate.isItemValid(slot,stack);}
  };
 }
 // The independent grid settles every core once using all its contact positions.
 @Override public double getOfferedEnergy(){return 0;}
 @Override public int getSourceTier(){var core=getConnectedReactor();return core==null?-1:core.getSourceTier();}
 @Override public int getPacketCount(){var core=getConnectedReactor();return core==null?1:core.getPacketCount();}   // 0.1.10.38: the reactor's
    private void spawnHeatParticles(Level level, BlockPos pos) {
        if (level.isClientSide()) return;

        mio_icif_nuclear_reactor_generator reactor = getConnectedReactor();
        if (reactor == null) return;

        int currentHeat = (int) reactor.getCurrentHeat();
        int maxHeat = (int) reactor.getMaxHeat();
        double heatPercentage = (double) currentHeat / maxHeat;

        // 堆温超过 20%：产生烟灰粒子
        if (heatPercentage >= 0.20) {
            if (level.getGameTime() % 10 == 0) {
                spawnParticlesAtChamber(level, pos, ParticleTypes.LARGE_SMOKE, 2);
            }
        }

        // 堆温超过 40%：更多烟灰粒子
        if (heatPercentage >= 0.40) {
            if (level.getGameTime() % 8 == 0) {
                spawnParticlesAtChamber(level, pos, ParticleTypes.LARGE_SMOKE, 3);
            }
        }

        // 堆温超过 60%：产生火焰粒子
        if (heatPercentage >= 0.60) {
            if (level.getGameTime() % 5 == 0) {
                spawnParticlesAtChamber(level, pos, ParticleTypes.FLAME, 3);
            }
        }

        // 堆温超过 80%：大量火焰粒子
        if (heatPercentage >= 0.80) {
            if (level.getGameTime() % 3 == 0) {
                spawnParticlesAtChamber(level, pos, ParticleTypes.FLAME, 5);
                spawnParticlesAtChamber(level, pos, ParticleTypes.LAVA, 2);
            }
        }
    }

    /**
     * 在腔室位置产生粒子
     */
    private void spawnParticlesAtChamber(Level level, BlockPos pos, ParticleOptions particleType, int count) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        double x = pos.getX() + 0.5 + (level.random.nextDouble() - 0.5) * 0.8;
        double y = pos.getY() + 0.5 + (level.random.nextDouble() - 0.5) * 0.8;
        double z = pos.getZ() + 0.5 + (level.random.nextDouble() - 0.5) * 0.8;

        serverLevel.sendParticles(
            particleType,
            x, y, z,
            count, 0.1, 0.1, 0.1, 0.01
        );
    }
    

    /** The column of slots that it adds to the reactor. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.reactor_slots", mio_icif_nuclear_reactor_generator.ROWS, SpecSheet.Unit.COUNT);
    }
}
