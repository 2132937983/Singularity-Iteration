package example.sicore;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import java.lang.reflect.InvocationTargetException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** 0.1.11.254 (miner overhaul K4): how the derrick moves, what the server tells the client for it, and its models. */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111254GameTests {
    private Round111254GameTests() {}

    private static Object call(Object target, String name, Object... args) { return ArmoryServiceGameTests.call(target, name, args); }
    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)); }
    private static ItemStack item(String path, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)), count);
    }

    private static ItemStack charged(String path) {
        ItemStack tool = item(path, 1);
        var api = MioIcifAPI.instance().getItemAPI();
        for (int i = 0; i < 10_000 && api.getElectricToolStored(tool) < api.getElectricToolMaxEnergy(tool); i++)
            if (api.chargeElectricTool(tool, 1_000_000, false) <= 0) break;
        return tool;
    }

    private static Object rig() {
        try {
            return Round33GameTests.common("machine.MinerRig").getConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** What the server would send, through its tag. */
    private static void see(Object rig, int drill, boolean working, boolean retracting, boolean pipes, int tip, int layerTicks, int ores) {
        CompoundTag tag = new CompoundTag();
        tag.putByte("drill", (byte) drill);
        tag.putBoolean("work", working);
        tag.putBoolean("retract", retracting);
        tag.putBoolean("pipes", pipes);
        tag.putInt("tip", tip);
        tag.putInt("layer", layerTicks);
        tag.putInt("speed", 40);
        tag.putInt("ores", ores);
        tag.putInt("ore", Block.getId(Blocks.IRON_ORE.defaultBlockState()));
        try {
            Class<?> view = Round33GameTests.common("machine.MinerRig$View");
            rig.getClass().getMethod("see", view).invoke(rig, view.getMethod("load", CompoundTag.class).invoke(null, tag));
        } catch (InvocationTargetException e) {
            throw new AssertionError(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void step(Object rig, double seconds, boolean free) {
        try {
            for (double t = 0; t < seconds - 1e-6; t += 0.05) rig.getClass().getMethod("step", double.class, boolean.class).invoke(rig, 0.05, free);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static float f(Object rig, String name) { return (float) call(rig, name); }
    private static boolean b(Object rig, String name) { return (boolean) call(rig, name); }

    /** Down with the drilling, up when the next pipe comes, which rises at the door and goes to the middle, then down onto it. */
    @GameTest(batch = "round111254_motion", template = "empty", timeoutTicks = 20)
    public static void theDriveFollowsThePipes(GameTestHelper h) {
        Object rig = rig();
        see(rig, 3, true, false, true, 50, 100, 0);
        step(rig, 0.05, true);
        h.assertTrue(f(rig, "raised") == 1 && !b(rig, "changing"), "at first the derrick is up at once, without a pipe change");
        float high = f(rig, "drive");
        step(rig, 2, true);
        h.assertTrue(f(rig, "drive") < high && f(rig, "spinSpeed") > 100, "it goes down and turns: " + f(rig, "drive") + ", " + f(rig, "spinSpeed"));
        step(rig, 6, true);
        h.assertTrue(f(rig, "drive") == 20, "at the end of the pipe: " + f(rig, "drive"));
        // a pipe down in the world: 5 s a layer, so the change takes 1.67 s
        see(rig, 3, true, false, true, 49, 100, 0);
        float top = 0, last = -1;
        boolean outside = false;
        for (int i = 0; i < 32; i++) {
            step(rig, 0.05, true);
            h.assertTrue(b(rig, "changing"), "the change ends too early: " + i);
            top = Math.max(top, f(rig, "drive"));
            float incoming = f(rig, "incoming");
            if (b(rig, "hasPipe")) {
                h.assertTrue(incoming >= last, "the new pipe goes back: " + last + " -> " + incoming);
                last = incoming;
                outside |= incoming < 0.4F;
                h.assertTrue(f(rig, "pipeBottom") == 20 && f(rig, "drive") >= 36, "the pipe " + f(rig, "pipeBottom") + " meets the drive " + f(rig, "drive"));
            }
            h.assertTrue(f(rig, "stubTop") <= 21 && (i < 10 || f(rig, "stubTop") == 20), "the pipe in the chuck moves: " + f(rig, "stubTop"));
        }
        h.assertTrue(top == 38 && outside, "the drive opens to " + top + ", seen at the door: " + outside);
        step(rig, 0.3, true);
        h.assertTrue(!b(rig, "changing") && f(rig, "drive") > 34 && f(rig, "incoming") == 1, "on the new pipe: " + f(rig, "drive"));
        // without power it keeps its place and stops turning
        see(rig, 3, false, false, true, 49, 100, 0);
        float still = f(rig, "drive");
        step(rig, 2, true);
        h.assertTrue(f(rig, "drive") == still && f(rig, "spinSpeed") == 0, "it moves without working");
        // something above: folded, and up again
        step(rig, 1.5, false);
        h.assertTrue(f(rig, "raised") == 0, "not folded: " + f(rig, "raised"));
        step(rig, 0.4, true);
        h.assertTrue(f(rig, "raised") > 0 && f(rig, "raised") < 1, "it does not go up step by step: " + f(rig, "raised"));
        step(rig, 1, true);
        h.assertTrue(f(rig, "raised") == 1, "not up again: " + f(rig, "raised"));
        h.succeed();
    }

    /** Layers faster than a pipe change, a laser, pulling the pipes up, ores on their way, and an old or broken view. */
    @GameTest(batch = "round111254_cases", template = "empty", timeoutTicks = 20)
    public static void theDerrickCopesWithAllMachines(GameTestHelper h) {
        Object rig = rig();
        see(rig, 4, true, false, true, 50, 60, 0);
        step(rig, 1, true);
        h.assertTrue(b(rig, "beam") && !b(rig, "hasPipe") && f(rig, "stubTop") == 0 && f(rig, "spinSpeed") == 0, "a laser turns or has a pipe");
        float hang = f(rig, "drive");
        step(rig, 1, true);
        h.assertTrue(f(rig, "drive") == hang, "the head of a laser moves while it mines");
        see(rig, 4, true, false, true, 49, 60, 0);
        step(rig, 0.1, true);
        h.assertTrue(!b(rig, "beam"), "the beam stays on during the change");
        step(rig, 2, true);
        h.assertTrue(b(rig, "beam"), "the beam does not come back");

        Object quick = rig();
        see(quick, 1, true, false, true, 100, 2, 0);
        for (int tip = 99; tip > 40; tip--) {
            see(quick, 1, true, false, true, tip, 2, 0);
            step(quick, 0.1, true);
            float drive = f(quick, "drive");
            h.assertTrue(drive >= 20 && drive <= 38, "out of the derrick: " + drive);
        }
        step(quick, 1, true);
        h.assertTrue(!b(quick, "changing"), "still changing pipes of long ago");

        see(quick, 1, true, false, true, 40, 40, 5);
        int flying = 0;
        step(quick, 0.5, true);
        for (int i = 0; i < (int) call(quick, "flightCount"); i++) if (!Float.isNaN((float) call(quick, "flight", i))) flying++;
        h.assertTrue(flying == 3, flying + " ores on their way, at most 3 for each message");
        step(quick, 2, true);
        for (int i = 0; i < (int) call(quick, "flightCount"); i++) h.assertTrue(Float.isNaN((float) call(quick, "flight", i)), "an ore that does not arrive");

        see(quick, 1, false, true, true, 45, 40, 5);
        for (int i = 0; i < 40; i++) {
            step(quick, 0.05, true);
            h.assertTrue(f(quick, "drive") >= 20 && f(quick, "drive") <= 36 && !b(quick, "changing"), "pulling up: " + f(quick, "drive"));
        }
        h.assertTrue(f(quick, "spinSpeed") < 0, "pulling up turns backwards: " + f(quick, "spinSpeed"));
        see(quick, 99, true, false, false, Integer.MIN_VALUE, -5, -7);
        step(quick, 1, true);
        h.assertTrue((int) call(call(quick, "view"), "drill") == 4 && (int) call(call(quick, "view"), "layerTicks") == 0, "a broken view is not corrected");
        h.succeed();
    }

    /** The update tag tells the drill, the work, the tip and the ores; a save has nothing of it. */
    @GameTest(batch = "round111254_sync", template = "reactor_loop", timeoutTicks = 400)
    public static void theServerTellsWhatTheMinerDoes(GameTestHelper h) {
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) for (int y = 1; y <= 4; y++) h.setBlock(x, y, z, y == 1 ? Blocks.BEDROCK : Blocks.STONE);
        h.setBlock(2, 4, 3, Blocks.IRON_ORE);
        h.setBlock(6, 4, 5, Blocks.GOLD_ORE);
        BlockPos at = new BlockPos(4, 5, 4);
        h.setBlock(at, block("producer/block_miner_elc"));
        BlockEntity miner = h.getBlockEntity(at);
        var registries = h.getLevel().registryAccess();
        CompoundTag idle = miner.getUpdateTag(registries).getCompound("scex_rig");
        h.assertTrue(idle.getByte("drill") == 0 && !idle.getBoolean("work") && !idle.getBoolean("pipes"), "an empty machine: " + idle);
        var slots = (IItemHandler) call(miner, "getItemHandler");
        for (var put : new Object[][]{{18, item("produce/block_mining_pipe", 16)}, {19, charged("item_tool_od_scanner")}, {17, charged("item_tool_diamond_driller")}})
            h.assertTrue(slots.insertItem((int) put[0], (ItemStack) put[1], false).isEmpty(), "slot " + put[0]);
        var energy = ((AbstractEnergyBlockEntity) miner).getEnergyStorageInternal();
        h.onEachTick(() -> energy.setStored(energy.getCapacity()));
        boolean[] worked = {false};
        h.onEachTick(() -> {
            CompoundTag view = miner.getUpdateTag(registries).getCompound("scex_rig");
            worked[0] |= view.getBoolean("work") && view.getBoolean("pipes") && view.getByte("drill") == 2;
        });
        h.succeedWhen(() -> {
            CompoundTag view = miner.getUpdateTag(registries).getCompound("scex_rig");
            h.assertTrue(!view.getBoolean("work") && view.getInt("ores") == 2, "at the end: " + view);
            h.assertTrue(worked[0], "never seen at work");
            h.assertTrue(view.getInt("tip") == h.absolutePos(new BlockPos(4, 2, 4)).getY() && view.getInt("layer") > 0, "the tip or the time of a layer: " + view);
            Block ore = Block.stateById(view.getInt("ore")).getBlock();
            h.assertTrue(ore == Blocks.IRON_ORE || ore == Blocks.GOLD_ORE, "the last ore: " + ore);
            h.assertTrue(!miner.saveWithFullMetadata(registries).contains("scex_rig"), "the view is in the save");
            var tip = h.getBlockState(new BlockPos(4, 2, 4));
            h.assertTrue(tip.is(block("produce/block_mining_tip")) && !tip.canOcclude(), "the tip hides the blocks beside it: " + tip);
        });
    }

    private static void textures(GameTestHelper h, String where, JsonElement element) {
        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            if (object.has("textures") && object.get("textures").isJsonObject())
                for (var texture : object.getAsJsonObject("textures").entrySet()) {
                    String ref = texture.getValue().getAsString();
                    if (!ref.startsWith("mio_icif:")) continue;
                    String path = "/assets/mio_icif/textures/" + ref.substring(9) + ".png";
                    h.assertTrue(Round33GameTests.class.getResource(path) != null || Round33GameTests.common("machine.MinerRig").getResource(path) != null, where + ": no " + path);
                }
            for (var entry : object.entrySet()) textures(h, where, entry.getValue());
        }
    }

    /** All parts are there with their textures; the machine and the tip can be held; the body stays in its 12 of 16. */
    @GameTest(batch = "round111254_models", template = "empty", timeoutTicks = 20)
    public static void thePartsAreThere(GameTestHelper h) {
        String models = "/assets/mio_icif/models/";
        for (String part : new String[]{"mast_lower", "mast_upper", "mast_folded", "top_drive", "top_drive_diamond", "top_drive_iridium", "laser_head",
            "chuck", "pipe_joint", "flywheel", "bit", "bit_diamond", "bit_iridium"})
            textures(h, part, Round111231GameTests.json(models + "block/producer/miner/" + part + ".json"));
        for (String body : new String[]{"block_miner_elc", "block_miner_elc_on"}) {
            JsonObject json = Round111231GameTests.json(models + "block/producer/" + body + ".json");
            textures(h, body, json);
            h.assertTrue("minecraft:block/block".equals(json.get("parent").getAsString()), body + " cannot be held");
            for (JsonElement e : json.getAsJsonArray("elements"))
                h.assertTrue(e.getAsJsonObject().getAsJsonArray("to").get(1).getAsDouble() <= 12, body + " reaches into the derrick");
        }
        for (String held : new String[]{"producer/block_miner_elc", "produce/block_mining_tip"})
            textures(h, held, Round111231GameTests.json(models + "item/" + held + ".json"));
        h.assertTrue(!block("producer/block_miner_elc").defaultBlockState().getOcclusionShape(h.getLevel(), h.absolutePos(BlockPos.ZERO)).equals(
            net.minecraft.world.phys.shapes.Shapes.block()), "the miner hides the blocks beside it");
        h.succeed();
    }
}
