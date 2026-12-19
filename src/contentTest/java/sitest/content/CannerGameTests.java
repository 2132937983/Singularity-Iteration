package sitest.content;

import com.miophas.singularity_iteration.common.machine.canner.CannerBlock;
import com.miophas.singularity_iteration.common.machine.canner.CannerBlockEntity;
import com.miophas.singularity_iteration.common.item.build.CFSprayerItem;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.420: what the canner makes. {@code golden/canner.txt} has one line for every combination of mode, items and fluids
 * below that changes something or uses energy: the slots, the tanks, the energy and the number of working ticks at the end.
 * When a change is wanted, read the differences, then write the file again ({@code SI_GOLDEN=write}).
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class CannerGameTests {
    private CannerGameTests() {}

    private static final String FILE = "golden/canner.txt";
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    private static final int INPUT = 0, OUTPUT = 1, MATERIAL = 2;

    private static Item item(String path) { return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("mio_icif", path)).orElseThrow(); }
    private static Fluid fluid(String path) { return BuiltInRegistries.FLUID.getOptional(ResourceLocation.fromNamespaceAndPath("mio_icif", path)).orElseThrow(); }

    private static String show(ItemStack s) {
        if (s.isEmpty()) return "-";
        String parts = s.getComponentsPatch().isEmpty() ? "" : s.getComponentsPatch().toString();
        return s.getCount() + " " + BuiltInRegistries.ITEM.getKey(s.getItem()).getPath() + parts;
    }

    private static String show(FluidStack f) {
        return f.isEmpty() ? "-" : f.getAmount() + " " + BuiltInRegistries.FLUID.getKey(f.getFluid()).getPath();
    }

    private static List<ItemStack> inputs() {
        return List.of(ItemStack.EMPTY, new ItemStack(Items.BUCKET, 2), new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.LAVA_BUCKET),
            new ItemStack(Items.MILK_BUCKET), new ItemStack(mio_icif_cells.CELL_EMPTY.get(), 3), new ItemStack(mio_icif_cells.CELL_WATER.get(), 2),
            new ItemStack(mio_icif_cells.CELL_COOLANT.get()), mio_icif_cells.createPartiallyFilledCell(Fluids.WATER, 300),
            mio_icif_cells.createPartiallyFilledCell(Fluids.LAVA, 400).copyWithCount(2), new ItemStack(item("normal/item_tin_empty_can"), 64),
            new ItemStack(item("normal/item_tin_empty_can"), 3), new ItemStack(Items.STONE, 4), new ItemStack(Items.POTION));
    }

    private static List<ItemStack> materials(GameTestHelper h) {
        var all = new ArrayList<ItemStack>(List.of(ItemStack.EMPTY, new ItemStack(Items.BREAD, 3), new ItemStack(Items.COOKED_BEEF), new ItemStack(Items.STICK, 2),
            new ItemStack(Items.LAPIS_LAZULI, 1), new ItemStack(Items.LAPIS_LAZULI, 20)));
        for (var holder : h.getLevel().getRecipeManager().getAllRecipesFor(mio_icif_ModRecipes.MIX.type()).stream()
                .sorted(Comparator.comparing(r -> r.id().toString())).toList()) {
            ItemStack[] any = holder.value().getMaterialIngredient().getItems();
            if (any.length > 0) { all.add(any[0].copyWithCount(1)); all.add(any[0].copyWithCount(Math.min(16, any[0].getMaxStackSize()))); }
        }
        ItemStack sprayer = new ItemStack(item("build/item_cf_sprayer")), nearlyFull = sprayer.copy();
        all.add(sprayer);
        ((CFSprayerItem) nearlyFull.getItem()).fillFluid(nearlyFull, new FluidStack(fluid("constructionfoam"), 7700));
        all.add(nearlyFull);
        return all;
    }

    /** One run of a fresh machine with power until it stands: its line, or null when nothing happened. */
    private static String run(GameTestHelper h, int mode, ItemStack input, ItemStack material, ItemStack output, FluidStack left, FluidStack right, boolean fast) {
        var pos = h.absolutePos(AT);
        var machine = new CannerBlockEntity(pos, mio_icif_blocks.CANNER_ELC.get().defaultBlockState());
        machine.setLevel(h.getLevel());
        machine.setMode(mode);
        var items = (MachineItemHandler) machine.getItemHandler();
        items.setStackInSlot(INPUT, input.copy());
        items.setStackInSlot(OUTPUT, output.copy());
        items.setStackInSlot(MATERIAL, material.copy());
        if (fast) for (int i = 0; i < 4; i++) items.setStackInSlot(4 + i, new ItemStack(item("upgrade/overclocker_upgrade"), 16));
        machine.getInputFluidTank().setFluid(left.copy());
        machine.getOutputFluidTank().setFluid(right.copy());
        long used = 0;
        int working = 0, quiet = 0, ticks = 0;
        for (; ticks < 900 && quiet < 4; ticks++) {
            machine.generateEnergy(Long.MAX_VALUE / 4, false);
            long before = machine.getEnergy();
            AbstractProcessingMachineBlockEntity.tick(h.getLevel(), pos, machine.getBlockState(), machine);
            long paid = before - machine.getEnergy();
            used += paid;
            if (machine.isWorking() || paid > 0) { working++; quiet = 0; } else quiet++;
        }
        machine.setRemoved();
        String end = show(items.getStackInSlot(INPUT)) + " + " + show(items.getStackInSlot(MATERIAL)) + " -> " + show(items.getStackInSlot(OUTPUT))
            + " | " + show(machine.getInputFluid()) + " -> " + show(machine.getOutputFluid());
        String start = show(input) + " + " + show(material) + " -> " + show(output) + " | " + show(left) + " -> " + show(right);
        return used == 0 && working == 0 && end.equals(start) ? null : end + " | " + used + " EU, " + working + " ticks, " + (ticks < 900 ? "stands" : "goes on");
    }

    private static Map<String, String> results(GameTestHelper h) {
        Map<String, String> all = new TreeMap<>();
        FluidStack none = FluidStack.EMPTY, half = new FluidStack(Fluids.WATER, 500), water = new FluidStack(Fluids.WATER, 2300), full = new FluidStack(Fluids.WATER, 8000),
            lava = new FluidStack(Fluids.LAVA, 3000), foam = new FluidStack(fluid("constructionfoam"), 2500), coolant = new FluidStack(fluid("coolant"), 7400);
        List<ItemStack> outputs = List.of(ItemStack.EMPTY, new ItemStack(Items.BUCKET, 15), new ItemStack(Items.BUCKET, 16), new ItemStack(Items.STONE),
            new ItemStack(item("normal/item_tin_filled_can"), 60), new ItemStack(item("normal/item_tin_filled_can"), 40), new ItemStack(mio_icif_cells.CELL_EMPTY.get(), 5), new ItemStack(mio_icif_cells.CELL_WATER.get(), 1));
        String[] modes = {"can", "empty", "fill", "mix"};
        for (int mode = 0; mode < 4; mode++) {
            boolean mixes = mode == 3;
            for (ItemStack input : inputs())
                for (ItemStack material : mode == 1 || mode == 2 ? List.of(ItemStack.EMPTY) : materials(h))
                    for (ItemStack output : mixes ? List.of(ItemStack.EMPTY, new ItemStack(Items.STONE)) : outputs)
                        for (FluidStack left : mode < 2 ? List.of(none) : List.of(none, half, water, full, lava, foam))
                            for (FluidStack right : mode == 0 || mode == 2 ? List.of(none) : List.of(none, full, coolant)) {
                                for (boolean fast : output.isEmpty() && right.isEmpty() ? new boolean[] {false, true} : new boolean[] {false}) {
                                String line = run(h, mode, input, material, output, left, right, fast);
                                if (line != null) all.put(modes[mode] + (fast ? " fast " : " ") + show(input) + " + " + show(material) + " -> " + show(output) + " | " + show(left) + " -> " + show(right), line);
                                }
                            }
        }
        // the written recipes (fuel rods, cells)
        for (var holder : h.getLevel().getRecipeManager().getAllRecipesFor(mio_icif_ModRecipes.CANNING.type())) {
            var recipe = holder.value();
            ItemStack can = recipe.getCanIngredient().getItems()[0], food = recipe.getFoodIngredient().getItems()[0], made = recipe.getResult();
            for (ItemStack output : List.of(ItemStack.EMPTY, made, made.copyWithCount(made.getMaxStackSize()), new ItemStack(Items.STONE)))
                for (boolean fast : new boolean[] {false, true}) {
                    String line = run(h, 0, can.copyWithCount(Math.min(3, can.getMaxStackSize())), food.copyWithCount(Math.min(2, food.getMaxStackSize())), output, none, none, fast);
                    all.put("recipe " + holder.id().getPath() + (fast ? " fast" : "") + " -> " + show(output), String.valueOf(line));
                }
        }
        return all;
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void everyModeMakesWhatItMade(GameTestHelper h) throws IOException {
        h.setBlock(AT, mio_icif_blocks.CANNER_ELC.get());
        Map<String, String> got = results(h), want = new LinkedHashMap<>();
        if ("write".equals(System.getenv("SI_GOLDEN"))) {
            var text = new StringBuilder();
            got.forEach((k, v) -> text.append(k).append("\n    ").append(v).append('\n'));
            Files.writeString(SaveFormatGameTests.source(FILE), text);
            h.fail("wrote " + got.size() + " lines; run the tests again without SI_GOLDEN");
        }
        try (var in = CannerGameTests.class.getResourceAsStream("/" + FILE)) {
            String[] lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n");
            for (int i = 0; i + 1 < lines.length; i += 2) want.put(lines[i], lines[i + 1].strip());
        }
        List<String> wrong = new ArrayList<>();
        want.forEach((k, v) -> { if (!v.equals(got.get(k))) wrong.add(k + " made " + v + ", now " + got.get(k)); });
        got.forEach((k, v) -> { if (!want.containsKey(k)) wrong.add(k + " made nothing, now " + v); });
        wrong.forEach(line -> System.out.println("[canner] " + line));
        h.assertTrue(wrong.isEmpty(), wrong.size() + " differences: " + wrong.subList(0, Math.min(5, wrong.size())));
        h.assertTrue(want.size() > 300, "only " + want.size() + " lines");
        h.succeed();
    }

    private static CannerBlockEntity placed(GameTestHelper h, int mode) {
        h.setBlock(AT, mio_icif_blocks.CANNER_ELC.get());
        CannerBlockEntity machine = h.getBlockEntity(AT);
        machine.setMode(mode);
        return machine;
    }

    /** A cell cannot keep the data of a fluid: the machine stands. It used to pay for the whole operation, make nothing, and start again for ever. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void noPowerForAnOperationThatCannotEnd(GameTestHelper h) {
        var machine = placed(h, 2);
        FluidStack odd = new FluidStack(Fluids.WATER, 2000);
        odd.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("odd"));
        machine.getInputFluidTank().setFluid(odd);
        ((MachineItemHandler) machine.getItemHandler()).setStackInSlot(INPUT, new ItemStack(mio_icif_cells.CELL_EMPTY.get()));
        machine.generateEnergy(800, false);
        long before = machine.getEnergy();
        h.runAfterDelay(260, () -> {
            h.assertTrue(machine.getEnergy() == before && !machine.isWorking(), "paid " + (before - machine.getEnergy()));
            h.succeed();
        });
    }

    private static ItemInteractionResult click(GameTestHelper h, Player player, boolean left) {
        var pos = h.absolutePos(AT);
        var state = h.getBlockState(AT);
        Direction side = state.getValue(CannerBlock.FACING).getClockWise();
        if (!left) side = side.getOpposite();
        return state.useItemOn(player.getMainHandItem(), h.getLevel(), player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), side, pos, false));
    }

    private static boolean has(Player player, Item item, int count) { return player.getInventory().countItem(item) == count; }

    /** A sneaking player fills and empties containers: the input tank on the left, the output tank on the right. */
    @GameTest(template = "empty")
    public static void handsMoveFluid(GameTestHelper h) {
        var machine = placed(h, 0);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        h.assertTrue(click(h, player, true) == ItemInteractionResult.SUCCESS && machine.getInputFluid().getAmount() == 1000 && has(player, Items.BUCKET, 1), "the bucket went in: " + show(machine.getInputFluid()));
        h.assertTrue(click(h, player, false) == ItemInteractionResult.FAIL && has(player, Items.BUCKET, 1), "the output tank is empty");
        h.assertTrue(click(h, player, true) == ItemInteractionResult.SUCCESS && machine.getInputFluid().isEmpty() && has(player, Items.WATER_BUCKET, 1), "the bucket came out");
        machine.getOutputFluidTank().setFluid(new FluidStack(Fluids.LAVA, 2500));
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(mio_icif_cells.CELL_EMPTY.get(), 5));
        h.assertTrue(click(h, player, false) == ItemInteractionResult.SUCCESS && machine.getOutputFluid().getAmount() == 500, "two cells of five: " + show(machine.getOutputFluid()));
        h.assertTrue(player.getMainHandItem().getCount() == 3, "three cells stay in the hand, not " + show(player.getMainHandItem()));
        int full = 0;
        for (ItemStack s : player.getInventory().items) if (mio_icif_cells.getCellFluid(s).getFluid() == Fluids.LAVA) full += s.getCount();
        h.assertTrue(full == 2, full + " cells of lava");
        machine.getInputFluidTank().setFluid(new FluidStack(Fluids.WATER, 8000));
        h.assertTrue(h.getBlockState(AT).getAnalogOutputSignal(h.getLevel(), h.absolutePos(AT)) == 7, "the comparator gives the fluid");
        h.succeed();
    }
}
