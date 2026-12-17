package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.menu.generator.ExperienceGeneratorMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.energy.grid.*;
import com.miophas.singularity_iteration.core.runtime.energy.grid.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;


@SuppressWarnings("null")
public class mio_icif_advanced_experience_generator extends mio_icif_experience_generator {

    /** 0.1.11.13: the same machine with bigger numbers (it was a full copy of the basic class). */
    private static final Profile ADVANCED = new Profile(4000000L, 2048L, CableTier.EV, 320L, 7, 1);

    public mio_icif_advanced_experience_generator(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.ADVANCED_EXPERIENCE_GENERATOR_ENTITY_TYPE.get(), ADVANCED);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_advanced_experience_generator blockEntity) {
        mio_icif_experience_generator.tick(level, pos, state, blockEntity);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.advanced_experience_generator");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ExperienceGeneratorMenu(mio_icif_menus.ADVANCED_EXPERIENCE_GENERATOR_MENU_TYPE.get(), containerId, playerInventory, this);
    }
}
