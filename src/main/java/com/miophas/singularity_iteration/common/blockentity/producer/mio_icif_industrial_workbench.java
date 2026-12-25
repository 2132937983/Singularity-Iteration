package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import java.util.List;
import net.minecraft.world.level.ItemLike;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.api.item.IWorkbench;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_items_tools;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import com.miophas.singularity_iteration.common.menu.producer.IndustrialWorkbenchMenu;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.StoredItems;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.CraftingInput;

/**
 * 工业工作台方块实体类
 * 功能：
 * 1. 3x3合成网格
 * 2. 左侧工具槽（锻造锤+材料）合成
 * 3. 右侧工具槽（剪线钳+材料）合成
 * 4. 18格存储缓冲区
 */
public class mio_icif_industrial_workbench extends StatefulBlockEntity implements MenuProvider, IWorkbench {
    // Per-call-site recipe memo: canWork() runs every tick, getRecipeFor is a linear scan.
    private final RecipeLookupCache<CraftingInput, CraftingRecipe> recipeCache1 = RecipeLookupCache.of(RecipeType.CRAFTING);
    private final RecipeLookupCache<CraftingInput, CraftingRecipe> recipeCache2 = RecipeLookupCache.of(RecipeType.CRAFTING);

    // 槽位定义
    public static final int CRAFTING_GRID_SIZE = 9;  // 3x3合成网格
    public static final int CRAFTING_STORAGE_SIZE = 18; // 18格存储
    public static final int LEFT_TOOL_SLOT = 27;      // 左侧工具槽（锻造锤）
    public static final int LEFT_INPUT_SLOT = 28;     // 左侧输入槽
    public static final int LEFT_OUTPUT_SLOT = 29;    // 左侧输出槽
    public static final int RIGHT_TOOL_SLOT = 30;     // 右侧工具槽（剪线钳）
    public static final int RIGHT_INPUT_SLOT = 31;    // 右侧输入槽
    public static final int RIGHT_OUTPUT_SLOT = 32;   // 右侧输出槽
    public static final int TOTAL_SLOTS = 33;

    // 合成结果容器
    private final ResultContainer craftResult = new ResultContainer();

    private boolean batchUpdating = false;
    private boolean pendingLeftUpdate = false;
    private boolean pendingRightUpdate = false;

    public void beginBatchUpdate() {
        batchUpdating = true;
        pendingLeftUpdate = false;
        pendingRightUpdate = false;
    }

    public void endBatchUpdate() {
        batchUpdating = false;
        if (pendingLeftUpdate) {
            updateLeftCraftingResult();
            pendingLeftUpdate = false;
        }
        if (pendingRightUpdate) {
            updateRightCraftingResult();
            pendingRightUpdate = false;
        }
        setChanged();
    }
    
    // 物品处理器
    private final StoredItems itemHandler = new StoredItems(TOTAL_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            if (batchUpdating) {
                if (slot == LEFT_TOOL_SLOT || slot == LEFT_INPUT_SLOT) {
                    pendingLeftUpdate = true;
                } else if (slot == RIGHT_TOOL_SLOT || slot == RIGHT_INPUT_SLOT) {
                    pendingRightUpdate = true;
                }
                return;
            }
            setChanged();
            if (slot == LEFT_TOOL_SLOT || slot == LEFT_INPUT_SLOT) {
                updateLeftCraftingResult();
            } else if (slot == RIGHT_TOOL_SLOT || slot == RIGHT_INPUT_SLOT) {
                updateRightCraftingResult();
            }
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot == LEFT_TOOL_SLOT) {
                // 左侧工具槽只能放锻造锤
                return stack.getItem() == mio_icif_items_tools.TOOL_HAMMER.get();
            }
            if (slot == RIGHT_TOOL_SLOT) {
                // 右侧工具槽只能放剪线钳
                return stack.getItem() == mio_icif_items_tools.TOOL_CUTTER.get();
            }
            return true;
        }
    };

    public mio_icif_industrial_workbench(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.INDUSTRIAL_WORKBENCH_ENTITY_TYPE.get());
    }

    public mio_icif_industrial_workbench(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(type, pos, state);
    }

    /**
     * 更新3x3合成结果
     * 注意：此方法需要在菜单中调用，并传入正确的合成容器
     */
    public void updateCraftingResult(CraftingContainer craftMatrix) {
        if (level == null || level.isClientSide()) return;

        Optional<RecipeHolder<CraftingRecipe>> recipe = recipeCache1.find(level, craftMatrix.asCraftInput());

        if (recipe.isPresent()) {
            ItemStack result = recipe.get().value().assemble(craftMatrix.asCraftInput(), level.registryAccess());
            craftResult.setItem(0, result);
        } else {
            craftResult.setItem(0, ItemStack.EMPTY);
        }
    }

    /**
     * 更新左侧工具合成结果（锻造锤+材料）
     */
    public void updateLeftCraftingResult() {
        if (level == null || level.isClientSide()) return;

        ItemStack tool = itemHandler.getStackInSlot(LEFT_TOOL_SLOT);
        ItemStack input = itemHandler.getStackInSlot(LEFT_INPUT_SLOT);

        if (tool.isEmpty() || input.isEmpty()) {
            itemHandler.setStackInSlot(LEFT_OUTPUT_SLOT, ItemStack.EMPTY);
            return;
        }

        // 检查是否有锻造锤配方
        ItemStack result = getToolCraftingResult(tool, input);
        itemHandler.setStackInSlot(LEFT_OUTPUT_SLOT, result);
    }

    /**
     * 更新右侧工具合成结果（剪线钳+材料）
     */
    public void updateRightCraftingResult() {
        if (level == null || level.isClientSide()) return;

        ItemStack tool = itemHandler.getStackInSlot(RIGHT_TOOL_SLOT);
        ItemStack input = itemHandler.getStackInSlot(RIGHT_INPUT_SLOT);

        if (tool.isEmpty() || input.isEmpty()) {
            itemHandler.setStackInSlot(RIGHT_OUTPUT_SLOT, ItemStack.EMPTY);
            return;
        }

        // 检查是否有剪线钳配方
        ItemStack result = getToolCraftingResult(tool, input);
        itemHandler.setStackInSlot(RIGHT_OUTPUT_SLOT, result);
    }

    /** It uses no energy. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.slots", CRAFTING_STORAGE_SIZE, SpecSheet.Unit.COUNT);
    }

    /** Only the two tool sides: the crafting grid shows by itself whether it makes something. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        explainSide(out, LEFT_TOOL_SLOT, LEFT_INPUT_SLOT, LEFT_OUTPUT_SLOT, mio_icif_items_tools.TOOL_HAMMER.get());
        explainSide(out, RIGHT_TOOL_SLOT, RIGHT_INPUT_SLOT, RIGHT_OUTPUT_SLOT, mio_icif_items_tools.TOOL_CUTTER.get());
    }

    private void explainSide(List<MachineProblem> out, int tool, int input, int output, ItemLike wanted) {
        if (itemHandler.getStackInSlot(input).isEmpty()) return;
        if (itemHandler.getStackInSlot(tool).isEmpty()) out.add(MachineProblem.of(MachineProblem.Cause.NO_PART).about(Explain.name(wanted)).at(tool));
        else if (itemHandler.getStackInSlot(output).isEmpty()) out.add(Explain.item(MachineProblem.Cause.NO_RECIPE, itemHandler, input));
    }

    /**
     * 获取工具合成结果
     * 使用 Minecraft 配方系统查询工具和材料的合成配方
     */
    private ItemStack getToolCraftingResult(ItemStack tool, ItemStack input) {
        if (level == null) return ItemStack.EMPTY;
        
        // 创建一个2x1 的临时合成容器（工具 + 输入材料）
        TransientCraftingContainer tempCrafting = new TransientCraftingContainer(
            new AbstractContainerMenu(null, -1) {
                @Override
                public ItemStack quickMoveStack(Player player, int index) {
                    return ItemStack.EMPTY;
                }
                @Override
                public boolean stillValid(Player player) {
                    return true;
                }
            },
            2, 1  // 2?行的合成网格
        );
        
        // 放置工具到第一个槽位，输入材料到第二个槽位
        tempCrafting.setItem(0, tool.copy());
        tempCrafting.setItem(1, input.copy());
        
        // 查询无序配方
        Optional<RecipeHolder<CraftingRecipe>> recipe = recipeCache2.find(level, tempCrafting.asCraftInput());
        
        if (recipe.isPresent()) {
            return recipe.get().value().assemble(tempCrafting.asCraftInput(), level.registryAccess());
        }
        
        return ItemStack.EMPTY;
    }

    /**
     * 清空合成网格，将物品移入存储区或玩家背包
     */
    public void clearCraftingGrid(Player player) {
        for (int i = 0; i < CRAFTING_GRID_SIZE; i++) {
            ItemStack stack = itemHandler.getStackInSlot(i);
            if (!stack.isEmpty()) {
                // 先尝试放入存储区
                boolean moved = false;
                for (int j = CRAFTING_GRID_SIZE; j < CRAFTING_GRID_SIZE + CRAFTING_STORAGE_SIZE; j++) {
                    ItemStack storageStack = itemHandler.getStackInSlot(j);
                    if (storageStack.isEmpty()) {
                        itemHandler.setStackInSlot(j, stack.copy());
                        itemHandler.setStackInSlot(i, ItemStack.EMPTY);
                        moved = true;
                        break;
                    } else if (ItemStack.isSameItemSameComponents(storageStack, stack) && 
                               storageStack.getCount() + stack.getCount() <= storageStack.getMaxStackSize()) {
                        storageStack.grow(stack.getCount());
                        itemHandler.setStackInSlot(i, ItemStack.EMPTY);
                        moved = true;
                        break;
                    }
                }
                
                // 如果存储区满了，放入玩家背包
                if (!moved) {
                    if (!player.getInventory().add(stack)) {
                        player.drop(stack, false);
                    }
                    itemHandler.setStackInSlot(i, ItemStack.EMPTY);
                }
            }
        }
        setChanged();
    }

    public ItemStackHandler getItemHandler() {
        return itemHandler;
    }

    public ResultContainer getCraftResult() {
        return craftResult;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.industrial_workbench");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new IndustrialWorkbenchMenu(id, playerInventory, this);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.items("Inventory", itemHandler);
    }

}
