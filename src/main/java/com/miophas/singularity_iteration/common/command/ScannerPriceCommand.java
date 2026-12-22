// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.command;

import com.miophas.singularity_iteration.common.processing.UuFormat;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetails;
import com.mojang.brigadier.CommandDispatcher;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code /mio_icif uu scanner price <item>} (0.1.10.36, permission level 2): what a copy costs and where the price comes from, or
 * why the item cannot be copied, as the Scanner shows it.
 */
public final class ScannerPriceCommand {
    private ScannerPriceCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mio_icif").then(Commands.literal("uu").then(Commands.literal("scanner")
            .requires(source -> source.hasPermission(2))
            .then(Commands.literal("price").then(Commands.argument("item", ResourceLocationArgument.id())
                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.keySet(), builder))
                .executes(context -> price(context.getSource(), ResourceLocationArgument.getId(context, "item"))))))));
    }

    private static int price(CommandSourceStack source, ResourceLocation id) {
        var item = BuiltInRegistries.ITEM.getOptional(id).map(known -> known.getDefaultInstance());
        if (item.isEmpty() || item.get().isEmpty()) {
            source.sendFailure(Component.translatable("command.mio_icif.uu_scanner.unknown", id.toString()));
            return 0;
        }
        var detail = ScannerDetails.of(source.getServer(), item.get()).detail();
        var why = Component.translatable("gui.mio_icif.scanner.why." + detail.kind().name().toLowerCase(Locale.ROOT), detail.maker());
        source.sendSuccess(() -> detail.kind().priced() ? Component.translatable("command.mio_icif.uu_scanner.price", id.toString(), UuFormat.mb(detail.price()), why)
            : Component.translatable("command.mio_icif.uu_scanner.none", id.toString(), why), false);
        return detail.kind().priced() ? 1 : 0;
    }
}
