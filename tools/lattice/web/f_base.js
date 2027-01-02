// PROJECT BASTION II, prototype one: each base in motion. Three places to stand, one thing that only this building does.
import { Frame } from './gl.js';
import { V, M, E, part, mix } from './math.js';
import { chamber, deep, skybow, wafer, ring, at, BODY } from './bases.js';
import { pose, POSE, walk, person, stand } from './actor.js';
import { body } from './model.js';
import { tag } from './ink.js';
const shot = (l, t, long) => { let n = 0; l.forEach((q, i) => { if (t >= q[0]) n = i; }); const q = l[n], k = part(t, q[0], l[n + 1]?.[0] ?? long); return { title: q[1], cam: { eye: V.mix(q[2], q[3], k), at: V.mix(q[4], q[5], k), fov: q[6] || 64 } }; };
const go = (f, e, from, to, t, t0, v = 3.6) => { const l = V.len(V.sub(to, from)), d = Math.max(0, Math.min(l, (t - t0) * v)), k = d > 0 && d < l ? 1 : 0, u = V.unit(V.sub(to, from)), yaw = Math.atan2(u[0], u[2]) * 180 / Math.PI; person(f, e, stand(V.mix(from, to, d / l), yaw), pose([walk(d, k), 1], ['rest', 1 - k])); };
const FLY = { chest: [14, 0, 0], head: [-16, 0, 0], upperarm_l: [14, 0, 16], upperarm_r: [14, 0, -16], thigh_l: [10, 0, 3], thigh_r: [4, 0, -3], shin_l: [18, 0, 0], shin_r: [26, 0, 0], foot_l: [24, 0, 0], foot_r: [24, 0, 0] };

/** The hoist brings a suit down the nave, the lift comes out of the pit, the door is two blocks thick. */
const tour_deep = { base: deep, long: 16, at(e, s, t) {
  const f = new Frame(), L = [[0, ['岩心 · 地下战略基地', '墙是凿出来的，重量由门形拱架落到地上'], [5.2, 2.2, 13.0], [4.4, 2.6, 10.6], [-1.5, 5.2, -12], [-1.5, 5.0, -12], 74], [5.4, ['行车吊着整座甲座走过中殿', '重物归机械，轻件归晶格'], [-8.4, 7.6, 7.0], [-8.2, 7.4, 3.6], [.5, 5.0, -5.5], [.5, 4.6, -7.5], 66], [10.6, ['竖井平台升到地面', '整备、武器、僚机各占一侧，中间永远让出来'], [8.0, 1.9, 3.0], [7.2, 2.1, 1.4], [-1.2, 1.7, -7.2], [-1.4, 2.1, -7.2], 70]], S = shot(L, t, 16);
  s.live(f, { gate: part(t, .6, 3.6), crane: mix(9, -19, E.inout(part(t, 3.0, 11.5))), hook: 1.4 * E.heavy(part(t, .5, 2.2)) - 1.4 * E.heavy(part(t, 11.5, 13)), lift: mix(-3.9, .08, E.heavy(part(t, 10.9, 14.0))), docks: [], open: { 2: E.soft(part(t, 7, 8)) } });
  go(f, e, [6.9, .02, 13], [6.9, .02, -6], t, .8, 2.2); go(f, e, [-9, .02, -20], [-9, .02, 4], t, 1, 3.2); return { frame: f, ink: [], ...S };
} };
/** The roof opens like two wings; two wingmen leave through it; the far end is the sky. */
const tour_sky = { base: skybow, long: 16, at(e, s, t) {
  const f = new Frame(), L = [[0, ['天弓 · 空天母舰机库', '十道肋拱跨过四十四格，中间没有一根柱子'], [9.5, 2.4, 31.5], [8.4, 2.8, 29.0], [-2, 6.2, 0], [-2, 6.4, -4], 74], [5.4, ['整个屋顶从脊线分开', '一节一节让开，像弓张满'], [-15.2, 9.8, 27], [-14.6, 9.4, 23], [3, 9.6, -2], [3, 10.6, -4], 74], [11.0, ['僚机离架', '从屋顶走，不占跑道'], [-8.6, 1.9, 3.6], [-8.0, 2.0, 2.4], [-19, 4.6, -9], [-14, 11.5, -10], 74]], S = shot(L, t, 16);
  const docks = Array.from({ length: 10 }, (_, i) => { if (![4, 6, 8, 5, 7].includes(i)) return {}; const u = { 4: 2, 6: 1, 8: 0, 7: 3, 5: 4 }[i], t0 = 11.5 + u * .28, a = E.inout(part(t, t0, t0 + 1.3)), d = Math.max(0, t - t0 - 1.0), q = M.at(s.dockAt(i), [0, .05 + 1.1 * a, .28 + 4.2 * a]); return { hold: 1 - part(t, t0 - .4, t0), glow: .4 + .6 * a, off: M.all(M.move(q[0], q[1] + 3.2 * d * d + 1.5 * d, q[2]), M.yaw(i % 2 ? -90 : 90), M.pitch(8 * a), M.size(BODY)), gear: { SHUT: .8 * a, POWER: a }, body: a > 0 ? body(pose(['rest', 1], [FLY, a])) : undefined }; });
  s.live(f, { roof: part(t, 5.6, 10.4), docks }); go(f, e, [6.2, .05, 30], [3.0, .05, 6], t, .2, 3.6); go(f, e, [4, .05, -24], [4, .05, 4], t, 0, 2.6); return { frame: f, ink: [], ...S };
} };
/** Everything is carried above the heads; the glass opens; light comes from everywhere. */
const tour_wafer = { base: wafer, long: 15, at(e, s, t) {
  const f = new Frame(), L = [[0, ['晶圆 · 数字化精密工业', '天花就是灯，货在头顶走，地面只留给人'], [7.3, 1.9, 19.2], [6.6, 2.2, 16.4], [-2, 3.7, -4], [-2, 3.5, -5], 74], [5.2, ['运载车沿天花轨道不停', '工位、料库、整备位由它们串起来'], [12.0, 6.5, -15.2], [12.0, 6.4, -12.0], [9.0, 4.0, 3], [8.6, 4.0, 6], 72], [10.0, ['玻璃整备位', '门开，人进中央平台'], [-1.9, 1.9, 7.6], [-1.3, 1.8, 5.6], [3.4, 1.7, -2.6], [3.6, 1.7, -3.0], 66]], S = shot(L, t, 15);
  const o = E.heavy(part(t, 10.6, 11.9)); s.live(f, { ride: t * 2.6, open: { 5: o, 6: o }, lift: 0 }); go(f, e, [3.1, .03, 19], [3.1, .03, 9], t, .2, 2.6); go(f, e, [0, .03, 8.6], [0, .17, .6], t, 9.6, 3.0); return { frame: f, ink: [], ...S };
} };
/** The magazine turns, the breech shuts, the shaft lights up, the sky opens. */
const tour_chamber = { base: chamber, long: 15, at(e, s, t) {
  const f = new Frame(), L = [[0, ['枪膛 · 一座基地就是一支枪', '八个整备位是弹仓，转过来的那一个正对着你'], [6.9, 5.9, 8.4], [6.2, 5.6, 8.0], [-1.6, 2.6, -2.6], [-1.6, 2.6, -2.6], 72], [5.2, ['站在枪膛里往上看', '竖井壁上的灯是膛线，绕着往上走'], [1.3, .8, 5.0], [.8, .8, 4.2], [-.4, 6.0, -3.2], [-.4, 9.6, -1.8], 84], [10.4, ['指挥室从半空看着中央', '天门就是枪口'], [-2.2, 10.2, -12.95], [-2.0, 10.1, -12.75], [-.4, 7.4, 3], [0, 6.4, 3], 76]], S = shot(L, t, 15);
  const sky = part(t, 6.2, 9.8); s.live(f, { turn: -45 + 45 * E.heavy(part(t, 1.0, 2.5)) + 45 * E.heavy(part(t, 11.4, 12.9)), sky, gate: 1 - part(t, 2.2, 4.6) }); f.exp = mix(1, .74, E.soft(sky));
  if (sky > 0) for (const g of s.grooves) { const h = (g[1] - 9) / 12.4, a = E.soft(part(sky * 1.1 - h, 0, .1)) * (.45 + .6 * Math.max(0, Math.sin((h * 3.2 - (t - 6) * 1.1) * 6.283)) ** 8); if (a < .02) continue; const S0 = ring(g[3], 0, .47), c = g.slice(0, 3), v = [0, .15, 0]; f.quad(V.sub(V.sub(c, S0), v), V.sub(V.add(c, S0), v), V.add(V.add(c, S0), v), V.add(V.sub(c, S0), v), V.mul([.85, .95, 1], a)); }
  person(f, e, stand([0, .12, .2], 180), pose(['rest', 1], [{ head: [-30, 0, 0] }, E.soft(part(t, 5.6, 6.6)) * (1 - E.soft(part(t, 10, 11)))])); return { frame: f, ink: [], ...S };
} };
export const TOURS = { tour_deep, tour_sky, tour_wafer, tour_chamber };
