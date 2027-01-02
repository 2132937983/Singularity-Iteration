// PROJECT BASTION II: the lattice as it is seen, and the units that work in it.
// Reading a phase is seeing, writing a phase is moving: a frame of eight corners is both the mark on a thing and the hold on it.
import { V, M, E, clamp, hash, mix, part } from './math.js';

/** A way of straight pieces along the lattice, its corners rounded. at(d): place after d blocks. */
export function route(pts, r = .35) {
  const seg = []; let len = 0; const put = (a, b, c) => { const l = c ? arc(a, b, c) : V.len(V.sub(b, a)); if (l > 1e-5) { seg.push({ a, b, c, l, s: len }); len += l; } };
  const arc = (a, b, c) => { let l = 0, p = a; for (let i = 1; i <= 6; i++) { const q = bez(a, c, b, i / 6); l += V.len(V.sub(q, p)); p = q; } return l; };
  let from = pts[0]; for (let i = 1; i < pts.length; i++) { if (i == pts.length - 1) { put(from, pts[i]); break; } const A = V.sub(pts[i], pts[i - 1]), B = V.sub(pts[i + 1], pts[i]), k = Math.min(r, V.len(A) * .5, V.len(B) * .5), p = V.add(pts[i], V.unit(A), -k), q = V.add(pts[i], V.unit(B), k); put(from, p); put(p, q, pts[i]); from = q; }
  return { len, pts, at(d) { d = clamp(d, 0, len); let g = seg[0]; for (const q of seg) if (d >= q.s) g = q; const t = clamp((d - g.s) / g.l); return g.c ? bez(g.a, g.c, g.b, t) : V.mix(g.a, g.b, t); }, on(k) { return this.at(k * len); } };
}
const bez = (a, c, b, t) => V.mix(V.mix(a, c, t), V.mix(c, b, t), t);
/** From a to b along the axes of the building: first up, then over, then down. order: which axis first. */
export function steps(a, b, order = 'yxz', high = null) { const o = { x: 0, y: 1, z: 2 }, out = [a]; let p = a.slice(); if (high != null) { p = [p[0], high, p[2]]; out.push(p); } for (const c of order) { if (high != null && c == 'y') continue; if (Math.abs(p[o[c]] - b[o[c]]) < .02) continue; p = p.slice(); p[o[c]] = b[o[c]]; out.push(p); } if (high != null) out.push(b); return out; }
/** The way drawn: it grows from its start; what has been done goes out. */
export function way(f, r, from, to, al = .8, w = 1.3, dash = 0) { const n = Math.max(2, Math.ceil((to - from) * r.len / .25)); if (to <= from || al <= 0) return; let p = r.on(from); for (let i = 1; i <= n; i++) { const q = r.on(mix(from, to, i / n)); f.seg(p, q, al, w, 1, dash); p = q; } }

/** The eight corners of a box (in the space m). k 0..1: they close from outside; len: how long the arms are. */
export function corners(f, m, lo, hi, { a = 1, k = 1, len = .22, w = 1.6, wide = .5, grey = 1 } = {}) {
  if (a <= 0) return; const o = (1 - E.out(k)) * wide, L = V.add(lo, [-o, -o, -o]), H = V.add(hi, [o, o, o]);
  for (let c = 0; c < 8; c++) { const p = [0, 1, 2].map(i => c >> i & 1 ? H[i] : L[i]), P = M.at(m, p); for (let i = 0; i < 3; i++) { const q = p.slice(), l = Math.min(len, (H[i] - L[i]) * .4); q[i] += c >> i & 1 ? -l : l; f.seg(P, M.at(m, q), a, w, grey); } }
}
/** The whole box, thin: what a thing will take up. */
export function box(f, m, lo, hi, a = .4, w = 1, dash = 0) { for (let i = 0; i < 3; i++) for (let c = 0; c < 4; c++) { const u = (i + 1) % 3, v = (i + 2) % 3, p = []; p[u] = c & 1 ? hi[u] : lo[u]; p[v] = c & 2 ? hi[v] : lo[v]; const q = p.slice(); p[i] = lo[i]; q[i] = hi[i]; f.seg(M.at(m, p), M.at(m, q), a, w, 1, dash); } }
/** Axes of a place: three short strokes. */
export function cross(f, p, l = .12, a = 1, w = 1.4) { for (let i = 0; i < 3; i++) { const q = [0, 0, 0]; q[i] = l; f.seg(V.sub(p, q), V.add(p, q), a, w); } }

export const CELL = .1, UNIT = .088;
/** n x n x n units in one packet, travelling as one. loose: how far apart they are. */
export function packet(f, p, { n = 2, loose = 0, q = [0, 0, 0, 1], white = 0, core = 1, s = UNIT, m = null } = {}) { const g = CELL * (1 + loose), h = (n - 1) / 2; for (let i = 0; i < n ** 3; i++) { const c = [(i % n - h) * g, ((i / n | 0) % n - h) * g, ((i / n / n | 0) - h) * g]; f.unit(m ? M.at(m, c) : V.add(p, c), q, s, white, core); } }
/** The seven places of a corner: one in the corner, two along each edge. They are the same lines as in corners(). */
export const LOCK = [[0, 0, 0], [1, 0, 0], [2, 0, 0], [0, 1, 0], [0, 2, 0], [0, 0, 1], [0, 0, 2]];
export const cornerOf = (c, lo, hi, out = CELL * .6) => [0, 1, 2].map(i => c >> i & 1 ? hi[i] + out : lo[i] - out);
/** Units that hold a box by its corners. k(c, i) 0..1: has this unit come home; from(c): where it comes from, in the world; way(c): a route for it. */
export function hold(f, m, lo, hi, { k = () => 1, ways = null, core = 1, white = 0, only = null, arm = 2 } = {}) {
  const q = M.toQuat(m);
  for (let c = 0; c < 8; c++) { if (only && !only.includes(c)) continue; const o = cornerOf(c, lo, hi), d = [0, 1, 2].map(i => c >> i & 1 ? -1 : 1);
    LOCK.forEach((l, i) => { if (Math.max(...l) > arm) return; const home = M.at(m, [0, 1, 2].map(a => o[a] + d[a] * l[a] * CELL)), t = clamp(k(c, i)); if (t <= 0 && !ways) return; if (t >= 1 || !ways) { f.unit(home, q, UNIT, white, core); return; }
      const r = ways(c, i, home); if (!r) return; const p = r.on(E.glide(t)); f.unit(p, t > .8 ? M.blend ? q : q : [0, 0, 0, 1], UNIT, white, core); }); }
}

const mid = l => V.mul(l.reduce((a, b) => V.add(a, b), [0, 0, 0]), 1 / l.length);
const CUBE = n => { const k = Math.ceil(Math.cbrt(n) - 1e-6), h = (k - 1) / 2; return Array.from({ length: n }, (_, i) => [(i % k - h) * CELL, ((i / k | 0) % k - h) * CELL, ((i / k / k | 0) - h) * CELL]); };
/** A group with one task: its units leave their places A, close up into one block, go the way r together, and spread into their places B. k 0..1: how far the task is. The last ones lag behind: that is their weight. */
export function troop(f, A, B, r, k, { lag = .16, q1 = [0, 0, 0, 1], core = 1, white = 0, ease = E.glide, peel = .22, s = UNIT } = {}) {
  const n = A.length, a = mid(A), b = mid(B), c = CUBE(n);
  for (let i = 0; i < n; i++) { const t = clamp(k * (1 + lag) - lag * i / n); if (t <= 0) { f.unit(A[i], [0, 0, 0, 1], s, white, .25); continue; } if (t >= 1) { f.unit(B[i], q1, s, white, core); continue; }
    const u = ease(t), g = E.soft(part(t, 0, peel)), h = E.soft(part(t, 1 - peel, 1)), off = V.mix(V.mix(V.sub(A[i], a), c[i], g), V.sub(B[i], b), h); f.unit(V.add(r.on(u), off), h > .5 ? q1 : [0, 0, 0, 1], s, white, core); }
}
export { mid };
