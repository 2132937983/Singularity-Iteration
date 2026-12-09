package example.sicore;

import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.energy.storage.EUApi;
import com.miophas.singularity_iteration.core.api.energy.storage.ILongEnergyStorage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.360 (structure review, group 3): which capabilities every block of the mod answers, on which side, and with what
 * kind of object. Each block with a block entity is placed alone; the seven capabilities are asked with no side and on
 * each of the six sides. The result must equal {@code capability_snapshot.txt} next to this class, so a change of the
 * capability registration (one registration per type since 0.1.11.360, see BlockEntityCapabilities) cannot drop or add one unnoticed. After an intended change,
 * copy {@code capability_snapshot.actual.txt} from the game directory over the file.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class CapabilitySnapshotGameTests {
    private CapabilitySnapshotGameTests() {}

    private static final String RESOURCE = "/example/sicore/capability_snapshot.txt";

    private static final Map<String, BlockCapability<?, Direction>> CAPS = new LinkedHashMap<>();
    static {
        CAPS.put("eu", EUApi.SIDED);
        CAPS.put("long", ILongEnergyStorage.BLOCK);
        CAPS.put("fe", Capabilities.EnergyStorage.BLOCK);
        CAPS.put("item", Capabilities.ItemHandler.BLOCK);
        CAPS.put("fluid", Capabilities.FluidHandler.BLOCK);
        CAPS.put("heat", IMioIcifCapabilities.HEAT_STORAGE_BLOCK);
        CAPS.put("kinetic", IMioIcifCapabilities.KINETIC_STORAGE_BLOCK);
    }

    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    /** The object's kind: its class, a lambda named after the class that made it. */
    private static String kind(Object o) {
        if (o == null) return "-";
        String n = o.getClass().getName();
        int lambda = n.indexOf("$$Lambda");
        if (lambda >= 0) n = n.substring(0, lambda) + "$lambda";
        return n.substring(n.lastIndexOf('.') + 1);
    }

    static List<String> snapshot(GameTestHelper h) {
        List<ResourceLocation> ids = new ArrayList<>();
        for (ResourceLocation id : BuiltInRegistries.BLOCK.keySet())
            if (id.getNamespace().equals("mio_icif") && BuiltInRegistries.BLOCK.get(id) instanceof EntityBlock) ids.add(id);
        ids.sort(ResourceLocation::compareTo);
        BlockPos at = new BlockPos(1, 2, 1);
        BlockPos abs = h.absolutePos(at);
        var level = h.getLevel();
        List<String> lines = new ArrayList<>();
        for (ResourceLocation id : ids) {
            Block block = BuiltInRegistries.BLOCK.get(id);
            StringBuilder line = new StringBuilder(id.getPath());
            try {
                h.setBlock(at, block);
                BlockEntity be = level.getBlockEntity(abs);
                if (be == null) { lines.add(line.append(" no-block-entity").toString()); continue; }
                for (var cap : CAPS.entrySet()) {
                    String[] kinds = new String[SIDES.length];
                    boolean any = false, same = true;
                    for (int i = 0; i < SIDES.length; i++) {
                        kinds[i] = kind(level.getCapability(cap.getValue(), abs, SIDES[i]));
                        any |= !kinds[i].equals("-");
                        same &= kinds[i].equals(kinds[0]);
                    }
                    if (!any) continue;
                    line.append(' ').append(cap.getKey()).append('=');
                    if (same) line.append("all:").append(kinds[0]);
                    else line.append(String.join(",", kinds));
                }
            } catch (RuntimeException e) {
                line.append(" error=").append(e.getClass().getSimpleName());
            } finally {
                h.setBlock(at, Blocks.AIR);
            }
            lines.add(line.toString());
        }
        return lines;
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everyBlockKeepsItsCapabilities(GameTestHelper h) throws IOException {
        List<String> actual = snapshot(h);
        Files.write(Path.of("capability_snapshot.actual.txt"), actual, StandardCharsets.UTF_8);
        List<String> expected;
        try (InputStream in = CapabilitySnapshotGameTests.class.getResourceAsStream(RESOURCE)) {
            if (in == null) { h.fail("no " + RESOURCE + " (copy capability_snapshot.actual.txt from the game directory)"); return; }
            expected = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.isBlank() && !l.startsWith("#")).toList();
        }
        List<String> diff = new ArrayList<>();
        for (String l : expected) if (!actual.contains(l)) diff.add("- " + l);
        for (String l : actual) if (!expected.contains(l)) diff.add("+ " + l);
        if (!diff.isEmpty()) h.fail(diff.size() + " capability lines differ:\n" + String.join("\n", diff.subList(0, Math.min(40, diff.size()))));
        h.succeed();
    }
}
