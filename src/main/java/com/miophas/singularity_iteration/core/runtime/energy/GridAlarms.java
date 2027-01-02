// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.HashMap;

/**
 * <p><b>EN:</b> 0.1.10.22 (G7): the alarm log of the grid of one dimension for the monitoring panel of the energy
 * management terminal: breaker trips, reclosings and lockouts, blown fuses, melted cables, burned insulation, exploded
 * machines and critical loads that did not get their energy. The last {@link #MAX} alarms per dimension, in memory
 * only (a restart clears them). Server thread only.
 * <p><b>ZH:</b> 0.1.10.22（G7）：一个维度电网的警报记录，供能源管理终端的监控面板使用：断路器跳闸、重合闸与闭锁、保险丝熔断、线缆熔毁、
 * 绝缘烧毁、机器爆炸，以及没有得到电力的重要负荷。每个维度保留最近 {@link #MAX} 条，只在内存中（重启后清空）。仅限服务器线程。
 * <p><b>JA:</b> 0.1.10.22（G7）：1 つのディメンションの電力網の警報記録。エネルギー管理端末の監視パネル用：ブレーカーのトリップ・再閉路・ロックアウト、
 * ヒューズ断、導線の溶断、絶縁の焼損、機械の爆発、電力を得られなかった重要負荷。ディメンションごとに直近 {@link #MAX} 件を
 * ワールドと一緒に保存する（0.1.11.474）。サーバースレッド専用。
 */
public final class GridAlarms {
    private GridAlarms() {}

    public enum Type { BREAKER_TRIP, BREAKER_RECLOSE, BREAKER_LOCKOUT, BREAKER_RESET, FUSE_BLOWN, CABLE_MELTED, INSULATION_BURNED,
        MACHINE_EXPLODED, CRITICAL_SHORTFALL,
        /** 0.1.11.37: a chunk loader ran out of energy (keeps its own chunk), stopped after the grace, got its chunks back. */
        LOADER_NO_ENERGY, LOADER_STOPPED, LOADER_RESTORED }

    /** One alarm: game time, type, block position ({@link BlockPos#asLong()}), detail (a cause ordinal or a count) and a value. */
    public record Alarm(long time, Type type, long pos, int detail, double value) { }

    public static final int MAX = 128;
    /** A critical shortfall at one position is logged at most once in this many ticks. */
    public static final int SHORTFALL_INTERVAL = 100;

    // 0.1.11.474: kept with the dimension, so the log is still there after a restart
    private static final class Log extends SavedData {
        final ArrayDeque<Alarm> alarms = new ArrayDeque<>();

        static Log load(CompoundTag tag, HolderLookup.Provider lookup) {
            var log = new Log();
            for (var entry : tag.getList("alarms", Tag.TAG_COMPOUND)) {
                var alarm = (CompoundTag) entry;
                for (Type type : Type.values()) if (type.name().equals(alarm.getString("type")) && log.alarms.size() < MAX)
                    log.alarms.addLast(new Alarm(alarm.getLong("time"), type, alarm.getLong("pos"), alarm.getInt("detail"), alarm.getDouble("value")));
            }
            return log;
        }

        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
            var list = new ListTag();
            for (var alarm : alarms) {
                var entry = new CompoundTag();
                entry.putLong("time", alarm.time()); entry.putString("type", alarm.type().name()); entry.putLong("pos", alarm.pos());
                entry.putInt("detail", alarm.detail()); entry.putDouble("value", alarm.value());
                list.add(entry);
            }
            tag.put("alarms", list);
            return tag;
        }
    }

    private static Log log(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Log::new, Log::load, null), "mio_icif_grid_alarms");
    }

    private static final Map<ServerLevel, Map<Long, Long>> SHORTFALLS = new WeakHashMap<>();

    public static void record(ServerLevel level, Type type, BlockPos pos, int detail, double value) {
        var log = log(level);
        log.alarms.addLast(new Alarm(level.getGameTime(), type, pos.asLong(), detail, value));
        while (log.alarms.size() > MAX) log.alarms.removeFirst();
        log.setDirty();
    }

    /** A critical load got less than its rated demand: logged once per {@link #SHORTFALL_INTERVAL} ticks per load. */
    public static void shortfall(ServerLevel level, BlockPos pos, double missing) { shortfall(level, pos, 0, missing); }

    /** 0.1.11.277: as {@link #shortfall(ServerLevel, BlockPos, double)}, with the reason (a {@code PowerDiagnosis.Reason} ordinal). */
    public static void shortfall(ServerLevel level, BlockPos pos, int reason, double missing) {
        Map<Long, Long> last = SHORTFALLS.computeIfAbsent(level, l -> new HashMap<>());
        long now = level.getGameTime();
        Long before = last.get(pos.asLong());
        if (before != null && now - before < SHORTFALL_INTERVAL && now >= before) return;
        if (last.size() > 4096) last.clear();
        last.put(pos.asLong(), now);
        record(level, Type.CRITICAL_SHORTFALL, pos, reason, missing);
    }

    /** The alarms of the dimension, oldest first (a copy). */
    public static List<Alarm> recent(ServerLevel level) {
        return new ArrayList<>(log(level).alarms);
    }

    /** Tests and tools. */
    public static void clear(ServerLevel level) {
        var log = log(level);
        log.alarms.clear();
        log.setDirty();
        SHORTFALLS.remove(level);
    }
}
