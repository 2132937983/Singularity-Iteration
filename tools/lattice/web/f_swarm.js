// PROJECT BASTION II, prototype three: three ways for the units to work. Each group has a task, a place it came from and a place it goes back to.
import { Frame } from './gl.js';
import { V, M, E, part, mix, clamp, hash } from './math.js';
import { chamber, deep, wafer, ring, at, BODY, gun, bay } from './bases.js';
import { route, steps, way, corners, box, cross, LOCK, CELL, UNIT, cornerOf, troop, mid } from './lattice.js';
import { tag } from './ink.js';
import { person, pose, POSE, stand, held, bound, GUN, walk } from './actor.js';
import { SUIT } from './f_digital.js';
import { body } from './model.js';

/** The seven places at each corner of a box that stands at m. */
export const lockAt = (m, lo, hi) => Array.from({ length: 8 }, (_, c) => { const o = cornerOf(c, lo, hi), d = [0, 1, 2].map(i => c >> i & 1 ? -1 : 1); return LOCK.map(l => M.at(m, [0, 1, 2].map(i => o[i] + d[i] * l[i] * CELL))); });
/** Places in a wall of units: rows of four. m: the wall, its front +z. */
export const nest = (m, x, y, n, w = 4) => Array.from({ length: n }, (_, i) => M.at(m, [x + (i % w - (w - 1) / 2) * .125, y + (i / w | 0) * .125, .05]));

/** 甲 角锁: eight groups take a thing by its eight corners. What they hold stays in sight. */
const lock = { base: deep, long: 9.5, at(e, s, t, o) {
  const f = new Frame(), ink = [], R = at([14.2, .02, 4.3], -90), name = 'electric_rifle', B = bound(e, name), root = stand([7.2, .02, 5.0], 97);
  const grab = E.soft(part(t, 4.1, 4.8)), down = E.soft(part(t, 5.5, 6.2)), b = person(f, e, root, pose(['rest', 1], ['reach', grab], ['ready', down])), br = body(pose(['rest', 1], ['reach', 1]));
  const H = held(e, root, br, name), hand = held(e, root, b, name), out = E.heavy(part(t, 1.0, 1.6)), G = M.mul(M.move(0, .36, 0), M.mul(R, gun(name, 0, 1)));
  s.live(f, { crane: -14, lift: 0, racks: { 7: { open: E.soft(part(t, .6, 1.2)) * (1 - E.soft(part(t, 7.6, 8.4))), out: [out * (1 - part(t, 6, 6.6)), 0, 0], guns: [t < 1.0 ? name : null, 'quantum_saber', 'plasma_gun'] } } });
  const g0 = M.at(G, [0, 0, 0]), g1 = M.at(H, [0, 0, 0]), r = route(steps(g0, g1, 'yxz', 1.9), .6), ease = t => E.heavy(part(t, 3.15, 4.75)), go = ease(t);
  const gunAt = t => { const o = E.heavy(part(t, 1.0, 1.6)); if (t < 3.15) return M.mul(M.move(0, .36 * E.soft(part(t, 1.6, 2.15)) - .035 * E.bump(part(t, 2.85, 3.15)), 0), M.mul(R, gun(name, 0, o))); if (t >= 4.95) return hand; const go = ease(t), sp = (ease(t + .03) - ease(t - .03)) / .06 * r.len, m = M.blend(G, H, E.soft(part(go, .25, .95))), p = r.on(go); m[12] = p[0]; m[13] = p[1]; m[14] = p[2]; return M.mul(M.about(p, M.roll(sp * .9)), m); }, m = gunAt(t);
  if (t >= 1.0) f.thing(e, name, m);
  const dig = part(t, .3, .5) * (1 - part(t, 2.6, 3)), pre = part(t, 1.0, 1.4) * (1 - part(t, 4.4, 4.8)); corners(f, m, ...B, { a: dig, k: part(t, .3, .8), len: .24, w: 2 });
  way(f, r, go, E.out(part(t, .8, 1.5)), .75 * (1 - part(t, 4.6, 4.9)), 1.4); f.ghost(e, name, H, { line: .55 * pre }); corners(f, H, ...B, { a: pre * .9, k: part(t, 1.0, 1.5), len: .24, w: 1.6 });
  const wall = at([14.6, 7, 4], -90), home = c => nest(wall, -.35 + (c % 4) * .55, 1.25 + (c >> 2) * .9, 7), L = lockAt(m, ...B), q1 = M.toQuat(m), T1 = 4.03, T2 = 5.05;
  // the four groups on his side let go first, the four in front when the hand has it; each four closes up into one block and goes home the way it came
  const back = (cs, t0, n) => { const g = gunAt(t0), all = lockAt(g, ...B), c0 = M.at(g, V.mix(...B, .5)), from = cs.flatMap(c => all[c]).map(z => V.add(z, V.unit(V.sub(z, c0)), .14 * E.out(part(t, t0, t0 + .14)))), to = cs.flatMap(home), a = mid(from), h = mid(to); troop(f, from, to, route([a, [a[0], 2.4, a[2]], [10.2, 2.4, a[2]], [10.2, 2.4, h[2]], [10.2, h[1], h[2]], h], .45), part(t, t0 + .14, t0 + n), { lag: .3, peel: .2, white: .55 }); };
  for (let c = 0; c < 8; c++) { if (t >= (c & 4 ? T2 : T1)) continue; const A = home(c), a = mid(A), q = mid(L[c]), X = 10.3 - (c >> 2) * .3, y = q[1] + (c & 2 ? .5 : -.25), w = route([a, [X, a[1], a[2]], [X, y, a[2]], [X, y, q[2]], q], .35); troop(f, A, L[c], w, part(t, 1.3 + c * .08, 2.5 + c * .05), { q1, white: .9 - .5 * part(t, 2.5, 2.8) - .4 * part(t, 4.6, 5) + E.bump(part(t, 2.85, 3.1)) * .8 }); }
  if (t >= T1) back([0, 1, 2, 3], T1, 2.4); if (t >= T2) back([4, 5, 6, 7], T2, 2.4);
  ink.push((x, w, h, spot) => tag(x, w, h, spot(M.at(G, [0, B[1][1], 0])), { title: '电磁步枪', sub: 'WR-01 · 1/3', rows: [['耐久', '100%']], a: Math.min(part(t, .4, 1.1), 1 - part(t, 2.6, 2.9)), side: 1, up: 46 }));
  const title = t < 1.45 ? ['甲 · 角锁', '先由数字层定出八个角'] : t < 3.1 ? ['甲 · 角锁', '八组单元从墙里出来，各占一个角'] : t < 5 ? ['角在哪，力就在哪', '枪一直看得见，没有东西缠着它'] : t < 7.6 ? ['松手、并成一块、回家', ''] : ['归位', ''];
  return { frame: f, ink, title, cam: o.view == 'near' || !o.view && t > 1.35 && t < 3.35 ? { eye: [9.6, 2.1, 6.6], at: [13.2, 1.7, 4.1], fov: 52 } : { eye: [4.0, 2.35, 9.0], at: [10.4, 2.0, 3.9], fov: 60 } };
} };

/** 乙 滚木: how one moved stones four thousand years ago: what the load has left behind is carried to its front. */
const roll = { base: wafer, long: 11, at(e, s, t, o) {
  const f = new Frame(), ink = [], g = .125, N = 24, half = N * g / 2, X0 = 7.5, Z0 = 18.2, leg1 = 7.5, leg2 = 6.5, ahead = 10;
  const T0 = 2.1, v = 2.15, turn = .35, t1 = leg1 / v + .35, t2 = leg2 / v + .35; const run = (x, l, T) => l * (x <= 0 ? 0 : x >= 1 ? 1 : (() => { const r = .16; const a = 1 / (1 - r); return x < r ? a * x * x / 2 / r : x > 1 - r ? 1 - a * (1 - x) ** 2 / 2 / r : a * (x - r / 2); })());
  const s1 = run((t - T0) / t1, leg1), s2 = run((t - T0 - t1 - turn) / t2, leg2), pos = [X0 - s1, 0, Z0 - s2];
  // when the load is at a distance: the other way round
  const whenOf = (d, l, T, at0) => { let a = 0, b = 1; for (let i = 0; i < 16; i++) { const q = (a + b) / 2; if (run(q, l) < d) a = q; else b = q; } return at0 + a * T; };
  const P = s.rows ??= (() => { const row1 = j => ({ c: Array.from({ length: N }, (_, i) => [X0 + half - (j + .5) * g, .1, Z0 - half + (i + .5) * g]), leg: 1, d: j * g }), row2 = j => ({ c: Array.from({ length: N }, (_, i) => [X0 - leg1 - half + (i + .5) * g, .1, Z0 + half - (j + .5) * g]), leg: 2, d: j * g });
    const J = Math.round(leg1 / g), K = Math.round(leg2 / g), D = [], A = []; for (let j = 0; j < J; j++) { D.push(row1(j)); A.push(row1(j)); } for (let j = 0; j < N; j++) { D.push(row2(j)); A.push(row1(J + j)); } for (let j = N; j < N + K; j++) { D.push(row2(j)); A.push(row2(j)); }
    for (const r of D) r.out = r.leg == 1 ? whenOf(Math.min(leg1, r.d + g), leg1, t1, T0) : r.d + g > leg2 + .01 ? 1e9 : whenOf(r.d + g, leg2, t2, T0 + t1 + turn); for (const r of A) r.in = r.d - N * g < .01 && r.leg == 1 ? -1 : whenOf(Math.max(0, r.d - N * g), r.leg == 1 ? leg1 : leg2, r.leg == 1 ? t1 : t2, r.leg == 1 ? T0 : T0 + t1 + turn); return { D, A }; })();
  const Rn = N + ahead; s.live(f, { table: false, ride: t * 2.2 });
  // a stand that is to be moved rests on its own bed of units, always
  const first = 1;
  for (let n = 0; n < P.A.length; n++) { const to = P.A[n], src = n < Rn ? null : P.D[n - Rn], off = P.D[n].out, leave = P.D[n];
    if (!src) { if (P.D[n].leg == 1 ? t < off : true) for (let i = 0; i < N; i++) { const k = clamp(first * 1.9 - n / Rn * .9), c = P.A[n].c[i]; if (k > 0) f.unit([c[0], mix(-.1, c[1], k), c[2]], [0, 0, 0, 1], .117, .3, .5); } continue; }
    const t0 = src.out, t3 = Math.max(t0 + .25, Math.min(t0 + .95, to.in - .04)); if (t < t0) continue; if (t >= t3) { const row = P.D[n]; const gone = row.leg == to.leg ? t >= row.out : false; if (!gone) for (let i = 0; i < N; i++) { const c = to.c[i]; if (to.leg == 1 && P.D[n].leg == 2 && t > T0 + t1 + turn) { const k = Math.floor((Z0 + half - c[2]) / g), q = P.D[P.D.length - Math.round(leg2 / g) - N + k]; if (q && t >= q.out) continue; } f.unit(c, [0, 0, 0, 1], .117, .3, .5); } continue; }
    const k = (t - t0) / (t3 - t0); for (const h of [0, 1]) { const A = src.c.slice(h * N / 2, (h + 1) * N / 2), B = to.c.slice(h * N / 2, (h + 1) * N / 2), a = mid(A), b = mid(B), w = h ? 1 : -1, pa = src.leg == 1 ? [0, 0, w] : [w, 0, 0], pb = to.leg == 1 ? [0, 0, w] : [w, 0, 0], qa = V.add(a, pa, half * .5 + .34), qb = V.add(b, pb, half * .5 + .34); qa[1] = qb[1] = .17; const pts = src.leg == to.leg ? [a, qa, qb, b] : [a, qa, [qb[0], .17, qa[2]], qb, b]; troop(f, A, B, route(pts, .12), k, { lag: .12, peel: .3, s: .117, core: 1, white: .95, ease: E.soft }); } }
  const sway = (s1 > 0 && s1 < leg1 ? 1 : 0), m = at([pos[0], .17 + .0 * sway, pos[2]], -35); bay(f, e, m, { suit: 'suit_nano', glow: .9 }); f.round([pos[0], .3, pos[2]], 1.3);
  // the way, and where it will stand
  const r = route([[X0, .05, Z0], [0, .05, Z0], [0, .05, Z0 - leg2]], .01), u = (s1 + s2) / (leg1 + leg2), a = part(t, .4, .8) * (1 - part(t, T0 + t1 + t2 + .4, T0 + t1 + t2 + .9)); for (const w of [-half, half]) { const z1 = Z0 + w, x1 = w; way(f, route([[X0, .05, z1], [x1, .05, z1], [x1, .05, Z0 - leg2 - half]], .01), u, E.out(part(t, .4, 1.6)), .5 * a, 1.3); } corners(f, at([0, .05, Z0 - leg2]), [-half, 0, -half], [half, 3.3, half], { a, k: part(t, 1.2, 1.8), len: .35, w: 2 });
  ink.push((x, w, h, spot) => tag(x, w, h, spot(V.add(pos, [.7, 3.2, .3])), { title: '甲座 · 墨脉', sub: 'MB-09', rows: [['任务', '移往整备台'], ['承重单元', '816']], a: Math.min(part(t, .5, 1.3), a), side: 1, up: 24 }));
  const title = t < T0 ? ['乙 · 滚木', '重物不悬空，由一层单元托着'] : t < T0 + t1 ? ['后排补到前排', '和四千年前运石头是同一个道理'] : t < T0 + t1 + turn + t2 ? ['转弯不用转身', '只是换一边接着铺'] : ['到位', ''];
  return { frame: f, ink, title, cam: o.view == 'low' ? { eye: [-3, 1.1, 12], at: [2, .9, 17], fov: 60 } : { eye: [-3.9, 3.5, 9.4], at: [1.7, .9, 15.6], fov: 58 } };
} };

/** 丙 拼装: the wall lends its units: they become a stand with two arms, do one job and go back into the wall. */
const build = { base: wafer, long: 12.5, at(e, s, t, o) {
  const f = new Frame(), ink = [], O = [0, .03, -5.9], g = .25, wall = at([0, 0, -10.27], 0), root = stand([O[0], .03, O[2]], 0); s.live(f, { table: false, ride: t * 2.2 });
  const V3 = s.plan ??= (() => { const l = []; for (const z of [-3, -2, -1, 0, 1, 2, 3]) for (const x of [-5, 5]) l.push([x, 0, z]); for (let y = 1; y < 11; y++) for (const z of [-2, 2]) for (const x of [-5, 5]) l.push([x, y, z]); for (const z of [-1, 0, 1]) for (const x of [-5, 5]) l.push([x, 6, z]); for (const z of [-1, 0, 1]) for (const x of [-5, 5]) l.push([x, 11, z]); for (let i = 5; i >= 0; i--) for (const z of [-2, 2]) for (const x of i ? [-i, i] : [0]) l.push([x, 11, z]); return l; })();
  const T = 1.5, E0 = 8.6, each = 1.15, gap = 2.0 / V3.length, arm = E.heavy(part(t, 4.55, 5.0)) * (1 - E.soft(part(t, 8.2, 8.5))), pull = E.heavy(part(t, 5.1, 5.6)) - E.heavy(part(t, 7.5, 7.9));
  const cellsAt = p => Array.from({ length: 8 }, (_, i) => [p[0] + ((i & 1) - .5) * .125, p[1] + ((i >> 1 & 1) - .5) * .125, p[2] + ((i >> 2) - .5) * .125]), place = (v, dx = 0) => [O[0] + v[0] * g + dx, O[1] + .125 + v[1] * g, O[2] + v[2] * g];
  const put = (n, B, home, k0, k1, dx = 0) => { const A = nest(wall, ((home % 14) - 6.5) * .5, .55 + (home / 14 | 0) * .375, 8), q = mid(B), a = mid(A), sx = Math.sign(q[0] - O[0]) || (home % 2 ? 1 : -1), lane = sx * (1.62 + (home % 3) * .0), zp = O[2] + (q[2] > O[2] ? .5 : -.5); const pts = [a, [a[0], a[1], a[2] + .35], [a[0], .16, a[2] + .35 + (home % 2) * .3], [lane, .16, a[2] + .35 + (home % 2) * .3], [lane, .16, zp], [lane, q[1], zp], [q[0], q[1], zp], q].filter((p, i, l) => !i || V.len(V.sub(p, l[i - 1])) > .03), r = route(pts, .14); const k = k1 > 0 ? 1 - k1 : k0; troop(f, A, B, r, k, { lag: .1, peel: .16, s: .115, core: t > T && t < E0 + 3 ? .8 : .2, ease: E.soft }); };
  V3.forEach((v, i) => put(i, cellsAt(place(v)), i, part(t, T + i * gap, T + i * gap + each), part(t, E0 + (V3.length - i) * gap * .8, E0 + (V3.length - i) * gap * .8 + each)));
  // the arms: three cells each on both sides; they come out of the posts, take the plate, draw it off
  let n = V3.length; for (const u of [-1, 1]) for (let i = 0; i < 2; i++) put(n, cellsAt(place([u * 5, 6, 0], -u * [.2, .36][i] * arm + u * pull * .36)), n++, part(t, T + 1.9 + i * .05, T + 2.95 + i * .05), part(t, E0 + i * .05, E0 + 1.0));
  const own = {}, hurt = .42 * (1 - E.soft(part(t, 5.9, 7.2))), fx = {}; for (const u of ['l', 'r']) { own['pauldron_' + u] = M.move((u == 'l' ? 1 : -1) * .36 * pull / BODY, .03 * pull, 0); fx['pauldron_' + u] = [1, hurt, 0, .22 * E.bump(part(t, 7.85, 8.2))]; }
  person(f, e, root, pose(['rest', 1], [{ upperarm_l: [0, 0, 8], upperarm_r: [0, 0, -8] }, 1]), { bare: false, wear: 'suit_nano', suitO: { pose: own, fx } }); f.round([O[0], 1, O[2]], .55);
  // what fills the holes: single units, each to its place
  if (t > 5.8 && t < 7.4) for (const u of [-1, 1]) for (let i = 0; i < 26; i++) { const k = part(t, 5.8 + i * .05, 6.15 + i * .05); if (k <= 0 || k >= 1) continue; const a = place([u * 5, 7 + (i % 3), 0]), b = V.add(O, [u * (.62 + .36 + hash(i, 1) * .28), 1.25 + hash(i, 2) * .3, (hash(i, 3) - .5) * .5]); f.unit(route([a, [b[0], a[1], b[2]], b], .1).on(E.slam(k)), [0, 0, 0, 1], .075, .8, 1); }
  const pre = part(t, .9, 1.3) * (1 - part(t, 3.2, 4.2)), M0 = M.move(...O), line = (lo, hi) => box(f, M0, V.mul(lo, g), V.mul(hi, g), pre * .55, 1.1); for (const x of [-5, 5]) { line([x - .5, 0, -3.5], [x + .5, 1, 3.5]); for (const z of [-2, 2]) line([x - .5, 1, z - .5], [x + .5, 11, z + .5]); line([x - .5, 11, -2.5], [x + .5, 12, 2.5]); } for (const z of [-2, 2]) line([-4.5, 11, z - .5], [4.5, 12, z + .5]);
  for (const u of ['l', 'r']) { const b = bound(e, 'suit_nano', {}, ['pauldron_' + u]), q = M.mul(root, own['pauldron_' + u]); corners(f, q, ...b, { a: part(t, .3, .6) * (1 - part(t, 8.0, 8.4)), k: part(t, .3, .9), len: .16, w: 1.8 }); }
  ink.push((x, w, h, spot) => tag(x, w, h, spot(M.at(root, [.95, 1.5, .2])), { title: '肩甲', sub: 'MK-05 · 左右', rows: [['完整', `${Math.round(100 - hurt * 90)}%`], ['处理', hurt > .01 ? '取下补料' : '已修复']], bar: 1 - hurt * .9, a: Math.min(part(t, .5, 1.3), 1 - part(t, 8.5, 8.9)), side: 1, up: 34 }));
  const title = t < T ? ['丙 · 拼装', '先定出要拼成什么'] : t < 4.5 ? ['墙把自己借出来', '每块走直线，从下往上拼'] : t < 8.5 ? ['拼好就是一台真机器', '取下肩甲、补料、装回、锁紧'] : t < 11.8 ? ['干完拆回墙里', '倒着来一遍'] : ['归位', ''];
  return { frame: f, ink, title, cam: { eye: [2.5, 2.5, .2], at: [-.15, 1.55, -6.6], fov: 58 } };
} };
export const SWARM = { lock, roll, build };
