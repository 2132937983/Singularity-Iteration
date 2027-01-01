import com.miophas.singularity_iteration.common.armament.*;
import com.miophas.singularity_iteration.common.kinesis.*;
import org.joml.Matrix4f;

/** PROJECT KINESIS: the scenes in which nobody stands on his feet: water, ladder, saddle, wings, bed. The body is laid down here as the game does it. */
final class Roam {
    private static float over(float t, float a, float b, float in, float out) { return Act.over(t, a, b, in, out); }

    /** As the game lays down who swims or crawls: about the feet, and a third of a block up. */
    private static void flat(Act a, float k, float down) { a.lies = new Matrix4f().rotateX((float) Math.toRadians((90 + down) * k)).translate(0, -17.07F * k, -5.12F * k); }

    private static void water(Act a, float t, float go, float from, float to) {
        Intent in = a.actor.in;
        boolean swims = t > from && t < to;
        in.ground = false;
        a.height = 400;
        in.way = swims ? Way.SWIM : Way.TREAD;
        in.ahead = go;
        float k = over(t, from, to + .5F, .55F, .55F);
        in.lookDown = -90 * k;
        flat(a, k, 0);
    }

    static void add() {
        Act.add("tread", "踩水与上浮", 5, null, "empty", 1, (a, t, dt) -> { water(a, t, 0, 99, 99); a.actor.in.up = 40 * over(t, 2, 4, .4F, .4F); });
        Act.add("swim", "踩水、游泳、停下", 7, null, "empty", 1, (a, t, dt) -> { water(a, t, 90 * over(t, 1, 5.8F, .8F, .8F), 1, 5.6F); a.actor.in.turning = 90 * over(t, 3, 4.6F, .4F, .4F); });
        for (String[] s : new String[][]{{"drill", "drill", "钻头"}, {"nano_saber", "saber", "纳米剑"}, {"bow", "bow", "复合弓"}, {"shield", "shield", "防爆盾"}, {"laser", "rifle", "镭射枪"}, {"wrench", "wrench", "扳手"}})
            Act.add("swim_" + s[0], "带着" + s[2] + "游泳，再用它", 7, s[0], s[1], 1, (a, t, dt) -> {
                water(a, t, 90 * over(t, 1, 5.8F, .8F, .8F), 1, 5.6F);
                a.actor.in.ready = over(t, 3.2F, 5, .3F, .4F);
                a.actor.in.work = over(t, 3.6F, 4.7F, .3F, .3F);
                a.actor.itemGear[Gear.OPEN.ordinal()] = a.actor.in.ready;
            });
        Act.add("crawl", "匍匐", 6, null, "empty", 1, (a, t, dt) -> { Intent in = a.actor.in; in.way = Way.CRAWL; in.ahead = 24 * over(t, .6F, 5.2F, .3F, .3F); in.lookDown = -90; flat(a, 1, 0); });
        Act.add("crawl_drill", "带着钻头匍匐", 6, "drill", "drill", 1, (a, t, dt) -> { Intent in = a.actor.in; in.way = Way.CRAWL; in.ahead = 24 * over(t, .6F, 3.2F, .3F, .3F); in.lookDown = -90; in.ready = over(t, 3.5F, 5.8F, .3F, .3F); in.work = over(t, 4, 5.4F, .3F, .3F); flat(a, 1, 0); });
        for (String[] s : new String[][]{{null, "empty", ""}, {"drill", "drill", "带着钻头"}, {"quantum_saber", "saber", "带着量子剑"}})
            Act.add("climb" + (s[0] == null ? "" : "_" + s[0]), s[2] + "爬梯子：上、停、下、扭头", 8, s[0], s[1], 1, (a, t, dt) -> {
                Intent in = a.actor.in;
                in.way = Way.CLIMB; in.ground = false;
                in.up = 40 * over(t, .5F, 3, .2F, .2F) - 51 * over(t, 4, 5.6F, .2F, .2F);
                in.wall = -80 * over(t, 6.2F, 9, .4F, .4F);
                a.height += in.up * dt; a.on = "ref_ladder"; a.onY = a.height;
            });
        for (String[] s : new String[][]{{null, "empty", ""}, {"quantum_saber", "saber", "：拔剑"}, {"bow", "bow", "：拉弓"}})
            Act.add("ride" + (s[0] == null ? "" : "_" + s[0]), "骑马" + s[2], 7, s[0], s[1], 1, (a, t, dt) -> {
                Intent in = a.actor.in;
                float go = over(t, .8F, 6, .8F, .6F);
                in.way = Way.RIDE; in.astride = 1; in.ahead = 190 * go; in.ground = false; a.height = 11;
                in.up = 45 * go * (float) Math.sin(t * 13);
                in.turning = 110 * over(t, 3, 4.4F, .4F, .4F);
                in.ready = over(t, 2, 5.4F, .3F, .3F); in.draw = s[1].equals("bow") ? over(t, 2.6F, 4.4F, .6F, .05F) : 0;
                a.actor.itemGear[Gear.OPEN.ordinal()] = in.ready; a.actor.itemGear[Gear.DRAW.ordinal()] = in.draw;
                if (s[1].equals("saber") && a.once(0, 3)) a.actor.body.strike(0);
                a.on = "ref_horse"; a.onY = -6;
            });
        Act.add("row", "划船与坐着", 6, null, "empty", 1, (a, t, dt) -> {
            Intent in = a.actor.in;
            in.way = Way.RIDE; in.astride = 0; in.ground = false; a.height = 400;
            in.oar[0] = in.oar[1] = t > 1 && t < 4.4F ? (t - 1) * 7.5F : -1;
            a.on = "ref_boat"; a.onY = 0;
        });
        for (String[] s : new String[][]{{null, "empty", ""}, {"quantum_saber", "saber", "，挥剑"}})
            Act.add("glide" + (s[0] == null ? "" : "_" + s[0]), "鞘翅滑翔" + s[2], 6, s[0], s[1], 1, (a, t, dt) -> {
                Intent in = a.actor.in;
                float k = Act.soft(.2F, .7F, t);
                in.way = t > .2F ? Way.GLIDE : Way.NONE; in.ground = false; in.ahead = 400 * k; in.up = -40; a.height = 400; in.lookDown = -90 * k;
                in.turning = 130 * over(t, 2, 3.4F, .4F, .4F) - 130 * over(t, 3.6F, 5, .4F, .4F);
                if (a.actor.item != null) { in.ready = over(t, 3.8F, 5.8F, .2F, .3F); a.actor.itemGear[Gear.OPEN.ordinal()] = 1; if (a.once(0, 4.2F)) a.actor.body.strike(0); }
                a.lies = new Matrix4f().rotateX((float) Math.toRadians(90 * k));
            });
        Act.add("spin", "激流旋转", 3, null, "empty", 1, (a, t, dt) -> { a.actor.in.way = Way.SPIN; a.actor.in.ground = false; a.height = 400; a.lies = new Matrix4f().rotateX((float) Math.toRadians(70)).rotateY(t * 26); });
        for (String[] s : new String[][]{{null, "empty", ""}, {"quantum_saber", "saber", "：剑在胸前"}, {"drill", "drill", "：钻头在身边"}})
            Act.add("sleep" + (s[0] == null ? "" : "_" + s[0]), "睡觉" + s[2], 4, s[0], s[1], 1, (a, t, dt) -> { a.actor.in.way = Way.SLEEP; a.actor.in.ground = false; a.height = 400; a.lies = new Matrix4f().rotateX((float) Math.toRadians(-90)); a.on = "ref_bed"; });
        Act.add("limp", "倒下", 2, null, "empty", 1, (a, t, dt) -> { a.actor.in.way = t > .4F ? Way.LIMP : Way.NONE; a.lies = new Matrix4f().rotateZ((float) Math.toRadians(90 * Act.soft(.4F, 1.1F, t))); });
    }

    /** What is under it, or in front of it: in the space of the world, or (a bed) in that of who lies. */
    static void draw(Act a, Actor.Painter p) {
        if (a.on == null) return;
        ArmsModel m = a.models.get(a.on);
        if (!a.on.equals("ref_ladder")) { p.part(m, m.parts.get(0), new Matrix4f().translation(0, a.on.equals("ref_horse") ? 6 : a.onY, 0), 1, 1, 0); return; }
        float y = -((a.onY % 17.07F) + 17.07F) % 17.07F;
        for (int i = -1; i < 3; i++) p.part(m, m.parts.get(0), new Matrix4f().rotationY((float) Math.toRadians(a.actor.in.wall)).translate(0, y + i * 17.07F, 0), 1, 1, 0);
    }
}
