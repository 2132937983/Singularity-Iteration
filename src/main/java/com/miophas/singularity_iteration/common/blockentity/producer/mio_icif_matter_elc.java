// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import net.minecraft.network.chat.Component;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.blockentity.MachineConversion;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import java.util.ArrayList;
import java.util.List;
import com.miophas.singularity_iteration.common.recipe.generic.MassFabricatorRecipe;
import com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache;
import java.util.Locale;
import net.minecraft.world.item.crafting.RecipeManager;

/** R115 independent implementation from R114 normal gameplay observations and public SI ABI.
 * Fabrication progress is not electrical storage. Only newly received EU can consume amplifier
 * credit. Pending EU, completed work and fractional credit each survive saves independently. */
public class mio_icif_matter_elc extends AbstractProcessingMachineBlockEntity implements BlockEntityCapabilities.ItemOwner, BlockEntityCapabilities.FluidOwner {
    public static final int SLOT_COUNT=7,AMPLIFIER_SLOT=0,OUTPUT_SLOT=1,CONTAINER_SLOT=2,UPGRADE_SLOT_START=3,UPGRADE_SLOT_COUNT=4;
    public static final long DEFAULT_CAPACITY=1000000,DEFAULT_MAX_EXTRACT=0,DEFAULT_ENERGY_PER_TICK=0,EU_PER_MB=1000000;
    /**
     * @deprecated 0.1.10.15: no longer a limit. Like IC2 {@code TileEntityMatter} (demand = capacity - energy)
     * the fabricator takes any EU per tick up to the room in its buffer; its tier (EV, raised by Transformer
     * Upgrades) only limits the packet voltage. Output stays at most 1 mB per tick.
     */
    @Deprecated(since = "0.1.10.15") public static final long DEFAULT_MAX_RECEIVE=8192;
    public static final int DEFAULT_WORK_TIME=1,UUMATTER_CAPACITY=8000,SCRAP_BONUS=5000,SCRAPBOX_BONUS=45000,THORIUM_SCRAP_BONUS=360000,UUMATTER_OUTPUT_AMOUNT=1;
    /** Received EU covered by amplifier credit counts this many times. */
    public static final int AMPLIFIER_MULTIPLIER=6;
    private static final SlotLayout LAYOUT=SlotLayout.builder().input(1).output(1).fluidInput(1).upgrade(4).build();
    private static final EnergyAmount UNIT=EnergyAmount.of(EU_PER_MB),PRELOAD=EnergyAmount.of(10000);
    private EnergyAmount work=EnergyAmount.ZERO,amplifier=EnergyAmount.ZERO;
    private CompoundTag hold=new CompoundTag();
    private final FluidTank matter;
    private long capacity=DEFAULT_CAPACITY;
    private boolean changing,amplifying,ready;
    private double legacyLastEnergy;

    public mio_icif_matter_elc(BlockPos pos, BlockState state) {
        super(pos,state,mio_icif_block_entities.MATTER_ELC_ENTITY_TYPE.get(),DEFAULT_CAPACITY,DEFAULT_CAPACITY,0,DEFAULT_WORK_TIME,LAYOUT,0,CableTier.EV);
        matter=new FluidTank(UUMATTER_CAPACITY,f->f.getFluid()==mio_icif_fluids.UUMATTER.get()){
            @Override protected void onContentsChanged(){dirty();}
        };
        energyStorage.setCapacity(0); // Wait for a real server tick before trusting neighbor/redstone state.
    }
    @Override protected MachineItemHandler createItemHandler(SlotLayout layout){return new MachineItemHandler(layout){
        @Override public boolean isItemValid(int slot,ItemStack stack){return isItemValidForSlot(slot,stack);}
        @Override protected void onContentsChanged(int slot){onInventoryChanged(slot); dirty();}
    };}
    private void dirty(){ContainerToTank.markUnsaved(this);}
    private boolean live(){
        if(!(level instanceof ServerLevel s)||!s.getServer().isSameThread()||isRemoved())return false;
        var c=s.getChunkSource().getChunkNow(worldPosition.getX()>>4,worldPosition.getZ()>>4);
        return c!=null&&c.getBlockEntity(worldPosition,LevelChunk.EntityCreationType.CHECK)==this;
    }
    public boolean hasUnmappedState(){return !hold.isEmpty();}
    public EnergyAmount getFabricationProgress(){return work;}
    public EnergyAmount getAmplifierCredit(){return amplifier;}
    private static int bonus(ItemStack stack){
        if(stack.is(mio_icif_normal.SCRAP.get()))return SCRAP_BONUS;
        if(stack.is(mio_icif_normal.SCRAPBOX.get()))return SCRAPBOX_BONUS;
        // Existing SI extension, not an original-game equivalence claim.
        return stack.is(mio_icif_resources.THORIUM_SCRAP.get())?THORIUM_SCRAP_BONUS:0;
    }
    /** mass_fabricator amplifier recipes (recipe API, datapacks), before the built-in amplifiers */
    private final RecipeLookupCache<mio_icif_SingleItemRecipeInput,
        MassFabricatorRecipe> amplifiers=new RecipeLookupCache<>(
        mio_icif_ModRecipes.MASS_FABRICATOR.typeHolder());
    /** The EU of credit one amplifier item adds: an amplifier recipe's, else the built-in value, else 0. */
    public int amplifierCredit(ItemStack stack){
        if(stack.isEmpty())return 0;
        var recipe=level==null?null:amplifiers.findValue(level,new mio_icif_SingleItemRecipeInput(stack.copyWithCount(1)));
        return recipe!=null?recipe.getCredit():bonus(stack);
    }
    /**
     * 0.1.10.15: {@link #amplifierCredit(ItemStack)} for other machines (the Large Fabricator's scrap module):
     * an amplifier recipe's credit, else the built-in IC2 value, else 0. Looks the recipe up without a cache.
     */
    public static int amplifierCredit(@org.jetbrains.annotations.Nullable Level level,ItemStack stack){
        if(stack.isEmpty())return 0;
        if(level!=null){
            var recipe=level.getRecipeManager().getRecipeFor(mio_icif_ModRecipes.MASS_FABRICATOR.type(),
                new mio_icif_SingleItemRecipeInput(stack.copyWithCount(1)),level);
            if(recipe.isPresent())return recipe.get().value().getCredit();
        }
        return bonus(stack);
    }
    /** For recipe viewers: {@link #EU_PER_MB} EU per mB of UU-matter; each amplifier's credit makes that much EU count {@link #AMPLIFIER_MULTIPLIER} times. */
    public static List<MachineConversion> conversions(){return conversions(null);}
    /** {@link #conversions()} and the amplifier recipes of {@code recipes} (when given). */
    public static List<MachineConversion> conversions(@org.jetbrains.annotations.Nullable RecipeManager recipes){
        var block=mio_icif_blocks.MATTER_ELC.get();var uu=mio_icif_fluids.UUMATTER.get();
        var all=new ArrayList<MachineConversion>();
        all.add(MachineConversion.of(block).fluidOut(uu,UUMATTER_OUTPUT_AMOUNT).note("conversion.mio_icif.fabricator.energy",EU_PER_MB).build());
        if(recipes!=null)for(var holder:recipes.getAllRecipesFor(mio_icif_ModRecipes.MASS_FABRICATOR.type()))
            all.add(amplifierConversion(holder.value().getIngredient().getItems(),holder.value().getCredit()));
        for(var amplifier:List.of(new ItemStack(mio_icif_normal.SCRAP.get()),new ItemStack(mio_icif_normal.SCRAPBOX.get()),new ItemStack(mio_icif_resources.THORIUM_SCRAP.get())))
            all.add(amplifierConversion(new ItemStack[]{amplifier},bonus(amplifier)));
        return all;
    }
    private static MachineConversion amplifierConversion(ItemStack[] items,int credit){
        return MachineConversion.of(mio_icif_blocks.MATTER_ELC.get()).itemIn(items).fluidOut(mio_icif_fluids.UUMATTER.get(),UUMATTER_OUTPUT_AMOUNT)
            .note("conversion.mio_icif.fabricator.energy",EU_PER_MB)
            .note("conversion.mio_icif.matter.amplifier",credit,AMPLIFIER_MULTIPLIER)
            .note("conversion.mio_icif.fabricator.saves",(long)credit*(AMPLIFIER_MULTIPLIER-1)).build();
    }
    public boolean isItemValidForSlot(int slot,ItemStack stack){
        if(stack.isEmpty())return false;
        if(slot==AMPLIFIER_SLOT)return amplifierCredit(stack)>0;
        if(slot==CONTAINER_SLOT)return stack.is(Items.BUCKET)||mio_icif_cells.isEmptyCell(stack);
        return slot>=UPGRADE_SLOT_START&&slot<SLOT_COUNT&&MioIcifAPI.instance().getItemAPI().isUpgrade(stack);
    }
    @Override protected int[] getSlotsForDirection(Direction side){return side==Direction.DOWN?new int[]{OUTPUT_SLOT}:new int[]{AMPLIFIER_SLOT,CONTAINER_SLOT};}
    @Override protected boolean canWork(){return !hasUnmappedState()&&canWorkRedstone();}
    @Override protected void doWork(){} // The exact ledger below owns production.
    @Override protected void recalculateUpgradeStats(){
        upgradeStats=MachineUpgradeStats.fromInventory(itemHandler,UPGRADE_SLOT_START,UPGRADE_SLOT_COUNT);
        wirelessUpgrades=countWirelessUpgrades(UPGRADE_SLOT_START,UPGRADE_SLOT_COUNT); // 0.1.11.204: the TESU wireless field
        capacity=Math.addExact(DEFAULT_CAPACITY,Math.max(0,upgradeStats.getEnergyCapacityBonus()));
        // 0.1.10.15: no rate of its own (IC2); the buffer room set in updateAdmission is the only intake limit.
        // A Transformer Upgrade raises the tier (packet voltage) through upgradeStats.
        energyStorage.setMaxReceive(capacity);updateAdmission();
    }
    @Override public long getEffectiveCapacity(){return !ready||work==null||hold==null||hasUnmappedState()||!canWorkRedstone()?0:Math.max(0,capacity-Math.min(capacity,work.whole()));}
    private void updateAdmission(){
        if(work==null||hold==null)return; // Base load/constructor callbacks precede independent fields.
        // Capacity counts paid work as well as pending input, but only real EU lives in storage.
        // A fractional room is rounded up for intake; exact conservation retains any overshoot.
        energyStorage.setCapacity(getEffectiveCapacity());
    }
    public static void tick(Level level,BlockPos pos,BlockState state,mio_icif_matter_elc m){
        if(!m.live()||m.changing)return;
        m.ready=true;
        m.recalculateUpgradeStats();m.isWorking=false;m.amplifying=false;m.lastInput=0;
        m.chargeWirelessly(); // 0.1.11.204: its own tick never charged from the TESU wireless field
        if(!m.hasUnmappedState()&&m.canWorkRedstone()){
            m.changing=true;
            try{m.fabricate();m.fillContainer();}finally{m.changing=false;}
            m.handleAutomationUpgrades();
        }
        m.updateAdmission();
        m.syncLit();   // 0.1.11.362: off only after a pause
    }
    private void fabricate(){
        var offered=energyStorage.scexExactAmount();
        if(!offered.isZero()){
            var boosted=offered.min(amplifier);
            var next=work.add(offered);
            for(int i=1;i<AMPLIFIER_MULTIPLIER;i++)next=next.add(boosted);
            var paid=energyStorage.scexConsumeEnergy(offered,false);
            if(!paid.equals(offered))throw new IllegalStateException("Owned input changed during fabrication");
            work=next;amplifier=amplifier.subtract(boosted);amplifying=!boosted.isZero();lastInput=offered.whole();dirty();
        }
        isWorking=!work.isZero();
        if(!work.isZero()&&amplifier.compareTo(PRELOAD)<0){
            var before=itemHandler.getStackInSlot(AMPLIFIER_SLOT).copy();int add=amplifierCredit(before);
            if(add>0){var next=amplifier.add(EnergyAmount.of(add));
                itemHandler.scexCommitSlots(new int[]{AMPLIFIER_SLOT},new ItemStack[]{before},
                    new ItemStack[]{before.copyWithCount(before.getCount()-1)},()->{amplifier=next;target=before.copyWithCount(1);dirty();});
            }
        }
        if(work.compareTo(UNIT)>=0&&matter.getFluidAmount()<UUMATTER_CAPACITY){
            var output=new FluidStack(mio_icif_fluids.UUMATTER.get(),1);
            if(matter.fill(output,IFluidHandler.FluidAction.SIMULATE)==1){
                matter.fill(output,IFluidHandler.FluidAction.EXECUTE);work=work.subtract(UNIT);dirty();
            }
        }
    }
    private void fillContainer(){
        var input=itemHandler.getStackInSlot(CONTAINER_SLOT);if(input.isEmpty()||matter.isEmpty())return;
        if(input.is(Items.BUCKET)){
            var filled=new ItemStack(mio_icif_fluids.UUMATTER.get().getBucket());filled.applyComponents(input.getComponentsPatch());
            if(matter.getFluidAmount()>=1000)ContainerToTank.drainToContainer(itemHandler,CONTAINER_SLOT,OUTPUT_SLOT,matter,
                new FluidStack(mio_icif_fluids.UUMATTER.get(),1000),filled);
        }else if(mio_icif_cells.isEmptyCell(input)){
            // Cell capacity/content come from the existing public SI item helper.
            var filled=mio_icif_cells.getFilledCellForFluidStack(mio_icif_fluids.UUMATTER.get());
            if(!filled.isEmpty()){
                var content=mio_icif_cells.getCellFluid(filled);filled.applyComponents(input.getComponentsPatch());
                // Refuse an incompatible custom fluid component instead of dropping it or minting contents.
                if(FluidStack.matches(content,mio_icif_cells.getCellFluid(filled)))
                    ContainerToTank.drainToContainer(itemHandler,CONTAINER_SLOT,OUTPUT_SLOT,matter,content,filled);
            }
        }
    }
    /** It works with what comes in; the buffer opens with the first tick, so the base class does not see it. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.energy_per_mb", EU_PER_MB, SpecSheet.Unit.EU);
        out.main("spec.mio_icif.output", UUMATTER_OUTPUT_AMOUNT, SpecSheet.Unit.MILLIBUCKETS_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.storage", capacity, SpecSheet.Unit.EU);
        out.detail("spec.mio_icif.tank", UUMATTER_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
        out.words("spec.mio_icif.amplifier", Component.translatable("spec.mio_icif.amplifier.value",
            Quantity.exact(SCRAP_BONUS), Quantity.exact(SCRAPBOX_BONUS), AMPLIFIER_MULTIPLIER), false);
    }

    /** It counts its overclockers itself and always uses all of them. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.overclock");
    }

    @Override protected void explain(List<MachineProblem> out){
        super.explain(out);
        // It pays with the EU that came in this tick, not from a store.
        out.removeIf(p->p.cause()==MachineProblem.Cause.NO_POWER);
        if(hasUnmappedState()){out.add(MachineProblem.of(MachineProblem.Cause.TRIPPED).about(Explain.about("saved_state")));return;}
        if(!canWorkRedstone())return;
        if(lastInput==0&&work.compareTo(UNIT)<0)out.add(MachineProblem.of(MachineProblem.Cause.NO_POWER).amount(work.whole(),EU_PER_MB,MachineProblem.Unit.EU));
        if(matter.getFluidAmount()>=UUMATTER_CAPACITY)out.add(Explain.tankFull(matter));
        if(lastInput>0&&amplifier.isZero()&&itemHandler.getStackInSlot(AMPLIFIER_SLOT).isEmpty())
            out.add(MachineProblem.of(MachineProblem.Cause.DERATED).about(Explain.about("no_amplifier")).at(AMPLIFIER_SLOT));
    }

    public FluidTank getUuMatterTank(){return matter;}
    public int getUuMatterAmount(){return matter.getFluidAmount();}
    public int getUuMatterCapacity(){return UUMATTER_CAPACITY;}
    public int getScrap(){return (int)Math.min(Integer.MAX_VALUE,amplifier.whole());}
    public int getState(){return !isWorking?0:amplifying?2:1;}
    @Override public int getProgress(){return (int)Math.min(Integer.MAX_VALUE,work.whole());}
    @Override public int getMaxProgress(){return (int)EU_PER_MB;}
    public String getProgressAsString(){return String.format(Locale.ROOT,"%.2f%%",100.0*work.toDouble()/EU_PER_MB);}
    @Override public IItemHandler getItemHandlerCapability(Direction side){return new IItemHandler(){
        public int getSlots(){return SLOT_COUNT;}
        public ItemStack getStackInSlot(int slot){return itemHandler.getStackInSlot(slot).copy();}
        public int getSlotLimit(int slot){return itemHandler.getSlotLimit(slot);}
        public boolean isItemValid(int slot,ItemStack stack){return isItemValidForSlot(slot,stack);}
        public ItemStack insertItem(int slot,ItemStack stack,boolean simulate){return !live()||changing||hasUnmappedState()?stack:itemHandler.insertItem(slot,stack,simulate);}
        public ItemStack extractItem(int slot,int amount,boolean simulate){return !live()||changing||hasUnmappedState()||slot!=OUTPUT_SLOT?ItemStack.EMPTY:itemHandler.extractItem(slot,amount,simulate);}
    };}
    @Override public IFluidHandler getFluidHandlerCapability(Direction side){return new IFluidHandler(){
        public int getTanks(){return 1;}
        public FluidStack getFluidInTank(int tank){if(tank!=0)throw new IndexOutOfBoundsException(tank);return matter.getFluid().copy();}
        public int getTankCapacity(int tank){if(tank!=0)throw new IndexOutOfBoundsException(tank);return UUMATTER_CAPACITY;}
        public boolean isFluidValid(int tank,FluidStack f){return false;}
        public int fill(FluidStack f,FluidAction a){return 0;}
        public FluidStack drain(FluidStack f,FluidAction a){return !live()||changing||hasUnmappedState()?FluidStack.EMPTY:matter.drain(f,a);}
        public FluidStack drain(int n,FluidAction a){return !live()||changing||hasUnmappedState()?FluidStack.EMPTY:matter.drain(n,a);}
    };}
    /** 0.1.11.265: the whole EU it took in the last tick, for the screen. */
    private long lastInput;
    public long getLastInput(){return lastInput;}
    public boolean isAmplifying(){return amplifying;}
    public boolean isStopped(){return !canWorkRedstone();}
    private static void putAmount(CompoundTag tag,String key,EnergyAmount value){var t=new CompoundTag();t.putLong("whole",value.whole());t.putLong("fraction",value.fraction());tag.put(key,t);}
    private static EnergyAmount amount(CompoundTag tag,String key){var t=tag.getCompound(key);return new EnergyAmount(t.getLong("whole"),t.getLong("fraction"));}
    @Override
    protected void state(StateIO s) {
        if (s.loading()) ready=false;
        super.state(s);
        CompoundTag tag = s.tag();
        if (s.saving()) {
            tag.put("UuMatterTank",matter.writeToNBT(s.registries(),new CompoundTag()));tag.putInt("Scrap",getScrap());tag.putDouble("LastEnergy",legacyLastEnergy);
            var own=new CompoundTag();own.putInt("version",1);putAmount(own,"work",work);putAmount(own,"amplifier",amplifier);own.put("hold",hold.copy());tag.put("scex_matter",own);
        }
        if (s.loading() && !s.receiving()) {
            matter.readFromNBT(s.registries(),tag.getCompound("UuMatterTank"));
            work=EnergyAmount.ZERO;amplifier=EnergyAmount.ZERO;hold=new CompoundTag();legacyLastEnergy=tag.getDouble("LastEnergy");
            try{
                new EnergyAmount(tag.getLong("energy"),tag.getLong("scex_energy_fraction"));
                if(tag.contains("scex_matter",Tag.TAG_COMPOUND)){
                    var own=tag.getCompound("scex_matter");if(own.getInt("version")!=1)hold=own.copy();
                    else{work=amount(own,"work");amplifier=amount(own,"amplifier");hold=own.getCompound("hold").copy();}
                }else{
                    // Legacy stored EU was already displayed fabrication progress. LastEnergy is
                    // retained as provenance, never used to award speculative historical bonuses.
                    work=new EnergyAmount(tag.getLong("energy"),tag.getLong("scex_energy_fraction"));
                    amplifier=EnergyAmount.of(tag.getInt("Scrap"));energyStorage.setEnergy(0);energyStorage.scexLoadFraction(0);
                }
                if(work.whole()>1000000000L||amplifier.whole()>1000000000L||tag.getLong("energy")>1000000000L
                    ||matter.getFluidAmount()>UUMATTER_CAPACITY||!matter.isEmpty()&&!matter.isFluidValid(matter.getFluid())||!Double.isFinite(legacyLastEnergy))throw new IllegalArgumentException("Saved state out of range");
            }catch(IllegalArgumentException ex){hold=tag.copy();hold.putString("reason","Invalid saved matter ledger retained");}
            isWorking=false;amplifying=false;recalculateUpgradeStats();
        }
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.load(getLastInput() / 512.0);
        out.level((double) matter.getFluidAmount() / UUMATTER_CAPACITY);   // 0.1.11.456: the jar in its window
        out.fluid(new FluidStack(mio_icif_fluids.UUMATTER.get(), 1));
        if (amplifying || !amplifier.isZero()) out.work(target.isEmpty() ? itemHandler.getStackInSlot(AMPLIFIER_SLOT) : target, ItemStack.EMPTY, 0, 0, true);
    }

    /** 0.1.11.456: the scrap that stands between the beams, for the window; not saved: after a load the next one shows again. */
    private ItemStack target = ItemStack.EMPTY;
}
