package com.miophas.singularity_iteration.common.client.help;

import com.miophas.singularity_iteration.common.client.guide.GuideMeIntegration;
import com.miophas.singularity_iteration.common.client.integration.RecipeLookup;
import com.miophas.singularity_iteration.common.guide.GuideBook;
import com.miophas.singularity_iteration.core.runtime.diagnostics.QuietFailures;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * 0.1.11.446: the way from a machine to its page of the handbook (GuideME) and to the recipes that run in it (EMI or JEI). A
 * window asks once, when it knows its machine; without the other mod, or without a page, there is nothing to offer.
 *
 * @param stack the machine as an item
 * @param page whether the handbook has a page of it
 * @param recipes whether a recipe viewer has recipes that run in it
 */
public record MachineHelp(ItemStack stack, boolean page, boolean recipes) {

    public static final MachineHelp NONE = new MachineHelp(ItemStack.EMPTY, false, false);

    public static MachineHelp of(ItemStack machine) {
        return machine.isEmpty() ? NONE : new MachineHelp(machine, page(machine, false), RecipeLookup.machine(machine, false));
    }

    public boolean any() { return page || recipes; }

    /** The page; false when it did not open. */
    public boolean openPage() { return page && page(stack, true); }

    /** The recipes; false when they did not open. */
    public boolean openRecipes() { return recipes && RecipeLookup.machine(stack, true); }

    /** The hover text of the "?" button, which is the same in every window. */
    public List<Component> tooltip() {
        List<Component> lines = new ArrayList<>(List.of(stack.getHoverName()));
        if (page) lines.add(Component.translatable("gui.mio_icif.help.page").withStyle(ChatFormatting.GRAY));
        if (recipes) lines.add(recipeLine(page));
        return lines;
    }

    /** "Right click: recipes" on the button, "Click: recipes" where the recipes are all there is. */
    public static Component recipeLine(boolean right) {
        return Component.translatable("gui.mio_icif.help.recipes" + (right ? ".right" : "")).withStyle(ChatFormatting.GRAY);
    }

    private static boolean page(ItemStack machine, boolean open) {
        if (!GuideBook.available()) return false;
        try {
            return GuideMeIntegration.page(machine, open);
        } catch (LinkageError | RuntimeException e) {
            QuietFailures.report("handbook-page", "Handbook page of " + machine.getItem(), e);
            return false;
        }
    }
}
