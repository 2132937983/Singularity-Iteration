package sitest.content;

import com.google.gson.JsonObject;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_turbo_kinetic_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_twin_turbo_kinetic_generator;
import com.miophas.singularity_iteration.common.energy.GeneratorOutput;
import com.miophas.singularity_iteration.common.menu.tool.MeterHudPacket;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.DoubleSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.412 (architecture audit 2): places where one of several copies did something else than the others. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class DriftedCopyGameTests {
    private DriftedCopyGameTests() {}

    /** Every recipe type that has an energy per tick reads it in both spellings. */
    @GameTest(template = "empty", timeoutTicks = 100)
    @SuppressWarnings("unchecked")
    public static void recipesReadBothSpellingsOfTheEnergy(GameTestHelper h) {
        var ops = h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        List<String> wrong = new ArrayList<>();
        var types = new TreeSet<String>();
        for (var holder : h.getLevel().getRecipeManager().getRecipes()) {
            if (!holder.id().getNamespace().equals("mio_icif")) continue;
            var serializer = holder.value().getSerializer();
            var codec = ((MapCodec<Recipe<?>>) serializer.codec()).codec();
            var written = codec.encodeStart(ops, holder.value()).result();
            if (written.isEmpty()) continue;
            JsonObject json = written.get().getAsJsonObject();
            String has = json.has("energypertick") ? "energypertick" : json.has("energyPerTick") ? "energyPerTick" : null;
            if (has == null) continue;
            types.add(String.valueOf(BuiltInRegistries.RECIPE_SERIALIZER.getKey(serializer)));
            JsonObject other = json.deepCopy();
            other.addProperty(has.equals("energypertick") ? "energyPerTick" : "energypertick", other.remove(has).getAsInt());
            JsonObject back = codec.encodeStart(ops, codec.parse(ops, other).getOrThrow()).getOrThrow().getAsJsonObject();
            if (!back.equals(json)) wrong.add(holder.id() + ": " + back);
        }
        h.assertTrue(wrong.isEmpty(), wrong.size() + ": " + wrong.subList(0, Math.min(5, wrong.size())));
        h.assertTrue(types.size() >= 4, "only seen in " + types);
        h.succeed();
    }

    /** The meter answers again after a change to a world with an earlier clock. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theMeterAnswersInAYoungerWorld(GameTestHelper h) {
        h.assertTrue(!MeterHudPacket.tooSoon(null, 5) && MeterHudPacket.tooSoon(100L, 104) && !MeterHudPacket.tooSoon(100L, 108), "the interval");
        h.assertFalse(MeterHudPacket.tooSoon(720_000L, 40), "refused until the new world is as old as the last one");
        h.succeed();
    }

    /** The screens of the turbo generators show the configured output, as they give it. */
    @GameTest(template = "empty", timeoutTicks = 20)
    @SuppressWarnings("unchecked")
    public static void turboGeneratorsShowTheConfiguredOutput(GameTestHelper h) throws ReflectiveOperationException {
        var field = GeneratorOutput.class.getDeclaredField("values");
        field.setAccessible(true);
        var values = (Map<String, ModConfigSpec.DoubleValue>) field.get(null);
        BlockPos at = new BlockPos(1, 2, 1);
        for (String id : new String[] {"turbo_kinetic_generator", "twin_turbo_kinetic_generator"}) {
            h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "generator/block_" + id)));
            DoubleSupplier shown = h.getBlockEntity(at) instanceof mio_icif_turbo_kinetic_generator t
                ? t::getEuPerKu : ((mio_icif_twin_turbo_kinetic_generator) h.getBlockEntity(at))::getEuPerKu;
            double stock = shown.getAsDouble(), before = values.get(id).get();
            try {
                values.get(id).set(before * 2);
                h.assertTrue(stock > 0 && Math.abs(shown.getAsDouble() - stock * 2) < 1e-9, id + " shows " + shown.getAsDouble() + ", not " + stock * 2);
            } finally {
                values.get(id).set(before);
            }
        }
        h.succeed();
    }
}
