package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import com.miophas.singularity_iteration.common.advancement.SiAdvancements;
import com.miophas.singularity_iteration.common.tuning.SiTuningValues;
import com.miophas.singularity_iteration.core.runtime.sync.ClientSyncThrottle;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * 传送机方块实体
 * 使用红石信号在两台传送机之间传送实体
 * 没有GUI，使用权杖右键两台传送机设置配对
 * 只有收到红石信号且配对完成后才会传送
 */
@SuppressWarnings("null")
public class mio_icif_teleporter_elc extends AbstractProcessingMachineBlockEntity {

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .battery()
        .build();

    // 槽位总数：仅电池槽
    public static final int SLOT_COUNT = 1;
    // 电池槽索引
    public static final int BATTERY_SLOT = 0;

    // 默认配置
    public static final long DEFAULT_CAPACITY = 100000000L; // 100,000,000 EU (1亿)
    public static final long DEFAULT_MAX_RECEIVE = 8192L;   // 最大输入电压8192 EU/t (EV等级)
    public static final long DEFAULT_MAX_EXTRACT = 0L;
    public static final int DEFAULT_COOLDOWN = 20; // 传送冷却时间 20 ticks (1秒)
    public static final long DEFAULT_ENERGY_PER_TICK = 0L; // 传送机不自动消耗能量

    // 目标传送机位置
    @Nullable
    private BlockPos targetPos;

    // 传送冷却时间
    private int cooldown = 0;

    // 目标检查计时器
    @SuppressWarnings("unused")

    // 机器是否被红石信号激活且配对完成
    private boolean isActive = false;

    /**
     * 构造 BlockEntityType.Builder 注册用参数构造函数
     */
    public mio_icif_teleporter_elc(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.TELEPORTER_ELC_ENTITY_TYPE.get());
    }

    public mio_icif_teleporter_elc(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type,
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            SiTuningValues.TELEPORTER_COOLDOWN.get(),       // datapack: si_tuning/teleporter.json
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.HV);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.teleporter_elc");
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return slot == BATTERY_SLOT && isBattery(stack);
    }

    @Override
    protected int[] getSlotsForDirection(Direction side) {
        return new int[]{BATTERY_SLOT};
    }

    @Override
    protected boolean canExtractItem(int slot, @Nullable Direction side) {
        return slot == BATTERY_SLOT && emptyBattery(slot);
    }

    @Override
    protected boolean canInsertItem(int slot, ItemStack stack, @Nullable Direction side) {
        return slot == BATTERY_SLOT && isBattery(stack);
    }

    @Override
    public boolean canWork() {
        return false; // 传送机不使用进度工作模式
    }

    @Override
    protected void doWork() {
        // 传送机不使用进度工作模式
    }

    @Override
    protected boolean shouldResetProgress() {
        return false;
    }

    /**
     * 每tick执行工作核心逻辑
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_teleporter_elc blockEntity) {
        if (level.isClientSide()) {
            // 客户端：显示粒子效果
            blockEntity.tickClient();
            return;
        }

        // 调用父类tick方法处理升级和充放电等逻辑
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);

        // 减少传送冷却时间
        if (blockEntity.cooldown > 0) {
            blockEntity.cooldown--;
        }

        // 检测红石信号
        boolean hasRedstoneSignal = !blockEntity.isRemotelyDisabled() && level.hasNeighborSignal(pos);

        if (hasRedstoneSignal && blockEntity.targetPos != null) {
            blockEntity.setActive(true);

            // 冷却结束后尝试传送
            if (blockEntity.cooldown <= 0) {
                // look for a passenger first: verifying the target may load its chunk, which must
                // not happen every tick of an idle, powered pad
                Entity entityToTeleport = blockEntity.findEntityToTeleport();
                if (entityToTeleport != null && blockEntity.verifyTarget()) {
                    double distance = Math.sqrt(pos.distSqr(blockEntity.targetPos));
                    blockEntity.teleport(entityToTeleport, distance);
                }
            }
        } else {
            blockEntity.setActive(false);
        }
    }

    /**
     * 客户端tick - 显示粒子效果
     */
    private void tickClient() {
        // 0.1.10.18: the client counts its copy of the cooldown down itself, so one packet when the
        // cooldown starts is enough for the colour to change back when it ends.
        if (cooldown > 0) cooldown--;
        if (!isActive) return;

        Level level = this.level;
        if (level == null) return;

        // 根据状态显示不同粒子效果
        if (cooldown > 0) {
            spawnParticles(level, worldPosition, 0.0f, 1.0f, 0.0f); // 绿色 - 传送冷却中
        } else {
            spawnParticles(level, worldPosition, 0.0f, 0.0f, 1.0f); // 蓝色 - 可以传送就绪
        }
    }

    /**
     * 生成粒子效果
     */
    /** 0.1.10.18: the particle colours (cooling down: green, ready: blue), built once. */
    private static final DustParticleOptions COOLING_DUST =
        new DustParticleOptions(new org.joml.Vector3f(0.0F, 1.0F, 0.0F), 1.0F);
    private static final DustParticleOptions READY_DUST =
        new DustParticleOptions(new org.joml.Vector3f(0.0F, 0.0F, 1.0F), 1.0F);

    private void spawnParticles(Level level, BlockPos pos, float r, float g, float b) {
        if (level.random.nextInt(5) != 0) return;

        double x = pos.getX() + 0.5 + (level.random.nextDouble() - 0.5) * 1.5;
        double y = pos.getY() + 1.0 + level.random.nextDouble();
        double z = pos.getZ() + 0.5 + (level.random.nextDouble() - 0.5) * 1.5;

        // 0.1.10.18: the colour is part of the dust options. This used to be the red redstone dust with
        // the colour passed as the velocity, so the particles were red and drifted up or sideways.
        level.addParticle(g > b ? COOLING_DUST : READY_DUST, x, y, z, 0.0, 0.0, 0.0);
    }

    /**
     * 验证目标传送机是否仍然有效
     */
    private boolean verifyTarget() {
        if (targetPos == null || level == null) return false;

        if (!level.isLoaded(targetPos)) {
            // 如果目标区块未加载，尝试强制加载
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.getChunkSource().getChunk(targetPos.getX() >> 4, targetPos.getZ() >> 4, true);
            }
        }

        if (level.getBlockEntity(targetPos) instanceof mio_icif_teleporter_elc) {
            return true;
        }

        // 目标传送机失效，清除配对
        targetPos = null;
        setActive(false);
        return false;
    }

    /**
     * 寻找需要传送的实体
     * 寻找距离传送机最近的实体
     */
    private @Nullable Entity findEntityToTeleport() {
        if (level == null) return null;

        // 搜索区域：传送机上方中心区域
        AABB searchBox = new AABB(
            worldPosition.getX() + 0.2, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.2,
            worldPosition.getX() + 0.8, worldPosition.getY() + 2.5, worldPosition.getZ() + 0.8
        );

        List<Entity> entities = level.getEntities((Entity) null, searchBox, EntitySelector.NO_SPECTATORS);

        Entity closestEntity = null;
        double minDistanceSq = Double.MAX_VALUE;

        for (Entity entity : entities) {
            // 排除骑乘其他实体的实体，传送骑乘实体连同载具一起传送
            if (entity.isPassenger()) continue;

            // 检查实体是否在传送机上方范围内
            double entityY = entity.getY();
            if (entityY < worldPosition.getY() + 0.5 || entityY > worldPosition.getY() + 2.5) {
                continue; // 实体不在传送机上方有效范围内
            }

            double distSq = entity.distanceToSqr(
                worldPosition.getX() + 0.5,
                worldPosition.getY() + 1.0,
                worldPosition.getZ() + 0.5
            );

            if (distSq < minDistanceSq) {
                minDistanceSq = distSq;
                closestEntity = entity;
            }
        }

        return closestEntity;
    }

    /**
     * 执行传送
     */
    /** 0.1.11.79: a teleport of at least this many blocks grants "A Thousand Miles Away". */
    public static final double FAR_TELEPORT = 1000;

    private void teleport(Entity entity, double distance) {
        if (targetPos == null || level == null || !(level instanceof ServerLevel serverLevel)) {
            sendMessageToEntity(entity, "block.mio_icif.teleporter_elc.error.invalid_target");
            return;
        }

        // 计算传送重量
        int weight = calculateWeight(entity);
        if (weight == 0) {
            sendMessageToEntity(entity, "block.mio_icif.teleporter_elc.error.invalid_entity");
            return;
        }

        // 计算传送需要的能量
        int energyCost = calculateEnergyCost(weight, distance);

        // 检查能量是否足够
        if (energyStorage.getAmount() < energyCost) {
            sendMessageToEntity(entity, "block.mio_icif.teleporter_elc.error.insufficient_energy",
                Quantity.exact(energyCost), Quantity.exact(energyStorage.getAmount()));
            return; // 能量不足
        }

        // 消耗能量
        apiUseEnergy(energyCost, false);

        // 计算目标位置
        double targetX = targetPos.getX() + 0.5;
        double targetY = targetPos.getY() + 1.5;
        double targetZ = targetPos.getZ() + 0.5;

        if (entity instanceof ServerPlayer player) {
            player.teleportTo(targetX, targetY, targetZ);
            if (distance >= FAR_TELEPORT) SiAdvancements.grant(player, "far_teleport", "far");   // 0.1.11.79
            // 发送传送成功消息
            player.displayClientMessage(
                Component.translatable("block.mio_icif.teleporter_elc.success",
                    Quantity.exact((int)distance), Quantity.exact(energyCost)),
                true);
        } else {
            // 非玩家实体直接设置位置，不会标记为重生传送
            entity.moveTo(targetX, targetY, targetZ);
            entity.setPos(targetX, targetY, targetZ);
        }

        // 通知目标传送机进入冷却
        if (level.getBlockEntity(targetPos) instanceof mio_icif_teleporter_elc targetTeleporter) {
            targetTeleporter.onTeleportFrom(this);
        }

        // 播放传送粒子效果
        spawnTeleportEffects(serverLevel, worldPosition);
        spawnTeleportEffects(serverLevel, targetPos);

        setChanged();
    }

    /** Weight of a player who carries nothing: the energy that the pad should hold while nobody stands on it. */
    private static final int PLAYER_WEIGHT = 1000;

    /** The cost of a player with an empty inventory over a short and a long way. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.redstone("teleports");
        int near = 100, far = 1000;
        out.words("spec.mio_icif.teleport", Component.translatable("spec.mio_icif.teleport.value",
            Quantity.exact(near), Quantity.exact(calculateEnergyCost(PLAYER_WEIGHT, near)),
            Quantity.exact(far), Quantity.exact(calculateEnergyCost(PLAYER_WEIGHT, far))), true);
        out.detail("spec.mio_icif.cooldown", SiTuningValues.TELEPORTER_COOLDOWN.get(), SpecSheet.Unit.TICKS);
    }

    /** No upgrade slots, thus no share of overclockers to set. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.overclock");
    }

    /** The conditions of tick() and {@link #teleport}. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        // it needs a redstone signal, where other machines stop at one, and it pays per teleport
        out.removeIf(p -> p.cause() != MachineProblem.Cause.REMOTE_OFF);
        if (level == null) return;
        if (!level.hasNeighborSignal(worldPosition)) out.add(MachineProblem.of(MachineProblem.Cause.REDSTONE_WAIT));
        if (targetPos == null) {
            out.add(MachineProblem.of(MachineProblem.Cause.SETTING).about(Component.translatable("block.mio_icif.teleporter_elc.unlinked")));
            return;
        }
        // a target in a chunk that is not loaded is no problem: the teleport loads it
        if (level.isLoaded(targetPos) && !(level.getBlockEntity(targetPos) instanceof mio_icif_teleporter_elc)) {
            out.add(MachineProblem.of(MachineProblem.Cause.NO_TARGET).about(Explain.about("teleporter_gone")));
            return;
        }
        Entity passenger = findEntityToTeleport();
        long stored = energyStorage.getAmount();
        long cost = calculateEnergyCost(passenger == null ? PLAYER_WEIGHT : calculateWeight(passenger), Math.sqrt(worldPosition.distSqr(targetPos)));
        if (stored < cost) out.add(MachineProblem.of(MachineProblem.Cause.NO_POWER).amount(stored, cost, MachineProblem.Unit.EU));
    }

    /**
     * 向实体发送消息（仅玩家）
     */
    private void sendMessageToEntity(Entity entity, String translationKey, Object... args) {
        if (entity instanceof ServerPlayer player) {
            player.displayClientMessage(
                Component.translatable(translationKey, args),
                true);
        }
    }

    /**
     * 当有其他传送机传送到此机器时调用
     */
    private void onTeleportFrom(mio_icif_teleporter_elc from) {
        this.cooldown = SiTuningValues.TELEPORTER_COOLDOWN.get();
        setChanged();
        syncParticleState();
    }

    /**
     * 播放传送粒子效果
     */
    private void spawnTeleportEffects(ServerLevel level, BlockPos pos) {
        // 播放传送声音
        level.playSound(null, pos, SoundEvents.ENDERMAN_TELEPORT,
            SoundSource.BLOCKS, 1.0f, 1.0f);

        // 播放传送粒子
        for (int i = 0; i < 20; i++) {
            double x = pos.getX() + 0.5 + (level.random.nextDouble() - 0.5) * 2.0;
            double y = pos.getY() + 1.0 + level.random.nextDouble();
            double z = pos.getZ() + 0.5 + (level.random.nextDouble() - 0.5) * 2.0;

            level.sendParticles(DustParticleOptions.REDSTONE,
                x, y, z, 1, 0.0, 0.0, 1.0, 0.0);
        }
    }

    /**
     * 计算传送实体的重量
     */
    private int calculateWeight(Entity entity) {
        int weight = 0;

        if (entity instanceof ItemEntity itemEntity) {
            // 掉落物
            ItemStack stack = itemEntity.getItem();
            weight += 100 * stack.getCount() / stack.getMaxStackSize();
        } else if (entity instanceof Animal || entity instanceof Minecart || entity instanceof Boat) {
            // 生物和载具
            weight += 100;
        } else if (entity instanceof Player player) {
            // 玩家基础重量
            weight += 1000;

            // 背包物品重量。0.1.11.446：容器已包含盔甲与副手，它们此前又各加了一遍
            Container inventory = player.getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (!stack.isEmpty()) {
                    // 每个物品组重量 = 100 * 物品组 / 最大堆叠数
                    weight += 100 * stack.getCount() / stack.getMaxStackSize();
                }
            }

            // 玩家重量最大5100
            weight = Math.min(weight, 5100);
        } else if (entity instanceof WitherBoss) {
            weight += 5000;
        } else if (entity instanceof EnderDragon) {
            weight += 10000;
        } else if (entity instanceof Monster) {
            // 怪物
            weight += 500;
        } else if (entity instanceof LivingEntity) {
            // 其他生物
            weight += 500;
        }

        // 计算所有乘客额外重量
        for (Entity passenger : entity.getPassengers()) {
            weight += calculateWeight(passenger);
        }

        return weight;
    }

    /**
     * 计算传送能量消耗
     * 计算公式 y = x * (l + 10)^0.7 * 3（0.1.11.455 前为 5）
     * x = 重量, l = 距离
     */
    private int calculateEnergyCost(int weight, double distance) {
        return (int) (weight * Math.pow(distance + 10.0, 0.7) * 3.0);
    }

    /**
     * 设置激活状态
     */
    private void setActive(boolean active) {
        if (this.isActive != active) {
            this.isActive = active;
            setChanged();
            syncParticleState();
        }
    }

    /**
     * 0.1.10.18: sends the particle state (active, cooldown) to the players that track the chunk. Up to
     * 0.1.10.17 neither value reached the client (only the save had them), so the pads showed no
     * particles. At most one packet per 5 ticks; the last state always arrives.
     */
    private void syncParticleState() {
        if (level != null && !level.isClientSide()) ClientSyncThrottle.request(this);
    }

    /** 0.1.10.18: the update tag also carries the particle state (for a chunk load). */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.merge(particleTag());
        return tag;
    }

    /** 0.1.10.18: the teleporter sends a packet with its particle state (two values) when it changes. */
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this, (be, registries) -> particleTag());
    }

    /** The particle state: active (redstone and a linked target) and the cooldown in ticks. */
    CompoundTag particleTag() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("isActive", isActive);
        tag.putInt("cooldown", cooldown);
        return tag;
    }

    /**
     * 0.1.10.18: a packet changes the particle state only. The vanilla default would run the whole
     * loadAdditional on the update tag and reset client fields that the tag does not carry.
     */
    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        CompoundTag tag = packet.getTag();
        if (tag.contains("isActive")) isActive = tag.getBoolean("isActive");
        if (tag.contains("cooldown")) cooldown = tag.getInt("cooldown");
    }

    /**
     * 获取目标位置
     */
    @Nullable
    public BlockPos getTargetPos() {
        return targetPos;
    }

    /**
     * 设置目标位置
     */
    public void setTargetPos(@Nullable BlockPos pos) {
        this.targetPos = pos;
        setChanged();
    }

    /**
     * 是否有目标
     */
    public boolean hasTarget() {
        return targetPos != null;
    }

    /**
     * 获取激活状态
     */
    public boolean isActive() {
        return isActive;
    }

    /**
     * 获取传送冷却时间
     */
    public int getCooldown() {
        return cooldown;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        targetPos = s.pos("target", targetPos);
        cooldown = s.io("cooldown", cooldown, StateIO.PLACE);
        isActive = s.io("isActive", isActive, StateIO.PLACE);
    }

}