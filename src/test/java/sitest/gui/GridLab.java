// SPDX-License-Identifier: Apache-2.0
package sitest.gui;

import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot.Category;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot.Device;
import com.miophas.singularity_iteration.common.client.screen.GridScadaScreen;
import com.miophas.singularity_iteration.common.client.screen.ShellUi;
import com.miophas.singularity_iteration.common.client.suit.Desk;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis.Reason;
import com.miophas.singularity_iteration.common.menu.wiring.EnergyTerminalMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;

/** The grid control centre with made-up networks: its overview and its diagram, in the states a player meets. */
final class GridLab {
    private GridLab() {}

    /** @param tab 0 the overview, 1 the diagram */
    record Shot(String name, int tab, int w, int h, EnergyNetworkSnapshot network) { }

    static List<Shot> shots() {
        return List.of(
            new Shot("steady", 0, 480, 270, grid(900, 1400, 2048, 620, 620, 0, 0, 0.55F, 3, Reason.OK)),
            new Shot("charging", 0, 480, 270, grid(1500, 1500, 2048, 620, 620, 880, 0, 0.55F, 3, Reason.OK)),
            new Shot("draining", 0, 480, 270, grid(120, 120, 2048, 620, 620, 0, 500, 0.32F, 1, Reason.OK)),
            new Shot("short", 0, 480, 270, grid(512, 512, 2048, 512, 900, 0, 0, 0.0F, 0, Reason.SHORT)),
            new Shot("held", 0, 480, 270, grid(512, 1800, 2048, 512, 900, 0, 0, 0.8F, 3, Reason.LINE_LOSS)),
            new Shot("fault", 0, 480, 270, grid(300, 900, 2048, 300, 900, 0, 0, 0.8F, 2, Reason.LINE_OPEN)),
            new Shot("small window", 0, 320, 240, grid(1500, 1500, 2048, 620, 620, 880, 0, 0.55F, 3, Reason.OK)),
            new Shot("diagram", 1, 480, 270, grid(900, 1400, 2048, 620, 620, 0, 0, 0.55F, 3, Reason.OK)));
    }

    private static EnergyNetworkSnapshot grid(float sends, float can, float built, float used, float wanted, float in, float out, float fill, int mode, Reason reason) {
        var s = new EnergyNetworkSnapshot();
        s.generation = sends; s.available = can; s.generationCapacity = built;
        s.consumption = used; s.demand = wanted;
        s.storageIn = in; s.storageOut = out;
        s.capacity = 4_000_000; s.stored = (long) (s.capacity * fill);
        s.generationMustRun = Math.min(sends, 320); s.generationFuel = sends - s.generationMustRun;
        s.criticalDemand = 128; s.criticalShortfall = reason == Reason.OK ? 0 : 40;
        s.costMicros = 14.2F; s.conductors = 312; s.dispatchMode = mode; s.dispatchChosen = mode != 0; s.reserve = 50; s.global = true;
        for (int i = 0; i < EnergyNetworkSnapshot.HISTORY; i++) {
            double t = i / (double) EnergyNetworkSnapshot.HISTORY;
            s.genHistory[i] = (float) (sends * (0.75 + 0.2 * Math.sin(t * 9) + 0.05 * t));
            s.useHistory[i] = (float) (used * (0.8 + 0.15 * Math.sin(t * 14 + 1) + 0.05 * t));
            s.chargeHistory[i] = (float) Math.clamp(fill + (in > out ? 1 : out > in ? -1 : 0) * 0.15 * (t - 1), 0, 1);
            s.costHistory[i] = (float) (13 + 2 * Math.sin(t * 20));
        }
        long[] rated = {2048, 512, 128, 32};
        for (int i = 0; i < 4; i++) {
            var n = new EnergyNetworkSnapshot.Subnet();
            n.conductors = 40 + 60 * i; n.devices = 4 + 3 * i; n.ratedPacket = rated[i];
            n.generation = i == 0 ? sends * 0.7F : i == 1 ? sends * 0.3F : 0; n.generationCapacity = built / 2;
            n.consumption = used * (i == 0 ? 0 : i / 6F); n.demand = wanted * (i == 0 ? 0 : i / 6F);
            s.subnets.add(n);
        }
        for (int i = 0; i < 12; i++)
            s.devices.add(new Device(new BlockPos(120 + i, 64, -40), "mio_icif:generator/block_geo_generator", i < 4 ? Category.GENERATOR : i < 6 ? Category.TRANSFORMER : i == 6 ? Category.STORAGE
                : i == 7 ? Category.PROTECTION : Category.CONSUMER, 10, 10, 0, 0, true, false, 100, i < 6 ? i % 3 : 2, 128, 1, i < 2 ? 0 : 1));
        s.links.add(new EnergyNetworkSnapshot.Link(4, 2)); s.links.add(new EnergyNetworkSnapshot.Link(5, 3)); s.links.add(new EnergyNetworkSnapshot.Link(6, 1));
        if (reason == Reason.LINE_OPEN) s.links.add(new EnergyNetworkSnapshot.Link(7, 3));
        for (int i = 8; i < 12; i++) {
            boolean lacks = reason != Reason.OK;
            s.power.put(s.devices.get(i).pos().asLong(), new PowerDiagnosis.Result(reason, used / 4, lacks ? wanted / 4 : used / 4, new BlockPos(118, 64, -33), 0, 4, 1, 0, 0, List.of(), can - sends));
        }
        if (mode == 1) s.edges = 2;
        return s;
    }

    static void draw(LabGraphics g, int x, int y, Shot shot) throws Exception {
        var menu = LabScreen.make(EnergyTerminalMenu.class);
        LabScreen.set(menu, "clientSnapshot", shot.network());
        var ui = LabScreen.make(ShellUi.class);
        LabScreen.set(ui, "font", GuiLab.FONT);
        for (String list : new String[] {"screens", "areas", "wheels"}) LabScreen.set(ui, list, new java.util.ArrayList<>());
        LabScreen.set(ui, "twice", LabScreen.create("com.miophas.singularity_iteration.common.client.screen.control.Twice"));
        var screen = LabScreen.make(GridScadaScreen.class);
        LabScreen.set(screen, "ui", ui);
        LabScreen.set(screen, "menu", menu);
        LabScreen.set(screen, "font", GuiLab.FONT);
        LabScreen.set(screen, "width", shot.w());
        LabScreen.set(screen, "height", shot.h());
        LabScreen.set(screen, "tab", shot.tab());
        Desk.stage(GuiLab.FONT, LabGraphics.S, 4000);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        ui.begin(g, 0, 0, -50, -50);
        ui.shell(shot.w(), shot.h());
        LabScreen.call(screen, "header", new Class<?>[] {EnergyNetworkSnapshot.class}, shot.network());
        LabScreen.call(screen, shot.tab() == 0 ? "overview" : "diagram", new Class<?>[] {GuiGraphics.class, EnergyNetworkSnapshot.class}, g, shot.network());
        g.pose().popPose();
    }
}
