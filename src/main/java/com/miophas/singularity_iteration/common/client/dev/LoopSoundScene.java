package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Scene "loop_sounds", 0.1.11.412 (development only, not in the JAR): a burning generator hums, the Blocks volume goes to 0
 * and back, and the hum has to come back. Needs a computer with a sound device; the result is three "[loop_sounds]" log lines.
 */
final class LoopSoundScene {
    private LoopSoundScene() {}

    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/loop-sounds");

    static void run() {
        CaptureDirector.client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        CaptureDirector.server(40, sp -> {
            BlockPos at = sp.blockPosition().north(3);
            sp.serverLevel().setBlock(at, mio_icif_blocks.THERMAL_GENERATOR.get().defaultBlockState(), 3);
            ((Container) sp.serverLevel().getBlockEntity(at)).setItem(0, new ItemStack(Items.COAL_BLOCK, 64));
        });
        volume(60, 0.2);
        report(80, "before");
        volume(1, 0);
        report(40, "volume 0");
        volume(1, 0.2);
        report(60, "volume back");
        CaptureDirector.client(5, () -> Minecraft.getInstance().stop());
    }

    private static void volume(int wait, double value) {
        CaptureDirector.client(wait, () -> {
            var options = Minecraft.getInstance().options;
            options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.2);
            options.getSoundSourceOptionInstance(SoundSource.BLOCKS).set(value);
        });
    }

    private static void report(int wait, String when) {
        CaptureDirector.client(wait, () -> {
            try {
                var field = MachineSoundManager.class.getDeclaredField("PLAYING");
                field.setAccessible(true);
                var loops = ((Map<?, ?>) field.get(null)).values();
                var channels = Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel;
                long heard = loops.stream().filter(loop -> channels.containsKey((TickableSoundInstance) loop)).count();
                LOG.info("[loop_sounds] {}: {} loops, {} heard", when, loops.size(), heard);
            } catch (ReflectiveOperationException e) {
                LOG.error("[loop_sounds]", e);
            }
        });
    }
}
