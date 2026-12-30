// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import com.miophas.singularity_iteration.common.client.hud.CellOutline;
import com.miophas.singularity_iteration.common.client.hud.FlightRing;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import java.util.Locale;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.tags.TagKey;

/**
 * Seismic ore scan of the suit HUD. The scanner reads blocks from the client chunk data. It sends
 * no packets.
 *
 * <p><b>Sweep cycle.</b> The scan volume is the cube of side {@code 2 * RADIUS + 1} = 33 blocks
 * around the sweep centre (35 937 cells). The scanner tests only the cells in the sphere of
 * {@link #RADIUS} (about 17 000 cells). Each tick tests the next
 * {@code ceil(35937 / SWEEP_TICKS)} = 719 cube cells. Thus one sweep takes {@link #SWEEP_TICKS}
 * ticks (2.5 seconds), and a tick reads about 340 block states in the sphere. Then the next sweep
 * starts at once. The cell order is x fastest, then z, then y. Thus a sweep goes from the bottom
 * layer to the top layer.
 *
 * <p>Exception: on the first tick after the unit comes on, the scanner tests the full sphere in
 * one tick. Thus the first sonar pulse has results to show. This one tick reads all 35 937 cells.
 *
 * <p><b>Coordinate frames.</b> The sweep centre is the block position of the player at the start
 * of the sweep. It does not move during the sweep. {@link Hit#pos()} is an absolute world block
 * position. The visor projects the edges with {@link FcsProjection}, in world
 * coordinates.
 *
 * <p><b>Memory bounds.</b> The pending list holds at most the number of ore cells in the sphere.
 * The shown list holds at most {@link #MAX_SHOWN} hits. The colour and label caches hold one entry
 * per block type.
 *
 * <p><b>Rendering.</b> The visor draws the outline of each vein ({@link CellOutline}) in the ore
 * colour, in screen space with no depth test. Thus it shows through rock.
 *
 * <p><b>Thread.</b> Call all methods on the client thread only.
 */
public final class OreScanner {
    private OreScanner() {}

    /** Scan sphere radius in blocks at level 1 ({@link Figure#ORE_RADIUS} has the others). */
    public static final int RADIUS = 16;
    /** Radius of the sweep that runs now (fixed for the whole sweep; the first switch-on scan uses {@link #RADIUS}). */
    private static int sweepRadius = RADIUS;
    /** 0.1.10.1: radius of the sweep that made {@link #shown} (the echo and the cell fade use it). */
    private static int shownRadius = RADIUS;
    /** 0.1.10.1 Mk.II: the ore tag filter (null = all ores); the filter of the sweep that runs now. */
    @org.jetbrains.annotations.Nullable private static TagKey<Block> filter, sweepFilter;

    /** 0.1.10.1: radius of the sweep that runs now. */
    public static int radius() { return sweepRadius; }

    private static int level() {
        var p = Minecraft.getInstance().player;
        return p == null ? 1 : Math.max(1, SuitModules.level(p, SuitModuleType.ORE_SCANNER));
    }
    /** Radius for the next sweep. */
    private static int targetRadius() { return Math.max(4, Figure.ORE_RADIUS.i(level())); }
    /** The scanner of the local wearer filters its ores (from level 2 on). */
    public static boolean filters() { return level() >= 2; }

    /** 0.1.10.1 Mk.II: the ore tag filter, or null for all ores (a Mk.I scanner ignores it). */
    @org.jetbrains.annotations.Nullable
    public static TagKey<Block> filter() {
        return filter;
    }

    /** Short name of the filter: "ALL" or the tag path after "ores/" in upper case ("DIAMOND"). */
    public static String filterName() {
        if (filter == null) return "ALL";
        String p = filter.location().getPath();
        return p.substring(p.indexOf('/') + 1).toUpperCase(Locale.ROOT);
    }

    /**
     * 0.1.10.1 Mk.II: steps the filter through all ores and every common ore tag ({@code c:ores/*})
     * that the game knows (the server sends the tags, so ores of other mods with the common tags
     * are in the list). The scan starts again with a pulse.
     */
    public static void cycleFilter(int direction) {
        List<TagKey<Block>> options = new ArrayList<>();
        options.add(null);
        BuiltInRegistries.BLOCK.getTagNames()
            .filter(t -> t.location().getNamespace().equals("c") && t.location().getPath().startsWith("ores/"))
            .sorted((a, b) -> a.location().getPath().compareTo(b.location().getPath()))
            .forEach(options::add);
        int i = Math.max(0, options.indexOf(filter));
        filter = options.get(Math.floorMod(i + direction, options.size()));
        wasActive = false;                 // the next tick scans the sphere at once and pulses
        cursor = 0;
    }

    /** Ticks for one full sweep of the scan cube. */
    public static final int SWEEP_TICKS = 50;
    /** Maximum number of hits that the scanner keeps and draws, nearest to the sweep centre first. */
    public static final int MAX_SHOWN = 384;

    /**
     * One ore block.
     *
     * @param pos   the absolute world block position.
     * @param color the ore colour, 0xRRGGBB.
     * @param label the short HUD name of the ore, for example "IRON".
     */
    public record Hit(BlockPos pos, int color, String label) { }

    /** Colour per block type. One entry per block type, so the size has a limit. */
    private static final Map<Block, Integer> COLORS = ClientState.perReload(new IdentityHashMap<>());
    /** Label per block type. One entry per block type, so the size has a limit. */
    private static final Map<Block, String> LABELS = ClientState.perReload(new IdentityHashMap<>());
    /** Result of the last full sweep. Immutable. Sorted by distance to the sweep centre. */
    private static List<Hit> shown = List.of();
    /** Hits of the sweep that runs now. They go to {@link #shown} when the sweep ends. */
    private static final List<Hit> pending = ClientState.perLevel(new ArrayList<>());
    /** Centre of the sweep that runs now, in world block coordinates. */
    private static BlockPos centre = BlockPos.ZERO;
    /** Index of the next cube cell to test, 0 .. 35 936. 0 means that a new sweep starts. */
    private static int cursor;
    /** Wall-clock start time of the sweep that runs now, in milliseconds. */
    private static long sweepStart;
    static {
        ClientState.onLevelEnd(OreScanner::reset);
    }

    /** Echo wavefront: time in milliseconds that the sonar pulse needs to reach {@link #RADIUS}. */
    public static final long ECHO_MS = 1600;
    /** Wall-clock start time of the last pulse, in milliseconds. The start value means "no pulse". */
    private static long echoStart = -100_000;
    /** True while the unit is on. {@link #tick} uses it to find the first tick after switch-on. */
    private static boolean wasActive;

    /** Hits of the last full sweep, nearest to the sweep centre first. */
    public static List<Hit> hits() { return shown; }
    /** Wall-clock start time of the last pulse, in milliseconds. */
    public static long echoStartMs() { return echoStart; }
    /**
     * Progress of the running echo, from 0 to 1. It stays at 1 for 900 ms after the wavefront
     * reaches {@link #RADIUS}, while the echo fades. It is -1 when no echo runs.
     */
    public static float echoProgress() {
        long age = System.currentTimeMillis() - echoStart;
        return age < 0 || age > ECHO_MS + 900 ? -1F : Math.min(1F, age / (float) ECHO_MS);
    }
    /** Wall-clock start time of the sweep that runs now, in milliseconds. */
    public static long sweepStartMs() { return sweepStart; }

    /** Travel of the scanning head on the current local sweep, returning before the next pass. */
    static float probe(float partial) {
        if (!wasActive) return 0F;
        int side = sweepRadius * 2 + 1;
        float progress = cursor / (float) (side * side * side) + partial / SWEEP_TICKS;
        return .5F - .5F * (float) Math.cos(progress * 2 * Math.PI);
    }
    /** Centre of the sweep that runs now, in world block coordinates. */
    public static BlockPos centre() { return centre; }

    /**
     * Removes all hits and stops the sweep. {@code FcsClient} calls it on each tick while the unit
     * is off. It does not stop a running echo.
     */
    public static void reset() {
        wasActive = false;
        shown = List.of();
        pending.clear();
        cursor = 0;
    }

    /**
     * Client tick while the scanner unit is on. Call it one time per tick.
     *
     * @param level     the client level. It must not be null.
     * @param playerPos the block position of the player. The next sweep uses it as the centre.
     */
    public static void tick(ClientLevel level, BlockPos playerPos) {
        if (!wasActive) {
            // switched on: scan the whole sphere in this tick. Thus the first pulse has hits to show.
            wasActive = true;
            cursor = 0;
            fullScan(level, playerPos);
            pulse();
            return;
        }
        sweep(level, playerPos, false);
    }

    /**
     * Starts a sonar pulse: the echo sound, the echo wavefront and the glitch burst. The scanner
     * starts a pulse only when the unit comes on. Later sweeps change the hits without a pulse.
     */
    public static void pulse() {
        echoStart = System.currentTimeMillis();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(
                mio_icif_sounds.FCS_ECHO.get(), 1.0F, 0.55F));
        }
    }

    private static void fullScan(ClientLevel level, BlockPos playerPos) {
        sweep(level, playerPos, true);
    }

    /**
     * Tests the next part of the scan cube.
     *
     * <p>The cell index {@code i} maps to an offset from the centre:
     * {@code dx = i % side - RADIUS}, {@code dz = (i / side) % side - RADIUS},
     * {@code dy = i / side^2 - RADIUS}. The method skips cells out of the sphere, cells in
     * chunks that are not loaded, and cells that are not ore.
     *
     * <p>At the end of a sweep, the method sorts the hits by distance to the centre of the centre
     * block. It keeps the nearest {@link #MAX_SHOWN} as the new {@link #shown} list.
     *
     * @param all true to test all cells in this call, false to test one tick budget of cells.
     */
    private static void sweep(ClientLevel level, BlockPos playerPos, boolean all) {
        if (cursor == 0) {                                              // 0.1.10.1: fixed for the whole sweep
            sweepRadius = all ? RADIUS : targetRadius();
            sweepFilter = filters() ? filter : null;
        }
        int rad = sweepRadius;
        int side = rad * 2 + 1;
        int total = side * side * side;
        if (cursor == 0) {
            // new sweep: fix the centre for the full sweep
            centre = playerPos;
            pending.clear();
            sweepStart = System.currentTimeMillis();
        }
        // tick budget: total / SWEEP_TICKS, rounded up, so that a sweep ends in SWEEP_TICKS ticks
        int perTick = all ? total : (total + SWEEP_TICKS - 1) / SWEEP_TICKS;
        int end = Math.min(total, cursor + perTick);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int r2 = rad * rad;
        for (int i = cursor; i < end; i++) {
            int dx = i % side - rad, dz = (i / side) % side - rad, dy = i / (side * side) - rad;
            if (dx * dx + dy * dy + dz * dz > r2) continue;
            m.set(centre.getX() + dx, centre.getY() + dy, centre.getZ() + dz);
            if (!level.isLoaded(m)) continue;
            BlockState state = level.getBlockState(m);
            if (state.isAir() || !isOre(state) || sweepFilter != null && !state.is(sweepFilter)) continue;
            Block block = state.getBlock();
            pending.add(new Hit(m.immutable(), color(block), label(block)));
        }
        cursor = end;
        if (cursor >= total) {
            Vec3 eye = Vec3.atCenterOf(centre);
            pending.sort((a, b) -> Double.compare(a.pos.distToCenterSqr(eye), b.pos.distToCenterSqr(eye)));
            shown = List.copyOf(pending.size() > MAX_SHOWN ? pending.subList(0, MAX_SHOWN) : pending);
            shownRadius = rad;
            cursor = 0;
        }
    }

    /**
     * Tests a block state for ore. Ore is a block in the common {@code c:ores} tag, or ancient
     * debris. Thus ores of other mods count when they use the common tag.
     */
    public static boolean isOre(BlockState state) {
        return state.is(Tags.Blocks.ORES) || state.is(Blocks.ANCIENT_DEBRIS);
    }

    /**
     * Ore colour from the registry path of the block, as 0xRRGGBB. The method finds a metal name in
     * the path. Thus it also works for ores of other mods with the same metal. The first name that
     * matches wins. The colour is white when no name matches. The result is cached per block type.
     */
    public static int color(Block block) {
        return COLORS.computeIfAbsent(block, b -> {
            String p = BuiltInRegistries.BLOCK.getKey(b).getPath();
            if (p.contains("diamond")) return 0x5CF2FF;
            if (p.contains("emerald")) return 0x3DFF6E;
            if (p.contains("ancient_debris") || p.contains("netherite")) return 0xB06BFF;
            if (p.contains("gold")) return 0xFFD23F;
            if (p.contains("redstone")) return 0xFF3B30;
            if (p.contains("lapis")) return 0x3D6BFF;
            if (p.contains("copper")) return 0xFF8A4C;
            if (p.contains("iron")) return 0xE8C4A8;
            if (p.contains("coal")) return 0x8A8F96;
            if (p.contains("quartz")) return 0xF4F0E8;
            if (p.contains("uranium")) return 0x9DFF3D;
            if (p.contains("thorium")) return 0x3DFFD8;
            if (p.contains("tin")) return 0xC9D6E0;
            if (p.contains("lead")) return 0x7C83B8;
            if (p.contains("silver")) return 0xD8E4F0;
            if (p.contains("iridium")) return 0xF0F0FF;
            return 0xFFFFFF;
        });
    }

    /**
     * Short HUD label from the registry path of the block, in upper case. The method removes the
     * prefixes and suffixes "deepslate_", "nether_", "_ore", "ore_" and "block_", and any folder
     * part before the last '/'. Example: "deepslate_iron_ore" becomes "IRON". The result is cached
     * per block type.
     */
    public static String label(Block block) {
        return LABELS.computeIfAbsent(block, b -> {
            String p = BuiltInRegistries.BLOCK.getKey(b).getPath();
            p = p.replace("deepslate_", "").replace("nether_", "").replace("_ore", "").replace("ore_", "").replace("block_", "");
            int slash = p.lastIndexOf('/');
            if (slash >= 0) p = p.substring(slash + 1);
            return p.toUpperCase(Locale.ROOT);
        });
    }

    /**
     * One hit for each label, for the HUD list. For each label, the method takes the first hit in
     * {@link #shown}. That is the hit nearest to the sweep centre, not always the hit nearest to the
     * player. Then it sorts these hits by distance to the player feet, nearest first.
     *
     * @param max the maximum number of hits to return.
     */
    public static List<Hit> nearestPerKind(int max) {
        Map<String, Hit> best = new HashMap<>();
        for (Hit h : shown) best.putIfAbsent(h.label, h);
        List<Hit> list = new ArrayList<>(best.values());
        Vec3 eye = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.position() : Vec3.ZERO;
        list.sort((a, b) -> Double.compare(a.pos.distToCenterSqr(eye), b.pos.distToCenterSqr(eye)));
        return list.size() > max ? list.subList(0, max) : list;
    }

    // ------------------------------------------------------------------ 0.1.11.444: on the visor

    /** The outline of the veins in {@link #shown}, made once for each scan. */
    private static List<CellOutline.Edge> outline = List.of();
    private static List<Hit> outlined = List.of();

    private static List<CellOutline.Edge> outline() {
        if (outlined == shown) return outline;
        outlined = shown;
        int[] cells = new int[shown.size() * 4];
        for (int i = 0; i < shown.size(); i++) {
            Hit h = shown.get(i);
            cells[i * 4] = h.pos.getX();
            cells[i * 4 + 1] = h.pos.getY();
            cells[i * 4 + 2] = h.pos.getZ();
            // two ores may have one colour: the block counts too, in the bits over the colour
            cells[i * 4 + 3] = Math.floorMod(h.label.hashCode(), 127) << 24 | h.color & 0xFFFFFF;
        }
        return outline = CellOutline.of(cells);
    }

    /**
     * The veins, seen through rock. A pulse runs out from the wearer as a front (its radius grows evenly and stops at the reach of
     * the scan); what it passes lights up and stays. After that only the nearest vein of each kind has a name.
     */
    public static void draw(HudInk ink, Visor.Frame f) {
        if (shown.isEmpty() && echoStart <= 0) return;
        long age = System.currentTimeMillis() - echoStart;
        float front = age < 0 ? shownRadius : Math.min(shownRadius + 2, shownRadius * age / (float) ECHO_MS);
        Vec3 origin = Vec3.atCenterOf(centre), cam = FcsProjection.camera();
        ink.push();
        ink.gui();
        if (age >= 0 && age < ECHO_MS + 900) wavefront(ink, origin, front, age);
        float w = f.guiW(), h = f.guiH();
        float[] a = new float[2], b = new float[2];
        for (CellOutline.Edge e : outline()) {
            double x = e.x(), y = e.y(), z = e.z();
            for (int i = 0; i < e.length(); i++) {   // block by block: the front lights them one after the other
                double x1 = x + (e.axis() == 0 ? 1 : 0), y1 = y + (e.axis() == 1 ? 1 : 0), z1 = z + (e.axis() == 2 ? 1 : 0);
                double from = Math.sqrt(origin.distanceToSqr((x + x1) / 2, (y + y1) / 2, (z + z1) / 2));
                if (from <= front && FcsProjection.projectInto(x, y, z, a) && FcsProjection.projectInto(x1, y1, z1, b)
                        && Math.max(a[0], b[0]) > 0 && Math.min(a[0], b[0]) < w && Math.max(a[1], b[1]) > 0 && Math.min(a[1], b[1]) < h) {
                    float since = (float) (age - from / shownRadius * ECHO_MS) / 420F, flash = since < 0 || since > 1 ? 0 : (1 - since) * (1 - since);
                    float far = (float) Math.max(0.38, 1 - Math.sqrt(cam.distanceToSqr(x, y, z)) / shownRadius * 0.55);
                    ink.hair(a[0], a[1], b[0], b[1], 0.9F + 1.6F * flash, FlightRing.mix(e.kind() & 0xFFFFFF, 0xFFFFFF, flash), Math.min(1, far + flash));
                }
                x = x1;
                y = y1;
                z = z1;
            }
        }
        ink.pop();
        if (age > ECHO_MS) names(ink, f, cam);
        if (age >= 0 && age < 700 && !f.calm)   // the echo comes back from all sides
            ink.rim(HudInk.RIM_WAVE, f.order, 0, HudInk.PI, 0.22F, 0.9F, age / 1000F, 0.5F, HudInk.BLUE, 0.5F * (1 - age / 700F));
    }

    /** The front as three great circles that grow. */
    private static void wavefront(HudInk ink, Vec3 o, float r, long age) {
        float left = age < ECHO_MS ? 1 : Math.max(0, 1 - (age - ECHO_MS) / 900F);
        if (left <= 0 || r < 0.5F) return;
        SensorHud.circle(ink, o, SensorHud.X, SensorHud.Z, r, 0, HudInk.TAU, 1.5F, HudInk.BLUE, 0.6F * left);
        for (double tilt : new double[]{Math.PI / 5, -Math.PI / 5}) {
            double ring = Math.cos(tilt) * r;
            SensorHud.circle(ink, o.add(0, Math.sin(tilt) * r, 0), SensorHud.X, SensorHud.Z, ring, 0, HudInk.TAU, 0.8F, HudInk.BLUE, 0.34F * left);
        }
        // behind the front its last waves
        for (int k = 1; k < 4; k++) if (r > k * 1.4F + 0.5F)
            SensorHud.circle(ink, o, SensorHud.X, SensorHud.Z, r - k * 1.4F, 0, HudInk.TAU, 0.8F, HudInk.BLUE, 0.3F * left / k);
    }

    private static void names(HudInk ink, Visor.Frame f, Vec3 cam) {
        for (Hit hit : nearestPerKind(f.detail ? 8 : 4)) {
            Vec3 c = Vec3.atCenterOf(hit.pos);
            float[] p = FcsProjection.project(c.x, c.y + 0.5, c.z);
            if (p == null || p[0] < 0 || p[0] > f.guiW() || p[1] < 0 || p[1] > f.guiH()) continue;
            ink.push();
            ink.at(p[0], p[1]);
            ink.line(0, 0, 5, -5, 0.9F, hit.color, 0.8F);
            float size = 5, y = -6 - ink.height(size) / 2;
            float x = ink.text(f.mc.level.getBlockState(hit.pos).getBlock().getName(), 7, y, size, 0, hit.color, 0.92F);
            ink.digits(Integer.toString((int) Math.round(c.distanceTo(cam))), x + 4, -8.6F, 5.2F, 0, HudInk.REST, 0.85F);
            ink.pop();
        }
    }
}
