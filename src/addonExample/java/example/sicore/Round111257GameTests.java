package example.sicore;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.257: the body of the advanced miner (MN2, variant b): its cradle comes up and folds round the core; all parts are there. */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111257GameTests {
    private Round111257GameTests() {}

    private static Object call(Object target, String name, Object... args) {
        for (var method : target.getClass().getMethods())
            if (method.getName().equals(name) && method.getParameterCount() == args.length)
                try {
                    return method.invoke(target, args);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(name, e);
                }
        throw new AssertionError("no method " + name);
    }

    private static float f(Object target, String name) { return (float) call(target, name); }

    private static Object core() {
        try {
            return Round33GameTests.common("machine.MinerCore").getConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** The arms are up before the core is large, and the core is small before they fold, whatever happens above the machine. */
    @GameTest(batch = "round111257_rules", template = "empty", timeoutTicks = 20)
    public static void theArmsAndTheCoreDoNotTouch(GameTestHelper h) {
        for (int free = 0; free <= 2; free++) {
            Object core = core();
            call(core, "step", 5.0, free);
            h.assertTrue(f(core, "cradle") == (free == 2 ? 1 : 0), "seen for the first time with " + free + " free blocks: " + f(core, "cradle"));
        }
        Object core = core();
        double now = 5;
        call(core, "step", now, 0);
        int[][] above = {{2, 60}, {1, 60}, {2, 15}, {0, 60}, {2, 60}, {0, 8}, {2, 60}, {1, 6}, {2, 60}};
        for (int[] part : above) {
            for (int i = 0; i < part[1]; i++) {
                now += 0.03;
                call(core, "step", now, part[0]);
                float cradle = f(core, "cradle"), size = f(core, "size");
                h.assertTrue(cradle >= 0 && cradle <= 1 && (cradle == 1 || size <= 0.7501F), "the cradle is at " + cradle + " with a core of " + size);
            }
            if (part[1] == 60) h.assertTrue(f(core, "cradle") == (part[0] == 2 ? 1 : 0) && f(core, "size") == (part[0] == 2 ? 1 : part[0] == 1 ? 0.75F : 0),
                "after 1.8 s with " + part[0] + " free blocks: " + f(core, "cradle") + ", " + f(core, "size"));
        }
        h.succeed();
    }

    private static void textures(GameTestHelper h, String where, JsonElement element) {
        if (!element.isJsonObject()) return;
        JsonObject object = element.getAsJsonObject();
        if (object.has("textures") && object.get("textures").isJsonObject())
            for (var texture : object.getAsJsonObject("textures").entrySet()) {
                String ref = texture.getValue().getAsString();
                if (!ref.startsWith("mio_icif:")) continue;
                String path = "/assets/mio_icif/textures/" + ref.substring(9) + ".png";
                h.assertTrue(Round33GameTests.common("machine.MinerCore").getResource(path) != null, where + ": no " + path);
            }
        for (var entry : object.entrySet()) textures(h, where, entry.getValue());
    }

    private static Map<String, String> shape(JsonObject model) {
        Map<String, String> out = new TreeMap<>();
        for (JsonElement e : model.getAsJsonArray("elements")) {
            JsonObject o = e.getAsJsonObject();
            out.put(o.get("name").getAsString(), o.get("from") + " " + o.get("to") + " " + o.get("rotation") + " " + o.getAsJsonObject("faces").keySet());
        }
        return out;
    }

    /** All parts with their textures; both bodies have the same shape and no hole; the rings do not glow (their light has the colour of the state). */
    @GameTest(batch = "round111257_models", template = "empty", timeoutTicks = 20)
    public static void thePartsAreThere(GameTestHelper h) {
        String models = "/assets/mio_icif/models/";
        for (String part : new String[]{"cradle_lower", "cradle_upper", "cradle_folded", "lights_raised", "lights_folded", "lights_item", "ring_outer", "ring_middle", "ring_inner"}) {
            JsonObject json = Round111231GameTests.json(models + "block/producer/advanced_miner/" + part + ".json");
            textures(h, part, json);
            if (part.startsWith("ring")) h.assertTrue(json.getAsJsonArray("elements").size() == 16 && !json.toString().contains("block_light"), part + " has other pieces, or glows");
        }
        JsonObject off = Round111231GameTests.json(models + "block/producer/block_advanced_miner_elc.json"), on = Round111231GameTests.json(models + "block/producer/block_advanced_miner_elc_on.json");
        for (JsonObject body : new JsonObject[]{off, on}) {
            textures(h, "body", body);
            h.assertTrue("minecraft:block/block".equals(body.get("parent").getAsString()), "the body cannot be held");
            for (JsonElement e : body.getAsJsonArray("elements")) {
                JsonObject o = e.getAsJsonObject();
                h.assertTrue(o.getAsJsonArray("to").get(1).getAsDouble() <= 12, o.get("name") + " reaches into the cradle");
                if (o.get("name").getAsString().equals("base_plinth")) h.assertTrue(o.getAsJsonObject("faces").has("up"), "the front edge of the base is open");
            }
        }
        h.assertTrue(shape(off).equals(shape(on)), "the two bodies differ: " + shape(off) + " and " + shape(on));
        h.assertTrue(!off.toString().contains("block_light") && on.toString().contains("block_light"), "only the working body glows");
        textures(h, "item", Round111231GameTests.json(models + "item/producer/block_advanced_miner_elc.json"));
        h.assertTrue(Round33GameTests.common("machine.MinerCore").getResource("/assets/mio_icif/textures/block/producer/block_adv_miner_elc.png") == null, "the old texture is still there");
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_advanced_miner_elc"));
        h.assertTrue(!block.defaultBlockState().getOcclusionShape(h.getLevel(), h.absolutePos(BlockPos.ZERO)).equals(net.minecraft.world.phys.shapes.Shapes.block()),
            "the machine hides the blocks beside it");
        h.succeed();
    }
}
