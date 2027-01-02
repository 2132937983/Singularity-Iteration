// PROJECT BASTION II: vectors, matrices (column by column, as the game has them), curves of motion.
export const V = {
  add: (a, b, k = 1) => [a[0] + b[0] * k, a[1] + b[1] * k, a[2] + b[2] * k], sub: (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]], mul: (a, k) => [a[0] * k, a[1] * k, a[2] * k],
  dot: (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2], len: a => Math.hypot(a[0], a[1], a[2]), mix: (a, b, k) => [a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k],
  cross: (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]], unit: a => { const l = Math.hypot(a[0], a[1], a[2]) || 1; return [a[0] / l, a[1] / l, a[2] / l]; },
};
const R = Math.PI / 180;
export const M = {
  id: () => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1],
  mul(a, b) { const o = new Array(16); for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) o[c * 4 + r] = a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3]; return o; },
  move: (x, y, z) => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, x, y, z, 1], size: (x, y = x, z = x) => [x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0, 0, 0, 0, 1],
  turn(a, x, y, z) { const c = Math.cos(a), s = Math.sin(a), t = 1 - c; return [t * x * x + c, t * x * y + s * z, t * x * z - s * y, 0, t * x * y - s * z, t * y * y + c, t * y * z + s * x, 0, t * x * z + s * y, t * y * z - s * x, t * z * z + c, 0, 0, 0, 0, 1]; },
  yaw: d => M.turn(d * R, 0, 1, 0), pitch: d => M.turn(d * R, 1, 0, 0), roll: d => M.turn(d * R, 0, 0, 1),
  all: (...l) => l.reduce((a, b) => M.mul(a, b)),
  euler: (x, y, z) => M.all(M.yaw(y), M.pitch(x), M.roll(z)),
  about: (p, m) => M.all(M.move(...p), m, M.move(-p[0], -p[1], -p[2])),
  at: (m, p) => [m[0] * p[0] + m[4] * p[1] + m[8] * p[2] + m[12], m[1] * p[0] + m[5] * p[1] + m[9] * p[2] + m[13], m[2] * p[0] + m[6] * p[1] + m[10] * p[2] + m[14]],
  dir: (m, p) => [m[0] * p[0] + m[4] * p[1] + m[8] * p[2], m[1] * p[0] + m[5] * p[1] + m[9] * p[2], m[2] * p[0] + m[6] * p[1] + m[10] * p[2]],
  lens(fov, asp, n, f) { const t = 1 / Math.tan(fov * R / 2); return [t / asp, 0, 0, 0, 0, t, 0, 0, 0, 0, (f + n) / (n - f), -1, 0, 0, 2 * f * n / (n - f), 0]; },
  flat(s, asp, n, f) { return [1 / (s * asp), 0, 0, 0, 0, 1 / s, 0, 0, 0, 0, 2 / (n - f), 0, 0, 0, (f + n) / (n - f), 1]; },
  look(e, a, up = [0, 1, 0]) { const z = V.unit(V.sub(e, a)), x = V.unit(V.cross(up, z)), y = V.cross(z, x); return [x[0], y[0], z[0], 0, x[1], y[1], z[1], 0, x[2], y[2], z[2], 0, -V.dot(x, e), -V.dot(y, e), -V.dot(z, e), 1]; },
  quat(q) { const [x, y, z, w] = q; return [1 - 2 * (y * y + z * z), 2 * (x * y + z * w), 2 * (x * z - y * w), 0, 2 * (x * y - z * w), 1 - 2 * (x * x + z * z), 2 * (y * z + x * w), 0, 2 * (x * z + y * w), 2 * (y * z - x * w), 1 - 2 * (x * x + y * y), 0, 0, 0, 0, 1]; },
  toQuat(m) {
    const l = Math.cbrt(M.det(m)) || 1, a = m.map(v => v / l), t = a[0] + a[5] + a[10]; let s;
    if (t > 0) { s = Math.sqrt(t + 1) * 2; return [(a[6] - a[9]) / s, (a[8] - a[2]) / s, (a[1] - a[4]) / s, s / 4]; }
    if (a[0] > a[5] && a[0] > a[10]) { s = Math.sqrt(1 + a[0] - a[5] - a[10]) * 2; return [s / 4, (a[4] + a[1]) / s, (a[8] + a[2]) / s, (a[6] - a[9]) / s]; }
    if (a[5] > a[10]) { s = Math.sqrt(1 + a[5] - a[0] - a[10]) * 2; return [(a[4] + a[1]) / s, s / 4, (a[9] + a[6]) / s, (a[8] - a[2]) / s]; }
    s = Math.sqrt(1 + a[10] - a[0] - a[5]) * 2; return [(a[8] + a[2]) / s, (a[9] + a[6]) / s, s / 4, (a[1] - a[4]) / s];
  },
  det: m => m[0] * (m[5] * m[10] - m[6] * m[9]) - m[4] * (m[1] * m[10] - m[2] * m[9]) + m[8] * (m[1] * m[6] - m[2] * m[5]),
  /** Half way between two places with an attitude: along the line, by the shortest turn. */
  blend(a, b, k, kt = k) {
    let p = M.toQuat(a), q = M.toQuat(b), d = p[0] * q[0] + p[1] * q[1] + p[2] * q[2] + p[3] * q[3];
    if (d < 0) { q = q.map(v => -v); d = -d; }
    const t = Math.acos(Math.min(1, d)), s = Math.sin(t), u = s < 1e-3 ? 1 - kt : Math.sin((1 - kt) * t) / s, v = s < 1e-3 ? kt : Math.sin(kt * t) / s, r = p.map((c, i) => c * u + q[i] * v), l = Math.hypot(...r);
    const la = Math.cbrt(M.det(a)), lb = Math.cbrt(M.det(b)), g = la + (lb - la) * k, m = M.quat(r.map(c => c / l)).map((c, i) => i < 12 ? c * g : c);
    for (let i = 12; i < 15; i++) m[i] = a[i] + (b[i] - a[i]) * k;
    return m;
  },
};
export const clamp = (x, a = 0, b = 1) => x < a ? a : x > b ? b : x;
export const part = (t, a, b) => clamp((t - a) / (b - a));
export const mix = (a, b, k) => a + (b - a) * k;
/** How things move: what is heavy gathers speed slowly and rings; what the lattice holds goes fast and stops dead. */
export const E = {
  inout: x => { x = clamp(x); return x < .5 ? 4 * x * x * x : 1 - (2 - 2 * x) ** 3 / 2; },
  glide: x => { x = clamp(x); return x * x * x * (x * (x * 6 - 15) + 10); }, soft: x => { x = clamp(x); return x * x * (3 - 2 * x); }, in: x => clamp(x) ** 2.4, out: x => 1 - (1 - clamp(x)) ** 3,
  slam: x => { x = clamp(x); return x * x * (.3 + .7 * x); }, dart: x => { x = clamp(x); return x < .62 ? .94 * (x / .62) ** 1.8 * .86 / .94 * 1.0 : .86 + .14 * (1 - (1 - (x - .62) / .38) ** 3); },
  /** a large mass: pulls away late, overshoots a little, comes back */
  heavy: x => { x = clamp(x); const a = x < .78 ? .5 - .5 * Math.cos(Math.PI * (x / .78) ** 1.15) : 1; return x < .78 ? a * 1.018 : 1 + .018 * Math.exp(-(x - .78) * 16) * Math.cos((x - .78) * 42); },
  clack: x => x >= 1 ? 1 : x <= 0 ? 0 : 1 - Math.exp(-7 * x) * Math.cos(x * 9.5) * (1 - x),
  pulse: (t, at, len) => t < at ? 0 : Math.exp(-(t - at) / len), bump: (x) => { x = clamp(x); return Math.sin(Math.PI * x); },
};
export const hash = (a, b = 0, c = 0) => { let h = Math.imul(a + 374761393, 668265263) ^ Math.imul(b + 1274126177, 2246822519) ^ Math.imul(c + 83492791, 3266489917); h = Math.imul(h ^ h >>> 13, 1274126177); return ((h ^ h >>> 16) >>> 0) / 4294967296; };
