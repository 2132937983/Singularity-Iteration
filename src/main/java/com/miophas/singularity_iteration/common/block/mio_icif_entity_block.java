package com.miophas.singularity_iteration.common.block;

import com.miophas.singularity_iteration.core.prefab.blockentity.BlockEntityRemoval;
import net.minecraft.core.Direction;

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
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.List;

/**
 * 实体方块基类，继承自 BaseEntityBlock
 * 提供通用的方块实体功能，包括物品掉落处理和方向支持
 * 默认仅支持水平方向（北、南、东、西）
 */
@SuppressWarnings("null")
public abstract class mio_icif_entity_block extends BaseEntityBlock implements com.miophas.singularity_iteration.core.api.machine.INeighbourSignalTracking, BlockEntityRemoval, BlockItemTooltip {
    
    // 定义方向属性（默认仅支持水平方向：北、南、东、西）
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    public mio_icif_entity_block(Properties properties) {
        super(properties);
    }

    /**
     * 0.1.10.38: tells a processing machine that a neighbour changed, so it keeps its redstone input instead of reading the six
     * neighbours every tick (INeighbourSignalTracking). Overrides of this method call super.
     */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, net.minecraft.world.level.redstone.Orientation neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity machine)
            machine.neighbourSignalChanged();
    }

    /**
     * Blocks whose model does not fill the whole cell. Machines use classic IC2 full-cube
     * models again and occlude normally; only these partial shapes (chargers sitting on a
     * plinth, the terminal, laser towers, special cables) let light and neighbour faces through.
     */
    private static final java.util.Set<String> PARTIAL_MODELS = java.util.Set.of(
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
            var key = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(this);
            if (key == null || key.getPath().equals("air")) return false;   // not registered yet: do not cache
            machineModel = key.getNamespace().equals(com.miophas.singularity_iteration.common.Singularity_Iteration.MOD_ID)
                && PARTIAL_MODELS.contains(key.getPath());
        }
        return machineModel;
    }

    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape getOcclusionShape(BlockState state) {
        return usesMachineModel() ? net.minecraft.world.phys.shapes.Shapes.empty() : super.getOcclusionShape(state);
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
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        // settings restored from the item's block-entity data that the block state also displays
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BlockStateMirror mirror) mirror.mirrorToBlockState();
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (state.is(mio_icif_tags.MACHINE) || state.is(mio_icif_tags.CABLE)) {
            LootParams lootParams = params.withParameter(LootContextParams.BLOCK_STATE, state).create(LootContextParamSets.BLOCK);
            var tool = lootParams.contextMap().getOptional(LootContextParams.TOOL);
            if (tool != null && tool.typeHolder().is(Tags.Items.TOOLS_WRENCH)) {
                List<ItemStack> drops = new ArrayList<>();
                ItemStack dropStack = new ItemStack(this);
                BlockEntity blockEntity = lootParams.contextMap().getOptional(LootContextParams.BLOCK_ENTITY);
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
                if (!salvage.is(this.asItem()) && lootParams.contextMap().getOptional(LootContextParams.THIS_ENTITY) instanceof net.minecraft.world.entity.player.Player player)
                    com.miophas.singularity_iteration.common.advancement.SiAdvancements.grant(player, "broken_machine", "broken");
                return drops;
            }
        }
        return super.getDrops(state, params);
    }

    /**
     * 方块被破坏时掉落物品栏中的物品
     * @param state 当前方块状态
     * @param level 世界
     * @param pos 方块位置
     * @param newState 新方块状态
     * @param movedByPiston 是否由活塞移动
     */
    @Override
    public void beforeBlockEntityRemoval(BlockState state, Level level, BlockPos pos, BlockState newState, net.minecraft.world.level.block.entity.BlockEntity removedEntity) {
        if (!state.is(newState.getBlock())) {
            if (!level.isClientSide()) {
                BlockEntity blockEntity = removedEntity;
                if (blockEntity instanceof com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity producer) {
                    producer.dropPendingItems();
                }
                if (blockEntity instanceof Container container) {
                    // 掉落物品栏中的所有物品
                    for (int i = 0; i < container.getContainerSize(); i++) {
                        ItemStack itemStack = container.getItem(i);
                        if (!itemStack.isEmpty()) {
                            // 在原位置生成物品实体
                            double x = pos.getX() + 0.5;
                            double y = pos.getY() + 0.5;
                            double z = pos.getZ() + 0.5;
                            ItemEntity itemEntity = new ItemEntity(level, x, y, z, itemStack);
                            level.addFreshEntity(itemEntity);
                        }
                    }
                    // 清空物品栏，避免重复掉落
                    container.clearContent();
                }
            }
            // 调用父类方法处理其他逻辑

        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag flag) {
        java.util.List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
        addBlockTooltip(stack, tooltip);
        addVoltageTierTooltip(stack, tooltip);
        tooltip.forEach(tooltipOutput);
    }

    protected void addBlockTooltip(ItemStack stack, List<Component> tooltip) {
    }

    private void addVoltageTierTooltip(ItemStack stack, List<Component> tooltip) {
        CableTier tier = null;

        var customData = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (customData != null) {
            CompoundTag tag = BlockStorageData.copyTag(customData);
            if (tag.contains("cable_tier")) {
                String tierName = tag.getStringOr("cable_tier", "");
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
        if (tier != null && !(this instanceof com.miophas.singularity_iteration.common.block.wire.mio_icif_block_wire)) {
            // 以"能量等级"数字显示（LV = 能量等级1，MV = 能量等级2 ……）
            // 0.1.11.30 (cable audit D-2): with the tier name and as the largest packet, as Jade shows it (it read "32 EU/t")
            String packet = tier.powerRating >= Long.MAX_VALUE / 2 ? "∞" : String.format(java.util.Locale.ROOT, "%,d", tier.powerRating);
            String tierDisplay = tier.getEnergyLevel() + " · " + tier.getDisplayName() + " "
                + Component.translatable("jade.siteration.tier_packet", packet).getString();
            tooltip.add(Component.translatable("tooltip.siteration.voltage_tier", tierDisplay)
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    public static long getStoredEnergyFromStack(ItemStack stack) {
        var customData = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (customData != null) {
            CompoundTag tag = BlockStorageData.copyTag(customData);
            if (tag.contains("energy")) {
                return tag.getLongOr("energy", 0L);
            }
        }
        return -1;
    }

    // ---- 0.1.11.13: comparators on every generator --------------------------------------------------------------------

    private Boolean generatorBlock;

    /** A block registered under generator/ (the EU generators). */
    private boolean generatorBlock() {
        if (generatorBlock == null) {
            var key = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(this);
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
    protected int getAnalogOutputSignal(BlockState state, net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, net.minecraft.core.Direction direction) {
        if (generatorBlock() && level.getBlockEntity(pos) instanceof com.miophas.singularity_iteration.core.api.machine.IComparatorSource source)
            return Math.max(0, Math.min(15, source.comparatorSignal()));
        return super.getAnalogOutputSignal(state, level, pos, direction);
    }
}
