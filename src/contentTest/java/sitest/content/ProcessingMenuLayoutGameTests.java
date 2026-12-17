package sitest.content;

import com.miophas.singularity_iteration.common.machine.processing.AdvancedCompressorMenu;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorMenu;
import com.miophas.singularity_iteration.common.machine.processing.CompressorMenu;
import com.miophas.singularity_iteration.common.machine.processing.ElectricFurnaceMenu;
import com.miophas.singularity_iteration.common.machine.processing.ExtractorMenu;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorMenu;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.373 (architecture audit P3): the six processing pilots' part of Round111175GameTests (0.1.11.178), with direct
 * types instead of class names. Each screen has its own drawing: the first slot is the drawing's input, the machine slots
 * stay in the drawing (176 wide: x 8..168, y 17..95), apart from one another and off the icon buttons at the upper right
 * of the machines that have them (x 152..166, y 18..45); the battery is at the lower left under its bolt.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class ProcessingMenuLayoutGameTests {
    private ProcessingMenuLayoutGameTests() {}

    private record Pilot(String name, Function<Inventory, AbstractContainerMenu> menu, int inX, int inY, boolean buttons) {}

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void pilotSlotsSitInTheirOwnDrawings(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        List<Pilot> pilots = List.of(
            new Pilot("macerator", inv -> new MaceratorMenu(1, inv), MergedSlots.Mill.IN_X, MergedSlots.Mill.IN_Y, false),
            new Pilot("compressor", inv -> new CompressorMenu(1, inv), MergedSlots.Press.IN_X, MergedSlots.Press.IN_Y, false),
            new Pilot("extractor", inv -> new ExtractorMenu(1, inv), MergedSlots.Screw.IN_X, MergedSlots.Screw.IN_Y, false),
            new Pilot("electric furnace", inv -> new ElectricFurnaceMenu(1, inv), MergedSlots.Oven.IN_X, MergedSlots.Oven.IN_Y, true),
            new Pilot("advanced macerator", inv -> new AdvancedMaceratorMenu(1, inv), MergedSlots.Cyclone.IN_X, MergedSlots.Cyclone.IN_Y, true),
            new Pilot("advanced compressor", inv -> new AdvancedCompressorMenu(1, inv), MergedSlots.Press.IN_X, MergedSlots.Press.IN_Y, false));
        int[] buttons = {152, 18, 166, 45};
        List<String> wrong = new ArrayList<>();
        for (Pilot p : pilots) {
            AbstractContainerMenu menu = p.menu().apply(player.getInventory());
            Slot first = menu.getSlot(0);
            if (first.x != p.inX() || first.y != p.inY())
                wrong.add(p.name() + " input at " + first.x + "," + first.y + ", its drawing has it at " + p.inX() + "," + p.inY());
            List<int[]> frames = new ArrayList<>();
            boolean battery = false;
            for (Slot s : menu.slots) {
                if (s.container instanceof Inventory || s.x < 0 || s.x > 248) continue;   // the player's, or docked
                int[] f = {s.x - 1, s.y - 1, s.x + 17, s.y + 17};
                if (f[0] < 8 || f[2] > 168 || f[1] < 17 || f[3] > 95) wrong.add(p.name() + " slot " + s.index + " leaves the drawing: " + s.x + "," + s.y);
                if (p.buttons() && overlap(f, buttons)) wrong.add(p.name() + " slot " + s.index + " lies under the icon buttons");
                for (int[] other : frames) if (overlap(f, other)) wrong.add(p.name() + " slot " + s.index + " overlaps another slot");
                frames.add(f);
                battery |= s.x == 11 && s.y == 74;
            }
            if (!battery) wrong.add(p.name() + " has no battery slot at the lower left");
            if (frames.size() < 3) wrong.add(p.name() + " shows only " + frames.size() + " machine slots");
        }
        h.assertTrue(wrong.isEmpty(), "pilot layouts: " + wrong);
        h.succeed();
    }

    private static boolean overlap(int[] a, int[] b) {
        return a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3];
    }
}
