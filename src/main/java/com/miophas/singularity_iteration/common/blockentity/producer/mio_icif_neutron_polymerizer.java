package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.GenericMachineBlockEntity;
import com.miophas.singularity_iteration.core.api.machine.IProducerBlock;
import com.miophas.singularity_iteration.core.api.machine.ISlotLayout;
import com.miophas.singularity_iteration.core.api.machine.ISlotType;
import com.miophas.singularity_iteration.core.api.machine.builder.IElectricMachineBuilder;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;
import com.miophas.singularity_iteration.common.effect.mio_icif_effects;
import com.miophas.singularity_iteration.common.recipe.generic.PolymerizerChain;
import com.miophas.singularity_iteration.common.util.RadiationProtectionUtil;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

@SuppressWarnings("null")
public class mio_icif_neutron_polymerizer extends GenericMachineBlockEntity {

    public static final long DEFAULT_CAPACITY = 2304000L;
    public static final long DEFAULT_MAX_RECEIVE = 2048L;
    public static final long DEFAULT_MAX_EXTRACT = 0L;
    public static final int DEFAULT_WORK_TIME = 1000;   // 1,500 before 0.1.11.455
    public static final long DEFAULT_ENERGY_PER_TICK = 1536L;

    private static IMachineBuilderAPI.MachineConfiguration CACHED_CONFIGURATION;
    private static ISlotLayout CACHED_LAYOUT;
    private static ICableTier CACHED_TIER;

    private final int inputSlot;
    private final int batterySlot;
    private final int[] outputSlots;

    public mio_icif_neutron_polymerizer(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.NEUTRON_POLYMERIZER_ENTITY_TYPE.get(),
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_WORK_TIME,
            getOrCreateLayout(),
            DEFAULT_ENERGY_PER_TICK,
            getOrCreateTier());
        ISlotLayout layout = getOrCreateLayout();
        this.inputSlot = layout.getInputSlots()[0];
        this.batterySlot = layout.getBatterySlots()[0];
        this.outputSlots = layout.getOutputSlots();
        setConfiguration(getOrCreateConfiguration());
        setWorkHandler(this::handleWork);
    }

    public static ISlotLayout getOrCreateLayout() {
        if (CACHED_LAYOUT == null) {
            CACHED_LAYOUT = MioIcifAPI.instance().getMachineBuilderAPI()
                .createStandardLayout(1, 1, true, 4);
        }
        return CACHED_LAYOUT;
    }

    public static ICableTier getOrCreateTier() {
        if (CACHED_TIER == null) {
            CACHED_TIER = MioIcifAPI.instance().getEnergyNetAPI().getCableTier("ev");
        }
        return CACHED_TIER;
    }

    public static IMachineBuilderAPI.MachineConfiguration getOrCreateConfiguration() {
        if (CACHED_CONFIGURATION == null) {
            CACHED_CONFIGURATION = buildMachineDefinition();
        }
        return CACHED_CONFIGURATION;
    }

    private static IMachineBuilderAPI.MachineConfiguration buildMachineDefinition() {
        IElectricMachineBuilder builder = MioIcifAPI.instance().getMachineBuilderAPI()
            .createElectricMachineBuilder()
            .setName("neutron_polymerizer")
            .setTranslationKey("container.mio_icif.neutron_polymerizer")
            .setEnergyCapacity(DEFAULT_CAPACITY)
            .setMaxReceive(DEFAULT_MAX_RECEIVE)
            .setMaxExtract(DEFAULT_MAX_EXTRACT)
            .setEnergyPerTick(DEFAULT_ENERGY_PER_TICK)
            .setProcessTime(DEFAULT_WORK_TIME)
            .setCableTier(getOrCreateTier())
            .useStandardLayout(1, 1, true, 4)
            .setSupportsUpgrades(true)
            .setMachineType(IMachineAPI.MachineType.NEUTRON_POLYMERIZER)
            .withEntityType(mio_icif_block_entities.NEUTRON_POLYMERIZER_ENTITY_TYPE.get());

        builder.buildAndRegister("mio_icif");
        return builder.getConfiguration();
    }

    /** 0.1.11.8: the work happens in {@link #doWork}; the generic handler is not used. */
    private void handleWork(GenericMachineBlockEntity machine, ItemStack[] inputs) { }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        ISlotType type = getOrCreateLayout().getType(slot);
        if (type.isInput()) return isPolymerizable(stack);
        if (type.isBattery()) return isBattery(stack);
        if (type.isOutput()) return false;
        if (type.isUpgrade()) return getItemAPI().isUpgrade(stack);
        return false;
    }

    @Override
    protected int[] getSlotsForDirection(Direction side) {
        int[] allSlots = new int[1 + outputSlots.length + 1];
        allSlots[0] = inputSlot;
        System.arraycopy(outputSlots, 0, allSlots, 1, outputSlots.length);
        allSlots[allSlots.length - 1] = batterySlot;
        return allSlots;
    }

    private boolean isPolymerizable(ItemStack stack) {
        if (level == null || stack.isEmpty()) {
            return false;
        }
        return MioIcifAPI.instance().getRecipeAPI().findNeutronPolymerizerRecipe(stack, level).isPresent();
    }

    @Override
    protected boolean hasValidRecipe() {
        ItemStack input = itemHandler.getStackInSlot(inputSlot);
        return isPolymerizable(input);
    }

    // ------------------------------------------------------------------ 0.1.11.8: the job (recipe values, chain, warm-up, radiation)

    /** Warm-up: the accelerator reaches full power after this many ticks of work and cools in twice as many. */
    public static final int WARMUP_TICKS = 200;
    /**
     * 0.1.11.455: a warm accelerator does this much more at the same power; a cold one runs at its rated speed. Before, a cold
     * one ran at 15 % and paid the full power for it.
     */
    public static final float BEAM_BONUS = 0.5F;
    /** Radiation reach in blocks around an unshielded machine; each adjacent lead block takes one away. */
    public static final int RADIATION_RANGE = 6;
    private static final TagKey<Block> LEAD_BLOCKS =
        BlockTags.create(ResourceLocation.fromNamespaceAndPath("c", "storage_blocks/lead"));

    private double jobProgress;
    private String jobKey = "";
    private float ramp;
    @org.jetbrains.annotations.Nullable private Item target;
    private int radiationRadius;
    private boolean radiating;

    private List<PolymerizerChain.Stage> job() {
        if (level == null) return List.of();
        return PolymerizerChain.job(level, itemHandler.getStackInSlot(inputSlot), target);
    }

    private static String keyOf(List<PolymerizerChain.Stage> job) {
        StringBuilder b = new StringBuilder();
        for (var st : job) b.append(BuiltInRegistries.ITEM.getKey(st.result().getItem())).append('>');
        return b.toString();
    }

    /** Speed of the job against the rated one: 1 cold, 1.5 warm. */
    public float speedFactor() { return 1 + BEAM_BONUS * ramp; }

    @Override
    protected double momentumBonus() { return BEAM_BONUS; }

    @Override
    protected double momentumLevel() { return ramp; }

    /** The stage the job is in at {@code ticks}, and the ticks before it. */
    private int stageAt(List<PolymerizerChain.Stage> job, double ticks, int[] start) {
        int before = 0;
        for (int i = 0; i < job.size(); i++) {
            int t = job.get(i).ticks();
            if (ticks < before + t || i == job.size() - 1) { if (start != null) start[0] = before; return i; }
            before += t;
        }
        return 0;
    }

    /** The current stage's draw (the upgrades and work cycles scale it further). */
    @Override
    public long getEnergyPerTick() {
        if (itemHandler == null || level == null) return DEFAULT_ENERGY_PER_TICK;
        var job = job();
        if (job.isEmpty()) return DEFAULT_ENERGY_PER_TICK;
        return Math.max(1, job.get(stageAt(job, jobProgress, null)).eut());
    }

    private Optional<RecipeSlots.Prepared> plan(
            List<PolymerizerChain.Stage> job) {
        return RecipeSlots.prepare(itemHandler, inputSlot,
            job.get(0).ingredientCount(), outputSlots, List.of(job.get(job.size() - 1).result()));
    }

    @Override
    protected boolean canWork() {
        var job = job();
        if (job.isEmpty() || !hasEnoughEnergy()) return false;
        return RecipeSlots.fits(itemHandler, inputSlot,
            job.get(0).ingredientCount(), outputSlots, List.of(job.get(job.size() - 1).result()));
    }

    /** Its warm-up and the radiation around it while it works. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.detail("spec.mio_icif.warm_up", WARMUP_TICKS, SpecSheet.Unit.TICKS);
        out.detail("spec.mio_icif.radiation_radius", RADIATION_RANGE, SpecSheet.Unit.BLOCKS, SpecSheet.Sense.UP_TO);
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        var items = BuiltInRegistries.ITEM;
        out.data("setting.mio_icif.polymerizer_target", StringTag.valueOf(target == null ? "" : items.getKey(target).toString()), StringTag.valueOf(""), saved -> {
            if (!(saved instanceof StringTag id)) return;
            if (id.getAsString().isEmpty()) setTarget(null);
            else items.getOptional(ResourceLocation.tryParse(id.getAsString())).ifPresent(this::setTarget);
        }, saved -> saved.getAsString().isEmpty() ? Component.translatable("gui.mio_icif.polymerizer.chain.off")
            : Component.translatable("gui.mio_icif.polymerizer.chain.to", items.getOptional(ResourceLocation.tryParse(saved.getAsString()))
                .map(Item::getDescription).orElse(Component.literal(saved.getAsString()))));
    }

    /** A cold accelerator is no problem: an item costs the same energy, and it is warm after 10 seconds of work. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        ItemStack input = itemHandler.getStackInSlot(inputSlot);
        if (input.isEmpty()) {
            out.add(MachineProblem.of(MachineProblem.Cause.NO_INPUT).at(inputSlot));
            return;
        }
        var job = job();
        if (job.isEmpty()) {
            var withMore = PolymerizerChain.step(level, input.copyWithCount(64));
            out.add(withMore != null ? Explain.tooFew(itemHandler, inputSlot, withMore.ingredientCount())
                : Explain.item(MachineProblem.Cause.NO_RECIPE, itemHandler, inputSlot));
        } else if (input.getCount() < job.get(0).ingredientCount()) {
            out.add(Explain.tooFew(itemHandler, inputSlot, job.get(0).ingredientCount()));
        } else if (plan(job).isEmpty()) {
            out.add(Explain.outputFull(itemHandler, outputSlots));
        }
    }

    @Override
    protected void doWork() {
        var job = job();
        if (job.isEmpty()) { stopWork(); return; }
        String key = keyOf(job);
        if (!key.equals(jobKey)) { jobKey = key; jobProgress = 0; }
        float speed = speedFactor();
        if (!consumeEnergy()) { stopWork(); return; }
        isWorking = true;
        jobProgress += getProgressPerTick() * paidShare() * speed;
        ramp = Math.min(1F, ramp + (float) paidShare() / WARMUP_TICKS);
        int total = PolymerizerChain.totalTicks(job);
        maxProgress = total;
        progress = (int) Math.min(total, Math.floor(jobProgress));
        irradiate(job.get(stageAt(job, jobProgress, null)));
        if (jobProgress >= total) finishJob(job);
    }

    private void finishJob(List<PolymerizerChain.Stage> job) {
        var prepared = plan(job);
        if (prepared.isEmpty()) { jobProgress = maxProgress; return; }      // output full: wait at the end
        if (!prepared.get().commit()) { jobProgress = maxProgress; return; }
        jobProgress = 0;
        finishWork();
        setChanged();
        if (canWork()) isWorking = true;
    }

    /** Progress is kept in {@link #jobProgress} (fractional, for the warm-up). */
    @Override
    protected void updateProgress() { }

    /** Neutron radiation: once a second while a radiating step runs, living things in reach get the radiation effect. */
    private void irradiate(PolymerizerChain.Stage stage) {
        radiating = stage.process().radiation();
        if (!radiating || !(level instanceof ServerLevel server)) { radiationRadius = 0; return; }
        int lead = 0;
        for (Direction d : Direction.values()) if (server.getBlockState(worldPosition.relative(d)).is(LEAD_BLOCKS)) lead++;
        radiationRadius = Math.max(0, RADIATION_RANGE - lead);
        if (radiationRadius == 0 || server.getGameTime() % 20 != 0) return;
        var centre = Vec3.atCenterOf(worldPosition);
        for (var e : server.getEntitiesOfClass(LivingEntity.class,
                new AABB(worldPosition).inflate(radiationRadius))) {
            if (e.position().distanceToSqr(centre) > (double) radiationRadius * radiationRadius) continue;
            if (RadiationProtectionUtil.isRadiationProtected(e)) continue;
            e.addEffect(new MobEffectInstance(mio_icif_effects.RADIATION,
                100, 0, false, true));
        }
    }

    /** Menu button 0: the next chain target (none → each product the chain can reach → none). */
    public boolean cycleTarget() {
        if (level == null) return false;
        var targets = PolymerizerChain.targets(level, itemHandler.getStackInSlot(inputSlot));
        int i = target == null ? -1 : targets.indexOf(target);
        setTarget(i + 1 < targets.size() ? targets.get(i + 1) : null);
        return true;
    }

    /** What the chain ends at, null for one step. An item that the input cannot become changes nothing: one step is made. */
    public void setTarget(@org.jetbrains.annotations.Nullable Item next) {
        if (target == next) return;
        target = next;
        setChanged();
    }

    public float getRamp() { return ramp; }
    public double getJobProgress() { return jobProgress; }
    @org.jetbrains.annotations.Nullable public Item getTarget() { return target; }
    public int getRadiationRadius() { return radiating ? radiationRadius : -1; }


    @Override
    protected void state(StateIO s) {
        super.state(s);
        jobProgress = Math.max(0, s.io("PolyJob", jobProgress));
        jobKey = s.io("PolyKey", jobKey);
        ramp = Math.clamp(s.io("PolyRamp", ramp), 0, 1);
        var items = BuiltInRegistries.ITEM;
        var id = s.opt("PolyTarget", target == null ? null : items.getKey(target));
        if (s.loading()) target = id != null && items.containsKey(id) ? items.get(id) : null;
    }

    public ItemStack getResultItem() {
        var job = job();
        return job.isEmpty() ? ItemStack.EMPTY : job.get(job.size() - 1).result().copy();
    }

    public ItemStack getInputItem() {
        return itemHandler.getStackInSlot(inputSlot);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_neutron_polymerizer blockEntity) {
        if (level.isClientSide()) return;
        if (blockEntity instanceof IProducerBlock producer) {
            producer.serverTick();
        }
        blockEntity.syncLit();   // 0.1.11.361: off 20 ticks after the work
        // 0.1.11.8: the accelerator cools when it does not work
        if (!blockEntity.isWorking() && blockEntity.ramp > 0) blockEntity.ramp = Math.max(0F, blockEntity.ramp - 1F / (2 * WARMUP_TICKS));
    }

    /** 0.1.11.111: keeps its own progress model (not the processing machines' exact 0.7^n) for the work cycle time. */
    @Override
    protected double exactProgressPerTick() {
        return Math.max(1, getProgressPerTick());
    }

    // ---- what the screen shows ----

    /** The ticks of the whole job, 0 without one. */
    public int getJobTicks() { return job().isEmpty() ? 0 : PolymerizerChain.totalTicks(job()); }
    /** The stage of the job at work. */
    public int getStage() { return job().isEmpty() ? 0 : stageAt(job(), jobProgress, null); }
    /** The tick of the job that stage starts at. */
    public int getStageStart() {
        int[] start = new int[1];
        if (!job().isEmpty()) stageAt(job(), jobProgress, start);
        return start[0];
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.speed(getRamp());
    }

    /** 0.1.11.455: a short supply slows it down instead of stopping it, and running on adds work. */
    @Override
    protected boolean followsSupply() { return true; }
}
