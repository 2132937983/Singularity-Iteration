// SPDX-License-Identifier: Apache-2.0

import com.miophas.singularity_iteration.common.armory.HangarHall;
import com.miophas.singularity_iteration.common.armory.HangarMotion;
import com.miophas.singularity_iteration.common.armory.HangarPassage;
import com.miophas.singularity_iteration.common.client.armory.HangarLight;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Runs the motion and the light of the full-size hall, the classes the game itself uses, through a few scenes and prints what is to
 * be seen at given ticks as JSON. {@code timeline.py} puts it into pictures. No game, no Minecraft classes.
 *
 * <p>Arguments: the name of the scene, then the ticks.
 */
public final class Motion {
    private Motion() {}

    /** Sets what the hall knows of bay {@code i} at tick {@code t}. */
    interface Script { void at(int i, float t, HangarMotion.Cue cue); }

    private static final HangarMotion.Bay[] BAY = new HangarMotion.Bay[6];
    private static final HangarMotion.Cue[] CUE = new HangarMotion.Cue[6];
    private static final HangarMotion.Ring RING = new HangarMotion.Ring();
    /** The pieces of the suit that flies to its owner from bay 3, in the order of their launch, and the tick each lets go. */
    private static final int[] ORDER = {0, 1, 2, 3};
    private static float go(int k) { return 4 + 8 * k; }

    public static void main(String[] args) {
        float[] at = new float[args.length - 1];
        for (int i = 1; i < args.length; i++) at[i - 1] = Float.parseFloat(args[i]);
        for (int i = 0; i < 6; i++) {
            BAY[i] = new HangarMotion.Bay();
            CUE[i] = new HangarMotion.Cue();
        }
        String name = args[0];
        Script script = script(name);
        StringBuilder out = new StringBuilder("[");
        int next = 0;
        for (int half = -400; next < at.length; half++) {
            float t = half / 2F;
            boolean hold = false;
            float from = 0, shift = 0;
            for (int i = 0; i < 6; i++) {
                script.at(i, t, CUE[i]);
                BAY[i].step(CUE[i], t);
                boolean up = CUE[i].launching || CUE[i].returning && !name.equals("wear");
                if (up && !hold) {
                    HangarHall.Bay b = HangarHall.bay(i);
                    from = (float) Math.toDegrees(Math.atan2(b.x(), -b.z()));
                    shift = CUE[i].launching ? -0.6F : 0.5F;
                    hold = true;
                }
            }
            if (name.equals("start") && t >= 52 && t < 70) hold = true;
            if (name.equals("wear")) for (int k : ORDER) if (t == go(k)) BAY[2].release(k, false, t);
            if (name.equals("home") && t == 60) for (int k = 0; k < 4; k++) BAY[2].release(k, true, t);
            RING.step(hold, from, shift, t);
            while (next < at.length && at[next] <= t) {
                frame(out, name, at[next++]);
                if (next < at.length) out.append(',');
            }
        }
        System.out.println(out.append(']'));
    }

    private static Script script(String name) {
        return switch (name) {
            // the lamps come on one after the other; two bays are empty
            case "start" -> (i, t, c) -> {
                c.power = t >= 10 + 7 * i;
                c.any = i != 1 && i != 5;
                c.energy = 1;
            };
            // what a bay looks like in each of its states
            case "states" -> (i, t, c) -> {
                c.power = i != 5;
                c.any = i != 0 && i != 1;
                c.out = i == 1;
                c.charging = i == 2 || i == 4;
                c.starved = i == 4;
                c.energy = i == 2 ? 0.55F : 1F;
            };
            // four ways to mend a suit, side by side
            case "repair" -> (i, t, c) -> {
                c.power = c.any = true;
                c.worn = t < 0 ? 0 : 0b001111;
                c.energy = 1;
                c.tech = new HangarMotion.Tech[]{HangarMotion.Tech.NANO, HangarMotion.Tech.QUANTUM, HangarMotion.Tech.APEX, HangarMotion.Tech.APEX, HangarMotion.Tech.QUANTUM, HangarMotion.Tech.ELECTRIC}[i];
            };
            case "charge" -> (i, t, c) -> {
                c.power = c.any = true;
                c.energy = i / 5F;
                c.charging = i < 5;
            };
            case "install" -> (i, t, c) -> {
                c.power = c.any = true;
                c.energy = 1;
                c.installing = i == 2 && t >= 0 && t < HangarMotion.INSTALL_TICKS;
            };
            // bay 3 sends its suit to its owner in the hall, piece by piece
            case "wear" -> (i, t, c) -> {
                c.power = true;
                c.energy = 1;
                c.launching = i == 2 && t >= 0 && t < go(3) + 12;
                c.any = i != 2 || t < go(3);
            };
            // six Wingmen leave one after the other
            case "sortie" -> (i, t, c) -> {
                c.power = true;
                c.energy = 1;
                c.launching = t >= 0 && t < i * HangarPassage.GAP + HangarPassage.ticks(false);
                c.any = t < 0;
                c.out = t >= 0;
            };
            // the Wingman of bay 3 comes home; it is inspected, mended and charged
            case "home" -> (i, t, c) -> {
                c.power = true;
                c.returning = i == 2 && t >= 60 - HangarPassage.homeTicks() && t < 60;
                c.any = i != 2 || t >= 60;
                c.out = i == 2 && t < 60;
                c.worn = i == 2 && t < 190 ? 0b0110 : 0;
                c.charging = i == 2 && t < 300;
                c.energy = i == 2 ? Math.min(1, 0.3F + Math.max(0, t - 60) / 340F) : 1;
                c.tech = HangarMotion.Tech.QUANTUM;
            };
            default -> throw new IllegalArgumentException(name);
        };
    }

    private static void frame(StringBuilder out, String name, float t) {
        List<String> heads = new ArrayList<>(), light = new ArrayList<>(), men = new ArrayList<>();
        HangarLight pen = new HangarLight((x, y, z, r, g, b, a) -> light.add(String.format(Locale.ROOT, "%.4f,%.4f,%.4f,%.3f,%.3f,%.3f,%.3f", x, y, z, r, g, b, Math.min(1, a))));
        for (int i = 0; i < 6; i++) {
            HangarMotion.Bay b = BAY[i];
            float[] l = new float[3], r = new float[3];
            HangarMotion.colour(b.shiftLeft(), l);
            HangarMotion.colour(b.shiftRight(), r);
            heads.add(String.format(Locale.ROOT, "{\"left\":%.3f,\"right\":%.3f,\"glow\":%.3f,\"l\":[%.3f,%.3f,%.3f],\"r\":[%.3f,%.3f,%.3f],\"lift\":%.3f,\"work\":\"%s\",\"power\":%b,\"any\":%b}",
                b.left(), b.right(), b.glow(), l[0], l[1], l[2], r[0], r[1], r[2], b.lift(), b.work(), CUE[i].power, CUE[i].any));
            pen.bay(i, b, t, 16);
            if (name.equals("sortie") && t >= 0) {
                double u = t - i * HangarPassage.GAP;
                if (u < HangarPassage.ticks(false)) man(men, i, HangarPassage.out(i, Math.max(0, u), false, HangarPassage.Exit.RING), HangarPassage.turned(u, false));
            }
            if (name.equals("home") && i == 2 && CUE[i].returning) man(men, i, HangarPassage.home(i, t - 60 + HangarPassage.homeTicks(), HangarPassage.Exit.RING), 0);
        }
        pen.ring(RING.angle(), RING.closed(t), RING.shift(), 0.9F * RING.glow(t), 48);
        out.append("{\"t\":").append(t).append(",\"heads\":[").append(String.join(",", heads)).append("],\"men\":[").append(String.join(",", men))
            .append("],\"light\":[").append(String.join(",", light)).append("]}");
    }

    private static void man(List<String> men, int i, double[] p, double turned) {
        men.add(String.format(Locale.ROOT, "{\"bay\":%d,\"at\":[%.4f,%.4f,%.4f],\"turned\":%.3f}", i, p[0], p[1], p[2], turned));
    }
}
