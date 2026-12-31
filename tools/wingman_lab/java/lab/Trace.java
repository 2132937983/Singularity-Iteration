package lab;

import com.miophas.singularity_iteration.common.armory.mind.*;
import java.util.Locale;

/** What the observer plays back: the world once, then every tick of every body with what it does and why. */
final class Trace {
    private final StringBuilder out = new StringBuilder(1 << 20);
    private final Sim s;

    Trace(Sim s) { this.s = s; }

    private static String n(double v) { double r = Math.rint(v * 100) / 100; return r == Math.rint(r) ? Long.toString((long) r) : String.format(Locale.ROOT, "%.2f", r); }
    private static String v(V3 p) { return n(p.x()) + "," + n(p.y()) + "," + n(p.z()); }

    void tick() {
        out.append(s.now == 0 ? "" : ",\n").append("{\"o\":[").append(v(s.ownerPos)).append(',').append(v(s.ownerLook)).append(',').append(n(s.ownerHp)).append("],\"d\":[");
        boolean first = true;
        for (Drone d : s.squad) {
            out.append(first ? "" : ",").append('[').append(d.id).append(',').append(v(d.pos)).append(',').append(v(d.vel)).append(',').append(n(d.down && !d.home ? 0 : d.hp / d.kit.body()))
                .append(',').append(d.on).append(",\"").append(d.act).append("\",\"").append(d.why).append("\",\"").append(d.way).append("\",");
            out.append(d.goal == null ? "0" : "[" + v(d.goal) + "]");
            var rest = d.nav.rest();
            out.append(",[");
            for (int i = 0; i < Math.min(12, rest.size()); i++) out.append(i == 0 ? "" : ",").append(v(rest.get(i)));
            out.append("],").append(d.tows).append(',').append(d.frame.pack()).append(']');
            first = false;
        }
        if (s.wearer != Wearer.PLAIN) out.append("],\"w\":[\"").append(s.wearer.stage()).append("\",").append(s.wearer.left());
        out.append("],\"m\":[");
        first = true;
        for (Mob m : s.mobs) { out.append(first ? "" : ",").append('[').append(m.id).append(',').append(m.kind.ordinal()).append(',').append(v(m.pos)).append(',').append(n(m.hp / m.kind.hp)).append(',').append(m.prey).append(',').append(m.fuse > 0 ? 1 : 0).append(']'); first = false; }
        out.append("],\"s\":[");
        first = true;
        for (Sim.Shot t : s.shots) { out.append(first ? "" : ",").append('[').append(t.ours ? 1 : 0).append(',').append(v(t.pos)).append(',').append(v(t.vel)).append(']'); first = false; }
        out.append(']');
        if (s.policy instanceof Fresh f) {
            out.append(",\"p\":\"").append(f.mind.nerve.posture()).append(' ').append(n(f.mind.nerve.share())).append("\",\"k\":[");
            first = true;
            for (Contact c : f.mind.picture.all()) { out.append(first ? "" : ",").append('[').append(c.id).append(',').append(v(c.where(s.now))).append(',').append(n(c.sure(s.now))).append(',').append(n(c.blur(s.now))).append(']'); first = false; }
            out.append("],\"n\":[");
            first = true;
            for (SquadMind.Note x : f.mind.notes()) if (x.at() == s.now) { out.append(first ? "" : ",").append("\"W").append(x.who() - 99).append(": ").append(word(x.from())).append(" -> ").append(word(x.to())).append(" (").append(x.to().why()).append(")\""); first = false; }
            out.append(']');
        }
        out.append('}');
    }

    private static String word(Job j) { return j.kind() + (j.on() >= 0 ? " #" + j.on() : ""); }

    String json() {
        StringBuilder w = new StringBuilder();
        World b = s.world;
        // runs of equal blocks along x
        for (int y = 0; y < b.sy; y++) for (int z = 0; z < b.sz; z++) for (int x = 0; x < b.sx; ) {
            byte a = b.at(x, y, z);
            int e = x;
            while (e < b.sx && b.at(e, y, z) == a) e++;
            boolean inside = true;
            for (int i = x; i < e && inside; i++) inside = b.solid(i, y + 1, z) && b.solid(i, y, z - 1) && b.solid(i, y, z + 1);
            if (a != 0 && !(inside && x > 0 && e < b.sx)) w.append(w.isEmpty() ? "" : ",").append(x).append(',').append(y).append(',').append(z).append(',').append(e - x).append(',').append(a);
            x = e;
        }
        StringBuilder kits = new StringBuilder(), kinds = new StringBuilder();
        for (Drone d : s.squad) kits.append(kits.isEmpty() ? "" : ",").append("\"").append(d.id).append("\":\"").append(d.kit.suit()).append(' ').append(d.kit.core()).append(' ').append(d.kit.arm()).append("\"");
        for (Mob.Kind k : Mob.Kind.values()) kinds.append(kinds.isEmpty() ? "" : ",").append("[\"").append(k).append("\",").append(k.w).append(',').append(k.h).append(']');
        return "{\"scene\":\"" + s.scene.name + "\",\"what\":\"" + s.scene.what + "\",\"policy\":\"" + s.policy.name() + "\",\"size\":[" + b.sx + "," + b.sy + "," + b.sz + "],\"blocks\":[" + w
            + "],\"kits\":{" + kits + "},\"kinds\":[" + kinds + "],\"ticks\":[\n" + out + "]}";
    }
}
