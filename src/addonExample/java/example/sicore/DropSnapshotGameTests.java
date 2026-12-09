package example.sicore;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 0.1.11.362 (structure review, group 3): what every block of the mod spills when it is removed. Each block with a block
 * entity is placed alone, every slot of its inventory gets one stick (held: the slots that kept it), and the block is replaced by air; the line records
 * the slots filled and the items that fell out. The result must equal {@code drop_snapshot.txt} next to this class, so
 * the shared removal code (one onRemove in the base block since 0.1.11.362) cannot lose or duplicate an inventory
 * unnoticed. After an intended change, copy {@code drop_snapshot.actual.txt} from the game directory over the file.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class DropSnapshotGameTests {
    private DropSnapshotGameTests() {}

    private static final String RESOURCE = "/example/sicore/drop_snapshot.txt";

    /** The inventory a block entity keeps: its container, else the handler of getItemHandler(). */
    private static int fill(BlockEntity be) {
        if (be instanceof Container c) {
            int held = 0;
            for (int i = 0; i < c.getContainerSize(); i++) {
                c.setItem(i, new ItemStack(Items.STICK));
                if (c.getItem(i).is(Items.STICK)) held++;
            }
            return held;
        }
        for (Class<?> k = be.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
            try {
                Method m = k.getDeclaredMethod("getItemHandler");
                m.setAccessible(true);
                if (m.invoke(be) instanceof IItemHandlerModifiable handler) {
                    int held = 0;
                    for (int i = 0; i < handler.getSlots(); i++) {
                        handler.setStackInSlot(i, new ItemStack(Items.STICK));
                        if (handler.getStackInSlot(i).is(Items.STICK)) held++;
                    }
                    return held;
                }
                if (m.invoke(be) instanceof IItemHandler) return -1;
                return 0;
            } catch (NoSuchMethodException e) {
                // look further up
            } catch (ReflectiveOperationException e) {
                return -2;
            }
        }
        return 0;
    }

    static List<String> snapshot(GameTestHelper h) {
        List<ResourceLocation> ids = new ArrayList<>();
        for (ResourceLocation id : BuiltInRegistries.BLOCK.keySet())
            if (id.getNamespace().equals("mio_icif") && BuiltInRegistries.BLOCK.get(id) instanceof EntityBlock) ids.add(id);
        ids.sort(ResourceLocation::compareTo);
        BlockPos at = new BlockPos(1, 2, 1);
        BlockPos abs = h.absolutePos(at);
        var level = h.getLevel();
        AABB area = new AABB(abs).inflate(3);
        List<String> lines = new ArrayList<>();
        for (ResourceLocation id : ids) {
            Block block = BuiltInRegistries.BLOCK.get(id);
            StringBuilder line = new StringBuilder(id.getPath());
            try {
                h.setBlock(at, block);
                BlockEntity be = level.getBlockEntity(abs);
                if (be == null) { lines.add(line.append(" no-block-entity").toString()); continue; }
                int slots = fill(be);
                if (slots == 0) { h.setBlock(at, Blocks.AIR); continue; }
                h.setBlock(at, Blocks.AIR);
                int sticks = 0, other = 0;
                for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, area)) {
                    if (e.getItem().is(Items.STICK)) sticks += e.getItem().getCount();
                    else other += e.getItem().getCount();
                    e.discard();
                }
                line.append(" held=").append(slots).append(" dropped=").append(sticks);
                if (other > 0) line.append(" other=").append(other);
            } catch (RuntimeException e) {
                line.append(" error=").append(e.getClass().getSimpleName());
            } finally {
                h.setBlock(at, Blocks.AIR);
                for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, area)) e.discard();
            }
            lines.add(line.toString());
        }
        return lines;
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everyBlockSpillsItsInventoryOnce(GameTestHelper h) throws IOException {
        List<String> actual = snapshot(h);
        Files.write(Path.of("drop_snapshot.actual.txt"), actual, StandardCharsets.UTF_8);
        List<String> expected;
        try (InputStream in = DropSnapshotGameTests.class.getResourceAsStream(RESOURCE)) {
            if (in == null) { h.fail("no " + RESOURCE + " (copy drop_snapshot.actual.txt from the game directory)"); return; }
            expected = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.isBlank() && !l.startsWith("#")).toList();
        }
        List<String> diff = new ArrayList<>();
        for (String l : expected) if (!actual.contains(l)) diff.add("- " + l);
        for (String l : actual) if (!expected.contains(l)) diff.add("+ " + l);
        if (!diff.isEmpty()) h.fail(diff.size() + " drop lines differ:\n" + String.join("\n", diff.subList(0, Math.min(40, diff.size()))));
        h.succeed();
    }
}
