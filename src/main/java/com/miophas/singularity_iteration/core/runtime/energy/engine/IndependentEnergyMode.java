// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

import com.miophas.singularity_iteration.core.runtime.CoreConfig;
import java.util.Locale;
import com.mojang.logging.LogUtils;

/**
 * One admission policy for numerical ownership and placement/load factories.
 * Properties are launch-time overrides; hot switching is unsupported.
 * The independently maintained engine is the default product implementation.
 *
 * <h2>Line loss (0.1.8.0)</h2>
 * {@link #lineLoss()}: the loss model of {@link FairShareDistributor}, the only distributor since 0.1.11.32 (the
 * legacy packet priority walk, {@code distributionMode = legacy}, and its {@code roundEnetLoss} were removed).
 * The default is {@link FairShareDistributor.LineLoss#LOSSLESS}.
 * <p>Order of precedence: the launch system property ({@code -Dscex.independent.lineLoss}),
 * then the value that the common config set with a setter of this class, then
 * {@code core.ini}, then the default. The system property is read at each
 * call, so a test server can select a mode for one batch.
 *
 * <h2>Cached switches (0.1.10.7)</h2>
 * The energy settlement asks the overload switches once per conductor of every delivery path,
 * every tick. A server profile showed these config reads at 7 % of the server thread. The
 * switches are now computed once and kept until {@link CoreConfig#revision()} changes (a config
 * override) or a setter of this class runs ({@link #enabled()} and {@link #feature(String)} are always true since
 * 0.1.11.270 and 0.1.11.274). The line loss model still reads its system property at each call
 * (tests select it per batch); only its config part is cached.
 */
public final class IndependentEnergyMode {
    private IndependentEnergyMode() { }

    /**
     * 0.1.11.270: always on. The launch property {@code scex.independent.energy=false} used to switch the engine off, but the
     * old packet engine it fell back to was removed long ago, so it left no cable network at all. The property is now ignored
     * (a warning says so) and the engine always runs.
     */
    private static final boolean ENABLED = true;

    /**
     * 0.1.11.274: the four switches that chose a legacy implementation of a part are gone too: {@code transformers},
     * {@code specialCables}, {@code kineticGenerators} and {@code thermalGenerators}. Their properties are ignored (a warning
     * says so) and the independent implementation always runs.
     */
    private static final String[] REMOVED_FEATURES = {"transformers", "specialCables", "kineticGenerators", "thermalGenerators"};

    static {
        var log = LogUtils.getLogger();
        if ("false".equalsIgnoreCase(System.getProperty("scex.independent.energy")))
            log.warn("scex.independent.energy=false is ignored since 0.1.11.270: the independent energy network is the only one");
        for (String feature : REMOVED_FEATURES)
            if ("false".equalsIgnoreCase(System.getProperty("scex.independent." + feature)))
                log.warn("scex.independent.{}=false is ignored since 0.1.11.274: the legacy implementation was removed", feature);
    }

    /** @deprecated since 0.1.11.273: always true, the independent network is the only grid. */
    @Deprecated(since = "0.1.11.273", forRemoval = true)
    public static boolean enabled() { return ENABLED; }
    /**
     * @deprecated since 0.1.11.274: always true. The features it switched (transformers, special cables, kinetic and thermal
     *             generators) have only their independent implementation left.
     */
    @Deprecated(since = "0.1.11.274", forRemoval = true)
    public static boolean feature(String feature) { return true; }

    private static volatile Boolean voltageOverloadOverride = null;
    private static volatile String lineLossOverride = null;
    private static volatile String dispatchOverride = null;
    private static volatile String clearingOverride = null;

    /** The switches derived from the config and the overrides, for one config revision. */
    private record Switches(int revision, Boolean overloadOverride, String lineLossOverride,
                            boolean overload, boolean explosions, boolean meltdown, boolean shock, String lineLoss) { }

    private static volatile Switches switches;

    private static Switches switches() {
        Switches current = switches;
        int revision = CoreConfig.revision();
        Boolean overload = voltageOverloadOverride;
        String loss = lineLossOverride;
        if (current != null && current.revision == revision && current.overloadOverride == overload
                && current.lineLossOverride == loss) return current;
        boolean on = overload != null ? overload : CoreConfig.getBool("energynet", "enableVoltageOverload", true);
        current = new Switches(revision, overload, loss, on,
            on && CoreConfig.getBool("energynet", "enableEnetExplosions", true),
            on && CoreConfig.getBool("energynet", "enableEnetCableMeltdown", true),
            on && CoreConfig.getBool("energynet", "enableEnetShockDamage", true),
            loss != null ? loss : CoreConfig.getString("energynet", "lineLossModel", "proportional"));
        switches = current;
        return current;
    }

    public static boolean voltageOverload() { return switches().overload(); }

    public static boolean enetExplosions() { return switches().explosions(); }

    public static boolean enetCableMeltdown() { return switches().meltdown(); }

    public static boolean enetShockDamage() { return switches().shock(); }


    public static void setVoltageOverload(boolean enabled) {
        voltageOverloadOverride = enabled;
        CoreConfig.overrideBool("energynet", "enableVoltageOverload", enabled);
    }

    /** Returns the line loss model of the fair-share distributor. An unknown value gives LOSSLESS. */
    public static FairShareDistributor.LineLoss lineLoss() {
        String value = System.getProperty("scex.independent.lineLoss");
        if (value == null) value = switches().lineLoss();
        return "proportional".equals(value.trim().toLowerCase(Locale.ROOT))
            ? FairShareDistributor.LineLoss.PROPORTIONAL : FairShareDistributor.LineLoss.LOSSLESS;
    }

    /**
     * Sets the line loss model from the common config.
     *
     * @param model {@code lossless}, {@code proportional}, or {@code null} to remove the override
     */
    public static void setLineLossModel(String model) { lineLossOverride = model; }

    /**
     * <p><b>EN:</b> 0.1.10.22 (G3): the dispatch order of the fair distribution. {@code MERIT} (default): must-run
     * sources and relays, then dispatchable (fuel) generators, then storage; fuel charges storage. {@code ECONOMIC}:
     * must-run sources and relays, then storage, then fuel; fuel does not charge storage. {@code ROTATION}: the order
     * before 0.1.10.22 (all generators and relays take turns, then storage). {@code SMART} (0.1.11.455): see {@link DispatchRule}.
     * <p><b>ZH:</b> 0.1.10.22（G3）：公平分配的调度次序。{@code MERIT}（默认）：必须运行的电源与中继 → 可调度（燃料）发电机 → 储能，燃料为储能充电。
     * {@code ECONOMIC}：必须运行的电源与中继 → 储能 → 燃料，燃料不为储能充电。{@code ROTATION}：0.1.10.22 之前的次序（发电机与中继轮流，然后储能）。{@code SMART}（0.1.11.455）：见 {@link DispatchRule}。
     * <p><b>JA:</b> 0.1.10.22（G3）：公平分配の給電順。{@code MERIT}（既定）：必ず使う電源と中継 → 調整できる（燃料）発電機 → 蓄電。燃料は蓄電を充電する。
     * {@code ECONOMIC}：必ず使う電源と中継 → 蓄電 → 燃料。燃料は蓄電を充電しない。{@code ROTATION}：0.1.10.22 より前の順（発電機と中継が交代、次に蓄電）。{@code SMART}（0.1.11.455）：{@link DispatchRule} を参照。
     */
    public enum DispatchMode { MERIT, ECONOMIC, ROTATION, SMART }

    public static DispatchMode dispatchMode() {
        String value = System.getProperty("scex.independent.dispatch");
        if (value == null) value = dispatchOverride;
        if (value == null) value = CoreConfig.getString("energynet", "dispatchMode", "merit");
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "economic" -> DispatchMode.ECONOMIC;
            case "rotation" -> DispatchMode.ROTATION;
            case "smart" -> DispatchMode.SMART;
            default -> DispatchMode.MERIT;
        };
    }

    /** 0.1.11.455: the order of every network whose terminal sets none. */
    public static DispatchRule dispatchRule() { return new DispatchRule(dispatchMode(), DispatchRule.DEFAULT_RESERVE); }

    public static void setDispatchMode(String mode) { dispatchOverride = mode; }

    private static volatile boolean naturalPriorities = true;

    /**
     * <p><b>EN:</b> 0.1.11.475: whether a machine without a priority of the player has the one of its kind ({@code EnergyNet.naturalPriorities}).
     * <p><b>ZH:</b> 0.1.11.475：玩家没有设置优先级的机器是否按设备类型取默认值（{@code EnergyNet.naturalPriorities}）。
     * <p><b>JA:</b> 0.1.11.475：プレイヤーが優先度を決めていない機械が、種類ごとの既定値を使うかどうか（{@code EnergyNet.naturalPriorities}）。
     */
    public static boolean naturalPriorities() { return naturalPriorities; }
    public static void setNaturalPriorities(boolean on) { naturalPriorities = on; }

    /**
     * <p><b>EN:</b> 0.1.11.472: whether a network too large for one settlement window is settled as a whole
     * ({@link IslandClearing}). Smaller networks never are; they keep the windows either way.
     * <p><b>ZH:</b> 0.1.11.472：一个结算窗口装不下的大电网，是否整张一起清算（{@link IslandClearing}）。小电网始终走窗口，不受影响。
     * <p><b>JA:</b> 0.1.11.472：一つの精算ウィンドウに収まらない大きな電力網を、まとめて精算するかどうか（{@link IslandClearing}）。小さな電力網は常にウィンドウのまま。
     */
    public static boolean wholeNetworks() {
        String value = System.getProperty("scex.independent.clearing");
        if (value == null) value = clearingOverride;
        if (value == null) value = CoreConfig.getString("energynet", "largeNetworkClearing", "auto");
        return !"off".equals(value.trim().toLowerCase(Locale.ROOT));
    }

    /** {@code auto}, {@code off}, or {@code null} to remove the override. */
    public static void setLargeNetworkClearing(String mode) { clearingOverride = mode; }
}
