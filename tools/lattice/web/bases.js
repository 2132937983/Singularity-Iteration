// PROJECT BASTION II: four bases. All of them from the same modules; plain blocks stand behind. Each has live(frame, state): what moves in it.
import { Scene } from './gl.js';
import { V, M, E, clamp, hash, mix, part } from './math.js';

const rock = (x, y, z) => hash(x >> 1, y >> 1, z >> 1) < .5 - y * .012 ? 'deep' : 'rock';
const rad = d => d * Math.PI / 180;
/** Round the axis: out along the angle a (0: +z), then sideways. */
export const ring = (a, r, side = 0, y = 0) => [Math.sin(rad(a)) * r + Math.cos(rad(a)) * side, y, Math.cos(rad(a)) * r - Math.sin(rad(a)) * side];
export const BODY = .9375;
const WARM = [1, .87, .70], DAY = [.93, .97, 1], ICE = [.55, .82, 1], WHITE = [1, 1, 1];
export const at = (p, yaw = 0, ...more) => M.all(M.move(...p), M.yaw(yaw), ...more);

/** Where a suit rests. kind: cradle (open), vitrine (glass), pod (doors). open 0..1, lift of the yoke, what is in it. */
export function bay(f, e, m, { kind = 'cradle', open = 0, suit = 'suit_quantum', here = 1, yoke = 0, out = 0, glow = 1, own, gear, body, suitO } = {}) {
  const a = 104 * E.heavy(open), pose = { yoke: M.move(0, yoke, out) }; if (kind != 'cradle') { const X = kind == 'pod' ? 1.5 : 1.375, Z = kind == 'pod' ? .75 : 1.125; pose.door_l = M.about([X, 0, Z], M.yaw(a)); pose.door_r = M.about([-X, 0, Z], M.yaw(-a)); }
  f.thing(e, kind, m, { pose, glow }); const p = M.mul(m, M.all(M.move(0, .45 + yoke, out), M.size(BODY)));
  if (here > 0) f.thing(e, suit, p, { glow: .25 + .75 * glow * here, own, gear, bones: body, keep: 1, ...suitO });
  f.round(M.at(m, [0, 1.3 + yoke, out]), .8); return p;
}
/** Three weapons in the wall: open 0..1, which shelf is out. */
export function rack(f, e, m, { open = 0, out = [0, 0, 0], guns = ['electric_rifle', 'quantum_saber', 'plasma_gun'], glow = 1 } = {}) {
  const k = E.glide(open) * 1.55, pose = { up: M.move(0, k, -.14 * part(open, 0, .2)), low: M.move(0, -k, -.14 * part(open, 0, .2)) }; out.forEach((o, i) => pose['shelf' + i] = M.move(0, 0, o * .8));
  f.thing(e, 'rack', m, { pose, glow: glow * (.15 + .85 * open), drop: open > .97 ? ['up', 'low'] : null });
  if (open > .02) guns.forEach((g, i) => { if (g) f.thing(e, g, M.mul(m, gun(g, i, out[i])), { keep: 1 }); });
}
export const gun = (g, i, out = 0) => M.all(M.move(-.1, [.98, 2.1, 3.22][i], -.36 + out * .8), M.yaw(90), M.size(g.includes('saber') ? .9 : .78));
/** A wingman in his dock: hold 1 arms shut, away: his own matrix when he is gone. */
export function dock(f, e, m, { hold = 1, suit = 'suit_quantum', glow = .5, gear = {}, body, off = null, here = 1 } = {}) {
  const a = (1 - E.soft(hold)) * 62; f.thing(e, 'dock', m, { pose: { arm_l: M.about([.69, 2.5, -.12], M.yaw(a)), arm_r: M.about([-.69, 2.5, -.12], M.yaw(-a)) }, glow: .3 + .7 * glow });
  if (here) f.thing(e, suit, off || M.mul(m, M.all(M.move(0, .05, .28), M.size(BODY))), { glow, gear, bones: body, keep: 1 });
}
const hills = (s, cx, cz, r, y0, skip) => { for (let x = -r; x < r; x++) for (let z = -r; z < r; z++) { if (skip(x, z)) continue; const d = Math.hypot(x - cx, z - cz), h = Math.round(y0 - Math.max(0, d - 18) * .42 + 3.2 * Math.sin(x * .13 + 1) * Math.cos(z * .11) + 1.6 * Math.sin(x * .31 + z * .23) + hash(x >> 1, z >> 1) * 1.2); s.fill(x, h - 3, z, x + 1, h, z + 1, h > y0 - 14 ? 'snow' : 'rock'); } };

// ------------------------------------------------------------------------------------------------ 四 枪膛
/** One upright axis: a magazine that turns, a platform in its middle, a shaft above it, and at the end of the shaft the sky. */
export function chamber(e) {
  const s = new Scene(e, { name: 'chamber', lo: [-17, -8, -17], hi: [17, 31, 34], groups: { low: WARM, work: DAY, shaft: DAY, tunnel: WARM, room: ICE, sky: WHITE }, sky: { top: [.13, .26, .54], low: [.58, .70, .86], power: 1.5, ground: .4 }, sun: { dir: [.34, .86, .28], col: [1, .95, .85], power: 7 }, exp: 2.0, fog: [.035, .045, .06, .005] });
  const R = 13; s.grooves = [];
  s.fill(-17, -8, -17, 17, 24, 34, rock);
  hills(s, 0, 4, 64, 28, (x, z) => x >= -17 && x < 17 && z >= -17 && z < 34 ? false : false);
  s.fill(-11, 24, -11, 11, 40, 11, null); s.fill(-22, 24, -10, 22, 26, 10, null); for (const u of [-22, 11]) s.fill(u, 26, -11, u + 11, 28, 11, 'snow');
  for (let z = -11; z < 11; z++) for (const u of [-12, 11]) s.fill(u, 24, z, u + 1, 26, z + 1, Math.abs(z + .5) < 10 ? null : 'shell'); for (let x = -11; x < 11; x++) for (const u of [-12, 11]) s.fill(x, 24, u, x + 1, 26, u + 1, 'shell');
  const oct = (r, y0, y1, t) => { for (let x = -17; x < 17; x++) for (let z = -17; z < 17; z++) { const a = Math.abs(x + .5), b = Math.abs(z + .5); if (Math.max(a, b, (a + b) * .7071) < r) s.fill(x, y0, z, x + 1, y1, z + 1, t); } };
  oct(14.4, -1, 24, 'shell'); oct(13.4, 0, 23, null); s.fill(-10, 23, -10, 10, 24, 10, null);
  for (let x = -10; x < 10; x++) for (let z = -10; z < 10; z++) { const d = Math.hypot(x + .5, z + .5); if (d < 9.4) s.fill(x, -6, z, x + 1, 0, z + 1, d > 3.3 && d < 5.2 ? 'shell' : null); }
  for (let x = -6; x < 6; x++) for (let z = -6; z < 6; z++) { const d = Math.hypot(x + .5, z + .5); if (d > 3.3 && d < 5.2) s.fill(x, -1, z, x + 1, 0, z + 1, null); }
  s.fill(-6, -1, 13, 6, 8, 34, 'shell'); s.fill(-4, 0, 12, 4, 6, 34, null);
  for (let a = 0; a < 360; a += 22.5) s.put('parapet', ring(a, 9.72, 0, -1.06), a + 180, { size: [.98, 1, 1] });
  for (let k = 0; k < 8; k++) for (const u of [-1, 1]) s.put('floor_a', ring(k * 45, 11.9, u * 2.45, .02), k * 45, { size: [1.22, 1, .95] });
  for (let a = 0; a < 360; a += 45) s.put('floor_d', ring(a, 4.25, 0, 0), a, { size: [1.08, 1, .58] });
  for (let k = 0; k < 8; k++) {
    const a = k * 45, diag = k % 2;
    const lvl = [['wall_a', 0], [diag ? 'wall_b' : 'wall_a', 4], ['wall_g', 8], ['wall_g', 12], ['wall_g', 16], ['wall_g', 20]];
    for (const [m, y] of lvl) for (const u of [-1, 1]) { if (k == 0 && y < 8 || k == 4 && y == 8 || y == 0 && (k == 2 || k == 6)) continue; s.put(y == 4 && (k == 2 || k == 6) ? 'cells' : m, ring(a, R + .1, u * 2.03, y), a + 180, { g: y < 8 ? 'low' : 'shaft' }); }
    for (const [y, m] of [[6.9, 'girder'], [21.6, 'girder']]) for (const u of [-1, 0, 1]) s.put(m, ring(a, R - .55, u * 3.55, y), a + 180, { size: [.89, .6, 1], g: 'shaft', power: 1.6 });
    const c = ring(a + 22.5, R + .55); s.put('col_base', c, a + 22.5); for (const y of [2, 6, 10, 14, 18]) s.put(y == 2 ? 'col_lit' : 'col_mid', [c[0], y, c[2]], a + 202.5, { g: y == 2 ? 'low' : 'shaft' });
    for (let i = 0; i < 8; i++) for (let q = -4; q < 4; q++) { const y = 9.2 + q * 4 + (k * 8 + i) * .25; if (y < 9 || y > 21.2 || k == 4 && y < 12.2) continue; const u = -(i - 3.5) * 1.15; s.put('groove', ring(a, R - .42, u, y), a + 180, { g: 'shaft', size: [.83, .8, .8], power: .9 }); s.grooves.push([...ring(a, R - .66, u, y + .175), a, y]); }
    for (const u of [-1, 0, 1]) if (k != 4) s.put('catwalk', ring(a, R - 1.55, u * 3.35, 8), a + 180, { size: [.84, 1, 1] });
    for (const u of [-1, 1]) s.put('flood', ring(a, R - 2.5, u * 2.6, 7.35), a, { g: 'work', size: .62, power: 2.6 });
  }
  s.fill(-5, 8, -17, 5, 12, -13, null); s.fill(-5, 7, -17, 5, 8, -12, 'shell');
  for (const u of [-1, 1]) { s.put('window', [u * 2, 8.6, -12.4], 0); s.put('console', [u * 2.1, 8, -14], 180); s.put('lamp4', [u * 2, 11.8, -14.5], 0, { g: 'room' }); s.put('parapet', [u * 2, 7.7, -12.3], 0); }
  for (const u of [-1, 0, 1]) s.put('girder', [u * 3.55, 11.5, -12.5], 0, { size: [.89, .6, 1] });
  for (let a = 0; a < 360; a += 45) s.put('lamp4', ring(a + 22.5, 8.9, 0, -3.2), a + 22.5, { g: 'low', size: [1.4, 1, 1] });
  for (let k = 1; k < 8; k++) { const a = k * 45, n = ring(a, -1); for (const [r, u, y, w, p] of [[7.5, 0, 3.75, .7, 5], [6.9, 1.15, 2.4, .1, 3], [6.9, -1.15, 2.4, .1, 3]]) s.extra.push({ g: 'work', c: ring(a, r, u, y - (y > 3.5 ? .8 : 0)), n: y > 3.5 ? V.unit([n[0] * .5, -1, n[2] * .5]) : V.unit(n), u: V.mul(ring(a, 0, 1), w), v: y > 3.5 ? V.mul(n, .3) : [0, 1.2, 0], a: p }); s.extra.push({ g: 'work', c: ring(a, 4.6, 0, 3.4), n: V.unit([-n[0], -.55, -n[2]]), u: ring(a, 0, .8), v: [0, .3, 0], a: 7 }); }
  for (let z = 16; z < 34; z += 4) { for (const u of [-1, 1]) { s.put(z % 8 ? 'wall_b' : 'wall_a', [u * 3.9, 0, z + 1], -u * 90, { g: 'tunnel' }); s.put('girder', [u * 3.4, 4.1, z + 1], 90, { size: [1, .5, .8] }); s.put('floor_t', [u * 2, .02, z + 1], 0); s.put('coffer_lit', [u * 2, 5.7, z + 1], 0, { g: 'tunnel', power: 1.5 }); } }
  for (const u of [-1, 1]) s.put('frame_side', [u * 4.6, 0, 13.4], 180, { size: [.7, .62, .55] }); for (const u of [-1, 0, 1]) s.put('frame_top', [u * 3.5, 5.5, 13.4], 180, { size: [.9, .62, .5] });
  for (let k = 0; k < 8; k++) { const c = ring(k * 45 + 22.5, R - .75, 0, 5.2); s.put('anchor', c, k * 45 + 202.5, { g: 'room' }); s.put('anchor', [c[0], 17, c[2]], k * 45 + 202.5, { g: 'room' }); }
  for (const [a, u] of [[135, -3.6], [135, -2.4], [225, 3.4], [45, 3.4], [315, -3.2]]) s.put('case', ring(a, 11.9, u), a + 180);
  for (const a of [90, 270]) for (const u of [-1, 0, 1]) s.put('rail', ring(a, 11.1, u * 3.3, 0), a, { drop: [], size: [.01, .01, .01] });
  s.bayAt = (k, turn = 0) => at(ring(k * 45 + turn, 7.5), k * 45 + turn + 180); s.rackAt = (a, u) => at(ring(a, R - .35, u * 3.15), a + 180); s.dockAt = a => at(ring(a, R - .25, 0, 12.3), a + 180);
  const SUITS = [null, 'suit_nano', 'suit_quantum', 'suit_eclipse', 'suit_quantum', 'suit_nano', 'suit_eclipse', 'suit_quantum'];
  /** turn: degrees of the magazine; open: {bay: 0..1}; gone: {bay: 1}; gate, sky 0..1, lift: blocks; racks {"90,0": {...}}; docks [{...} x4] */
  s.live = (f, { turn = 0, open = {}, gone = {}, yoke = {}, gate = 0, sky = 0, lift = 0, racks = {}, docks = [], suitO = {}, glow = 1, podglow = {} } = {}) => {
    for (let k = 0; k < 8; k++) { const a = k * 45 + turn; f.thing(e, 'drum', M.yaw(a)); if (k) bay(f, e, at(ring(a, 7.5), a + 180), { open: open[k] || 0, here: gone[k] ? 0 : 1, yoke: yoke[k] || 0, suit: SUITS[k], glow: podglow[k] ?? glow * .5, ...(suitO[k] || {}) }); }
    f.thing(e, 'lift', M.move(0, .12 + lift, 0), { glow }); f.thing(e, 'ram', M.move(0, lift, 0));
    for (const u of [-1, 1]) { const g = gate; f.thing(e, u < 0 ? 'blast' : 'blast_r', M.all(M.move(u * 3.95 * E.heavy(part(g, .22, 1)), 0, 13.4), M.yaw(180), M.size(.62)), { pose: { bolts: M.move((u < 0 ? 1 : -1) * .9 * E.out(part(g, 0, .2)), 0, 0) } }); }
    for (let i = 0; i < 5; i++) for (const u of [-1, 1]) { const o = E.heavy(part(sky, Math.abs(i - 2) * .12, .7 + Math.abs(i - 2) * .12)) * 9.7; f.thing(e, 'leaf', M.all(M.move(u * o, 24.4, (i - 2) * 4), M.yaw(u > 0 ? 0 : 180), M.size(1.25, 1, 1))); }
    for (const a of [90, 270]) for (const u of [-1, 0, 1]) rack(f, e, s.rackAt(a, u), { guns: [['electric_rifle', 'quantum_saber', 'plasma_gun'], ['drill', 'wrench', 'electric_rifle'], ['plasma_gun', 'nano_saber', 'laser']][(u + 1 + (a > 180)) % 3], ...(racks[a + ',' + u] || {}) });
    [45, 135, 225, 315].forEach((a, i) => dock(f, e, s.dockAt(a), { suit: i % 2 ? 'suit_quantum' : 'suit_quantum', ...(docks[i] || {}) }));
    s.level[s.g('sky')] = E.soft(sky);
  };
  return s;
}

// ------------------------------------------------------------------------------------------------ 一 岩心
/** Under the mountain. Portal frames that carry, a nave, two aisles with galleries, a pit for what leaves, a travelling hoist. */
export function deep(e) {
  const s = new Scene(e, { name: 'deep', lo: [-20, -6, -30], hi: [20, 20, 34], groups: { nave: WARM, aisle: DAY, pit: WARM, tunnel: WARM, room: ICE }, exp: 1.7, fog: [.045, .045, .05, .008] });
  s.fill(-20, -6, -30, 20, 20, 34, rock); s.fill(-16, -1, -27, 16, 11, 15, 'shell'); s.fill(-15, 0, -26, 15, 11, 14, null);
  for (let x = -15; x < 15; x++) for (let z = -26; z < 14; z++) { const a = Math.abs(x + .5), h = 16.6 - Math.max(0, a - 7) * .34 + 1.1 * Math.sin(x * .7 + z * .4) * Math.cos(z * .55) + hash(x >> 1, z >> 1, 3) * 1.3 - hash(x, z, 9) * .6; s.fill(x, 11, z, x + 1, Math.round(h), z + 1, null); }
  for (let y = 11; y < 16; y++) for (let z = -26; z < 14; z++) for (const u of [-1, 1]) { const d = Math.round(hash(y >> 1, z >> 1, u) * 1.4 + hash(y, z, 5) * .7); if (d) s.fill(u > 0 ? 15 - d : -15, y, z, u > 0 ? 15 : -15 + d, y + 1, z + 1, rock); } s.fill(-5, -4, -14, 5, 0, 2, null); s.fill(-6, -5, -15, 6, -4, 3, 'shell');
  s.fill(-15, 6, -26, -11, 7, 14, 'shell'); s.fill(11, 6, -26, 15, 7, 14, 'shell'); s.fill(-7, 0, 14, 7, 10, 34, null);
  const Z = [-22, -14, -6, 2, 10];
  for (const z of Z) for (const u of [-1, 1]) { s.put('col_base', [u * 10, 0, z], 90); for (const y of [2, 6]) s.put(y == 2 ? 'col_lit' : 'col_mid', [u * 10, y, z], 90, { g: 'aisle' }); s.put('haunch', [u * 10, 10, z], -u * 90); s.put('anchor', [u * 8.7, 5.4, z], -u * 90, { g: 'room' }); }
  for (const z of Z) for (const x of [-6, -2, 2, 6]) s.put('girder', [x, 12, z], 0, { size: [1, 1, 1.2] });
  for (let z = -24; z < 14; z += 4) { for (const u of [-1, 1]) {
    if (u < 0 || (z + 20) % 8 || z > 10) s.put(z % 8 ? 'wall_a' : 'wall_b', [u * 14.6, 7, z], -u * 90); s.put('parapet', [u * 10.9, 6, z], -u * 90); s.put('rail', [u * 11.6, 7.05, z], -u * 90); s.put('floor_d', [u * 13, 7.03, z], 0);
    s.put('lamp4', [u * 12.7, 5.7, z], 90, { g: 'aisle', power: 2 }); s.put('floor_d', [u * 13, .02, z], 0); s.put('floor_a', [u * 8.9, .02, z], 0); s.put('girder', [u * 10.9, 4.3, z], 90, { size: [1, .8, .7] }); s.put('bus', [u * 14.3, 5, z], 90); }
    for (const x of [-6, -2, 2, 6]) { if (!(z > -16 && z < 4 && Math.abs(x) < 5)) s.put(Math.abs(x) < 5 ? 'floor_t' : 'floor_a', [x, .02, z], 0); } }
  for (const z of Z) for (const u of [-1, 1]) { s.extra.push({ g: 'nave', c: [u * 8.4, 12.3, z + 1.6], n: V.unit([-u * .35, 1, .25]), u: [.5, 0, 0], v: [0, 0, .5], a: 42 }); s.extra.push({ g: 'aisle', c: [u * 12.8, 10.9, z + 4], n: [0, 1, 0], u: [.4, 0, 0], v: [0, 0, 1.5], a: 14 }); s.extra.push({ g: 'aisle', c: [u * 12.4, 10.6, z + 4], n: [0, -1, 0], u: [.3, 0, 0], v: [0, 0, 1.5], a: 7 }); s.put('lamp4', [u * 12.6, 10.6, z + 4], 90, { g: 'aisle', power: 0 }); }
  for (const z of Z) for (const x of [-7.6, 7.6]) s.put('flood', [x, 12.3, z + 1.6], 0, { g: 'nave', pitch: 180, size: .7, power: .6 });
  for (let z = -20; z < 14; z += 8) for (const x of [-4, 4]) s.put('flood', [x, 11.2, z - 2], 0, { g: 'nave', power: 2.4 });
  for (const z of [-12, -8, -4, 0]) for (const u of [-1, 1]) { s.put('wall_g', [u * 4.9, -4, z], -u * 90); s.put('rail', [u * 6.0, .05, z], u * 90); s.put('lamp4', [u * 4.5, -.5, z], 90, { g: 'pit' }); }
  for (const x of [-2, 2]) { s.put('wall_g', [x, -4, -13.9], 0); s.put('rail', [x, .05, -14.9], 180); for (const z of [-12, -8, -4, 0]) s.put('grate', [x, -3.95, z], 0); }
  s.put('stair', [-3.2, -4, 2.3], 180, { size: [1, 1, 1] }); s.put('stair', [3.2, -4, 2.3], 180);
  // the end: the room that looks along the nave
  s.fill(-9, 6, -30, 9, 11, -26, null); s.fill(-10, 5, -30, 10, 6, -25, 'shell'); s.fill(-10, 11, -30, 10, 14, -26, 'shell');
  for (const x of [-8, -4, 0, 4, 8]) { s.put('window', [x, 6.6, -25.4], 0, { size: [1, 1.3, 1] }); s.put('parapet', [x, 5.5, -25.2], 0); s.put('wall_a', [x, 0, -25.6], 0); s.put('girder', [x, 10.6, -25.4], 0); s.put('console', [x, 6, -27.4], 180); s.put('lamp4', [x, 10.5, -27.5], 0, { g: 'room', power: 1.5 }); }
  // what is kept
  for (const z of [-26, -18, -10, -2, 6].map(z => z + 4)) for (const o of [-1.7, 1.7]) s.put('no' + (1 + (Math.round((z + 22) / 8) * 2 + (o > 0)) % 8), [-10.9, .04, z + o], 90, { size: .8 });
  for (const [x, z] of [[12.6, 12], [12.9, 8.9], [-7.4, 9], [7.2, -20], [7.4, -18.6], [-7.3, -21]]) s.put('case', [x, .02, z], x * 30);
  for (let z = -22; z < 14; z += 8) { s.put('cells', [14.6, 7, z + 2], -90, {}); }
  // the door and the way in
  for (const u of [-1, 1]) s.put('frame_side', [u * 7.3, 0, 15], 180); for (const x of [-6, -2, 2, 6]) s.put('frame_top', [x, 9, 15], 180);
  for (let z = 20; z < 34; z += 4) for (const u of [-1, 1]) { s.put('wall_g', [u * 6.8, 0, z], -u * 90); s.put('wall_g', [u * 6.8, 4, z], -u * 90); s.put('floor_t', [u * 2, .02, z], 0); s.put('floor_a', [u * 5.6, .02, z], 0); s.put('coffer_lit', [u * 3, 9.3, z], 0, { g: 'tunnel', power: 2.2 }); s.put('girder', [u * 5.8, 7.7, z], 90); }
  s.live = (f, { gate = 0, crane = 0, hook = 0, load = 1, lift = -3.9, open = {}, racks = {}, docks = [], glow = 1 } = {}) => {
    const g = E.heavy(part(gate, .22, 1)) * 5.9, b = .9 * E.out(part(gate, 0, .2)); f.thing(e, 'blast', M.all(M.move(-g, 0, 15), M.yaw(180)), { pose: { bolts: M.move(-b, 0, 0) } }); f.thing(e, 'blast_r', M.all(M.move(g, 0, 15), M.yaw(180)), { pose: { bolts: M.move(b, 0, 0) } });
    let i = 0; for (const z of [-22, -14, -6, 2, 10].map(z => z + 4)) for (const o of [-1.7, 1.7]) { i++; if (z > 13) continue; bay(f, e, at([-13.4, .02, z + o], 90), { kind: 'pod', open: open[i] ?? (i % 5 == 2 ? 0 : 1), suit: ['suit_quantum', 'suit_nano', 'suit_eclipse'][i % 3], glow: .8 }); rack(f, e, at([14.2, .02, z + o], -90), { open: 1, guns: [['electric_rifle', 'quantum_saber', 'plasma_gun'], ['plasma_gun', 'nano_saber', 'laser'], ['drill', 'wrench', 'electric_rifle']][i % 3], ...(racks[i] || {}) }); }
    s.rackOf = (z, o) => at([14.2, .02, z + o], -90); [-18, -10, -2, 6].forEach((z, i) => dock(f, e, at([-14.1, 7.4, z], 90), { ...(docks[i] || {}) }));
    f.thing(e, 'bridge', M.move(0, 10.4, crane)); const y = 6.6 - hook; f.thing(e, 'hoist', M.move(0, 10.4, crane), { pose: { hook: M.move(0, -(1.8 + hook) + 1.2, 0) } });
    for (const u of [-.55, .55]) f.thing(e, 'case', M.all(M.move(u, 8.9 - 1 - hook, crane), M.size(.09, 2.6 + hook, .09))); if (load) { const m = M.move(0, y - 1.2, crane); bay(f, e, M.mul(m, M.move(0, 0, 0)), { suit: 'suit_eclipse', glow: 1 }); }
    f.thing(e, 'lift', M.move(0, lift, -6), { glow }); f.thing(e, 'ram', M.move(0, lift, -6)); f.thing(e, 'suit_quantum', M.all(M.move(0, lift - .08, -6), M.size(BODY))); f.round([0, lift + 1, -6], .6);
  };
  return s;
}

// ------------------------------------------------------------------------------------------------ 二 天弓
/** A hangar of a ship in the air: ten ribs over forty-four blocks without a column, a back that opens like two wings, an end that is the sky. */
export function skybow(e) {
  const s = new Scene(e, { name: 'skybow', lo: [-27, -4, -44], hi: [27, 21, 40], res: 1.5, groups: { rib: DAY, deck: WARM, work: DAY, room: ICE, sky: WHITE }, sky: { top: [.11, .24, .52], low: [.62, .74, .88], power: 1.15, ground: .6 }, sun: { dir: [.42, .80, -.34], col: [1, .92, .80], power: 7 }, exp: 1.15, fog: [.60, .71, .85, .0016] });
  const H = 15.5, P = [[21.5, 0], [21.5, 8], [14, H], [0, H]], C = [0, 15];
  s.fill(-25, -3, -36, 25, 0, 40, 'shell'); s.fill(-14, -3, -58, 14, 0, -36, 'shell'); for (let i = 0; i < 8; i++) for (const u of [-1, 1]) s.fill(u > 0 ? 14 : -25 + i, -3, -37 - i, u > 0 ? 25 - i : -14, 0, -36 - i, 'shell');
  for (let z = -70; z < 62; z++) for (let y = -14; y < -3; y++) { const t = (y + 14) / 11, n = z < -36 ? clamp((z + 70) / 34) : z > 44 ? clamp((62 - z) / 18) : 1, w = Math.round((10 + 15 * Math.sqrt(t)) * Math.sqrt(n) * (z < -36 ? .58 + .42 * clamp((z + 70) / 34) : 1)); if (w > 0) s.fill(-w, y, z, w, y + 1, z + 1, y == -5 || y == -11 ? 'deep' : 'pale'); }
  s.fill(-20, -3, 40, 20, 0, 58, 'pale'); s.fill(-13, 0, 40, 13, 13, 54, 'pale'); s.fill(-14, 6, 39, 14, 7, 55, 'deep'); s.fill(-8, 13, 42, 8, 21, 52, 'pale'); s.fill(-9, 17, 41, 9, 19, 50, 'deep'); s.fill(-2, 21, 46, 2, 30, 50, 'pale'); s.fill(-1, 30, 47, 1, 36, 49, 'deep');
  for (const x of [-6, -2, 2, 6]) s.put('window', [x, 16.8, 40.9], 180, {}); for (const u of [-1, 1]) for (const z of [44, 48, 52]) s.put('wall_g', [u * 13.2, 7.5, z], u * 90);
  for (const u of [-1, 1]) for (const y of [-9, -4]) for (const z of [-20, 4, 28]) s.put('knee', [u * (y < -5 ? 21 : 25), y, z], 90, { size: [1.6, 1.6, 1] });
  const frame = (d, n, z) => [...z, 0, ...d, 0, ...n, 0, 0, 0, 0, 1];
  const side = (u, i, t, z, off = 0) => { const [x0, y0] = P[i], [x1, y1] = P[i + 1], l = Math.hypot(x1 - x0, y1 - y0), d = [(x1 - x0) / l, (y1 - y0) / l], n = [d[1], -d[0]]; return { l, at: [u * (mix(x0, x1, t) + n[0] * off), mix(y0, y1, t) + n[1] * off, z], d: [u * d[0], d[1], 0], n: [u * n[0], n[1], 0] }; };
  for (let z = -36; z <= 36; z += 8) for (const u of [-1, 1]) { for (let i = 0; i < 3; i++) { const l = side(u, i, 0, 0).l, n = Math.round(l / 4); for (let k = 0; k < n; k++) { const q = side(u, i, (k + .5) / n, z, 0); s.put('girder', [0, 0, 0], 0, { m: M.all(M.move(...q.at), frame(q.n, [0, 0, -u], q.d), M.size(l / n / 4, 1, 1.25)), g: 'rib' }); } }
    for (const i of [1, 2]) { const q = side(u, i, 0, z, .9); s.put('knee', q.at, 0); } }
  for (let z = -32; z < 36; z += 8) for (const u of [-1, 1]) for (const q of [-2, 2]) {
    for (const [i, t, m, h] of [[0, 0, 'wall_a', 4], [0, .5, 'wall_b', 4], [1, 0, 'wall_g', 5.3]]) { const r = side(u, i, t, z + q, .5); s.put(m, [0, 0, 0], 0, { m: M.all(M.move(...r.at), frame(r.d, V.mul(r.n, -1), [0, 0, u]), M.size(1, h / 4, 1)), g: 'rib' }); }
    const r = side(u, 1, .5, z + q, .9); s.put('window', [0, 0, 0], 0, { m: M.all(M.move(...r.at), frame(r.d, V.mul(r.n, -1), [0, 0, u]), M.size(1, 5.3 / 3, 1)) });
    const c = side(u, 1, .48, z + q, -.1); s.put('lamp4', [c.at[0], c.at[1], c.at[2]], 90, { g: 'rib', power: 2.2 }); }
  for (let z = -34; z < 36; z += 4) for (let x = -20; x <= 20; x += 4) s.put(Math.abs(x) == 8 ? 'track' : Math.abs(x) > 14 ? 'floor_d' : 'floor_a', [x, .03, z], 0);
  for (let z = -54; z < -36; z += 4) for (const x of [-12, -8, -4, 0, 4, 8, 12]) s.put(Math.abs(x) == 8 ? 'track' : 'floor_d', [x, .03, z], 0);
  for (let z = -56; z < -36; z += 4) for (const u of [-1, 1]) for (const x of [5.9, 10.1]) s.put('lamp4', [u * x, .02, z], 90, { g: 'deck', m: M.all(M.move(u * x, .02, z), M.yaw(90), M.roll(180), M.size(.5, .3, .5)) });
  for (let z = -34; z < 36; z += 4) for (const u of [-1, 1]) { s.put('catwalk', [u * 19.9, 8, z], -u * 90); s.put('bus', [u * 20.9, 6.5, z], 90); s.put('lamp4', [u * 19.5, 7.3, z], 90, { g: 'work', power: 1.6 }); }
  for (let a = 0; a < 360; a += 45) { s.put('parapet', V.add(ring(a, 7.0, 0, -.55), [0, 0, C[1]]), a, { size: [1.5, 1, 1] }); s.put('floor_d', V.add(ring(a, 5.1, 0, .46), [0, 0, C[1]]), a, { size: [1.34, 1, .95] }); }
  for (let x = -8; x < 8; x++) for (let z = -8; z < 8; z++) if (Math.hypot(x + .5, z + .5) < 6.9 && Math.hypot(x + .5, z + .5) > 3.2) s.extra;
  s.fill(-10, 0, 35, 10, 13, 40, 'shell'); s.fill(-9, 8, 36, 9, 12, 40, null);
  for (const x of [-8, -4, 0, 4, 8]) { s.put('wall_a', [x, 0, 34.6], 180); s.put('wall_b', [x, 4, 34.6], 180); s.put('window', [x, 8.5, 34.4], 180, { size: [1, 1.15, 1] }); s.put('parapet', [x, 7.6, 34.3], 180); s.put('girder', [x, 12, 34.5], 180); s.put('lamp4', [x, 11.6, 37], 0, { g: 'room', power: 2 }); s.put('console', [x, 8, 36.6], 0); }
  for (const u of [-1, 1]) { for (const y of [0, 4, 8]) for (const x of [12, 16, 20]) if (!(x == 20 && y > 6)) s.put('wall_g', [u * x, y, 35], 180); s.put('stair', [u * 15, 0, 24.5], 0); s.put('stair', [u * 15, 4, 29.5], 0); s.put('catwalk', [u * 15, 8, 34.4], 180, { size: [1, 1, .8] }); }
  for (let z = -28; z <= 36; z += 16) for (const u of [-1, 1]) s.put('anchor', [u * 20.5, 5.2, z], -u * 90, { g: 'room', size: 1.3 });
  for (const [x, z, a] of [[12, 30, 0], [12.8, 28, 20], [-12.5, 29, -12], [13, -6, 90], [-13, -14, 84], [-12.6, 6, 0]]) s.put('case', [x, .05, z], a);
  for (let i = 0; i < 300; i++) { const a = hash(i, 1) * 6.28, r = 60 + hash(i, 2) * 150, x = Math.round(Math.cos(a) * r / 4) * 4, z = Math.round(Math.sin(a) * r / 4) * 4, w = 8 + (hash(i, 3) * 6 | 0) * 4, d = 8 + (hash(i, 4) * 5 | 0) * 4, y = -30 - (hash(i, 5) * 3 | 0) * 4; s.fill(x, y, z, x + w, y + 3, z + d, 'snow'); }
  s.centre = C; s.dockAt = i => at([(i % 2 ? 1 : -1) * 20.6, .9, [-28, -20, -12, -4, 4][i >> 1]], i % 2 ? -90 : 90);
  s.live = (f, { roof = 0, docks = [], open = {}, gone = {}, racks = {}, glow = 1, lift = 0, suitO = {}, yoke = {} } = {}) => {
    for (let z = -32, i = 0; z < 36; z += 8, i++) for (const u of [-1, 1]) for (const q of [-2, 2]) { const o = E.heavy(part(roof, i * .06, .5 + i * .06)) * 12.6; f.thing(e, 'leaf', M.all(M.move(u * o, H + 2.35, z + q), M.yaw(u > 0 ? 0 : 180), M.size(1.72, .9, 1))); }
    for (let k = 0; k < 7; k++) { const a = k * 45 + 45; if (k == 3) continue; bay(f, e, at(V.add(ring(a, 5.1, 0, .48), [0, 0, C[1]]), a + 180), { open: open[k] || 0, here: gone[k] ? 0 : 1, yoke: yoke[k] || 0, suit: ['suit_quantum', 'suit_nano', 'suit_eclipse'][k % 3], glow: .9, ...(suitO[k] || {}) }); }
    f.thing(e, 'lift', M.move(0, .58 + lift, C[1]), { glow });
    for (let i = 0; i < 10; i++) dock(f, e, s.dockAt(i), { suit: 'suit_quantum', ...(docks[i] || {}) });
    for (const u of [-1, 1]) for (const z of [13, 17, 21]) rack(f, e, at([u * 20.9, .05, z], -u * 90), { open: 1, guns: [['electric_rifle', 'quantum_saber', 'plasma_gun'], ['plasma_gun', 'nano_saber', 'laser'], ['drill', 'wrench', 'electric_rifle']][(z / 4 | 0) % 3] });
    s.level[s.g('sky')] = .45 + .55 * E.soft(roof);
  };
  return s;
}

// ------------------------------------------------------------------------------------------------ 三 晶圆
/** A plant in which nothing is touched: light from everywhere, carriages under the ceiling, walls that are made of units. */
export function wafer(e) {
  const s = new Scene(e, { name: 'wafer', lo: [-20, -3, -24], hi: [20, 11, 24], groups: { top: DAY, line: DAY, core: ICE, room: WARM }, exp: 1.25, fog: [.5, .54, .58, .0012] });
  s.fill(-20, -3, -24, 20, 11, 24, 'shell'); s.fill(-18, 0, -22, 18, 9, 22, null); s.fill(-3, -2, -3, 3, 0, 3, null);
  for (let x = -16; x <= 16; x += 4) for (let z = -20; z <= 20; z += 4) { const core = Math.abs(x) < 7 && Math.abs(z) < 11, a = Math.abs(x) == 8 || Math.abs(x) == 16; s.put(core ? 'coffer' : 'sky4', [x, 8.4, z], 0, { g: 'top', power: .34 }); if (!(Math.abs(x) < 3 && Math.abs(z) < 3)) s.put('floor_d', [x, .03, z], 0); }
  for (let z = -18; z <= 20; z += 4) for (const u of [-1, 1]) if (Math.abs(z) < 20) s.put('stocker', [u * 17.2, 0, z], -u * 90, { g: 'line' });
  for (const z of [-14, -6, 6, 14]) for (const u of [-1, 1]) { s.put('press', [u * 10.4, 0, z], u * 90, { g: 'line' }); s.put('console', [u * 7.6, 0, z], u * 90); }
  for (let z = -20; z <= 20; z += 4) for (const u of [-1, 1]) { s.put('oht_rail', [u * 13.6, 7.7, z], 0); s.put('oht_rail', [u * 7.6, 7.7, z], 0); }
  for (const z of [-21.6, 21.6]) for (const x of [-12, -8, -4, 0, 4, 8, 12]) s.put('oht_rail', [x, 7.7, z * .97], 90);
  // the middle: four piers, a ring of light, walls of units at both ends
  for (const x of [-6, 6]) for (const z of [-10, 10]) { s.put('col_base', [x, 0, z], 0, { size: [.7, .7, .7] }); for (const y of [1.4, 4.2]) s.put('col_lit', [x, y, z], 0, { size: [.7, .7, .7], g: 'core' }); s.put('anchor', [x * .84, 5.2, z * .9], x > 0 ? -45 * Math.sign(z) - (z > 0 ? 90 : 0) + (z > 0 ? 0 : -90) * 0 : 45 * Math.sign(z) + (z > 0 ? 90 : 0), { g: 'core' }); }
  for (const z of [-4, 0, 4]) for (const u of [-1, 1]) { s.put('girder_lit', [u * 6, 6.9, z * 1.2], 90, { size: [1.2, .7, .8], g: 'line', power: 1.5 }); } for (const x of [-4, 0, 4]) for (const z of [-10, 10]) s.put('girder_lit', [x, 6.9, z], 0, { size: [1, .7, .8], g: 'line', power: 1.5 });
  for (const x of [-2, 2]) s.put('cells', [x, 0, -10.3], 0); for (const x of [-2, 2]) s.put('wall_a', [x, 4, -10.3], 0, { size: [1, .7, 1] });
  // the room above
  s.fill(-10, 4, -24, 10, 8, -21, null); s.fill(-11, 3, -24, 11, 4, -20, 'shell'); for (const x of [-8, -4, 0, 4, 8]) { s.put('window', [x, 4.5, -20.4], 0); s.put('parapet', [x, 3.4, -20.2], 0); s.put('wall_a', [x, 0, -21.6], 0, { size: [1, .8, 1] }); s.put('lamp4', [x, 7.7, -22], 0, { g: 'room' }); }
  s.fill(-3, 0, 21, 3, 6, 24, null); for (const u of [-1, 1]) s.put('frame_side', [u * 3.4, 0, 21.7], 180, { size: [.6, .62, .5] }); for (const x of [-2, 2]) s.put('frame_top', [x * .9, 5.6, 21.7], 180, { size: [1, .5, .5] });
  s.live = (f, { ride = 0, open = {}, lift = 0, racks = {}, gate = 1, glow = 1, table = true } = {}) => {
    const loop = d => { const X = 13.6, Z = 20.9, L = 2 * (X - 7.6) + 4 * Z, per = [[13.6, -Z, 13.6, Z], [13.6, Z, 7.6, Z], [7.6, Z, 7.6, -Z], [7.6, -Z, 13.6, -Z]]; d = ((d % L) + L) % L; for (const [a, b, c, k] of per) { const l = Math.hypot(c - a, k - b); if (d <= l) return [a + (c - a) * d / l, b + (k - b) * d / l, a == c ? 0 : 90]; d -= l; } return [X, Z, 0]; };
    for (let i = 0; i < 6; i++) for (const u of [-1, 1]) { const [x, z, a] = loop(ride + i * 15.9); f.thing(e, 'oht', at([u * x, 7.72, z], a), { pose: {} }); f.round([u * x, 6.6, z], .5); }
    [[-3.9, 16.6], [0, 17.2], [3.9, 16.6]].forEach(([x, z], i) => { }); let i = 0; for (const u of [-1, 1]) for (const z of [-6, -2, 2, 6]) { i++; bay(f, e, at([u * 5.3, .03, z], -u * 90, M.size(.98)), { kind: 'vitrine', open: open[i] || 0, suit: ['suit_quantum', 'suit_eclipse', 'suit_quantum', 'suit_nano'][i % 4], glow: open[i] ? 1 : .7 }); }
    f.thing(e, 'lift', M.move(0, .14 + lift, 0), { glow });
    for (const x of [-12, -8, 8, 12]) rack(f, e, at([x, .03, 21.5], 180), { open: 1, guns: [['electric_rifle', 'quantum_saber', 'plasma_gun'], ['plasma_gun', 'nano_saber', 'laser'], ['drill', 'wrench', 'electric_rifle']][Math.abs(x / 4) % 3] });
    for (const x of [-14, -10, 10, 14]) dock(f, e, at([x, 1.2, -21.3], 0), { suit: 'suit_quantum', glow: .6 });
    if (table) { f.thing(e, 'table', M.move(0, .03, 14)); f.round([0, .6, 14], 1.2); }
  };
  return s;
}
export const BASES = { chamber, deep, skybow, wafer };
