// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_memory;
import com.miophas.singularity_iteration.common.menu.producer.ScannerElcMenu;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.miophas.singularity_iteration.common.processing.IndependentScanSession;
import com.miophas.singularity_iteration.core.runtime.processing.PatternMenuData;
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
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

/** Independent adapter from observed scan work to owned progress, inventory and authoritative prices. */
public class mio_icif_scanner_elc extends AbstractProcessingMachineBlockEntity {
    public static final int SLOT_COUNT=3,SCANNER_SLOT=0,BATTERY_SLOT=1,MEMORY_SLOT=2;
    public static final long DEFAULT_CAPACITY=512000,DEFAULT_MAX_RECEIVE=512,DEFAULT_MAX_EXTRACT=0;
    public static final int DEFAULT_SCAN_TIME=3300;
    public static final long DEFAULT_ENERGY_PER_TICK=256,TOTAL_ENERGY_COST=844800;
    public enum State { IDLE,SCANNING,NO_ENERGY,NO_STORAGE,COMPLETED,FAILED,TRANSFER_ERROR,ALREADY_RECORDED }
    /** Compatibility shell over the core scan-result value model. */
    public static class ScanResult extends com.miophas.singularity_iteration.core.runtime.uu.UuScanResult {
        public ScanResult(ItemStack item,double buckets,long energy){super(item,buckets,energy);}
        /** Compatibility only. Machine persistence always supplies its actual registry provider. */
        public CompoundTag serializeNBT(){return new StoredPattern(item,uuMatterCostBuckets,energyCost).save(compatRegistries());}
        public static ScanResult deserializeNBT(CompoundTag tag){var value=StoredPattern.load(tag,compatRegistries());return value==null?null:new ScanResult(value.item(),value.buckets(),value.energy());}
        private static HolderLookup.Provider compatRegistries(){
            var server=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            return server==null?RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY):server.registryAccess();
        }
    }
    private static final String SAVE_KEY="scex_scanner_v1";
    private static final SlotLayout LAYOUT=SlotLayout.builder().scanner().battery().memory().build();
    private IndependentScanSession session;
    private StoredPattern result;
    private CompoundTag held;
    private boolean changing;
    private long lastTick=Long.MIN_VALUE;
    private State state=State.IDLE;
    private final int[] clientData=new int[16];
    private final IItemHandlerModifiable guardedItems=new IItemHandlerModifiable(){
        public int getSlots(){return itemHandler.getSlots();}
        public ItemStack getStackInSlot(int slot){return itemHandler.getStackInSlot(slot).copy();}
        public int getSlotLimit(int slot){return itemHandler.getSlotLimit(slot);}
        public boolean isItemValid(int slot,ItemStack stack){return !locked(slot)&&itemHandler.isItemValid(slot,stack);}
        public ItemStack insertItem(int slot,ItemStack stack,boolean simulate){return locked(slot)?stack:itemHandler.insertItem(slot,stack,simulate);}
        public ItemStack extractItem(int slot,int count,boolean simulate){return locked(slot)?ItemStack.EMPTY:itemHandler.extractItem(slot,count,simulate);}
        public void setStackInSlot(int slot,ItemStack stack){
            if(locked(slot))return;var before=itemHandler.getStackInSlot(slot);
            boolean taking=stack.isEmpty()||ItemStack.isSameItemSameComponents(before,stack)&&stack.getCount()<=before.getCount();
            if(taking||isItemValid(slot,stack)&&stack.getCount()<=Math.min(getSlotLimit(slot),stack.getMaxStackSize()))itemHandler.setStackInSlot(slot,stack.copy());
        }
    };
    public mio_icif_scanner_elc(BlockPos pos,BlockState state){this(pos,state,mio_icif_block_entities.SCANNER_ELC_ENTITY_TYPE.get());}
    public mio_icif_scanner_elc(BlockPos pos,BlockState state,BlockEntityType<?> type){
        super(pos,state,type,DEFAULT_CAPACITY,DEFAULT_MAX_RECEIVE,0,DEFAULT_SCAN_TIME,LAYOUT,DEFAULT_ENERGY_PER_TICK,CableTier.HV);
        session=newSession();
    }
    private IndependentScanSession newSession(){return new IndependentScanSession(()->level==null||serverThread(),DEFAULT_SCAN_TIME,DEFAULT_ENERGY_PER_TICK,()->ContainerToTank.markUnsaved(this));}
    protected boolean serverThread(){return level instanceof ServerLevel s&&s.getServer().isSameThread();}
    protected long gameTime(){return level.getGameTime();}
    protected UuQuoteBook.Quote trustedQuote(ItemStack item){return level instanceof ServerLevel s?UuQuoteBook.quote(s.getServer(),item):null;}
    protected UuQuoteBook.Assessment trustedAssessment(ItemStack item) {
        // Preserve the finite quote port used by existing machine contracts and public adapters.
        var finite = trustedQuote(item);
        if (finite != null) {
            priceSource = level instanceof ServerLevel s && UuQuoteBook.isScanned(s.getServer(), item) ? scannedSource(s, item) : SOURCE_PUBLISHED;
            return new UuQuoteBook.Assessment(UuQuoteBook.Disposition.FINITE, finite, finite.generation(), false);
        }
        if (!(level instanceof ServerLevel s)) return new UuQuoteBook.Assessment(UuQuoteBook.Disposition.UNAVAILABLE, null, -1, false);
        var assessment = UuQuoteBook.classify(s.getServer(), item);
        // 0.1.10.36: an item without a published price (another mod's item): the Scanner works one out - from recipes,
        // else an estimate - and registers it, so the Replicator copies it as it copies any priced item.
        if (assessment.disposition() == UuQuoteBook.Disposition.UNSUPPORTED) {
            var price = com.miophas.singularity_iteration.common.processing.scanner.ScannerPricing.price(s.getServer(), item);
            if (price != null && UuQuoteBook.registerScanned(s.getServer(), item, price.buckets())) {
                com.miophas.singularity_iteration.common.processing.scanner.ScannedPrices.get(s.getServer()).put(item, price);
                var quote = UuQuoteBook.quote(s.getServer(), item);
                if (quote != null) {
                    priceSource = price.source() == com.miophas.singularity_iteration.common.processing.scanner.ScannerPricing.Source.RECIPE
                        ? SOURCE_RECIPE : SOURCE_ESTIMATE;
                    return new UuQuoteBook.Assessment(UuQuoteBook.Disposition.FINITE, quote, quote.generation(), false);
                }
            }
            priceSource = com.miophas.singularity_iteration.common.processing.scanner.ScannerPricing.excluded(s.getServer(), item)
                ? SOURCE_EXCLUDED : SOURCE_NONE;
        }
        return assessment;
    }

    /** 0.1.10.36: where the price of the scanned item comes from (synced, shown by the GUI). */
    public static final int SOURCE_PUBLISHED = 0, SOURCE_RECIPE = 1, SOURCE_ESTIMATE = 2, SOURCE_EXCLUDED = 3;
    /** 0.1.11.258: nothing to price the item from (no recipe, written material or price), so it cannot be copied. */
    public static final int SOURCE_NONE = 4;
    private int priceSource = SOURCE_PUBLISHED;

    private static int scannedSource(ServerLevel level, ItemStack item) {
        var saved = com.miophas.singularity_iteration.common.processing.scanner.ScannedPrices.get(level.getServer()).get(item);
        return saved != null && saved.source() == com.miophas.singularity_iteration.common.processing.scanner.ScannerPricing.Source.RECIPE
            ? SOURCE_RECIPE : SOURCE_ESTIMATE;
    }

    /**
     * 0.1.10.36: the form of {@code stack} that is scanned and copied: the stack itself when that exact variant has a price or a
     * denial (a potion, an enchanted book), else the item with its default components, so a named, damaged or filled item is
     * scanned as a fresh one and its contents are never copied.
     */
    protected ItemStack scanForm(ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        var exact = stack.copyWithCount(1);
        if (!(level instanceof ServerLevel s) || ItemStack.isSameItemSameComponents(exact, stack.getItem().getDefaultInstance())) return exact;
        if (UuQuoteBook.quote(s.getServer(), exact) != null
                || UuQuoteBook.classify(s.getServer(), exact).disposition() == UuQuoteBook.Disposition.KNOWN_DENIED) return exact;
        return stack.getItem().getDefaultInstance();
    }
    /** 0.1.11.260: the item whose price the screen shows, as a scan would save it: the scanned one, else the one in the slot. */
    public ItemStack viewedItem() {
        return result != null ? result.item() : scanForm(itemHandler.getStackInSlot(SCANNER_SLOT));
    }
    public boolean isDeniedScanComplete() {
        return session != null && session.completionKind() == IndependentScanSession.CompletionKind.KNOWN_DENIED
                && session.state() == IndependentScanSession.State.COMPLETED;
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
    @Override protected int getBatterySlot(){return BATTERY_SLOT;}
    @Override protected int[] getSlotsForDirection(Direction side){return new int[]{SCANNER_SLOT};}
    @Override protected boolean canInsertItem(int slot,ItemStack stack,@Nullable Direction side){return !locked(slot)&&super.canInsertItem(slot,stack,side);}
    @Override protected boolean canExtractItem(int slot,@Nullable Direction side){return !locked(slot)&&!active()&&slot==SCANNER_SLOT;}
    @Override public IItemHandler getItemHandler(){return guardedItems;}
    @Override public ItemStack getItem(int slot){return guardedItems.getStackInSlot(slot);}
    @Override public ItemStack removeItem(int slot,int amount){return guardedItems.extractItem(slot,amount,false);}
    @Override public ItemStack removeItemNoUpdate(int slot){return guardedItems.extractItem(slot,Integer.MAX_VALUE,false);}
    @Override public void setItem(int slot,ItemStack stack){guardedItems.setStackInSlot(slot,stack);}
    @Override public void clearContent(){if(!changing&&!hasStoredScanData())super.clearContent();}
    protected java.util.List<mio_icif_pattern_storage> nearbyStorage(){
        var found=new java.util.ArrayList<mio_icif_pattern_storage>();
        if(level instanceof ServerLevel s)for(var side:Direction.values()){
            var pos=worldPosition.relative(side);var chunk=s.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
            if(chunk!=null&&chunk.getBlockEntity(pos) instanceof mio_icif_pattern_storage storage&&!storage.hasUnresolvedPatterns())found.add(storage);
        }
        return found;
    }
    private boolean storageAvailable(ItemStack item){
        var crystal=itemHandler.getStackInSlot(MEMORY_SLOT);
        if(!crystal.isEmpty()){
            if(crystal.getCount()==1&&crystal.getItem() instanceof mio_icif_memory memory){
                if(!memory.hasData(crystal)&&!crystal.has(net.minecraft.core.component.DataComponents.CONTAINER))return true;
                state=ItemStack.isSameItemSameComponents(item,memory.getStoredItemStack(crystal))?State.ALREADY_RECORDED:State.TRANSFER_ERROR;
            }else state=State.TRANSFER_ERROR;
            return false;
        }
        var storage=nearbyStorage();
        for(var library:storage)if(library.hasPattern(item)){state=State.ALREADY_RECORDED;return false;}
        for(var library:storage)if(!library.isFull())return true;
        state=State.NO_STORAGE;return false;
    }
    @Override protected void tickProduction(){
        isWorking=false;
        if(!serverThread()||changing||gameTime()==lastTick)return;
        lastTick=gameTime();
        if(hasHeldScanData()){recover(held!=null?held.getStringOr("reason", ""):"scan session failed");return;}
        if(result!=null){state=State.COMPLETED;return;}
        var raw=itemHandler.getStackInSlot(SCANNER_SLOT);
        // 0.1.11.299: waiting for a storage with the same item and memory slot: looked at again once a second
        if(!active()&&raw==waitRaw&&itemHandler.getStackInSlot(MEMORY_SLOT)==waitMemory&&lastTick<waitUntil&&lastTick>=waitUntil-STORAGE_RECHECK)return;
        // 0.1.10.36: the scanned form (default components unless that exact variant is priced); the slot itself is committed below
        var input=scanForm(raw);
        // 0.1.10.14: IC2 TileEntityScanner: the item taken out or swapped ends the scan (IDLE, progress 0, no refund).
        if(active()&&(input.isEmpty()||!ItemStack.isSameItemSameComponents(input,session.sourceStack()))){resetScan();state=State.IDLE;return;}
        if(isDeniedScanComplete()){state=State.FAILED;return;}
        if(input.isEmpty()){state=State.IDLE;return;}
        var assessment=trustedAssessment(input.copyWithCount(1));
        boolean denied=assessment.disposition()==UuQuoteBook.Disposition.KNOWN_DENIED && assessment.deniedScanEligible();
        var quote=assessment.finite();
        // 0.1.11.261: the screen says at once that the price table forbids the item. It used to take the 844,800 EU of a scan
        // and to fail then; a scan of one that an old save began ends here.
        if(quote==null){if(denied&&active())resetScan();state=State.FAILED;return;}
        if(active()&&session.completionKind()==IndependentScanSession.CompletionKind.KNOWN_DENIED){state=State.FAILED;return;}
        // 0.1.10.14: like IC2 (NO_STORAGE / ALREADY_RECORDED call reset()), no usable storage ends the scan
        // instead of freezing it with the item locked in.
        if(!storageAvailable(input)){
            if(active())resetScan();
            else{waitRaw=raw;waitMemory=itemHandler.getStackInSlot(MEMORY_SLOT);waitUntil=lastTick+STORAGE_RECHECK;}
            return;
        }
        waitRaw=null;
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
                if(session.completionKind()==IndependentScanSession.CompletionKind.KNOWN_DENIED){
                    // Expected paid negative result: keep the input and terminal work, never create a StoredPattern.
                    state=State.FAILED;progress=DEFAULT_SCAN_TIME;ContainerToTank.markUnsaved(this);return;
                }
                var before=raw.copy();var after=raw.copy();after.shrink(1);
                var completed=new StoredPattern(session.sourceStack(),quote.buckets(),TOTAL_ENERGY_COST);
                if(!itemHandler.scexCommitSlots(new int[]{SCANNER_SLOT},new ItemStack[]{before},new ItemStack[]{after},()->{
                    result=completed;session.takeStoredPattern();state=State.COMPLETED;progress=DEFAULT_SCAN_TIME;
                }))hold("Completed scan could not commit its input");
            }
            ContainerToTank.markUnsaved(this);
        }finally{changing=false;}
    }
    /** 0.1.11.299: ticks between looks for a storage while one is missing (it looked at its six sides each tick). */
    private static final int STORAGE_RECHECK=20;
    private ItemStack waitRaw,waitMemory;
    private long waitUntil;
    public boolean storeResult(){
        if(!serverThread()||changing||hasHeldScanData()||result==null)return false;
        var quote=trustedQuote(result.item());if(quote==null)return false;
        var updated=new StoredPattern(result.item(),quote.buckets(),TOTAL_ENERGY_COST);
        changing=true;
        try{
            var before=itemHandler.getStackInSlot(MEMORY_SLOT).copy();
            if(!before.isEmpty()){
                if(before.getCount()!=1||!(before.getItem() instanceof mio_icif_memory memory)||memory.hasData(before)){state=State.TRANSFER_ERROR;return false;}
                var after=before.copy();
                if(!memory.tryStoreData(after,updated.item(),updated.buckets(),updated.energy())){state=State.TRANSFER_ERROR;return false;}
                return itemHandler.scexCommitSlots(new int[]{MEMORY_SLOT},new ItemStack[]{before},new ItemStack[]{after},this::finishStorage);
            }
            for(var storage:nearbyStorage())if(storage.storePattern(updated.legacyView())){finishStorage();return true;}
            state=State.TRANSFER_ERROR;return false;
        }finally{changing=false;ContainerToTank.markUnsaved(this);}
    }
    private void finishStorage(){result=null;session=newSession();progress=0;state=State.IDLE;}
    public void discardResult(){if(serverThread()&&!changing&&!hasHeldScanData()){finishStorage();isWorking=false;ContainerToTank.markUnsaved(this);}}
    public void clearScanResult(){discardResult();}
    public void reset(){discardResult();}
    public boolean isScanComplete(){return result!=null;}
    public ScanResult getScanResult(){return result==null?null:new ScanResult(result.item(),result.buckets(),result.energy());}
    public ItemStack getScannedItem(){return result==null?session.sourceStack():result.item();}
    public double getUUMatterCost(){var quote=trustedQuote(getScannedItem());return quote==null?0:quote.buckets();}
    public long getEnergyCost(){return getScannedItem().isEmpty()?0:TOTAL_ENERGY_COST;}
    public State getScanState(){return state;}
    public int getStateOrdinal(){return state.ordinal();}
    public int getPercentageDone(){return getProgress()*100/DEFAULT_SCAN_TIME;}
    public boolean isDone(){return isScanComplete();}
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
        com.miophas.singularity_iteration.common.Singularity_Iteration.LOGGER.warn("Pattern scanner at {} recovered from an inconsistent scan state: {}",worldPosition,reason);
        held=null;session=newSession();progress=0;state=State.IDLE;isWorking=false;ContainerToTank.markUnsaved(this);
    }
    @Override public void saveAdditional(CompoundTag tag,HolderLookup.Provider registries){
        super.saveAdditional(tag,registries);var own=new CompoundTag();own.putInt("version",1);own.put("session",session.save(registries));
        if(result!=null)own.put("result",result.save(registries));if(held!=null)own.put("held",held.copy());tag.put(SAVE_KEY,own);
    }
    @Override public void loadAdditional(CompoundTag tag,HolderLookup.Provider registries){
        super.loadAdditional(tag,registries);session=newSession();result=null;held=null;isWorking=false;state=State.IDLE;lastTick=Long.MIN_VALUE;
        if(!com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, SAVE_KEY, Tag.TAG_COMPOUND)){state=State.IDLE;updateProgress();return;}
        var own=tag.getCompoundOrEmpty(SAVE_KEY);
        boolean valid=java.util.Set.of("version","session","result","held").containsAll(own.keySet())
            &&com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(own, "version", Tag.TAG_INT)&&own.getIntOr("version", 0)==1&&com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(own, "session", Tag.TAG_COMPOUND)
            &&(!own.contains("result")||com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(own, "result", Tag.TAG_COMPOUND))&&(!own.contains("held")||com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(own, "held", Tag.TAG_COMPOUND));
        if(!valid){state=State.IDLE;updateProgress();return;}
        session.load(own.getCompoundOrEmpty("session"),registries);
        if(own.contains("result")){result=StoredPattern.load(own.getCompoundOrEmpty("result"),registries);if(result==null||session.state()!=IndependentScanSession.State.IDLE){held=tag.copy();result=null;}}
        if(own.contains("held")&&held==null)held=own.getCompoundOrEmpty("held").copy();
        if(active()&&(itemHandler.getStackInSlot(SCANNER_SLOT).isEmpty()||!ItemStack.isSameItemSameComponents(itemHandler.getStackInSlot(SCANNER_SLOT),session.sourceStack())))held=tag.copy();
        if(hasHeldScanData()&&!isDeniedScanComplete()&&(level==null||!level.isClientSide())){
            // previously-locked scanners (held record or unreadable session) come back usable
            com.miophas.singularity_iteration.common.Singularity_Iteration.LOGGER.warn("Pattern scanner at {}: discarding held scan record on load",worldPosition);
            held=null;session=newSession();
            if(result!=null&&session.state()!=IndependentScanSession.State.IDLE)result=null;
        }
        state=hasHeldScanData()||isDeniedScanComplete()?State.FAILED:result!=null?State.COMPLETED:active()?State.NO_ENERGY:State.IDLE;updateProgress();
    }
    public ContainerData getContainerData(){return new ContainerData(){
        public int getCount(){return 16;}
        public void set(int index,int value){clientData[index]=value;}
        public int get(int i){
            if(i<0||i>=16)throw new IndexOutOfBoundsException(i);if(level!=null&&level.isClientSide())return clientData[i];
            if(i==15)return priceSource;   // 0.1.10.36
            if(i<3)return i==0?progress:i==1?DEFAULT_SCAN_TIME:isWorking?1:0;
            if(i<5)return PatternMenuData.word(energyStorage.getAmount(),i-3);
            if(i<7)return PatternMenuData.word(energyStorage.getCapacity(),i-5);
            if(i==7)return isScanComplete()?1:0;if(i==8)return state.ordinal();
            if(i<13)return PatternMenuData.word(Double.doubleToRawLongBits(getUUMatterCost()),i-9);
            return PatternMenuData.word(getEnergyCost(),i-13);
        }
    };}
    @Override public Component getDisplayName(){return Component.translatable("container.siteration.scanner_elc");}
    @Override public AbstractContainerMenu createMenu(int id,Inventory inventory,Player player){return new ScannerElcMenu(id,inventory,this);}
    public static void tick(Level level,BlockPos pos,BlockState state,mio_icif_scanner_elc machine){if(!level.isClientSide())AbstractProcessingMachineBlockEntity.tick(level,pos,state,machine);}
}
