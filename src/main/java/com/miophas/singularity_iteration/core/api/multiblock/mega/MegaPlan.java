// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.multiblock.mega;

import com.miophas.singularity_iteration.core.api.multiblock.StructureBlueprint;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> The plan of a building of any size and shape, made of zones (public API since 0.1.11.473). A zone is a set of cells
 * that is checked, damaged and repaired on its own: a core, a turbine hall, one arm of many. The position (0, 0, 0) is the
 * controller. Immutable; build it once and share it.
 * <p><b>ZH:</b> 任意大小和形状的建筑图纸，由分区组成（0.1.11.473 起的公开 API）。分区是一组格子，独立检查、损坏和修复，例如核心、汽轮机房或许多机械臂
 * 中的一条。坐标 (0, 0, 0) 是控制器。图纸不可变，建一次后共用即可。
 * <p><b>JA:</b> 大きさも形も自由な建造物の図面。区画から成る（0.1.11.473 からの公開 API）。区画はマスの集まりで、確認も損傷も修理も個別に行う。
 * 例：中心部、タービン室、多数の腕の一本。座標 (0, 0, 0) が制御装置。変更不可なので、一度作って共有する。
 *
 * <pre>{@code
 * MegaPlan plan = MegaPlan.builder(id)
 *     .zone("core", z -> z.box(-2, 0, -2, 2, 4, 2, casing).port(3, 1, 0, outputPort))
 *     .zone("hall/1", z -> z.needs("core").optional().anchor(12, 0, 0).box(8, 0, -3, 16, 6, 3, casing))
 *     .build();
 * }</pre>
 */
public final class MegaPlan {
    private final ResourceLocation id;
    private final List<Zone> zones;
    private final Map<String, Integer> byId = new LinkedHashMap<>();

    /**
     * <p><b>EN:</b> One zone of a plan.
     * <p><b>ZH:</b> 图纸的一个分区。
     * <p><b>JA:</b> 図面の一区画。
     */
    public static final class Zone {
        private final String id;
        private final List<String> needs;
        private final boolean optional;
        private final @Nullable BlockPos anchor;
        final long[] cells;
        final CellRule[] rules;
        final long[] ports;

        private Zone(ZoneBuilder from) {
            id = from.id; needs = List.copyOf(from.needs); optional = from.optional; anchor = from.anchor;
            cells = from.cells.keySet().toLongArray();
            rules = from.cells.values().toArray(CellRule[]::new);
            ports = from.ports.toLongArray();
        }

        /**
         * <p><b>EN:</b> The name of the zone, unique in its plan.
         * <p><b>ZH:</b> 分区名称，在图纸内唯一。
         * <p><b>JA:</b> 区画の名前。図面の中で一意。
         */
        public String id() { return id; }

        /**
         * <p><b>EN:</b> The zones that must be whole before this one works.
         * <p><b>ZH:</b> 本分区运行前必须完好的分区。
         * <p><b>JA:</b> この区画が動く前にそろっている必要のある区画。
         */
        public List<String> needs() { return needs; }

        /**
         * <p><b>EN:</b> Whether the building works without it: an extension.
         * <p><b>ZH:</b> 没有它建筑也能运行，即扩建部分。
         * <p><b>JA:</b> これがなくても建物は動くか（増設部分）。
         */
        public boolean optional() { return optional; }

        /**
         * <p><b>EN:</b> The cell of the block that works for this zone, for example its own controller, or {@code null}.
         * <p><b>ZH:</b> 代表本分区工作的方块所在的格子，例如子控制器，没有则为 {@code null}。
         * <p><b>JA:</b> この区画の仕事をするブロックのマス（副制御装置など）。なければ {@code null}。
         */
        public @Nullable BlockPos anchor() { return anchor; }

        /**
         * <p><b>EN:</b> The number of cells.
         * <p><b>ZH:</b> 格子数量。
         * <p><b>JA:</b> マスの数。
         */
        public int size() { return cells.length; }

        /**
         * <p><b>EN:</b> Gives every cell with its rule, in plan coordinates.
         * <p><b>ZH:</b> 逐格给出规则，使用图纸坐标。
         * <p><b>JA:</b> すべてのマスと規則を図面の座標で渡す。
         */
        public void forEach(CellVisitor visitor) { for (int i = 0; i < cells.length; i++) visitor.cell(BlockPos.of(cells[i]), rules[i]); }

        /**
         * <p><b>EN:</b> The cells that hold energy ports.
         * <p><b>ZH:</b> 能源端口所在的格子。
         * <p><b>JA:</b> エネルギーポートのマス。
         */
        public List<BlockPos> ports() {
            var out = new ArrayList<BlockPos>(ports.length);
            for (long at : ports) out.add(BlockPos.of(at));
            return List.copyOf(out);
        }
    }

    /**
     * <p><b>EN:</b> Receives the cells of a zone.
     * <p><b>ZH:</b> 接收分区的格子。
     * <p><b>JA:</b> 区画のマスを受け取る。
     */
    @FunctionalInterface
    public interface CellVisitor {
        /**
         * <p><b>EN:</b> One cell.
         * <p><b>ZH:</b> 一格。
         * <p><b>JA:</b> 一マス。
         */
        void cell(BlockPos position, CellRule rule);
    }

    private MegaPlan(ResourceLocation id, List<Zone> zones) {
        this.id = id;
        this.zones = List.copyOf(zones);
        for (int i = 0; i < zones.size(); i++) byId.put(zones.get(i).id, i);
    }

    /**
     * <p><b>EN:</b> The name of the plan.
     * <p><b>ZH:</b> 图纸名称。
     * <p><b>JA:</b> 図面の名前。
     */
    public ResourceLocation id() { return id; }

    /**
     * <p><b>EN:</b> The zones in the order in which they were added.
     * <p><b>ZH:</b> 各分区，按加入顺序。
     * <p><b>JA:</b> 加えた順の区画。
     */
    public List<Zone> zones() { return zones; }

    int indexOf(String zone) { var at = byId.get(zone); return at == null ? -1 : at; }

    /**
     * <p><b>EN:</b> The zone with this name, or {@code null}.
     * <p><b>ZH:</b> 该名称的分区，没有则为 {@code null}。
     * <p><b>JA:</b> その名前の区画。なければ {@code null}。
     */
    public @Nullable Zone zone(String zone) { int at = indexOf(zone); return at < 0 ? null : zones.get(at); }

    /**
     * <p><b>EN:</b> How many blocks of each kind the plan needs, as far as its rules name an example.
     * <p><b>ZH:</b> 图纸所需各种方块的数量，以规则给出的示例为准。
     * <p><b>JA:</b> 図面に必要なブロックの数。例のある規則だけを数える。
     */
    public Map<BlockState, Integer> materials() {
        var out = new LinkedHashMap<BlockState, Integer>();
        for (var zone : zones) for (var rule : zone.rules) { var example = rule.example(); if (example != null) out.merge(example, 1, Integer::sum); }
        return out;
    }

    /**
     * <p><b>EN:</b> Starts a plan.
     * <p><b>ZH:</b> 开始一张图纸。
     * <p><b>JA:</b> 図面を始める。
     */
    public static Builder builder(ResourceLocation id) { return new Builder(Objects.requireNonNull(id, "id")); }

    /**
     * <p><b>EN:</b> Collects the zones of a plan.
     * <p><b>ZH:</b> 收集图纸的分区。
     * <p><b>JA:</b> 図面の区画を集める。
     */
    public static final class Builder {
        private final ResourceLocation id;
        private final Map<String, Zone> zones = new LinkedHashMap<>();
        private final LongOpenHashSet used = new LongOpenHashSet();

        private Builder(ResourceLocation id) { this.id = id; }

        /**
         * <p><b>EN:</b> Adds a zone. No cell may belong to two zones, and a needed zone comes first.
         * <p><b>ZH:</b> 加入一个分区。一格不能属于两个分区，被依赖的分区要先加入。
         * <p><b>JA:</b> 区画を加える。一つのマスは一区画だけに属し、必要とする区画を先に加える。
         */
        public Builder zone(String name, Consumer<ZoneBuilder> drawing) {
            var zone = new ZoneBuilder(name);
            drawing.accept(zone);
            if (zones.containsKey(name)) throw new IllegalArgumentException("Two zones are called " + name);
            if (zone.cells.isEmpty()) throw new IllegalArgumentException("Zone " + name + " has no cells");
            for (var needed : zone.needs) if (!zones.containsKey(needed)) throw new IllegalArgumentException("Zone " + name + " needs " + needed + ", which does not come before it");
            for (long cell : zone.cells.keySet()) if (!used.add(cell)) throw new IllegalArgumentException("Zone " + name + " shares " + BlockPos.of(cell) + " with another zone");
            zones.put(name, new Zone(zone));
            return this;
        }

        /**
         * <p><b>EN:</b> Finishes the plan.
         * <p><b>ZH:</b> 完成图纸。
         * <p><b>JA:</b> 図面を完成させる。
         */
        public MegaPlan build() {
            if (zones.isEmpty()) throw new IllegalArgumentException("A plan needs a zone");
            return new MegaPlan(id, new ArrayList<>(zones.values()));
        }
    }

    /**
     * <p><b>EN:</b> Draws one zone. A later cell replaces an earlier one at the same place. Plan coordinates, x to the right of a
     * controller that faces north.
     * <p><b>ZH:</b> 绘制一个分区。同一位置后画的格子覆盖先画的。使用图纸坐标，以朝北的控制器为准。
     * <p><b>JA:</b> 区画を描く。同じ場所では後のマスが前のマスを置き換える。座標は北向きの制御装置を基準とする。
     */
    public static final class ZoneBuilder {
        private final String id;
        private final List<String> needs = new ArrayList<>();
        private boolean optional;
        private @Nullable BlockPos anchor;
        private final Long2ObjectLinkedOpenHashMap<CellRule> cells = new Long2ObjectLinkedOpenHashMap<>();
        private final LongOpenHashSet ports = new LongOpenHashSet();

        private ZoneBuilder(String id) { this.id = Objects.requireNonNull(id, "zone"); }

        /**
         * <p><b>EN:</b> This zone works only while those are whole.
         * <p><b>ZH:</b> 只有那些分区完好时本分区才工作。
         * <p><b>JA:</b> それらの区画がそろっている間だけ動く。
         */
        public ZoneBuilder needs(String... zones) { needs.addAll(List.of(zones)); return this; }

        /**
         * <p><b>EN:</b> The building works without this zone.
         * <p><b>ZH:</b> 没有本分区建筑也能运行。
         * <p><b>JA:</b> この区画がなくても建物は動く。
         */
        public ZoneBuilder optional() { optional = true; return this; }

        /**
         * <p><b>EN:</b> The block that works for this zone.
         * <p><b>ZH:</b> 代表本分区工作的方块。
         * <p><b>JA:</b> この区画の仕事をするブロック。
         */
        public ZoneBuilder anchor(int x, int y, int z) { anchor = new BlockPos(x, y, z); return this; }

        /**
         * <p><b>EN:</b> One cell.
         * <p><b>ZH:</b> 一格。
         * <p><b>JA:</b> 一マス。
         */
        public ZoneBuilder cell(int x, int y, int z, CellRule rule) { cells.put(BlockPos.asLong(x, y, z), Objects.requireNonNull(rule, "rule")); return this; }

        /**
         * <p><b>EN:</b> A cell with an energy port. A controller of the prefab package connects it to the account.
         * <p><b>ZH:</b> 放能源端口的格子。prefab 包的控制器会把它接入账户。
         * <p><b>JA:</b> エネルギーポートのマス。prefab の制御装置が口座につなぐ。
         */
        public ZoneBuilder port(int x, int y, int z, CellRule rule) { ports.add(BlockPos.asLong(x, y, z)); return cell(x, y, z, rule); }

        /**
         * <p><b>EN:</b> A solid box, both corners included.
         * <p><b>ZH:</b> 实心方块区域，含两个角。
         * <p><b>JA:</b> 中身の詰まった箱。両端の角を含む。
         */
        public ZoneBuilder box(int x0, int y0, int z0, int x1, int y1, int z1, CellRule rule) {
            for (var at : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) cell(at.getX(), at.getY(), at.getZ(), rule);
            return this;
        }

        /**
         * <p><b>EN:</b> The six walls of a box.
         * <p><b>ZH:</b> 方块区域的六面外壳。
         * <p><b>JA:</b> 箱の六面の壁。
         */
        public ZoneBuilder shell(int x0, int y0, int z0, int x1, int y1, int z1, CellRule rule) {
            for (var at : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1))
                if (at.getX() == x0 || at.getX() == x1 || at.getY() == y0 || at.getY() == y1 || at.getZ() == z0 || at.getZ() == z1) cell(at.getX(), at.getY(), at.getZ(), rule);
            return this;
        }

        /**
         * <p><b>EN:</b> Any other shape: a ring, a dome, a lattice that your own code computes.
         * <p><b>ZH:</b> 其他任意形状，例如由自己代码算出的圆环、穹顶或桁架。
         * <p><b>JA:</b> その他の形。自分のコードで計算した輪、ドーム、トラスなど。
         */
        public ZoneBuilder cells(Iterable<BlockPos> positions, CellRule rule) {
            for (var at : positions) cell(at.getX(), at.getY(), at.getZ(), rule);
            return this;
        }

        /**
         * <p><b>EN:</b> A blueprint as a part of this zone, its lowest corner at {@code x, y, z}. The Blueprint Builder of the mod can
         * then build the same part.
         * <p><b>ZH:</b> 把一张蓝图作为本分区的一部分，最小角放在 {@code x, y, z}。模组的建造机可以建造同一部分。
         * <p><b>JA:</b> 設計図をこの区画の一部にする。最小の角が {@code x, y, z}。MOD の建築機が同じ部分を建てられる。
         */
        public ZoneBuilder blueprint(StructureBlueprint blueprint, int x, int y, int z) {
            for (var placed : blueprint.placements()) {
                var refs = placed.key().blocks();
                cell(x + placed.pos().getX(), y + placed.pos().getY(), z + placed.pos().getZ(), new BlueprintRule(refs));
            }
            return this;
        }
    }

    // one of the blocks of a blueprint key, with the properties that it names
    private static final class BlueprintRule implements CellRule {
        private final List<StructureBlueprint.BlockRef> refs;
        private BlueprintRule(List<StructureBlueprint.BlockRef> refs) { this.refs = refs; }
        @Override public boolean test(BlockState state) {
            for (var ref : refs) {
                var wanted = ref.resolve();
                if (wanted == null || state.getBlock() != wanted.getBlock()) continue;
                boolean same = true;
                for (var property : wanted.getProperties())
                    if (ref.properties().containsKey(property.getName()) && !state.getValue(property).equals(wanted.getValue(property))) { same = false; break; }
                if (same) return true;
            }
            return false;
        }
        @Override public @Nullable BlockState example() { return refs.isEmpty() ? null : refs.getFirst().resolve(); }
    }
}
