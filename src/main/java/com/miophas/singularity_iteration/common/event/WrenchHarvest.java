// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.event;

import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.entity.player.Player;
import com.miophas.singularity_iteration.common.util.WorldSounds;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.util.mio_icif_tags;
import com.miophas.singularity_iteration.core.api.item.IWrenchItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import com.miophas.singularity_iteration.common.item.tools.WrenchRules;

/**
 * 0.1.10.19: a wrench (an SI wrench or any {@code c:tools/wrench}) is a correct tool for SI machines and
 * cables, so breaking one with a wrench (a plain left-click, or FTB Ultimine and other area tools that
 * break each block with the player's tool) drops the machine itself with its settings.
 *
 * <p>Up to 0.1.10.18 the wrench only dismantled with a right-click. A machine block needs the correct
 * tool for drops (pickaxe), so a wrench break - and every block of an FTB Ultimine selection made with a
 * wrench - dropped nothing: the machine was gone. A pickaxe still drops the salvage of the machine
 * (its hull, see {@code MachineSalvage}); the inventory spills on every removal. The SI manual wrench
 * wears by one per machine mined ({@code mio_icif_wrench#mineBlock}; a right-click dismantle costs 10).
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class WrenchHarvest {
    private WrenchHarvest() { }

    /** Mining speed of a wrench on an SI machine or cable (a diamond pickaxe has 8). */
    public static final float WRENCH_SPEED = 8.0F;

    /** An SI wrench or a wrench of another mod. */
    public static boolean isWrench(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof IWrenchItem || stack.is(Tags.Items.TOOLS_WRENCH));
    }

    /** An SI block of {@code mio_icif:wrenchable} (the common {@code c:} tags hold other mods' blocks too, so the namespace is checked). */
    public static boolean wrenchable(BlockState state) {
        // 0.1.11.172: mio_icif:wrenchable, the one tag every wrench reads (WrenchRules): machines, cables, pipes, casings, ports
        return WrenchRules.dismantlable(state)
            && BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(Singularity_Iteration.MOD_ID);
    }

    @SubscribeEvent
    static void onHarvestCheck(PlayerEvent.HarvestCheck event) {
        if (!event.canHarvest() && wrenchable(event.getTargetBlock()) && isWrench(event.getEntity().getMainHandItem())) {
            event.setCanHarvest(true);
        }
    }

    /** 0.1.11.451: the wrench takes hold of what it is going to take off (creative takes it at once). */
    @SubscribeEvent
    static void onStart(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START && !player.isCreative() && !player.isSpectator()
                && isWrench(player.getMainHandItem()) && wrenchable(event.getLevel().getBlockState(event.getPos())))
            WorldSounds.spaced(player, mio_icif_sounds.TOOL_WRENCH_GRIP, 10);
    }

    @SubscribeEvent
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (wrenchable(event.getState()) && isWrench(event.getEntity().getMainHandItem())) {
            event.setNewSpeed(Math.max(event.getNewSpeed(), WRENCH_SPEED));
        }
    }
}
