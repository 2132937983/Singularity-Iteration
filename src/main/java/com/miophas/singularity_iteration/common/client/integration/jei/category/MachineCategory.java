// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.integration.jei.category;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.integration.MachinePages.ItemPage;
import com.miophas.singularity_iteration.common.client.integration.MachinePages.Page;
import com.miophas.singularity_iteration.common.client.integration.MachinePages.SeparationPage;
import com.miophas.singularity_iteration.common.recipe.SeparationRecipe;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * 0.1.11.413: the JEI category of any {@link Page} (they were ten classes), in the {@link SiJei} look; the native EMI pages are
 * built from the same entries.
 * <pre>
 *        [in]  ====>  [ out ]            [ore][water] ==> [o1][o2][o3]
 *       15 s · 2 EU/t · 600 EU             20 s · 16 EU/t · 6,400 EU
 * </pre>
 */
public abstract sealed class MachineCategory<R extends Recipe<?>> extends AbstractJeiRecipeCategory<R> {
    private static final int WIDTH = 150;

    private final Page<R> page;
    private final IDrawable icon;
    private final int height;

    private MachineCategory(IGuiHelper helper, Page<R> page, int height) {
        this.page = page;
        this.icon = helper.createDrawableItemLike(page.icon());
        this.height = height;
    }

    public static MachineCategory<?> of(IGuiHelper helper, Page<?> page) {
        return switch (page) {
            case ItemPage<?> items -> new Items<>(helper, items);
            case SeparationPage separation -> new Separation(helper, separation);
        };
    }

    /** The JEI recipe type of a page. */
    public static <R extends Recipe<?>> RecipeType<RecipeHolder<R>> type(Page<R> page) {
        return RecipeType.createRecipeHolderType(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, page.id()));
    }

    @Override public RecipeType<RecipeHolder<R>> getRecipeType() { return type(page); }
    @Override public Component getTitle() { return Component.translatable(page.title()); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return WIDTH; }
    @Override public int getHeight() { return height; }

    private static void lines(IRecipeExtrasBuilder builder, List<Component> lines, int y) {
        for (int i = 0; i < lines.size(); i++) SiJei.line(builder, lines.get(i), WIDTH, y + i * SiJei.LINE_HEIGHT);
    }

    private static final class Items<R extends Recipe<?>> extends MachineCategory<R> {
        private static final int IN_X = 36, ROW_Y = 9, ARROW_X = 60, OUT_X = 94, LINES_Y = 34;
        private final ItemPage<R> page;

        private Items(IGuiHelper helper, ItemPage<R> page) {
            super(helper, page, LINES_Y + page.lines() * SiJei.LINE_HEIGHT + 1);
            this.page = page;
        }

        @Override
        protected void setRecipeFor(IRecipeLayoutBuilder builder, R recipe, IFocusGroup focuses) {
            var view = page.view().apply(recipe);
            if (!view.inputs().isEmpty()) SiJei.input(builder, IN_X, ROW_Y).addItemStacks(view.inputs());
            SiJei.mainOutput(builder, OUT_X, ROW_Y).addItemStack(view.result());
            // a cell in or out (e.g. Compressor: Empty Cell -> Compressed Air Cell) also counts as its fluid
            SiJei.contents(builder, RecipeIngredientRole.INPUT, view.inputs());
            SiJei.contents(builder, RecipeIngredientRole.OUTPUT, List.of(view.result()));
        }

        @Override
        protected void createExtrasFor(IRecipeExtrasBuilder builder, R recipe, IFocusGroup focuses) {
            var view = page.view().apply(recipe);
            SiJei.arrow(builder, ARROW_X, ROW_Y, view.ticks());
            lines(builder, view.lines(), LINES_Y);
        }
    }

    private static final class Separation extends MachineCategory<SeparationRecipe> {
        private static final int ROW_Y = 6, LINES_Y = 31, HEIGHT = 53;
        private final SeparationPage page;

        private Separation(IGuiHelper helper, SeparationPage page) {
            super(helper, page, HEIGHT);
            this.page = page;
        }

        @Override
        protected void setRecipeFor(IRecipeLayoutBuilder builder, SeparationRecipe recipe, IFocusGroup focuses) {
            var view = page.view().apply(recipe);
            SiJei.input(builder, page.inX(), ROW_Y).addIngredients(view.input());
            if (view.water() > 0)
                SiJei.fluid(builder, RecipeIngredientRole.INPUT, page.waterX(), ROW_Y, new FluidStack(Fluids.WATER, view.water()));
            for (int i = 0; i < view.results().size(); i++)
                if (!view.results().get(i).isEmpty()) SiJei.output(builder, page.outX() + i * 18, ROW_Y).addItemStack(view.results().get(i));
        }

        @Override
        protected void createExtrasFor(IRecipeExtrasBuilder builder, SeparationRecipe recipe, IFocusGroup focuses) {
            var view = page.view().apply(recipe);
            SiJei.arrow(builder, page.arrowX(), ROW_Y, view.ticks());
            lines(builder, view.lines(), LINES_Y);
        }
    }
}
