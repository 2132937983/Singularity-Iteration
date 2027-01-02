// PROJECT BASTION II: reads the same bytes as the game (ArmsModel), and finds the edges that mean something.
import { V, M, clamp } from './math.js';
export const BONES = [['pelvis', -1, 0, 12, 0], ['chest', 0, 0, 13, 0], ['head', 1, 0, 24, 0], ['shoulder_l', 1, 2, 22, 0], ['shoulder_r', 1, -2, 22, 0], ['upperarm_l', 3, 5, 22, 0], ['upperarm_r', 4, -5, 22, 0], ['forearm_l', 5, 6, 18, 0], ['forearm_r', 6, -6, 18, 0], ['hand_l', 7, 6, 12.75, 0], ['hand_r', 8, -6, 12.75, 0],
  ['hip_l', 0, 2, 12, 0], ['hip_r', 0, -2, 12, 0], ['thigh_l', 0, 2, 12, 0], ['thigh_r', 0, -2, 12, 0], ['shin_l', 13, 2, 6, 0], ['shin_r', 14, -2, 6, 0], ['foot_l', 15, 2, 1.5, 0], ['foot_r', 16, -2, 1.5, 0]];
const BONE = Object.fromEntries(BONES.map((b, i) => [b[0], i]));
export const GEARS = 'SPIN SPEED WORK LOAD USE DRAW KICK SNAP HEAT OPEN WIDE MODE ENERGY AIM READY SWING CROSS TIME SHUT LOCK FLIGHT POWER FACE FOLD'.split(' ');
const ease = (k, x, b) => { if (b) x = clamp(x); switch (k) { case 1: x = clamp(x); return x * x * x * (x * (x * 6 - 15) + 10); case 2: return x >= 1 ? 1 : x <= 0 ? 0 : 1 - Math.exp(-7 * x) * Math.cos(x * 9.5) * (1 - x); case 3: return 1 - (1 - x) ** 3; case 4: return Math.sin(x * 2 * Math.PI); case 5: return x * x * (.3 + .7 * x); default: return x; } };

/** {bone: [pitch yaw roll]}, root: [x y z] in pixels; the bones of a body, in blocks. */
export function body(o = {}) {
  const out = [];
  BONES.forEach(([n, p, x, y, z], i) => {
    let m = p < 0 ? (o.root ? M.move(o.root[0] / 16, o.root[1] / 16, o.root[2] / 16) : M.id()) : out[p];
    if (o[n]) m = M.mul(m, M.about([x / 16, y / 16, z / 16], M.euler(...o[n])));
    out.push(m);
  });
  return out;
}

const FLOOR = /^(floor|no\d|track|grate|drum|lift)/, CLOTH = /^player/, GEAR = /^(suit|electric|plasma|laser|quantum|nano|drill|wrench|hand|scanner|meter|air|launch|tactical|shield|bow)/;

export class Model {
  constructor(name, bytes, open, sheet, W, H, pixel) {
    const d = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength), dec = new TextDecoder(); let o = 4;
    const u8 = () => d.getUint8(o++), i8 = () => d.getInt8(o++), u16 = () => (o += 2, d.getUint16(o - 2)), i16 = () => (o += 2, d.getInt16(o - 2)), f = () => (o += 4, d.getFloat32(o - 4)), s = () => { const n = u16(); o += n; return dec.decode(bytes.subarray(o - n, o)); };
    this.name = name; s(); const w = u16(), h = u16(), n = u16(), raw = [];
    for (let i = 0; i < n; i++) {
      const p = { index: i, name: s(), bone: s(), kind: s(), parent: i16(), level: u8(), pivot: [f(), f(), f()], drives: [], faces: [] };
      for (let k = u8(); k > 0; k--) p.drives.push({ ch: u8(), how: u8(), ax: [f(), f(), f()], am: f(), lo: f(), hi: f(), ease: u8() });
      for (let k = u16(); k > 0; k--) {
        const q = { flags: i8(), block: u8(), n: V.unit([i8(), i8(), i8()]), v: [], uv: [] };
        for (let c = 0; c < 4; c++) { q.v.push([i16() / 256, i16() / 256, i16() / 256]); q.uv.push([(sheet.x + i16() / 16) / W, (sheet.y + i16() / 16) / H]); }
        p.faces.push(q);
      }
      raw.push(p);
    }
    this.sockets = {}; for (let k = u16(); k > 0; k--) this.sockets[s()] = { part: u16(), at: [f(), f(), f()], q: [f(), f(), f(), f()] };
    this.data = {}; for (let k = u16(); k > 0; k--) { const key = s(), a = []; for (let c = u16(); c > 0; c--) a.push(f()); this.data[key] = a; }
    const g = (this.data.size ? this.data.size[0] : 1) / 16;      // everything in blocks from here on
    let c = 0;
    for (const p of raw) {
      p.pivot = V.mul(p.pivot, g); p.b = BONE[p.bone] ?? -1;
      let lo = [9e9, 9e9, 9e9], hi = [-9e9, -9e9, -9e9];
      for (const q of p.faces) { q.v = q.v.map(v => V.mul(v, g)); q.open = open.length ? [0, 1, 2, 3].map(() => open[c++] / 255) : [1, 1, 1, 1]; q.mean = pixel(q.uv); for (const v of q.v) for (let a = 0; a < 3; a++) { lo[a] = Math.min(lo[a], v[a]); hi[a] = Math.max(hi[a], v[a]); } }
      p.lo = lo; p.hi = hi; p.mid = p.faces.length ? V.mix(lo, hi, .5) : p.pivot;
      for (const r of p.drives) if (r.how == 1) r.am *= g;
    }
    this.parts = raw; this.by = Object.fromEntries(raw.map(p => [p.name, p]));
    this.mat = FLOOR.test(name) ? 1 : CLOTH.test(name) ? 3 : GEAR.test(name) ? 4 : 0;
    this.boxes = this.box(); this.edges = this.edge();
  }

  /** The solid pieces: each the space behind its faces. */
  box() {
    const out = [];
    for (const p of this.parts) {
      const by = {};
      for (const q of p.faces) (by[q.block] ??= []).push(q);
      for (const l of Object.values(by)) {
        const lo = [9e9, 9e9, 9e9], hi = [-9e9, -9e9, -9e9], planes = []; let tone = 0, area = 0, glow = 0;
        for (const q of l) { planes.push([...q.n, Math.max(...q.v.map(v => V.dot(v, q.n)))]); const a = V.len(V.cross(V.sub(q.v[1], q.v[0]), V.sub(q.v[3], q.v[0]))) + 1e-6; area += a; tone += q.mean * a; if (q.flags & 1) glow = 1; for (const v of q.v) for (let i = 0; i < 3; i++) { lo[i] = Math.min(lo[i], v[i]); hi[i] = Math.max(hi[i], v[i]); } }
        out.push({ part: p.index, lo, hi, planes, tone: tone / area, glow, glass: p.kind == 'glass', faces: l });
      }
    }
    return out;
  }

  static inside(b, x, y, z) {
    if (x < b.lo[0] || y < b.lo[1] || z < b.lo[2] || x > b.hi[0] || y > b.hi[1] || z > b.hi[2]) return false;
    for (const p of b.planes) if (p[0] * x + p[1] * y + p[2] * z > p[3]) return false;
    return true;
  }

  /** The lines a draughtsman would draw: where the whole thing turns a corner, not where two of its pieces meet. Weight 1: it also turns when one looks from further away. */
  edge() {
    const out = [], seen = new Set(), all = this.boxes.filter(b => !b.glass), solid = (x, y, z) => { for (const b of all) if (Model.inside(b, x, y, z)) return 1; return 0; };
    for (const b of all) for (const q of b.faces) for (let i = 0; i < 4; i++) {
      const a = q.v[i], c = q.v[(i + 1) % 4], l = V.len(V.sub(c, a)); if (l < .045) continue;
      const key = [a, c].map(v => v.map(x => Math.round(x * 256)).join()).sort().join('|') + b.part; if (seen.has(key)) continue; seen.add(key);
      const e = V.unit(V.sub(c, a)), s = V.cross(q.n, e);
      const turns = r => { let n = 0; for (const t of [.2, .5, .8]) { const m = V.mix(a, c, t); let k = 0, d = []; for (const u of [-1, 1]) for (const w of [-1, 1]) { const p = V.add(V.add(m, q.n, u * r), s, w * r), y = solid(...p); k += y; d.push(y); } if (k == 1 || k == 3 || k == 2 && d[0] == d[3]) n++; } return n; };
      if (turns(.006) < 2) continue;
      out.push({ part: b.part, a, b: c, w: (turns(.11) >= 2 ? 1 : .35) * clamp(l / .35, .3, 1) });
    }
    return out;
  }

  /** Every component, out of its own space into that of the thing. ch: gears by name; pose: {part: matrix, in front of its drives}; bones: body(). own: gears of one component. */
  place(ch = {}, pose = {}, bones = null, own = null, lift = null) {
    const out = [];
    for (const p of this.parts) {
      let m = null;
      for (const d of p.drives) {
        const n = GEARS[d.ch], x = own?.[p.name]?.[n] ?? ch[n] ?? 0, a = d.am * ease(d.ease, d.lo == d.hi ? x : (x - d.lo) / (d.hi - d.lo), d.lo != d.hi);
        if (!a) continue;
        const t = d.how == 1 ? M.move(d.ax[0] * a, d.ax[1] * a, d.ax[2] * a) : M.about(p.pivot, d.how == 0 ? M.turn(a, ...d.ax) : M.size(1 + a * d.ax[0], 1 + a * d.ax[1], 1 + a * d.ax[2]));
        m = m ? M.mul(m, t) : t;
      }
      if (pose[p.name]) m = m ? M.mul(pose[p.name], m) : pose[p.name];
      const base = p.parent >= 0 ? out[p.parent] : bones && p.b >= 0 ? bones[p.b] : null;
      const q = base ? m ? M.mul(base, m) : base : m || M.id(); out.push(lift && lift[p.name] ? M.mul(lift[p.name], q) : q); // lift: after everything, in the space of the whole
    }
    return out;
  }
}
