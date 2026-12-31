package com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractKineticGeneratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.runtime.energy.KineticOutput;
import net.minecraft.server.level.ServerLevel;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;

/**
 * 手动动能发电机方块实
 * 继承mio_icif_KineticU_Generator
 *
 * 特点
 * - 玩家右键点击来产生动
 * - 每次点击产生一定量的动
 * - 不需要燃料，但会消耗玩家饥饿
 * - 适合早期游戏或紧急情况使
 */
@SuppressWarnings("null")
public class mio_icif_Manual_KineticU_Generator extends AbstractKineticGeneratorBlockEntity {

    // 每次点击产生的动(KU)
    private static final int KINETIC_PER_CLICK = 600;   // 400 before 0.1.11.455

    // 每次点击消耗的饥饿
    private static final float HUNGER_COST_PER_CLICK = 0.2f;

    // 最小饥饿值要求（6= 3个鸡腿）
    private static final int MIN_HUNGER = 6;

    // 最大转
    private static final int MAX_RPM = 5000;


    /**
     * 构造函数（用于 BlockEntityType.Builder
     * 手动发电机没有动能缓存，直接输出
     */
    public mio_icif_Manual_KineticU_Generator(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.MANUAL_KINETIC_GENERATOR_ENTITY_TYPE.get(), pos, state, SlotLayout.builder().extra(1).build(), KINETIC_PER_CLICK, KINETIC_PER_CLICK, MAX_RPM);
    }

    /**
     * 完整构造函
     */
    public mio_icif_Manual_KineticU_Generator(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, SlotLayout.builder().extra(1).build(), KINETIC_PER_CLICK, KINETIC_PER_CLICK, MAX_RPM);
    }

    /**
     * tick 更新逻辑
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_Manual_KineticU_Generator blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        // All work is performed by the authoritative click path (0.1.11.274: the legacy per-tick path is gone).
    }

    /**
     * 检查玩家是否有足够的饥饿
     */
    public boolean hasEnoughHunger(Player player) {
        return player.getFoodData().getFoodLevel() >= MIN_HUNGER;
    }

    /**
     * 处理玩家点击
 * 手动发电机直接输出动能，不需要
     * @return 是否成功产生动能
     */
    public boolean onPlayerClick(Player player) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()
                || player.level() != level || !player.isAlive() || player.isSpectator()
                || !player.canInteractWithBlock(worldPosition, 0) || !level.mayInteract(player, worldPosition)
                || !hasEnoughHunger(player) || isRemoved()) return false;
        long remaining = KINETIC_PER_CLICK;
        for (var direction : Direction.values()) {
            remaining -= KineticOutput.offer(KineticOutput.at(this, direction), remaining, MAX_RPM);
            if (remaining == 0) break;
        }
        boolean emitted = remaining < KINETIC_PER_CLICK;
        if (emitted) player.getFoodData().addExhaustion(HUNGER_COST_PER_CLICK);
        return emitted;
    }

    @Override
    public int getFuelBurnTime(ItemStack fuel) {
        // 手动发电机不需要燃
        return 0;
    }

    @Override public int getKineticOutput() { return 0; }
    @Override public boolean isGenerating() { return false; }
    @Override public int getBurnTime() { return 0; }
    @Override public int getBurnDuration() { return 0; }
    @Override public int getKineticGenerationRate() { return KINETIC_PER_CLICK; }
    @Override public int getRotorRPM() { return kineticStorage != null ? kineticStorage.getRPM() : 0; }

    @Override
    public boolean isBurning() {
        // 手动发电机没有燃烧状
        return false;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.manual_kinetic_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        // 手动发电机不需GUI，直接返null
        return null;
    }

    /** One turn of the crank gives its KU at once. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.without("spec.mio_icif.kinetic_out", "spec.mio_icif.kinetic_buffer");
        out.main("spec.mio_icif.kinetic_per_click", KINETIC_PER_CLICK, SpecSheet.Unit.KU);
        out.detail("spec.mio_icif.food", MIN_HUNGER, SpecSheet.Unit.COUNT, SpecSheet.Sense.FROM);
    }

    /** 0.1.11.446: a click does nothing when no machine beside it has room for KU. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        for (Direction side : Direction.values()) if (KineticOutput.room(KineticOutput.at(this, side), MAX_RPM) > 0) return;
        out.add(MachineProblem.of(Cause.NO_TAKER).about(Explain.about("beside_no_kinetic_machine")));
    }
}