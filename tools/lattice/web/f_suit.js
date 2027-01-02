// PROJECT BASTION II, prototype four: three suits, three ways to get into them.
//  quantum: an exploded drawing that closes.  nano: one walks in, and a machine shuts.  eclipse: its own ring goes over the body.
import { Frame } from './gl.js';
import { V, M, E, part, mix, clamp, hash } from './math.js';
import { chamber, deep, ring, at, BODY, bay } from './bases.js';
import { route, way, corners, box, cross, packet, troop, CELL } from './lattice.js';
import { tag } from './ink.js';
import { person, pose, POSE, stand, walk, held, bound } from './actor.js';
import { body } from './model.js';
import { SUIT } from './f_digital.js';

const both = l => l.flatMap(([n, o, ...r]) => n.endsWith('_') ? [[n + 'l', o, ...r], [n + 'r', [-o[0], o[1], o[2]], ...r]] : [[n, o, ...r]]);
/** The drawing: each piece, how far out it stands, when it leaves, when it closes (both in parts of their own time). */
export const DRAWING = both([
  ['boot_', [.30, .02, .22], 0, 0], ['greave_', [.46, .05, -.06], .06, .08], ['knee_', [.10, .05, .62], .12, .14], ['cuisse_', [.50, .02, .02], .16, .19], ['belt', [0, -.02, -.52], .24, .27], ['tasset_', [.34, -.05, .42], .28, .32], ['belly', [0, -.06, .66], .33, .36],
  ['spine', [0, .08, -.78], .38, .44], ['keel', [0, .06, .82], .46, .46], ['guard_', [.52, .06, .04], .54, .56], ['gauntlet_', [.58, -.02, .12], .60, .62], ['shoulder_', [.56, .34, -.02], .68, .70], ['helm', [0, .62, -.10], .80, .88]]);
const Q = { far: .07, go: .62 };

/** One moment of the quantum suit. home: where it rests (matrix of a suit there); root: where the man stands; returns what to draw with. T: times {lift, go, close, on}; speed of the whole is the caller's. */
export function quantum(f, e, home, root, p, t, { name = 'suit_quantum', T = { ghost: .25, lift: .6, go: 1.05, run: 1.25, close: 2.95, shut: 1.0, on: 4.05 }, lines = 1, first = false, drop = [] } = {}) {
  const k = e.model(name), bones = body(p), lift = {}, fx = {}, delta = V.mul(V.sub([home[12], home[13], home[14]], [root[12], root[13], root[14]]), 1 / BODY), yaw = Math.atan2(root[8], root[0]) , inv = q => { const c = root[0] / BODY, s = -root[2] / BODY; return [q[0] * c - q[2] * s, q[1], q[0] * s + q[2] * c]; };
  const H = inv(delta), on = part(t, T.on, T.on + .35), shutAll = T.close + T.shut, ghost = [], marks = [];
  for (const [n, off, a, b] of DRAWING) {
    const q = k.by[n]; if (!q) continue; const c = M.at(k.place({}, {}, bones)[q.index], q.mid), t0 = T.go + a * T.run, u = part(t, t0, t0 + Q.go), loose = .16 * E.out(part(t, T.lift + a * .15, T.lift + .25 + a * .15)), sx = off[0] ? Math.sign(off[0]) : 0;
    const S = V.add(H, [off[0] * loose, off[1] * loose + .22 * E.heavy(part(t, T.lift, T.lift + .45)), off[2] * loose]); let L;
    if (u <= 0) L = S; else if (u < 1) { const over = !sx && off[2] > 0, side = sx || 0, g = E.dart(u), pts = over ? [S, [S[0], 2.75 - c[1] + .0, S[2] + 1], [0, 2.75 - c[1], off[2] + .1], off] : side ? [S, [side * 1.35, off[1], S[2] + 1.2], [side * 1.35, off[1], off[2] - .5], off] : [S, [0, off[1] + .1, off[2] - 1.5], off]; L = route(pts, .5).on(g); }
    else { const s = T.close + b * T.shut, w = part(t, s - .10, s), g = part(t, s, s + .15), back = 1 + .10 * E.soft(w); L = V.mul(off, g >= 1 ? -.02 * E.bump(part(t, s + .15, s + .27)) : back * (1 - E.slam(g))); }
    lift[n] = M.move(...L); const s = T.close + b * T.shut, hit = E.bump(part(t, s + .13, s + .30)), home_ = part(t, s + .1, s + .15), lit = T.on + Math.abs(c[1] - 1.35) * .22;
    const g = Math.max(t < T.go ? .35 : .22, home_ * .35, part(t, lit, lit + .12)); for (const r of k.parts) { let z = r; while (z && z.name != n && z.parent >= 0) z = k.parts[z.parent]; if (z && z.name == n) { fx[r.name] = [g, 0, 0, hit * .16]; if (home_ < 1) ghost.push(r.name); } }
    if (u >= 1 && home_ < 1) marks.push([c, L, part(t, t0 + Q.go, t0 + Q.go + .15)]);
  }
  for (const r of k.parts) if (r.level == 0) { const s = T.close + .25 * T.shut + r.mid[1] * .28; fx[r.name] = [1, t < s ? 1.01 : 0, 0, 0]; }
  const feather = E.out(part(t, T.on + .15, T.on + .5)) * (1 - E.soft(part(t, T.on + .85, T.on + 1.35)));
  f.thing(e, name, root, { bones, lift, fx, gear: { SHUT: feather * .75, POWER: on }, drop: first ? ['helm', 'visor', 'prow', 'fin_l', 'fin_r', 'lining_head', ...drop] : drop.length ? drop : null, keep: 1 });
  if (t > T.ghost && ghost.length && lines) { const y = 2.5 * E.soft(part(t, T.ghost, T.ghost + .55)); f.ghost(e, name, root, { bones, line: .42 * lines, only: ghost.filter(n => M.at(k.place({}, {}, bones)[k.by[n].index], k.by[n].mid)[1] < y && !(first && /helm|visor|prow|fin|head/.test(n))) }); }
  if (lines) for (const [c, L, a] of marks) { const A = M.at(root, c), B = M.at(root, V.add(c, L)); f.seg(A, B, .7 * a * lines, 1.3, 1, 5); cross(f, A, .035, a * lines, 1.4); }
  return { bones, on, lift, feather };
}

/** 量子 */
const q = { base: chamber, long: 7.4, at(e, s, t, o) {
  const f = new Frame(), ink = [], fast = o.fast ? 2.45 : 1, tt = o.fast ? t * fast + .5 : t, root = stand([0, .12, .2], 0), home = M.mul(s.bayAt(4), M.all(M.move(0, .45, 0), M.size(BODY))), on = part(tt, 4.05, 4.4);
  const open = E.soft(part(tt, .5, 1.2)) * (1 - E.soft(part(tt, 3.75, 4.1))), hit = E.pulse(tt, 3.43, .11) * (tt > 3.43 ? 1 : 0), br = E.soft(part(tt, 3.3, 3.45)) * (1 - E.soft(part(tt, 4.0, 4.5))), up = E.bump(part(tt, 4.0, 5.1)), air = .10 * E.soft(part(tt, 2.3, 2.9)) * (1 - E.slam(part(tt, 3.95, 4.1)));
  const p = pose(['rest', 1], ['open', open], ['brace', br * .55], [{ chest: [-5, 0, 0], head: [-10, 0, 0] }, up * (1 - br)], [{ chest: [6, 0, 0] }, hit * .5], [{ head: [6, 0, 0] }, E.bump(part(tt, 3.82, 4.05))]); p.root = [0, (p.root?.[1] || 0) + air * 16, 0];
  s.live(f, { gone: { 4: 1 }, yoke: { 4: .22 * E.heavy(part(tt, .6, 1.05)) * (1 - E.soft(part(tt, 3, 3.8))) }, podglow: { 4: .5 + .5 * part(tt, .4, .7) - .5 * part(tt, 4, 5) } });
  const first = o.view == 'eye'; f.thing(e, 'player', root, { bones: body(p), drop: first ? ['head'] : null }); f.round([0, 1 + air, .2], .5);
  const r = quantum(f, e, home, root, p, tt, { first }); const a = part(tt, .2, .5) * (1 - part(tt, 3.9, 4.15)); corners(f, M.move(0, .12, .2), [-1.05, 0, -1.05], [1.05, 2.9, 1.15], { a: a * .8, k: part(tt, .2, .7), len: .22, w: 1.5 });
  // what it stands on answers once: one square, outwards
  const g = part(tt, 4.05, 4.75); if (g > 0 && g < 1) f.scans.push({ at: [0, .1, .2], kind: 1, front: .5 + 4.2 * E.out(g), tail: .5, power: .8 * (1 - g) });
  if (on) f.lamp([0, 1.5, .6], 3.2, V.mul([.5, .85, 1], .5 * on * (1 - .6 * part(tt, 4.5, 5.5))));
  ink.push((x, w, h, spot) => { if (first) return; const n = DRAWING.filter(d => tt > 2.95 + d[3] + .12).length; tag(x, w, h, spot([.95, 2.45, .2]), { title: SUIT.suit_quantum, sub: 'MB-04', rows: [['部件', `${n}/${DRAWING.length}`]], bar: n / DRAWING.length, a: Math.min(part(tt, .5, 1.2), 1 - part(tt, 4.3, 4.6)), side: 1, up: 20 }); });
  const title = o.fast ? ['紧急着装', '同一套动作，1.6 秒'] : tt < 1.05 ? ['量子 · 白弧', '人先站好，场先画出甲要落在哪'] : tt < 2.95 ? ['一张爆炸图', '每块甲走自己的路，停在自己的位置外面'] : tt < 4.1 ? ['合上', '从脚到头，胸背同时夹紧'] : ['通电', '光从胸口往外走，推进器自检一次'];
  const cams = { '': { eye: [2.1, 1.7, 4.5], at: [-.02, 1.42, 0], fov: 42 }, front: { eye: [0, 1.5, 5.2], at: [0, 1.35, 0], fov: 46 }, side: { eye: [5.0, 1.5, .3], at: [0, 1.3, .1], fov: 48 }, back: { eye: [-2.3, 2.6, -4.2], at: [0, 1.25, .6], fov: 55 }, game: { eye: [.0, 3.05, -4.1], at: [0, 1.55, 2], fov: 70 }, eye: { eye: [0, 1.66 + .12 + air, .32], at: [0, 1.66 + air - .22 * open - .1, 3.2], fov: 78 }, fixed: { eye: [3.6, 3.0, 7.0], at: [0, 1.5, -2], fov: 58 } };
  return { frame: f, ink, title: o.view ? null : title, cam: cams[o.view || ''] };
} };

// ------------------------------------------------------------------------------------------------ 纳米
const px = (x, y, z) => [x / 16, y / 16, z / 16], hinge = (p, r, d = [0, 0, 0], k = 1) => M.all(M.move(...V.mul(d, k)), M.about(px(...p), M.euler(...r.map(v => v * k))));
/** How each piece stands open: about which place it turns (pixels), how far (pitch yaw roll), where it goes, when it shuts, how long that takes, how hard it lands. */
export const HATCH = [
  ['boot_l', [3, 0, 0], [0, 14, 0], [.10, 0, .05], .02, .30, .3], ['boot_r', [-3, 0, 0], [0, -14, 0], [-.10, 0, .05], .05, .30, .3],
  ['greave_l', [4, 3, -3], [0, 62, 0], [.14, 0, -.04], .12, .34, .5], ['greave_r', [-4, 3, -3], [0, -62, 0], [-.14, 0, -.04], .17, .34, .5], ['knee_l', [2, 6, 3], [-58, 0, 0], [0, 0, .12], .34, .26, .3], ['knee_r', [-2, 6, 3], [-58, 0, 0], [0, 0, .12], .39, .26, .3],
  ['cuisse_l', [5, 9, -3], [0, 66, 0], [.16, 0, -.04], .28, .36, .5], ['cuisse_r', [-5, 9, -3], [0, -66, 0], [-.16, 0, -.04], .33, .36, .5],
  ['tasset_l', [4, 12, 0], [0, 0, 74], [.10, .04, 0], .78, .30, .4], ['tasset_r', [-4, 12, 0], [0, 0, -74], [-.10, .04, 0], .82, .30, .4], ['belly', [0, 12, 3], [84, 0, 0], [0, -.02, .18], .58, .36, .5],
  ['keel', [0, 25, -1], [-104, 0, 0], [0, .16, .02], .72, .46, 1], ['guard_l', [7, 21, -2], [0, 54, 24], [.24, .02, -.05], .98, .32, .5], ['guard_r', [-7, 21, -2], [0, -54, -24], [-.24, .02, -.05], 1.03, .32, .5],
  ['gauntlet_l', [7, 17, -2], [0, 58, 0], [.30, 0, -.02], 1.10, .34, .6], ['gauntlet_r', [-7, 17, -2], [0, -58, 0], [-.30, 0, -.02], 1.15, .34, .6], ['shoulder_l', [5, 24, 0], [0, 0, 78], [.06, .12, 0], 1.28, .34, .8], ['shoulder_r', [-5, 24, 0], [0, 0, -78], [-.06, .12, 0], 1.34, .34, .8], ['helm', [0, 23, -5], [-112, 0, 0], [0, .05, -.10], 1.56, .44, 1]];
/** A heavy thing on a hinge: it draws back a little, gathers speed, lands, and gives once. */
const drop = x => x <= 0 ? 0 : x < .16 ? -.05 * E.soft(x / .16) : x < .8 ? -.05 + 1.05 * ((x - .16) / .64) ** 2.3 : 1 - .035 * Math.sin(Math.PI * (x - .8) / .2) * (x < 1 ? 1 : 0);
export function nano(f, e, root, p, t, { open = .3, step = 1.15, shut = 2.0, on = 4.15, first = false } = {}) {
  const k = e.model('suit_nano'), lift = {}, fx = {}, wide = E.heavy(part(t, open, open + .8)); let jolt = 0, done = 0; const bones = body(p);
  for (const [n, at_, r, d, a, l, w] of HATCH) { const g = drop((t - shut - a) / l), o = wide * (1 - g); lift[n] = hinge(at_, r, d, o); const th = shut + a + l * .8; if (t > th) { jolt += w * Math.exp(-(t - th) * 16) * Math.cos((t - th) * 60); done++; } const lit = .18 + .82 * part(t, on + Math.abs(k.by[n].mid[1] - 1.3) * .35, on + .14 + Math.abs(k.by[n].mid[1] - 1.3) * .35); for (const q of k.parts) { let z = q; while (z.parent >= 0 && z.name != n) z = k.parts[z.parent]; if (z.name == n) fx[q.name] = [lit, 0, 0, .10 * Math.exp(-Math.max(0, t - th) * 14) * (t > th ? 1 : 0)]; } }
  for (const n of ['spine', 'cell_l', 'cell_r', 'belt']) fx[n] = [.18 + .82 * part(t, on, on + .14), 0, 0, 0]; lift.belt = M.move(0, -.66 * wide * (1 - E.heavy((t - shut - .50) / .42)), 0);
  for (const r of k.parts) if (r.level == 0) fx[r.name] = [1, t < shut + .9 ? 1.01 : 0, 0, 0];
  f.thing(e, 'suit_nano', root, { bones, lift, fx, keep: 1, drop: first ? ['helm', 'brow', 'mask', 'fin_l', 'fin_r', 'lining_head'] : null }); return { jolt, done };
}
const n = { base: deep, long: 6.6, at(e, s, t, o) {
  const f = new Frame(), ink = [], P = [7.9, .02, 5.9], base = at([P[0], .02, P[2]], -28), root = M.mul(base, M.all(M.move(0, .45, 0), M.size(BODY)));
  s.live(f, { crane: -14, lift: 0 }); const walkIn = part(t, 1.15, 2.05), inn = E.soft(part(t, 2.0, 2.3)), slot = mix(1.55, 0, E.inout(walkIn)), up = slot < .95 ? .45 * E.soft(part(slot, .95, .55)) : 0;
  const hitK = Math.exp(-Math.max(0, t - 3.09) * 9) * (t > 3.09 ? 1 : 0), hitH = Math.exp(-Math.max(0, t - 3.91) * 9) * (t > 3.91 ? 1 : 0), ready = E.soft(part(t, 4.3, 4.9));
  const arms = { upperarm_l: [-4, 0, 20], upperarm_r: [-4, 0, -20], forearm_l: [-42, 0, 0], forearm_r: [-42, 0, 0] }, p = pose([walk(-slot * 1.0, walkIn > 0 && walkIn < 1 ? .8 * E.bump(walkIn) ** .5 : 0), 1], [arms, inn * (1 - E.soft(part(t, 3.9, 4.4)))], [{ chest: [9, 0, 0], head: [5, 0, 0], root: [0, -.5, 0] }, hitK * .7], [{ head: [12, 0, 0] }, hitH], [{ chest: [0, 0, 0], upperarm_l: [0, 0, 9], upperarm_r: [0, 0, -9], forearm_l: [-30, 0, 0], forearm_r: [-30, 0, 0], head: [-3, 0, 0] }, ready]);
  const free = E.heavy(part(t, 4.55, 4.85)), R = M.all(M.move(0, .008 * hitK, 0), root), man = M.mul(base, M.all(M.move(0, up, slot), M.size(BODY)));
  const pod = f.thing(e, 'cradle', base, { glow: .55 + .45 * part(t, .2, .5), pose: { yoke: M.move(0, 0, -.16 * free) } }); f.round(M.at(base, [0, .2, 0]), 1.1);
  for (const u of [-1, 1]) f.lamp(M.at(base, [u * 1.5, 2.5, -.5]), 3.4, V.mul([.86, 1, .92], 1.5)); f.lamp(M.at(base, [-2.2, 2.6, 2.6]), 4, [.55, .6, .62]);
  const first = o.view == 'eye'; f.thing(e, 'player', slot > .001 ? man : root, { bones: body(p), drop: first ? ['head'] : null }); f.round(M.at(man, [0, 1, 0]), .5);
  const r = nano(f, e, R, slot > .001 ? pose(['rest', 1], [arms, 1]) : p, t, { first });
  const a = Math.min(part(t, .3, 1), 1 - part(t, 4.3, 4.6)); ink.push((x, w, h, spot) => first || tag(x, w, h, spot(M.at(base, [.9, 2.9, .2])), { title: SUIT.suit_nano, sub: 'MK-02', rows: [['锁扣', `${r.done}/${HATCH.length}`]], bar: r.done / HATCH.length, a, side: 1, up: 16 }));
  const title = t < 1.15 ? ['纳米 · 墨脉', '这一套不用场，也不用单元，全是机械'] : t < 2.0 ? ['走进去', '甲自己打开，人倒退着站进去'] : t < 4.1 ? ['合上', '每一块先往回收一下，再砸到位'] : ['锁紧', '背后的托架松开，人把重量接过来'];
  const sh = .012 * r.jolt, c = { '': { eye: M.at(base, [mix(-3.7, -2.2, E.inout(part(t, 1.1, 4.6))), mix(2.25, 1.9, E.inout(part(t, 1.1, 4.6))), mix(2.9, 4.2, E.inout(part(t, 1.1, 4.6)))]), at: M.at(base, [.05, 1.62, mix(.5, .1, E.inout(part(t, 1.1, 3)))]), fov: 46 }, front: { eye: M.at(base, [0, 1.9, 5.2]), at: M.at(base, [0, 1.7, 0]), fov: 46 }, side: { eye: M.at(base, [-4.6, 1.9, .6]), at: M.at(base, [0, 1.7, .4]), fov: 50 }, game: { eye: M.at(base, [-1.6, 3.2, 5.4]), at: M.at(base, [0, 1.6, 0]), fov: 60 }, eye: { eye: M.at(base, [0, 1.62 + up, slot + .16]), at: M.at(base, [0, 1.35 - 1.5 * E.soft(part(t, 2.1, 2.6)) * (1 - E.soft(part(t, 3.35, 3.6))), slot + 3]), fov: 78 } }[o.view || ''];
  return { frame: f, ink, title: o.view ? null : title, cam: { ...c, at: V.add(c.at, [0, sh, 0]) } };
} };

// ------------------------------------------------------------------------------------------------ 日蚀
/** The sixteen pieces of its ring leave its back, lie down round the man, and rise. Under the ring he is armed, over it he is not yet. */
export function eclipse(f, e, home, root, p, t, { T = { out: .4, lay: 1.3, rise: 1.9, top: 3.3, back: 3.95 }, first = false } = {}) {
  const k = e.model('suit_eclipse'), bones = body(p), rest = k.place({}, {}, bones), hub = k.by.hub, h = M.at(rest[hub.index], hub.mid), inv = V.mul(V.sub([home[12], home[13], home[14]], [root[12], root[13], root[14]]), 1 / BODY);
  const lay = E.inout(part(t, T.out, T.lay)), up = E.inout(part(t, T.rise, T.top)), back = E.heavy(part(t, T.top + .05, T.back)), y = mix(.06, 2.62, up), R = 1.18 * (1 + .03 * Math.sin(t * 9) * (1 - up)), lift = {}, spin = (t - T.out) * 46 * lay * (1 - back);
  for (let i = 0; i < 16; i++) { const q = k.by['ring' + String(i).padStart(2, '0')], c = M.at(rest[q.index], q.mid), d = V.sub(c, h), rr = Math.hypot(d[0], d[1]), u = [d[0] / rr, d[1] / rr, 0], g = clamp(lay * 1.5 - i / 32) * (1 - clamp(back * 1.4 - (15 - i) / 40)), from = t < T.top ? V.add(h, inv) : h, mid = V.mix(from, [0, t < T.rise ? mix(2.9, .06, E.soft(part(t, T.lay - .1, T.rise))) : y, 0], g);
    lift[q.name] = M.all(M.move(...mid), M.yaw(spin * g), M.pitch(90 * g), M.move(...V.mul(u, (R - rr) * g)), M.move(-h[0], -h[1], -h[2])); }
  const plane = t < T.rise ? -9 : t > T.top ? 99 : y, fx = {}; for (const q of k.parts) fx[q.name] = /^ring/.test(q.name) ? [1, 0, 0, 0] : [plane > 50 ? 1 : .6, plane > 50 ? 0 : plane < 0 ? 1.01 : 12 + root[13] + plane * BODY, 0, 0];
  return { k, bones, lift, fx, plane, y, lay, up, back, R };
}
const ec = { base: chamber, long: 6.2, at(e, s, t, o) {
  const f = new Frame(), ink = [], root = stand([0, .12, .2], 0), home = M.mul(s.bayAt(3), M.all(M.move(0, .45, 0), M.size(BODY))), T = { out: .4, lay: 1.3, rise: 1.9, top: 3.3, back: 3.95 };
  const calm = E.soft(part(t, 1.4, 1.9)) * (1 - E.soft(part(t, 3.6, 4.3))), p = pose(['rest', 1], [{ upperarm_l: [0, 0, 9], upperarm_r: [0, 0, -9], head: [-5, 0, 0] }, calm], [{ head: [8, 0, 0], chest: [3, 0, 0] }, E.bump(part(t, 3.85, 4.6)) * .8], [{ upperarm_l: [4, 0, 14], upperarm_r: [4, 0, -14] }, E.soft(part(t, 4.2, 4.9))]);
  const r = eclipse(f, e, home, root, p, t, { T }), first = o.view == 'eye', hide = first ? ['helm', 'face', 'fin_l', 'fin_r', 'nape', 'lining_head'] : null;
  s.live(f, { gone: { 3: 1 }, podglow: { 3: 1 } }); const man = e.model('player'); f.thing(e, 'player', root, { bones: r.bones, drop: first ? ['head'] : null }); f.round([0, 1, .2], .5);
  f.thing(e, 'suit_eclipse', root, { bones: r.bones, lift: r.lift, fx: r.fx, drop: hide, keep: 1 });
  // the suit in its bay goes at the same height as the other comes
  if (r.plane < 50) { const fx = {}; for (const q of r.k.parts) fx[q.name] = [.8, r.plane < 0 ? 0 : 62 + home[13] + r.plane * BODY, 0, 0]; f.thing(e, 'suit_eclipse', home, { fx, drop: r.k.parts.filter(q => /^ring/.test(q.name)).map(q => q.name), keep: 1 }); }
  const Y = root[13] + r.y * BODY, on = part(t, T.rise - .1, T.rise + .1) * (1 - part(t, T.top, T.top + .1)); if (on > 0) { const c = M.move(0, Y, .2), w = .84; box(f, c, [-w, 0, -w], [w, 0, w], .5 * on, 1.2); corners(f, c, [-w, -.005, -w], [w, .005, w], { a: on, len: .22, w: 2.2 }); f.lamp([0, Y, .2], 2.2, V.mul([1, .93, .8], .9 * on));
    for (let i = 0; i < 46; i++) { const u = (hash(i, Math.floor(t * 9 + hash(i, 1))) * 2 - 1) * .5, v = (hash(i, Math.floor(t * 9 + hash(i, 1)), 2) * 2 - 1) * .36, q = (t * 3 + hash(i, 5)) % 1; f.unit([Math.round(u * 8) / 8, Y + .06 - q * .14, .2 + Math.round(v * 8) / 8], [0, 0, 0, 1], .10 * (1 - q), 1, 1); } }
  const g = part(t, 3.9, 4.6); if (g > 0 && g < 1) f.scans.push({ at: [0, 1.3, .2], kind: 1, front: .3 + 5.2 * E.out(g), tail: .35, power: .75 * (1 - g) });
  ink.push((x, w, h, spot) => first || tag(x, w, h, spot([.95, 2.5, .2]), { title: SUIT.suit_eclipse, sub: 'MB-03', rows: [['已换', `${Math.round(clamp(r.plane < 0 ? 0 : r.plane / 2.5) * 100)}%`]], bar: clamp(r.plane < 0 ? 0 : r.plane / 2.5), a: Math.min(part(t, .5, 1.2), 1 - part(t, 4.0, 4.3)), side: 1, up: 20 }));
  const title = t < 1.9 ? ['日蚀', '背后那道环自己离开，落到人脚下'] : t < 3.3 ? ['环走过身体', '环下面是甲，环上面还是人'] : t < 4 ? ['环回到背后', ''] : ['日蚀', '没有一块零件飞过来'];
  const w = mix(24, 128, E.inout(part(t, 3.15, 4.9))) * Math.PI / 180, c = { '': { eye: [Math.sin(w) * 5, mix(1.9, 2.1, part(t, 3.3, 4.9)), Math.cos(w) * 5 + .1], at: [0, 1.45, .1], fov: 46 }, front: { eye: [0, 1.5, 5.2], at: [0, 1.4, 0], fov: 48 }, side: { eye: [5, 1.6, .3], at: [0, 1.4, .1], fov: 50 }, game: { eye: [0, 3.05, -4.1], at: [0, 1.55, 2], fov: 70 }, eye: { eye: [0, 1.74, .34], at: [0, 1.5, 3.2], fov: 78 } }[o.view || ''];
  return { frame: f, ink, title: o.view ? null : title, cam: c };
} };
export const SUITS = { quantum: q, nano: n, eclipse: ec };
