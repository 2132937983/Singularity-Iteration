// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.multiblock.mega;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> A {@link MegaPlan} at a place in the world, and what is known of each zone (public API since 0.1.11.473). The blocks of
 * the building need no block entities. A change costs one look at one cell. A zone that is partly unloaded is frozen: it is
 * neither damaged nor active. A slow round finds edits that no event reported. {@code FacilityControllerBlockEntity} owns one and feeds it
 * with events; use this class directly only without it.
 * <p><b>ZH:</b> 放在世界某处的 {@link MegaPlan}，以及每个分区的已知状态（0.1.11.473 起的公开 API）。建筑方块不需要方块实体。一次改动只检查一格。
 * 部分未加载的分区会冻结，既不算损坏也不算运行。另有缓慢的巡检，找出没有事件通知的改动。{@code FacilityControllerBlockEntity} 自带一个并负责
 * 传入事件，只有不用它时才直接使用本类。
 * <p><b>JA:</b> ワールド内に置いた {@link MegaPlan} と、各区画について分かっていること（0.1.11.473 からの公開 API）。建物のブロックに
 * ブロックエンティティは要らない。変更一回につき一マスだけ確認する。一部が読み込まれていない区画は凍結し、損傷とも稼働とも見なさない。
 * イベントで届かない変更は、ゆっくりした巡回で見つける。{@code FacilityControllerBlockEntity} がこれを持ち、イベントを渡す。
 * それを使わない場合だけ直接使う。
 */
public final class MegaSite {
    /**
     * <p><b>EN:</b> Cells looked at per tick at most, apart from the slow round.
     * <p><b>ZH:</b> 每 tick 最多检查的格子数，不含巡检。
     * <p><b>JA:</b> 1 tick に確認する最大マス数。巡回は含まない。
     */
    public static final int CELLS_PER_TICK = 512;
    private static final int SWEEP_TICKS = 1_200, SWEEP_MOST = 64, POLL_TICKS = 20;

    private final BlockPos origin;
    private final Rotation rotation, back;
    private MegaPlan plan;
    private ZoneSurvey survey;
    private CellRule[] rules;
    private @Nullable Collection<ChunkPos> chunks;
    private BoundingBox @Nullable [] bounds;
    private int ticks;

    /**
     * <p><b>EN:</b> {@code origin} is the controller, {@code rotation} the turn of the building around it.
     * <p><b>ZH:</b> {@code origin} 是控制器，{@code rotation} 是建筑绕它的旋转。
     * <p><b>JA:</b> {@code origin} は制御装置、{@code rotation} はそのまわりの建物の回転。
     */
    public MegaSite(MegaPlan plan, BlockPos origin, Rotation rotation) {
        this.origin = origin.immutable();
        this.rotation = rotation;
        back = switch (rotation) { case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90; case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90; default -> rotation; };
        draw(plan);
    }

    private void draw(MegaPlan plan) {
        this.plan = plan;
        int count = 0;
        for (var zone : plan.zones()) count += zone.size();
        rules = new CellRule[count];
        long[][] cells = new long[plan.zones().size()][];
        int first = 0;
        for (int z = 0; z < cells.length; z++) {
            var zone = plan.zones().get(z);
            long[] world = new long[zone.size()];
            Integer[] order = new Integer[world.length];
            for (int i = 0; i < world.length; i++) { world[i] = toWorld(BlockPos.of(zone.cells[i])).asLong(); order[i] = i; }
            Arrays.sort(order, Comparator.<Integer>comparingLong(i -> ZoneSurvey.chunk(world[i])).thenComparingInt(i -> BlockPos.getY(world[i])).thenComparingLong(i -> world[i]));
            cells[z] = new long[world.length];
            for (int i = 0; i < world.length; i++) { cells[z][i] = world[order[i]]; rules[first + i] = zone.rules[order[i]]; }
            first += world.length;
        }
        survey = new ZoneSurvey(cells);
        chunks = null;
        bounds = null;
    }

    /**
     * <p><b>EN:</b> The plan in use.
     * <p><b>ZH:</b> 正在使用的图纸。
     * <p><b>JA:</b> 使用中の図面。
     */
    public MegaPlan plan() { return plan; }

    /**
     * <p><b>EN:</b> Takes a larger or smaller plan, for example after an upgrade. Zones of the same name and shape remember that
     * they were finished. Everything is looked at again; tell the site which chunks are loaded.
     * <p><b>ZH:</b> 换用更大或更小的图纸，例如升级之后。名称和形状都相同的分区会记得自己曾经建成。全部格子重新检查，之后要再告诉它哪些区块已加载。
     * <p><b>JA:</b> より大きい、または小さい図面に替える。アップグレード後など。名前も形も同じ区画は完成したことを覚えている。全マスを確認し直す。
     * 読み込まれているチャンクを改めて伝えること。
     */
    public void setPlan(MegaPlan next) {
        if (next == plan) return;
        var last = plan;
        var finished = finished();
        draw(next);
        for (var name : finished) {
            int at = next.indexOf(name);
            if (at >= 0 && Arrays.equals(last.zone(name).cells, next.zones().get(at).cells)) survey.zones[at].finished = true;
        }
    }

    private List<String> finished() {
        var out = new ArrayList<String>();
        for (int z = 0; z < survey.zones.length; z++) if (survey.zones[z].finished) out.add(plan.zones().get(z).id());
        return out;
    }

    /**
     * <p><b>EN:</b> The place of a plan cell in the world.
     * <p><b>ZH:</b> 图纸格子在世界中的位置。
     * <p><b>JA:</b> 図面のマスのワールド座標。
     */
    public BlockPos toWorld(BlockPos cell) { return origin.offset(cell.rotate(rotation)); }

    /**
     * <p><b>EN:</b> The plan cell of a place in the world.
     * <p><b>ZH:</b> 世界位置对应的图纸格子。
     * <p><b>JA:</b> ワールド座標に対応する図面のマス。
     */
    public BlockPos toPlan(BlockPos world) { return world.subtract(origin).rotate(back); }

    /**
     * <p><b>EN:</b> The turn of the building.
     * <p><b>ZH:</b> 建筑的旋转。
     * <p><b>JA:</b> 建物の回転。
     */
    public Rotation rotation() { return rotation; }

    /**
     * <p><b>EN:</b> The chunks that the building stands in.
     * <p><b>ZH:</b> 建筑所占的区块。
     * <p><b>JA:</b> 建物のあるチャンク。
     */
    public Collection<ChunkPos> chunks() {
        if (chunks == null) { var out = new ArrayList<ChunkPos>(); for (long chunk : survey.chunks()) out.add(new ChunkPos(chunk)); chunks = List.copyOf(out); }
        return chunks;
    }

    /**
     * <p><b>EN:</b> A chunk of the building is loaded, or is not any more.
     * <p><b>ZH:</b> 建筑的一个区块加载了，或不再加载。
     * <p><b>JA:</b> 建物のチャンクが読み込まれた、または外れた。
     */
    public void chunk(ChunkPos chunk, boolean loaded) { if (loaded) survey.chunkHere(chunk.toLong()); else survey.chunkAway(chunk.toLong()); }

    /**
     * <p><b>EN:</b> A block changed. True when it belongs to the building; it is then looked at in the next {@link #tick}.
     * <p><b>ZH:</b> 有方块改变。属于本建筑时返回 true，并在下次 {@link #tick} 中检查。
     * <p><b>JA:</b> ブロックが変わった。建物の一部なら true を返し、次の {@link #tick} で確認する。
     */
    public boolean blockChanged(BlockPos at) { return survey.blockChanged(at.asLong()); }

    /**
     * <p><b>EN:</b> Whether {@code at} is a cell of the building.
     * <p><b>ZH:</b> {@code at} 是否为建筑的一格。
     * <p><b>JA:</b> {@code at} が建物のマスか。
     */
    public boolean contains(BlockPos at) { return survey.cellAt(at.asLong()) >= 0; }

    /**
     * <p><b>EN:</b> Looks at the cells that wait, {@link #CELLS_PER_TICK} at most, and at a few of the slow round. Call it once per tick. It
     * never loads a chunk.
     * <p><b>ZH:</b> 检查等待中的格子，最多 {@link #CELLS_PER_TICK} 格，外加几格巡检。每 tick 调用一次，从不加载区块。
     * <p><b>JA:</b> 待っているマスを最大 {@link #CELLS_PER_TICK} 個と、巡回の数マスを確認する。毎 tick 一回呼ぶ。チャンクを
     * 読み込むことはない。
     *
     * @return the zones whose state changed, usually none
     */
    public List<ZoneReading> tick(ServerLevel world) {
        var source = world.getChunkSource();
        // a chunk can become reachable again without an event
        if (ticks++ % POLL_TICKS == 0) for (var chunk : chunks()) chunk(chunk, source.getChunkNow(chunk.x, chunk.z) != null);
        var at = new BlockPos.MutableBlockPos();
        int round = Math.min(SWEEP_MOST, survey.cells() / SWEEP_TICKS + 1);
        var news = survey.tick((cell, position) -> {
            at.set(position);
            var chunk = source.getChunkNow(at.getX() >> 4, at.getZ() >> 4);
            return chunk == null ? ZoneSurvey.UNKNOWN : rules[cell].test(chunk.getBlockState(at).rotate(back)) ? ZoneSurvey.GOOD : ZoneSurvey.WRONG;
        }, CELLS_PER_TICK, round);
        if (news.isEmpty()) return List.of();
        var out = new ArrayList<ZoneReading>(news.cardinality());
        news.stream().forEach(z -> out.add(reading(z)));
        return out;
    }

    /**
     * <p><b>EN:</b> Whether cells still wait for a look.
     * <p><b>ZH:</b> 是否还有格子等待检查。
     * <p><b>JA:</b> 確認待ちのマスがあるか。
     */
    public boolean busy() { return survey.busy(); }

    private ZoneReading reading(int z) {
        var zone = survey.zones[z];
        return new ZoneReading(plan.zones().get(z).id(), zone.state(), zone.size(), zone.good, zone.wrong, zone.finished, active(z));
    }

    private boolean active(int z) {
        if (survey.zones[z].state() != ZoneState.WHOLE) return false;
        for (var needed : plan.zones().get(z).needs()) if (!active(plan.indexOf(needed))) return false;
        return true;
    }

    /**
     * <p><b>EN:</b> Whether the zone and all zones it needs are whole and loaded. False for an unknown name.
     * <p><b>ZH:</b> 该分区及其依赖的分区是否全部完好并已加载。名称不存在时为 false。
     * <p><b>JA:</b> この区画と必要な区画がすべてそろい、読み込まれているか。知らない名前なら false。
     */
    public boolean isActive(String zone) { int z = plan.indexOf(zone); return z >= 0 && active(z); }

    /**
     * <p><b>EN:</b> Whether every zone that is not optional is active.
     * <p><b>ZH:</b> 所有必需分区是否都在运行。
     * <p><b>JA:</b> 必須の区画がすべて動いているか。
     */
    public boolean isWorking() {
        for (int z = 0; z < survey.zones.length; z++) if (!plan.zones().get(z).optional() && !active(z)) return false;
        return true;
    }

    /**
     * <p><b>EN:</b> A reading of every zone, in plan order.
     * <p><b>ZH:</b> 每个分区的读数，按图纸顺序。
     * <p><b>JA:</b> 図面の順に、各区画の読み取り値。
     */
    public List<ZoneReading> zones() {
        var out = new ArrayList<ZoneReading>(survey.zones.length);
        for (int z = 0; z < survey.zones.length; z++) out.add(reading(z));
        return out;
    }

    /**
     * <p><b>EN:</b> The reading of one zone, or {@code null} for an unknown name.
     * <p><b>ZH:</b> 一个分区的读数，名称不存在时为 {@code null}。
     * <p><b>JA:</b> 一区画の読み取り値。知らない名前なら {@code null}。
     */
    public @Nullable ZoneReading zone(String zone) { int z = plan.indexOf(zone); return z < 0 ? null : reading(z); }

    /**
     * <p><b>EN:</b> A block that is missing or wrong, and one that would fit there (turned as the building is), or {@code null}.
     * <p><b>ZH:</b> 缺失或放错的方块位置，以及那里应放的方块（已按建筑旋转），没有示例时为 {@code null}。
     * <p><b>JA:</b> 足りない、または違うブロックの位置と、そこに合うブロック（建物と同じ向き）。例がなければ {@code null}。
     */
    public record Gap(BlockPos position, @Nullable BlockState wanted) { }

    /**
     * <p><b>EN:</b> The blocks of the world that a zone fills, as a box (since 0.1.11.482); null when the plan has no such zone.
     * <p><b>ZH:</b> 分区在世界中占据的范围（0.1.11.482 起）；图纸中没有这个分区时为 null。
     * <p><b>JA:</b> 区画が世界で占める範囲（0.1.11.482 から）。図面にその区画がなければ null。
     */
    public @Nullable BoundingBox bounds(String zone) {
        int z = plan.indexOf(zone);
        if (z < 0) return null;
        if (bounds == null) bounds = new BoundingBox[plan.zones().size()];
        if (bounds[z] != null) return bounds[z];
        var at = new BlockPos.MutableBlockPos();
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (long cell : plan.zones().get(z).cells) {
            at.set(toWorld(BlockPos.of(cell)));
            b[0] = Math.min(b[0], at.getX()); b[1] = Math.min(b[1], at.getY()); b[2] = Math.min(b[2], at.getZ());
            b[3] = Math.max(b[3], at.getX()); b[4] = Math.max(b[4], at.getY()); b[5] = Math.max(b[5], at.getZ());
        }
        return b[0] > b[3] ? null : (bounds[z] = new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]));
    }

    /**
     * <p><b>EN:</b> What is known to be missing in a zone, {@code most} at most.
     * <p><b>ZH:</b> 分区中已知的缺口，最多 {@code most} 个。
     * <p><b>JA:</b> 区画で足りないと分かっているもの。最大 {@code most} 個。
     */
    public List<Gap> gaps(String zone, int most) {
        int z = plan.indexOf(zone);
        if (z < 0 || most <= 0) return List.of();
        var out = new ArrayList<Gap>();
        for (long at : survey.wrong(z, most)) {
            var example = rules[survey.cellAt(at)].example();
            out.add(new Gap(BlockPos.of(at), example == null ? null : example.rotate(rotation)));
        }
        return out;
    }

    /**
     * <p><b>EN:</b> What must be remembered: which zones were finished once. Blocks are looked at again after loading.
     * <p><b>ZH:</b> 需要保存的内容，即哪些分区曾经建成。方块在读取后会重新检查。
     * <p><b>JA:</b> 保存すべきこと：一度完成した区画。ブロックは読み込み後に確認し直す。
     */
    public CompoundTag save() {
        var tag = new CompoundTag(); var list = new ListTag();
        for (var zone : finished()) list.add(StringTag.valueOf(zone));
        tag.put("finished", list);
        return tag;
    }

    /**
     * <p><b>EN:</b> Reads {@link #save} again.
     * <p><b>ZH:</b> 读取 {@link #save} 的内容。
     * <p><b>JA:</b> {@link #save} の内容を読む。
     */
    public void load(CompoundTag tag) {
        for (Tag name : tag.getList("finished", Tag.TAG_STRING)) { int z = plan.indexOf(name.getAsString()); if (z >= 0) survey.zones[z].finished = true; }
    }
}
