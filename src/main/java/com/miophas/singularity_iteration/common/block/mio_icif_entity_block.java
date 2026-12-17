package com.miophas.singularity_iteration.common.block;

import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.mio_icif_wire;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.common.util.mio_icif_tags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.List;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.advancement.SiAdvancements;
import com.miophas.singularity_iteration.common.block.wire.mio_icif_block_wire;
import com.miophas.singularity_iteration.core.api.machine.IComparatorSource;
import com.miophas.singularity_iteration.core.api.machine.IEnergyContainerBlock;
import com.miophas.singularity_iteration.core.api.machine.IGeneratorBlock;
import com.miophas.singularity_iteration.core.api.machine.INeighbourSignalTracking;
import com.miophas.singularity_iteration.core.api.machine.IProducerBlock;
import com.miophas.singularity_iteration.core.api.reactor.IReactorController;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.StoredItems;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 实体方块基类，继承自 BaseEntityBlock
 * 提供通用的方块实体功能，包括物品掉落处理和方向支持
 * 默认仅支持水平方向（北、南、东、西）
 */
@SuppressWarnings("null")
public abstract class mio_icif_entity_block extends BaseEntityBlock implements INeighbourSignalTracking {
    
    // 定义方向属性（默认仅支持水平方向：北、南、东、西）
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public mio_icif_entity_block(Properties properties) {
        super(properties);
    }

    /**
     * 0.1.10.38: tells a processing machine that a neighbour changed, so it keeps its redstone input instead of reading the six
     * neighbours every tick (INeighbourSignalTracking). Overrides of this method call super.
     */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof AbstractProcessingMachineBlockEntity machine)
            machine.neighbourSignalChanged();
    }

    /**
     * Blocks whose model does not fill the whole cell. Machines use classic IC2 full-cube
     * models again and occlude normally; only these partial shapes (chargers sitting on a
     * plinth, the terminal, laser towers, special cables) let light and neighbour faces through.
     */
    private static final Set<String> PARTIAL_MODELS = Set.of(
        "wiring/block_batbox_charger", "wiring/block_cesu_charger", "wiring/block_mfe_charger",
        "wiring/block_mfsu_charger", "wiring/block_lesu_charger", "wiring/block_eesu_charger",
        "wiring/block_energy_terminal", "wiring/block_eu_detector_cable", "wiring/block_eu_splitter_cable",
        "producer/block_laser_defense_tower", "producer/block_sky_patrol_laser_tower",
        // 0.1.11.154: the solar panels' models (SCXSYGL) reach into the cells around them
        "generator/block_solar_generator", "generator/block_advanced_solar_panel", "generator/block_hybrid_solar_panel",
        "generator/block_ultimate_hybrid_solar_panel", "generator/block_quantum_solar_panel",
        "generator/block_mets_advanced_solar_generator", "generator/block_photon_resonance_solar_generator",
        "generator/block_ultimate_photon_resonance_solar_generator",
        // 0.1.11.212 (MT1): the molecular transformer's four-corner chamber is open at the sides
        "producer/block_molecular_transformer",
        // 0.1.11.254 (K4): the body of the miner is 12 of 16 high, with the derrick on it
        "producer/block_miner_elc",
        // 0.1.11.257 (MN2): the same for the advanced miner, with the cradle of its core on it
        "producer/block_advanced_miner_elc");
    private Boolean machineModel;

    protected boolean usesMachineModel() {
        if (machineModel == null) {
            var key = BuiltInRegistries.BLOCK.getKey(this);
            if (key == null || key.getPath().equals("air")) return false;   // not registered yet: do not cache
            machineModel = key.getNamespace().equals(Singularity_Iteration.MOD_ID)
                && PARTIAL_MODELS.contains(key.getPath());
        }
        return machineModel;
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return usesMachineModel() ? Shapes.empty() : super.getOcclusionShape(state, level, pos);
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return false;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        super.createBlockStateDefinition(builder);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // 正面朝向玩家（仅水平方向）
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @org.jetbrains.annotations.Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        // settings restored from the item's block-entity data that the block state also displays
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BlockStateMirror mirror) mirror.mirrorToBlockState();
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (state.is(mio_icif_tags.MACHINE) || state.is(mio_icif_tags.CABLE)) {
            LootParams lootParams = params.withParameter(LootContextParams.BLOCK_STATE, state).create(LootContextParamSets.BLOCK);
            ItemStack tool = lootParams.getParameter(LootContextParams.TOOL);
            if (!tool.isEmpty() && tool.is(Tags.Items.TOOLS_WRENCH)) {
                List<ItemStack> drops = new ArrayList<>();
                ItemStack dropStack = new ItemStack(this);
                BlockEntity blockEntity = lootParams.getParamOrNull(LootContextParams.BLOCK_ENTITY);
                if (blockEntity != null && state.is(mio_icif_tags.MACHINE)) {
                    // full settings (modes, filters, upgrades, energy...) travel with the item;
                    // the inventory too when the SI wrench kept it in the machine
                    // the SI wrench captured everything (inventory included) before removal; any other
                    // wrench gets the settings, the inventory having been spilled by onRemove
                    CompoundTag data = MachineItemData.takeCarried(blockEntity.getBlockPos());
                    if (data == null) data = MachineItemData.capture(blockEntity, lootParams.getLevel().registryAccess(), false);
                    MachineItemData.apply(dropStack, data);
                }
                // 0.1.10.15: a cable drops a plain item. It used to get {id, energy} (the EU passing
                // through, often 0), so a wrenched cable never stacked with a crafted one.
                drops.add(dropStack);
                return drops;
            }
            if (state.is(mio_icif_tags.MACHINE)) {
                // 0.1.8.0: the hull follows the recipe (see MachineSalvage). A machine without a
                // hull in its recipe (for example the BatBox) no longer drops a basic hull.
                List<ItemStack> drops = new ArrayList<>();
                ItemStack salvage = MachineSalvage.salvage(lootParams.getLevel(), this);
                drops.add(salvage);
                // 0.1.11.79: a player who broke the machine without a wrench (it became its hull) gets "A Cold Shell"
                if (!salvage.is(this.asItem()) && lootParams.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof Player player)
                    SiAdvancements.grant(player, "broken_machine", "broken");
                return drops;
            }
        }
        return super.getDrops(state, params);
    }

    /**
     * Spills the inventory when the block is replaced by another block (broken, exploded, set by a command).
     *
     * <p>0.1.11.362 (structure review, group 3): the one removal hook of the machine blocks. A container block entity spills
     * and clears its container (as before); any other spills {@link #spilledInventory}. Forty-one blocks had a copy of this
     * hook for their own item handler; the drop generator's ash pit, the Stirling kinetic generator, the solar distiller and
     * the large fabricator's scrap port had none and lost their items. Subclasses that do more on removal (multiblocks, chunk
     * loader, pending drops) do it and call this method. DropSnapshotGameTests checks every block.
     */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (!level.isClientSide) {
                BlockEntity blockEntity = level.getBlockEntity(pos);
                if (blockEntity != null) spill(level, pos, blockEntity);
            }
            super.onRemove(state, level, pos, newState, movedByPiston);
        }
    }

    private void spill(Level level, BlockPos pos, BlockEntity blockEntity) {
        if (blockEntity instanceof AbstractProcessingMachineBlockEntity producer) {
            producer.dropPendingItems();
        }
        boolean any = false;
        if (blockEntity instanceof Container container) {
            for (int i = 0; i < container.getContainerSize(); i++) {
                ItemStack itemStack = container.getItem(i);
                if (!itemStack.isEmpty()) {
                    level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, itemStack));
                    any = true;
                }
            }
            // cleared, so that nothing spills a second copy
            container.clearContent();
        } else {
            IItemHandler handler = spilledInventory(blockEntity);
            if (handler != null) {
                for (int i = 0; i < handler.getSlots(); i++) {
                    ItemStack itemStack = handler.getStackInSlot(i);
                    if (itemStack.isEmpty()) continue;
                    // a copy: some handlers hand out views; the modifiable ones are emptied
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), itemStack.copy());
                    if (handler instanceof IItemHandlerModifiable modifiable) modifiable.setStackInSlot(i, ItemStack.EMPTY);
                    any = true;
                }
            }
        }
        for (ItemStack extra : takeOverflow(blockEntity, level.registryAccess()))   // 0.1.11.384
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), extra);
        if (any) level.updateNeighbourForOutputSignal(pos, this);
    }

    /** 0.1.11.384: the items of {@code blockEntity}'s inventory that have no slot any more ({@code StoredItems}), taken out. */
    static List<ItemStack> takeOverflow(BlockEntity blockEntity, HolderLookup.Provider registries) {
        if (blockEntity instanceof StatefulBlockEntity stateful) return stateful.takeOverflow(registries);
        return blockEntity.getBlockState().getBlock() instanceof mio_icif_entity_block block
            && block.spilledInventory(blockEntity) instanceof StoredItems inventory
            ? inventory.takeOverflow(registries) : List.of();
    }

    /**
     * The item handler spilled on removal when the block entity is not a {@link Container}: by default the inventory of the
     * SI block entity kinds that keep one; null for none. A block narrows or widens it here (the magnetizer spills only its
     * battery slot).
     */
    @org.jetbrains.annotations.Nullable
    protected IItemHandler spilledInventory(BlockEntity blockEntity) {
        if (blockEntity instanceof AbstractHeatBlockEntity heat) return heat.getItemHandler();
        if (blockEntity instanceof IProducerBlock producer) return producer.getItemHandler();
        if (blockEntity instanceof IGeneratorBlock generator) return generator.getItemHandler();
        if (blockEntity instanceof IEnergyContainerBlock container) return container.getItemHandler();
        if (blockEntity instanceof IReactorController reactor) return reactor.getItemHandler();
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        addBlockTooltip(stack, tooltip);
        addVoltageTierTooltip(stack, tooltip);
    }

    protected void addBlockTooltip(ItemStack stack, List<Component> tooltip) {
    }

    private void addVoltageTierTooltip(ItemStack stack, List<Component> tooltip) {
        CableTier tier = null;

        CustomData customData = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            if (tag.contains("cable_tier")) {
                String tierName = tag.getString("cable_tier");
                try {
                    tier = CableTier.getTier(tierName);
                } catch (Exception ignored) {
                }
            }
        }

        if (tier == null) {
            BlockEntity tempEntity = newBlockEntity(BlockPos.ZERO, defaultBlockState());
            if (tempEntity instanceof AbstractEnergyBlockEntity energyBlock) {
                ICableTier apiTier = energyBlock.getEffectiveCableTier();
                if (apiTier instanceof CableTier cableTier) {
                    tier = cableTier;
                }
            }   // 0.1.11.30: a cable shows its own lines (largest packet, loss, shock): mio_icif_block_wire
        }

        // 0.1.11.30: a cable shows its own lines instead (largest packet, loss, shock: mio_icif_block_wire)
        if (tier != null && !(this instanceof mio_icif_block_wire)) {
            // 以"能量等级"数字显示（LV = 能量等级1，MV = 能量等级2 ……）
            // 0.1.11.30 (cable audit D-2): with the tier name and as the largest packet, as Jade shows it (it read "32 EU/t")
            String packet = tier.powerRating >= Long.MAX_VALUE / 2 ? "∞" : String.format(Locale.ROOT, "%,d", tier.powerRating);
            String tierDisplay = tier.getEnergyLevel() + " · " + tier.getDisplayName() + " "
                + Component.translatable("jade.mio_icif.tier_packet", packet).getString();
            tooltip.add(Component.translatable("tooltip.mio_icif.voltage_tier", tierDisplay)
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    public static long getStoredEnergyFromStack(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            if (tag.contains("energy")) {
                return tag.getLong("energy");
            }
        }
        return -1;
    }

    // ---- 0.1.11.13: comparators on every generator --------------------------------------------------------------------

    private Boolean generatorBlock;

    /** A block registered under generator/ (the EU generators). */
    private boolean generatorBlock() {
        if (generatorBlock == null) {
            var key = BuiltInRegistries.BLOCK.getKey(this);
            generatorBlock = key != null && key.getPath().startsWith("generator/");
        }
        return generatorBlock;
    }

    /**
     * Generators give a comparator signal: by default the share of their energy storage filled, fuel generators the fuel
     * left (see {@link com.miophas.singularity_iteration.core.api.machine.IComparatorSource}). Other machine blocks keep
     * their own (most have none).
     */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return generatorBlock() || super.hasAnalogOutputSignal(state);
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (generatorBlock() && level.getBlockEntity(pos) instanceof IComparatorSource source)
            return Math.max(0, Math.min(15, source.comparatorSignal()));
        return super.getAnalogOutputSignal(state, level, pos);
    }
}
