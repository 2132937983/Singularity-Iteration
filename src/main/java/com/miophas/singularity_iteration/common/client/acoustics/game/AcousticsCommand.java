// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.game;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.mojang.brigadier.context.CommandContext;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * {@code /si_acoustics} on the client: what the machine acoustics hears now, for bug reports and for those who build with it.
 * {@code show} keeps it on the screen, {@code material} names the substance of the block one looks at.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
final class AcousticsCommand {
    private AcousticsCommand() {}

    private static boolean shown;

    @SubscribeEvent
    static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("si_acoustics")
            .executes(context -> { Acoustics.describe(12).forEach(line -> say(context, line)); return 1; })
            .then(Commands.literal("show").executes(context -> { shown = !shown; return 1; }))
            .then(Commands.literal("material").executes(context -> {
                Minecraft mc = Minecraft.getInstance();
                if (!(mc.hitResult instanceof BlockHitResult hit) || mc.level == null) return 0;
                var state = mc.level.getBlockState(hit.getBlockPos());
                say(context, state.getBlock().getName().getString() + ": " + Acoustics.material(state));
                return 1;
            })));
    }

    private static void say(CommandContext<CommandSourceStack> context, String line) { context.getSource().sendSuccess(() -> Component.literal(line), false); }

    @SubscribeEvent
    static void draw(RenderGuiEvent.Post event) {
        if (!shown) return;
        var graphics = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        List<String> lines = Acoustics.describe(16);
        for (int i = 0; i < lines.size(); i++) graphics.drawString(font, lines.get(i), 4, 4 + i * 10, 0xE0E0E0, true);
    }
}
