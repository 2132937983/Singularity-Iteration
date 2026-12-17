package sitest.content;

import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** 0.1.11.384: a lodestone stands in for a block of another mod; a test puts the handler it wants at a position. */
final class ForeignBlock {
    private ForeignBlock() {}

    private record Entry(BlockCapability<?, Direction> kind, Object handler, AtomicInteger lookups) { }
    private static final Map<BlockPos, Entry> AT = new ConcurrentHashMap<>();

    static void register(RegisterCapabilitiesEvent event) {
        add(event, IMioIcifCapabilities.HEAT_STORAGE_BLOCK);
        add(event, IMioIcifCapabilities.KINETIC_STORAGE_BLOCK);
        add(event, Capabilities.ItemHandler.BLOCK);
    }

    @SuppressWarnings("unchecked")
    private static <T> void add(RegisterCapabilitiesEvent event, BlockCapability<T, Direction> kind) {
        event.registerBlock(kind, (level, pos, state, tile, side) -> {
            Entry e = AT.get(pos);
            if (e == null || e.kind != kind) return null;
            e.lookups.incrementAndGet();
            return (T) e.handler;
        }, Blocks.LODESTONE);
    }

    /** Gives the lodestone at {@code pos} (absolute) the handler; the counter counts the lookups. */
    static <T> AtomicInteger put(BlockPos pos, BlockCapability<T, Direction> kind, T handler) {
        var lookups = new AtomicInteger();
        AT.put(pos.immutable(), new Entry(kind, handler, lookups));
        return lookups;
    }

    interface Transfer { long move(long amount, boolean simulate); }

    /** A heat or kinetic storage of which only {@code move} (the method called {@code name}) does anything. */
    @SuppressWarnings("unchecked")
    static <T> T storage(Class<T> type, String name, Transfer move) {
        return (T) Proxy.newProxyInstance(ForeignBlock.class.getClassLoader(), new Class<?>[] {type}, (p, m, a) -> {
            if (m.getName().equals(name)) return move.move((Long) a[0], (Boolean) a[1]);
            if (m.getName().equals("hashCode")) return System.identityHashCode(p);
            if (m.getName().equals("equals")) return p == a[0];
            if (m.getName().equals("toString")) return "foreign " + type.getSimpleName();
            boolean receives = name.startsWith("receive");
            if (m.getName().startsWith("canReceive")) return receives;
            if (m.getName().startsWith("canExtract")) return !receives;
            if (m.getName().startsWith("getMax") && m.getReturnType() == long.class) return 1_000_000L;
            Class<?> r = m.getReturnType();
            return r == long.class ? (Object) 0L : r == int.class ? (Object) 0 : r == boolean.class ? (Object) false : null;
        });
    }
}
