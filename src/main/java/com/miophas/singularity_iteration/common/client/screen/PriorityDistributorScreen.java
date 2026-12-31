package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.blockentity.producer.PriorityDistributor;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.menu.producer.ItemDistributorElcMenu;
import com.miophas.singularity_iteration.common.menu.producer.WeightedFluidDistributorElcMenu;
import com.miophas.singularity_iteration.common.network.WeightedDistributorPriorityPacket;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

/** The advanced distributors, for items and for fluids: five places in order, each with a side of the block. */
@OnlyIn(Dist.CLIENT)
public class PriorityDistributorScreen<T extends MachineMenu<?>> extends CalmScreen<T> {

    private static final int KEYS_X = 62, KEYS_Y = 17, STEP = 18, KEY = 16, ROWS = 5;

    public static PriorityDistributorScreen<ItemDistributorElcMenu> items(ItemDistributorElcMenu menu, Inventory inventory, Component title) {
        return new PriorityDistributorScreen<>(menu, inventory, title, menu.order);
    }

    public static PriorityDistributorScreen<WeightedFluidDistributorElcMenu> fluids(WeightedFluidDistributorElcMenu menu, Inventory inventory, Component title) {
        var screen = new PriorityDistributorScreen<>(menu, inventory, title, menu.order);
        screen.tank(28, 108, 120, 16, menu.fluid);
        screen.wants(WeightedFluidDistributorElcMenu.FLUID_INPUT_SLOT, "mio_icif:cell/item_cell_empty");
        return screen;
    }

    private final MachineMenu.Value order;

    private PriorityDistributorScreen(T menu, Inventory inventory, Component title, MachineMenu.Value order) {
        super(menu, inventory, title, 176, 211);
        this.order = order;
    }

    private PriorityDistributor machine() {
        return menu.blockPos != null && minecraft != null && minecraft.level != null
            && minecraft.level.getBlockEntity(menu.blockPos) instanceof PriorityDistributor machine ? machine : null;
    }

    private static Component letter(Direction side) { return Component.translatable("gui.mio_icif.side." + side.getName()); }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        PriorityDistributor machine = machine();
        if (machine == null) return;
        List<Direction> order = PriorityDistributor.order(this.order.get());
        for (int row = 0; row < ROWS; row++) {
            int top = KEYS_Y + row * STEP;
            Component place = row == 0 ? Component.translatable("gui.mio_icif.distributor.first") : row == ROWS - 1
                ? Component.translatable("gui.mio_icif.distributor.last") : Component.literal(String.valueOf(row + 1));
            drawFitted(g, font, place, x + 8, y + top + 4, KEYS_X - 12, row < order.size() ? TITLE : MUTED, false);
            for (Direction side : Direction.values()) {
                int left = KEYS_X + side.get3DDataValue() * STEP;
                boolean front = side == machine.getFacing();
                SiButton.draw(g, x + left, y + top, KEY, KEY, letter(side), row < order.size() && order.get(row) == side,
                    !front && over(pointerX, pointerY, left, top, KEY, KEY), !front);
            }
        }
    }

    /** The key under the mouse as row * 6 + side, or -1. */
    private int keyAt(double mouseX, double mouseY) {
        for (int i = 0; i < ROWS * 6; i++) if (over(mouseX, mouseY, KEYS_X + i % 6 * STEP, KEYS_Y + i / 6 * STEP, KEY, KEY)) return i;
        return -1;
    }

    @Override
    protected boolean ownTooltip(GuiGraphics g, int mouseX, int mouseY) {
        int key = keyAt(mouseX, mouseY);
        PriorityDistributor machine = machine();
        if (key < 0 || machine == null) return false;
        Direction side = Direction.from3DDataValue(key % 6);
        g.renderComponentTooltip(font, side == machine.getFacing() ? List.of(side(side), Component.translatable("gui.mio_icif.distributor.front")) : List.of(side(side)), mouseX, mouseY);
        return true;
    }

    @Override
    public void spots(Pointer.Spots out) {
        super.spots(out);
        out.scan(KEYS_X, KEYS_Y, 6 * STEP, ROWS * STEP, this::keyAt);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int key = keyAt(mouseX, mouseY);
        PriorityDistributor machine = machine();
        if (key < 0 || machine == null || button != 0) return super.mouseClicked(mouseX, mouseY, button);
        Direction side = Direction.from3DDataValue(key % 6);
        if (side == machine.getFacing()) return true;
        UiSound.play(mio_icif_sounds.UI_SELECT);
        List<Direction> next = PriorityDistributor.pressed(PriorityDistributor.order(order.get()), key / 6, side);
        order.show(PriorityDistributor.code(next));   // at once; the server sends what it keeps
        PacketDistributor.sendToServer(new WeightedDistributorPriorityPacket(menu.blockPos, next.stream().map(Direction::get3DDataValue).toList()));
        return true;
    }
}
