// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_memory;
import com.miophas.singularity_iteration.common.menu.producer.ReplicatorElcMenu;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.miophas.singularity_iteration.core.runtime.processing.IndependentUuBuffer;
import com.miophas.singularity_iteration.common.processing.UuCopyCost;
import com.miophas.singularity_iteration.common.processing.StoredPattern;
import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/** Independent R94 paid-copy implementation; predecessor body was not used. */
public class mio_icif_replicator_elc extends AbstractProcessingMachineBlockEntity {
    public enum WorkMode { STOPPED, SINGLE, LOOP }
    public static final int SLOT_COUNT=9,UU_CELL_SLOT=0,EMPTY_CELL_SLOT=1,MEMORY_SLOT=2,OUTPUT_SLOT=3,BATTERY_SLOT=4,UPGRADE_SLOT_START=5;
    public static final long DEFAULT_CAPACITY=2000000,DEFAULT_MAX_RECEIVE=8192,DEFAULT_MAX_EXTRACT=0,DEFAULT_ENERGY_PER_TICK=UuCopyCost.STEP_EU;
    public static final int DEFAULT_WORK_TIME=100,UUMATTER_CAPACITY=64000;
    private static final double BASE_RATE=UuCopyCost.STEP_BUCKETS;
    /** 0.1.10.5: most EU of one 0.1 mB step (an EV packet), for items with an EU cost in a replication list. */
    public static final long MAX_STEP_EU=UuCopyCost.MAX_STEP_EU;
    private static final String SAVE_KEY="scex_replication_v1";
    private static final SlotLayout LAYOUT=SlotLayout.builder().fluidInput(1).output(1).memory().output(1).battery().upgrade(4).build();
    private final FluidTank tank;
    private final IFluidHandler fluidPort;
    private final IndependentUuBuffer credit;
    private ItemStack selected=ItemStack.EMPTY;
    private double price,processed,pendingUu;
    private long paidEu,pendingEu,completed,lastTick=Long.MIN_VALUE;
    private long quotedGeneration=-1;
    /** 0.1.10.5: EU of one 0.1 mB step of the selected item (not saved; from the quote). */
    private long stepEu=DEFAULT_ENERGY_PER_TICK;
    private long migratedGeneration=Long.MIN_VALUE;
    private WorkMode mode=WorkMode.STOPPED;
    private boolean changing,selectionDirty=true;
    /** 0.1.10.14: the crystal slot was changed by a player or automation (not by a pattern migration). */
    private boolean patternChanged;
    private int selectionCooldown;
    /** Game time of the last paid step, for {@link #isReplicating()} (not saved). */
    private long lastWorkedTick=Long.MIN_VALUE/2;
    private CompoundTag held;
    private final int[] clientData=new int[DATA_COUNT];
    /** 0.1.11.219: the pattern of the paid copy is away (crystal out, storage gone): the copy waits for it (not saved). */
    private boolean patternMissing;
    /** 0.1.11.219: ticks until the pattern of a paid copy is looked up again (not saved; 0 looks at once). */
    private int patternCheck;
    private static final int PATTERN_CHECK_TICKS=20;
    /** 0.1.11.219: the status line of the screen, see {@link #statusCode()}. */
    public static final int STATUS_STOPPED=0,STATUS_REPLICATING=1,STATUS_READY=2,STATUS_PAUSED=3,STATUS_PATTERN_PAUSED=4,
        STATUS_NO_PATTERN=5,STATUS_NO_UU=6,STATUS_NO_ENERGY=7,STATUS_OUTPUT_FULL=8,STATUS_HELD=9,STATUS_REDSTONE=10,STATUS_REMOTE=11;
    /** Menu data: progress, max, replicating, energy, capacity, tank, tank capacity, mode; 0.1.11.219: status, paid UU, price, balance (0.1 mB). */
    public static final int DATA_COUNT=12;
    /** 0.1.8.4 build order (Blueprint Builder supply): item to make and copies still to make; saved outside the paid-work record. */
    private ItemStack order=ItemStack.EMPTY;
    private int orderLeft;
    private static final String ORDER_KEY="scex_build_order";
    private final net.neoforged.neoforge.items.IItemHandlerModifiable guardedItems=new net.neoforged.neoforge.items.IItemHandlerModifiable(){
        public int getSlots(){return itemHandler.getSlots();}
        public ItemStack getStackInSlot(int slot){return itemHandler.getStackInSlot(slot).copy();}
        public int getSlotLimit(int slot){return itemHandler.getSlotLimit(slot);}
        public boolean isItemValid(int slot,ItemStack stack){return !changing&&!hasHeldReplicationData()&&itemHandler.isItemValid(slot,stack);}
        public ItemStack insertItem(int slot,ItemStack stack,boolean simulate){return changing||hasHeldReplicationData()?stack:itemHandler.insertItem(slot,stack,simulate);}
        public ItemStack extractItem(int slot,int count,boolean simulate){return changing||hasHeldReplicationData()?ItemStack.EMPTY:itemHandler.extractItem(slot,count,simulate);}
        public void setStackInSlot(int slot,ItemStack stack){
            if(changing||hasHeldReplicationData())return;
            var before=itemHandler.getStackInSlot(slot);
            boolean taking=stack.isEmpty()||ItemStack.isSameItemSameComponents(before,stack)&&stack.getCount()<=before.getCount();
            if(taking||isItemValid(slot,stack)&&stack.getCount()<=Math.min(getSlotLimit(slot),stack.getMaxStackSize()))itemHandler.setStackInSlot(slot,stack.copy());
        }
    };

    public mio_icif_replicator_elc(BlockPos pos,BlockState state){this(pos,state,mio_icif_block_entities.REPLICATOR_ELC_ENTITY_TYPE.get());}
    public mio_icif_replicator_elc(BlockPos pos,BlockState state,BlockEntityType<?> type){
        super(pos,state,type,DEFAULT_CAPACITY,DEFAULT_MAX_RECEIVE,0,DEFAULT_WORK_TIME,LAYOUT,DEFAULT_ENERGY_PER_TICK,CableTier.EV);
        credit=new IndependentUuBuffer(()->level==null||serverThread(),()->ContainerToTank.markUnsaved(this));
        tank=new FluidTank(UUMATTER_CAPACITY,f->f.getFluid()==uuFluid()){
            // 0.1.11.219: UU piped in also wakes a replicator that fell asleep waiting for it
            @Override protected void onContentsChanged(){ContainerToTank.markUnsaved(mio_icif_replicator_elc.this);mio_icif_replicator_elc.this.wakeFromIdleSleep();}
        };
        fluidPort=new IFluidHandler(){
            public int getTanks(){return 1;}
            public FluidStack getFluidInTank(int index){checkTank(index);return tank.getFluid().copy();}
            public int getTankCapacity(int index){checkTank(index);return UUMATTER_CAPACITY;}
            public boolean isFluidValid(int index,FluidStack f){return index==0&&!f.isEmpty()&&f.getFluid()==uuFluid();}
            public int fill(FluidStack f,FluidAction action){return changing||held!=null?0:tank.fill(f,action);}
            public FluidStack drain(FluidStack f,FluidAction action){return FluidStack.EMPTY;}
            public FluidStack drain(int amount,FluidAction action){return FluidStack.EMPTY;}
        };
    }
    private static void checkTank(int index){if(index!=0)throw new IndexOutOfBoundsException(index);}
    protected Fluid uuFluid(){return mio_icif_fluids.UUMATTER.get();}
    protected boolean serverThread(){return level instanceof ServerLevel s&&s.getServer().isSameThread();}
    protected UuQuoteBook.Quote trustedQuote(ItemStack item){return level instanceof ServerLevel s?UuQuoteBook.quote(s.getServer(),item):null;}
    protected long priceGeneration(){return level instanceof ServerLevel s?UuQuoteBook.generation(s.getServer()):-1;}
    /** 0.1.10.5: EU per copy from a replication list ({@code uu_replication}), or -1 for the standard rate. */
    protected long euPerCopy(ItemStack item){return level instanceof ServerLevel s&&!item.isEmpty()?UuQuoteBook.energy(s.getServer(),item):-1;}
    /** 0.1.10.5: EU of one step: 512, or the EU per copy of the list spread over the steps (1 to {@link #MAX_STEP_EU}). */
    private long stepEnergy(){
        return UuCopyCost.stepEu(price,euPerCopy(selected));
    }
    /** 0.1.11.261: part of a step that the speed left over (not saved). */
    private double stepCarry;
    /** 0.1.11.261: steps a tick with the active overclockers. */
    public double getSpeed(){return UuCopyCost.speed(getActiveOverclockers());}
    /** 0.1.11.261: the EU of a step times the steps a tick; overclockers do not change the EU of a copy. */
    @Override public long getEffectiveEnergyPerTick(){return Math.round(stepEu*getSpeed());}
    public boolean hasHeldReplicationData(){return held!=null||credit.blocked();}
    public double getUuCreditBuckets(){return credit.creditBuckets();}
    public double getProcessedUuBuckets(){return processed;}
    public double getCurrentUuCostBuckets(){return price;}
    @Override protected MachineItemHandler createItemHandler(SlotLayout layout){
        var handler=new MachineItemHandler(layout){
            @Override protected void onContentsChanged(int slot){
                if(slot==MEMORY_SLOT){selectionDirty=true;if(!changing)patternChanged=true;}
                mio_icif_replicator_elc.this.onInventoryChanged(slot);
                ContainerToTank.markUnsaved(mio_icif_replicator_elc.this);
            }
        };handler.setValidator(this);return handler;
    }
    @Override public boolean isItemValidForSlot(int slot,ItemStack item){
        if(item.isEmpty())return false;
        if(slot==MEMORY_SLOT)return item.getCount()==1&&item.getItem() instanceof mio_icif_memory;
        if(slot==UU_CELL_SLOT)return !cellContent(item).isEmpty()||com.miophas.singularity_iteration.common.util.FluidContainerSlots.holds(item,uuFluid());
        if(slot==BATTERY_SLOT)return apiIsBattery(item);
        if(slot>=UPGRADE_SLOT_START&&slot<SLOT_COUNT){var type=getItemAPI().getUpgradeType(item);return type!=null&&!type.isEmpty();}
        return false;
    }
    @Override protected int[] getSlotsForDirection(Direction side){return new int[]{UU_CELL_SLOT,EMPTY_CELL_SLOT,OUTPUT_SLOT};}
    @Override protected int getBatterySlot(){return BATTERY_SLOT;}
    @Override protected boolean canExtractItem(int slot,@Nullable Direction side){return !changing&&!hasHeldReplicationData()&&(slot==OUTPUT_SLOT||slot==EMPTY_CELL_SLOT);}
    @Override protected boolean canInsertItem(int slot,ItemStack stack,@Nullable Direction side){return !changing&&!hasHeldReplicationData()&&super.canInsertItem(slot,stack,side);}
    @Override public IFluidHandler getFluidHandlerCapability(@Nullable Direction side){return fluidPort;}
    @Override public net.neoforged.neoforge.items.IItemHandler getItemHandler(){return guardedItems;}
    @Override public ItemStack removeItem(int slot,int amount){return guardedItems.extractItem(slot,amount,false);}
    @Override public ItemStack removeItemNoUpdate(int slot){return guardedItems.extractItem(slot,Integer.MAX_VALUE,false);}
    @Override public void setItem(int slot,ItemStack stack){guardedItems.setStackInSlot(slot,stack);}
    @Override public void clearContent(){if(!changing&&!hasHeldReplicationData())super.clearContent();}
    @Override
    protected void handleAutomationUpgrades() {
        // A price reload can place paid work on hold during onTick, before the
        // base machine reaches automation. Keep internal transfers subject to
        // the same custody guard as the public inventory and fluid ports.
        if (changing || hasHeldReplicationData()) return;
        super.handleAutomationUpgrades();
    }
    private FluidStack cellContent(ItemStack item){
        if(item.isEmpty())return FluidStack.EMPTY;
        if(item.is(mio_icif_fluids.UUMATTER_BUCKET.get()))return new FluidStack(uuFluid(),1000);
        var content=mio_icif_cells.getCellFluid(item.copyWithCount(1));
        return !content.isEmpty()&&content.getFluid()==uuFluid()?content:FluidStack.EMPTY;
    }
    @Override protected void onTick(){
        if(changing||hasHeldReplicationData())return;
        long generation=priceGeneration();
        if(generation>=0&&(selectionDirty||generation!=migratedGeneration)){
            migratedGeneration=generation;
            changing=true;
            try{
                var memory=itemHandler.getStackInSlot(MEMORY_SLOT).copy();
                var migration=com.miophas.singularity_iteration.common.processing.UuPatternMigration.prepare(memory,this::trustedQuote);
                if(migration.status()==com.miophas.singularity_iteration.common.processing.UuPatternMigration.Status.UPDATED)
                    itemHandler.scexCommitSlots(new int[]{MEMORY_SLOT},new ItemStack[]{memory},new ItemStack[]{migration.replacement()});
            }finally{changing=false;}
        }
        var input=itemHandler.getStackInSlot(UU_CELL_SLOT);var content=cellContent(input);
        if(!content.isEmpty()){
            var empty=input.is(mio_icif_fluids.UUMATTER_BUCKET.get())?new ItemStack(Items.BUCKET):mio_icif_cells.getEmptyCellForStack(input);
            changing=true;try{ContainerToTank.transfer(itemHandler,UU_CELL_SLOT,EMPTY_CELL_SLOT,tank,content,empty);}finally{changing=false;}
        }else if(com.miophas.singularity_iteration.common.util.FluidContainerSlots.holds(input,uuFluid())){
            // 0.1.10.6: UU containers of other mods go through the fluid capability
            changing=true;try{com.miophas.singularity_iteration.common.util.FluidContainerSlots.emptyInto(itemHandler,UU_CELL_SLOT,EMPTY_CELL_SLOT,tank,uuFluid());}finally{changing=false;}
        }
        refreshSelection();
    }
    private void refreshSelection(){
        long generation=priceGeneration();
        if(generation<0)return;
        if(hasPaidCopy()){
            // 0.1.11.219: a paid copy is never lost. While its pattern is away (the crystal taken out, the pattern storage
            // removed, the inventory spilled by a wrench) it waits and goes on when the pattern is back; a crystal with
            // another pattern ends it and the paid UU goes back to the balance. Until 0.1.11.218 (as IC2 refreshInfo) a
            // changed or missing pattern threw the paid UU and EU away, and a copy loaded without its crystal kept copying.
            if(patternChanged||--patternCheck<=0){
                boolean swapped=patternChanged;patternChanged=false;patternCheck=PATTERN_CHECK_TICKS;
                patternMissing=!hasPatternFor(selected);
                if(patternMissing&&swapped&&crystalHoldsAnotherPattern()){abandonCopy(false);return;}
            }
            if(generation!=quotedGeneration)applyQuote(trustedQuote(selected));
            return;
        }
        patternMissing=false;
        if(!selectionDirty&&generation==quotedGeneration&&selectionCooldown-->0)return;
        selectionDirty=false;patternChanged=false;selectionCooldown=20;
        ItemStack item=selectPatternItem();
        var quote=item.isEmpty()?null:trustedQuote(item);
        selected=quote==null?ItemStack.EMPTY:item.copyWithCount(1);price=quote==null?0:quote.buckets();quotedGeneration=generation;stepEu=stepEnergy();
        // 0.1.10.14: no pattern left (IC2 refreshInfo): Single and Loop stop instead of showing a mode that copies nothing.
        // A pattern storage in a neighbour chunk that is not loaded yet (world load) is not gone.
        if(item.isEmpty()&&mode!=WorkMode.STOPPED&&neighboursLoaded()){mode=WorkMode.STOPPED;ContainerToTank.markUnsaved(this);}
    }
    private boolean neighboursLoaded(){
        if(!(level instanceof ServerLevel server))return false;
        for(var side:Direction.values()){
            var at=worldPosition.relative(side);
            if(server.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)==null)return false;
        }
        return true;
    }
    /** 0.1.10.14: IC2 Stop ({@code uuProcessed = 0}): the copy in progress and a build order are dropped, the paid UU and EU are lost. */
    private void cancelCopy(){
        processed=0;pendingUu=0;pendingEu=0;paidEu=0;selected=ItemStack.EMPTY;price=0;selectionDirty=true;
        order=ItemStack.EMPTY;orderLeft=0;mode=WorkMode.STOPPED;isWorking=false;lastWorkedTick=Long.MIN_VALUE/2;
        updateProgress();ContainerToTank.markUnsaved(this);
    }
    /** A copy has paid UU or EU (it keeps its item and price until it is output or ended). */
    private boolean hasPaidCopy(){return !selected.isEmpty()&&(processed>0||paidEu>0||pendingUu>0);}
    /** 0.1.11.219: the crystal slot holds the pattern of another item than the paid copy. */
    private boolean crystalHoldsAnotherPattern(){
        var memory=itemHandler.getStackInSlot(MEMORY_SLOT);
        if(memory.getCount()!=1||!(memory.getItem() instanceof mio_icif_memory crystal))return false;
        var stored=crystal.getStoredItemStack(memory);
        return !stored.isEmpty()&&!ItemStack.isSameItemSameComponents(stored,selected);
    }
    /**
     * 0.1.11.219: ends the paid copy without its output. The UU it paid goes back to the balance (the next copy uses it
     * first); the EU of the paid steps is spent. {@code stop}: a second Stop, which also stops the machine and drops a build
     * order.
     */
    private void abandonCopy(boolean stop){
        double refunded=processed>0?credit.refund(processed):0;
        if(refunded+1e-12<processed)com.miophas.singularity_iteration.common.Singularity_Iteration.LOGGER
            .warn("Replicator at {}: the UU balance is full, {} B of an ended copy are lost",worldPosition,processed-refunded);
        processed=0;pendingUu=0;pendingEu=0;paidEu=0;selected=ItemStack.EMPTY;price=0;selectionDirty=true;patternMissing=false;
        if(stop){order=ItemStack.EMPTY;orderLeft=0;mode=WorkMode.STOPPED;}
        isWorking=false;lastWorkedTick=Long.MIN_VALUE/2;updateProgress();ContainerToTank.markUnsaved(this);
    }
    /**
     * 0.1.11.219: a new price generation during a paid copy (a data pack reload, a Scanner price worked out again). The copy
     * keeps what it paid: a higher price costs the rest; a price already paid completes it and the excess goes back to the
     * balance; an item that lost its price ends the copy with the paid UU back in the balance. Until 0.1.11.218 any change
     * held the machine (frozen with its inventory until the world was loaded again, and held again then).
     */
    void applyQuote(@Nullable UuQuoteBook.Quote next){
        if(next==null||!(next.buckets()>0)){abandonCopy(false);return;}
        quotedGeneration=next.generation();
        if(Double.compare(next.buckets(),price)!=0){
            price=next.buckets();
            if(processed>=price){
                // already paid: the step in flight is dropped (its EU is spent), the excess UU goes back
                if(processed>price)credit.refund(processed-price);
                processed=price;pendingUu=0;pendingEu=0;paidEu=0;
            }else if(pendingUu>price-processed)pendingUu=price-processed;
            updateProgress();ContainerToTank.markUnsaved(this);
        }
        stepEu=stepEnergy();
    }
    protected ItemStack selectPatternItem(){
        if(!order.isEmpty()){
            if(hasPatternFor(order))return order.copy();
            order=ItemStack.EMPTY;orderLeft=0;mode=WorkMode.STOPPED;ContainerToTank.markUnsaved(this);   // pattern gone: drop the order
        }
        ItemStack item=ItemStack.EMPTY;var memory=itemHandler.getStackInSlot(MEMORY_SLOT);
        if(memory.getCount()==1&&memory.getItem() instanceof mio_icif_memory crystal)item=crystal.getStoredItemStack(memory);
        if(item.isEmpty()&&memory.isEmpty()&&level instanceof ServerLevel server){
            for(var side:Direction.values()){
                var at=worldPosition.relative(side);var chunk=server.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
                if(chunk!=null&&chunk.getBlockEntity(at) instanceof mio_icif_pattern_storage storage){item=storage.getCurrentPattern();if(!item.isEmpty())break;}
            }
        }
        return item;
    }
    private boolean fitsOutput(){
        if(selected.isEmpty())return false;
        var out=itemHandler.getStackInSlot(OUTPUT_SLOT);int limit=Math.min(itemHandler.getSlotLimit(OUTPUT_SLOT),selected.getMaxStackSize());
        return out.isEmpty()?limit>0:ItemStack.isSameItemSameComponents(out,selected)&&out.getCount()<limit;
    }
    @Override protected boolean canWork(){return !changing&&!hasHeldReplicationData()&&mode!=WorkMode.STOPPED&&!selected.isEmpty()&&!patternMissing&&price>0
        &&quotedGeneration>=0&&quotedGeneration==priceGeneration()&&completed<Long.MAX_VALUE&&fitsOutput();}
    @Override protected void tickProduction(){
        isWorking=false;
        if(!serverThread()||!canWork())return;
        changing=true;
        try{
            if(processed>=price){commitOutput();return;}
            if(pendingUu==0){
                // 0.1.11.261: whole steps, as many as the speed, the UU and the EU allow, so a copy costs the same at any speed
                double remaining=price-processed,available=credit.creditBuckets()+tank.getFluidAmount()/1000.0;
                if(available<Math.min(BASE_RATE,remaining)||energyStorage.getAmount()<stepEu)return;
                double wanted=getSpeed()+stepCarry;
                int steps=Math.max(1,(int)Math.floor(wanted+1e-9));
                stepCarry=Math.max(0,Math.min(1,wanted-steps));
                steps=(int)Math.min(Math.min(steps,Math.max(1,energyStorage.getAmount()/stepEu)),Math.max(1,Math.ceil(remaining/BASE_RATE-1e-9)));
                while(steps>1&&available<Math.min(steps*BASE_RATE,remaining))steps--;
                pendingUu=Math.min(steps*BASE_RATE,remaining);pendingEu=steps*stepEu;
            }
            long due=pendingEu-paidEu;
            if(credit.creditBuckets()+tank.getFluidAmount()/1000.0<pendingUu||energyStorage.getAmount()<due)return;
            long received=energyStorage.consumeEnergyInternal(due,false);
            if(received<0||received>due){hold("Invalid energy receipt");return;}
            paidEu+=received;ContainerToTank.markUnsaved(this);
            if(paidEu!=pendingEu)return;
            boolean paid=credit.consume(pendingUu,new IndependentUuBuffer.FluidPort(){
                public int availableMilliBuckets(){return tank.getFluidAmount();}
                public int drainMilliBuckets(int requested){return tank.drain(requested,IFluidHandler.FluidAction.EXECUTE).getAmount();}
            });
            if(!paid)return;
            processed=Math.min(price,processed+pendingUu);pendingUu=0;pendingEu=0;paidEu=0;isWorking=true;lastWorkedTick=level.getGameTime();
            if(processed>=price)commitOutput();
            updateProgress();ContainerToTank.markUnsaved(this);
        }finally{changing=false;}
    }
    private void commitOutput(){
        if(!fitsOutput())return;
        var before=itemHandler.getStackInSlot(OUTPUT_SLOT).copy();
        var after=selected.copyWithCount(before.isEmpty()?1:before.getCount()+1);
        if(itemHandler.scexCommitSlots(new int[]{OUTPUT_SLOT},new ItemStack[]{before},new ItemStack[]{after},()->{
            processed=0;completed++;selectionDirty=true;if(mode==WorkMode.SINGLE)mode=WorkMode.STOPPED;
            if(!order.isEmpty()&&--orderLeft<=0){order=ItemStack.EMPTY;orderLeft=0;mode=WorkMode.STOPPED;}
        })){
            ContainerToTank.markUnsaved(this);
            com.miophas.singularity_iteration.core.api.advancement.MioAchievements
                .at(level, worldPosition, "picard_order", "replicator_used");
        }
    }
    @Override protected void doWork(){tickProduction();}
    @Override protected void checkInputChanged(){/* Paid work owns its immutable item snapshot. */}
    @Override protected boolean shouldResetProgress(){return false;}
    @Override protected void updateProgress(){progress=price>0?(int)Math.min(10000,Math.max(0,processed/price*10000)):0;maxProgress=10000;}
    public void stopGeneration(){setWorkMode(0);}
    public void generateOnce(){setWorkMode(1);}
    public void loopGeneration(){setWorkMode(2);}
    public void setWorkMode(int value){
        if(!serverThread()||changing||hasHeldReplicationData()||value<0||value>=3)return;
        if(value==0){
            // 0.1.11.219: Stop pauses a paid copy (Single or Loop goes on with it); Stop on a stopped machine ends it and the
            // paid UU goes back to the balance. Until 0.1.11.218 (as IC2) Stop threw the paid UU and EU away.
            if(hasPaidCopy()){
                if(mode==WorkMode.STOPPED)abandonCopy(true);
                else{order=ItemStack.EMPTY;orderLeft=0;mode=WorkMode.STOPPED;isWorking=false;ContainerToTank.markUnsaved(this);}
                return;
            }
            cancelCopy();return;
        }
        mode=WorkMode.values()[value];selectionDirty=true;ContainerToTank.markUnsaved(this);
    }
    public WorkMode getWorkMode(){return mode;}
    /**
     * Copying: a 0.1 mB step was paid in the last second. 0.1.10.14: {@code isWorking} alone is true only
     * on the tick a step completes, so with EU arriving slower than a step the lamp and the GUI status flickered off.
     */
    public boolean isReplicating(){return isWorking||mode!=WorkMode.STOPPED&&canWorkRedstone()&&!selected.isEmpty()&&!patternMissing&&level!=null&&level.getGameTime()-lastWorkedTick<=20;}
    /** 0.1.11.219: what the status line shows (STATUS_*): why the machine copies, waits or stands. */
    public int statusCode(){
        if(hasHeldReplicationData())return STATUS_HELD;
        if(isReplicating())return STATUS_REPLICATING;
        boolean paid=hasPaidCopy();
        if(paid&&patternMissing)return STATUS_PATTERN_PAUSED;
        if(mode==WorkMode.STOPPED)return paid?STATUS_PAUSED:STATUS_STOPPED;
        if(!canWorkRedstone())return isRemotelyDisabled()?STATUS_REMOTE:STATUS_REDSTONE;
        if(selected.isEmpty())return STATUS_NO_PATTERN;
        if(!fitsOutput())return STATUS_OUTPUT_FULL;
        if(processed>=price)return STATUS_READY;
        if(pendingUu==0&&credit.creditBuckets()+tank.getFluidAmount()/1000.0<Math.min(BASE_RATE,price-processed))return STATUS_NO_UU;
        long due=pendingUu==0?stepEu:pendingEu-paidEu;
        if(due>0&&energyStorage.getAmount()<due)return STATUS_NO_ENERGY;
        return STATUS_READY;
    }
    /** 0.1.11.219: true while a paid copy waits for its pattern. */
    public boolean isWaitingForPattern(){return patternMissing&&hasPaidCopy();}
    public int getReplicateProgress(){return progress;}
    public int getReplicateMaxProgress(){return 10000;}
    @Override public int getMaxProgress(){return 10000;}
    public FluidTank getUuMatterTank(){return tank;}
    public int getUuMatterAmount(){return tank.getFluidAmount();}
    public int getUuMatterCapacity(){return UUMATTER_CAPACITY;}
    /** Legacy integer display only; payment always uses getCurrentUuCostBuckets. */
    public long getCurrentUuCost(){return (long)Math.ceil(price*1000);}
    public long getCurrentEuCost(){return (long)Math.min(Long.MAX_VALUE,Math.ceil(price/BASE_RATE)*stepEu);}
    @Override public long getTotalProcessed(){return completed;}
    @Override public Component getDisplayName(){return Component.translatable("container.mio_icif.replicator_elc");}
    @Override public AbstractContainerMenu createMenu(int id,Inventory inventory,Player player){return new ReplicatorElcMenu(id,inventory,this);}
    public ContainerData getContainerData(){return new ContainerData(){
        public int getCount(){return DATA_COUNT;}
        public int get(int i){if(i<0||i>=DATA_COUNT)throw new IndexOutOfBoundsException(i);if(level!=null&&level.isClientSide())return clientData[i];return switch(i){
            case 0->progress;case 1->10000;case 2->isReplicating()?1:0;case 3->(int)Math.min(Integer.MAX_VALUE,energyStorage.getAmount());
            case 4->(int)Math.min(Integer.MAX_VALUE,energyStorage.getCapacity());case 5->tank.getFluidAmount();case 6->UUMATTER_CAPACITY;case 7->mode.ordinal();
            case 8->statusCode();case 9->tenths(processed);case 10->tenths(price);default->tenths(credit.creditBuckets());};}
        public void set(int i,int v){if(i<0||i>=DATA_COUNT)throw new IndexOutOfBoundsException(i);clientData[i]=v;}
    };}
    /** Buckets as 0.1 mB units for the screen (rounded down, capped). */
    private static int tenths(double buckets){return (int)Math.min(Integer.MAX_VALUE,Math.max(0,Math.floor(buckets*10000+1e-6)));}
    // ---- 0.1.8.4: build orders. A Blueprint Builder that runs out of a material asks an idle
    // replicator nearby to make it from a stored pattern (UU matter and energy of this machine, the
    // usual price). The replicator runs the order like LOOP mode and stops when it is done; the
    // builder drones collect from the output slot. A replicator the player uses (not STOPPED, or
    // with paid work) takes no orders.
    /** True if the pattern of {@code item} is in the memory crystal or an adjacent pattern storage. */
    private boolean hasPatternFor(ItemStack item){
        var memory=itemHandler.getStackInSlot(MEMORY_SLOT);
        if(memory.getCount()==1&&memory.getItem() instanceof mio_icif_memory crystal&&ItemStack.isSameItemSameComponents(crystal.getStoredItemStack(memory),item))return true;
        if(!(level instanceof ServerLevel server))return false;
        for(var side:Direction.values()){
            var at=worldPosition.relative(side);var chunk=server.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
            if(chunk!=null&&chunk.getBlockEntity(at) instanceof mio_icif_pattern_storage storage&&storage.hasPattern(item))return true;
        }
        return false;
    }
    /** True if a build order for {@code item} would be accepted now (or one is already running for it). */
    public boolean canTakeOrder(ItemStack item){
        if(item.isEmpty()||!serverThread()||changing||hasHeldReplicationData())return false;
        if(!order.isEmpty())return ItemStack.isSameItemSameComponents(order,item);
        if(mode!=WorkMode.STOPPED||processed>0||paidEu>0||pendingUu>0)return false;
        var out=itemHandler.getStackInSlot(OUTPUT_SLOT);
        if(!out.isEmpty()&&!ItemStack.isSameItemSameComponents(out,item))return false;
        return hasPatternFor(item)&&trustedQuote(item.copyWithCount(1))!=null;
    }
    /** Adds {@code count} copies of {@code item} to the build order (at most 64 open). Returns false if refused. */
    public boolean placeOrder(ItemStack item,int count){
        if(count<=0||!canTakeOrder(item))return false;
        if(order.isEmpty()){order=item.copyWithCount(1);orderLeft=0;}
        orderLeft=Math.min(64,orderLeft+count);mode=WorkMode.LOOP;selectionDirty=true;ContainerToTank.markUnsaved(this);
        return true;
    }
    /** Copies of {@code item} still to make for the build order (0 without an order for it). */
    public int orderLeft(net.minecraft.world.item.Item item){return !order.isEmpty()&&order.is(item)?orderLeft:0;}
    /** Count of {@code item} waiting in the output slot. */
    public int outputCount(net.minecraft.world.item.Item item){
        if(changing||hasHeldReplicationData())return 0;
        var out=itemHandler.getStackInSlot(OUTPUT_SLOT);return out.is(item)?out.getCount():0;
    }
    /** Takes up to {@code max} of {@code item} from the output slot (builder drones). */
    public ItemStack takeOutput(net.minecraft.world.item.Item item,int max){
        if(max<=0||outputCount(item)<=0)return ItemStack.EMPTY;
        return itemHandler.extractItem(OUTPUT_SLOT,max,false);
    }
    private void hold(String why){held=new CompoundTag();held.putString("reason",why);isWorking=false;ContainerToTank.markUnsaved(this);}
    @Override public void saveAdditional(CompoundTag tag,HolderLookup.Provider registries){
        super.saveAdditional(tag,registries);var own=new CompoundTag();own.putInt("version",1);own.put("credit",credit.save());
        own.put("tank",tank.writeToNBT(registries,new CompoundTag()));if(!selected.isEmpty())own.put("item",selected.save(registries));
        own.putDouble("price",price);own.putDouble("processed",processed);own.putDouble("pending_uu",pendingUu);own.putLong("pending_eu",pendingEu);
        own.putLong("paid_eu",paidEu);own.putLong("completed",completed);own.putInt("mode",mode.ordinal());
        if(held!=null)own.put("held",held.copy());tag.put(SAVE_KEY,own);
        if(!order.isEmpty()){var o=new CompoundTag();o.put("item",order.save(registries));o.putInt("left",orderLeft);tag.put(ORDER_KEY,o);}
    }
    @Override public void loadAdditional(CompoundTag tag,HolderLookup.Provider registries){
        super.loadAdditional(tag,registries);held=null;selected=ItemStack.EMPTY;mode=WorkMode.STOPPED;price=processed=pendingUu=0;paidEu=pendingEu=completed=0;
        tank.setFluid(FluidStack.EMPTY);selectionDirty=true;quotedGeneration=-1;lastTick=Long.MIN_VALUE;
        patternChanged=false;   // loading the inventory is not a player changing the crystal
        order=ItemStack.EMPTY;orderLeft=0;
        if(tag.contains(ORDER_KEY,Tag.TAG_COMPOUND)){
            var o=tag.getCompound(ORDER_KEY);
            order=o.contains("item",Tag.TAG_COMPOUND)?ItemStack.parseOptional(registries,o.getCompound("item")).copyWithCount(1):ItemStack.EMPTY;
            orderLeft=Math.max(0,Math.min(64,o.getInt("left")));
            if(order.isEmpty()||orderLeft==0){order=ItemStack.EMPTY;orderLeft=0;}
        }
        if(!tag.contains(SAVE_KEY,Tag.TAG_COMPOUND)){isWorking=false;return;}   // item/pick-block data or empty: fresh machine
        var own=tag.getCompound(SAVE_KEY);
        var allowed=java.util.Set.of("version","credit","tank","item","price","processed","pending_uu","pending_eu","paid_eu","completed","mode","held");
        boolean schema=allowed.containsAll(own.getAllKeys())&&own.contains("mode",Tag.TAG_INT)
            &&(!own.contains("item")||own.contains("item",Tag.TAG_COMPOUND))&&(!own.contains("held")||own.contains("held",Tag.TAG_COMPOUND));
        for(String key:new String[]{"price","processed","pending_uu"})schema&=own.contains(key,Tag.TAG_DOUBLE);
        for(String key:new String[]{"pending_eu","paid_eu","completed"})schema&=own.contains(key,Tag.TAG_LONG);
        if(!schema||!own.contains("version",Tag.TAG_INT)||own.getInt("version")!=1||!own.contains("credit",Tag.TAG_COMPOUND)||!own.contains("tank",Tag.TAG_COMPOUND)){
            held=tag.copy();isWorking=false;return;
        }
        if(!credit.load(own.getCompound("credit"))){held=tag.copy();isWorking=false;return;}
        tank.readFromNBT(registries,own.getCompound("tank"));
        if(!own.getCompound("tank").isEmpty()&&tank.isEmpty()||!tank.isEmpty()&&(tank.getFluid().getFluid()!=uuFluid()||tank.getFluidAmount()>UUMATTER_CAPACITY)){held=tag.copy();isWorking=false;return;}
        selected=own.contains("item",Tag.TAG_COMPOUND)?ItemStack.parseOptional(registries,own.getCompound("item")):ItemStack.EMPTY;
        price=own.getDouble("price");processed=own.getDouble("processed");pendingUu=own.getDouble("pending_uu");pendingEu=own.getLong("pending_eu");paidEu=own.getLong("paid_eu");completed=own.getLong("completed");int modeId=own.getInt("mode");
        if(!Double.isFinite(price)||price<0||!Double.isFinite(processed)||processed<0||processed>price||!Double.isFinite(pendingUu)||pendingUu<0||pendingUu>BASE_RATE*(UuCopyCost.MAX_STEPS+1)
            ||pendingUu>price-processed||pendingEu<0||pendingEu>MAX_STEP_EU*(UuCopyCost.MAX_STEPS+1)||(pendingEu==0)!=(pendingUu==0)||paidEu<0||paidEu>pendingEu||completed<0||modeId<0||modeId>2
            ||!selected.isEmpty()&&!StoredPattern.valid(selected,price,0)||selected.isEmpty()&&(price!=0||processed!=0||pendingUu!=0||paidEu!=0||pendingEu!=0)){
            held=tag.copy();isWorking=false;return;
        }
        mode=WorkMode.values()[modeId];
        if(own.contains("held",Tag.TAG_COMPOUND))com.miophas.singularity_iteration.common.Singularity_Iteration.LOGGER.warn("Replicator at {}: discarding held record {} on load",worldPosition,own.getCompound("held"));
        isWorking=false;updateProgress();
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries){
        // 0.1.10.17 (E-2): the client tag of the parent only. This used to add the whole save (inventory,
        // tanks, credits); the screen gets those from its menu data, and nothing else reads them on the client.
        return super.getUpdateTag(registries);
    }
    @Override public void serverTick(){if(level!=null)tick(level,worldPosition,getBlockState(),this);}
    public static void tick(Level level,BlockPos pos,BlockState state,mio_icif_replicator_elc machine){
        if(!machine.serverThread()||machine.hasHeldReplicationData()||machine.lastTick==level.getGameTime())return;
        machine.lastTick=level.getGameTime();AbstractProcessingMachineBlockEntity.tick(level,pos,state,machine);
    }
}
