package com.miophas.singularity_iteration.common.service.block;

import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;

import com.miophas.singularity_iteration.core.api.block.IBlockAPI;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

import java.util.Collection;
import java.util.stream.Collectors;

/**
 * 方块 API 实现
 *
 * <p>所有方块通过 {@link BuiltInRegistries#BLOCK} 按 {@link Identifier} 查找，
 * 不直接引用内部注册表持有者（如 {@code mio_icif_blocks}），避免内部重构影响 API 层。
 */
public class BlockAPIImpl implements IBlockAPI {

    private static final String MOD_ID = "siteration";

    private Block getModBlock(String name) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(MOD_ID, name));
    }

    @Override
    public Block getBlock(Identifier id) {
        return BuiltInRegistries.BLOCK.getValue(id);
    }

    @Override
    public Block getMachineHullBasic() {
        return getModBlock("producer/block_machine_hull_basic");
    }

    @Override
    public Block getMachineHullAdvanced() {
        return getModBlock("producer/block_machine_hull_advanced");
    }

    @Override
    public Collection<Identifier> getAllBlockIds() {
        return BuiltInRegistries.BLOCK.keySet().stream()
            .filter(id -> id.getNamespace().equals(MOD_ID))
            .collect(Collectors.toList());
    }
}

