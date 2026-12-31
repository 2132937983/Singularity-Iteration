package sitest.lab;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_Semifluid_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_semifluid_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_stirling_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_diesel_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_geo_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_steam_turbine;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_stirling_generator;
import com.miophas.singularity_iteration.common.blockentity.mio_icif_Thermal_Generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_centrifuge_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_washer_elc;
import com.miophas.singularity_iteration.common.energy.IncineratorPhysics;
import com.miophas.singularity_iteration.common.energy.SteamPhysics;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.CompressorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.ElectricFurnaceBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.ExtractorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.solar.SolarPanel;
import com.miophas.singularity_iteration.common.machine.solar.SolarPanelBlockEntity;
import com.miophas.singularity_iteration.common.machine.storage.StorageTier;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DispatchRule;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode.DispatchMode;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_solid_heat_generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_generator;
import com.miophas.singularity_iteration.common.energy.BoilerHeat;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongToDoubleFunction;

/**
 * 0.1.11.455: the industrial lab ({@code tools/industrial_lab/README.md}): the same tasks on the rules and numbers of 0.1.11.454
 * and on those of this version, without the game. The new side reads the machines' own constants, recipes, solar model, drive
 * model and grid distributor; the old numbers are written down here. {@code ./gradlew industrialLab} writes the page.
 */
public final class IndustrialLab {
    /** One line of the comparison. {@code more}: a larger number is better. */
    record Line(String scene, String what, String unit, double before, double after, boolean more, String note) {
        double gain() { return before == 0 ? 0 : more ? after / before - 1 : before / after - 1; }
        boolean worse() { return more ? after < before - 1e-9 : after > before + 1e-9; }
    }
    record Series(String scene, String title, String unit, double step, double[] before, double[] after, String nameBefore, String nameAfter) { }

    final List<Line> lines = new ArrayList<>();
    final List<Series> series = new ArrayList<>();
    final List<String> notes = new ArrayList<>();
    static final double COAL_TICKS = 1600;

    // ---- machines ----------------------------------------------------------------------------------------------------

    static LabMachine.Job job(String in, double n, String out, double m, int ticks, long eu) {
        return new LabMachine.Job(Map.of(in, n), Map.of(out, m), ticks, eu);
    }

    /** The time of a recipe as this version ships it. */
    static int time(String recipe) {
        try (var in = IndustrialLab.class.getResourceAsStream("/data/mio_icif/recipe/" + recipe + ".json")) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().get("processingtime").getAsInt();
        } catch (Exception e) {
            throw new IllegalStateException(recipe, e);
        }
    }

    static LabMachine.Spec macerator(boolean now) {
        return new LabMachine.Spec("打粉机", 1200, 32, 0, 0.25, now
            ? job("粗铁矿", 1, "铁粉", 2, MaceratorBlockEntity.DEFAULT_WORK_TIME, MaceratorBlockEntity.DEFAULT_ENERGY_PER_TICK)
            : job("粗铁矿", 1, "铁粉", 2, 300, 2));
    }
    static LabMachine.Spec crusher(boolean now) {
        return new LabMachine.Spec("高级打粉机", 1710, 128, now ? 0 : 100, now ? AdvancedMaceratorBlockEntity.ROTOR_BONUS : 0, now
            ? job("粗铁矿", 1, "铁粉", 2, AdvancedMaceratorBlockEntity.DEFAULT_WORK_TIME, AdvancedMaceratorBlockEntity.DEFAULT_ENERGY_PER_TICK)
            : job("粗铁矿", 1, "铁粉", 2, 40, 12));
    }
    static LabMachine.Spec furnace(boolean now) {
        return new LabMachine.Spec("电炉", 600, 32, now ? 0 : 107, now ? ElectricFurnaceBlockEntity.LINING_BONUS : 0,
            job("铁粉", 1, "铁锭", 1, now ? ElectricFurnaceBlockEntity.DEFAULT_COOK_TIME : 100, ElectricFurnaceBlockEntity.DEFAULT_ENERGY_PER_TICK));
    }
    static LabMachine.Spec former(boolean now) {
        return new LabMachine.Spec("金属成型机", mio_icif_metal_former.DEFAULT_CAPACITY, 32, 0, 0.25,
            job("铁锭·轧", 1, "铁板", 1, now ? time("metal_former/rolling/iron_ingot_to_plate") : 200, mio_icif_metal_former.DEFAULT_ENERGY_PER_TICK),
            job("铜板·切", 1, "铜线", 3, now ? time("metal_former/cutting/copper_plate_to_cable") : 200, mio_icif_metal_former.DEFAULT_ENERGY_PER_TICK));
    }
    static LabMachine.Spec extractor(boolean now) {
        return new LabMachine.Spec("提取机", 600, 32, 0, 0.25, job("橡胶木", 1, "橡胶", 1, now ? time("extractor/rubber_wood_to_rubber") : 300,
            ExtractorBlockEntity.DEFAULT_ENERGY_PER_TICK));
    }
    static LabMachine.Spec compressor(boolean now) {
        return new LabMachine.Spec("压缩机", 18_600, 32, 0, 0.25, job("铁板·压", 9, "致密铁板", 1, now ? time("compressor/iron_plate_to_dense") : 400, 20));
    }
    static LabMachine.Spec washer(boolean now) {
        return new LabMachine.Spec("洗矿机", 8000, 128, 0, 0.25, job("粉碎铁矿", 1, "纯净铁矿", 1, now ? mio_icif_washer_elc.DEFAULT_WORK_TIME : 400,
            mio_icif_washer_elc.DEFAULT_ENERGY_PER_TICK));
    }
    static LabMachine.Spec centrifuge(boolean now) {
        // the old one warmed up at minheat / 4 ticks and lost about 100 ticks to its rotor
        return new LabMachine.Spec("离心机", mio_icif_centrifuge_elc.DEFAULT_CAPACITY, 128, now ? 0 : 475, now ? mio_icif_centrifuge_elc.ROTOR_BONUS : 0,
            job("纯净铁矿", 1, "铁粉", 1, now ? mio_icif_centrifuge_elc.DEFAULT_WORK_TIME : 500, mio_icif_centrifuge_elc.DEFAULT_ENERGY_PER_TICK));
    }

    // ---- a plant -----------------------------------------------------------------------------------------------------

    static final class Plant {
        final boolean now;
        final LabGrid grid;
        final List<LabMachine> machines = new ArrayList<>();
        final Map<String, Double> stock = new HashMap<>();
        final Map<String, String> hands = new LinkedHashMap<>();
        long tick;
        double startStored;
        /** Blocks of copper cable between the sources and the machines, at LV: .2 EU for a packet of 32 and block. */
        Plant(boolean now, DispatchMode mode, int reserve, int blocks) { this.now = now; grid = new LabGrid(mode, reserve, blocks * 0.2 / 32); }

        Plant maker(String name, double old, double fresh, long capacity, long rate, boolean fuel) {
            double eu = now ? fresh : old;
            grid.makers.add(new LabGrid.Maker(name, capacity, rate, 32, fuel, t -> eu));
            return this;
        }
        /** The thermal generator: the old one gave its 10 EU/t only after 200 warm ticks; the new one starts at 16 and gains a quarter. */
        Plant thermal(int count) {
            for (int i = 0; i < count; i++) {
                double rated = now ? mio_icif_Thermal_Generator.RATED_OUTPUT : 10;
                LongToDoubleFunction eu = t -> now ? rated * (1 + mio_icif_Thermal_Generator.HEAT_BONUS * Math.min(1, t / 200.0)) : rated * Math.min(1, t / 200.0);
                grid.makers.add(new LabGrid.Maker("火力发电机", now ? 6000 : 4000, 32, 32, true, eu));
            }
            return this;
        }
        Plant solar(SolarPanel panel, int old, int count) {
            for (int i = 0; i < count; i++) {
                int power = now ? panel.dayPower : old;
                grid.makers.add(new LabGrid.Maker("太阳能", panel.capacity, panel.voltage.powerRating, panel.voltage.powerRating, false,
                    t -> SolarPanelBlockEntity.evaluate(panel.profile, power, panel.corePower, t % 24000, SolarPanelBlockEntity.OPEN, 15, false, false, 0, 0, 0.8F).output()));
            }
            return this;
        }
        Plant store(StorageTier tier, int count, double fill) {
            for (int i = 0; i < count; i++) {
                var n = new LabGrid.Node(tier.name(), tier.capacity, tier.rate(), tier.rate());
                n.stored = Math.floor(tier.capacity * fill);
                grid.stores.add(n);
            }
            return this;
        }
        Plant machine(LabMachine.Spec spec, int count, int overclockers) {
            for (int i = 0; i < count; i++) { var m = new LabMachine(spec, now, overclockers); machines.add(m); grid.loads.add(m); }
            return this;
        }
        Plant give(String item, double n) { stock.merge(item, n, Double::sum); return this; }
        /** What the player carries from one machine to the next, at once. */
        Plant hand(String from, String to) { hands.put(from, to); return this; }

        void step() {
            if (tick == 0) startStored = grid.stored();
            for (var e : hands.entrySet()) {
                double n = Math.floor(stock.getOrDefault(e.getKey(), 0.0) + 1e-9);
                if (n > 0) { stock.merge(e.getKey(), -n, Double::sum); stock.merge(e.getValue(), n, Double::sum); }
            }
            grid.settle(tick);
            for (var m : machines) m.tick(tick, stock);
            tick++;
        }
        /** Ticks until {@code n} of {@code item} are there. */
        long until(String item, double n) {
            while (stock.getOrDefault(item, 0.0) < n - 1e-6) {
                step();
                if (tick > 2_000_000) throw new IllegalStateException(item + " never done");
            }
            return tick;
        }
        double used() { return machines.stream().mapToDouble(m -> m.used).sum(); }
        double burnt() { return grid.makers.stream().filter(m -> m.fuel).mapToDouble(m -> m.burnt).sum(); }
        /** EU that came from nowhere (above 0) or went nowhere (below). */
        double leak() { return grid.stored() + used() + grid.dissipated - startStored - grid.made(); }
    }

    interface Build { Plant plant(boolean now); }

    double worstLeak;

    private synchronized void check(Plant plant) { worstLeak = Math.max(worstLeak, Math.abs(plant.leak())); }

    private void task(String scene, String what, Build build, String item, double n, String note) {
        var old = build.plant(false);
        var now = build.plant(true);
        double before = old.until(item, n) / 20.0, after = now.until(item, n) / 20.0;
        check(old); check(now);
        lines.add(new Line(scene, what + "：用时", "秒", before, after, false, note));
        lines.add(new Line(scene, what + "：机器耗电", "EU", old.used(), now.used(), false, ""));
        if (old.burnt() > 0) lines.add(new Line(scene, what + "：烧掉的燃料", "煤", old.burnt() / 4000, now.burnt() / (now.now ? 6400 * 1.25 : 4000), false, "热态下每块煤 8,000 EU，旧版 4,000 EU"));
    }

    // ---- the scenes ----------------------------------------------------------------------------------------------------

    void start() {
        String a = "A 工业起点";
        Build one = now -> new Plant(now, DispatchMode.MERIT, 50, 5).thermal(1).store(StorageTier.BATBOX, 1, 0)
            .machine(macerator(now), 1, 0).machine(furnace(now), 1, 0).give("粗铁矿", 64);
        task(a, "第一组铁矿（64 粗铁 → 128 锭，1 台火力）", one, "铁锭", 128, "");
        task(a, "第一批板与电缆（24 铁板、36 铜线、12 橡胶）", now -> new Plant(now, DispatchMode.MERIT, 50, 5).thermal(1).store(StorageTier.BATBOX, 1, 0)
            .machine(former(now), 1, 0).machine(extractor(now), 1, 0).give("铁锭·轧", 24).give("铜板·切", 12).give("橡胶木", 12)
            .hand("橡胶", "成品").hand("铁板", "成品").hand("铜线", "成品"), "成品", 72, "");
        task(a, "一块致密铁板", now -> new Plant(now, DispatchMode.MERIT, 50, 5).thermal(1).machine(compressor(now), 1, 0).give("铁板·压", 9), "致密铁板", 1, "");
        // one machine on half of the power it wants: the old one stood and started, the new one runs on at the share that is paid
        task(a, "供电只有一半时加工 32 块铁板", now -> new Plant(now, DispatchMode.MERIT, 50, 0).maker("半功率电源", 5, 5, 200, 32, false)
            .machine(former(now), 1, 0).give("铁锭·轧", 32), "铁板", 32, "电源固定 5 EU/t，成型机额定 10 EU/t");
    }

    void solar() {
        String b = "B 太阳能与储能";
        int[] old = {1, 12, 96, 768, 7168, 48, 384, 3072};
        String[] names = {"太阳能发电机", "高级太阳能板", "混合太阳能板", "终极混合太阳能板", "量子太阳能板", "METS 高级", "光子共振", "终极光子共振"};
        for (var p : SolarPanel.values()) {
            double before = 0, after = 0;
            for (int t = 0; t < 24000; t++) { before += out(p, old[p.ordinal()], t); after += out(p, p.dayPower, t); }
            lines.add(new Line(b, names[p.ordinal()] + "：晴天一天", "EU", before, after, true, ""));
        }
        double[] was = new double[96], is = new double[96];
        for (int i = 0; i < 96; i++) { was[i] = out(SolarPanel.ADVANCED, 12, i * 250); is[i] = out(SolarPanel.ADVANCED, SolarPanel.ADVANCED.dayPower, i * 250); }
        series.add(new Series(b, "高级太阳能板一天的出力", "EU/t", 250 / 1000.0, was, is, "旧版", "新版"));
        // a small base for three days: six panels, a CESU, one thermal generator behind it
        double[][] fill = new double[2][];
        double[] coal = new double[2];
        int k = 0;
        for (var mode : new DispatchMode[] {DispatchMode.MERIT, DispatchMode.SMART}) {
            var p = new Plant(true, mode, 30, 0).solar(SolarPanel.ADVANCED, 12, 6).thermal(2).store(StorageTier.CESU, 2, 0.5);
            var load = new LabGrid.Node("常用负载", 1200, 40, 32);
            p.grid.loads.add(load);
            fill[k] = new double[144];
            double served = 0;
            for (int t = 0; t < 72000; t++) {
                p.step();
                double take = Math.min(30, Math.floor(load.stored));
                load.stored -= take; served += take;
                if (t % 500 == 0) fill[k][t / 500] = 100 * (p.grid.stores.get(0).stored + p.grid.stores.get(1).stored) / (2.0 * StorageTier.CESU.capacity);
            }
            double kept = p.grid.stores.get(0).stored + p.grid.stores.get(1).stored - StorageTier.CESU.capacity;
            coal[k] = (p.burnt() - kept) / 8000;
            if (served < 30 * 71900) throw new IllegalStateException(mode + " starved the load: " + served);
            k++;
        }
        lines.add(new Line(b, "三天 30 EU/t 常用负载的耗煤：原次序 → 智能次序", "煤", coal[0], coal[1], false, "同为新版数值；已扣除三天后储能多出或少掉的电；终端里可选，默认不变。保留线 30 %"));
        series.add(new Series(b, "两台 CESU 的存量（三天）", "%", 0.5, fill[0], fill[1], "原次序", "智能次序"));
    }

    private static double out(SolarPanel p, int power, long t) {
        return SolarPanelBlockEntity.evaluate(p.profile, power, p.corePower, t, SolarPanelBlockEntity.OPEN, 15, false, false, 0, 0, 0.8F).output();
    }

    void base() {
        String c = "C 中级基地";
        task(c, "自动矿物线（256 粗铁 → 512 锭，2 打粉 4 电炉，各 2 超频）", now -> new Plant(now, DispatchMode.MERIT, 50, 8)
            .maker("地热发电机", 20, mio_icif_geo_generator.ENERGY_GENERATION_RATE, now ? mio_icif_geo_generator.ENERGY_CAPACITY : 2400, now ? 64 : 32, true)
            .maker("半流质发电机", 16, mio_icif_Semifluid_generator.ENERGY_GENERATION_RATE, 32_000, now ? 48 : 16, true)
            .store(StorageTier.CESU, 1, 0.1).machine(macerator(now), 2, 2).machine(furnace(now), 4, 2).give("粗铁矿", 256), "铁锭", 512, "地热 + 半流质供电");
        task(c, "高级打粉机磨 256 粗铁", now -> new Plant(now, DispatchMode.MERIT, 50, 0).maker("电源", 128, 128, 10_000, 128, false)
            .machine(crusher(now), 1, 0).give("粗铁矿", 256), "铁粉", 512, "");
        task(c, "洗矿 + 离心 64 份", now -> new Plant(now, DispatchMode.MERIT, 50, 0).maker("电源", 128, 128, 10_000, 256, false)
            .machine(washer(now), 1, 0).machine(centrifuge(now), 1, 0).give("粉碎铁矿", 64), "铁粉", 64, "");
        for (int n : new int[] {0, 4, 8, 12}) {
            var was = LabMachine.timing(100, 3, n, LabMachine.OLD_POWER);
            var is = LabMachine.timing(ElectricFurnaceBlockEntity.DEFAULT_COOK_TIME, 3, n, MachineUpgradeStats.OVERCLOCKER_ENERGY_MULTIPLIER);
            lines.add(new Line(c, "电炉装 " + n + " 个超频：每分钟产出", "个", 1200.0 * was.operations() / was.ticks(),
                1200.0 * is.operations() / is.ticks() * (1 + ElectricFurnaceBlockEntity.LINING_BONUS), true, "供电充足、热态"));
            lines.add(new Line(c, "电炉装 " + n + " 个超频：每次耗电", "EU", was.energyPerTick() * (double) was.ticks() / was.operations(),
                is.energyPerTick() * (double) is.ticks() / is.operations() / (1 + ElectricFurnaceBlockEntity.LINING_BONUS), false, ""));
        }
    }

    void fuel() {
        String d = "D 燃料与蒸汽";
        double oldHeat = 8000, coalHeat = COAL_TICKS / 4.0 * mio_icif_solid_heat_generator.HEAT_GENERATION_RATE, stirling = mio_icif_stirling_generator.EU_PER_HU;
        double advanced = mio_icif_advanced_stirling_generator.EU_PER_CONVERSION / (double) mio_icif_advanced_stirling_generator.HU_PER_CONVERSION;
        double steam = SteamPhysics.euPerMb(SteamPhysics.STEAM, SteamPhysics.ATMOSPHERE, SteamPhysics.TURBINE_EFFICIENCY) * mio_icif_steam_turbine.YIELD;
        double vacuum = SteamPhysics.euPerMb(SteamPhysics.STEAM, SteamPhysics.VACUUM, SteamPhysics.TURBINE_EFFICIENCY) * mio_icif_steam_turbine.YIELD;
        lines.add(new Line(d, "一块煤：火力发电机", "EU", 4000, COAL_TICKS / 4 * mio_icif_Thermal_Generator.RATED_OUTPUT * (1 + mio_icif_Thermal_Generator.HEAT_BONUS), true, "热态；冷态 6,400"));
        lines.add(new Line(d, "一块煤：焚烧发电机", "EU", 4000, 4000 * (1 + IncineratorPhysics.HOT_BONUS), true, "热炉膛；旧版冷炉膛为 0"));
        lines.add(new Line(d, "一块煤：固体热机 → 斯特林", "EU", oldHeat * 0.5, coalHeat * stirling, true, "设计工况"));
        lines.add(new Line(d, "一块煤：固体热机 → 高级斯特林", "EU", oldHeat * 0.85, coalHeat * advanced, true, "设计工况"));
        lines.add(new Line(d, "一块煤：锅炉 → 蒸汽轮机，排空", "EU", 4000, coalHeat * steam, true, "不含开炉热量"));
        lines.add(new Line(d, "一块煤：锅炉 → 蒸汽轮机 + 冷凝器", "EU", 6400, coalHeat * vacuum, true, "不含开炉热量"));
        // from cold: the old boiler took 160,000 HU to boil, and gave a mB of steam for each HU after that
        lines.add(new Line(d, "64 块煤：冷锅炉 → 蒸汽轮机，排空", "EU", (64 * oldHeat - 160_000) * 0.5, boil(64 * coalHeat, 160, 0) * steam, true, "160 HU/t 供热，逐刻模拟，含开炉热量和停火后的余热产汽"));
        lines.add(new Line(d, "一块煤：锅炉 → 蒸汽隧道，无转子", "EU", 4000, coalHeat * mio_icif_block_steam_turbine_rotor.BASE_STEP_EU / 1024.0, true, ""));
        lines.add(new Line(d, "一台蒸汽轮机的最大输出", "EU/t", 64, mio_icif_steam_turbine.MAX_OUTPUT, true, ""));
        lines.add(new Line(d, "一桶熔岩：地热发电机", "EU", 10_000, mio_icif_geo_generator.ENERGY_PER_BUCKET, true, ""));
        lines.add(new Line(d, "1 mB 柴油：柴油发电机", "EU", 240, mio_icif_diesel_generator.EU_PER_MB, true, ""));
        lines.add(new Line(d, "柴油发电机输出", "EU/t", 120, 80 * mio_icif_diesel_generator.PRODUCTION_MULTIPLIER, true, ""));
        lines.add(new Line(d, "高级半流质发电机输出", "EU/t", 36, mio_icif_advanced_semifluid_generator.ENERGY_GENERATION_RATE, true, ""));
    }

    /** mB of steam from {@code heat} HU, given at {@code rate} HU/t to a cold boiler with more water than it needs. */
    private static double boil(double heat, int rate, int bar) {
        double celsius = 20, boiling = 100 + bar / 220.0 * 274, price = mio_icif_steam_generator.huPerMb(bar);
        long steam = 0;
        for (int feed = 100; heat > 0 || BoilerHeat.steamsOn(celsius, boiling, price, feed); ) {
            long in = Math.min((long) Math.min(rate, heat), BoilerHeat.room(celsius, boiling, price, celsius < 99.9999 ? 0 : feed, 0, false));
            if (heat > 0 && in <= 0) break;
            var step = BoilerHeat.step(celsius, boiling, price, in, celsius < 99.9999 ? 0 : feed);
            celsius = step.celsius();
            heat -= in;
            steam += step.water();
        }
        return (double) steam * mio_icif_steam_generator.STEAM_EXPANSION;
    }

    /** Many sources, storage blocks and machines on one run: the time of a settlement, and what the shares look like when a fifth is missing. */
    void stress() {
        String f = "F 极限压力";
        var p = new Plant(true, DispatchMode.SMART, 50, 4);
        for (int i = 0; i < 200; i++) p.maker("源 " + i, 24, 24, 2000, 64, i % 2 == 0);
        p.store(StorageTier.CESU, 40, 0);
        p.machine(former(true), 300, 2);
        for (int i = 0; i < 300; i++) p.give("铁锭·轧", 200);
        for (int i = 0; i < 400; i++) p.step();
        long started = System.nanoTime();
        for (int i = 0; i < 2000; i++) p.step();
        double micros = (System.nanoTime() - started) / 2000.0 / 1000;
        check(p);
        double least = 1e9, most = 0;
        for (var m : p.machines) { least = Math.min(least, m.used); most = Math.max(most, m.used); }
        notes.add(String.format(java.util.Locale.ROOT, "F：200 台发电机、40 台储能、300 台机器在一段线上，一刻（结算 + 全部机器）%.0f µs；供电只有需求的 %.0f %% 时，机器得到的电最多与最少相差 %.1f %%。",
            micros, 100 * 200 * 24.0 / (300 * 10 * 2.25), 100 * (most - least) / most));
        lines.add(new Line(f, "缺电时最少与最多一台机器的电量之比", "%", 100, 100 * least / most, true, "100 % = 完全平均"));
    }

    interface Machine { LabMachine.Spec spec(boolean now); }

    /** What a machine makes, and the EU for one operation, in ten minutes on a source of {@code eu} EU/t. */
    private double[] shift(Machine machine, boolean now, int overclockers, double eu) {
        var spec = machine.spec(now);
        var free = new LabMachine.Spec(spec.name(), spec.buffer(), 1_000_000, spec.warmUp(), spec.bonus(), spec.jobs()[0]);
        var plant = new Plant(now, DispatchMode.MERIT, 50, 0);
        plant.grid.makers.add(new LabGrid.Maker("电源", 4_000_000, 1_000_000, 1_000_000, false, t -> eu));
        plant.machine(free, 1, overclockers);
        for (var in : free.jobs()[0].in().entrySet()) plant.give(in.getKey(), 1e9);
        for (int t = 0; t < 12_000; t++) plant.step();
        check(plant);
        var m = plant.machines.get(0);
        return new double[] {m.operations, m.operations > 0 ? m.used / m.operations : Double.POSITIVE_INFINITY};
    }

    /**
     * A base of an older save after the update, nothing rebuilt: each machine with 0 to 16 overclockers, on the source it had, when
     * that gave all the machine wanted and when it gave three quarters, a half or a quarter of it. The line is the worst of the 24.
     */
    void oldSave() {
        // each machine is a world of its own: four at a time
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(Math.min(4, Runtime.getRuntime().availableProcessors()))) {
            var each = new ArrayList<java.util.concurrent.Future<List<Line>>>();
            for (Machine machine : List.<Machine>of(IndustrialLab::macerator, IndustrialLab::crusher, IndustrialLab::furnace, IndustrialLab::former, IndustrialLab::extractor,
                    IndustrialLab::compressor, IndustrialLab::washer, IndustrialLab::centrifuge)) each.add(pool.submit(() -> oldSave(machine)));
            for (var one : each) lines.addAll(one.get());
        } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<Line> oldSave(Machine machine) {
        String g = "G 老存档迁移";
        double[] worst = null, dearest = null;
        String at = "", dear = "";
        for (int n : new int[] {0, 2, 4, 8, 12, 16}) {
            var job = machine.spec(false).jobs()[0];
            double full = LabMachine.timing(job.ticks(), job.eu(), n, LabMachine.OLD_POWER).energyPerTick();
            for (int share : new int[] {100, 75, 50, 25}) {
                double[] old = shift(machine, false, n, full * share / 100), now = shift(machine, true, n, full * share / 100);
                String where = n + " 个超频、供电 " + share + " %";
                if (old[0] < 1) continue;   // too slow for one operation in the time
                if (worst == null || now[0] / old[0] < worst[1] / worst[0]) { worst = new double[] {old[0], now[0]}; at = where; }
                if (dearest == null || now[1] / old[1] > dearest[1] / dearest[0]) { dearest = new double[] {old[1], now[1]}; dear = where; }
            }
        }
        String name = machine.spec(true).name();
        return List.of(new Line(g, name + "：24 种配置里增产最少的一种", "次/10 分", worst[0], worst[1], true, at),
            new Line(g, name + "：24 种配置里省电最少的一种", "EU/次", dearest[0], dearest[1], false, dear));
    }

    void run() { start(); solar(); base(); fuel(); stress(); oldSave(); }

    public static void main(String[] args) throws Exception {
        long started = System.nanoTime();
        var lab = new IndustrialLab();
        lab.run();
        var out = Path.of(args[0]);
        Files.createDirectories(out);
        lab.notes.add(String.format(java.util.Locale.ROOT, "能量守恒：所有带设备的场景里，发出 = 用掉 + 线损 + 缓冲变化，最大误差 %.2e EU。", lab.worstLeak));
        var data = new LinkedHashMap<String, Object>();
        data.put("lines", lab.lines); data.put("series", lab.series); data.put("notes", lab.notes);
        var costs = Path.of(args[1]).resolve("costs.json");
        if (Files.exists(costs)) data.put("costs", JsonParser.parseString(Files.readString(costs)));
        String json = new GsonBuilder().disableHtmlEscaping().create().toJson(data);
        Files.writeString(out.resolve("results.json"), json);
        var csv = new StringBuilder("\uFEFF场景,任务,单位,旧版,新版,提升,说明\n");
        for (var l : lab.lines) csv.append(String.format(java.util.Locale.ROOT, "%s,\"%s\",%s,%.4g,%.4g,%.1f%%,\"%s\"%n", l.scene, l.what, l.unit, l.before, l.after, 100 * l.gain(), l.note));
        Files.writeString(out.resolve("results.csv"), csv);
        Files.writeString(out.resolve("index.html"), Files.readString(Path.of(args[1]).resolve("page.html")).replace("/*DATA*/null", json));
        for (var l : lab.lines) System.out.printf("%-14s %-40s %12.4g -> %12.4g %-5s %+.0f%% %s%n", l.scene, l.what, l.before, l.after, l.unit, 100 * l.gain(), l.worse() ? "WORSE" : "");
        lab.notes.forEach(System.out::println);
        System.out.printf("%.1f s, %s%n", (System.nanoTime() - started) / 1e9, out.resolve("index.html").toAbsolutePath());
    }
}
