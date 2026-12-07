// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.platform.neoforge.LegacyNbt;
import com.miophas.singularity_iteration.common.block.BlockStorageData;
import com.miophas.singularity_iteration.common.util.StackNbt;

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
import com.miophas.singularity_iteration.common.item.resource.ReplicationPatternItem;
import com.miophas.singularity_iteration.common.processing.NetworkCopies;
import com.miophas.singularity_iteration.common.processing.ReplicationQueue;
import com.miophas.singularity_iteration.common.processing.ReplicatorNetwork;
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
    /** What the machine does with its first row: until 0.1.11.261 the mode the player chose, now read from the queue. */
    public enum WorkMode { STOPPED, SINGLE, LOOP }
    public static final int SLOT_COUNT=14,UU_CELL_SLOT=0,EMPTY_CELL_SLOT=1,MEMORY_SLOT=2,OUTPUT_SLOT=3,BATTERY_SLOT=4,UPGRADE_SLOT_START=5;
    /** 0.1.11.262: six output slots; the new ones come last, so a saved inventory keeps its places. */
    private static final int[] OUTPUT_SLOTS={OUTPUT_SLOT,9,10,11,12,13};
    public static int[] outputSlots(){return OUTPUT_SLOTS.clone();}
    public static final long DEFAULT_CAPACITY=2000000,DEFAULT_MAX_RECEIVE=8192,DEFAULT_MAX_EXTRACT=0,DEFAULT_ENERGY_PER_TICK=UuCopyCost.STEP_EU;
    public static final int DEFAULT_WORK_TIME=100,UUMATTER_CAPACITY=64000;
    private static final double BASE_RATE=UuCopyCost.STEP_BUCKETS;
    /** 0.1.10.5: most EU of one 0.1 mB step (an EV packet), for items with an EU cost in a replication list. */
    public static final long MAX_STEP_EU=UuCopyCost.MAX_STEP_EU;
    private static final String SAVE_KEY="scex_replication_v1";
    private static final SlotLayout LAYOUT=SlotLayout.builder().fluidInput(1).output(1).memory().output(1).battery().upgrade(4).output(5).build();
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
    /** 0.1.11.262: what to make, and whether the player paused it. */
    private final ReplicationQueue queue=new ReplicationQueue();
    private boolean paused;
    /** The row that {@link #selected} belongs to. */
    private int selectedRow;
    private int issueCooldown;
    private boolean issuesDirty=true;
    /** The mode of an older save that has no item yet; it becomes a row with the first pattern that is found. */
    private WorkMode legacyMode=WorkMode.STOPPED;
    private static final String QUEUE_KEY="scex_replication_queue",NETWORK_KEY="scex_replication_network";
    /** 0.1.11.263: copies for an item network (AE2), and the connection to it. */
    private final NetworkCopies network=new NetworkCopies();
    private @Nullable ReplicatorNetwork link;
    /** What the connection has saved, until it is made. */
    private CompoundTag linkData=new CompoundTag();
    private int linkTimer,returnTimer;
    private boolean owedDirty=true;
    /** Stands for the copies of the network where a row is named. */
    public static final int NETWORK_ROW=-1;
    private boolean changing,selectionDirty=true;
    /** 0.1.10.14: the crystal slot was changed by a player or automation (not by a pattern migration). */
    private boolean patternChanged;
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
    /** Menu data: progress, max, replicating, energy, capacity, tank, tank capacity, mode; 0.1.11.219: status, paid UU, price, balance (0.1 mB);
     * 0.1.11.262: rows, speed in hundredths, EU/t. */
    public static final int DATA_COUNT=15;
    /** Until 0.1.11.261 a build order was saved apart; it becomes a row. */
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
        long listed=euPerCopy(selected);var job=network.current();
        return UuCopyCost.stepEu(price,listed>0&&job!=null?listed*job.count():listed);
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
                if(slot==MEMORY_SLOT){selectionDirty=true;issuesDirty=true;if(!changing)patternChanged=true;}
                if(!changing&&isOutput(slot)&&network.owes())clampOwed();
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
    @Override protected int[] getSlotsForDirection(Direction side){return new int[]{UU_CELL_SLOT,EMPTY_CELL_SLOT,OUTPUT_SLOT,9,10,11,12,13};}
    @Override protected int getBatterySlot(){return BATTERY_SLOT;}
    @Override protected boolean canExtractItem(int slot,@Nullable Direction side){return !changing&&!hasHeldReplicationData()&&(slot==EMPTY_CELL_SLOT||isOutput(slot));}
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
    private static boolean isOutput(int slot){for(int output:OUTPUT_SLOTS)if(output==slot)return true;return false;}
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
        networkTick();
    }
    private void refreshSelection(){
        long generation=priceGeneration();
        if(generation<0)return;
        convertLegacyMode();
        if(issuesDirty||generation!=quotedGeneration||--issueCooldown<=0)updateIssues();
        // the network has paid for its copies: they need no pattern any more, and keep their price
        if(network.current()!=null){
            patternMissing=false;
            if(generation!=quotedGeneration){quotedGeneration=generation;stepEu=stepEnergy();}
            return;
        }
        if(!hasPaidCopy()&&network.waiting()!=null){
            var job=network.start();
            selected=job.item();selectedRow=NETWORK_ROW;price=job.price();quotedGeneration=generation;stepEu=stepEnergy();
            patternMissing=false;selectionDirty=false;ContainerToTank.markUnsaved(this);return;
        }
        if(hasPaidCopy()){
            // 0.1.11.219: a paid copy is never lost. While its pattern is away (the crystal taken out, the pattern storage
            // removed, the inventory spilled by a wrench) it waits and goes on when the pattern is back. 0.1.11.262: also
            // when another crystal is put in: the row says what is wanted, and removing it gives the paid UU back.
            if(patternChanged||--patternCheck<=0){
                patternChanged=false;patternCheck=PATTERN_CHECK_TICKS;
                patternMissing=!hasPatternFor(selected);
            }
            if(generation!=quotedGeneration)applyQuote(trustedQuote(selected));
            return;
        }
        patternMissing=false;
        if(!selectionDirty&&generation==quotedGeneration)return;
        selectionDirty=false;patternChanged=false;
        var row=firstReady();
        ItemStack item=row==null?ItemStack.EMPTY:row.item();
        var quote=item.isEmpty()?null:trustedQuote(item);
        selected=quote==null?ItemStack.EMPTY:item;selectedRow=quote==null?0:row.id();
        price=quote==null?0:quote.buckets();quotedGeneration=generation;stepEu=stepEnergy();
    }
    /** The first row that can be made. A row whose pattern may be in a chunk that is not loaded yet (world load) keeps its turn. */
    private @Nullable ReplicationQueue.Row firstReady(){
        for(var row:queue.rows()){
            if(row.issue()==ReplicationQueue.READY)return row;
            if(row.issue()==ReplicationQueue.NO_PATTERN&&!neighboursLoaded())return null;
        }
        return null;
    }
    /** Once a second, and after changes: which rows have a pattern and a price. */
    private void updateIssues(){
        issuesDirty=false;issueCooldown=20;selectionDirty=true;
        for(var row:queue.rows()){
            ItemStack item=row.item();
            row.setIssue(!hasPatternFor(item)?ReplicationQueue.NO_PATTERN:trustedQuote(item)==null?ReplicationQueue.NO_PRICE:ReplicationQueue.READY);
            // the builder looks for another machine when its order is gone
            if(row.builder()&&row.issue()!=ReplicationQueue.READY&&neighboursLoaded()&&!(hasPaidCopy()&&selectedRow==row.id())){queue.remove(row.id());ContainerToTank.markUnsaved(this);}
        }
    }
    /** An older save that was set to Single or Loop but had no item at that moment. */
    private void convertLegacyMode(){
        if(legacyMode==WorkMode.STOPPED)return;
        ItemStack item=firstPattern();
        if(item.isEmpty()){if(neighboursLoaded())legacyMode=WorkMode.STOPPED;return;}
        queue.add(item,legacyMode==WorkMode.SINGLE?1:ReplicationQueue.ENDLESS,false);
        legacyMode=WorkMode.STOPPED;queueChanged();
    }
    private void queueChanged(){issuesDirty=true;selectionDirty=true;ContainerToTank.markUnsaved(this);wakeFromIdleSleep();}
    private boolean neighboursLoaded(){
        if(!(level instanceof ServerLevel server))return false;
        for(var side:Direction.values()){
            var at=worldPosition.relative(side);
            if(server.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)==null)return false;
        }
        return true;
    }
    /** A copy has paid UU or EU (it keeps its item and price until it is output or ended). */
    private boolean hasPaidCopy(){return !selected.isEmpty()&&(network.current()!=null||processed>0||paidEu>0||pendingUu>0);}
    /**
     * 0.1.11.219: ends the paid copy without its output. The UU it paid goes back to the balance (the next copy uses it
     * first); the EU of the paid steps is spent.
     */
    private void abandonCopy(){
        double refunded=processed>0?credit.refund(processed):0;
        if(refunded+1e-12<processed)com.miophas.singularity_iteration.common.Singularity_Iteration.LOGGER
            .warn("Replicator at {}: the UU balance is full, {} B of an ended copy are lost",worldPosition,processed-refunded);
        processed=0;pendingUu=0;pendingEu=0;paidEu=0;selected=ItemStack.EMPTY;selectedRow=0;price=0;selectionDirty=true;issuesDirty=true;patternMissing=false;
        isWorking=false;lastWorkedTick=Long.MIN_VALUE/2;updateProgress();ContainerToTank.markUnsaved(this);
    }
    /**
     * 0.1.11.219: a new price generation during a paid copy (a data pack reload, a Scanner price worked out again). The copy
     * keeps what it paid: a higher price costs the rest; a price already paid completes it and the excess goes back to the
     * balance; an item that lost its price ends the copy with the paid UU back in the balance. Until 0.1.11.218 any change
     * held the machine (frozen with its inventory until the world was loaded again, and held again then).
     */
    void applyQuote(@Nullable UuQuoteBook.Quote next){
        if(next==null||!(next.buckets()>0)){abandonCopy();return;}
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
    /** The pattern in the crystal, else the one that a pattern storage beside the machine shows. */
    protected ItemStack firstPattern(){
        ItemStack item=ItemStack.EMPTY;var memory=itemHandler.getStackInSlot(MEMORY_SLOT);
        if(memory.getCount()==1&&memory.getItem() instanceof mio_icif_memory crystal)item=crystal.getStoredItemStack(memory);
        if(item.isEmpty()&&memory.isEmpty())for(var storage:storages()){item=storage.getCurrentPattern();if(!item.isEmpty())break;}
        return item;
    }
    /** The pattern storages beside the machine, in loaded chunks. */
    private java.util.List<mio_icif_pattern_storage> storages(){
        var found=new java.util.ArrayList<mio_icif_pattern_storage>();
        if(level instanceof ServerLevel server)for(var side:Direction.values()){
            var at=worldPosition.relative(side);var chunk=server.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
            if(chunk!=null&&chunk.getBlockEntity(at) instanceof mio_icif_pattern_storage storage)found.add(storage);
        }
        return found;
    }
    /** 0.1.11.262: every pattern that can be put into the queue: the crystal's, then those of the storages, each item once. */
    public java.util.List<ItemStack> patterns(){
        var found=new java.util.ArrayList<ItemStack>();
        var memory=itemHandler.getStackInSlot(MEMORY_SLOT);
        if(memory.getCount()==1&&memory.getItem() instanceof mio_icif_memory crystal)addPattern(found,crystal.getStoredItemStack(memory));
        for(var storage:storages())for(var pattern:storage.getStoredPatterns())addPattern(found,pattern.item);
        return found;
    }
    private static void addPattern(java.util.List<ItemStack> found,ItemStack item){
        if(item.isEmpty())return;
        for(var other:found)if(ItemStack.isSameItemSameComponents(other,item))return;
        found.add(item.copyWithCount(1));
    }
    /** The output slot for one more {@code item}, or -1: one that holds it already comes first. */
    private int outputFor(ItemStack item){
        int empty=-1;
        for(int slot:OUTPUT_SLOTS){
            var out=itemHandler.getStackInSlot(slot);int limit=Math.min(itemHandler.getSlotLimit(slot),item.getMaxStackSize());
            if(out.isEmpty()){if(empty<0&&limit>0)empty=slot;}
            else if(ItemStack.isSameItemSameComponents(out,item)&&out.getCount()<limit)return slot;
        }
        return empty;
    }
    private boolean fitsOutput(){return !selected.isEmpty()&&(network.current()!=null&&processed<price||outputFor(selected)>=0);}
    @Override protected boolean canWork(){return !changing&&!hasHeldReplicationData()&&!paused&&!selected.isEmpty()&&!patternMissing&&price>0
        &&quotedGeneration>=0&&quotedGeneration==priceGeneration()&&completed<Long.MAX_VALUE&&(network.current()!=null||fitsOutput());}
    /** The UU-matter for the current copy: the network has paid for its own. */
    private double availableUu(){return network.current()!=null?price-processed:credit.creditBuckets()+tank.getFluidAmount()/1000.0;}
    private void finishCopy(){if(network.current()!=null)finishNetworkCopies();else commitOutput();}
    @Override protected void tickProduction(){
        isWorking=false;
        if(!serverThread()||!canWork())return;
        changing=true;
        try{
            var job=network.current();
            if(job!=null)job.tick();
            if(processed>=price){finishCopy();return;}
            if(pendingUu==0){
                // 0.1.11.261: whole steps, as many as the speed, the UU and the EU allow, so a copy costs the same at any speed
                double remaining=price-processed,available=availableUu();
                if(available<Math.min(BASE_RATE,remaining)||energyStorage.getAmount()<stepEu)return;
                double wanted=getSpeed()+stepCarry;
                int steps=Math.max(1,(int)Math.floor(wanted+1e-9));
                stepCarry=Math.max(0,Math.min(1,wanted-steps));
                steps=(int)Math.min(Math.min(steps,Math.max(1,energyStorage.getAmount()/stepEu)),Math.max(1,Math.ceil(remaining/BASE_RATE-1e-9)));
                while(steps>1&&available<Math.min(steps*BASE_RATE,remaining))steps--;
                pendingUu=Math.min(steps*BASE_RATE,remaining);pendingEu=steps*stepEu;
            }
            long due=pendingEu-paidEu;
            if(availableUu()<pendingUu||energyStorage.getAmount()<due)return;
            long received=energyStorage.consumeEnergyInternal(due,false);
            if(received<0||received>due){hold("Invalid energy receipt");return;}
            paidEu+=received;ContainerToTank.markUnsaved(this);
            if(paidEu!=pendingEu)return;
            boolean paid=job!=null||credit.consume(pendingUu,new IndependentUuBuffer.FluidPort(){
                public int availableMilliBuckets(){return tank.getFluidAmount();}
                public int drainMilliBuckets(int requested){return tank.drain(requested,IFluidHandler.FluidAction.EXECUTE).getAmount();}
            });
            if(!paid)return;
            processed=Math.min(price,processed+pendingUu);pendingUu=0;pendingEu=0;paidEu=0;isWorking=true;lastWorkedTick=level.getGameTime();
            if(processed>=price)finishCopy();
            updateProgress();ContainerToTank.markUnsaved(this);
        }finally{changing=false;}
    }
    private void commitOutput(){
        int slot=outputFor(selected);
        if(slot<0)return;
        var before=itemHandler.getStackInSlot(slot).copy();
        var after=selected.copyWithCount(before.isEmpty()?1:before.getCount()+1);
        if(itemHandler.scexCommitSlots(new int[]{slot},new ItemStack[]{before},new ItemStack[]{after},()->{
            processed=0;completed++;selectionDirty=true;queue.made(selectedRow);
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
    // ---- 0.1.11.263: copies for an item network

    /** The connection, null without one. */
    public @Nullable ReplicatorNetwork networkLink(){return link;}
    public NetworkCopies network(){return network;}
    public boolean isNetworkOnline(){return link!=null&&link.online();}
    /** The pattern an item is offered with: copies at once, and whole mB for all of them. Null without a price. */
    public @Nullable ReplicationPatternItem.Pattern networkPattern(ItemStack item){
        double each=priceOf(item);
        if(!(each>0))return null;
        int count=NetworkCopies.batch(item,each);
        return new ReplicationPatternItem.Pattern(item.copyWithCount(1),count,Math.max(1,NetworkCopies.wholeMb(each*count)));
    }
    /**
     * Whether it takes on more copies: none are waiting, the player's queue has nothing to make, and the current ones (only
     * ever the network's) are done within a second. So several machines share a job.
     */
    public boolean canTakeNetworkCopies(){
        if(!mayEdit()||!network.enabled()||paused||!canWorkRedstone()||network.waiting()!=null||legacyMode!=WorkMode.STOPPED||issuesDirty&&!queue.isEmpty())return false;
        for(var row:queue.rows())if(row.issue()==ReplicationQueue.READY||row.issue()==ReplicationQueue.NO_PATTERN&&!neighboursLoaded())return false;
        if(!hasPaidCopy())return true;
        var job=network.current();
        return job!=null&&Math.max(job.ticksLeft(),Math.ceil((price-processed)/BASE_RATE)/getSpeed())<=20;
    }
    /** Takes on copies that the network has paid for, when the pattern, the price and the settings still allow it. */
    public boolean takeNetworkCopies(ReplicationPatternItem.Pattern wanted){
        if(!canTakeNetworkCopies()||network.excluded(wanted.item())||!hasPatternFor(wanted.item()))return false;
        var now=networkPattern(wanted.item());
        if(now==null||now.count()!=wanted.count()||now.mb()!=wanted.mb())return false;
        network.accept(wanted.item(),wanted.count(),priceOf(wanted.item())*wanted.count(),wanted.mb()/1000.0);
        selectionDirty=true;ContainerToTank.markUnsaved(this);wakeFromIdleSleep();
        return true;
    }
    /** The copies go into the network, else into the output slots, where they are counted for it. */
    private void finishNetworkCopies(){
        var job=network.current();
        if(job.ticksLeft()>0){isWorking=true;lastWorkedTick=level.getGameTime();return;}
        ItemStack item=job.item();
        while(job.undelivered()>0){
            int sent=link==null?0:link.insert(item,job.undelivered());
            job.delivered(sent);
            if(job.undelivered()<=0)break;
            int slot=outputFor(item);
            if(slot<0){ContainerToTank.markUnsaved(this);return;}
            var before=itemHandler.getStackInSlot(slot).copy();
            int room=Math.min(itemHandler.getSlotLimit(slot),item.getMaxStackSize())-before.getCount(),count=Math.min(room,job.undelivered());
            if(!itemHandler.scexCommitSlots(new int[]{slot},new ItemStack[]{before},new ItemStack[]{item.copyWithCount(before.getCount()+count)},()->{
                job.delivered(count);network.owe(item,count);
            }))return;
        }
        completed+=job.count();network.finish();
        processed=0;selected=ItemStack.EMPTY;selectedRow=0;price=0;selectionDirty=true;returnTimer=0;
        ContainerToTank.markUnsaved(this);
        com.miophas.singularity_iteration.core.api.advancement.MioAchievements.at(level,worldPosition,"picard_order","replicator_used");
    }
    private int present(ItemStack item){
        int count=0;
        for(int slot:OUTPUT_SLOTS){var out=itemHandler.getStackInSlot(slot);if(ItemStack.isSameItemSameComponents(out,item))count+=out.getCount();}
        return count;
    }
    private void clampOwed(){network.clampOwed(this::present);}
    private void networkTick(){
        if(link==null&&level!=null&&!isRemoved()){
            link=com.miophas.singularity_iteration.common.integration.ae2.Ae2Plugin.connect(this,linkData);
            if(link!=null)invalidateCapabilities();
        }
        if(link==null)return;
        if(owedDirty){owedDirty=false;clampOwed();}
        if(--linkTimer<=0){linkTimer=20;link.update();}
        if(--returnTimer<=0){returnTimer=10;returnToNetwork();}
    }
    /** Gives the network its items from the output slots and the whole mB of its UU-matter. */
    private void returnToNetwork(){
        if(!link.online()||!network.owes()&&network.credit()<.001-1e-12)return;
        changing=true;
        try{
            for(ItemStack item:network.owedItems())for(int slot:OUTPUT_SLOTS){
                var before=itemHandler.getStackInSlot(slot).copy();
                int count=Math.min(before.getCount(),network.owed(item));
                if(count<=0||!ItemStack.isSameItemSameComponents(before,item))continue;
                int sent=link.insert(item,count);
                if(sent<=0)break;
                itemHandler.scexCommitSlots(new int[]{slot},new ItemStack[]{before},new ItemStack[]{sent>=before.getCount()?ItemStack.EMPTY:before.copyWithCount(before.getCount()-sent)},
                    ()->network.owe(item,-sent));
            }
            int mb=(int)Math.min(Integer.MAX_VALUE,Math.floor(network.credit()*1000+1e-9));
            if(mb>0)network.addCredit(-link.insertUu(mb)/1000.0);
            ContainerToTank.markUnsaved(this);
        }finally{changing=false;}
    }
    private void networkChanged(){linkTimer=0;ContainerToTank.markUnsaved(this);wakeFromIdleSleep();}
    public boolean setNetworkEnabled(boolean value){
        if(!mayEdit())return false;
        network.setEnabled(value);networkChanged();return true;
    }
    public boolean setNetworkPriority(int value){
        if(!mayEdit()||Math.abs((long)value)>NetworkCopies.MAX_PRIORITY)return false;
        network.setPriority(value);networkChanged();return true;
    }
    public boolean setNetworkExcluded(ItemStack item,boolean value){
        if(!mayEdit()||!network.setExcluded(item,value))return false;
        networkChanged();return true;
    }
    private void unlink(){
        if(link==null)return;
        linkData=new CompoundTag();link.save(linkData);link.destroy();link=null;
    }
    @Override public void setRemoved(){unlink();super.setRemoved();}
    @Override public void onChunkUnloaded(){unlink();super.onChunkUnloaded();}

    // ---- 0.1.11.262: the queue
    public ReplicationQueue queue(){return queue;}
    /** The row of the current copy, 0 for none. */
    public int currentRow(){return selectedRow;}
    public ItemStack currentItem(){return selected.copy();}
    public boolean isPaused(){return paused;}
    private boolean mayEdit(){return serverThread()&&!changing&&!hasHeldReplicationData();}
    public void setPaused(boolean value){
        if(!mayEdit()||paused==value)return;
        paused=value;if(value)isWorking=false;queueChanged();
    }
    /** Puts {@code count} copies (0: endless) of one of the {@link #patterns()} at the end. */
    public boolean addToQueue(ItemStack item,int count){
        if(!mayEdit()||!hasPatternFor(item)||trustedQuote(item)==null||queue.add(item,count,false)==null)return false;
        queueChanged();return true;
    }
    /** Removes a row. A copy of it that has begun ends; the UU it paid goes back to the balance. */
    public boolean removeFromQueue(int id){
        if(!mayEdit()||!queue.remove(id))return false;
        if(selectedRow==id){if(hasPaidCopy())abandonCopy();else{selected=ItemStack.EMPTY;selectedRow=0;price=0;updateProgress();}}
        queueChanged();return true;
    }
    public boolean moveInQueue(int id,int by){
        if(!mayEdit()||!queue.move(id,by))return false;
        queueChanged();return true;
    }
    /** The price of a pattern, 0 for none. */
    public double priceOf(ItemStack item){var quote=trustedQuote(item);return quote==null?0:quote.buckets();}
    /** The EU of a copy at {@code buckets}. */
    public long copyEu(ItemStack item,double buckets){return UuCopyCost.eu(buckets,euPerCopy(item));}

    // the three buttons until 0.1.11.261; Single and Loop add the pattern that they would have copied
    public void stopGeneration(){setWorkMode(0);}
    public void generateOnce(){setWorkMode(1);}
    public void loopGeneration(){setWorkMode(2);}
    /** 0: pauses, and when paused empties the queue; 1 and 2: go on, with a row of one or an endless one when there is none. */
    public void setWorkMode(int value){
        if(!mayEdit()||value<0||value>=3)return;
        if(value==0){
            if(!paused&&(hasPaidCopy()||!queue.isEmpty())){setPaused(true);return;}
            for(var row:queue.rows())removeFromQueue(row.id());
            if(hasPaidCopy()&&network.current()==null)abandonCopy();
            return;
        }
        setPaused(false);
        if(queue.isEmpty()){
            ItemStack item=firstPattern();
            if(!item.isEmpty()&&queue.add(item,value==1?1:ReplicationQueue.ENDLESS,false)!=null)queueChanged();
        }
    }
    public WorkMode getWorkMode(){
        var rows=queue.rows();
        if(paused||rows.isEmpty())return WorkMode.STOPPED;
        return rows.getFirst().total()==1?WorkMode.SINGLE:WorkMode.LOOP;
    }
    /**
     * Copying: a 0.1 mB step was paid in the last second. 0.1.10.14: {@code isWorking} alone is true only
     * on the tick a step completes, so with EU arriving slower than a step the lamp and the GUI status flickered off.
     */
    public boolean isReplicating(){return isWorking||!paused&&canWorkRedstone()&&!selected.isEmpty()&&!patternMissing&&level!=null&&level.getGameTime()-lastWorkedTick<=20;}
    /** 0.1.11.219: what the status line shows (STATUS_*): why the machine copies, waits or stands. */
    public int statusCode(){
        if(hasHeldReplicationData())return STATUS_HELD;
        if(isReplicating())return STATUS_REPLICATING;
        boolean paid=hasPaidCopy();
        if(paid&&patternMissing)return STATUS_PATTERN_PAUSED;
        if(paused)return STATUS_PAUSED;
        if(!canWorkRedstone())return isRemotelyDisabled()?STATUS_REMOTE:STATUS_REDSTONE;
        if(selected.isEmpty())return queue.isEmpty()?STATUS_STOPPED:STATUS_NO_PATTERN;
        if(!fitsOutput())return STATUS_OUTPUT_FULL;
        if(processed>=price)return STATUS_READY;
        if(pendingUu==0&&availableUu()<Math.min(BASE_RATE,price-processed))return STATUS_NO_UU;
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
    @Override public Component getDisplayName(){return Component.translatable("container.siteration.replicator_elc");}
    @Override public AbstractContainerMenu createMenu(int id,Inventory inventory,Player player){return new ReplicatorElcMenu(id,inventory,this);}
    public ContainerData getContainerData(){return new ContainerData(){
        public int getCount(){return DATA_COUNT;}
        public int get(int i){if(i<0||i>=DATA_COUNT)throw new IndexOutOfBoundsException(i);if(level!=null&&level.isClientSide())return clientData[i];return switch(i){
            case 0->progress;case 1->10000;case 2->isReplicating()?1:0;case 3->(int)Math.min(Integer.MAX_VALUE,energyStorage.getAmount());
            case 4->(int)Math.min(Integer.MAX_VALUE,energyStorage.getCapacity());case 5->tank.getFluidAmount();case 6->UUMATTER_CAPACITY;case 7->getWorkMode().ordinal();
            case 8->statusCode();case 9->tenths(processed);case 10->tenths(price);case 11->tenths(credit.creditBuckets());
            case 12->queue.rows().size();case 13->(int)Math.round(getSpeed()*100);default->(int)Math.min(Integer.MAX_VALUE,getEffectiveEnergyPerTick());};}
        public void set(int i,int v){if(i<0||i>=DATA_COUNT)throw new IndexOutOfBoundsException(i);clientData[i]=v;}
    };}
    /** Buckets as 0.1 mB units for the screen (rounded down, capped). */
    private static int tenths(double buckets){return (int)Math.min(Integer.MAX_VALUE,Math.max(0,Math.floor(buckets*10000+1e-6)));}
    // ---- 0.1.8.4: build orders. A Blueprint Builder that runs out of a material asks an idle
    // replicator nearby to make it from a stored pattern (UU matter and energy of this machine, the
    // usual price); the builder drones collect from the output slots. 0.1.11.262: an order is a row
    // of the queue, taken only while the queue is empty and not paused.
    /** True if the pattern of {@code item} is in the memory crystal or an adjacent pattern storage. */
    private boolean hasPatternFor(ItemStack item){
        var memory=itemHandler.getStackInSlot(MEMORY_SLOT);
        if(memory.getCount()==1&&memory.getItem() instanceof mio_icif_memory crystal&&ItemStack.isSameItemSameComponents(crystal.getStoredItemStack(memory),item))return true;
        for(var storage:storages())if(storage.hasPattern(item))return true;
        return false;
    }
    /** True if a build order for {@code item} would be accepted now (or one is already running for it). */
    public boolean canTakeOrder(ItemStack item){
        if(item.isEmpty()||!serverThread()||changing||hasHeldReplicationData())return false;
        var order=queue.builderRow();
        if(order!=null)return order.is(item);
        if(paused||!queue.isEmpty()||legacyMode!=WorkMode.STOPPED||hasPaidCopy()||network.waiting()!=null||outputFor(item)<0)return false;
        return hasPatternFor(item)&&trustedQuote(item.copyWithCount(1))!=null;
    }
    /** Adds {@code count} copies of {@code item} to the build order (at most 64 open). Returns false if refused. */
    public boolean placeOrder(ItemStack item,int count){
        if(count<=0||!canTakeOrder(item))return false;
        var order=queue.builderRow();
        if(order==null){if(queue.add(item,Math.min(64,count),true)==null)return false;}
        else queue.raise(order,count,64);
        queueChanged();return true;
    }
    /** Copies of {@code item} still to make for the build order (0 without an order for it). */
    public int orderLeft(net.minecraft.world.item.Item item){var order=queue.builderRow();return order!=null&&order.item().is(item)?order.left():0;}
    /** Count of {@code item} waiting in the output slots. */
    public int outputCount(net.minecraft.world.item.Item item){
        if(changing||hasHeldReplicationData())return 0;
        int count=0;for(int slot:OUTPUT_SLOTS){var out=itemHandler.getStackInSlot(slot);if(out.is(item))count+=out.getCount();}
        return count;
    }
    /** Takes up to {@code max} of {@code item} from an output slot (builder drones), all with the same components. */
    public ItemStack takeOutput(net.minecraft.world.item.Item item,int max){
        if(max<=0||changing||hasHeldReplicationData())return ItemStack.EMPTY;
        ItemStack taken=ItemStack.EMPTY;
        for(int slot:OUTPUT_SLOTS){
            var out=itemHandler.getStackInSlot(slot);
            if(!out.is(item)||!taken.isEmpty()&&!ItemStack.isSameItemSameComponents(out,taken))continue;
            int room=Math.min(max,out.getMaxStackSize())-taken.getCount();
            if(room<=0)break;
            var part=itemHandler.extractItem(slot,room,false);
            if(taken.isEmpty())taken=part;else taken.grow(part.getCount());
        }
        return taken;
    }
    private void hold(String why){held=new CompoundTag();held.putString("reason",why);isWorking=false;ContainerToTank.markUnsaved(this);}
    @Override public void saveAdditional(CompoundTag tag,HolderLookup.Provider registries){
        super.saveAdditional(tag,registries);var own=new CompoundTag();own.putInt("version",1);own.put("credit",credit.save());
        own.put("tank",BlockStorageData.saveInventory(tank, registries));if(!selected.isEmpty())own.put("item",StackNbt.save(selected, registries));
        own.putDouble("price",price);own.putDouble("processed",processed);own.putDouble("pending_uu",pendingUu);own.putLong("pending_eu",pendingEu);
        own.putLong("paid_eu",paidEu);own.putLong("completed",completed);own.putInt("mode",getWorkMode().ordinal());
        if(held!=null)own.put("held",held.copy());tag.put(SAVE_KEY,own);
        // an empty queue is not saved, except beside a copy or a pause: without it the state would be read as an older one
        if(!queue.isEmpty()||paused||hasPaidCopy()||!selected.isEmpty()||legacyMode!=WorkMode.STOPPED){
            var saved=new CompoundTag();saved.put("rows",queue.save(registries));saved.putInt("current",selectedRow);
            if(paused)saved.putBoolean("paused",true);
            if(legacyMode!=WorkMode.STOPPED)saved.putInt("legacy",legacyMode.ordinal());
            tag.put(QUEUE_KEY,saved);
        }
        var networkTag=network.save(registries);
        if(networkTag!=null){
            // a connection that was never allowed has nothing worth saving
            if(network.enabled()){
                var connection=linkData;
                if(link!=null){connection=new CompoundTag();link.save(connection);}
                networkTag.put("link",connection.copy());
            }
            tag.put(NETWORK_KEY,networkTag);
        }
    }
    @Override public void loadAdditional(CompoundTag tag,HolderLookup.Provider registries){
        super.loadAdditional(tag,registries);held=null;selected=ItemStack.EMPTY;selectedRow=0;paused=false;legacyMode=WorkMode.STOPPED;queue.clear();issuesDirty=true;price=processed=pendingUu=0;paidEu=pendingEu=completed=0;
        tank.setFluid(FluidStack.EMPTY);selectionDirty=true;quotedGeneration=-1;lastTick=Long.MIN_VALUE;
        patternChanged=false;   // loading the inventory is not a player changing the crystal
        var networkTag=tag.getCompoundOrEmpty(NETWORK_KEY);network.load(networkTag,registries);owedDirty=true;
        linkData=networkTag.getCompoundOrEmpty("link").copy();
        boolean current=com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, QUEUE_KEY, Tag.TAG_COMPOUND);
        if(current){
            var saved=tag.getCompoundOrEmpty(QUEUE_KEY);
            queue.load(saved.getListOrEmpty("rows"),registries);
            selectedRow=saved.getIntOr("current", 0);paused=saved.getBooleanOr("paused", false);
            legacyMode=WorkMode.values()[Math.max(0,Math.min(2,saved.getIntOr("legacy", 0)))];
        }
        ItemStack order=ItemStack.EMPTY;int orderLeft=0;
        if(!current&&com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, ORDER_KEY, Tag.TAG_COMPOUND)){
            var o=tag.getCompoundOrEmpty(ORDER_KEY);
            order=StackNbt.parseOptional(registries,o.getCompoundOrEmpty("item")).copyWithCount(1);
            orderLeft=Math.max(0,Math.min(64,o.getIntOr("left", 0)));
        }
        if(!com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, SAVE_KEY, Tag.TAG_COMPOUND)){repairNetwork();isWorking=false;return;}   // item/pick-block data or empty: fresh machine
        var own=tag.getCompoundOrEmpty(SAVE_KEY);
        var allowed=java.util.Set.of("version","credit","tank","item","price","processed","pending_uu","pending_eu","paid_eu","completed","mode","held");
        boolean schema=allowed.containsAll(own.keySet())&&com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(own, "mode", Tag.TAG_INT)
            &&(!own.contains("item")||com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(own, "item", Tag.TAG_COMPOUND))&&(!own.contains("held")||com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(own, "held", Tag.TAG_COMPOUND));
        for(String key:new String[]{"price","processed","pending_uu"})schema&=com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(own, key, Tag.TAG_DOUBLE);
        for(String key:new String[]{"pending_eu","paid_eu","completed"})schema&=com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(own, key, Tag.TAG_LONG);
        if(!schema||!com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(own, "version", Tag.TAG_INT)||own.getIntOr("version", 0)!=1||!com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(own, "credit", Tag.TAG_COMPOUND)||!com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(own, "tank", Tag.TAG_COMPOUND)){
            held=tag.copy();isWorking=false;return;
        }
        if(!credit.load(own.getCompoundOrEmpty("credit"))){held=tag.copy();isWorking=false;return;}
        LegacyNbt.readTank(tank, registries, own.getCompoundOrEmpty("tank"));
        if(!own.getCompoundOrEmpty("tank").isEmpty()&&tank.isEmpty()||!tank.isEmpty()&&(tank.getFluid().getFluid()!=uuFluid()||tank.getFluidAmount()>UUMATTER_CAPACITY)){held=tag.copy();isWorking=false;return;}
        selected=com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(own, "item", Tag.TAG_COMPOUND)?StackNbt.parseOptional(registries,own.getCompoundOrEmpty("item")):ItemStack.EMPTY;
        price=own.getDoubleOr("price", 0.0D);processed=own.getDoubleOr("processed", 0.0D);pendingUu=own.getDoubleOr("pending_uu", 0.0D);pendingEu=own.getLongOr("pending_eu", 0L);paidEu=own.getLongOr("paid_eu", 0L);completed=own.getLongOr("completed", 0L);int modeId=own.getIntOr("mode", 0);
        if(!Double.isFinite(price)||price<0||!Double.isFinite(processed)||processed<0||processed>price||!Double.isFinite(pendingUu)||pendingUu<0||pendingUu>BASE_RATE*(UuCopyCost.MAX_STEPS+1)
            ||pendingUu>price-processed||pendingEu<0||pendingEu>MAX_STEP_EU*(UuCopyCost.MAX_STEPS+1)||(pendingEu==0)!=(pendingUu==0)||paidEu<0||paidEu>pendingEu||completed<0||modeId<0||modeId>2
            ||!selected.isEmpty()&&!StoredPattern.valid(selected,price,0)||selected.isEmpty()&&(price!=0||processed!=0||pendingUu!=0||paidEu!=0||pendingEu!=0)){
            held=tag.copy();isWorking=false;return;
        }
        repairNetwork();
        if(!current)loadOlder(WorkMode.values()[modeId],order,orderLeft);
        if(com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(own, "held", Tag.TAG_COMPOUND))com.miophas.singularity_iteration.common.Singularity_Iteration.LOGGER.warn("Replicator at {}: discarding held record {} on load",worldPosition,own.getCompoundOrEmpty("held"));
        isWorking=false;updateProgress();
    }
    /** The copies for the network and the current copy are saved apart: when they do not fit, the UU-matter stays the network's. */
    private void repairNetwork(){
        var job=network.current();
        if(job!=null&&(selectedRow!=NETWORK_ROW||!ItemStack.isSameItemSameComponents(job.item(),selected)||Double.compare(price,job.price())!=0)){
            network.addCredit(job.paid());network.drop();job=null;
            if(selectedRow!=NETWORK_ROW)return;
            selected=ItemStack.EMPTY;selectedRow=0;price=processed=pendingUu=0;pendingEu=paidEu=0;
        }else if(job==null&&selectedRow==NETWORK_ROW){
            network.addCredit(processed);
            selected=ItemStack.EMPTY;selectedRow=0;price=processed=pendingUu=0;pendingEu=paidEu=0;
        }
    }
    /**
     * A save of 0.1.11.261 or older: Single becomes a row of one, Loop an endless one, a build order its own row; a copy that
     * Stop had paused becomes a paused row of one.
     */
    private void loadOlder(WorkMode mode,ItemStack order,int orderLeft){
        boolean paid=hasPaidCopy();
        ReplicationQueue.Row row=null;
        if(!order.isEmpty()&&orderLeft>0){
            // a paid copy of something else goes first, as it did
            if(paid&&!ItemStack.isSameItemSameComponents(order,selected))row=queue.add(selected,1,false);
            var ordered=queue.add(order,orderLeft,true);
            if(row==null)row=ordered;
        }else if(!selected.isEmpty()&&(paid||mode!=WorkMode.STOPPED)){
            row=queue.add(selected,mode==WorkMode.LOOP?ReplicationQueue.ENDLESS:1,false);
        }else legacyMode=mode;
        paused=mode==WorkMode.STOPPED&&paid;
        selectedRow=row==null?0:row.id();
        if(row==null){selected=ItemStack.EMPTY;price=0;}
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
