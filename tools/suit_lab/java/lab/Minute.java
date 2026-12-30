// SPDX-License-Identifier: Apache-2.0
package lab;

import com.miophas.singularity_iteration.common.suit.rule.Blueprint;
import com.miophas.singularity_iteration.common.suit.rule.CriticalHeat;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.common.suit.rule.Overdraft;
import com.miophas.singularity_iteration.common.suit.rule.Totality;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Some time of pressing one or more action keys as fast as the rules let it, tick by tick. The payment, the cooldowns, the regeneration and the
 * locks are those of NanoBursts / QuantumCore written again here (those classes need Minecraft); Overdraft, CriticalHeat and
 * Totality are the real ones.
 */
final class Minute {
    enum Style { PATIENT, GREEDY }

    final Map<String, Integer> fired = new LinkedHashMap<>();
    final List<Float> level = new ArrayList<>();
    final List<String> marks = new ArrayList<>();
    float cap;
    int locked, excited, overdrafts, totalityTicks;
    double paid, regained;

    int total() { return fired.values().stream().mapToInt(Integer::intValue).sum(); }

    static Minute nano(Suit suit, Style style, int ticks, List<String> keys) {
        Minute m = new Minute();
        var levels = suit.levels();
        m.cap = suit.heatCap();
        int thermo = levels.getOrDefault(Blueprint.THERMOREGULATOR, 0);
        float shed = (float) (Facts.number("heatDissipationPerSecond") / 20) * (thermo > 0 ? Figure.HEAT_SHED.f(thermo) : 1);
        float resume = m.cap * (float) Facts.number("overheatResumeBelow") / 100, heat = 0;
        boolean over = false;
        Map<String, Integer> cool = new LinkedHashMap<>();
        Overdraft credit = new Overdraft();
        for (int t = 0; t < ticks; t++) {
            cool.replaceAll((k, v) -> Math.max(0, v - 1));
            heat = Math.max(0, heat - shed);
            if (over && heat <= resume) over = false;
            if (!over && t % 5 == 0) for (String key : keys) {
                Facts.Burst b = Facts.BURSTS.get(key);
                if (!levels.containsKey(Blueprint.byId(key)) || cool.getOrDefault(key, 0) > 0) continue;
                boolean room = CriticalHeat.room(heat, m.cap, b.heat());
                if (!room && style == Style.PATIENT) continue;
                var verdict = credit.press(key, room, true, t);
                if (verdict == Overdraft.Verdict.WARN) break;
                boolean forced = verdict == Overdraft.Verdict.OVERDRAW;
                heat = forced ? m.cap : Math.min(m.cap, heat + b.heat());
                m.paid += b.heat();
                cool.put(key, b.cooldown());
                m.fired.merge(key, 1, Integer::sum);
                if (forced) { over = true; m.overdrafts++; m.marks.add(t + ":" + key); }
                break;
            }
            if (over) m.locked++;
            if (CriticalHeat.excited(heat, m.cap, over)) m.excited++;
            if (t % 10 == 0) m.level.add(heat);
        }
        return m;
    }

    static Minute quantum(Suit suit, Style style, int ticks, List<String> keys, boolean eclipse) {
        Minute m = new Minute();
        var levels = suit.levels();
        m.cap = suit.coherenceMax();
        int linings = suit.lined ? 4 : 0;
        float held = m.cap;
        int dark = 0, field = 0;
        long last = -1000;
        Map<String, Integer> cool = new LinkedHashMap<>();
        int charges = Figure.BLINK_CHARGES.i(levels.getOrDefault(Blueprint.PHASE_JUMP_DRIVE, 0)), most = charges, recharge = 0;
        Overdraft credit = new Overdraft();
        Totality total = new Totality();
        boolean ran = false;
        for (int t = 0; t < ticks; t++) {
            boolean free = total.running(t);
            if (ran && !free) { held = 0; dark = Totality.DARK; }
            ran = free;
            if (free) m.totalityTicks++;
            cool.replaceAll((k, v) -> Math.max(0, v - 1));
            if (charges < most && --recharge <= 0) { charges++; recharge = blinkWait(free); }
            if (dark > 0) { dark--; m.locked++; }
            else if (t % 5 == 0) {
                for (String key : keys) {
                    Facts.Action a = Facts.ACTIONS.get(key);
                    boolean blink = key.equals("blink");
                    if (levels.getOrDefault(Blueprint.byId(a.unit()), 0) < a.level() || (blink ? charges == 0 : cool.getOrDefault(key, 0) > 0)) continue;
                    boolean room = free || Overdraft.covers(held, a.cost());
                    if (!room && style == Style.PATIENT) continue;
                    var verdict = credit.press(key, room, true, t);
                    if (verdict == Overdraft.Verdict.WARN) break;
                    if (blink) { if (charges-- == most) recharge = blinkWait(free); }
                    else cool.put(key, free ? Totality.cooldown(a.cooldown()) : a.cooldown());
                    m.fired.merge(key, 1, Integer::sum);
                    last = t;
                    if (verdict == Overdraft.Verdict.OVERDRAW) {
                        m.overdrafts++;
                        m.marks.add(t + ":" + key);
                        if (!(eclipse && total.begin(t))) { dark = Overdraft.lock((int) Facts.number("decoherenceTicks"), a.cost() - held); held = 0; }
                    } else if (!free) {
                        held -= a.cost();
                        m.paid += a.cost();
                        if (held <= 0.001F) dark = (int) Facts.number("decoherenceTicks");   // spent to the last point
                    }
                    break;
                }
                if (dark == 0 && !total.running(t) && t - last >= Facts.number("regenDelayTicks") && held < m.cap) {
                    double rate = Facts.number("coherenceRegenPerSecond") * (1 + Figure.COHERENCE_GAIN.at(levels.getOrDefault(Blueprint.COHERENCE_CAPACITOR, 0)))
                        * (1 + Figure.COMPUTE_GAIN.at(levels.getOrDefault(Blueprint.COMPUTE_CORE, 0))) * (1 + 0.10 * linings);
                    float points = (float) Math.min(m.cap - held, rate / 4);
                    held += points;
                    m.regained += points;
                }
            }
            if (t % 10 == 0) m.level.add(held);
        }
        return m;
    }

    private static int blinkWait(boolean free) { int w = Facts.ACTIONS.get("blink").cooldown(); return free ? Totality.cooldown(w) : w; }
}
