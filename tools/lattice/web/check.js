// PROJECT BASTION II: looks at a film without drawing it: numbers that are none, parts and units that jump, units in a body or in a wall, a camera in a wall.
import { V, M } from './math.js';
import { Model } from './model.js';
const inv = a => { const k = [0, 1, 2].map(c => a[c * 4] ** 2 + a[c * 4 + 1] ** 2 + a[c * 4 + 2] ** 2), t = [a[12], a[13], a[14]]; return k.some(v => v < 1e-9) ? null : p => { const d = V.sub(p, t); return [0, 1, 2].map(c => (d[0] * a[c * 4] + d[1] * a[c * 4 + 1] + d[2] * a[c * 4 + 2]) / k[c]); }; };
/** All boxes of a list of placed models, in cells of one block. */
const key = (x, y, z) => (y + 256) * 4194304 + (z + 1024) * 2048 + x + 1024;
export function hash(list) { const grid = new Map(); for (const { k, at, name, skip } of list) for (const b of k.boxes) { if (b.glass || skip?.(k.parts[b.part].name)) continue; const a = at[b.part], f = inv(a); if (!f) continue; let l = [9e9, 9e9, 9e9], h = [-9e9, -9e9, -9e9]; for (let c = 0; c < 8; c++) { const p = M.at(a, [0, 1, 2].map(i => c >> i & 1 ? b.hi[i] : b.lo[i])); for (let i = 0; i < 3; i++) { l[i] = Math.min(l[i], p[i]); h[i] = Math.max(h[i], p[i]); } }
  const e = { b, f, name, part: k.parts[b.part].name }; for (let x = Math.floor(l[0]); x <= h[0]; x++) for (let y = Math.floor(l[1]); y <= h[1]; y++) for (let z = Math.floor(l[2]); z <= h[2]; z++) { const q = key(x, y, z); (grid.get(q) || grid.set(q, []).get(q)).push(e); } }
  return p => { for (const e of grid.get(key(Math.floor(p[0]), Math.floor(p[1]), Math.floor(p[2]))) || []) { const q = e.f(p), b = e.b; if (q[0] > b.lo[0] && q[0] < b.hi[0] && q[1] > b.lo[1] && q[1] < b.hi[1] && q[2] > b.lo[2] && q[2] < b.hi[2] && Model.inside(b, q)) return e.name + '/' + e.part; } return null; }; }
/** What stands for ever in a place. */
export const solid = (e, s) => s.stands ??= hash(s.items.map(it => { const k = e.model(it.model); return { k, name: it.model, at: k.place(it.gear || {}, it.pose || {}).map(a => M.mul(it.m, a)) }; }));
export function check(e, s, film, o = {}) {
  const wall = solid(e, s), block = p => s.at(...p.map(Math.floor)) ? 'block' : null;
  const fps = o.fps || 30, n = Math.round((o.to || film.long) * fps), out = { film: o.film, frames: n, nan: [], jump: [], orphan: [], inBody: [], inWall: [], camera: [] }, add = (l, t, w) => { const q = l.find(x => x.w == w && t - x.to < .25); q ? (q.to = t, q.n++) : l.push({ w, from: t, to: t, n: 1 }); };
  let a1 = null, a2 = null, u1 = null; const top = new Map();
  for (let i = 0; i < n; i++) { const t = i / fps; s.full && s.full.forEach((v, j) => s.level[j] = v); const q = film.at(e, s, t, o), f = q.frame, cam = q.cam, now = new Map(), many = new Map();
    for (const c of [cam.eye, cam.at]) if (c.some(v => !isFinite(v))) add(out.nan, t, 'camera'); if (f.units.some(v => !isFinite(v))) add(out.nan, t, 'units'); if (f.line.some(l => [...l[0], ...l[1]].some(v => !isFinite(v)))) add(out.nan, t, 'lines');
    for (const T of f.things) { const c = many.get(T.k.name) || 0; many.set(T.k.name, c + 1); T.k.parts.forEach((p, j) => { if (!p.faces.length) return; const m = M.at(T.at[j], p.mid); if (m.some(v => !isFinite(v))) add(out.nan, t, T.k.name + '/' + p.name); now.set(`${T.k.name}#${c}/${p.name}`, m); }); }
    const same = k => a2 && a1.many.get(k) == many.get(k) && a2.many.get(k) == many.get(k);
    if (a2) for (const [k, p] of now) { if (!same(k.split('#')[0])) continue; const x = a1.now.get(k), y = a2.now.get(k); if (!x || !y) continue; const d = Math.hypot(p[0] - 2 * x[0] + y[0], p[1] - 2 * x[1] + y[1], p[2] - 2 * x[2] + y[2]); if (d > (o.jolt || .3) && d > (top.get(k)?.d || 0)) top.set(k, { d, t }); }
    a2 = a1; a1 = { now, many }; const U = []; for (let j = 0; j < f.units.length; j += 10) U.push([f.units[j], f.units[j + 1], f.units[j + 2]]);
    if (u1 && U.length && u1.length) { const g = new Map(), key = p => p.map(v => Math.floor(v / 1.2)).join(); for (const p of u1) { const k = key(p); (g.get(k) || g.set(k, []).get(k)).push(p); } let lost = 0; for (const p of U) { let ok = false; const c = p.map(v => Math.floor(v / 1.2)); for (let d = 0; d < 27 && !ok; d++) for (const q of g.get([c[0] + d % 3 - 1, c[1] + (d / 3 | 0) % 3 - 1, c[2] + (d / 9 | 0) - 1].join()) || []) if (V.len(V.sub(p, q)) < 1.2) { ok = true; break; } if (!ok) lost++; } if (lost) out.orphan.push([+t.toFixed(2), lost]); }
    u1 = U; if (i % 2 == 0) { const bodies = f.things.filter(T => T.o.bones || /^suit_|^player/.test(T.k.name)), set = f.things.filter(T => !bodies.includes(T)), near = l => l.map(T => { const d = T.o.drop && new Set(T.o.drop), y = T.o.only && new Set(T.o.only); return { k: T.k, at: T.at, name: T.k.name, skip: z => d?.has(z) || y && !y.has(z) || (T.o.fx?.[z]?.[1] || 0) == 1.01 }; });
      if (U.length) { const B = hash(near(bodies)), R = hash(near(set)); for (const p of U) { const b = B(p); if (b) add(out.inBody, t, b); const w = R(p) || wall(p) || block(p); if (w) add(out.inWall, t, w); } }
      const c = block(cam.eye) || wall(cam.eye); if (c) add(out.camera, t, c); } }
  out.jump = [...top].sort((a, b) => b[1].d - a[1].d).slice(0, 8).map(([k, v]) => `${k} ${v.d.toFixed(2)} @${v.t.toFixed(2)}`);
  for (const k of ['nan', 'inBody', 'inWall', 'camera']) out[k] = out[k].sort((a, b) => b.n - a.n).slice(0, 10).map(x => `${x.w} ${x.from.toFixed(2)}-${x.to.toFixed(2)} x${x.n}`); if (out.orphan.length > 12) out.orphan = [...out.orphan.slice(0, 12), `+${out.orphan.length - 12}`]; return out;
}
