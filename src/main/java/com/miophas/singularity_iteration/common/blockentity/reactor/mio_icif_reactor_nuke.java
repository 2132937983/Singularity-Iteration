package com.miophas.singularity_iteration.common.blockentity.reactor;

import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;

import com.miophas.singularity_iteration.core.api.item.IReactorChamber;

import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_nuclear_material;
import com.miophas.singularity_iteration.common.menu.generator.NukeMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

@SuppressWarnings("null")
public class mio_icif_reactor_nuke extends com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity implements WorldlyContainer, MenuProvider, IReactorChamber {

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .extra(8)
        .nuclear(1)
        .build();

    public static final int SLOT_COUNT = 9;
    public static final int ICTNT_SLOT_START = 0;   // IC-TNT槽(EXTRA)
    public static final int ICTNT_SLOT_COUNT = 8;
    public static final int NUCLEAR_SLOT = 8;        // 核材料槽 (NUCLEAR)
    
    // 引爆倒计时
    public static final int COUNTDOWN_TICKS = 600; // 30秒= 600 ticks
    private int countdownTicks = 0;
    private boolean isArmed = false;

    protected MachineItemHandler itemHandler;

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> countdownTicks;
                case 1 -> isArmed ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> countdownTicks = value;
                case 1 -> isArmed = value != 0;
            }
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    public mio_icif_reactor_nuke(BlockPos pos, BlockState state) {
        super(com.miophas.singularity_iteration.common.registry.mio_icif_block_entities.NUKE_ENTITY_TYPE.get(), pos, state);
        this.itemHandler = new MachineItemHandler(LAYOUT) {
            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
            }
        };
        this.itemHandler.setValidator((slot, stack, slotType) -> mio_icif_reactor_nuke.this.canPlaceItem(slot, stack));
    }

    public MachineItemHandler getItemHandler() { return itemHandler; }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            if (!itemHandler.getStackInSlot(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return isValidSlot(slot) ? itemHandler.getStackInSlot(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot < 0 || slot >= itemHandler.getSlots() || amount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = itemHandler.getStackInSlot(slot);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        int toRemove = Math.min(amount, stack.getCount());
        ItemStack result = stack.copyWithCount(toRemove);
        stack.shrink(toRemove);
        if (stack.isEmpty()) {
            itemHandler.setStackInSlot(slot, ItemStack.EMPTY);
        }
        setChanged();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (!isValidSlot(slot)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = itemHandler.getStackInSlot(slot);
        itemHandler.setStackInSlot(slot, ItemStack.EMPTY);
        return stack;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (!isValidSlot(slot)) {
            return;
        }
        itemHandler.setStackInSlot(slot, stack);
        if (stack.getCount() > stack.getMaxStackSize()) {
            stack.setCount(stack.getMaxStackSize());
        }
    }

    private boolean isValidSlot(int slot) {
        return slot >= 0 && slot < itemHandler.getSlots();
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.level == null || this.level.getBlockEntity(this.worldPosition) != this) {
            return false;
        }
        return player.distanceToSqr((double)this.worldPosition.getX() + 0.5, (double)this.worldPosition.getY() + 0.5, (double)this.worldPosition.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            itemHandler.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        int[] slots = new int[SLOT_COUNT];
        for (int i = 0; i < SLOT_COUNT; i++) {
            slots[i] = i;
        }
        return slots;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return canPlaceItem(index, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return true;
    }

    @Override
    public boolean canPlaceItem(int index, ItemStack stack) {
        if (index >= ICTNT_SLOT_START && index < ICTNT_SLOT_START + ICTNT_SLOT_COUNT) {
            return isIC_TNT(stack);
        } else if (index == NUCLEAR_SLOT) {
            return stack.getItem() instanceof mio_icif_nuclear_material;
        }
        return false;
    }

    private boolean isIC_TNT(ItemStack stack) {
        return stack.is(mio_icif_blocks.IC_TNT.get().asItem());
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.items("Items", itemHandler);
        countdownTicks = s.io("CountdownTicks", countdownTicks, StateIO.SYNC);
        isArmed = s.io("IsArmed", isArmed, StateIO.SYNC);
        if (s.loading()) {
            CompoundTag tag = s.tag();
            if (tag.contains("Items", Tag.TAG_LIST)) {
                // 旧存档兼容：用ContainerHelper 格式读取
                net.minecraft.core.NonNullList<ItemStack> oldItems = net.minecraft.core.NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
                ContainerHelper.loadAllItems(tag, oldItems, s.registries());
                for (int i = 0; i < oldItems.size(); i++) {
                    itemHandler.setStackInSlot(i, oldItems.get(i));
                }
            }
        }
    }

    public int getICTNTCount() {
        int count = 0;
        for (int i = ICTNT_SLOT_START; i < ICTNT_SLOT_START + ICTNT_SLOT_COUNT; i++) {
            count += itemHandler.getStackInSlot(i).getCount();
        }
        return count;
    }

    public float getTotalRadioactivity() {
        float total = 0.0F;
        ItemStack nuclearStack = itemHandler.getStackInSlot(NUCLEAR_SLOT);
        if (!nuclearStack.isEmpty() && nuclearStack.getItem() instanceof mio_icif_nuclear_material nuclear) {
            total += nuclear.getRadioactivity() * nuclearStack.getCount();
        }
        return total;
    }

    public float calculateExplosionPower(){
        return com.miophas.singularity_iteration.core.runtime.reactor.NuclearBlastProfile.calculate(
            calculateBaseExplosionPower(),com.miophas.singularity_iteration.common.Singularity_Iteration_Config.NUKE_EXPLOSION_MULTIPLIER.get()).power();
    }
    /** Unscaled legacy charge yield for integrations and zero-multiplier fallback. */
    public float calculateBaseExplosionPower() {
        int tntCount = getICTNTCount();
        float radioactivity = getTotalRadioactivity();

        if (tntCount == 0 && radioactivity == 0) {
            return 0.0F;
        }

        float basePower = tntCount * 16.0F;
        float radiationBonus = radioactivity * 100.0F;

        float totalPower = basePower + radiationBonus;
        float maxPower = 1000000.0F;

        return Math.min(totalPower, maxPower);
    }

    /** 是否处于本装置可达的最大当量：全部 IC-TNT 槽与核材料槽都塞满。 */
    public boolean isMaxYield() {
        for (int i = ICTNT_SLOT_START; i < ICTNT_SLOT_START + ICTNT_SLOT_COUNT; i++) {
            ItemStack stack = itemHandler.getStackInSlot(i);
            if (stack.isEmpty() || stack.getCount() < stack.getMaxStackSize()) {
                return false;
            }
        }
        ItemStack nuclear = itemHandler.getStackInSlot(NUCLEAR_SLOT);
        return !nuclear.isEmpty() && nuclear.getCount() >= nuclear.getMaxStackSize();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_reactor_nuke blockEntity) {
        if (level.isClientSide) {
            return;
        }

        if (blockEntity.isEmpty()) {
            return;
        }

        boolean redstoneSignal = level.hasNeighborSignal(pos);
        
        if (redstoneSignal && !blockEntity.isArmed) {
            blockEntity.isArmed = true;
            blockEntity.countdownTicks = COUNTDOWN_TICKS;
            blockEntity.setChanged();
            
            // 播放激活音效
            level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(),
                net.minecraft.sounds.SoundSource.BLOCKS,
                2.0F, 0.5F);
            
            // 转换为实体模式（TNT实体）
            spawnNukeEntity(level, pos, blockEntity);
            return;
        }
        
        // 倒计时模式：实体模式由实体自己处理
        if (blockEntity.isArmed) {
            blockEntity.countdownTicks--;
            
            // 每秒播放一次滴答声，最后几秒加快
            int remainingSeconds = blockEntity.countdownTicks / 20;
            if (blockEntity.countdownTicks % 20 == 0) {
                float pitch = remainingSeconds <= 5 ? 2.0F : 1.0F;
                level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT.value(),
                    net.minecraft.sounds.SoundSource.BLOCKS,
                    1.5F, pitch);
            }
            
            // 最后5秒播放警告音效
            if (blockEntity.countdownTicks <= 100 && blockEntity.countdownTicks % 10 == 0) {
                level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.value(),
                    net.minecraft.sounds.SoundSource.BLOCKS,
                    2.0F, 1.5F);
            }
            
            // 服务端发送警告粒子（核弹方块使用sendParticles）
            spawnWarningParticlesServer(level, pos, blockEntity.countdownTicks);
            
            if (blockEntity.countdownTicks <= 0) {
                triggerExplosion(level, pos, state, blockEntity);
            } else {
                blockEntity.setChanged();
            }
        }
    }
    
    /**
     * 将核弹转换为TNT实体
     */
    private static void spawnNukeEntity(Level level, BlockPos pos, mio_icif_reactor_nuke blockEntity) {
        if (level.isClientSide) return;
        
        // 保存所有物品的副本
        java.util.List<net.minecraft.world.item.ItemStack> items = new java.util.ArrayList<>();
        for (int i = 0; i < blockEntity.itemHandler.getSlots(); i++) {
            items.add(blockEntity.itemHandler.getStackInSlot(i).copy());
        }
        
        // 移除方块实体不触发掉落
        level.removeBlockEntity(pos);
        level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        
        // 创建核弹实体
        com.miophas.singularity_iteration.common.entity.mio_icif_Entity_Nuke_Primed nukeEntity = 
            new com.miophas.singularity_iteration.common.entity.mio_icif_Entity_Nuke_Primed(
                level,
                pos.getX() + 0.5,
                pos.getY(),
                pos.getZ() + 0.5,
                null, // owner
                items
            );
        
        level.addFreshEntity(nukeEntity);
    }
    
    /**
     * 服务端发送警告粒子（核弹方块使用sendParticles）
     */
    private static void spawnWarningParticlesServer(Level level, BlockPos pos, int countdownTicks) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)) return;
        
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5;
        
        // 倒计时闪烁频率
        int flashInterval;
        if (countdownTicks > 400) {
            flashInterval = 20;
        } else if (countdownTicks > 200) {
            flashInterval = 10;
        } else if (countdownTicks > 100) {
            flashInterval = 5;
        } else {
            flashInterval = 2;
        }
        
        // ICTNT风格闪烁效果
        if (countdownTicks % flashInterval == 0) {
            int particleCount = countdownTicks <= 100 ? 32 : 16;
            serverLevel.sendParticles(
                net.minecraft.core.particles.ParticleTypes.END_ROD,
                x, y, z,
                particleCount,
                0.75, 0.75, 0.75,
                0.02
            );
            
            // 添加强烈闪光效果
            if (countdownTicks % (flashInterval * 2) == 0) {
                serverLevel.sendParticles(
                    net.minecraft.core.particles.ParticleTypes.FLASH,
                    x, y, z,
                    8,
                    0.6, 0.6, 0.6,
                    0.0
                );
            }
        }
        
        // 持续产生烟雾粒子
        if (countdownTicks % 5 == 0) {
            serverLevel.sendParticles(
                net.minecraft.core.particles.ParticleTypes.SMOKE,
                x, y + 0.3, z,
                1,
                0.4, 0.1, 0.4,
                0.05
            );
        }
        
        // 附近区域产生红色粒子
        if (countdownTicks % 2 == 0) {
            // 红石粒子 - 表示核反应活跃
            int redstoneCount = countdownTicks <= 100 ? 6 : 3;
            serverLevel.sendParticles(
                new net.minecraft.core.particles.DustParticleOptions(
                    new org.joml.Vector3f(1.0F, 0.0F, 0.0F),
                    1.5F
                ),
                x, y, z,
                redstoneCount,
                0.6, 0.6, 0.6,
                0.05
            );
            
            // 大烟雾粒子
            int ashCount = countdownTicks <= 100 ? 4 : 2;
            serverLevel.sendParticles(
                net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE,
                x, y + 0.5, z,
                ashCount,
                0.4, 0.5, 0.4,
                0.02
            );
            
            // 灵魂火焰粒子 - 表示辐射扩散
            if (countdownTicks <= 200) {
                serverLevel.sendParticles(
                    net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME,
                    x, y, z,
                    2,
                    0.5, 0.5, 0.5,
                    0.01
                );
            }
        }
        
        // 最后5秒添加更多警告粒子
        if (countdownTicks <= 100 && countdownTicks % 5 == 0) {
            serverLevel.sendParticles(
                net.minecraft.core.particles.ParticleTypes.LAVA,
                x, y, z,
                12,
                0.9, 0.9, 0.9,
                0.05
            );
        }
    }

    /** Compatibility entry point for placed reactors and existing integrations. */
    public static void triggerExplosion(Level level, BlockPos pos, BlockState state, mio_icif_reactor_nuke blockEntity) {
        tryTriggerExplosion(level, pos, state, blockEntity);
    }

    /** Returns false only when the armed source must be retained and retried. */
    public static boolean tryTriggerExplosion(Level level, BlockPos pos, BlockState state, mio_icif_reactor_nuke blockEntity) {
        if (!(level instanceof ServerLevel serverLevel)) return false;
        float basePower=blockEntity.calculateBaseExplosionPower();
        if(basePower<=0)return true;
        var profile=com.miophas.singularity_iteration.core.runtime.reactor.NuclearBlastProfile.calculate(
            basePower,com.miophas.singularity_iteration.common.Singularity_Iteration_Config.NUKE_EXPLOSION_MULTIPLIER.get());
        float explosionPower=profile.power();
        boolean attached = level.getBlockEntity(pos) == blockEntity;
        boolean maxYield = blockEntity.isMaxYield();
        if (!com.miophas.singularity_iteration.common.Singularity_Iteration_Config.ENABLE_NUCLEAR_EXPLOSION.get()||profile.disabled()) {
            blockEntity.clearContent();
            level.explode(null, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 1.5F, Level.ExplosionInteraction.NONE);
            if (attached && level.getBlockEntity(pos) == blockEntity) {
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            com.miophas.singularity_iteration.core.api.advancement.MioAchievements.at(serverLevel, pos, "trinity", "nuke_detonated");
            if (maxYield) com.miophas.singularity_iteration.core.api.advancement.MioAchievements.at(serverLevel, pos, "big_ivan", "max_yield_nuke");
            return true;
        }
        int explosionRadius=profile.radius();
        Vec3 center = Vec3.atCenterOf(pos);
        if (!com.miophas.singularity_iteration.common.reactor.ExplosionWorkScheduler.hasCapacity(serverLevel)) {
            blockEntity.countdownTicks = 20;
            blockEntity.setChanged();
            return false;
        }
        ItemStack[] contents = null;
        NukeExplosionTask task = null;
        java.util.UUID radiationId = null;
        boolean admitted = false;
        try {
            contents = new ItemStack[blockEntity.itemHandler.getSlots()];
            for (int i = 0; i < contents.length; i++) contents[i] = blockEntity.itemHandler.getStackInSlot(i).copy();
            List<Entity> entities = level.getEntities(null, new AABB(center.x - explosionRadius, center.y - explosionRadius,
                center.z - explosionRadius, center.x + explosionRadius, center.y + explosionRadius, center.z + explosionRadius));
            task = new NukeExplosionTask(serverLevel, center, explosionPower, explosionRadius, entities);
            if (!NukeExplosionScheduler.tryStartExplosion(serverLevel, pos, task)) {
                blockEntity.countdownTicks = 20; blockEntity.setChanged(); return false;
            }
            admitted = true;
            radiationId = NukeRadiationZoneManager.createRadiationZone(serverLevel, pos, explosionRadius, explosionPower);
            NuclearFalloutManager.register(serverLevel,radiationId,center,explosionRadius,explosionRadius);
            task.bindFallout(radiationId);
            blockEntity.clearContent();
            // A primed entity uses an unattached temporary inventory. Its original block is already gone.
            if (attached && !level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3))
                throw new IllegalStateException("Nuclear reactor block removal was rejected");
        } catch (RuntimeException failure) {
            if (admitted && task != null) NukeExplosionScheduler.cancelExplosion(serverLevel, task);
            if (radiationId != null) NukeRadiationZoneManager.removeRadiationZone(radiationId);
            if (contents != null && (!attached || level.getBlockEntity(pos) == blockEntity))
                for (int i = 0; i < contents.length; i++) blockEntity.itemHandler.setStackInSlot(i, contents[i]);
            blockEntity.countdownTicks = 20; blockEntity.setChanged();
            com.miophas.singularity_iteration.common.Singularity_Iteration.LOGGER.error(
                "Nuclear blast admission failed at {}; source retained for retry", pos, failure);
            return false;
        }
        // Publish only after admission and inventory/block commit. A cosmetic failure must not cancel a real blast.
        try {
            com.miophas.singularity_iteration.common.network.mio_icif_Network.sendNuclearExplosionAnimation(
                serverLevel, center.x, center.y, center.z, explosionRadius);
            com.miophas.singularity_iteration.core.api.advancement.MioAchievements.at(serverLevel, pos, "trinity", "nuke_detonated");
            if (maxYield) com.miophas.singularity_iteration.core.api.advancement.MioAchievements.at(serverLevel, pos, "big_ivan", "max_yield_nuke");
        } catch (RuntimeException failure) {
            com.miophas.singularity_iteration.common.Singularity_Iteration.LOGGER.error("Nuclear blast presentation failed at {}", pos, failure);
        }
        return true;
    }

    // ==================== MenuProvider 接口实现 ====================

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.nuke");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new NukeMenu(containerId, playerInventory, this);
    }

    public void drops() {
        dropOverflow();
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            ItemStack itemStack = itemHandler.getStackInSlot(i);
            if (!itemStack.isEmpty()) {
                net.minecraft.world.Containers.dropItemStack(this.level, this.worldPosition.getX(), this.worldPosition.getY(), this.worldPosition.getZ(), itemStack);
            }
        }
    }
}
