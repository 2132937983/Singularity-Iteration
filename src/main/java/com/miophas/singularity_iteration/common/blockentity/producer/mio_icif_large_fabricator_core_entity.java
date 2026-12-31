package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;
import com.miophas.singularity_iteration.common.multiblock.StructureCheck;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyPart;
import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.blockentity.MachineConversion;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.menu.producer.LargeFabricatorCoreMenu;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.machine.IMultiblockStructure;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyCore;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_large_fabricator_validator;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_multiblock_manager;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import com.miophas.singularity_iteration.common.recipe.generic.MassFabricatorRecipe;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

@SuppressWarnings("null")
public class mio_icif_large_fabricator_core_entity extends MultiblockEnergyCore implements BlockEntityCapabilities.FluidOwner {

    private static final long DEFAULT_CAPACITY = 0L;
    private static final ICableTier MAX_TIER =
        MioIcifAPI.instance().getEnergyNetAPI().getCableTier("max");

    public static final long ENERGY_PER_MB = 800000L;
    private static final int STRUCTURE_CHECK_INTERVAL = 15;

    public static final int UUMATTER_TANK_CAPACITY = 128000;

    @Nullable
    private IMultiblockStructure multiblockStructure;

    private int inputModuleCount = 0;
    private int tankModuleCount = 0;
    private int scrapModuleCount = 0;
    private int tickCounter = 0;
    private boolean needsRevalidation = false;

    protected final FluidTank uuMatterTank;

    public mio_icif_large_fabricator_core_entity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.LARGE_FABRICATOR_CORE.get(), DEFAULT_CAPACITY, 0, 0, MAX_TIER);
        this.uuMatterTank = new FluidTank(UUMATTER_TANK_CAPACITY, fluidStack ->
            fluidStack.getFluid() == mio_icif_fluids.UUMATTER.get());
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_large_fabricator_core_entity blockEntity) {
        if (level.isClientSide()) return;

        if (blockEntity.needsRevalidation) {
            blockEntity.needsRevalidation = false;
            blockEntity.revalidateAfterLoad(level, pos);
        }

        AbstractEnergyBlockEntity.tick(level, pos, state, blockEntity);

        blockEntity.tickCounter++;
        if (blockEntity.tickCounter >= STRUCTURE_CHECK_INTERVAL) {
            blockEntity.tickCounter = 0;
            if (blockEntity.isStructureComplete()) {
                mio_icif_multiblock_manager<?> manager =
                    mio_icif_multiblock_manager.getStructureByController(level, pos);
                if (manager != null) {
                    manager.validateStructure(level);
                } else {
                    blockEntity.onMultiblockBroken();
                }
            }
        }

        if (blockEntity.isStructureComplete()) {
            blockEntity.processFabrication(level, pos);
        }
    }

    /**
     * For recipe viewers: {@link #ENERGY_PER_MB} EU per mB of UU-matter; the scrap module's value pays
     * that EU one for one.
     */
    public static List<MachineConversion> conversions() {
        return conversions(null);
    }

    /**
     * {@link #conversions()} with the scrap module's amplifiers: the Mass Fabricator amplifier recipes of
     * {@code recipes} (when given), then the built-in amplifiers no recipe covers, each item worth its
     * amplifier value × {@link mio_icif_large_fabricator_scrap_entity#AMPLIFIER_MULTIPLIER} EU.
     */
    public static List<MachineConversion> conversions(@Nullable RecipeManager recipes) {
        var core = mio_icif_blocks.LARGE_FABRICATOR_CORE.get();
        var uu = mio_icif_fluids.UUMATTER.get();
        List<MachineConversion> all = new ArrayList<>();
        all.add(MachineConversion.of(core, mio_icif_blocks.LARGE_FABRICATOR_INPUT_IV.get(), mio_icif_blocks.LARGE_FABRICATOR_TANK.get())
            .fluidOut(uu, 1).note("conversion.mio_icif.fabricator.energy", ENERGY_PER_MB).build());
        var amplifierRecipes = recipes == null ? List.<RecipeHolder<MassFabricatorRecipe>>of()
            : recipes.getAllRecipesFor(mio_icif_ModRecipes.MASS_FABRICATOR.type());
        for (var holder : amplifierRecipes) {
            all.add(scrapConversion(holder.value().getIngredient().getItems(),
                (long) holder.value().getCredit() * mio_icif_large_fabricator_scrap_entity.AMPLIFIER_MULTIPLIER));
        }
        for (ItemStack amplifier : List.of(new ItemStack(mio_icif_normal.SCRAP.get()), new ItemStack(mio_icif_normal.SCRAPBOX.get()),
                new ItemStack(mio_icif_resources.THORIUM_SCRAP.get()))) {
            if (amplifierRecipes.stream().anyMatch(holder -> holder.value().getIngredient().test(amplifier))) continue;
            all.add(scrapConversion(new ItemStack[] {amplifier}, mio_icif_large_fabricator_scrap_entity.scrapValueOf(null, amplifier)));
        }
        return all;
    }

    private static MachineConversion scrapConversion(ItemStack[] items, long value) {
        return MachineConversion.of(mio_icif_blocks.LARGE_FABRICATOR_CORE.get(), mio_icif_blocks.LARGE_FABRICATOR_SCRAP.get())
            .itemIn(items).fluidOut(mio_icif_fluids.UUMATTER.get(), 1)
            .note("conversion.mio_icif.fabricator.energy", ENERGY_PER_MB)
            .note("conversion.mio_icif.fabricator.saves", value).build();
    }

    /**
     * One mB per tick at most, like IC2 {@code TileEntityMatter.attemptGeneration}. 0.1.10.14: the input
     * modules' buffers are pooled, as IC2's single buffer: the EU may come from several modules. Until
     * then one module had to hold the whole {@link #ENERGY_PER_MB} by itself.
     */
    private void processFabrication(Level level, BlockPos pos) {
        distributeUuMatterToTanks();

        List<mio_icif_large_fabricator_input_iv_entity> inputs = new ArrayList<>();
        long pooled = 0;
        for (Direction direction : Direction.values()) {
            if (level.getBlockEntity(pos.relative(direction)) instanceof mio_icif_large_fabricator_input_iv_entity input) {
                inputs.add(input);
                pooled += input.getStoredEnergy();
            }
        }
        if (inputs.isEmpty() || !canProduceUuMatter()) return;

        // The scrap module's value pays first; the inputs only need the EU the scrap leaves.
        mio_icif_large_fabricator_scrap_entity scrapModule = findScrapModule();
        long discount = scrapDiscount(scrapModule);
        long cost = ENERGY_PER_MB - discount;
        if (pooled < cost) return;
        if (discount > 0) scrapModule.consumeScrapValue(discount);
        for (var input : inputs) {
            if (cost <= 0) break;
            cost -= input.consumeEnergy(cost, false);
        }
        produceUuMatter();
    }

    /** The EU of one mB that the scrap value pays. */
    private static long scrapDiscount(@Nullable mio_icif_large_fabricator_scrap_entity scrapModule) {
        return scrapModule == null ? 0L : (long) Math.min(scrapModule.getScrapValue(), (float) ENERGY_PER_MB);
    }

    private final StructureCheck structureCheck = new StructureCheck(new mio_icif_large_fabricator_validator());

    @Override
    protected void explainStructure(List<MachineProblem> out) { out.add(structureCheck.problem(level, worldPosition)); }

    /** The input modules pay for the UU-matter; the core has no connection of its own. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.energy_per_mb", ENERGY_PER_MB, SpecSheet.Unit.EU);
        out.main("spec.mio_icif.tank", UUMATTER_TANK_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    /** The input modules are the load, not this block. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.priority");
    }

    /** The conditions of {@link #processFabrication}: room for UU-matter, then the EU of one mB in the input modules. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (!isStructureComplete() || isRunning()) return;
        if (!canProduceUuMatter()) {
            out.add(MachineProblem.of(Cause.TANK_FULL).about(Explain.name(mio_icif_fluids.UUMATTER.get()))
                .amount(getTotalUuMatterAmount(), getTotalUuMatterCapacity(), Unit.MILLIBUCKETS));
            return;
        }
        long pooled = getInputEnergy(), cost = ENERGY_PER_MB - scrapDiscount(findScrapModule());
        if (pooled < cost) out.add(MachineProblem.of(pooled <= 0 ? Cause.NO_POWER : Cause.CHARGING).amount(pooled, cost, Unit.EU));
    }

    /** Adds what the core of a module says: its formed core, or the unformed core beside it. */
    static void explainModule(MultiblockEnergyPart part, List<MachineProblem> out) {
        BlockPos at = part.isStructureCompleted() ? part.getCorePosition() : null;
        if (at != null && part.getLevel() != null && part.getLevel().isLoaded(at)
                && part.getLevel().getBlockEntity(at) instanceof mio_icif_large_fabricator_core_entity core) StructureCheck.repeat(core, out);
        else StructureCheck.loosePart(part, mio_icif_large_fabricator_core_entity.class::isInstance, out);
    }

    private boolean canProduceUuMatter() {
        if (uuMatterTank.getFluidAmount() < uuMatterTank.getCapacity()) {
            return true;
        }
        if (level == null) return false;
        for (Direction direction : Direction.values()) {
            BlockPos partPos = getBlockPos().relative(direction);
            BlockEntity partBe = level.getBlockEntity(partPos);
            if (partBe instanceof mio_icif_large_fabricator_tank_entity tankEntity) {
                if (tankEntity.getUuMatterTank().getFluidAmount() < tankEntity.getUuMatterTank().getCapacity()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** EN: Game time of the last produced millibucket. ZH: 最后一次产出 1 mB 的游戏时间。JA: 最後に 1 mB 生産したゲーム時刻。 */
    private long lastProducedTick = Long.MIN_VALUE / 2;

    /**
     * <p><b>EN:</b> 0.1.8.1: RUNNING while the core produced UU-matter in the last second. The status
     * tracker syncs this state to clients (lamp and loop sound).
     * <p><b>ZH:</b> 0.1.8.1：核心在最近 1 秒内产出过 UU 物质时为 RUNNING。状态追踪器把此状态同步到客户端（指示灯与循环音效）。
     * <p><b>JA:</b> 0.1.8.1：直近 1 秒以内に UU 物質を生産していれば RUNNING。状態トラッカーがクライアントへ同期する（ランプとループ音）。
     */
    @Override
    public MachineStatus machineStatus() {
        if (level != null && level.getGameTime() - lastProducedTick <= 20)
            return MachineStatus.RUNNING;
        return super.machineStatus();
    }

    private void produceUuMatter() {
        if (level == null) return;
        lastProducedTick = level.getGameTime();
        for (Direction direction : Direction.values()) {
            BlockPos partPos = getBlockPos().relative(direction);
            BlockEntity partBe = level.getBlockEntity(partPos);
            if (partBe instanceof mio_icif_large_fabricator_tank_entity tankEntity) {
                if (tankEntity.getUuMatterTank().getFluidAmount() < tankEntity.getUuMatterTank().getCapacity()) {
                    tankEntity.getUuMatterTank().fill(
                        new FluidStack(mio_icif_fluids.UUMATTER.get(), 1),
                        IFluidHandler.FluidAction.EXECUTE);
                    tankEntity.setChanged();
                    setChanged();
                    return;
                }
            }
        }
        uuMatterTank.fill(new FluidStack(mio_icif_fluids.UUMATTER.get(), 1), IFluidHandler.FluidAction.EXECUTE);
        setChanged();
    }

    @Nullable
    private mio_icif_large_fabricator_scrap_entity findScrapModule() {
        if (level == null) return null;
        for (Direction direction : Direction.values()) {
            BlockPos partPos = getBlockPos().relative(direction);
            BlockEntity partBe = level.getBlockEntity(partPos);
            if (partBe instanceof mio_icif_large_fabricator_scrap_entity scrapEntity) {
                return scrapEntity;
            }
        }
        return null;
    }

    private float getCachedScrapValue() {
        mio_icif_large_fabricator_scrap_entity scrapModule = findScrapModule();
        return scrapModule != null ? scrapModule.getScrapValue() : 0.0f;
    }

    private void distributeUuMatterToTanks() {
        if (level == null) return;
        if (uuMatterTank.getFluidAmount() <= 0) return;
        for (Direction direction : Direction.values()) {
            BlockPos partPos = getBlockPos().relative(direction);
            BlockEntity partBe = level.getBlockEntity(partPos);
            if (partBe instanceof mio_icif_large_fabricator_tank_entity tankEntity) {
                if (uuMatterTank.getFluidAmount() <= 0) break;
                if (tankEntity.getUuMatterTank().getFluidAmount() < tankEntity.getUuMatterTank().getCapacity()) {
                    int toDrain = Math.min(uuMatterTank.getFluidAmount(),
                        tankEntity.getUuMatterTank().getCapacity() - tankEntity.getUuMatterTank().getFluidAmount());
                    FluidStack drained = uuMatterTank.drain(toDrain, IFluidHandler.FluidAction.EXECUTE);
                    if (!drained.isEmpty()) {
                        tankEntity.getUuMatterTank().fill(drained, IFluidHandler.FluidAction.EXECUTE);
                        tankEntity.setChanged();
                    }
                }
            }
        }
    }

    private void revalidateAfterLoad(Level level, BlockPos pos) {
        mio_icif_multiblock_manager<?> existing =
            mio_icif_multiblock_manager.getStructureByController(level, pos);
        if (existing != null && existing.isValid()) {
            return;
        }
        mio_icif_large_fabricator_validator validator =
            new mio_icif_large_fabricator_validator();
        mio_icif_multiblock_manager<mio_icif_large_fabricator_validator> manager =
            new mio_icif_multiblock_manager<>(pos, validator);
        if (manager.tryForm(level)) {
            setChanged();
        } else {
            onMultiblockBroken();
        }
    }

    @Override
    public void onMultiblockFormed(IMultiblockStructure structure) {
        this.multiblockStructure = structure;
        this.setStructureComplete(true);

        Map<String, Object> data = structure.getStructureData();

        Object inputObj = data.get("inputModuleCount");
        Object tankObj = data.get("tankModuleCount");
        Object scrapObj = data.get("scrapModuleCount");

        this.inputModuleCount = (inputObj instanceof Integer) ? (Integer) inputObj : 0;
        this.tankModuleCount = (tankObj instanceof Integer) ? (Integer) tankObj : 0;
        this.scrapModuleCount = (scrapObj instanceof Integer) ? (Integer) scrapObj : 0;

        setChanged();
    }

    @Override
    public void onMultiblockBroken() {
        this.multiblockStructure = null;
        this.setStructureComplete(false);
        this.inputModuleCount = 0;
        this.tankModuleCount = 0;
        this.scrapModuleCount = 0;
        setChanged();
    }

    /** 0.1.11.265: what is on each face, for the screen: none (or another block), input, tank or scrap module. */
    public static final int FACE_NONE = 0, FACE_INPUT = 1, FACE_TANK = 2, FACE_SCRAP = 3;

    public int faceKind(Direction face) {
        if (level == null) return FACE_NONE;
        BlockEntity part = level.getBlockEntity(getBlockPos().relative(face));
        return part instanceof mio_icif_large_fabricator_input_iv_entity ? FACE_INPUT : part instanceof mio_icif_large_fabricator_tank_entity ? FACE_TANK
            : part instanceof mio_icif_large_fabricator_scrap_entity ? FACE_SCRAP : FACE_NONE;
    }

    /** 0.1.11.265: how full the module on that face is, 0 to 1000: EU of an input, UU-matter of a tank, scrap value of the scrap module (of one millibucket). */
    public int faceFill(Direction face) {
        if (level == null) return 0;
        BlockEntity part = level.getBlockEntity(getBlockPos().relative(face));
        double share = 0;
        if (part instanceof mio_icif_large_fabricator_input_iv_entity input) share = input.getStoredEnergy() / (double) Math.max(1, input.getEnergyCapacity());
        else if (part instanceof mio_icif_large_fabricator_tank_entity tank) share = tank.getUuMatterTank().getFluidAmount() / (double) Math.max(1, tank.getUuMatterTank().getCapacity());
        else if (part instanceof mio_icif_large_fabricator_scrap_entity scrap) share = scrap.getScrapValue() / (double) ENERGY_PER_MB;
        return (int) Math.round(1000 * Math.max(0, Math.min(1, share)));
    }

    /** 0.1.11.265: the EU in all input modules, and room for how much. */
    public long getInputEnergy() { return inputSum(false); }
    public long getInputCapacity() { return inputSum(true); }
    private long inputSum(boolean capacity) {
        if (level == null) return 0;
        long sum = 0;
        for (Direction d : Direction.values())
            if (level.getBlockEntity(getBlockPos().relative(d)) instanceof mio_icif_large_fabricator_input_iv_entity input)
                sum += capacity ? input.getEnergyCapacity() : input.getStoredEnergy();
        return sum;
    }

    /** 0.1.11.265: whether it made UU-matter in the last second. */
    public boolean isRunning() { return level != null && level.getGameTime() - lastProducedTick <= 20; }

    public int getInputModuleCount() { return inputModuleCount; }
    public int getTankModuleCount() { return tankModuleCount; }
    public int getScrapModuleCount() { return scrapModuleCount; }
    public float getScrapValue() { return getCachedScrapValue(); }
    public FluidTank getUuMatterTank() { return uuMatterTank; }
    public int getTotalUuMatterAmount() {
        int total = uuMatterTank.getFluidAmount();
        if (level != null) {
            for (Direction direction : Direction.values()) {
                BlockPos partPos = getBlockPos().relative(direction);
                BlockEntity partBe = level.getBlockEntity(partPos);
                if (partBe instanceof mio_icif_large_fabricator_tank_entity tankEntity) {
                    total += tankEntity.getUuMatterTank().getFluidAmount();
                }
            }
        }
        return total;
    }

    public int getTotalUuMatterCapacity() {
        int total = uuMatterTank.getCapacity();
        if (level != null) {
            for (Direction direction : Direction.values()) {
                BlockPos partPos = getBlockPos().relative(direction);
                BlockEntity partBe = level.getBlockEntity(partPos);
                if (partBe instanceof mio_icif_large_fabricator_tank_entity tankEntity) {
                    total += tankEntity.getUuMatterTank().getCapacity();
                }
            }
        }
        return total;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.large_fabricator_core");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new LargeFabricatorCoreMenu(containerId, playerInventory, this);
    }

    public IFluidHandler getFluidHandlerCapability(@Nullable Direction side) {
        return uuMatterTank;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        inputModuleCount = s.io("inputModuleCount", inputModuleCount);
        tankModuleCount = s.io("tankModuleCount", tankModuleCount);
        scrapModuleCount = s.io("scrapModuleCount", scrapModuleCount);
        s.tank("UuMatterTank", uuMatterTank);
        if (s.loading()) {
            if (isStructureComplete()) {
                needsRevalidation = true;
            }
        }
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.running(isRunning());
    }
}