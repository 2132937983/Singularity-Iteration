// PROJECT BASTION II, prototype five: one departure, from rest to rest. The base is a gun: the magazine turns, the breech shuts, the shaft is the barrel, the sky is the muzzle.
import { Frame } from './gl.js';
import { V, M, E, part, mix, clamp, hash } from './math.js';
import { chamber, ring, at, BODY, gun } from './bases.js';
import { route, way, corners, box, troop, mid, packet } from './lattice.js';
import { tag } from './ink.js';
import { person, pose, POSE, stand, walk, held, bound, GUN } from './actor.js';
import { body } from './model.js';
import { quantum, DRAWING } from './f_suit.js';
import { lockAt, nest } from './f_swarm.js';
import { SUIT, BAY, DOCK, far } from './f_digital.js';

/** When things happen, in seconds. */
export const CUE = { gate: 5.3, walk: 6.0, known: 10.7, net: 13.4, wake: 17.3, turn: 18.5, wall: 19.6, units: 20.6, suit: 22.9, gun: 28.3, take: 30.7, wing: 32.7, sky: 35.2, brace: 39.5, go: 40.5, out: 41.35, shut: 44.3, end: 54.9 };
const C = CUE, WING = [45, 135, 225, 315], FLY = { chest: [10, 0, 0], head: [-14, 0, 0], upperarm_l: [14, 0, 16], upperarm_r: [14, 0, -16], forearm_l: [-10, 0, 0], forearm_r: [-10, 0, 0], thigh_l: [8, 0, 3], thigh_r: [2, 0, -3], shin_l: [16, 0, 0], shin_r: [24, 0, 0], foot_l: [24, 0, 0], foot_r: [24, 0, 0] };
const Z = t => t < 10.5 ? mix(24, 9, part(t, C.walk, 10.5)) : mix(9, .2, 1 - (1 - part(t, 10.5, 14.5)) ** 1.25);
/** How high he is after he has left. */
const climb = d => d <= 0 ? 0 : d < .85 ? 6 * d + 30 * d * d : 26.8 + 34 * (1 - Math.exp(-(d - .85) * 1.5));
const man = t => { const d = t - C.go, h = climb(d), q = Math.max(0, d - .9); return [-5.5 * q * q * .6, .12 + h, t < C.go ? Z(t) : .2 - 3.2 * q * q * .6]; };
const wing = (s, i, t) => {
  const a = WING[i], D = s.dockAt(a), t0 = C.wing + .35 + i * .16, g = E.inout(part(t, t0, t0 + 1.5)), turn = 70 * E.inout(part(t, t0 + .9, C.go + 1)), d = t - (C.go + .28 + i * .11), up = d <= 0 ? 0 : d < .75 ? 4 * d + 22 * d * d : 15.4 + 30 * (1 - Math.exp(-(d - .75) * 1.35)), q = Math.max(0, d - .75);
  const r0 = 12.47, r = mix(r0, 6.0, g) * (d > 0 ? mix(1, .42, E.soft(part(d, 0, .7))) : 1) + 7 * q ** 1.4, A = a + turn + 120 * E.soft(part(d, 0, .9)), y = 12.35 - .28 * E.bump(part(t, t0 - .1, t0 + .5)) + 1.0 * g + .08 * Math.sin(t * 2.1 + i * 1.7) * g + up, p = ring(A, r, 0, y); return { p, yaw: A + 180, lean: -18 * E.bump(part(t, t0, t0 + 1.3)) + (d > 0 ? 10 : 0), free: part(t, t0 - .35, t0), g, d };
};

const SHOTS = [ // from, title, sub, camera(t in the shot 0..1, t)
  [0, '01 待机', '灯只留一成，弹仓自己换位，后勤照常', k => ({ eye: V.mix([7.6, 11.2, 7.9], [6.9, 10.3, 7.6], k), at: [-1.2, 1.6, -1.6], fov: 62 })],
  [C.gate - .2, '02 进入', '弹仓把空位转到门口，给人让路', k => ({ eye: V.mix([2.5, 1.35, 1.6], [2.2, 1.5, 2.5], k), at: [0, 2.1, 13], fov: 60 })],
  [10.5, '03 识别', '不用停下来', (k, t) => { const z = man(t)[2]; return { eye: [2.5, 1.75, z - 3.3 + .5 * k], at: [-.35, 1.35, z - .1], fov: 54 }; }],
  [C.net, '04 数字层短暂显现', '只连这次出击要用到的东西', k => ({ eye: V.mix([4.9, 6.9, 8.1], [4.3, 6.5, 7.9], k), at: [-1.7, 4.9, -3.4], fov: 80 })],
  [C.wake, '05 整备位激活', '甲座亮起，托架抬起；人转过身来', k => ({ eye: V.mix([1.9, 2.0, 4.0], [1.6, 2.0, 3.3], k), at: [-.35, 1.55, -5], fov: 56 })],
  [C.wall, '06 武器壁展开', '07 微型单元释放：八组，各占枪的一个角', k => ({ eye: V.mix([-7.9, 2.1, -2.7], [-9.5, 1.8, -2.1], E.inout(k)), at: V.mix([-12.6, 3.2, -.6], [-12.0, 1.35, .1], E.inout(k)), fov: 72 })],
  [C.suit - .1, '08 着装', '每块甲先停在自己的位置外面，再从脚到头合上', (k, t) => ({ eye: V.mix([2.2, 1.7, 4.9], [1.5, 1.55, 4.7], E.inout(k)), at: [0, 1.42, 0], fov: 44 })],
  [C.gun, '09 武器调取', '角在哪，力就在哪', k => ({ eye: V.mix([-3.3, 1.95, 4.3], [-3.0, 1.8, 3.9], E.inout(k)), at: V.mix([-3.0, 1.6, -1.6], [-.35, 1.45, .3], E.inout(part(k, .12, .55))), fov: 60 })],
  [C.wing - .3, '10 僚机解除停靠', '锁臂先松开，再离位', k => ({ eye: V.mix([2.6, 14.6, 8.6], [1.6, 14.9, 8.2], k), at: [-.6, 13.4, -5], fov: 66 })],
  [C.sky - .2, '11 出击口展开', '天门从中间向两边打开，膛线从下往上亮', k => ({ eye: V.mix([1.9, .75, 4.4], [1.7, .7, 4.0], k), at: V.mix([-.3, 7.2, -2.2], [-.3, 8.6, -2.0], E.soft(k)), fov: 84 })],
  [C.brace, '12 部署', '', (k, t) => { const y = man(t)[1]; return { eye: [2.7, 1.1, 4.6], at: [0, Math.max(1.5, mix(1.5, y, E.soft(part(t, C.go, C.go + .3)))), 0], fov: 62 }; }],
  [C.go + .42, '12 部署', '', k => ({ eye: [2.3, 23.2, 2.7], at: [-.2, 8, -.2], fov: 78 })],
  [C.out, '12 部署', '一人四机', (k, t) => { const y = man(t)[1]; return { eye: V.mix([14, 32.5, 18.5], [15.5, 34.5, 20.5], k), at: [mix(0, -4, k), 25 + .62 * (Math.max(27, y) - 27), 0], fov: 60 }; }],
  [C.shut, '13 恢复', '天门合上，武器壁关好，单元回家，弹仓转到下一套', k => ({ eye: V.mix([7.2, 10.5, 7.7], [7.6, 11.2, 7.9], k), at: [-1.2, mix(3.2, 1.6, E.soft(part(k, 0, .5))), -1.6], fov: 62 })],
];
const flag = { base: chamber, long: C.end, at(e, s, t, o) {
  const f = new Frame(), ink = []; let n = 0; SHOTS.forEach((q, i) => { if (t >= q[0]) n = i; }); const S = SHOTS[n], end = SHOTS[n + 1]?.[0] ?? C.end, k = part(t, S[0], end);
  // what the building does
  const wakeUp = E.soft(part(t, 7.6, 10.4)), rest = E.soft(part(t, C.shut + 2.2, C.shut + 5)), day = wakeUp * (1 - rest), turn = -90 + 45 * E.heavy(part(t, 1.9, 3.3)) + 45 * E.heavy(part(t, C.gate - .1, C.gate + 1.35)) + 45 * E.heavy(part(t, C.shut + 4.0, C.shut + 5.5));
  const gate = part(t, C.gate, C.gate + 2.0) * (1 - part(t, 14.6, 16.6)), sky = part(t, C.sky, C.sky + 3.6) * (1 - part(t, C.shut - .4, C.shut + 2.4)), set = (g, v) => s.level[s.g(g)] = v;
  set('low', mix(.2, 1, day)); set('work', mix(.28, 1, day)); set('shaft', mix(.10, 1, E.soft(part(t, 9, 12)) * (1 - rest)) * (1 - .35 * sky)); set('tunnel', .9); set('room', mix(.5, 1, day));
  const q = t - C.suit, suiting = q > 0, own = E.soft(part(t, C.wake, C.wake + .6)), away = t > C.suit;
  const racks = {}; for (const a of [270, 90]) for (const u of [-1, 0, 1]) { const w = C.wall + .15 + (u + 1) * .16 + (a == 90 ? .1 : 0); racks[a + ',' + u] = { open: E.soft(part(t, w, w + .75)) * (1 - E.soft(part(t, C.shut + .6 + u * .15, C.shut + 1.5 + u * .15))) }; }
  const out = E.heavy(part(t, C.wall + 1.1, C.wall + 1.7)), name = 'electric_rifle', free = t >= C.wall + 1.1; Object.assign(racks['270,0'], { guns: [free ? null : name, 'quantum_saber', 'plasma_gun'], out: [out * (1 - part(t, 32, 32.6)), 0, 0] });
  const docks = WING.map((a, i) => { const w = wing(s, i, t), m = M.all(M.move(...w.p), M.yaw(w.yaw), M.pitch(w.lean), M.size(BODY)); if (w.g > 0 && t < C.shut) { f.round(w.p, .6); if (w.d > 0) for (let j = 0; j < 9; j++) { const a0 = wing(s, i, t - j * .045), a1 = wing(s, i, t - (j + 1) * .045); f.seg(V.add(a0.p, [0, .7, 0]), V.add(a1.p, [0, .7, 0]), .8 * (1 - j / 9) * part(w.d, 0, .2), 2.6, 1); } }
    return { hold: 1 - w.free * (1 - part(t, C.shut, C.shut + 1)), here: t < C.shut ? 1 : 0, off: m, glow: mix(.25, 1, E.soft(part(t, C.wing - .3 + i * .1, C.wing + .2 + i * .1))), gear: { SHUT: .8 * w.g, POWER: w.g }, body: w.g > 0 ? body(pose(['rest', 1], [FLY, w.g])) : undefined }; });
  s.live(f, { turn, gate, sky, racks, docks, glow: mix(.35, 1, day), gone: away ? { 4: 1 } : {}, yoke: { 4: .22 * E.heavy(part(t, C.wake + .3, C.wake + .9)) * (1 - E.soft(part(t, C.suit + 3, C.suit + 4))) }, podglow: { ...Object.fromEntries([1, 2, 3, 5, 6, 7].map(i => [i, mix(.12, .5, day)])), 4: mix(mix(.12, .5, day), 1, own) * (1 - .6 * part(t, 28, 29)) }, lift: t > C.go ? .42 * Math.exp(-(t - C.go) * 2.2) * Math.min(1, (t - C.go) * 9) : -.06 * E.soft(part(t, C.brace, C.go)) });

  // the man
  const p = man(t), d = 24 - p[2], pace = t > C.walk && t < 14.5 ? Math.min(1, (14.5 - t) * 1.6, (t - C.walk) * 3) : 0, yaw = 180 - 180 * E.inout(part(t, C.turn, C.turn + .9)), shuffle = E.bump(part(t, C.turn, C.turn + .9));
  const open = E.soft(part(q, .5, 1.2)) * (1 - E.soft(part(q, 3.75, 4.1))), hit = q > 3.43 ? E.pulse(q, 3.43, .11) : 0, br = E.soft(part(q, 3.3, 3.45)) * (1 - E.soft(part(q, 4.0, 4.5))), proud = E.bump(part(q, 4.0, 5.1)), air = .10 * E.soft(part(q, 2.3, 2.9)) * (1 - E.slam(part(q, 3.95, 4.1)));
  const grab = E.soft(part(t, C.take - .75, C.take - .1)), down = E.soft(part(t, C.take + .55, C.take + 1.2)), up = E.soft(part(t, C.sky - .2, C.sky + .6)) * (1 - E.soft(part(t, C.brace, C.brace + .4))), crouch = E.soft(part(t, C.brace + .05, C.go - .1)) * (1 - E.slam(part(t, C.go, C.go + .12))), fly = E.soft(part(t, C.go + .05, C.go + .4));
  const P = pose([walk(d, pace + .25 * shuffle), 1], ['open', open], ['brace', Math.max(br * .55, crouch)], [{ chest: [-5, 0, 0], head: [-10, 0, 0] }, proud * (1 - br)], [{ chest: [6, 0, 0] }, hit * .5], [{ head: [6, 0, 0] }, E.bump(part(q, 3.82, 4.05))], ['reach', grab], ['ready', down], [{ head: [-34, 0, 0] }, up], [{ ...FLY, upperarm_r: [4, 0, -12], forearm_r: [-30, 0, 0] }, fly]);
  P.root = [0, (P.root?.[1] || 0) + air * 16, 0]; const root = M.all(M.move(p[0], p[1] + (t < C.go ? -.06 * E.soft(part(t, C.brace, C.go)) : 0), p[2]), M.yaw(yaw), M.pitch(fly * mix(0, 16, part(t, C.go + .8, C.go + 2))), M.size(BODY)); let bones = body(P);
  const here = t > C.walk - .2 && t < C.shut;
  if (here) { f.thing(e, 'player', root, { bones }); f.round(V.add(p, [0, 1, 0]), .5); if (suiting) quantum(f, e, M.mul(s.bayAt(4), M.all(M.move(0, .45, 0), M.size(BODY))), root, P, q); }
  if (suiting && q > 4.05 && here) f.lamp(V.add(p, [0, 1.4, .5]), 3.2, V.mul([.5, .85, 1], .5 * (1 - .6 * part(q, 4.5, 5.5))));
  const g1 = part(q, 4.05, 4.75); if (g1 > 0 && g1 < 1) f.scans.push({ at: [0, .1, .2], kind: 1, front: .5 + 4.2 * E.out(g1), tail: .5, power: .8 * (1 - g1) });
  if (q > 0 && q < 4.3) corners(f, M.move(0, .12, .2), [-1.05, 0, -1.05], [1.05, 2.9, 1.15], { a: .8 * part(q, .2, .5) * (1 - part(q, 3.9, 4.15)), k: part(q, .2, .7), len: .22, w: 1.5 });
  if (q > .4 && q < 4.7) ink.push((x, w, h, spot) => { const c = DRAWING.filter(z => q > 2.95 + z[3] + .12).length; tag(x, w, h, spot([.95, 2.45, .2]), { title: SUIT.suit_quantum, sub: 'MB-04', rows: [['部件', `${c}/${DRAWING.length}`]], bar: c / DRAWING.length, a: Math.min(part(q, .5, 1.2), 1 - part(q, 4.3, 4.6)), side: 1, up: 20 }); });

  // the rifle and the units that carry it
  const B = bound(e, name), R = s.rackAt(270, 0), G = M.mul(M.move(0, .36, 0), M.mul(R, gun(name, 0, 1))), H = held(e, stand([0, .12, .2], 0), body(pose(['rest', 1], ['reach', 1])), name), hand = held(e, root, bones, name), g0 = M.at(G, [0, 0, 0]), h0 = M.at(H, [0, 0, 0]);
  const r = route([g0, [g0[0], 1.8, g0[2]], [-10.6, 1.8, g0[2]], [-10.6, 1.8, -2.8], [-2.1, 1.8, -2.8], [-2.1, 1.62, h0[2] + .1], h0], .6), T0 = C.gun - .5, T1 = T0 + .62 * (C.take - .05 - T0); const gunAt = t => { const go = E.heavy(part(t, T0, C.take - .05)), sp = (E.heavy(part(t + .03, T0, C.take - .05)) - E.heavy(part(t - .03, T0, C.take - .05))) / .06 * r.len; let m; if (t < T0) m = M.mul(M.move(0, .36 * E.soft(part(t, C.units + .1, C.units + .7)) - .035 * E.bump(part(t, T0 - .3, T0)), 0), M.mul(R, gun(name, 0, out))); else if (t < C.take) { const z = E.soft(part(go, .35, .97)); m = M.blend(G, H, z); const c = r.on(go); m[12] = c[0]; m[13] = c[1]; m[14] = c[2]; m = M.mul(M.about(c, M.roll(-sp * .6)), m); } else m = hand; return m; }, m = gunAt(t), go = E.heavy(part(t, T0, C.take - .05));
  if (free && here) f.thing(e, name, m, {});
  const pre = part(t, T0 - .5, T0) * (1 - part(t, C.take - .4, C.take)); way(f, r, go, E.out(part(t, T0 - .4, T0 + .3)), .75 * pre, 1.4); f.ghost(e, name, H, { line: .5 * pre }); corners(f, m, ...B, { a: part(t, C.wall + .8, C.wall + 1.1) * (1 - part(t, C.units + 1.1, C.units + 1.5)), k: part(t, C.wall + .8, C.wall + 1.3), len: .24, w: 2 });
  const wall = at(ring(270, 13.1, -2.03, 4), 90), home = c => nest(wall, -1.3 + (c % 4) * .8, .8 + (c >> 2) * .9, 7), L = lockAt(m, ...B), q1 = M.toQuat(m);
  // the four groups on his side let go first, the four in front when the hand has it
  const back = (cs, t0, n0) => { const g = gunAt(t0), all = lockAt(g, ...B), c0 = M.at(g, V.mix(...B, .5)), from = cs.flatMap(c => all[c]).map(z => V.add(z, V.unit(V.sub(z, c0)), .14 * E.out(part(t, t0, t0 + .14)))), to = cs.flatMap(home), a = mid(from), h = mid(to); troop(f, from, to, route([a, [-2.2, a[1], a[2]], [-2.2, 2.5, a[2]], [-2.2, 2.5, -2.8], [-10.4, 2.5, -2.8], [-10.4, h[1], h[2]], h], .45), part(t, t0 + .14, t0 + n0), { lag: .3, peel: .2, white: .55 }); };
  for (let c = 0; c < 8; c++) { if (t >= (c & 4 ? C.take + .25 : T1)) continue; const A = home(c), a = mid(A), b = mid(L[c]), X = -10.6 + (c >> 2) * .35, y = b[1] + (c & 2 ? .5 : -.25), w = route([a, [X, a[1], a[2]], [X, y, a[2]], [X, y, b[2]], b], .35); troop(f, A, L[c], w, part(t, C.units + c * .08, C.units + 1.35 + c * .05), { q1, white: .9 - .5 * part(t, C.units + 1.3, C.units + 1.7) - .4 * part(t, C.take - .3, C.take) }); }
  if (t >= T1 && t < C.shut + 2) back([0, 1, 2, 3], T1, 3); if (t >= C.take + .25 && t < C.shut + 2) back([4, 5, 6, 7], C.take + .25, 3);
  if (t > C.shut || t < 5.2) { // what goes on all the time: a case on its way along the gallery, held by its corners
    const k0 = t < 5.2 ? .12 * E.inout(part(t, -.2, 1.3)) + .88 * E.inout(part(t, 2.95, 5.15)) /* it waits for the magazine to pass */ : E.inout(part(t, C.shut + .5, C.shut + 3.95)), rr = route(t < 5.2 ? [[-3.4, .62, -1.1], [-3.4, .62, -2.8], [-10.3, .62, -2.8]] : [[-10.3, .62, -2.8], [-3.8, .62, -2.8]], .5), c = rr.on(k0), K = bound(e, 'case'), mm = M.move(c[0], c[1], c[2]); f.thing(e, 'case', mm); for (const l of lockAt(mm, ...K)) for (const u of l) f.unit(u, [0, 0, 0, 1], .088, .55, 1); way(f, rr, k0, Math.min(1, k0 + .2), .35, 1.2); }

  // who he is, and what this is going to need
  const id = Math.min(part(t, C.known, C.known + .5), 1 - part(t, 13.0, 13.4)); if (id > 0) { corners(f, M.move(p[0], p[1], p[2]), [-.5, 0, -.4], [.5, 1.95, .4], { a: id, k: part(t, C.known, C.known + .5), len: .2, w: 2 }); const b = part(t, C.known + .1, C.known + 1); if (b < 1) f.scans.push({ at: [p[0], .1, p[2]], kind: 1, front: 4 * b, tail: 1.2, power: 1 - b }); ink.push((x, w, h, spot) => tag(x, w, h, spot([p[0] - .5, 1.9, p[2] - .4]), { title: '驾驶员', sub: 'OWNER', rows: [['身份', '已确认'], ['方案', '日常巡逻']], a: Math.min(part(t, C.known + .2, C.known + 1), id), side: 1, up: 44 })); }
  const net = part(t, C.net + .1, C.net + .5) * (1 - part(t, C.wake - .6, C.wake - .05)), x0 = C.net + .15; if (net > 0) {
    const sw = 17 * part(t, x0, x0 + 1.6); if (t < x0 + 1.9) f.scans.push({ at: [0, .9, .2], kind: 1, front: sw, tail: 4, power: 1 - part(t, x0 + 1.3, x0 + 1.9) }); const grow = (a, z) => E.out(part(t, x0 + a, x0 + z));
    way(f, route([[0, .17, -1], [0, .17, -6]], .2), 0, grow(.1, .6), net, 2); way(f, route([[-1, .17, 0], [-2.1, .17, 0], [-2.1, .17, -2.8], [-10.7, .17, -2.8], [-10.7, .17, 0], [-11.9, .17, 0], [-11.9, 1, 0]], .4), 0, grow(.2, 1.3), net * .8, 1.6);
    for (const [i, a] of WING.entries()) way(f, route([ring(a, 1.4, 0, .17), ring(a, 12.2, 0, .17), ring(a, 12.2, 0, 12.2)], .4), 0, grow(.3 + i * .05, 2), net * .6, 1.4); way(f, route([ring(180, 9.3, 2.2, .05), ring(180, 12.3, 2.2, .05), ring(180, 12.3, 2.2, 23)], .3), 0, grow(.6, 2.4), net * .5, 1.3);
    corners(f, s.bayAt(4), ...BAY, { a: net, k: grow(.5, .9), len: .35, w: 2.2 }); corners(f, R, [-1.5, 0, -.3], [1.5, 4, .35], { a: net * .9, k: grow(1, 1.5), len: .35, w: 1.8 }); for (const a of WING) corners(f, s.dockAt(a), ...DOCK, { a: net * .8, k: grow(1.4, 2), len: .35, w: 1.6 });
    const say = (m, c, o, t0) => ink.push((x, w, h, spot) => tag(x, w, h, spot(M.at(m, c)), { ...o, a: Math.min(part(t, x0 + t0, x0 + t0 + .8), net) })); say(s.bayAt(4), [1.4, 3.45, 1.4], { title: SUIT.suit_quantum, sub: 'MB-04', rows: [['状态', '可用']], side: -1, up: 24 }, .7); say(R, [-1.5, 4, .3], { title: '电磁步枪', sub: 'WR-01', rows: [['状态', '原位']], side: 1, up: 20 }, 1.2); say(s.dockAt(225), [1.1, .4, 1], { title: '僚机 × 4', sub: 'WG-01…04', rows: [['状态', '可出击']], side: 1, up: 12 }, 1.6); say(M.id(), ring(180, 12.3, 2.2, 11), { title: '天门', sub: 'SKY', rows: [['状态', '待命']], side: -1, up: 10 }, 1.9); }

  // the rifling: lit from below as the door opens, then one fast turn of light in front of him
  const pw = part(t, C.sky + .3, C.sky + 3.2), shot = (t - C.go) / .62; if (pw > 0 && t < C.shut + 2) for (const g of s.grooves) { const h = (g[1] - 9) / 12.4, on = E.soft(part(pw * 1.12 - h, 0, .1)) * .5 * (1 - part(t, C.out, C.out + .8)), z = shot * 1.35 - h, a = on + (shot > 0 && z > 0 ? 2.6 * Math.exp(-z * 5) : 0) + on * .7 * Math.max(0, Math.sin((h * 3.2 - (t - C.sky) * 1.1) * 6.283)) ** 8; if (a < .02) continue; const S0 = ring(g[3], 0, .47), c = [g[0], g[1], g[2]], col = V.mul([.85, .95, 1], a), v = [0, .15, 0]; f.quad(V.sub(V.sub(c, S0), v), V.sub(V.add(c, S0), v), V.add(V.add(c, S0), v), V.add(V.sub(c, S0), v), col); }
  const blast = part(t, C.go, C.go + .8); if (blast > 0 && blast < 1) { f.scans.push({ at: [0, .1, .2], kind: 1, front: 1 + 9 * E.out(blast), tail: 1, power: 1 - blast }); f.lamp([0, 1 + 6 * blast, .2], 9, V.mul([.8, .92, 1], 3 * (1 - blast))); }
  if (t > C.go && t < C.shut) for (let j = 0; j < 12; j++) f.seg(V.add(man(t - j * .03), [0, .3, 0]), V.add(man(t - (j + 1) * .03), [0, .3, 0]), 1 - j / 12, 4, 1);
  f.exp = n == 12 ? .26 : mix(1, .74, E.soft(sky));
  const fade = 1 - part(t, 0, .6) * (1 - part(t, C.end - 1.2, C.end - .2)); if (fade > 0) ink.push((x, w, h) => { x.fillStyle = `rgba(0,0,0,${fade})`; x.fillRect(0, 0, w, h); });
  if (t > C.shut + 6.2) ink.push((x, w, h, spot) => tag(x, w, h, spot(M.at(s.bayAt(4, 45), [-1.4, 3.45, 1.4])), { title: '空位', sub: 'MB-04', rows: [['等待', '归还']], a: Math.min(part(t, C.shut + 6.2, C.shut + 7), 1 - part(t, C.end - 1.6, C.end - 1.2)), side: 1, up: 24 }));
  return { frame: f, ink, title: [S[1], S[2]], cam: S[3](k, t) };
} };
export const FLAG = { flag };
