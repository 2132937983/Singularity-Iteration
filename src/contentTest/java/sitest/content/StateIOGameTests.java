package sitest.content;

import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.state.StateIO.Pass;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.389: one list of fields, every direction. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public class StateIOGameTests {
    private static final class Fields {
        long saved = 5;
        int shown = 6, shownOnly = 7, place = 8, reading = 9;
        double normal = 1.5;
        String text = "a";
        Direction side = Direction.UP;
        BlockPos link = new BlockPos(1, -2, 3), target = new BlockPos(4, 5, -6);
        UUID owner = new UUID(1, 2);
        ResourceLocation recipe = ResourceLocation.parse("a:b");
        FluidStack fluid = new FluidStack(Fluids.WATER, 3);
        ItemStack item = new ItemStack(Items.STONE, 4);
        byte[] chart = {1, 2};
        final Set<Direction> sides = EnumSet.of(Direction.EAST, Direction.DOWN);
        final List<BlockPos> ports = new ArrayList<>(List.of(new BlockPos(7, 8, 9)));
        final List<ItemStack> drops = new ArrayList<>(List.of(new ItemStack(Items.DIRT, 2)));

        void state(StateIO s) {
            saved = s.io("saved", saved);
            shown = s.io("shown", shown, StateIO.SYNC);
            shownOnly = s.io("shownOnly", shownOnly, StateIO.SYNC_ONLY);
            place = s.io("place", place, StateIO.PLACE);
            reading = s.io("reading", reading, StateIO.READING);
            normal = s.opt("normal", normal, 0.5);
            text = s.opt("text", text, "");
            side = s.io("side", side);
            link = s.pos("link", link);
            target = s.opt("target", target);
            owner = s.opt("owner", owner);
            recipe = s.opt("recipe", recipe);
            fluid = s.opt("fluid", fluid);
            item = s.opt("item", item);
            s.bytes("chart", chart);
            s.sides("sides", sides);
            s.positions("ports", ports);
            s.stacks("drops", drops);
        }

        String text() {
            return saved + " " + shown + " " + shownOnly + " " + place + " " + reading + " " + normal + " " + text + " " + side + " " + link
                + " " + target + " " + owner + " " + recipe + " " + fluid + " " + item + " " + Arrays.toString(chart) + " " + sides + " " + ports + " " + drops;
        }
    }

    @GameTest(template = "empty")
    public static void oneListServesEveryDirection(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        var from = new Fields();
        var save = new CompoundTag();
        from.state(new StateIO(Pass.SAVE, save, registries));
        h.assertTrue(!save.contains("shownOnly") && save.contains("shown") && save.contains("linkX"), "saved: " + save.getAllKeys());

        var to = new Fields();
        to.saved = to.shown = to.place = to.reading = 0;
        to.normal = 0; to.text = "x"; to.side = Direction.NORTH; to.chart = new byte[2];
        to.link = to.target = null; to.owner = null; to.recipe = null; to.fluid = FluidStack.EMPTY; to.item = ItemStack.EMPTY;
        to.sides.clear(); to.ports.clear(); to.drops.clear();
        to.state(new StateIO(Pass.LOAD, save, registries));
        h.assertValueEqual(to.text(), from.text(), "loaded");

        var sent = new CompoundTag();
        from.state(new StateIO(Pass.SEND, sent, registries));
        h.assertValueEqual(sent.getAllKeys(), Set.of("shown", "shownOnly"), "sent to clients");
        to.shown = to.shownOnly = 0;
        to.state(new StateIO(Pass.RECEIVE, sent, registries));
        h.assertValueEqual(to.text(), from.text(), "a client keeps what was not sent");

        var picked = save.copy();
        from.state(new StateIO(Pass.PICK_UP, picked, registries));
        h.assertTrue(!picked.contains("place") && !picked.contains("reading") && picked.size() == save.size() - 2, "picked up: " + picked.getAllKeys());
        var older = save.copy();
        from.state(new StateIO(Pass.CLEAN_ITEM, older, registries));
        h.assertTrue(older.contains("place") && !older.contains("reading"), "item from before: " + older.getAllKeys());

        // a save without the keys: io keeps the field, opt gives the normal value
        to.state(new StateIO(Pass.LOAD, new CompoundTag(), registries));
        h.assertTrue(to.saved == 5 && to.side == Direction.UP && to.link != null, "io keeps the field");
        h.assertTrue(to.normal == 0.5 && to.text.isEmpty() && to.target == null && to.owner == null && to.recipe == null
            && to.fluid.isEmpty() && to.item.isEmpty() && to.sides.isEmpty() && to.ports.isEmpty() && to.drops.isEmpty(), "opt gives the normal value: " + to.text());
        // and a field of the wrong kind is no field
        var wrong = new CompoundTag();
        for (String key : save.getAllKeys()) wrong.put(key, new CompoundTag());
        new Fields().state(new StateIO(Pass.LOAD, wrong, registries));
        h.succeed();
    }
}
