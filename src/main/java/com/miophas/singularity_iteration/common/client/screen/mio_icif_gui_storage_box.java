package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import com.miophas.singularity_iteration.common.menu.storage.StorageBoxMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

@SuppressWarnings("null")
public class mio_icif_gui_storage_box extends mio_icif_screen<StorageBoxMenu> {

    private static final Identifier CHEST_GUI_TEXTURE =
            Identifier.parse("minecraft:textures/gui/container/generic_54.png");

    // 滑块尺寸
    private static final int SCROLLBAR_THUMB_HEIGHT = 15; // 滑块贴图高度

    private static final int HEADER_HEIGHT = 17;
    private static final int ROW_HEIGHT = 18;
    private static final int PLAYER_INV_HEIGHT = 96;
    private static final int MAX_VISIBLE_ROWS = 6;
    private static final int COLS = 9;

    private final int totalRows;
    private final int visibleRows;
    private final boolean canScroll;
    private float scrollOffset;
    private boolean draggingScrollbar;

    public mio_icif_gui_storage_box(StorageBoxMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.totalRows = menu.getTotalRows();
        this.visibleRows = Math.min(this.totalRows, MAX_VISIBLE_ROWS);
        this.canScroll = this.totalRows > MAX_VISIBLE_ROWS;
        this.scrollOffset = 0.0f;
        this.imageWidth = COLS * 18 + 14;
        this.imageHeight = 114 + this.visibleRows * 18;
        this.inventoryLabelY = this.imageHeight - 94;
        this.inventoryLabelX = 8;
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = (this.imageWidth - this.font.width(this.title)) / 2;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    private int getMaxScroll() {
        return Math.max(0, this.totalRows - MAX_VISIBLE_ROWS);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.canScroll) {
            int maxScroll = this.getMaxScroll();
            this.scrollOffset = Math.max(0, Math.min(maxScroll, this.scrollOffset - (float) verticalAmount));
            this.menu.updateSlotPositions((int) this.scrollOffset);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    protected void extractMachineBackground(GuiGraphicsExtractor guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;

        int textureHeight = this.visibleRows * ROW_HEIGHT + HEADER_HEIGHT;
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, CHEST_GUI_TEXTURE, x, y, 0, 0, this.imageWidth, textureHeight, 256, 256);
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, CHEST_GUI_TEXTURE, x, y + textureHeight, 0, 126, this.imageWidth, PLAYER_INV_HEIGHT, 256, 256);

        if (this.canScroll) {
            renderScrollbar(guiGraphics, x, y);
        }
    }

    private void renderScrollbar(GuiGraphicsExtractor guiGraphics, int x, int y) {
        int scrollbarX = x + this.imageWidth + 4;
        int scrollbarTop = y + HEADER_HEIGHT;
        int scrollbarHeight = this.visibleRows * ROW_HEIGHT;
        int maxScroll = this.getMaxScroll();

        // 只在有滚动需求时绘制滑块
        if (maxScroll > 0) {
            // 计算滑块位置（在轨道范围内上下滑动）
            float scrollRatio = this.scrollOffset / maxScroll;
            int thumbY = scrollbarTop + (int) ((scrollbarHeight - SCROLLBAR_THUMB_HEIGHT) * scrollRatio);
            
            // 使用基类方法绘制滑块（从组件图集获取）
            drawScrollbar(guiGraphics, scrollbarX, thumbY);
        }
    }



    @Override
    protected void extractTooltip(GuiGraphicsExtractor guiGraphics, int x, int y) {
        if (this.hoveredSlot != null && this.hoveredSlot.hasItem()) {
            guiGraphics.setTooltipForNextFrame(this.font, this.hoveredSlot.getItem(), x, y);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        this.extractTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop) {
        if (this.canScroll) {
            // 计算滑块当前位置
            int scrollbarX = guiLeft + this.imageWidth + 4;
            int scrollbarTop = guiTop + HEADER_HEIGHT;
            int scrollbarHeight = this.visibleRows * ROW_HEIGHT;
            int maxScroll = this.getMaxScroll();
            float scrollRatio = this.scrollOffset / maxScroll;
            int thumbY = scrollbarTop + (int) ((scrollbarHeight - SCROLLBAR_THUMB_HEIGHT) * scrollRatio);
            
            // 检测是否在滑块上
            if (mouseX >= scrollbarX && mouseX < scrollbarX + SCROLLBAR_TEXTURE_WIDTH && 
                mouseY >= thumbY && mouseY < thumbY + SCROLLBAR_THUMB_HEIGHT) {
                return false;
            }
        }
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent mouseEvent, boolean doubleClick) {
        double mouseX = mouseEvent.x();
        double mouseY = mouseEvent.y();
        int button = mouseEvent.button();
        if (this.canScroll && button == 0) {
            int scrollbarX = this.leftPos + this.imageWidth + 4;
            int scrollbarTop = this.topPos + HEADER_HEIGHT;
            int scrollbarHeight = this.visibleRows * ROW_HEIGHT;
            int maxScroll = this.getMaxScroll();
            float scrollRatio = this.scrollOffset / maxScroll;
            int thumbY = scrollbarTop + (int) ((scrollbarHeight - SCROLLBAR_THUMB_HEIGHT) * scrollRatio);

            // 检测是否点击在滑块上
            if (mouseX >= scrollbarX && mouseX < scrollbarX + SCROLLBAR_TEXTURE_WIDTH &&
                mouseY >= thumbY && mouseY < thumbY + SCROLLBAR_THUMB_HEIGHT) {
                this.draggingScrollbar = true;
                return true;
            }

            // 检测是否点击在滑块轨道区域（用于直接跳转）
            if (mouseX >= scrollbarX && mouseX < scrollbarX + SCROLLBAR_TEXTURE_WIDTH &&
                mouseY >= scrollbarTop && mouseY < scrollbarTop + scrollbarHeight) {
                if (maxScroll > 0) {
                    float clickY = (float) (mouseY - scrollbarTop) / (scrollbarHeight - SCROLLBAR_THUMB_HEIGHT);
                    this.scrollOffset = Math.max(0, Math.min(maxScroll, (int) (clickY * maxScroll)));
                    this.menu.updateSlotPositions((int) this.scrollOffset);
                }
                return true;
            }
        }
        return super.mouseClicked(mouseEvent, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent mouseEvent, double dragX, double dragY) {
        double mouseY = mouseEvent.y();
        int button = mouseEvent.button();
        if (this.draggingScrollbar && this.canScroll && button == 0) {
            int scrollbarTop = this.topPos + HEADER_HEIGHT;
            int scrollbarHeight = this.visibleRows * ROW_HEIGHT;
            int maxScroll = this.getMaxScroll();

            if (maxScroll > 0) {
                // 根据鼠标Y位置计算滚动偏移（与原版创造模式物品栏对齐）
                float dragYRelative = (float) (mouseY - scrollbarTop);
                float scrollRatio = dragYRelative / (scrollbarHeight - SCROLLBAR_THUMB_HEIGHT);
                this.scrollOffset = Math.max(0, Math.min(maxScroll, scrollRatio * maxScroll));
                this.menu.updateSlotPositions((int) this.scrollOffset);
            }
            return true;
        }
        return super.mouseDragged(mouseEvent, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent mouseEvent) {
        int button = mouseEvent.button();
        if (button == 0) {
            this.draggingScrollbar = false;
        }
        return super.mouseReleased(mouseEvent);
    }
}