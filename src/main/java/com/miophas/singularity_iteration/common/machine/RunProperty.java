// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * <p><b>EN:</b> Run-state property: "active" first, then "lit", "working" or "running" (0.1.8.1
 * adds the last two; the Crop Harvester and the Cropmatron use "working"). The same names
 * as {@code AbstractEnergyBlockEntity#runFlag()}.
 * <p><b>ZH:</b> 运行状态属性：优先 "active"，其次 "lit"、"working" 或 "running"（0.1.8.1 新增后两者；作物收割机与作物监护机使用 "working"）。
 * 与 {@code AbstractEnergyBlockEntity#runFlag()} 使用相同的名称。
 * <p><b>JA:</b> 稼働状態プロパティ：まず "active"、次に "lit"・"working"・"running"（後の 2 つは 0.1.8.1 で追加。
 * 作物収穫機と作物管理機は "working" を使う）。{@code AbstractEnergyBlockEntity#runFlag()} と同じ名前。
 */
public final class RunProperty {
    private RunProperty() {}

    /** 0.1.11.456: the electrolyzer works in two directions and has a flag for each; it runs when one of them is set. */
    private static final Map<Block, List<BooleanProperty>> FOUND = new ConcurrentHashMap<>();

    public static boolean isOn(BlockState state) {
        for (BooleanProperty property : of(state)) if (state.getValue(property)) return true;
        return false;
    }

    public static boolean exists(BlockState state) { return !of(state).isEmpty(); }

    private static List<BooleanProperty> of(BlockState state) { return FOUND.computeIfAbsent(state.getBlock(), RunProperty::find); }

    private static List<BooleanProperty> find(Block block) {
        for (String name : new String[] {"active", "lit", "working", "running"})
            if (block.getStateDefinition().getProperty(name) instanceof BooleanProperty found) return List.of(found);
        if (block.getStateDefinition().getProperty("charging") instanceof BooleanProperty in
            && block.getStateDefinition().getProperty("discharging") instanceof BooleanProperty out) return List.of(in, out);
        return List.of();
    }
}
