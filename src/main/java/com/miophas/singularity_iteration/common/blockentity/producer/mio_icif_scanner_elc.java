// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_memory;
import com.miophas.singularity_iteration.common.menu.producer.ScannerElcMenu;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.miophas.singularity_iteration.common.processing.IndependentScanSession;
import com.miophas.singularity_iteration.common.processing.StoredPattern;
import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.core.runtime.uu.UuScanResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Independent adapter from observed scan work to owned progress, inventory and authoritative prices. */
public class mio_icif_scanner_elc extends AbstractProcessingMachineBlockEntity {
    public static final int SLOT_COUNT=3,SCANNER_SLOT=0,BATTERY_SLOT=1,MEMORY_SLOT=2;
    public static final long DEFAULT_CAPACITY=512000,DEFAULT_MAX_RECEIVE=512,DEFAULT_MAX_EXTRACT=0;
    public static final int DEFAULT_SCAN_TIME=1650;   // 3,300 before 0.1.11.455
    public static final long DEFAULT_ENERGY_PER_TICK=256,TOTAL_ENERGY_COST=DEFAULT_SCAN_TIME*DEFAULT_ENERGY_PER_TICK;
    /**
     * What the screen says. The pattern has no place: NO_STORAGE (neither a crystal nor a pattern storage), CRYSTAL_USED (another
     * pattern is on the crystal), STORAGE_FULL. COMPLETED: a finished pattern waits for a place.
     */
    public enum State { IDLE,SCANNING,NO_ENERGY,NO_STORAGE,COMPLETED,FAILED,CRYSTAL_USED,ALREADY_RECORDED,STORAGE_FULL,SAVED_CRYSTAL,SAVED_STORAGE }
    /** Compatibility shell over the core scan-result value model. */
    public static class ScanResult extends UuScanResult {
        public ScanResult(ItemStack item,double buckets,long energy){super(item,buckets,energy);}
        /** Compatibility only. Machine persistence always supplies its actual registry provider. */
        public CompoundTag serializeNBT(){return new StoredPattern(item,uuMatterCostBuckets,energyCost).save(compatRegistries());}
        public static ScanResult deserializeNBT(CompoundTag tag){var value=StoredPattern.load(tag,compatRegistries());return value==null?null:new ScanResult(value.item(),value.buckets(),value.energy());}
        private static HolderLookup.Provider compatRegistries(){
            var server=ServerLifecycleHooks.getCurrentServer();
            return server==null?RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY):server.registryAccess();
        }
    }
    private static final String SAVE_KEY="scex_scanner_v1";
    private static final SlotLayout LAYOUT=SlotLayout.builder().scanner().battery().memory().build();
    private IndependentScanSession session;
    private StoredPattern result;
    /** 0.1.11.442: the pattern that was saved last, on the screen until the next item comes. */
    private ItemStack saved=ItemStack.EMPTY;
    private CompoundTag held;
    private boolean changing;
    private long lastTick=Long.MIN_VALUE;
    private State state=State.IDLE;
    private final IItemHandlerModifiable guardedItems=new LockedItems(itemHandler,this::locked);
    public mio_icif_scanner_elc(BlockPos pos,BlockState state){this(pos,state,mio_icif_block_entities.SCANNER_ELC_ENTITY_TYPE.get());}
    public mio_icif_scanner_elc(BlockPos pos,BlockState state,BlockEntityType<?> type){
        super(pos,state,type,DEFAULT_CAPACITY,DEFAULT_MAX_RECEIVE,0,DEFAULT_SCAN_TIME,LAYOUT,DEFAULT_ENERGY_PER_TICK,CableTier.HV);
        session=newSession();
    }
    private IndependentScanSession newSession(){return new IndependentScanSession(()->level==null||serverThread(),DEFAULT_SCAN_TIME,DEFAULT_ENERGY_PER_TICK,()->ContainerToTank.markUnsaved(this));}
    protected boolean serverThread(){return level instanceof ServerLevel s&&s.getServer().isSameThread();}
    protected long gameTime(){return level.getGameTime();}
    protected UuQuoteBook.Quote trustedQuote(ItemStack item){return level instanceof ServerLevel s?UuQuoteBook.quote(s.getServer(),item):null;}

    /**
     * 0.1.10.36: the form of {@code stack} that is scanned and copied: the stack itself when that exact variant has a price, else
     * the item with its default components, so a named, damaged, charged or filled item is scanned as a fresh one and its
     * contents are never copied.
     */
    protected ItemStack scanForm(ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        var exact = stack.copyWithCount(1);
        return !(level instanceof ServerLevel) || trustedQuote(exact) != null ? exact : stack.getItem().getDefaultInstance();
    }
    /** 0.1.11.260: the item whose price the screen shows, as a scan would save it: the scanned one, the one in the slot, or the one just saved. */
    public ItemStack viewedItem() {
        if(result!=null)return result.item();
        var input=itemHandler.getStackInSlot(SCANNER_SLOT);
        return input.isEmpty()&&isSaved()?saved:scanForm(input);
    }
    public boolean hasHeldScanData(){return held!=null||session!=null&&session.state()==IndependentScanSession.State.FAILED;}
    public boolean hasStoredScanData(){return hasHeldScanData()||result!=null||session!=null&&(session.progress()>0||session.paidTick()>0||session.pendingPayment()>0);}
    private boolean active(){return session!=null&&!session.sourceStack().isEmpty()&&session.state()!=IndependentScanSession.State.CANCELLED;}
    /**
     * Slots the GUI may not change. 0.1.10.14: the item being scanned is no longer locked; as in IC2
     * {@code TileEntityScanner}, taking it out ends the scan. Only a finished pattern waiting to be
     * stored keeps the slot. Automation still may not pull the item mid-scan ({@link #canExtractItem}).
     */
    private boolean locked(int slot){return changing||hasHeldScanData()||slot==SCANNER_SLOT&&result!=null;}
    @Override protected MachineItemHandler createItemHandler(SlotLayout layout){
        var handler=new MachineItemHandler(layout){@Override protected void onContentsChanged(int slot){onInventoryChanged(slot);ContainerToTank.markUnsaved(mio_icif_scanner_elc.this);}};
        handler.setValidator(this);return handler;
    }
    @Override public boolean isItemValidForSlot(int slot,ItemStack item){
        if(item.isEmpty())return false;
        return slot==SCANNER_SLOT?item.getCount()==1:slot==MEMORY_SLOT?item.getCount()==1&&item.getItem() instanceof mio_icif_memory:slot==BATTERY_SLOT&&apiIsBattery(item);
    }
    @Override protected int[] getSlotsForDirection(Direction side){return new int[]{SCANNER_SLOT};}
    @Override protected boolean canInsertItem(int slot,ItemStack stack,@Nullable Direction side){return !locked(slot)&&super.canInsertItem(slot,stack,side);}
    @Override protected boolean canExtractItem(int slot,@Nullable Direction side){return !locked(slot)&&!active()&&slot==SCANNER_SLOT;}
    @Override public IItemHandler getItemHandler(){return guardedItems;}
    @Override public IItemHandlerModifiable containerItems(){return guardedItems;}
    @Override public void clearContent(){if(!changing&&!hasStoredScanData())super.clearContent();}
    protected List<mio_icif_pattern_storage> nearbyStorage(){
        var found=new ArrayList<mio_icif_pattern_storage>();
        if(level instanceof ServerLevel s)for(var side:Direction.values()){
            var pos=worldPosition.relative(side);var chunk=s.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
            if(chunk!=null&&chunk.getBlockEntity(pos) instanceof mio_icif_pattern_storage storage&&storage.operational())found.add(storage);
        }
        return found;
    }
    private static boolean blank(ItemStack crystal){
        return crystal.getCount()==1&&crystal.getItem() instanceof mio_icif_memory memory&&!memory.hasData(crystal)&&!crystal.has(DataComponents.CONTAINER);
    }
    /**
     * True when the pattern of this item can be saved now; else {@link #state} says why not. 0.1.11.442: a blank crystal, else a
     * pattern storage beside the machine, also when a written crystal lies in the slot.
     */
    private boolean hasPlace(ItemStack item){
        var crystal=itemHandler.getStackInSlot(MEMORY_SLOT);
        if(blank(crystal))return true;
        if(crystal.getItem() instanceof mio_icif_memory memory&&ItemStack.isSameItemSameComponents(item,memory.getStoredItemStack(crystal))){state=State.ALREADY_RECORDED;return false;}
        var storages=nearbyStorage();
        for(var storage:storages)if(storage.hasPattern(item)){state=State.ALREADY_RECORDED;return false;}
        for(var storage:storages)if(!storage.isFull())return true;
        state=!crystal.isEmpty()?State.CRYSTAL_USED:storages.isEmpty()?State.NO_STORAGE:State.STORAGE_FULL;
        return false;
    }
    @Override protected void tickProduction(){
        isWorking=false;
        if(!serverThread()||changing||gameTime()==lastTick)return;
        lastTick=gameTime();
        if(hasHeldScanData()){recover(held!=null?held.getString("reason"):"scan session failed");return;}
        var raw=itemHandler.getStackInSlot(SCANNER_SLOT);
        // 0.1.11.299: waiting for a storage with the same item and memory slot: looked at again once a second
        if(raw==waitRaw&&itemHandler.getStackInSlot(MEMORY_SLOT)==waitMemory&&lastTick<waitUntil&&lastTick>=waitUntil-STORAGE_RECHECK)return;
        waitRaw=null;
        if(result!=null){save();return;}
        // 0.1.10.36: the scanned form (default components unless that exact variant is priced); the slot itself is committed below
        var input=scanForm(raw);
        // 0.1.10.14: IC2 TileEntityScanner: the item taken out or swapped ends the scan (IDLE, progress 0, no refund).
        if(active()&&(input.isEmpty()||!ItemStack.isSameItemSameComponents(input,session.sourceStack()))){resetScan();state=State.IDLE;return;}
        if(input.isEmpty()){
            // 0.1.11.442: "saved" stays on the screen until the next item comes, or the written crystal is taken out
            if(state==State.SAVED_CRYSTAL&&itemHandler.getStackInSlot(MEMORY_SLOT)!=savedCrystal||!isSaved())state=State.IDLE;
            return;
        }
        var quote=trustedQuote(input);
        // 0.1.11.261: an item that cannot be copied says so at once, without a scan. A scan that began before the prices changed ends.
        if(quote==null){if(active()&&UuQuoteBook.generation(level.getServer())>0)resetScan();state=State.FAILED;return;}
        // 0.1.11.442: without a place for the pattern the scan waits and goes on later (it ended before, and its EU was lost); the
        // item can still be taken out. A pattern that is there already ends it.
        if(!hasPlace(input)){
            if(active()&&state==State.ALREADY_RECORDED)resetScan();
            waitForPlace(raw);
            return;
        }
        if(!active()&&!session.begin(input.copyWithCount(1),quote.buckets(),TOTAL_ENERGY_COST)){state=State.FAILED;return;}
        changing=true;
        try{
            long debit=session.tick(lastTick,new IndependentScanSession.EnergyPort(){
                public long available(){return energyStorage.getAmount();}
                public long consume(long amount){return energyStorage.consumeEnergyInternal(amount,false);}
            });
            isWorking=debit>0;updateProgress();
            state=session.state()==IndependentScanSession.State.WAITING_ENERGY?State.NO_ENERGY:session.state()==IndependentScanSession.State.FAILED?State.FAILED:State.SCANNING;
            if(session.state()==IndependentScanSession.State.COMPLETED){
                var before=raw.copy();var after=raw.copy();after.shrink(1);
                var completed=new StoredPattern(session.sourceStack(),quote.buckets(),TOTAL_ENERGY_COST);
                if(!itemHandler.scexCommitSlots(new int[]{SCANNER_SLOT},new ItemStack[]{before},new ItemStack[]{after},()->{
                    result=completed;session.takeStoredPattern();state=State.COMPLETED;progress=DEFAULT_SCAN_TIME;
                }))hold("Completed scan could not commit its input");
            }
            ContainerToTank.markUnsaved(this);
        }finally{changing=false;}
        if(result!=null)save();
    }
    /** 0.1.11.299: ticks between looks for a storage while one is missing (it looked at its six sides each tick). */
    private static final int STORAGE_RECHECK=20;
    private ItemStack waitRaw,waitMemory;
    private long waitUntil;
    private void waitForPlace(ItemStack raw){waitRaw=raw;waitMemory=itemHandler.getStackInSlot(MEMORY_SLOT);waitUntil=lastTick+STORAGE_RECHECK;}
    /** The crystal that was written last, as it lies in the slot. */
    private ItemStack savedCrystal=ItemStack.EMPTY;
    /**
     * 0.1.11.442: puts the finished pattern on the blank crystal, else into a pattern storage beside the machine, by itself and
     * without a click. While there is no place for it, it waits here, the state says why, and the machine looks again.
     */
    private void save(){
        changing=true;
        try{
            var item=result.item();var quote=trustedQuote(item);
            if(quote==null)state=State.FAILED;
            else if(!hasPlace(item)){if(state==State.NO_STORAGE)state=State.COMPLETED;}
            else if(write(new StoredPattern(item,quote.buckets(),TOTAL_ENERGY_COST))){saved=item;return;}
            else state=State.COMPLETED;
            waitForPlace(itemHandler.getStackInSlot(SCANNER_SLOT));
        }finally{changing=false;ContainerToTank.markUnsaved(this);}
    }
    private boolean write(StoredPattern pattern){
        var before=itemHandler.getStackInSlot(MEMORY_SLOT).copy();
        if(blank(before)){
            var after=before.copy();
            if(!((mio_icif_memory)after.getItem()).tryStoreData(after,pattern.item(),pattern.buckets(),pattern.energy())
                ||!itemHandler.scexCommitSlots(new int[]{MEMORY_SLOT},new ItemStack[]{before},new ItemStack[]{after},()->finish(State.SAVED_CRYSTAL)))return false;
            savedCrystal=itemHandler.getStackInSlot(MEMORY_SLOT);
            return true;
        }
        for(var storage:nearbyStorage())if(storage.storePattern(pattern.legacyView())){finish(State.SAVED_STORAGE);return true;}
        return false;
    }
    private void finish(State next){result=null;session=newSession();progress=0;state=next;waitRaw=null;}
    /** True until the next item comes: the last scan is finished and its pattern is saved. */
    public boolean isSaved(){return state==State.SAVED_CRYSTAL||state==State.SAVED_STORAGE;}
    public void discardResult(){if(serverThread()&&!changing&&!hasHeldScanData()){finish(State.IDLE);isWorking=false;ContainerToTank.markUnsaved(this);}}
    public void reset(){discardResult();}
    public boolean isScanComplete(){return result!=null;}
    public ScanResult getScanResult(){return result==null?null:new ScanResult(result.item(),result.buckets(),result.energy());}
    public ItemStack getScannedItem(){return result==null?session.sourceStack():result.item();}
    public double getUUMatterCost(){var quote=trustedQuote(getScannedItem());return quote==null?0:quote.buckets();}
    public long getEnergyCost(){return getScannedItem().isEmpty()?0:TOTAL_ENERGY_COST;}
    public State getScanState(){return state;}
    public int getStateOrdinal(){return state.ordinal();}
    public int getPercentageDone(){return getProgress()*100/DEFAULT_SCAN_TIME;}
    /** The scan is finished, whether its pattern is saved already or still waits for a place: for comparators and the look of the block. */
    public boolean isDone(){return isScanComplete()||isSaved();}
    /** No upgrade slots, thus no share of overclockers to set. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.overclock");
    }

    /** What {@link #state} says, with the item and the slot. */
    @Override protected void explain(List<MachineProblem> out){
        super.explain(out);
        out.removeIf(p->p.cause()==MachineProblem.Cause.NO_POWER);   // it needs EU only while it scans: State.NO_ENERGY
        switch(state){
            case IDLE->{if(itemHandler.getStackInSlot(SCANNER_SLOT).isEmpty())out.add(MachineProblem.of(MachineProblem.Cause.NO_INPUT).at(SCANNER_SLOT));}
            case NO_ENERGY->out.add(MachineProblem.of(MachineProblem.Cause.NO_POWER).amount(energyStorage.getAmount(),DEFAULT_ENERGY_PER_TICK,MachineProblem.Unit.EU));
            case NO_STORAGE,COMPLETED->out.add(MachineProblem.of(MachineProblem.Cause.NO_PART).about(Explain.about("pattern_place")).at(MEMORY_SLOT));
            case CRYSTAL_USED->out.add(Explain.item(MachineProblem.Cause.OUTPUT_FULL,itemHandler,MEMORY_SLOT));
            case STORAGE_FULL->out.add(MachineProblem.of(MachineProblem.Cause.OUTPUT_FULL).about(Component.translatable("block.mio_icif.producer.block_pattern_storage"))
                .amount(mio_icif_pattern_storage.MAX_PATTERNS,mio_icif_pattern_storage.MAX_PATTERNS,MachineProblem.Unit.ITEMS));
            case FAILED->out.add(MachineProblem.of(MachineProblem.Cause.NO_RECIPE).about(viewedItem().getHoverName()).at(SCANNER_SLOT));
            case ALREADY_RECORDED,SAVED_CRYSTAL,SAVED_STORAGE->out.add(MachineProblem.of(MachineProblem.Cause.DONE).about(viewedItem().getHoverName()));
            case SCANNING->{}
        }
    }

    @Override protected void checkInputChanged(){/* Session owns the input until explicit cancellation or completion. */}
    @Override protected boolean shouldResetProgress(){return false;}
    @Override protected void doWork(){tickProduction();}
    @Override protected boolean canWork(){return !hasHeldScanData()&&result==null;}
    @Override protected void updateProgress(){progress=result==null?session.progress():DEFAULT_SCAN_TIME;maxProgress=DEFAULT_SCAN_TIME;}
    @Override public int getMaxProgress(){return DEFAULT_SCAN_TIME;}
    /**
     * Inconsistent scan bookkeeping used to lock the scanner forever ("paused: save data or debit
     * record needs checking"). It now recovers instead: the unfinished scan is cancelled (energy
     * already spent is not refunded, nothing is duplicated), the item stays in its slot and the
     * scanner returns to idle. The reason is logged for diagnostics.
     */
    private void hold(String reason){recover(reason);}
    /** IC2 {@code reset()}: the unfinished scan ends; the energy spent is not refunded, the item stays in its slot. */
    private void resetScan(){session=newSession();progress=0;isWorking=false;ContainerToTank.markUnsaved(this);}
    /**
     * 0.1.10.14: the scanner is being broken. As in IC2, an unfinished scan ends there and the block
     * spills its slots; only a finished pattern waiting to be stored still travels in the dropped scanner.
     */
    public void abandonScan(){
        if(result!=null)return;
        held=null;resetScan();state=State.IDLE;
    }
    private void recover(String reason){
        Singularity_Iteration.LOGGER.warn("Pattern scanner at {} recovered from an inconsistent scan state: {}",worldPosition,reason);
        held=null;session=newSession();progress=0;state=State.IDLE;isWorking=false;ContainerToTank.markUnsaved(this);
    }
    @Override
    protected void state(StateIO s) {
        super.state(s);
        CompoundTag tag = s.tag();
        if (s.saving()) {
            var own=new CompoundTag();own.putInt("version",1);own.put("session",session.save(s.registries()));
            if(result!=null)own.put("result",result.save(s.registries()));if(held!=null)own.put("held",held.copy());tag.put(SAVE_KEY,own);
        }
        if (s.loading() && !s.receiving()) {
            session=newSession();result=null;held=null;isWorking=false;state=State.IDLE;lastTick=Long.MIN_VALUE;
            if(!tag.contains(SAVE_KEY,Tag.TAG_COMPOUND)){state=State.IDLE;updateProgress();return;}
            var own=tag.getCompound(SAVE_KEY);
            boolean valid=Set.of("version","session","result","held").containsAll(own.getAllKeys())
                &&own.contains("version",Tag.TAG_INT)&&own.getInt("version")==1&&own.contains("session",Tag.TAG_COMPOUND)
                &&(!own.contains("result")||own.contains("result",Tag.TAG_COMPOUND))&&(!own.contains("held")||own.contains("held",Tag.TAG_COMPOUND));
            if(!valid){state=State.IDLE;updateProgress();return;}
            session.load(own.getCompound("session"),s.registries());
            if(own.contains("result")){result=StoredPattern.load(own.getCompound("result"),s.registries());if(result==null||session.state()!=IndependentScanSession.State.IDLE){held=tag.copy();result=null;}}
            if(own.contains("held")&&held==null)held=own.getCompound("held").copy();
            if(active()&&(itemHandler.getStackInSlot(SCANNER_SLOT).isEmpty()||!ItemStack.isSameItemSameComponents(itemHandler.getStackInSlot(SCANNER_SLOT),session.sourceStack())))held=tag.copy();
            if(hasHeldScanData()&&(level==null||!level.isClientSide())){
                // previously-locked scanners (held record or unreadable session) come back usable
                Singularity_Iteration.LOGGER.warn("Pattern scanner at {}: discarding held scan record on load",worldPosition);
                held=null;session=newSession();
                if(result!=null&&session.state()!=IndependentScanSession.State.IDLE)result=null;
            }
            state=hasHeldScanData()?State.FAILED:result!=null?State.COMPLETED:active()?State.NO_ENERGY:State.IDLE;updateProgress();
        }
    }

    @Override public Component getDisplayName(){return Component.translatable("container.mio_icif.scanner_elc");}
    @Override public AbstractContainerMenu createMenu(int id,Inventory inventory,Player player){return new ScannerElcMenu(id,inventory,this);}
    public static void tick(Level level,BlockPos pos,BlockState state,mio_icif_scanner_elc machine){if(level.isClientSide())return;AbstractProcessingMachineBlockEntity.tick(level,pos,state,machine);machine.syncLit();}

    /** 0.1.11.456: what is seen in its window. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.work(getScannedItem(), ItemStack.EMPTY, 0, 0, true);   // it is only looked at
    }
}
