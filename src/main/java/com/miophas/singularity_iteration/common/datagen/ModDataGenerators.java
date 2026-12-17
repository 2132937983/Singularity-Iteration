package com.miophas.singularity_iteration.common.datagen;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.nio.file.Path;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/**
 * 0.1.11.380 (architecture audit P4): the generated resources. {@code ./gradlew runData} writes them to
 * {@code src/generated/resources}, which is committed; {@code checkGeneratedResources} (part of {@code verifyAll}) fails
 * when the committed files are not what the generators make now. Only files that follow from a rule are generated: recipes,
 * tags, languages and shaped models stay hand-written. This package is not in the released JAR.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class ModDataGenerators {
    private ModDataGenerators() {}

    @SubscribeEvent
    public static void gather(GatherDataEvent event) {
        Path data = ModList.get().getModFileById(Singularity_Iteration.MOD_ID).getFile().findResource("data");
        var generator = event.getGenerator();
        generator.addProvider(event.includeServer(), new RecipeUnlockProvider(generator.getPackOutput(), data));
        generator.addProvider(event.includeServer(), new BlockLootProvider(generator.getPackOutput(), event.getLookupProvider(), event.getExistingFileHelper()));
        generator.addProvider(event.includeClient(), new SimpleModelProvider(generator.getPackOutput(), event.getExistingFileHelper()));
    }
}
