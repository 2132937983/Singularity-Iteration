// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.function.Supplier;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Common config section {@code Wingmen} (0.1.11.39, Wingman audit W0, G-14): the numbers that were constants of the
 * Wingman. Every getter returns the default (the value before 0.1.11.39) before the config is loaded.
 */
public final class WingmanConfig {
    private WingmanConfig() {}

    /** Most Wingmen per player: the console and the squad packets carry at most 8. */
    public static final int MAX_LIMIT = 8;

    private static ModConfigSpec spec;
    private static ModConfigSpec.BooleanValue emergencyRescue, groundForm, stagger, drawAggro;
    private static ModConfigSpec.IntValue comboPercent, backstabPercent, heavyShotPercent, repairSeconds, helpPercent, aggroCap;
    private static ModConfigSpec.IntValue maxPerPlayer, upkeep, lowPowerSeconds, scanRange, leash, reserveMinutes, speedCostPercent, pathNodes;

    /** Defines the section entries (called once while the common spec is built). */
    public static void define(ModConfigSpec.Builder b) {
        maxPerPlayer = b.comment("Wingmen per player, counting the ones in unloaded chunks (1 to 8; an Armory holds six suits, so more needs two Armories).",
                "每名玩家的僚机数量上限，包括未加载区块中的僚机（1 到 8；一个武装库有六套，再多要第二个武装库）。")
            .translation("siteration.configuration.wingmen.maxPerPlayer").defineInRange("maxPerPlayer", WingmanService.MAX_PER_PLAYER, 1, MAX_LIMIT);
        upkeep = b.comment("Upkeep of one Wingman in EU per second: the electric pieces of its suit pay first, then its reserve, then its Armory (when loaded).",
                "单架僚机每秒的维持费（EU）：先由套装的电动部件支付，再用出击储备，最后由其武装库支付（武装库须已加载）。")
            .translation("siteration.configuration.wingmen.upkeepEuPerSecond").defineInRange("upkeepEuPerSecond", 160, 0, 1_000_000);
        reserveMinutes = b.comment("0.1.11.41: minutes of upkeep the Armory charges into a Wingman at deployment (less when it has less). The Wingman",
                "pays from its suit first, then from this reserve, then from its Armory (when loaded); the rest of the reserve goes back to the",
                "Armory when the Wingman comes home. 0 = no reserve (as before 0.1.11.41).",
                "0.1.11.41：出击时武装库为僚机预充多少分钟的维持费（武装库电量不足时少充）。僚机先用套装电力，再用这笔储备，最后才由武装库支付（须已加载）；",
                "返航时剩余储备退回武装库。0 = 不预充（0.1.11.41 之前的行为）。")
            .translation("siteration.configuration.wingmen.reserveMinutes").defineInRange("reserveMinutes", 10, 0, 120);
        lowPowerSeconds = b.comment("Seconds a Wingman flies on without paid upkeep before it returns. 维持费付不起时，僚机继续飞行多少秒后返航。")
            .translation("siteration.configuration.wingmen.lowPowerSeconds").defineInRange("lowPowerSeconds", 5, 1, 600);
        scanRange = b.comment("Blocks around the owner in which an offensive Wingman looks for targets by itself (orders and focus reach farther).",
                "进攻模式的僚机在主人周围多少格内自行寻找目标（命令和集火不受此限）。")
            .translation("siteration.configuration.wingmen.scanRange").defineInRange("scanRange", 24, 8, 64);
        leash = b.comment("Blocks from the owner beyond which a Wingman drops its target and comes back (not on an order); never below scanRange.",
                "目标离主人超过多少格时僚机放弃它并回来（执行命令时不受此限）；不会小于 scanRange。")
            .translation("siteration.configuration.wingmen.leash").defineInRange("leash", 28, 8, 96);
        speedCostPercent = b.comment("0.1.11.50: percent of the maneuver flight's speed cost (30 EU/t x speed^2) a Wingman pays for its escort speed",
                "above cruise (0.9 blocks per tick), with its upkeep. When it cannot pay, it flies at cruise speed. 0 = escort speed is free.",
                "0.1.11.50：僚机伴飞速度超过巡航（0.9 格/tick）的部分，按机动模式速度耗电（30 EU/t × 速度²）的百分之几随维持费支付。",
                "付不起时只能以巡航速度飞。0 = 伴飞速度免费。")
            .translation("siteration.configuration.wingmen.speedCostPercent").defineInRange("speedCostPercent", 100, 0, 1000);
        emergencyRescue = b.comment("0.1.11.56: a Wingman catches its owner in a lethal fall and swaps suits with an owner near death",
                "who wears fewer than two armour pieces (the nearest Wingman, at most once a minute each).",
                "0.1.11.56：主人致命坠落时僚机接住他；主人濒死且身上盔甲不足两件时僚机飞来换装（由最近的僚机执行，每架每分钟最多一次）。")
            .translation("siteration.configuration.wingmen.emergencyRescue").define("emergencyRescue", true);
        groundForm = b.comment("0.1.11.228: a Wingman with the automatic stance sets down and goes on foot in low places (floor to ceiling at most",
                "6 blocks) and in rooms where its target stands on the floor. Off: only the wheel's \"on foot\" stance sets it down.",
                "0.1.11.228：自动立场的僚机在低矮处（地面到天花板不超过 6 格）以及目标站在地上的室内落地步行。关闭后只有轮盘的“地面”立场会让它落地。")
            .translation("siteration.configuration.wingmen.groundForm").define("groundForm", true);
        pathNodes = b.comment("0.1.11.228: grid cells one Wingman's path search may expand per tick (all Wingmen of a server together: 8 times as many).",
                "Fewer costs less server time; a long way round then takes more ticks to find.",
                "0.1.11.228：单架僚机寻路每 tick 最多展开多少格（全服所有僚机合计为它的 8 倍）。越少越省服务器时间，但绕远路时要多花几 tick 才找到路线。")
            .translation("siteration.configuration.wingmen.pathNodesPerTick").defineInRange("pathNodesPerTick", 256, 32, 2048);
        // 0.1.11.308 (audit C20): the combat numbers of 0.1.11.302-305
        b.comment("0.1.11.308: Wingmen combat. 0.1.11.308：僚机战斗。").translation("siteration.configuration.wingmen.combat").push("combat");
        comboPercent = b.comment("Damage in percent of a Wingman's blow on a mob its owner hit in the last second. 100 = no combo.",
                "主人 1 秒内打过的怪，僚机打它造成的伤害百分比。100 = 没有连携。")
            .translation("siteration.configuration.wingmen.comboPercent").defineInRange("comboPercent", 130, 100, 300);
        backstabPercent = b.comment("Damage in percent of a flanker's blow in a mob's back. 侧翼从背后攻击的伤害百分比。")
            .translation("siteration.configuration.wingmen.backstabPercent").defineInRange("backstabPercent", 125, 100, 300);
        heavyShotPercent = b.comment("Damage in percent of a heavy gun's shot (rockets, plasma). 重型枪（火箭、等离子）射击的伤害百分比。")
            .translation("siteration.configuration.wingmen.heavyShotPercent").defineInRange("heavyShotPercent", 125, 100, 300);
        stagger = b.comment("Heavy blows, kicks and slams stagger mobs under 100 health (they cannot strike for a moment). 重击、踢和下砸让 100 血以下的怪硬直（短时间不能攻击）。")
            .translation("siteration.configuration.wingmen.stagger").define("stagger", true);
        repairSeconds = b.comment("Seconds a suit is under repair after its Wingman was shot down (0 = none). 僚机被击落后这套装备维修多少秒（0 = 不维修）。")
            .translation("siteration.configuration.wingmen.repairSeconds").defineInRange("repairSeconds", 120, 0, 600);
        helpPercent = b.comment("Health in percent under which a Wingman calls its squad for help (0 = never). 僚机血量低于百分之几时呼救（0 = 从不）。")
            .translation("siteration.configuration.wingmen.helpPercent").defineInRange("helpPercent", 30, 0, 90);
        drawAggro = b.comment("Idle hostile mobs near a Wingman attack it. 附近空闲的敌对生物会主动攻击僚机。")
            .translation("siteration.configuration.wingmen.drawAggro").define("drawAggro", true);
        aggroCap = b.comment("Most mobs drawn onto one Wingman (a vanguard: 2 more). 每架僚机最多吸引几只怪（先锋多 2 只）。")
            .translation("siteration.configuration.wingmen.aggroCap").defineInRange("aggroCap", 3, 1, 16);
        b.pop();
    }

    /** Called after the spec is built. */
    public static void bind(ModConfigSpec built) {
        spec = built;
    }

    private static <T> T get(Supplier<T> value, T def) {
        if (spec == null || !spec.isLoaded() || value == null) return def;
        try {
            return value.get();
        } catch (RuntimeException e) {
            return def;
        }
    }

    public static int maxPerPlayer() { return get(maxPerPlayer, WingmanService.MAX_PER_PLAYER); }
    public static long upkeepEuPerSecond() { return get(upkeep, 160); }
    public static int lowPowerSeconds() { return get(lowPowerSeconds, 5); }
    public static int reserveMinutes() { return get(reserveMinutes, 10); }
    /** EU of a full upkeep reserve. */
    public static long reserveEu() { return upkeepEuPerSecond() * 60L * reserveMinutes(); }
    public static double scanRange() { return get(scanRange, 24); }
    /** Never below the scan range (a target found must not be dropped at once). */
    /** 0.1.11.56: true when Wingmen rescue their owner (a lethal fall, near death). */
    public static boolean emergencyRescue() { return get(emergencyRescue, true); }
    /** 0.1.11.50: the factor of the escort speed cost (1 = the maneuver flight's). */
    public static double speedCostFactor() { return get(speedCostPercent, 100) / 100.0; }
    public static double leash() { return Math.max(scanRange(), get(leash, 28)); }
    /** 0.1.11.228: true when the automatic stance may set a Wingman down (the ground form of 0.1.11.226). */
    public static boolean groundForm() { return get(groundForm, true); }
    /** 0.1.11.228: grid cells one Wingman's path search may expand per tick. */
    public static int pathNodesPerTick() { return get(pathNodes, 256); }
    /** 0.1.11.308 (audit C20): the combo, backstab and heavy-shot damage factors. */
    public static float comboFactor() { return get(comboPercent, 130) / 100F; }
    public static float backstabFactor() { return get(backstabPercent, 125) / 100F; }
    public static float heavyShotFactor() { return get(heavyShotPercent, 125) / 100F; }
    public static boolean stagger() { return get(stagger, true); }
    /** Ticks of the repair after a shoot-down. */
    public static int repairTicks() { return get(repairSeconds, 120) * 20; }
    public static float helpAt() { return get(helpPercent, 30) / 100F; }
    public static boolean drawAggro() { return get(drawAggro, true); }
    public static int aggroCap() { return get(aggroCap, 3); }
}
