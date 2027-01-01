// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import com.miophas.singularity_iteration.common.menu.generator.QuantumGeneratorMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.ChatFormatting;

/**
 * 0.1.11.131: the quantum generator screen in the vanilla-frame generator layout (248 x 244, docs/gui_processing_machines.md).
 * The window is a pixel-art cross-section of the machine as its lore tells it (the manual's "background" section): inside the
 * iridium casing coherent confinement takes a small portion of vacuum in the core down one level, and the difference leaves
 * it as pairs of photons (0.1.11.460; zero-point energy, the older story, is the lowest level and gives nothing). While the
 * machine generates, the field coils of the matter fabricator (top and bottom) send one half of a pair to the photon resonance
 * panel on the left, the other to the concentrator panel on the right, which flash as they are hit, and packets leave along the
 * cable on the right. With a full storage the core dims, the coils go dark and the cavity only flickers.
 * Under it the readouts (output and tier, storage, state, source) and the storage bar; the bolt on the left fills with the
 * storage. Was the solar generator texture with a sun icon and an English tooltip.
 *
 * <p>0.1.11.181 (176 wide): the machine drawn on the panel, 146 wide (it was 187 in a window); the bolt beside it went (the
 * bar under the readouts shows the storage).
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_quantum_generator extends MimicScreen<QuantumGeneratorMenu> {
    static final String K = "gui.mio_icif.quantum_generator.";
    private static final String[] TIERS = {"LV", "MV", "HV", "EV", "IV", "LuV", "ZPM", "UV", "UHV", "UEV", "UIV", "UXV", "OpV", "MAX"};

    // the figure, in panel pixels (0.1.11.181: the drawing is x 8..168, y 15..77)
    static final int CASE_X0 = 10, CASE_Y0 = 19, CASE_X1 = 156, CASE_Y1 = 73;
    static final int CAV_X0 = 14, CAV_Y0 = 23, CAV_X1 = 152, CAV_Y1 = 69;
    static final int LEFT_X0 = 16, LEFT_X1 = 24, RIGHT_X0 = 142, RIGHT_X1 = 150, PANEL_Y0 = 26, PANEL_Y1 = 66;
    static final int CORE_X = 83, CORE_Y = 46, CORE_R = 5, CABLE_Y = 44, CABLE_END = 168;
    static final int[] COILS = {48, 83, 118};
    /** Pair slots, the ticks of a slot's cycle, the share pulled apart while generating, the speed of the halves (px/tick). */
    static final int PAIRS = 28, CYCLE = 36;
    static final double PULLED = 0.75, SPEED = 1.6;

    private static final int CASING = 0xFF6E7480, CAVITY = 0xFF141A2A, COIL = 0xFF5C6270, COIL_ON = 0xFF5FD3F5, COIL_DIM = 0xFF3F8BA6,
        COIL_OFF = 0xFF2A3140, FIELD = 0xFF22314A, RING = 0xFF3F5A8A, RES = 0xFF2B2F55, RES_CELL = 0xFF5B4FB0, RES_HIT = 0xFFB9A2FF,
        CON = 0xFF3A3326, CON_MIRROR = 0xFFB88A2E, CON_HIT = 0xFFFFE08A, ABSORBER = 0xFF7A4A22, ABSORBER_HIT = 0xFFFF9A4A,
        CORE_EDGE = 0xFF6B56C8, CORE_MID = 0xFFA98BF5, CORE_MID_HI = 0xFFC9B8FF, CORE_DIM = 0xFF8C86B8, PAIR = 0xFFFFFFFF,
        PAIR_FADE = 0xFF7F8AA0, BOLT = 0xFFF2C14E, CABLE = 0xFF8B8B8B;

    public mio_icif_gui_quantum_generator(QuantumGeneratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    private long energy() { return menu.energy.get(); }
    private long capacity() { return Math.max(1, menu.maxEnergy.get()); }
    private boolean generating() { return menu.made.get() > 0; }

    static String tierName(int tier) { return TIERS[Math.max(1, Math.min(TIERS.length, tier)) - 1]; }

    static String num(long n) { return Quantity.exact(n); }

    /** A fixed number in [0, 1) for a slot, a cycle and a channel. */
    static double unit(int slot, long cycle, int channel) {
        long h = slot * 0x9E3779B97F4A7C15L + cycle * 0xC2B2AE3D27D4EB4FL + channel * 0x165667B19E3779F9L;
        h ^= h >>> 33; h *= 0xff51afd7ed558ccdL; h ^= h >>> 33; h *= 0xc4ceb9fe1a85ec53L; h ^= h >>> 33;
        return (h >>> 11) / (double) (1L << 53);
    }

    @Override protected Bay.Era era() { return Bay.Era.HORIZON; }
    @Override protected boolean working() { return generating(); }

    /** The clock of the figure, in ticks. */
    private double time;

    @Override
    protected void machine(Rig r, Motion m) {
        time = m.time * 20;
        r.casting(CASE_X0 - 2, CASE_Y0 - 1, CASE_X1 - CASE_X0 + 4, CASE_Y1 - CASE_Y0 + 2, 5, Rig.CARBON);
        r.box(CAV_X0 - 2, CAV_Y0 - 2, CAV_X1 - CAV_X0 + 4, CAV_Y1 - CAV_Y0 + 4, Rig.GOLD);
        for (int k = 0; k < 12; k++) { r.bolt(12 + k * 13, CASE_Y0 - 1, Rig.CARBON); r.bolt(12 + k * 13, CASE_Y1 - 2, Rig.CARBON); }
        r.lamp(CASE_X1 - 1, CASE_Y0 + 1, m);
    }

    @Override
    protected void instruments(GuiGraphics g) {
        boolean on = generating();
        int tick = (int) Math.floor(time);
        // casing and cavity
        FcsDraw.fill(g, CAV_X0, CAV_Y0, CAV_X1, CAV_Y1, CAVITY);
        // the field of the coils: dashes drifting outwards from the core
        if (on) for (int row = CAV_Y0 + 6; row < CAV_Y1 - 5; row += 7)
            for (int px = 30; px < 138; px += 6) {
                int dx = Math.floorMod(px < CORE_X ? -tick : tick, 6);
                int fx = px + dx;
                if (fx > LEFT_X1 + 2 && fx < RIGHT_X0 - 3) FcsDraw.fill(g, fx, row, fx + 2, row + 1, FIELD);
            }
        // the field coils of the matter fabricator, top and bottom
        for (int cx : COILS) {
            int light = on ? (tick % 10 < 5 ? COIL_ON : COIL_DIM) : COIL_OFF;
            FcsDraw.fill(g, cx - 5, CAV_Y0, cx + 6, CAV_Y0 + 3, COIL);
            FcsDraw.fill(g, cx - 4, CAV_Y0 + 2, cx + 5, CAV_Y0 + 3, light);
            FcsDraw.fill(g, cx - 5, CAV_Y1 - 3, cx + 6, CAV_Y1, COIL);
            FcsDraw.fill(g, cx - 4, CAV_Y1 - 3, cx + 5, CAV_Y1 - 2, light);
        }
        // the pairs (worked out first: the panels flash when a half arrives)
        boolean hitLeft = false, hitRight = false;
        int[][] pairs = new int[PAIRS][];
        for (int k = 0; k < PAIRS; k++) {
            double t = time + unit(k, -1, 0) * CYCLE;
            long cycle = (long) Math.floor(t / CYCLE);
            double age = t - cycle * CYCLE;
            int px = 32 + (int) (unit(k, cycle, 1) * 102), py = CAV_Y0 + 5 + (int) (unit(k, cycle, 2) * (CAV_Y1 - CAV_Y0 - 10));
            boolean pulled = on && unit(k, cycle, 3) < PULLED;
            pairs[k] = new int[]{px, py, pulled ? 1 : 0, (int) Math.floor(age * 4)};
            if (pulled) {
                double reachL = 3 + (px - LEFT_X1) / SPEED, reachR = 3 + (RIGHT_X0 - px - 1) / SPEED;
                if (age >= reachL && age < reachL + 4) hitLeft = true;
                if (age >= reachR && age < reachR + 4) hitRight = true;
            }
        }
        // the photon resonance panel (left) and the concentrator with its absorber (right)
        FcsDraw.fill(g, LEFT_X0, PANEL_Y0, LEFT_X1, PANEL_Y1, RES);
        for (int r = 0; r < 5; r++) for (int c = 0; c < 2; c++)
            FcsDraw.fill(g, LEFT_X0 + 1 + c * 4, PANEL_Y0 + 1 + r * 8, LEFT_X0 + 4 + c * 4, PANEL_Y0 + 8 + r * 8, hitLeft ? RES_HIT : RES_CELL);
        FcsDraw.fill(g, RIGHT_X0, PANEL_Y0, RIGHT_X1, PANEL_Y1, CON);
        for (int r = 0; r < 10; r++)
            FcsDraw.fill(g, RIGHT_X0 + 1 + (r % 2), PANEL_Y0 + 1 + r * 4, RIGHT_X1 - 1, PANEL_Y0 + 4 + r * 4, hitRight ? CON_HIT : CON_MIRROR);
        FcsDraw.fill(g, RIGHT_X1 - 2, PANEL_Y0, RIGHT_X1, PANEL_Y1, hitRight ? ABSORBER_HIT : ABSORBER);
        // the confinement ring round the core
        if (on) {
            int rr = 8 + Math.floorMod(tick / 2, 6);
            for (int a = 0; a < 32; a += 2) {
                int rx = Math.round(CORE_X + (float) Math.cos(a / 32.0 * 2 * Math.PI) * rr * 1.6F);
                int ry = Math.round(CORE_Y + (float) Math.sin(a / 32.0 * 2 * Math.PI) * rr * 0.8F);
                if (ry > CAV_Y0 + 3 && ry < CAV_Y1 - 4) FcsDraw.fill(g, rx, ry, rx + 1, ry + 1, RING);
            }
        }
        // the quantum core: a diamond breathing while the machine generates
        boolean bright = on && Math.sin(time / 6) > 0;
        for (int dy = -CORE_R; dy <= CORE_R; dy++) {
            int w = CORE_R - Math.abs(dy);
            for (int dx = -w; dx <= w; dx++) {
                int e = Math.abs(dx) + Math.abs(dy);
                int c = e <= 1 ? (on ? PAIR : CORE_DIM) : e <= 3 ? (bright ? CORE_MID_HI : CORE_MID) : CORE_EDGE;
                FcsDraw.fill(g, CORE_X + dx, CORE_Y + dy, CORE_X + dx + 1, CORE_Y + dy + 1, c);
            }
        }
        // the pairs: an annihilating pair flashes up and fades; a pulled pair splits, its halves running to the panels
        for (int[] p : pairs) {
            int px = p[0], py = p[1];
            double age = p[3] / 4.0;
            if (p[2] == 0) {
                if (age < 7) {
                    int c = age < 5 ? PAIR : PAIR_FADE;
                    FcsDraw.fill(g, px, py, px + 2, py + 1, c);
                }
                continue;
            }
            int d = (int) Math.round(Math.max(0, age - 3) * SPEED);
            if (d == 0) { FcsDraw.fill(g, px, py, px + 2, py + 1, PAIR); continue; }
            int lx = px - d, rx = px + 1 + d;
            if (lx >= LEFT_X1) {
                FcsDraw.fill(g, lx, py, lx + 1, py + 1, RES_HIT);
                FcsDraw.fill(g, lx + 1, py, Math.min(px, lx + 3), py + 1, RES_CELL);
            }
            if (rx < RIGHT_X0) {
                FcsDraw.fill(g, rx, py, rx + 1, py + 1, CON_HIT);
                FcsDraw.fill(g, Math.max(px + 1, rx - 2), py, rx, py + 1, CON_MIRROR);
            }
        }
        // the cable out of the casing, packets running along it
        FcsDraw.fill(g, CASE_X1, CABLE_Y, CABLE_END, CABLE_Y + 4, COIL);
        FcsDraw.fill(g, CASE_X1, CABLE_Y + 1, CABLE_END, CABLE_Y + 3, CABLE);
        if (on) for (int k = 0; k < 3; k++) {
            int px = CASE_X1 + Math.floorMod(tick + k * 4, 12);
            if (px < CABLE_END - 1) FcsDraw.fill(g, px, CABLE_Y + 1, px + 1, CABLE_Y + 3, BOLT);
        }
    }

    @Override
    protected void readings() {
        int ink = SiGuiTheme.INK, dim = SiGuiTheme.DIM;
        line(0, Component.translatable(K + "line_output", num(menu.made.get()), tierName(menu.tier.get())), ink);
        String state;
        int colour;
        if (generating()) { state = "state.run"; colour = SiGuiTheme.GOOD; }
        else if (energy() >= capacity()) { state = "state.full"; colour = dim; }
        else { state = "state.off"; colour = SiGuiTheme.BAD; }
        headline(Component.literal(num(menu.made.get()) + " EU/t"), Component.translatable(K + state), colour);   // 0.1.11.145: the output leads
        line(3, Component.translatable(K + "line_source"), dim);
    }

    @Override
    protected void drawStrip(GuiGraphics g, int x, int y) {
        double share = Math.min(1.0, energy() / (double) capacity());
        bar(g, x, y, Component.translatable(K + "stored"), share, Component.literal(Quantity.percent(share)));
    }

    /** The tooltip under the mouse (panel coordinates; 0.1.11.181: the bolt went), or null. */
    static List<Component> tip(int rx, int ry) {
        int fx = rx, fy = ry;
        if (fx < CASE_X0 || fy < CASE_Y0 || fx >= CABLE_END || fy >= CASE_Y1) return null;
        if (Math.abs(fx - CORE_X) + Math.abs(fy - CORE_Y) <= CORE_R + 1) return tips("tip.core");
        if (fx >= LEFT_X0 && fx < LEFT_X1 && fy >= PANEL_Y0 && fy < PANEL_Y1) return tips("tip.resonance");
        if (fx >= RIGHT_X0 && fx < RIGHT_X1 && fy >= PANEL_Y0 && fy < PANEL_Y1) return tips("tip.concentrator");
        for (int cx : COILS)
            if (Math.abs(fx - cx) <= 5 && (fy >= CAV_Y0 && fy < CAV_Y0 + 3 || fy >= CAV_Y1 - 3 && fy < CAV_Y1)) return tips("tip.coil");
        if (fx >= CAV_X0 && fx < CAV_X1 && fy >= CAV_Y0 && fy < CAV_Y1) return tips("tip.cavity");
        if (fx >= CASE_X0 && fx < CASE_X1 && fy >= CASE_Y0 && fy < CASE_Y1) return tips("tip.casing");
        if (fx >= CASE_X1 && fy >= CABLE_Y && fy < CABLE_Y + 4) return tips("tip.cable");
        return null;
    }

    private static List<Component> tips(String key) {
        return List.of(Component.translatable(K + key + ".title"),
            Component.translatable(K + key).withStyle(ChatFormatting.GRAY));
    }

}
