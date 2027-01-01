package fieldpreview;

import com.miophas.singularity_iteration.common.client.field.FieldMesh;
import com.miophas.singularity_iteration.common.client.hud.ArrivalFigure;
import com.miophas.singularity_iteration.common.client.hud.Bearings;
import com.miophas.singularity_iteration.common.client.hud.Brow;
import com.miophas.singularity_iteration.common.client.hud.FlightRing;
import com.miophas.singularity_iteration.common.client.hud.Horizon;
import com.miophas.singularity_iteration.common.client.hud.HudGlyphs;
import com.miophas.singularity_iteration.common.client.hud.HudIcon;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.HudView;
import com.miophas.singularity_iteration.common.client.hud.Roster;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The visor with made-up values: the classes of the mod draw it, the page shows it. */
final class HudScenes {
    static final List<String> NAMES = List.of("nano", "quantum", "relay", "flight", "flight_thrust", "flight_well", "threat", "rim_shield", "rim_cells", "rim_relay", "rim_dark", "rim_streaks", "boot", "arrival", "suit_up_relay", "suit_up_nano", "suit_up_quantum", "suit_up_eclipse", "icons", "squad", "fight", "sky");

    private static final class Sight {
        float clarity = 1, front = -1, wide = 30;
        int wake;
    }

    static byte[] pack(Map<String, String> q) {
        int w = Integer.parseInt(q.getOrDefault("w", "1280")), h = Integer.parseInt(q.getOrDefault("h", "720"));
        float t = Float.parseFloat(q.getOrDefault("t", "1"));
        float gui = Float.parseFloat(q.getOrDefault("gui", String.valueOf(Math.max(1, Math.min(w / 320, h / 240)))));
        HudView view = HudView.of(w, h, gui, Float.parseFloat(q.getOrDefault("size", "1")));
        HudInk ink = new HudInk();
        ink.begin(view, HudScenes::width, t);
        Sight s = new Sight();
        draw(q.getOrDefault("hud", "quantum"), ink, view, t, s);

        StringBuilder b = new StringBuilder("{\"layers\":[");
        int floats = 0;
        for (int i = 0; i < ink.layers(); i++) {
            FieldMesh under = ink.layer(i).under, light = ink.layer(i).light;
            b.append(i == 0 ? "" : ",").append(String.format(Locale.ROOT, "[%d,%d,%d,%d]", floats, under.vertices(), floats + under.vertices() * FieldMesh.STRIDE, light.vertices()));
            floats += (under.vertices() + light.vertices()) * FieldMesh.STRIDE;
        }
        b.append("],\"rim\":[").append(floats).append(',').append(ink.rim.vertices()).append("],\"words\":[");
        floats += ink.rim.vertices() * FieldMesh.STRIDE;
        for (int i = 0; i < ink.words.size(); i++) {
            HudInk.Word x = ink.words.get(i);
            b.append(i == 0 ? "" : ",").append(String.format(Locale.ROOT, "[\"%s\",%.2f,%.2f,%.3f,%d,%.3f]", x.text(), x.x(), x.y(), x.step(), x.rgb(), x.alpha()));
        }
        b.append(String.format(Locale.ROOT, "],\"unit\":%f,\"gui\":%f,\"clarity\":%f,\"front\":[%f,%f,%f,%f],\"wake\":%d,\"strokes\":%d}", view.unit(), gui, s.clarity, w / 2F, h / 2F,
            s.front, s.wide * view.unit(), s.wake, floats));
        while (b.length() % 4 != 0) b.append(' ');
        byte[] head = b.toString().getBytes(StandardCharsets.UTF_8);
        if (head.length % 4 != 0) {
            byte[] more = new byte[(head.length + 3) / 4 * 4];
            java.util.Arrays.fill(more, (byte) ' ');
            System.arraycopy(head, 0, more, 0, head.length);
            head = more;
        }
        float[] strokes = HudGlyphs.uniform();
        ByteBuffer out = ByteBuffer.allocate(4 + head.length + (floats + strokes.length) * 4).order(ByteOrder.LITTLE_ENDIAN);
        out.putInt(head.length).put(head);
        var v = out.asFloatBuffer();
        for (int i = 0; i < ink.layers(); i++) for (FieldMesh m : new FieldMesh[]{ink.layer(i).under, ink.layer(i).light}) v.put(m.data(), 0, m.vertices() * FieldMesh.STRIDE);
        v.put(ink.rim.data(), 0, ink.rim.vertices() * FieldMesh.STRIDE).put(strokes);
        return out.array();
    }

    /** As the uniform font of the game: 16 rows, half width for Latin letters. */
    private static float width(Object text) {
        float w = 0;
        for (char c : text.toString().toCharArray()) w += c < 0x2000 ? 8 : 18;
        return w;
    }

    private static Horizon.Gauge gauge(int order, String name, String number, float full, float next, int rgb) {
        Horizon.Gauge g = new Horizon.Gauge();
        g.order = order;
        g.name = name;
        g.number = number;
        g.full = full;
        g.next = next;
        g.rgb = rgb;
        return g;
    }

    private static Horizon.Slot slot(HudIcon icon, int order, String key, String name, int rgb, float charged, float seconds) {
        Horizon.Slot s = new Horizon.Slot();
        s.icon = icon;
        s.order = order;
        s.key = key;
        s.name = name;
        s.rgb = rgb;
        s.charged = charged;
        s.seconds = seconds;
        s.ready = charged >= 1;
        return s;
    }

    private static List<Roster.Card> squad(float t) {
        Roster.Card a = new Roster.Card(), b = new Roster.Card(), c = new Roster.Card(), d = new Roster.Card();
        a.rgb = b.rgb = c.rgb = d.rgb = HudInk.BLUE;
        a.number = "1";
        a.order = "护卫";
        a.distance = "12";
        a.shield = a.shieldMax = 3;
        a.rank = 2;
        a.kills = 14;
        a.left = "12:40";
        a.selected = true;
        a.kill = Math.max(0, 1 - t);
        a.why = "目标盯着你";
        b.number = "2";
        b.order = "牵制 劫掠兽";
        b.distance = "31";
        b.health = 0.55F;
        b.ghost = 0.72F;
        b.shield = 1;
        b.shieldMax = 3;
        b.left = "2:05";
        b.leftRgb = HudInk.AMBER;
        b.hurt = Math.max(0, 1 - t * 1.5F);
        b.why = "友军在射线上";
        b.whyRgb = HudInk.AMBER;
        c.number = "3";
        c.order = "撤回维修";
        c.orderRgb = HudInk.AMBER;
        c.distance = "48";
        c.health = 0.2F;
        c.help = true;
        c.why = "能量将尽";
        c.whyRgb = HudInk.AMBER;
        d.number = "4";
        d.order = "被击落 1:42";
        d.orderRgb = HudInk.RED;
        d.away = d.down = true;
        return List.of(a, b, c, d);
    }

    /** Ticks from the call to the contact of each piece, and to its last part: made-up numbers of the right size. */
    private static final float[] CONTACT = {30, 24, 20, 40}, CLOSED = {40, 38, 42, 56};

    private static void arrival(HudInk ink, HudView v, float tick, int order, boolean checked) {
        ArrivalFigure.Plate[] plates = new ArrivalFigure.Plate[4];
        float left = -1;
        for (int i = 0; i < 4; i++) {
            plates[i] = new ArrivalFigure.Plate();
            if (tick < CONTACT[i]) plates[i].set(ArrivalFigure.Plate.COMES, Math.max(0, tick / CONTACT[i]), 0);
            else if (tick < CLOSED[i]) plates[i].set(ArrivalFigure.Plate.CLOSES, (tick - CONTACT[i]) / (CLOSED[i] - CONTACT[i]), 0);
            else plates[i].set(ArrivalFigure.Plate.WORN, 1, Math.max(0, 1 - (tick - CLOSED[i]) / 8));
            if (tick < CLOSED[i]) left = Math.max(left, CLOSED[i] - tick);
        }
        if (!checked) ArrivalFigure.draw(ink, ArrivalFigure.top(ink, v.h()), plates, Math.min(order, HudInk.WAVE), left / 20, Math.min(1, tick / 4));
        ArrivalFigure.slot(ink, v.pxW() / v.guiScale() / 2 - 90, v.pxH() / v.guiScale() - 21, 20, Math.min(1, tick / 26), Math.max(0, tick < 26 ? 0 : 1 - (tick - 26) / 8), tick < 34 ? 1 : 0);
    }

    /** From the call to the light of the visor, with the numbers of SuitUpRules. */
    private static void suitUp(HudInk ink, HudView v, float tick, int wake, String hud, Sight sight) {
        float age = tick - (CLOSED[3] - 4);
        if (age >= 7) {
            draw(hud, ink, v, tick / 20, sight);
            float k = Math.min(1, (age - 7) * 50 / 900), s = 1 - (1 - k) * (1 - k);
            sight.wake = wake;
            sight.wide = 46;
            sight.front = k >= 1 ? -1 : s * ((float) Math.hypot(v.pxW() / 2F, v.pxH() / 2F) + 46 * v.unit());
        }
        ink.over();
        float open = age < 0 ? 1 : age < 4 ? 1 - smooth(age / 4) : age < 7 ? 0 : age < 11 ? smooth((age - 7) / 4) : 1;
        if (open < 1) ink.rim(HudInk.RIM_LIDS, wake, 0, HudInk.PI, age < 7 ? 1 : 2, 1, tick / 20, open, HudInk.REST, 1);
        arrival(ink, v, tick, wake, false);
    }

    private static float smooth(float u) { return u * u * (3 - 2 * u); }

    private static void draw(String name, HudInk ink, HudView v, float t, Sight sight) {
        float cx = v.w() / 2, cy = v.h() / 2;
        switch (name) {
            case "nano" -> {
                Horizon.Gauge heat = gauge(HudInk.CELL, "热量", "62", 0.62F, 0.86F, HudInk.AMBER), energy = gauge(HudInk.CELL, "储备", "78%", 0.78F, 0.9F, HudInk.REST);
                heat.marks = new float[]{0.7F};
                heat.note = "散热 1.3x";
                Horizon.Slot dash = slot(HudIcon.DASH, HudInk.CELL, "V", "动能冲刺", HudInk.REST, 1, 0), emp = slot(HudIcon.EMP, HudInk.CELL, "B", "电磁脉冲", HudInk.BLUE, 0.4F, 6.4F);
                dash.sinceReady = t % 1.5F;
                Horizon.draw(ink, new Horizon.Side(List.of(dash), List.of(energy)), new Horizon.Side(List.of(emp), List.of(heat)), false, false, true, false);
                Brow.draw(ink, cx, 14, Float.MAX_VALUE, List.of(new Brow.Line(Brow.WARN, "热量", "散热片已到上限", 1, 2)), List.of(new Brow.Clock(HudIcon.CAMO, HudInk.CELL, HudInk.REST, 0.6F, 7.2F, 0),
                    new Brow.Clock(HudIcon.MESH, HudInk.CELL, HudInk.AMBER, 0.2F, 1.4F, 0)), HudInk.CELL, false);
            }
            case "quantum" -> {
                Horizon.Gauge coherence = gauge(HudInk.WAVE, "相干", "84", 0.84F, 0.95F, HudInk.REST), reserve = gauge(HudInk.WAVE, "储备", "61%", 0.61F, 0.61F, HudInk.BLUE);
                Horizon.Gauge load = gauge(HudInk.WAVE, "算力", "9/14", 0.64F, 0.64F, HudInk.BLUE);
                coherence.coherence = 0.84F;
                coherence.drift = t * 4;
                load.note = "量子隧穿 · 动能回收";
                Horizon.Slot blink = slot(HudIcon.BLINK, HudInk.WAVE, "V", "量子跃迁", HudInk.BLUE, 1, 0), field = slot(HudIcon.FIELD, HudInk.WAVE, "B", "偏转力场", HudInk.REST, 1, 0);
                blink.charges = 1;
                blink.chargesMax = 3;
                blink.more = 0.6F;
                field.active = true;
                field.left = 0.7F;
                Horizon.draw(ink, new Horizon.Side(List.of(blink), List.of(coherence, reserve)), new Horizon.Side(List.of(field), List.of(load)), true, false, true, false);
                Brow.draw(ink, cx, 14, Float.MAX_VALUE, List.of(new Brow.Line(Brow.DANGER, "来袭", "相干度过低", 1, 2), new Brow.Line(Brow.NOTE, "护盾", "充能完毕", 1, 2)),
                    List.of(new Brow.Clock(HudIcon.PHASE, HudInk.WAVE, HudInk.BLUE, 0.45F, 2.6F, 0), new Brow.Clock(HudIcon.FIELD, HudInk.WAVE, HudInk.REST, 0.7F, 8, 0)), HudInk.WAVE, false);
            }
            case "relay" -> Horizon.draw(ink, new Horizon.Side(List.of(), List.of(gauge(HudInk.RELAY, "储备", "44%", 0.44F, 0.5F, HudInk.REST))), new Horizon.Side(List.of(), List.of()), false, false, true, false);
            case "flight", "flight_thrust", "flight_well" -> {
                FlightRing.State s = new FlightRing.State();
                s.core = name.equals("flight") ? FlightRing.PLAIN : name.equals("flight_well") ? FlightRing.WELL : FlightRing.THRUST;
                float speed = Math.min(1, 0.25F + t * 0.25F);
                s.kmh = 620 * speed;
                s.share = speed;
                s.barrier = 0.55F;
                s.phase = speed / 0.55F;
                s.slip = Math.max(0, Math.min(1, (speed - 0.8F) * 6));
                s.throttle = 0.7F;
                s.gain = speed < 1 ? 0.8F : 0;
                s.way = t * 60;
                s.load = 3.4F;
                s.height = 142;
                s.ground = 46;
                s.climb = 12;
                s.energy = 0.63F;
                s.lasts = 431;
                s.heading = 72 + t * 14;
                s.winds = new Object[]{"北", "东", "南", "西"};
                s.mode = speed > 0.8F ? "滑流" : speed > 0.55F ? "超相速" : "巡航";
                s.inside = true;
                s.pathX = (cx + 24) * v.unit() / v.guiScale();
                s.pathY = (cy + 16) * v.unit() / v.guiScale();
                s.horizonX0 = 0;
                s.horizonY0 = (cy + 30) * v.unit() / v.guiScale();
                s.horizonX1 = v.pxW() / v.guiScale();
                s.horizonY1 = (cy + 8) * v.unit() / v.guiScale();
                float breach = (0.55F - 0.25F) / 0.25F;
                if (t > breach) s.sinceBreach = t - breach;
                FlightRing.world(ink, s, cx, cy);
                FlightRing.draw(ink, s, cx, cy, 1, false);
            }
            case "threat" -> {
                Bearings b = new Bearings();
                b.add(Bearings.Kind.HUNTER, 0.9F, 0.8F, -1);
                b.add(Bearings.Kind.HUNTER, 0.96F, 0.4F, -1);
                b.add(Bearings.Kind.WATCH, -0.7F, 0.3F, -1);
                b.add(Bearings.Kind.HIT, 2.6F, Math.min(1, t * 0.6F), 0.8F);
                b.add(Bearings.Kind.SHOT, -2.2F, 0.4F, -1);
                b.add(Bearings.Kind.BLAST, -1.5F, 0.6F, 1.6F);
                b.add(Bearings.Kind.ALLY, 3.1F, 0.4F, -1, 0x7FD8FF, "突击");
                b.evade = -1.57F;
                b.evadeWord = "左闪";
                b.draw(ink, cx, cy, 98, false);
            }
            case "rim_shield" -> ink.rim(HudInk.RIM_WAVE, HudInk.WAVE, 1.2F, 0.9F, 0.42F, 0.9F, t, Math.min(2, 0.3F + t * 2), HudInk.BLUE, 0.9F);
            case "rim_cells" -> ink.rim(HudInk.RIM_WAVE, HudInk.CELL, -1.2F, 0.9F, 0.42F, 0.9F, t * 0.4F, 1.6F, HudInk.AMBER, 0.9F);
            case "rim_relay" -> ink.rim(HudInk.RIM_WAVE, HudInk.RELAY, 0, HudInk.PI, 0.30F, 0.9F, t * 0.3F, 1.6F, HudInk.REST, 0.9F);
            case "rim_dark" -> {
                ink.rim(HudInk.RIM_DARK, 0, 0, HudInk.PI, 0.5F, 1, t, 0.85F, 0x5A0C06, 0.8F);
                ink.rim(HudInk.RIM_WAVE, HudInk.WAVE, 0, HudInk.PI, 0.35F, 0.3F, t, 2, HudInk.RED, 0.6F);
            }
            case "rim_streaks" -> ink.rim(HudInk.RIM_STREAKS, HudInk.WAVE, 0, HudInk.PI, 1, 1, t, 1, HudInk.BLUE, 0.9F);
            case "boot" -> {
                draw("quantum", ink, v, t, sight);
                float k = Math.min(1, t / 0.9F);
                sight.front = k * 420 * v.unit();
                ink.rim(HudInk.RIM_LIDS, HudInk.WAVE, 0, HudInk.PI, 1, 1, t, k * k, HudInk.REST, 1);
            }
            case "arrival" -> arrival(ink, v, t * 20, HudInk.WAVE, false);
            case "suit_up_relay" -> suitUp(ink, v, t * 20, HudInk.RELAY, "relay", sight);
            case "suit_up_nano" -> suitUp(ink, v, t * 20, HudInk.CELL, "nano", sight);
            case "suit_up_quantum" -> suitUp(ink, v, t * 20, HudInk.WAVE, "quantum", sight);
            case "suit_up_eclipse" -> suitUp(ink, v, t * 20, HudInk.UMBRA, "quantum", sight);
            case "squad" -> {
                String[] carries = {"压上 顺风", "对攻 均势", "掩护你", "带你脱离", "待命"};
                int carry = (int) (t / 1.5F) % carries.length;
                float top = Roster.posture(ink, 8, v.h() * 0.17F, carry, carries[carry], false);
                Roster.draw(ink, 8, top, v.h() - 84, squad(t), new Roster.Finisher("合击", t > 1 ? "同步 就绪" : "72%", t > 1 ? 1 : 0.72F, t > 1), new Roster.Boss("凋灵", 0.63F), false);
                ink.push();
                ink.move(cx - 60, cy - 20);
                Roster.sign(ink, "1", "24", HudInk.BLUE, true, 0.9F);
                ink.move(110, 30);
                Roster.sign(ink, "3", "118", HudInk.DIM, false, 0.9F);
                ink.pop();
                for (int k = 0; k < carries.length; k++) Roster.posture(ink, cx + 70, v.h() * 0.17F + k * 13, k, carries[k], false);
            }
            case "fight" -> {
                draw("threat", ink, v, t, sight);
                draw("quantum", ink, v, t, sight);
                Roster.draw(ink, 8, v.h() * 0.17F, v.h() - 84, squad(t), new Roster.Finisher("合击", "72%", 0.72F, false), null, false);
                ink.rim(HudInk.RIM_WAVE, HudInk.WAVE, 1.2F, 0.9F, 0.34F, 0.9F, t, Math.min(2, 0.3F + t * 2), HudInk.BLUE, 0.7F);
            }
            case "sky" -> {
                draw("flight_thrust", ink, v, t, sight);
                Horizon.Gauge coherence = gauge(HudInk.WAVE, "相干", "84", 0.84F, 0.95F, HudInk.REST), reserve = gauge(HudInk.WAVE, "储备", "61%", 0.61F, 0.61F, HudInk.BLUE);
                ink.push();
                ink.fade(0.5F);
                Horizon.draw(ink, new Horizon.Side(List.of(), List.of(coherence, reserve)), new Horizon.Side(List.of(), List.of(gauge(HudInk.WAVE, "算力", "9/14", 0.64F, 0.64F, HudInk.BLUE))), false, false, false, false);
                ink.pop();
                ink.rim(HudInk.RIM_STREAKS, HudInk.WAVE, 0, HudInk.PI, 1, 1, t, 1, HudInk.BLUE, 0.5F);
            }
            case "icons" -> {
                HudIcon[] all = HudIcon.values();
                for (int i = 0; i < all.length; i++) {
                    all[i].draw(ink, cx - 180 + i % 7 * 60, cy - 60 + i / 7 * 60, 3, HudInk.REST, 1);
                    ink.text(all[i].name(), cx - 180 + i % 7 * 60, cy - 60 + i / 7 * 60 + 22, 5, 0.5F, HudInk.DIM, 1);
                }
                ink.digits("0123456789 -+.:/% 12:45", cx - 180, cy + 70, 22, 0, HudInk.REST, 1);
                ink.digits("0123456789 3.4 80% 12:45", cx - 180, cy + 105, 8, 0, HudInk.REST, 1);
                ink.digits("\u25b2 12 \u25bc 34 45\u00b0", cx + 10, cy + 105, 8, 0, HudInk.REST, 1);
            }
            default -> { }
        }
    }
}
