// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 0.1.11.419 (development only): a capture client that cannot leave its world says why and ends itself, so that no frozen
 * window stays behind. Thirty seconds after the server began to stop, the log has what each level still waits for and the
 * stacks of the main threads ("[exit-watch]"), and the process ends with code 3.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
final class ExitWatch {
    private ExitWatch() {}

    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/exit-watch");
    private static final int SECONDS = 30;

    @SubscribeEvent
    static void stopping(ServerStoppingEvent event) {
        if (System.getProperty("si.capture.scene") == null) return;
        MinecraftServer server = event.getServer();
        LOG.info("[exit-watch] the server stops, {} chunks are being generated", generating(server));
        Thread watch = new Thread(() -> watch(server), "SI exit watch");
        watch.setDaemon(true);
        watch.start();
    }

    private static void watch(MinecraftServer server) {
        try {
            long end = System.nanoTime() + SECONDS * 1_000_000_000L;
            var callers = new HashMap<String, Integer>();
            while (System.nanoTime() < end) {
                if (server.isShutdown()) return;
                sample(server.getRunningThread(), callers);
                Thread.sleep(callers.isEmpty() || System.nanoTime() < end - 25_000_000_000L ? 1 : 200);
            }
            LOG.error("[exit-watch] the server is still stopping after {} s, {} chunks are being generated", SECONDS, generating(server));
            for (ServerLevel level : server.getAllLevels()) {
                ChunkMap map = level.getChunkSource().chunkMap;
                LOG.error("[exit-watch] {}: hasWork {}, light {}, tickets {}", level.dimension().location(), map.hasWork(),
                    level.getLightEngine().hasLightWork(), read(map.getDistanceManager(), "tickets"));
                for (String name : new String[]{"updatingChunkMap", "pendingUnloads", "toDrop", "unloadQueue", "pendingGenerationTasks"})
                    LOG.error("[exit-watch]   {}: {}", name, read(map, name));
            }
            callers.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(6)
                .forEach(e -> LOG.error("[exit-watch] chunk asked for in {} samples by{}", e.getValue(), e.getKey()));
            for (var info : ManagementFactory.getThreadMXBean().dumpAllThreads(true, true, 60)) {
                String name = info.getThreadName();
                if (!name.equals("Server thread") && !name.equals("Render thread") && !name.startsWith("Worker-Main")) continue;
                var text = new StringBuilder(name).append(' ').append(info.getThreadState()).append(' ').append(info.getLockName());
                for (var frame : info.getStackTrace()) text.append("\n    at ").append(frame);
                LOG.error("[exit-watch] {}", text);
            }
        } catch (Throwable e) {
            LOG.error("[exit-watch]", e);
        }
        Runtime.getRuntime().halt(3);
    }

    /** Who asks for a chunk while the server unloads them: the stack from the call of getChunk outwards. */
    private static void sample(Thread thread, Map<String, Integer> callers) {
        var stack = thread.getStackTrace();
        for (int k = stack.length - 1; k >= 0; k--) {
            if (!stack[k].getMethodName().startsWith("getChunk") || !stack[k].getClassName().endsWith("ServerChunkCache")) continue;
            var text = new StringBuilder();
            for (int n = k; n < Math.min(stack.length, k + 22); n++) text.append("\n    at ").append(stack[n]);
            callers.merge(text.toString(), 1, Integer::sum);
            return;
        }
    }

    /** The chunks of all levels that a generation task still holds: such a chunk cannot be unloaded. */
    static int generating(MinecraftServer server) {
        int busy = 0;
        for (ServerLevel level : server.getAllLevels()) {
            try {
                Field field = ChunkMap.class.getDeclaredField("visibleChunkMap");
                field.setAccessible(true);
                for (Object holder : ((Map<?, ?>) field.get(level.getChunkSource().chunkMap)).values())
                    if (((ChunkHolder) holder).getGenerationRefCount() != 0) busy++;
            } catch (ReflectiveOperationException e) {
                LOG.error("[exit-watch]", e);
            }
        }
        return busy;
    }

    /** The size and the first entries of a private table: read while the server runs, so a failure only costs the line. */
    private static String read(Object owner, String name) {
        try {
            for (Class<?> c = owner.getClass(); c != null; c = c.getSuperclass()) {
                for (Field field : c.getDeclaredFields()) {
                    if (!field.getName().equals(name)) continue;
                    field.setAccessible(true);
                    Object value = field.get(owner);
                    int size = value instanceof Map<?, ?> m ? m.size() : value instanceof java.util.Collection<?> l ? l.size() : -1;
                    String text = String.valueOf(value);
                    return size + " " + text.substring(0, Math.min(600, text.length()));
                }
            }
            return "no such field";
        } catch (Exception e) {
            return e.toString();
        }
    }
}
