package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.energy.grid.LoadPriority;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import net.minecraft.network.chat.Component;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.common.event.mio_icif_DamageTypes;
import com.miophas.singularity_iteration.common.util.RadiationProtectionUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import com.miophas.singularity_iteration.common.area.WorkArea;
import com.miophas.singularity_iteration.common.area.WorkAreaProvider;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.core.api.advancement.MioAchievements;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import com.miophas.singularity_iteration.common.network.CoilStrikePacket;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 特斯拉线圈方块实体类
 * 激活红石信号后启动，使用电力对区域内实体造成伤害并破坏盔甲
 * 当储备库能量达到5000EU以上时正常工作
 * 每20 ticks（1秒）对范围内实体造成一次攻击，该线圈第一击造成24点伤害
 * 对范围内目标第二次攻击只造成10点~11点伤害
 * 最大输入电压为128EU/t (MV等级)
 */
@SuppressWarnings("null")
public class mio_icif_tesla extends AbstractProcessingMachineBlockEntity implements WorkAreaProvider {
    private boolean scexAttackInProgress;

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .battery()
        .build();

    // 槽位总数：只有电池槽
    public static final int SLOT_COUNT = 1;
    // 电池槽索引
    public static final int BATTERY_SLOT = 0;

    // 默认配置
    public static final long DEFAULT_CAPACITY = 10000L;  // 最大能量10000EU
    public static final long DEFAULT_MAX_RECEIVE = 128L; // 最大输入128EU/t (MV等级)
    public static final long DEFAULT_MAX_EXTRACT = 0L;
    // 每次攻击消耗的能量
    public static final long ENERGY_PER_ATTACK = 300L;   // 0.1.11.455 前为 500
    // 最小工作能量
    public static final long MIN_WORKING_ENERGY = 1500L;   // 0.1.11.455 前为 5000
    // 攻击范围半径
    public static final double ATTACK_RANGE = 9.0;
    // 首次攻击伤害
    public static final float FIRST_ATTACK_DAMAGE = 24.0F;
    // 后续攻击伤害最小值
    
    public static final float FOLLOW_UP_DAMAGE_MIN = 10.0F;
    // 后续攻击伤害最大值
    
    public static final float FOLLOW_UP_DAMAGE_MAX = 11.0F;
    // 盔甲损坏值最小值
    
    public static final int ARMOR_DAMAGE_MIN = 4;
    // 盔甲损坏值最大值
    
    public static final int ARMOR_DAMAGE_MAX = 6;
    // 工作间隔时间tick数，每秒攻击一次
    
    public static final int WORK_INTERVAL = 20;

    // 记录上次被攻击的实体UUID集合
    private final Set<UUID> lastAttackedEntities = new HashSet<>();
    // 工作计时器
    
    private int workTimer = 0;

    public mio_icif_tesla(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.TESLA_ENTITY_TYPE.get(),
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            100, // maxProgress (特斯拉线圈不使用工作进度系统
            LAYOUT,
            ENERGY_PER_ATTACK,
            CableTier.MV); // MV等级，最大输入128EU/t
    }

    /**
     * 检查槽位是否存放适合特定槽位
     */
    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        // 只有电池槽位可以放电力物品
        return slot == BATTERY_SLOT && isBattery(stack);
    }

    /**
     * 获取特定方向可访问的槽位
     */
    @Override
    protected int[] getSlotsForDirection(Direction side) {
        // 任何方向都只能访问电池槽
        return new int[]{BATTERY_SLOT};
    }

    /**
     * 检查机器是否可以工作
     */
    @Override
    protected boolean canWork() {
        return getEnergyStorage().getAmount() >= MIN_WORKING_ENERGY;
    }

    /**
     * 执行机器工作
     */
    @Override
    protected void doWork() {
        // 特斯拉线圈不消耗进度工作模式，在tick中执行
    }

    /**
     * 每tick执行工作核心逻辑
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_tesla blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        // 调用父类tick方法处理升级和充放电等逻辑
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);

        // 检测红石信号和激活状态
        boolean hasRedstoneSignal = !blockEntity.isRemotelyDisabled() && level.hasNeighborSignal(pos);
        boolean isActive = state.getValue(StandardMachineBlock.ACTIVE);

        // 同步激活状态
        boolean shouldBeActive = hasRedstoneSignal && blockEntity.getEnergyStorage().getAmount() >= MIN_WORKING_ENERGY;
        if (shouldBeActive != isActive) {
            level.setBlock(pos, state.setValue(StandardMachineBlock.ACTIVE, shouldBeActive), 3);
            // 0.1.11.461：线圈一启动就告诉附近的玩家蓄力走到哪了，第一次放电前也看得到蓄力
            if (shouldBeActive) blockEntity.show(level, pos, new CoilStrikePacket(pos, blockEntity.workTimer, 0, 0, new int[0]));
        }

        // 如果没有红石信号或能量不足，停止工作
        if (!hasRedstoneSignal || blockEntity.getEnergyStorage().getAmount() < MIN_WORKING_ENERGY) {
            blockEntity.lastAttackedEntities.clear();
            return;
        }

        // 工作计时器递增
        blockEntity.workTimer++;
        if (blockEntity.workTimer < WORK_INTERVAL) {
            return;
        }
        blockEntity.workTimer = 0;

        // 0.1.11.79: a powered coil firing: "Tesla Trooper" for players nearby
        MioAchievements.at(level, pos, "tesla", "fired");
        // 执行攻击
        blockEntity.performAttack(level, pos);
    }

    /** It pays for each strike, and only strikes above a reserve. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.redstone("starts");
        out.without("spec.mio_icif.use", "spec.mio_icif.time");
        out.main("spec.mio_icif.per_operation", ENERGY_PER_ATTACK, SpecSheet.Unit.EU);
        out.words("spec.mio_icif.damage", Component.translatable("spec.mio_icif.damage.tesla",
            Quantity.exact(FIRST_ATTACK_DAMAGE, 1), Quantity.exact(FOLLOW_UP_DAMAGE_MIN, 1), Quantity.exact(FOLLOW_UP_DAMAGE_MAX, 1)), true);
        out.words("spec.mio_icif.range", Component.translatable("spec.mio_icif.range.around", Quantity.exact(ATTACK_RANGE, 1)), true);
        out.detail("spec.mio_icif.interval", WORK_INTERVAL, SpecSheet.Unit.TICKS);
        out.detail("spec.mio_icif.min_storage", MIN_WORKING_ENERGY, SpecSheet.Unit.EU);
    }

    /** No upgrade slots, thus no share of overclockers to set. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.overclock");
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        // it needs a redstone signal, where other machines stop at one, and a store of MIN_WORKING_ENERGY
        out.removeIf(p -> p.cause() != MachineProblem.Cause.REMOTE_OFF);
        boolean signal = level != null && level.hasNeighborSignal(worldPosition);
        long stored = getEnergyStorage().getAmount();
        if (!signal) out.add(MachineProblem.of(MachineProblem.Cause.REDSTONE_WAIT));
        if (stored < MIN_WORKING_ENERGY) out.add(MachineProblem.of(MachineProblem.Cause.NO_POWER).amount(stored, MIN_WORKING_ENERGY, MachineProblem.Unit.EU));
        // the last attack hit nothing
        else if (signal && lastAttackedEntities.isEmpty()) out.add(MachineProblem.of(MachineProblem.Cause.NO_TARGET));
    }

    /** 0.1.11.461：攻击范围，客户端画蓄力时也用它。 */
    public static AABB reach(BlockPos pos) { return new AABB(pos).inflate(ATTACK_RANGE); }

    /** 全套防化服不会被电到。 */
    public static boolean spares(LivingEntity entity) { return RadiationProtectionUtil.isWearingFullHazmat(entity); }

    /** 执行电击攻击 */
    private void performAttack(Level level, BlockPos pos) {
        if (scexAttackInProgress || !scexCurrentAttackOwner(level, pos)) return;
        // 检查能量是否足够
        if (getEnergyStorage().getAmount() < ENERGY_PER_ATTACK) {
            return;
        }

        AABB attackArea = reach(pos);

        List<LivingEntity> entities = level.getEntitiesOfClass(LivingEntity.class, attackArea);
        Vec3 damagePos = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        DamageSource damageSource = new DamageSource(
            level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(mio_icif_DamageTypes.TESLA_COIL), damagePos);
        var payment = reserveEnergy(ENERGY_PER_ATTACK);
        if (payment == null) return;
        scexAttackInProgress = true;
        
        // 记录本次攻击的实体UUID
        Set<UUID> currentAttackedEntities = new HashSet<>();
        // 0.1.11.461：打中了谁、是不是第一下、有没有打死，给客户端画电弧
        int[] struck = new int[CoilStrikePacket.MOST];
        int strikes = 0, firsts = 0, kills = 0;

        try {
            for (LivingEntity entity : entities) {
                if (!scexCurrentAttackOwner(level, pos)) break;
                // 跳过死亡的实体
                if (!entity.isAlive()) {
                    continue;
                }

                UUID entityId = entity.getUUID();

                // 检查是否是首次攻击
                boolean isFirstAttack = !lastAttackedEntities.contains(entityId);

                // 计算伤害
                float damage;
                if (isFirstAttack) {
                    damage = FIRST_ATTACK_DAMAGE;
                } else {
                    damage = FOLLOW_UP_DAMAGE_MIN + level.random.nextFloat() * (FOLLOW_UP_DAMAGE_MAX - FOLLOW_UP_DAMAGE_MIN);
                }

                // 检查防化服 - 穿全套防化服的免疫伤害
                if (spares(entity)) {
                    continue; // 防化服免疫，不造成伤害
                }

                // A cancelled damage event has no paid effect and must not damage armor.
                // An exception can follow a partially applied foreign effect: settle once,
                // propagate it, and never refund/retry that unknown outcome.
                boolean accepted;
                try {
                    accepted = entity.hurt(damageSource, damage);
                } catch (RuntimeException | Error failure) {
                    payment.commit();
                    throw failure;
                }
                if (!accepted) continue;
                payment.commit();
                if (scexCurrentAttackOwner(level, pos)) damageArmor(entity, level);

                // 记录本次攻击的实体UUID
                currentAttackedEntities.add(entityId);
                if (strikes < struck.length) {
                    if (isFirstAttack) firsts |= 1 << strikes;
                    if (entity.isDeadOrDying()) kills |= 1 << strikes;
                    struck[strikes++] = entity.getId();
                }
            }
        } finally {
            try {
                if (payment.isPending()) payment.cancel();
            } finally {
                scexAttackInProgress = false;
            }
        }

        // 更新上次攻击记录
        lastAttackedEntities.clear();
        lastAttackedEntities.addAll(currentAttackedEntities);
        if (strikes > 0) show(level, pos, new CoilStrikePacket(pos, 0, firsts, kills, java.util.Arrays.copyOf(struck, strikes)));
    }

    private void show(Level level, BlockPos pos, CoilStrikePacket packet) {
        if (level instanceof ServerLevel server) PacketDistributor.sendToPlayersTrackingChunk(server, new ChunkPos(pos), packet);
    }

    private boolean scexCurrentAttackOwner(Level level, BlockPos pos) {
        if (isRemoved() || getLevel() != level || !getBlockPos().equals(pos)
                || !(level instanceof ServerLevel serverLevel)
                || !serverLevel.getServer().isSameThread()) return false;
        var chunk = serverLevel.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk != null && serverLevel.shouldTickBlocksAt(ChunkPos.asLong(pos))
            && chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK) == this;
    }

    /**
     * 对穿全套防化服的实体盔甲造成额外损失
     */
    private void damageArmor(LivingEntity entity, Level level) {
        if (!(entity instanceof Player player)) {
            return;
        }

        // 计算盔甲损坏值
        int armorDamage = ARMOR_DAMAGE_MIN + level.random.nextInt(ARMOR_DAMAGE_MAX - ARMOR_DAMAGE_MIN + 1);

        // 对四件盔甲分别造成损坏
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack armorStack = player.getItemBySlot(slot);
            if (!armorStack.isEmpty() && armorStack.getItem() instanceof ArmorItem) {
                armorStack.hurtAndBreak(armorDamage, player, slot);
            }
        }
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        workTimer = s.io("WorkTimer", workTimer, StateIO.PLACE);
        s.off(StateIO.PLACE, "LastAttacked");
        if (s.loading()) {
            CompoundTag tag = s.tag();
            // 读取上次攻击的实体UUID
            lastAttackedEntities.clear();
            if (tag.contains("LastAttacked")) {
                CompoundTag attackedTag = tag.getCompound("LastAttacked");
                int count = attackedTag.getInt("Count");
                for (int i = 0; i < count; i++) {
                    if (attackedTag.hasUUID("Entity" + i)) {
                        lastAttackedEntities.add(attackedTag.getUUID("Entity" + i));
                    }
                }
            }
        }
        if (s.saving()) {
            CompoundTag tag = s.tag();
            // 保存上次攻击的实体UUID
            CompoundTag attackedTag = new CompoundTag();
            int i = 0;
            for (UUID uuid : lastAttackedEntities) {
                attackedTag.putUUID("Entity" + i, uuid);
                i++;
            }
            attackedTag.putInt("Count", i);
            tag.put("LastAttacked", attackedTag);
        }
    }

    @Override
    public List<WorkArea> workAreas() {
        int r = (int) Math.ceil(ATTACK_RANGE);
        return List.of(WorkArea.cube(worldPosition, r, WorkArea.DEFENCE));
    }

    /** 0.1.11.475: A coil without power keeps nothing away. */
    @Override protected LoadPriority naturalPriority() { return LoadPriority.CRITICAL; }
}
