package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_large_fabricator_core_entity;
import com.miophas.singularity_iteration.common.menu.producer.LargeFabricatorCoreMenu;
import com.miophas.singularity_iteration.common.processing.UuFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The Large Fabricator core's screen. 0.1.11.265: the machine chamber, 176 x 240. The core sits in the middle with its six faces
 * round it: up and down above and below, west and east beside it, north and south on the diagonals. Each module shows how full
 * it is, and the pipes run while it makes UU-matter. The window below gives the totals.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_large_fabricator_core extends mio_icif_screen<LargeFabricatorCoreMenu> {
    private static final String K = "gui.mio_icif.large_fabricator.";
    private static final int AREA_X = 7, AREA_Y = 16, AREA_W = 162, AREA_H = 84, CORE = 30, MODULE = 22;
    private static final int CX = 88, CY = 58;
    private static final int WIN_X = 7, WIN_Y = 104, WIN_W = 162, WIN_H = 50, LINE = 11, BOLT_X = 160, BOLT_Y = 4;
    private static final int EU_YELLOW = 0xFFF2C14E, EU_DARK = 0xFF9A7414;
    /** The middle of each face's module on the screen. */
    private static final Direction[] FACES = {Direction.UP, Direction.DOWN, Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH};
    private static final int[][] AT = {{CX, 30}, {CX, 86}, {44, CY}, {132, CY}, {132, 30}, {44, 86}};

    public mio_icif_gui_large_fabricator_core(LargeFabricatorCoreMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = LargeFabricatorCoreMenu.GUI_WIDTH;
        this.imageHeight = LargeFabricatorCoreMenu.GUI_HEIGHT;
    }

    @Override
    protected boolean calmChrome() { return true; }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        double time = UuMachineArt.time(partialTick);
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots) if (slot.x >= 0) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        VanillaFrame.bolt(g, x + BOLT_X, y + BOLT_Y, menu.inputEnergy.get() / (double) Math.max(1, menu.inputCapacity.get()));
        MachineArt.iron(g, x + AREA_X - 1, y + AREA_Y - 1, AREA_W + 2, AREA_H + 2);
        MachineArt.sunk(g, x + AREA_X, y + AREA_Y, AREA_W, AREA_H, 0xFF30363B);
        boolean run = menu.running.on();
        for (int i = 0; i < FACES.length; i++) link(g, x, y, i, run, time);
        core(g, x, y, run, time);
        for (int i = 0; i < FACES.length; i++) module(g, x + AT[i][0] - MODULE / 2, y + AT[i][1] - MODULE / 2, menu.getFaceKind(FACES[i]), menu.getFaceFill(FACES[i]), time);
        // the lamps: formed, running, scrap
        UuMachineArt.lamp(g, x + AREA_X + 4, y + AREA_Y + 4, menu.formed.on() ? 0xFF50D080 : 0xFFF0552F, true);
        UuMachineArt.lamp(g, x + AREA_X + 4, y + AREA_Y + 11, 0xFF50D080, run);
        UuMachineArt.lamp(g, x + AREA_X + 4, y + AREA_Y + 18, 0xFFF2A33A, menu.scrapValue.get() > 0);
        VanillaFrame.inset(g, x + WIN_X, y + WIN_Y, WIN_W, WIN_H, VanillaFrame.WELL);
        info(g, x + WIN_X + 4, y + WIN_Y + 4, WIN_W - 8);
    }

    /** The pipe from face {@code i}'s module into the core: EU yellow in, scrap copper in, UU-matter out to the tanks. */
    private void link(GuiGraphics g, int x, int y, int i, boolean run, double time) {
        int kind = menu.getFaceKind(FACES[i]);
        int inside = switch (kind) {
            case mio_icif_large_fabricator_core_entity.FACE_INPUT -> EU_DARK;
            case mio_icif_large_fabricator_core_entity.FACE_TANK -> UuMachineArt.UU_DARK;
            case mio_icif_large_fabricator_core_entity.FACE_SCRAP -> UuMachineArt.COPPER_DARK;
            default -> 0xFF454C52;
        };
        int dash = kind == mio_icif_large_fabricator_core_entity.FACE_INPUT ? EU_YELLOW : kind == mio_icif_large_fabricator_core_entity.FACE_TANK ? UuMachineArt.UU_LIGHT : UuMachineArt.COPPER_LIGHT;
        boolean flow = run && kind != mio_icif_large_fabricator_core_entity.FACE_NONE
            && (kind != mio_icif_large_fabricator_core_entity.FACE_SCRAP || menu.scrapValue.get() > 0);
        int ax = x + AT[i][0], ay = y + AT[i][1], cx = x + CX, cy = y + CY;
        if (ay == cy) UuMachineArt.pipe(g, Math.min(ax, cx), Math.max(ax, cx), cy, inside, dash, flow, time);
        else if (ax == cx) vpipe(g, cx, Math.min(ay, cy), Math.max(ay, cy), inside, dash, flow, time);
        else {
            // a diagonal face: along, then into the core's corner
            int ex = ax < cx ? cx - CORE / 2 + 4 : cx + CORE / 2 - 4;
            UuMachineArt.pipe(g, Math.min(ax, ex), Math.max(ax, ex) + 1, ay, inside, dash, flow, time);
            vpipe(g, ex, Math.min(ay, cy), Math.max(ay, cy), inside, dash, flow, time);
        }
    }

    private static void vpipe(GuiGraphics g, int x, int y0, int y1, int inside, int dash, boolean flow, double time) {
        g.fill(x - 2, y0, x + 3, y1, 0xFF464C50);
        g.fill(x - 2, y0, x - 1, y1, 0xFFAAB2B6);
        g.fill(x - 1, y0, x + 2, y1, inside);
        if (!flow) return;
        int span = Math.max(1, y1 - y0 - 2);
        for (int i = 0; i < 3; i++) {
            int d = y0 + (int) ((time * 16 + i * 7) % span);
            g.fill(x - 1 + i % 3, d, x + i % 3, d + 2, dash);
        }
    }

    /** The core: a glass cell with the lattice and the UU-matter orb, bright while it runs. */
    private void core(GuiGraphics g, int x, int y, boolean run, double time) {
        int left = x + CX - CORE / 2, top = y + CY - CORE / 2;
        MachineArt.iron(g, left - 2, top - 2, CORE + 4, CORE + 4);
        VanillaFrame.inset(g, left, top, CORE, CORE, UuMachineArt.GLASS);
        UuMachineArt.lattice(g, x + CX, y + CY, CORE / 2 - 2, CORE / 2 - 2, run, time);
        int r = run ? 6 + (int) Math.round(Math.sin(time * 5)) : 5;
        for (int j = -r; j <= r; j++) {
            int w = (int) Math.round(Math.sqrt(r * r - j * j));
            if (w > 0) g.fill(x + CX - w, y + CY + j, x + CX + w + 1, y + CY + j + 1, j < -r / 2 ? 0xFF8A2A8C : UuMachineArt.UU_DARK);
        }
        g.fill(x + CX - 3, y + CY - 4, x + CX - 1, y + CY - 2, 0xFFBEEBF2);
        if (!menu.formed.on()) {
            g.fill(left + 1, top + 1, left + CORE - 1, top + CORE - 1, 0x90000000);
        }
    }

    /** One module: an input with its EU, a tank with its UU-matter, the scrap module with its value, or an empty face. */
    private void module(GuiGraphics g, int mx, int my, int kind, int fill, double time) {
        int inner = MODULE - 4, level = fill <= 0 ? 0 : Math.max(1, fill * (inner - 2) / 1000), bottom = my + 2 + inner - 1;
        switch (kind) {
            case mio_icif_large_fabricator_core_entity.FACE_INPUT -> {
                MachineArt.steel(g, mx, my, MODULE, MODULE);
                VanillaFrame.inset(g, mx + 2, my + 2, inner, inner, 0xFF30363B);
                if (level > 0) g.fill(mx + 3, bottom - level, mx + 2 + inner - 1, bottom, EU_YELLOW);
                // a bolt on it
                int bx = mx + MODULE / 2, by = my + 6;
                g.fill(bx, by, bx + 2, by + 5, 0xFF22262A);
                g.fill(bx - 2, by + 4, bx + 2, by + 6, 0xFF22262A);
                g.fill(bx - 2, by + 6, bx, by + 11, 0xFF22262A);
            }
            case mio_icif_large_fabricator_core_entity.FACE_TANK -> {
                MachineArt.steel(g, mx, my, MODULE, MODULE);
                VanillaFrame.inset(g, mx + 2, my + 2, inner, inner, 0xFF6E6E6E);
                if (level > 0) VanillaFrame.fluid(g, mx + 3, bottom - level, inner - 2, level, new FluidStack(mio_icif_fluids.UUMATTER.get(), 1000));
                for (int k = 1; k < 4; k++) g.fill(mx + inner - 2, my + 2 + k * inner / 4, mx + inner + 1, my + 3 + k * inner / 4, 0xFF282828);
            }
            case mio_icif_large_fabricator_core_entity.FACE_SCRAP -> {
                g.fill(mx, my, mx + MODULE, my + MODULE, UuMachineArt.COPPER_DARK);
                g.fill(mx + 1, my + 1, mx + MODULE - 1, my + MODULE - 1, UuMachineArt.COPPER);
                g.fill(mx + 1, my + 1, mx + MODULE - 1, my + 2, UuMachineArt.COPPER_LIGHT);
                VanillaFrame.inset(g, mx + 2, my + 2, inner, inner, 0xFF30363B);
                for (int k = 0; k < level; k++) {
                    int w = inner - 2 - Math.abs(level / 2 - k) / 2;
                    int row = bottom - 1 - k;
                    for (int i = 0; i < w; i += 2) {
                        int c = UuMachineArt.noise(i, k) > 0.6 ? 0xFF8C8C8C : UuMachineArt.noise(k, i) > 0.5 ? 0xFF6B5A44 : 0xFF51473A;
                        g.fill(mx + 3 + i + (inner - 2 - w) / 2, row, mx + 5 + i + (inner - 2 - w) / 2, row + 1, c);
                    }
                }
            }
            default -> {
                for (int i = 0; i < MODULE; i += 3) {
                    g.fill(mx + i, my, mx + i + 2, my + 1, 0xFF5D6670);
                    g.fill(mx + i, my + MODULE - 1, mx + i + 2, my + MODULE, 0xFF5D6670);
                    g.fill(mx, my + i, mx + 1, my + i + 2, 0xFF5D6670);
                    g.fill(mx + MODULE - 1, my + i, mx + MODULE, my + i + 2, 0xFF5D6670);
                }
                if (!menu.formed.on() && ((int) (time * 2)) % 2 == 0) {
                    g.fill(mx + 9, my + 6, mx + 13, my + 13, 0xFFF0552F);
                    g.fill(mx + 9, my + 14, mx + 13, my + 17, 0xFFF0552F);
                }
            }
        }
    }

    private void info(GuiGraphics g, int left, int ty, int w) {
        boolean formed = menu.formed.on(), run = menu.running.on();
        String key = !formed ? "status.broken" : run ? "status.running" : "status.idle";
        Component counts = Component.translatable(K + "counts", menu.inputModuleCount.get(), menu.tankModuleCount.get(), menu.scrapModuleCount.get());
        int cw = formed ? Math.min(font.width(counts), w / 2) : 0;
        drawFitted(g, font, Component.translatable(K + key), left, ty, w - cw - 6, !formed ? SiGuiTheme.BAD : run ? SiGuiTheme.GOOD : SiGuiTheme.WARN, false);
        if (formed) drawFitted(g, font, counts, left + w - cw, ty, cw, SiGuiTheme.DIM, false);
        if (!formed) {
            int line = ty + LINE + 1;
            for (FormattedCharSequence text : font.split(Component.translatable(K + "rule"), w)) {
                if (line + 8 > topPos + WIN_Y + WIN_H) break;
                g.drawString(font, text, left, line, SiGuiTheme.DIM, false);
                line += LINE - 1;
            }
            return;
        }
        row(g, left, ty + LINE, w, Component.translatable(K + "uu"),
            Component.literal(String.format(Locale.ROOT, "%,d / %,d mB", menu.fluidAmount.get(), menu.fluidCapacity.get())), SiGuiTheme.INK);
        row(g, left, ty + 2 * LINE, w, Component.translatable(K + "input_energy"),
            Component.literal(UuFormat.eu(menu.inputEnergy.get()) + " / " + UuFormat.eu(menu.inputCapacity.get()) + " EU"), SiGuiTheme.INK);
        row(g, left, ty + 3 * LINE, w, Component.translatable(K + "scrap"),
            menu.scrapValue.get() > 0 ? Component.literal(UuFormat.eu(menu.scrapValue.get()) + " EU") : Component.literal("—"), menu.scrapValue.get() > 0 ? SiGuiTheme.WARN : SiGuiTheme.DIM);
    }

    private void row(GuiGraphics g, int x, int y, int w, Component label, Component value, int ink) {
        int rw = Math.min(font.width(value), w * 2 / 3);
        drawFitted(g, font, label, x, y, w - rw - 4, SiGuiTheme.DIM, false);
        drawFitted(g, font, value, x + w - rw, y, rw, ink, false);
    }

    private boolean in(int mx, int my, int x, int y, int w, int h) {
        int rx = mx - leftPos, ry = my - topPos;
        return rx >= x && rx < x + w && ry >= y && ry < y + h;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (!menu.getCarried().isEmpty() || hoveredSlot != null) return;
        List<FormattedCharSequence> tip = new ArrayList<>();
        for (int i = 0; i < FACES.length; i++) {
            if (!in(mouseX, mouseY, AT[i][0] - MODULE / 2, AT[i][1] - MODULE / 2, MODULE, MODULE)) continue;
            int kind = menu.getFaceKind(FACES[i]), fill = menu.getFaceFill(FACES[i]);
            tip.add(Component.translatable(K + "face." + FACES[i].getSerializedName()).getVisualOrderText());
            String name = switch (kind) {
                case mio_icif_large_fabricator_core_entity.FACE_INPUT -> "input_module";
                case mio_icif_large_fabricator_core_entity.FACE_TANK -> "tank_module";
                case mio_icif_large_fabricator_core_entity.FACE_SCRAP -> "scrap_module";
                default -> "no_module";
            };
            tip.add(Component.translatable(K + name).withStyle(kind == 0 ? ChatFormatting.RED : ChatFormatting.GRAY).getVisualOrderText());
            if (kind != 0) tip.add(Component.literal(String.format(Locale.ROOT, "%.1f%%", fill / 10.0)).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        if (tip.isEmpty() && in(mouseX, mouseY, CX - CORE / 2, CY - CORE / 2, CORE, CORE))
            tip.addAll(font.split(Component.translatable(K + "core.hint", Quantity.exact(mio_icif_large_fabricator_core_entity.ENERGY_PER_MB)), 220));
        else if (tip.isEmpty() && in(mouseX, mouseY, AREA_X + 3, AREA_Y + 3, 6, 21))
            for (String lamp : new String[]{"formed", "running", "scrap"}) tip.addAll(font.split(Component.translatable(K + "lamp." + lamp), 220));
        else if (tip.isEmpty() && in(mouseX, mouseY, BOLT_X - 1, BOLT_Y - 1, 11, 15))
            tip.add(Component.literal(String.format(Locale.ROOT, "%,d / %,d EU", menu.inputEnergy.get(), menu.inputCapacity.get())).getVisualOrderText());
        if (!tip.isEmpty()) g.renderTooltip(font, tip, mouseX, mouseY);
    }
}
