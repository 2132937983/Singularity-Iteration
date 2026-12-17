package sitest.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.382 (architecture audit P4, batch 3): the model files, generated and hand-written, as the client will look them
 * up. A server cannot load models, so this reads the files: a gap would be a purple-black cube in the game.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class ModelFilesGameTests {
    private ModelFilesGameTests() {}

    private static final String MOD = "mio_icif";

    private static Path asset(String path) {
        return ModList.get().getModFileById(MOD).getFile().findResource("assets", MOD, path);
    }

    private static JsonObject json(String path) {
        Path file = asset(path);
        if (!Files.exists(file)) return null;
        try {
            return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        } catch (IOException e) {
            throw new AssertionError(path, e);
        }
    }

    /** Every state of every block is covered by exactly one variant (or its file is a multipart one). */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void everyBlockStateHasOneModel(GameTestHelper h) {
        Set<String> wrong = new TreeSet<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(MOD)) continue;
            JsonObject file = json("blockstates/" + id.getPath() + ".json");
            if (file == null) { wrong.add(id.getPath() + ": no file"); continue; }
            if (file.has("multipart")) continue;
            Set<String> keys = file.getAsJsonObject("variants").keySet();
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                long fits = keys.stream().filter(k -> fits(state, k)).count();
                if (fits != 1) { wrong.add(id.getPath() + ": " + fits + " variants for " + state.getValues()); break; }
            }
        }
        h.assertTrue(wrong.isEmpty(), wrong.size() + " blocks: " + wrong);
        h.succeed();
    }

    private static boolean fits(BlockState state, String key) {
        if (key.isEmpty()) return true;
        for (String part : key.split(",")) {
            String[] pair = part.split("=");
            Property<?> property = state.getBlock().getStateDefinition().getProperty(pair[0]);
            if (property == null || !name(state, property).equals(pair[1])) return false;
        }
        return true;
    }

    private static <T extends Comparable<T>> String name(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    /** Every item has a model, and every model and texture of the mod they and the blocks lead to is there. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void everyModelAndTextureExists(GameTestHelper h) {
        Set<String> wrong = new TreeSet<>();
        ArrayDeque<String> todo = new ArrayDeque<>();
        Set<String> seen = new HashSet<>();
        for (ResourceLocation id : BuiltInRegistries.ITEM.keySet())
            if (id.getNamespace().equals(MOD)) add("models/item/" + id.getPath() + ".json", todo, seen);
        for (ResourceLocation id : BuiltInRegistries.BLOCK.keySet())
            if (id.getNamespace().equals(MOD)) add("blockstates/" + id.getPath() + ".json", todo, seen);
        int files = 0;
        while (!todo.isEmpty()) {
            String path = todo.pop();
            JsonObject file = json(path);
            if (file == null) { wrong.add("missing " + path); continue; }
            files++;
            scan(path, file, todo, seen, wrong);
        }
        h.assertTrue(files > 1500, "read " + files + " files");
        h.assertTrue(wrong.isEmpty(), wrong.size() + " files: " + wrong.stream().limit(20).toList());
        h.succeed();
    }

    private static void add(String path, ArrayDeque<String> todo, Set<String> seen) {
        if (seen.add(path)) todo.add(path);
    }

    private static void scan(String from, JsonElement element, ArrayDeque<String> todo, Set<String> seen, Set<String> wrong) {
        if (element.isJsonArray()) element.getAsJsonArray().forEach(e -> scan(from, e, todo, seen, wrong));
        if (!element.isJsonObject()) return;
        for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
            JsonElement value = entry.getValue();
            boolean text = value.isJsonPrimitive() && value.getAsJsonPrimitive().isString();
            if (text && (entry.getKey().equals("parent") || entry.getKey().equals("model")) && value.getAsString().startsWith(MOD + ":")) {
                add("models/" + value.getAsString().substring(MOD.length() + 1) + ".json", todo, seen);
            } else if (entry.getKey().equals("textures") && value.isJsonObject()) {
                for (JsonElement texture : value.getAsJsonObject().asMap().values()) {
                    String name = texture.getAsString();
                    if (name.startsWith(MOD + ":") && !Files.exists(asset("textures/" + name.substring(MOD.length() + 1) + ".png")))
                        wrong.add(from + " -> missing texture " + name);
                }
            } else {
                scan(from, value, todo, seen, wrong);
            }
        }
    }
}
