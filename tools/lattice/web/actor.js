// PROJECT BASTION II: a body, what it wears and what it holds.
import { V, M, E, mix, clamp, part } from './math.js';
import { body } from './model.js';
import { BODY } from './bases.js';
/** Poses, as rotations of bones (pitch yaw roll). */
export const POSE = {
  rest: { upperarm_l: [0, 0, 3], upperarm_r: [0, 0, -3], forearm_l: [-6, 0, 0], forearm_r: [-6, 0, 0] },
  open: { chest: [-3, 0, 0], head: [-4, 0, 0], upperarm_l: [-6, 0, 34], upperarm_r: [-6, 0, -34], forearm_l: [-12, 0, 0], forearm_r: [-12, 0, 0], thigh_l: [0, 0, 5], thigh_r: [0, 0, -5] },
  brace: { root: [0, -.9, 0], chest: [7, 0, 0], head: [-4, 0, 0], upperarm_l: [12, 0, 20], upperarm_r: [12, 0, -20], forearm_l: [-34, 0, 0], forearm_r: [-34, 0, 0], thigh_l: [-22, 0, 7], thigh_r: [-16, 0, -7], shin_l: [34, 0, 0], shin_r: [30, 0, 0], foot_l: [-12, 0, 0], foot_r: [-14, 0, 0] },
  reach: { chest: [0, 6, 0], head: [-2, 4, 0], upperarm_r: [-78, 4, -4], forearm_r: [-4, 0, 0], upperarm_l: [4, 0, 6], forearm_l: [-12, 0, 0] },
  aim: { chest: [2, 14, 0], head: [0, -12, 0], upperarm_r: [-82, -12, 0], forearm_r: [-4, 0, 0], upperarm_l: [-72, 34, 0], forearm_l: [-14, 0, 0] },
  ready: { chest: [3, 10, 0], head: [0, -8, 0], upperarm_r: [-30, 0, -6], forearm_r: [-46, 0, 0], upperarm_l: [-44, 22, 0], forearm_l: [-34, 0, 0] },
  look: { head: [-16, 0, 0] },
};
export function pose(...l) { const o = {}; for (const [p, k] of l) { const q = typeof p == 'string' ? POSE[p] : p; for (const b of new Set([...Object.keys(o), ...Object.keys(q)])) { const a = o[b] || [0, 0, 0], c = q[b] || [0, 0, 0]; o[b] = a.map((v, i) => mix(v, c[i], k)); } } return o; }
export function walk(d, k = 1) { const a = d * 2.55, s = Math.sin(a), c = Math.cos(a); return { root: [0, (.5 * Math.abs(c) - .5) * k, 0], chest: [2 * k, 5 * s * k, 0], thigh_l: [-30 * s * k, 0, 0], thigh_r: [30 * s * k, 0, 0], shin_l: [Math.max(0, 42 * Math.sin(a - 1.22)) * k, 0, 0], shin_r: [Math.max(0, -42 * Math.sin(a - 1.22)) * k, 0, 0], upperarm_l: [26 * s * k, 0, 3], upperarm_r: [-26 * s * k, 0, -3], forearm_l: [-6 - 10 * k, 0, 0], forearm_r: [-6 - 10 * k, 0, 0] }; }
export const stand = (p, yaw) => M.all(M.move(...p), M.yaw(yaw), M.size(BODY));
/** A body at root; wear: suit name; o: options of the suit; bare: show the man under it. */
export function person(f, e, root, p = POSE.rest, { wear = null, suitO = {}, bare = true } = {}) { const b = body(p); if (bare) f.thing(e, 'player', root, { bones: b }); if (wear) f.thing(e, wear, root, { bones: b, ...suitO }); f.round(M.at(root, [0, 1, 0]), .52); return b; }
/** Where a thing lies when a hand holds it by its grip. */
export const GUN = { electric_rifle: .74, plasma_gun: .70, laser: .7, quantum_saber: .82, nano_saber: .82, drill: .72, wrench: .7, hand_scanner: .7 };
export function held(e, root, bones, name, { side = 'r', tilt = 0, size = GUN[name] || .74, turn = 0 } = {}) { const k = e.model(name), s = k.sockets.grip_r, at = k.place()[s.part], g = M.at(at, V.mul(s.at, 1 / 16)); return M.all(root, bones[7 + (side == 'r')], M.move(side == 'r' ? -6 / 16 : 6 / 16, 11.2 / 16, 0), M.pitch(90 + tilt), M.yaw(turn), M.size(size), M.move(-g[0], -g[1], -g[2])); }
/** The space a model takes up. */
export function bound(e, name, gear = {}, only = null) { const k = e.model(name), key = JSON.stringify([gear, only]); k.bounds ??= {}; if (k.bounds[key]) return k.bounds[key]; const at = k.place(gear); let lo = [9e9, 9e9, 9e9], hi = [-9e9, -9e9, -9e9]; for (const b of k.boxes) { if (only && !only.includes(k.parts[b.part].name)) continue; for (const q of b.faces) for (const v of q.v) { const p = M.at(at[b.part], v); for (let i = 0; i < 3; i++) { lo[i] = Math.min(lo[i], p[i]); hi[i] = Math.max(hi[i], p[i]); } } } return k.bounds[key] = [lo, hi]; }
