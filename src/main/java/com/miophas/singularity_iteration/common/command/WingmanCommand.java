// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.command;

import com.miophas.singularity_iteration.common.armory.WingmanRecorder;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /mio_icif wingman why} and {@code /mio_icif wingman record [seconds]} (0.1.11.445, permission level 2): what the squad of the
 * player who types it thinks now, and some seconds of it as a file for the observer of {@code tools/wingman_lab}
 * ({@link WingmanRecorder}).
 */
public final class WingmanCommand {
    private WingmanCommand() { }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mio_icif").then(Commands.literal("wingman")
            .requires(source -> source.hasPermission(2))
            .then(Commands.literal("why").executes(context -> why(context.getSource())))
            .then(Commands.literal("record")
                .executes(context -> record(context.getSource(), 20))
                .then(Commands.argument("seconds", IntegerArgumentType.integer(1, WingmanRecorder.LONGEST))
                    .executes(context -> record(context.getSource(), IntegerArgumentType.getInteger(context, "seconds")))))));
    }

    private static int why(CommandSourceStack source) throws CommandSyntaxException {
        List<Component> lines = WingmanRecorder.report(source.getPlayerOrException());
        if (lines.isEmpty()) { source.sendFailure(Component.translatable("command.mio_icif.wingman.none")); return 0; }
        for (Component line : lines) source.sendSuccess(() -> line, false);
        return lines.size() - 1;
    }

    private static int record(CommandSourceStack source, int seconds) throws CommandSyntaxException {
        if (!WingmanRecorder.start(source.getPlayerOrException(), seconds)) { source.sendFailure(Component.translatable("command.mio_icif.wingman.none")); return 0; }
        source.sendSuccess(() -> Component.translatable("command.mio_icif.wingman.recording", seconds), false);
        return 1;
    }
}
