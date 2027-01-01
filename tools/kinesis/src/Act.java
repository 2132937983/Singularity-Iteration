import com.miophas.singularity_iteration.common.armament.*;
import com.miophas.singularity_iteration.common.kinesis.*;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** PROJECT FORGE / KINESIS: the scenes. Each is a player who does something, told as the game would tell it; the films and the page play the same ones. */
final class Act {
    interface Models { ArmsModel get(String name); }

    interface Play { void at(Act a, float t, float dt); }

    record Scene(String id, String title, float seconds, String item, String hold, float scale, Play play, String work) { }

    static final List<Scene> ALL = new ArrayList<>();
    final Models models;
    final Actor actor = new Actor();
    final Scene scene;
    float t, way = 1, height, travelX, travelZ;
    /** How the putting on is asked for: which order, which throw of the dice, how fast. */
    Donning.Way order;
    long seed = 7;
    float pace = 1;
    private int done;

    static void add(String id, String title, double s, String item, String hold, double scale, Play p) { add(id, title, s, item, hold, scale, null, p); }

    static void add(String id, String title, double s, String item, String hold, double scale, String work, Play p) { ALL.add(new Scene(id, title, (float) s, item, hold, (float) scale, p, work)); }

    static float soft(float a, float b, float x) { float u = Math.max(0, Math.min(1, (x - a) / (b - a))); return u * u * (3 - 2 * u); }

    static float over(float t, float a, float b, float in, float out) { return soft(a, a + in, t) * (1 - soft(b - out, b, t)); }

    boolean once(int n, float at) { if (t >= at && done <= n) { done = n + 1; return true; } return false; }

    /** A jump or a fall, as the game does it: 32 blocks a second a second, less the drag. */
    void drop(float dt, float speed) {
        Intent in = actor.in;
        for (int i = Math.round(dt * 240); i > 0 && (height > 0 || in.up > 0); i--) { in.up = (in.up - 450 / 240F) * .99832F; height += in.up / 240; in.ground = false; }
        if (height <= 0 && in.up <= 0) { height = 0; in.up = 0; in.ground = true; }
        in.height = height;
        in.ahead = speed;
    }

    static {
        add("stand", "站立", 5, null, "empty", 1, (a, t, dt) -> { a.actor.in.lookLeft = 26 * over(t, 1.2F, 3.4F, .5F, .5F) - 18 * over(t, 3.2F, 4.8F, .4F, .5F); });
        add("walk", "行走", 4, null, "empty", 1, (a, t, dt) -> a.actor.in.ahead = 69 * over(t, .4F, 3.6F, .25F, .25F));
        add("run", "疾跑与急停", 4, null, "empty", 1, (a, t, dt) -> a.actor.in.ahead = 90 * over(t, .3F, 3.1F, .3F, .16F));
        add("side", "横移与后退", 5, null, "empty", 1, (a, t, dt) -> { a.actor.in.left = 60 * over(t, .3F, 2, .2F, .2F); a.actor.in.ahead = -52 * over(t, 2.4F, 4.4F, .2F, .2F); });
        add("jump", "起跳与落地", 3, null, "empty", 1, (a, t, dt) -> { if (a.once(0, .5F)) a.actor.in.up = 134; if (a.once(1, 1.7F)) a.actor.in.up = 134; a.drop(dt, 69 * over(t, 1.2F, 2.7F, .2F, .2F)); });
        add("fall", "高空坠落与落地", 4, null, "empty", 1, (a, t, dt) -> { if (a.once(0, 0)) { a.height = 1050; a.actor.in.up = -90; } a.drop(dt, 0); });
        add("fly", "悬停、起速、高速飞行", 7, null, "empty", 1, (a, t, dt) -> {
            Intent in = a.actor.in; in.flying = true; in.ground = false; a.height = 90; in.height = 90;
            in.ahead = 560 * over(t, 1.5F, 5.6F, 1.1F, .9F); in.turning = 95 * over(t, 3, 4.6F, .5F, .5F); in.up = 60 * over(t, 2, 3, .4F, .4F);
        });
        bore("drill", "采矿钻头：端起、开矿、收回", "drill"); bore("iridium", "铱钻头：开爪、开矿、收回", "iridium_drill");
        add("drillwalk", "端着钻头走和跑", 5, "drill", "drill", 1, (a, t, dt) -> { Intent in = a.actor.in; in.ahead = (69 + 21 * soft(2.2F, 2.8F, t)) * over(t, .4F, 4.5F, .3F, .2F); });
        add("saw", "链锯", 5, "chainsaw", "saw", 1, "ref_log", (a, t, dt) -> { Intent in = a.actor.in; in.ready = over(t, .4F, 4.6F, .3F, .4F); in.work = over(t, 1.2F, 4, .25F, .4F); });
        add("wrench", "电动扳手：转机器、拆机器", 8.5, "wrench", "wrench", 1, (a, t, dt) -> a.wrench(t, dt));
        add("scan", "扫描仪", 6, "scanner", "scanner", 1, (a, t, dt) -> { Intent in = a.actor.in; in.ready = over(t, .4F, 5.6F, .3F, .4F); in.work = over(t, 1.2F, 4.9F, .35F, .4F); a.actor.itemGear[Gear.OPEN.ordinal()] = Ease.of(3, over(t, 1, 5, .45F, .4F), true); });
        add("nano", "纳米剑：成形、横扫、重击、断电", 8, "nano_saber", "saber", 1, (a, t, dt) -> {
            Intent in = a.actor.in; in.ready = over(t, .4F, 7.4F, .3F, .5F);
            a.actor.itemGear[Gear.OPEN.ordinal()] = t < 5.6F ? soft(.8F, 1.45F, t) : 1 - soft(6.15F, 6.7F, t);
            a.blow(0, 2.2F, 0, t, false); a.blow(1, 2.85F, 1, t, false); a.blow(2, 3.7F, 2, t, false);
            if (a.once(6, 5.6F)) a.actor.fail();
            a.sway(dt);
        });
        add("quantum", "量子剑：亮起、连击、超载、断电", 9.5, "quantum_saber", "saber", 1, (a, t, dt) -> {
            Intent in = a.actor.in; in.ready = over(t, .4F, 8.9F, .3F, .5F);
            float[] g = a.actor.itemGear;
            g[Gear.OPEN.ordinal()] = t < 8 ? soft(.7F, 1.3F, t) : 1 - Ease.of(5, (t - 8) / .45F, false);
            g[Gear.ENERGY.ordinal()] = t < 8 ? 1 : 1 - soft(8, 8.15F, t);
            g[Gear.MODE.ordinal()] = t < 8 ? Math.max(0, Math.min(1, (t - 3.9F) / .9F)) : g[Gear.MODE.ordinal()];
            a.blow(0, 2, 0, t, false); a.blow(1, 2.65F, 1, t, false); a.blow(2, 5.6F, 1, t, true);
            a.sway(dt);
        });
        add("laser", "采矿镭射：架起、射击", 6, "laser", "rifle", 1, (a, t, dt) -> { Intent in = a.actor.in; in.ready = over(t, .4F, 5.5F, .3F, .5F); a.actor.itemGear[Gear.OPEN.ordinal()] = over(t, .8F, 5.1F, .4F, .4F); for (int i = 0; i < 3; i++) if (a.once(i, 2 + i * .9F)) { a.actor.body.kick(46); a.shot = 1; a.fire(900, 0xFF5A3C); } a.recoil(dt); });
        add("bow", "复合弓", 6, "bow", "bow", 1, (a, t, dt) -> { Intent in = a.actor.in; in.ready = over(t, .4F, 5.6F, .35F, .5F); in.draw = t < 3.1F ? soft(1.5F, 2.5F, t) : t < 3.15F ? 1 - (t - 3.1F) * 20 : 0; a.actor.itemGear[Gear.DRAW.ordinal()] = in.draw; a.actor.itemGear[Gear.OPEN.ordinal()] = over(t, .6F, 5.3F, .35F, .4F); if (a.once(0, 3.1F)) { a.actor.body.kick(24); a.fire(900, 0x62EE74); } });
        add("shield", "防爆盾：举起、受击", 6, "shield", "shield", 1, (a, t, dt) -> { Intent in = a.actor.in; in.ready = over(t, .4F, 5.5F, .25F, .5F); in.work = over(t, 1, 5, .2F, .4F); a.actor.itemGear[Gear.OPEN.ordinal()] = Ease.of(2, over(t, .9F, 5.1F, .35F, .4F), true); for (int i = 0; i < 3; i++) if (a.once(i, 2 + i * .8F)) { a.actor.body.kick(38 + i * 16); a.actor.body.knock(Bone.CHEST, .5F + i * .25F, 1); Vector3f p = a.actor.tip(); a.line(new Vector3f(p).add(40 - i * 50, 30, 500), p, 0xFFB45A); a.chip("steel", new Vector3f(p).add(0, 0, 1), 8 + i * 5, -70, 60, 60); } });
        stroke("pickaxe", "青铜镐：连续挖", "axe", .30F);
        stroke("axe", "青铜斧：连续砍", "axe", .30F);
        stroke("hammer", "锻造锤", "axe", .42F);
        stroke("hoe", "青铜锄", "axe", .55F);
        stroke("shovel", "青铜铲：连续挖", "shovel", .36F);
        stroke("treetap", "木龙头", "push", .9F);
        stroke("trowel", "除草铲", "push", .6F);
        stroke("sap_pump", "电动树脂提取器", "push", .9F);
        stroke("hand_wrench", "扳手", "turn", .8F);
        stroke("cutter", "板材剪", "shears", .7F);
        stroke("tiller", "电动锄", "till", .8F);
        stroke("rod", "电动鱼竿：甩出、咬钩、收回", "rod", 2.6F);
        stroke("bronze_sword", "青铜剑：三下连着砍", "sword", .62F);
        stroke("dynamite", "炸药：投出去", "throw", 1.2F);
        stroke("sticky_dynamite", "粘性炸药：投出去", "throw", 1.2F);
        stroke("painter", "滚筒刷", "roll", .9F);
        stroke("lighter", "电力光源产生器", "pistol", .8F);
        stroke("obscurator", "遮蔽器", "frame", 1.3F);
        stroke("rocket", "火箭弹", "bear", 9);
        stroke("power_unit", "驱动把手", "bear", 9);
        stroke("power_unit_small", "小型驱动把手", "bear", 9);
        stroke("toolbox", "工具箱：打开", "case", 9);
        stroke("toolbox_x", "高级工具箱：打开", "case", 9);
        stroke("containment", "防辐射容纳盒：打开", "case", 9);
        stroke("meter", "多功能仪表", "gauge", 1.4F);
        stroke("windmeter", "风力计", "gauge", 1.6F);
        stroke("compass", "地磁探测器", "gauge", 1.6F);
        stroke("crop_analyzer", "次世代作物扫描仪", "gauge", 1.4F);
        stroke("wireless", "无线管理器", "gauge", 1.2F);
        stroke("tesu_link", "TESU 无线连接器", "gauge", 1.2F);
        stroke("feeder", "电力营养供应器", "gauge", 1.4F);
        stroke("medic", "电力生命维护仪", "gauge", 1.4F);
        stroke("field_unit", "电力伤害吸收仪", "gauge", 9F);
        stroke("freq", "遥控器", "gauge", 1.2F);
        stroke("armory_remote", "武装库遥控器", "gauge", 1.4F);
        stroke("plunger", "炸药引爆器", "plunger", 1.5F);
        stroke("trader", "便携期货交易终端", "frame", 9F);
        stroke("core", "智能核心", "frame", 9F);
        stroke("settings_card", "机器设置卡", "card", 1.2F);
        stroke("reactor_card", "反应堆配置卡", "card", 1.2F);
        stroke("id_card", "ID 卡", "card", 1.2F);
        stroke("pollen_loop", "修改器", "card", 1F);
        stroke("blackbox", "反应堆黑匣子", "case", 9F);
        for (String n : new String[]{"area_scanner", "od_scanner"}) add(n, n.startsWith("a") ? "范围扫描仪" : "OD扫描器", 6, n, "scanner", 1, (a, t, dt) -> { Intent in = a.actor.in; in.ready = over(t, .4F, 5.6F, .3F, .4F); in.work = over(t, 1.2F, 4.9F, .35F, .4F); a.actor.itemGear[Gear.OPEN.ordinal()] = Ease.of(3, over(t, 1, 5, .45F, .4F), true); });
        shoot("electric_rifle", "电力激光步枪", "rifle", .7F, 46, 0x62EE74);
        shoot("advanced_rifle", "进阶电力激光步枪", "rifle", .6F, 46, 0xB6EEFF);
        shoot("tactical_rifle", "铱制刺刀战术激光步枪", "rifle", .4F, 40, 0xB6EEFF);
        shoot("plasma_gun", "电力等离子枪", "rifle", 1.1F, 46, 0x62EE74);
        shoot("disruptor", "先进速子裂解枪", "rifle", 1, 20, 0);
        shoot("plasma_launcher", "等离子发射器", "cannon", 1.5F, 62, 0x62EE74);
        shoot("air_cannon", "等离子空气炮", "cannon", 1.5F, 62, 0);
        shoot("launcher", "电力火箭筒", "shoulder", 1.7F, 14, 0);
        shoot("sprayer", "建筑泡沫喷枪", "spray", 9, 0, 0);
        bore("diamond", "钻石钻头：破一格，往前一步", "diamond_drill");
        add("take", "召唤、接住、端起、送回", 9, null, "empty", 1, (a, t, dt) -> {
            Intent in = a.actor.in;
            if (a.once(0, .3F)) a.actor.call(a.models.get("drill"), "drill", 1);
            if (a.once(1, 3.6F)) a.actor.send();
            if (a.once(2, 4.7F)) a.actor.call(a.models.get("quantum_saber"), "saber", 1);
            if (a.once(3, 8)) a.actor.send();
            in.ready = Math.max(over(t, 1.75F, 3.5F, .35F, .35F), over(t, 5.95F, 7.8F, .3F, .3F));
            in.work = over(t, 2.2F, 3.2F, .25F, .3F) * .6F;
            if (t > 4.2F) { in.work = 0; a.actor.itemGear[Gear.OPEN.ordinal()] = a.actor.item == null ? 0 : over(t, 6, 7.9F, .3F, .3F); }
        });
        add("wear", "完整着装", 6.5, null, "empty", 1, (a, t, dt) -> { a.dress(); });
        add("wearfall", "高空坠落中着装", 4.6, null, "empty", 1, (a, t, dt) -> { if (a.once(0, 0)) { a.dress(.72F); a.height = 2050; a.actor.in.up = -200; } a.drop(dt, 0); });
        add("wearrun", "跑动中着装", 5.2, null, "empty", 1, (a, t, dt) -> { if (a.once(0, 0)) a.dress(.8F); a.actor.in.ahead = 90 * over(t, .1F, 4.6F, .3F, .3F); });
        add("swap", "换装：旧的走，新的来", 6, null, "empty", 1, (a, t, dt) -> {
            if (a.mode == 0 && t > .5F) { a.mode = 1; a.suit = a.suit.contains("nano") ? "suit_quantum" : a.suit.contains("quantum") ? "suit_eclipse" : "suit_nano"; a.actor.change(a.models.get(a.suit), colour(a.suit), a.fitting(a.models.get(a.suit), 1)); }
        });
        add("strip", "解除与回收", 5, null, "empty", 1, (a, t, dt) -> { if (a.once(0, 0)) { a.dress(.8F); a.actor.worn = a.actor.donning.total; } a.way = t < .5F ? 0 : -1.25F; });
    }

    /** How the game lays the whole body down (swimming, gliding, asleep), for the picture; what stands round it does not lie. */
    Matrix4f lies;
    /** What it climbs, rides or sleeps on, and how far that is moved against the body. */
    String on;
    float onY;

    static { Roam.add(); }

    float shot, face;
    private int dug, mode;
    /** What flies off: where it is in the world, how fast, how it turns, how old, which. */
    private final List<float[]> chips = new ArrayList<>();
    private final java.util.Random dice = new java.util.Random(11);

    private void chip(String kind, Vector3f at, int n, float back, float wide, float up) {
        for (int i = 0; i < n && chips.size() < 140; i++) chips.add(new float[]{at.x + travelX + gauss(1.2F), at.y + gauss(1.2F), at.z + travelZ, gauss(wide), up * dice.nextFloat() + gauss(wide * .4F), -back * (.3F + dice.nextFloat()), dice.nextFloat() * 9, gauss(9), 0, kind.equals("stone") ? dice.nextInt(4) : kind.equals("wood") ? 4 + dice.nextInt(4) : 8 + dice.nextInt(4)});
    }

    private float gauss(float s) { return (float) dice.nextGaussian() * s; }

    private void fly(float dt) {
        for (float[] c : chips) {
            c[4] -= 420 * dt;
            for (int i = 0; i < 3; i++) c[i] += c[i + 3] * dt;
            if (c[1] < .5F && height < 1) { c[1] = .5F; c[4] *= -.32F; c[3] *= .55F; c[5] *= .55F; c[7] *= .5F; }
            c[6] += c[7] * dt;
            c[8] += dt;
        }
        chips.removeIf(c -> c[8] > 1.1F);
    }

    /** How far off the work stands: where the tool, leaned into it, goes in by a few pixels. */
    private float wall() { return switch (scene.item) { case "drill" -> 27; case "iridium_drill" -> 30; default -> 26; }; }

    /** What the tool works on, in front of the body; the rock and the trunk stand still while the body moves. */
    private void work(float dt) {
        if (scene.work == null || actor.tip() == null) return;
        Vector3f tip = actor.tip();
        float w = actor.in.work;
        if (w < .6F) return;
        face += dt;
        if (scene.work.equals("ref_rock")) {
            boolean in = tip.z + travelZ > wall() + 16 * dug;
            if (in && Math.round(t * 60) % 2 == 0) chip("stone", new Vector3f(tip).sub(0, 0, 2), 2, 90, 34, 70);
        } else if (Math.round(t * 60) % 2 == 0) chip("wood", new Vector3f(tip.x, tip.y - 2, wall()), 2, 110, 14, 30);
    }

    /** Seen through the eyes, the game draws the hands over the world: what the tool goes into does not hide it. */
    Runnable hands = () -> { };

    void draw(Actor.Painter p) {
        if (!actor.first) actor.draw(laid(p));
        Roam.draw(this, on != null && on.equals("ref_bed") ? laid(p) : p);
        if (scene.id.equals("nano") || scene.id.equals("quantum")) dummy(p);
        if (scene.id.equals("wrench")) machine(p);
        if (scene.work != null) {
            ArmsModel m = models.get(scene.work);
            boolean rock = scene.work.equals("ref_rock");
            Matrix4f at = new Matrix4f().translation(-travelX, -height, wall() - travelZ);
            for (ArmsModel.Part q : m.parts) {
                boolean on = q.name.equals("wall") || q.name.equals("trunk");
                if (rock) for (int b = dug; b < 2; b++) on |= q.name.equals("core" + b + "_" + (b > dug ? 0 : Math.min(3, (int) (face / 1.05F * 4))));
                else on |= q.name.equals("cut" + Math.min(4, (int) (face / 2.2F * 5)));
                if (on) p.part(m, q, at, 1, 1, 0);
            }
        }
        ArmsModel c = chips.isEmpty() ? null : models.get("ref_chips");
        for (float[] f : chips) p.part(c, c.parts.get((int) f[9]), new Matrix4f().translation(f[0] - travelX, f[1] - height, f[2] - travelZ).rotateXYZ(f[6], f[6] * .7F, 0).scale(Math.min(1, (1.1F - f[8]) * 5)), 1, 1, 0);
        if (actor.first) { hands.run(); actor.draw(p); }
        if (beam > 0 && from != null) for (int i = 0; i < 30; i++) p.ray(new Vector3f(from).lerp(to, i / 30F), new Vector3f(from).lerp(to, (i + 1) / 30F), 2.6F * beam, hue, beam);
    }

    private Actor.Painter laid(Actor.Painter p) {
        if (lies == null) return p;
        return new Actor.Painter() {
            @Override public void part(ArmsModel m, ArmsModel.Part q, Matrix4f at, float light, float grown, float ghost) { p.part(m, q, new Matrix4f(lies).mul(at), light, grown, ghost); }

            @Override public void ray(Vector3f a, Vector3f b, float width, int colour, float strength) { p.ray(lies.transformPosition(new Vector3f(a)), lies.transformPosition(new Vector3f(b)), width, colour, strength); }
        };
    }

    private float beam;
    private int hue;
    private Vector3f from, to;

    /** Something that leaves the thing in the hands, or comes at it: a line for as long as the eye keeps it. */
    private void line(Vector3f a, Vector3f b, int colour) { from = a; to = b; hue = colour; beam = 1; }

    private void fire(float far, int colour) { Vector3f a = actor.tip(); line(a, new Vector3f(a).add(0, 0, far), colour); }

    private void recoil(float dt) { shot = Math.max(0, shot - dt * 5); actor.itemGear[Gear.KICK.ordinal()] = shot * shot; }

    /** Clicks of the same kind, one after the other, every so many seconds. */
    private static void stroke(String item, String title, String hold, float every) {
        add(item, title, 4.6, item, hold, 1, (a, t, dt) -> {
            Intent in = a.actor.in;
            float[] g = a.actor.itemGear;
            in.ready = over(t, .4F, 4.3F, .3F, .3F);
            int n = (int) Math.floor((t - 1) / every);
            if (n >= 0 && t < 3.4F && n >= a.clicks) { a.clicks = n + 1; a.actor.body.strike(n); a.clickAt = 1 + n * every; }
            float u = a.clicks == 0 ? 1 : Math.min(1, (t - a.clickAt) / .45F);
            g[Gear.SNAP.ordinal()] = u < 1 ? u : 0;
            g[Gear.SPEED.ordinal()] = a.clicks == 0 ? 0 : over(t, a.clickAt, a.clickAt + .8F, .1F, .4F);
            if (item.equals("rod")) g[Gear.OPEN.ordinal()] = over(t, 1.5F, 3.9F, .3F, .4F);
            if (item.equals("windmeter")) g[Gear.SPEED.ordinal()] = .25F + .4F * soft(1, 3, t);
            if (item.equals("field_unit") || item.equals("core")) g[Gear.SPEED.ordinal()] = .1F;
            if (hold.equals("case")) g[Gear.OPEN.ordinal()] = over(t, 1.2F, 3.9F, .35F, .4F);
            if (hold.equals("throw")) g[Gear.OPEN.ordinal()] = a.clicks > 0 && t - a.clickAt > .08F ? 1 : 0;
            if (item.equals("tiller")) g[Gear.WIDE.ordinal()] = over(t, 1.7F, 4, .3F, .3F);
        });
    }

    private int clicks;
    private float clickAt;

    /** Up to the eye, shots one after the other, and down again. What has to gather itself does so before each. */
    private static void shoot(String item, String title, String hold, float every, float kick, int colour) {
        add(item, title, 6, item, hold, 1, (a, t, dt) -> {
            Intent in = a.actor.in;
            float[] g = a.actor.itemGear;
            in.ready = over(t, .4F, 5.5F, .3F, .5F);
            g[Gear.ENERGY.ordinal()] = 1;
            g[Gear.OPEN.ordinal()] = over(t, .8F, 5.1F, .4F, .4F);
            if (hold.equals("spray")) { g[Gear.USE.ordinal()] = in.work = over(t, 1.5F, 4.4F, .15F, .2F); return; }
            int n = (int) Math.floor((t - 1.8F) / every);
            if (n >= 0 && t < 4.6F && n >= a.clicks) { a.clicks = n + 1; a.clickAt = 1.8F + n * every; a.actor.body.kick(kick); a.shot = 1; if (colour != 0) a.fire(900, colour); }
            float since = a.clicks == 0 ? 9 : t - a.clickAt, next = 1.8F + a.clicks * every;
            g[Gear.DRAW.ordinal()] = next < 4.7F ? soft(next - .8F * Math.min(1, every), next - .05F, t) : 0;
            g[Gear.SNAP.ordinal()] = since < 1.1F ? since / 1.1F : 0;
            g[Gear.HEAT.ordinal()] = soft(2.2F, 3.8F, t) * (1 - soft(4.8F, 5.8F, t));
            g[Gear.SPEED.ordinal()] = Math.max(.15F, over(t, .8F, 5.1F, .5F, .4F)) * (item.equals("disruptor") || item.equals("air_cannon") ? 1 : 0);
            a.recoil(dt);
        });
    }

    private static void bore(String id, String title, String item) {
        add(id, title, 6.4, item, "drill", 1, "ref_rock", (a, t, dt) -> {
            Intent in = a.actor.in; in.ready = over(t, .5F, 5.8F, .3F, .5F); in.work = over(t, 1.4F, 5, .25F, .4F);
            a.actor.itemGear[Gear.OPEN.ordinal()] = Ease.of(2, over(t, .9F, 5.3F, .35F, .4F), true);
            if (a.face > 1.05F && a.dug < 2) { a.chip("stone", new Vector3f(-1, 9, a.wall() + 6 + 16 * a.dug - a.travelZ), 34, 70, 60, 120); a.dug++; a.face = 0; a.actor.body.kick(-26); a.stepAt = t; }
            in.ahead = a.dug == 1 && a.stepAt > 0 && t > a.stepAt + .12F && a.travelZ < 16 ? Math.min(60, Math.max(14, (16 - a.travelZ) * 9)) : 0;
        });
    }

    private float stepAt;

    /** A dummy, or a machine on a stand: how far in front of the body. */
    private static final float DUMMY = 31, MACHINE = 47;
    /** How the dummy leans, sideways and back, and how fast; its upper half, once it is cut: how far it has slid, when. */
    private final float[] lean = new float[4];
    private float cutAt = -1;

    /** Blow number n of the scene: when it starts, which of the three. It lands when the edge is at the dummy. */
    private void blow(int n, float at, int kind, float t, boolean cuts) {
        if (once(n * 2, at)) actor.body.strike(kind);
        float s = actor.body.striking();
        if (done != n * 2 + 1 || s < (kind == 2 ? .545F : kind == 1 ? .475F : .50F)) return;
        done++;
        Vector3f where = new Vector3f(0, kind == 2 ? 28 : 21, DUMMY - 3);
        actor.hit(kind == 2 || cuts);
        if (cuts) { cutAt = t; return; }                                         // it is through before the wood knows
        lean[1] += kind == 0 ? 260 : kind == 1 ? -260 : 0;
        lean[3] += kind == 2 ? 420 : 90;
        chip("wood", where, kind == 2 ? 26 : 9, kind == 2 ? 50 : 25, kind == 2 ? 46 : 30, 70);
    }

    private void sway(float dt) { for (int i = 0; i < 4; i += 2) { lean[i + 1] += (-190 * lean[i] - 7 * lean[i + 1]) * dt; lean[i] += lean[i + 1] * dt; } }

    private void dummy(Actor.Painter p) {
        ArmsModel m = models.get("ref_dummy");
        Matrix4f at = new Matrix4f().translation(-travelX, -height, DUMMY - travelZ), bent = new Matrix4f(at).translate(0, 3, 0).rotateZ(-Pose.rad(lean[0])).rotateX(Pose.rad(lean[2])).translate(0, -3, 0);
        float u = cutAt < 0 ? 0 : Math.max(0, t - cutAt - .38F), slide = Math.min(5.5F, 19 * u * u), fall = Math.min(1, Math.max(0, u - .54F) / .255F);      // at last it lies on its head and one arm
        for (ArmsModel.Part q : m.parts) {
            Matrix4f k = q.name.equals("foot") ? at : bent;
            if (q.name.equals("upper") && u > 0) k = new Matrix4f(bent).translate(-slide - 3 * fall, -13.7F * fall * fall, 0).translate(-4, 20, 0).rotateZ(Pose.rad(10 * Math.min(.54F, u) + 112.6F * fall * fall)).translate(4, -20, 0);
            p.part(m, q, k, 1, 1, 0);
        }
    }

    /** The machine: how far it is turned; how far it is out of its place, 0..1; where it lies then. */
    private float turned = 90, out;

    private void wrench(float t, float dt) {
        Intent in = actor.in;
        float[] g = actor.itemGear;
        in.ready = over(t, .5F, 7.9F, .35F, .45F);
        // turn it: the field takes hold, ring and machine go round as one, a stop, and the ring springs back
        float go = Math.max(0, Math.min(1, (t - 2.3F) / .34F)), round = go * go * (2.2F - 1.2F * go), back = 1 - Ease.of(3, (t - 3.05F) / .28F, true);
        g[Gear.CROSS.ordinal()] = round * back;
        turned = 90 * (1 - round);
        if (once(0, 2.64F)) { actor.body.kick(9); }
        // take it out: the gap shuts first, so that one sees what the next click does
        g[Gear.MODE.ordinal()] = over(t, 4.2F, 7.5F, .3F, .3F);
        in.work = Math.max(over(t, 1.7F, 3.05F, .2F, .12F), over(t, 5.1F, 6, .2F, .15F));
        in.draw = Math.max(over(t, 2.25F, 3, .12F, .25F), .0F);
        if (once(1, 5.75F)) actor.body.kick(16);
        out = Math.max(0, t - 5.75F);
        actor.bond = Math.max(over(t, 1.75F, 3.05F, .3F, .1F), over(t, 4.7F, 5.9F, .35F, .1F));
        if (actor.held == null) actor.held = new Vector3f[6];
        Matrix4f m = new Matrix4f().translation(0, 24 + tremble() + 60 * out, MACHINE - 14 * out).rotateY(Pose.rad(-90 * (go < 1 ? round : t < 3.06F ? 1 : 0)));
        for (int i = 0; i < 6; i++) actor.held[i] = m.transformPosition(new Vector3f(i < 3 ? 8.1F : -8.1F, 6 - 6 * (i % 3), i % 3 == 1 ? -2 : -7.5F));
    }

    /** It gives way: a shiver before it comes out. */
    private float tremble() { float u = over(t, 5.1F, 5.75F, .4F, .02F); return u * (1.2F + .35F * (float) Math.sin(t * 95)); }

    private void machine(Actor.Painter p) {
        ArmsModel m = models.get("ref_machine"), b = models.get("ref_base");
        Matrix4f at = new Matrix4f().translation(0, -height, MACHINE);
        p.part(b, b.parts.get(0), at, 1, 1, 0);
        float u = Math.min(1, out / .26F), size = 1 - .72F * u * (2 - u), y = 24 + tremble(), z = 0, x = 0;
        if (out > 0) { float s = Math.min(.62F, out); y = Math.max(18.5F, 25.2F + 46 * s - 150 * s * s); if (out > .62F) y = 18.5F + .8F * (float) Math.sin((out - .62F) * 3); z = -9 * Math.min(1, out / .62F); }
        p.part(m, m.parts.get(0), new Matrix4f(at).translate(x, y, z).rotateY(Pose.rad(turned + 150 * out)).scale(size), 1, 1, 0);
    }

    String suit = "suit_nano";

    void dress() { if (actor.donning == null) dress(1); }

    void dress(float pace) {
        actor.donning = fitting(actor.suit, pace);
        actor.worn = 0;
    }

    Donning fitting(ArmsModel m, float pace) {
        Donning.Way w = suit.contains("quantum") ? Donning.Way.PHASE : suit.contains("eclipse") ? Donning.Way.POINT : Donning.Way.GROW;
        return new Donning(m, order == null ? w : order, seed, pace * this.pace);
    }

    static int colour(String suit) { return suit == null ? 0xFFFFFF : suit.contains("quantum") ? 0x45CDF2 : suit.contains("eclipse") ? 0xE6EDFF : 0x62EE74; }

    Act(String id, String suit, Models models) {
        this.models = models;
        this.suit = suit;
        scene = ALL.stream().filter(s -> s.id.equals(id)).findFirst().orElseThrow();
        actor.player = models.get("player");
        if (suit != null && !suit.isEmpty()) actor.wear(models.get(suit), colour(suit));
        if (scene.item != null) actor.take(models.get(scene.item), scene.hold, scene.scale);
    }

    /** Always in steps of the same length, so that a moment is the same whenever one comes to it. */
    void step(float dt) {
        scene.play.at(this, t, dt);
        actor.step(dt, way);
        work(dt);
        fly(dt);
        beam = Math.max(0, beam - dt * 7);
        travelX += actor.in.left * dt;
        travelZ += actor.in.ahead * dt;
        t += dt;
    }

    Act to(float time) { if (t == 0) step(1 / 60F); while (t < time - 1e-4F) step(1 / 60F); return this; }
}
