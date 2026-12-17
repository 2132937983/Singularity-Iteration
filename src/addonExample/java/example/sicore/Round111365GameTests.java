package example.sicore;

import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.event.EnergyGenerationEvent;
import com.miophas.singularity_iteration.core.api.event.EnergyTransferEvent;
import com.miophas.singularity_iteration.core.api.event.GeneratorStartEvent;
import com.miophas.singularity_iteration.core.api.event.GeneratorStopEvent;
import com.miophas.singularity_iteration.core.api.event.MachineUpgradeInsertEvent;
import com.miophas.singularity_iteration.core.api.event.MachineUpgradeRemoveEvent;
import com.miophas.singularity_iteration.core.api.event.MachineWorkCompleteEvent;
import com.miophas.singularity_iteration.core.api.event.MachineWorkStartEvent;
import com.miophas.singularity_iteration.core.api.heat.HUCapabilities;
import com.miophas.singularity_iteration.core.api.heat.HURegisterCapabilitiesEvent;
import com.miophas.singularity_iteration.core.api.kinetic.KUCapabilities;
import com.miophas.singularity_iteration.core.api.kinetic.KURegisterCapabilitiesEvent;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.ItemCapability;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.365 (structure review, group 2, batch 1): the API parts SI declares but never provides are deprecated, and the
 * deprecation must stay true. No SI block or item answers a deprecated capability; the keys SI does use stay current.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("removal")
public final class Round111365GameTests {
    private Round111365GameTests() {}

    private static final Set<String> USED_KEYS = Set.of("HEAT_STORAGE_BLOCK", "KINETIC_STORAGE_BLOCK", "ELECTRIC_ITEM");
    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    /** Every block of the mod, alone, on every side: no provider for a deprecated block capability. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void noBlockAnswersADeprecatedCapability(GameTestHelper h) {
        Map<String, BlockCapability<?, Direction>> caps = new LinkedHashMap<>();
        caps.put("EU_STORAGE_BLOCK", IMioIcifCapabilities.EU_STORAGE_BLOCK);
        caps.put("MACHINE_BLOCK", IMioIcifCapabilities.MACHINE_BLOCK);
        caps.put("GENERATOR_BLOCK", IMioIcifCapabilities.GENERATOR_BLOCK);
        caps.put("TRANSFORMER_BLOCK", IMioIcifCapabilities.TRANSFORMER_BLOCK);
        caps.put("PIPE_BLOCK", IMioIcifCapabilities.PIPE_BLOCK);
        caps.put("ENERGY_CONVERTER_BLOCK", IMioIcifCapabilities.ENERGY_CONVERTER_BLOCK);
        caps.put("HU storage", HUCapabilities.HeatStorage.BLOCK);
        caps.put("HU source", HUCapabilities.HeatSource.BLOCK);
        caps.put("HU conductor", HUCapabilities.HeatConductor.BLOCK);
        caps.put("KU storage", KUCapabilities.KineticStorage.BLOCK);
        caps.put("KU source", KUCapabilities.KineticSource.BLOCK);
        caps.put("KU conductor", KUCapabilities.KineticConductor.BLOCK);
        BlockPos at = new BlockPos(1, 2, 1);
        BlockPos abs = h.absolutePos(at);
        var level = h.getLevel();
        List<String> found = new ArrayList<>();
        int blocks = 0;
        for (ResourceLocation id : BuiltInRegistries.BLOCK.keySet()) {
            if (!id.getNamespace().equals("mio_icif") || !(BuiltInRegistries.BLOCK.get(id) instanceof EntityBlock)) continue;
            try {
                h.setBlock(at, BuiltInRegistries.BLOCK.get(id));
                if (level.getBlockEntity(abs) == null) continue;
                blocks++;
                for (var cap : caps.entrySet())
                    for (Direction side : SIDES)
                        if (level.getCapability(cap.getValue(), abs, side) != null) { found.add(id.getPath() + " " + cap.getKey()); break; }
            } catch (RuntimeException e) {
                found.add(id.getPath() + " threw " + e);
            } finally {
                h.setBlock(at, Blocks.AIR);
            }
        }
        h.assertTrue(blocks > 150, "only " + blocks + " blocks with a block entity were placed");
        h.assertTrue(found.isEmpty(), "deprecated capabilities answered: " + found);
        h.succeed();
    }

    /** Every item of the mod: no provider for a deprecated item capability. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void noItemAnswersADeprecatedCapability(GameTestHelper h) {
        Map<String, ItemCapability<?, Void>> caps = new LinkedHashMap<>();
        caps.put("EU_STORAGE_ITEM", IMioIcifCapabilities.EU_STORAGE_ITEM);
        caps.put("UPGRADE_ITEM", IMioIcifCapabilities.UPGRADE_ITEM);
        caps.put("REACTOR_COMPONENT", IMioIcifCapabilities.REACTOR_COMPONENT);
        caps.put("WEAPON_ITEM", IMioIcifCapabilities.WEAPON_ITEM);
        caps.put("SOLAR_HELMET_ITEM", IMioIcifCapabilities.SOLAR_HELMET_ITEM);
        caps.put("JETPACK_ITEM", IMioIcifCapabilities.JETPACK_ITEM);
        caps.put("FLUID_CELL_ITEM", IMioIcifCapabilities.FLUID_CELL_ITEM);
        caps.put("HU storage", HUCapabilities.HeatStorage.ITEM);
        caps.put("HU source", HUCapabilities.HeatSource.ITEM);
        caps.put("KU storage", KUCapabilities.KineticStorage.ITEM);
        caps.put("KU source", KUCapabilities.KineticSource.ITEM);
        List<String> found = new ArrayList<>();
        int items = 0;
        for (ResourceLocation id : BuiltInRegistries.ITEM.keySet()) {
            if (!id.getNamespace().equals("mio_icif")) continue;
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
            items++;
            for (var cap : caps.entrySet())
                if (stack.getCapability(cap.getValue()) != null) found.add(id.getPath() + " " + cap.getKey());
        }
        h.assertTrue(items > 300, "only " + items + " items");
        h.assertTrue(found.isEmpty(), "deprecated item capabilities answered: " + found);
        h.succeed();
    }

    /** The keys SI uses stay current; every other capability key is deprecated with its version. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void onlyTheUnusedCapabilityKeysAreDeprecated(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        int keys = 0;
        for (Field f : IMioIcifCapabilities.class.getFields()) {
            if (!Modifier.isStatic(f.getModifiers())) continue;
            if (!BlockCapability.class.isAssignableFrom(f.getType()) && !ItemCapability.class.isAssignableFrom(f.getType())) continue;
            keys++;
            Deprecated d = f.getAnnotation(Deprecated.class);
            boolean used = USED_KEYS.contains(f.getName());
            if (used && d != null) wrong.add(f.getName() + " is used by SI but deprecated");
            if (!used && (d == null || !d.since().equals("0.1.11.365") || !d.forRemoval()))
                wrong.add(f.getName() + " is unused but not deprecated for removal since 0.1.11.365");
        }
        h.assertTrue(keys == 16, "expected 16 capability keys, found " + keys);
        h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        h.succeed();
    }

    /** The events SI never posts are deprecated; the ones it posts are not. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void onlyTheUnpostedEventsAreDeprecated(GameTestHelper h) {
        for (Class<?> c : List.of(EnergyGenerationEvent.class, EnergyTransferEvent.class, GeneratorStartEvent.class,
                GeneratorStopEvent.class, MachineUpgradeInsertEvent.class, MachineUpgradeRemoveEvent.class,
                HUCapabilities.class, KUCapabilities.class, HURegisterCapabilitiesEvent.class, KURegisterCapabilitiesEvent.class)) {
            Deprecated d = c.getAnnotation(Deprecated.class);
            h.assertTrue(d != null && d.since().equals("0.1.11.365") && d.forRemoval(), c.getSimpleName() + " is not deprecated since 0.1.11.365");
        }
        for (Class<?> c : List.of(MachineWorkStartEvent.class, MachineWorkCompleteEvent.class))
            h.assertTrue(c.getAnnotation(Deprecated.class) == null, c.getSimpleName() + " is posted but deprecated");
        h.succeed();
    }
}
