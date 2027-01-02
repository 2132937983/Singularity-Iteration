// PROJECT BASTION II, prototype two: three ways in which the lattice shows itself.
import { Frame } from './gl.js';
import { V, M, E, part, mix, clamp, hash } from './math.js';
import { chamber, ring, at, BODY } from './bases.js';
import { route, steps, way, corners, box, cross, packet } from './lattice.js';
import { tag, word, sight, settle } from './ink.js';

export const BAY = [[-1.4, 0, -1.5], [1.4, 3.45, 1.4]], RACK = [[-1.5, 0, -.3], [1.5, 4, .35]], DOCK = [[-1.1, -.3, -.7], [1.1, 4.6, 1.0]];
export const SUIT = { suit_quantum: '量子 · 白弧', suit_nano: '纳米 · 墨脉', suit_eclipse: '日蚀' };
export const far = (a, b) => Math.max(Math.abs(a[0] - b[0]), Math.abs(a[1] - b[1]), Math.abs(a[2] - b[2]));
/** Where a box lies in the picture. */
export function frameOf(m, lo, hi, spot) { let x0 = 9e9, y0 = 9e9, x1 = -9e9, y1 = -9e9; for (let c = 0; c < 8; c++) { const p = spot(M.at(m, [0, 1, 2].map(i => c >> i & 1 ? hi[i] : lo[i]))); if (!p) return null; x0 = Math.min(x0, p[0]); x1 = Math.max(x1, p[0]); y0 = Math.min(y0, p[1]); y1 = Math.max(y1, p[1]); } return [x0, y0, x1, y1]; }
export const man = (f, e, p, yaw, pose = {}, o = {}) => { f.thing(e, 'player', M.all(M.move(...p), M.yaw(yaw), M.size(BODY)), o); f.round(V.add(p, [0, .9, 0]), .5); };

/** 甲 测绘: a measurement goes through the room once. What it touches says what it is; then the room is as before. */
const survey = { base: chamber, long: 11, at(e, s, t) {
  const f = new Frame(), ink = [], you = [0, .12, .4], T = 1.3, sweep = q => 19 * (.35 * part(q, T, T + 3.6) + .65 * part(q, T, T + 3.6) ** 2), front = sweep(t), out = 1 - part(t, 8.6, 9.6), on = t > T && out > 0;
  const since = p => { if (!on) return 0; const d = far(p, you); let lo = T, hi = T + 3.6; for (let i = 0; i < 18; i++) { const m = (lo + hi) / 2; if (sweep(m) > d) hi = m; else lo = m; } return Math.max(0, t - hi); };
  s.live(f, { podglow: { 4: .5 + .5 * part(t, 5.2, 5.8) * out } }); man(f, e, you, 180);
  if (t > T && t < T + 4.2) f.scans.push({ at: V.add(you, [0, .9, 0]), kind: 1, front, tail: 4.5, power: 1 - part(t, T + 3.2, T + 4) });
  const say = [[4, 1, 'MB-04', '100%', '已就绪'], [2, 1, 'MB-02', '92%', '已就绪'], [3, 1, 'MB-03', '86%', '维护 2 项'], [6, -1, 'MB-06', '100%', '已就绪'], [5, -1, 'MB-05', '64%', '充能中']];
  for (let k = 1; k < 8; k++) { const m = s.bayAt(k), c = M.at(m, [0, 1.6, 0]), d = since(c); corners(f, m, ...BAY, { a: part(d, 0, .15) * out * (k == 4 ? 1 : .8), k: part(d, 0, .45), len: .3, w: 1.8 });
    const q = say.find(x => x[0] == k); if (q && d > .25) ink.push((x, w, h, spot) => tag(x, w, h, spot(M.at(m, [q[1] * 1.4, 3.45, 1.4])), { title: SUIT[['suit_quantum', 'suit_nano', 'suit_quantum', 'suit_eclipse', 'suit_quantum', 'suit_nano', 'suit_eclipse', 'suit_quantum'][k]], sub: q[2], rows: [['耐久', q[3]], ['状态', q[4]]], a: Math.min(part(d, .25, 1.1), out), side: q[1], up: 24 })); }
  for (let i = 0; i < 4; i++) { const m = s.dockAt([45, 135, 225, 315][i]), d = since(M.at(m, [0, 2, 0])); corners(f, m, ...DOCK, { a: part(d, 0, .15) * out * .8, k: part(d, 0, .45), len: .3, w: 1.5 }); if (i == 1) ink.push((x, w, h, spot) => tag(x, w, h, spot(M.at(m, [-1.1, 4.6, 1])), { title: '僚机 二号', sub: 'WG-02 · 停靠', a: Math.min(part(d, .2, .9), out), side: 1, up: 14 })); }
  // the one connection that has to do with what he is about to do
  const b = s.bayAt(4), r = route([[0, .16, -3.1], [0, .16, -6.0]], .2), r2 = route([M.at(b, [0, .2, -1.45]), M.at(b, [0, .03, -2.4]), [0, .03, -12.2], [0, 8.9, -12.2]], .3), g = part(t, 4.2, 5.2);
  way(f, r2, 1 - part(t, 4.2, 5), 1, .8 * out, 1.5); way(f, r, 1 - part(t, 5, 5.3), 1, out, 1.8);
  // where the suit will stand, before it is there
  const p = part(t, 5.6, 6.6); if (p > 0 && out > 0) { const m = M.all(M.move(...you), M.yaw(180), M.size(BODY * 1.02)); f.ghost(e, 'suit_quantum', m, { ink: [1, 1, 1], line: .75 * out * p, only: e.model('suit_quantum').parts.filter((q, i, l) => q.faces.length && (1 - q.mid[1] / 2.2) < p * 1.1).map(q => q.name) }); corners(f, m, [-.62, 0, -.55], [.62, 2.2, .55], { a: out * p, k: p, len: .2, w: 1.6 }); }
  const title = t < T ? ['平时', '数字层不显示'] : t < 4.2 ? ['甲 · 测绘', '一次测量扫过房间，碰到什么，什么才报出自己是谁'] : t < 8.6 ? ['甲 · 测绘', '只连这次任务用得到的线；甲还没来，先画出它会站在哪'] : ['读完就收', '世界回到原样'];
  return { frame: f, ink, title, cam: { eye: [1.9, 2.7, 8.7], at: [-.9, 3.0, -4], fov: 66 } };
} };

/** 乙 晶格视界: the world steps back, what can be worked with steps forward. First person; one looks at a thing and it answers. */
const sightOf = { base: chamber, long: 15, at(e, s, t) {
  const f = new Frame(), ink = [], eye = [0, 1.79, .2], open = E.inout(part(t, 1, 2.1)), shut = E.inout(part(t, 12.9, 13.9)), v = open * (1 - shut);
  const look = [[0, [0, 1.9, -7]], [2.6, [0, 1.9, -7]], [3.4, [0, 1.8, -7]], [6.0, [0, 1.8, -7]], [6.9, [-12.6, 2.1, 3.6]], [8.6, [-12.6, 2.1, 3.6]], [9.6, [-7.6, 12.4, -7.8]], [11.2, [-7.6, 12.4, -7.8]], [12.3, [0, 1.9, -7]], [15, [0, 1.9, -7]]];
  let g = look[0][1]; for (let i = 1; i < look.length; i++) if (t >= look[i - 1][0]) g = V.mix(look[i - 1][1], look[i][1], E.inout(part(t, look[i - 1][0], look[i][0])));
  const go = part(t, 5.1, 5.9); s.live(f, { yoke: { 4: .42 * E.heavy(go) }, podglow: { 4: .5 + .5 * go }, racks: { '270,1': { open: 1, out: [0, .45 * E.heavy(part(t, 7.9, 8.5)), 0] }, '270,0': { open: 1 }, '270,-1': { open: 1 } } });
  f.view = [...eye, v * 30]; f.lineworld = .32 * v; f.through = v > .5;
  const aim = (m, lo, hi, a, o) => { if (a <= 0 || v < .6) return; ink.push((x, w, h, spot) => { const b = frameOf(m, lo, hi, spot); if (!b) return; const k = E.out(part(a, 0, .5)), g = 26 * (1 - k) * h / 720; sight(x, h, [b[0] - g, b[1] - g, b[2] + g, b[3] + g], Math.min(1, a * 3)); tag(x, w, h, [o.side < 0 ? b[0] : b[2], b[1] + (b[3] - b[1]) * .18], { ...o, a }); if (o.pick) { const u = h / 720, X = (b[0] + b[2]) / 2, Y = b[3] + 30 * u; o.pick.forEach((q, i) => { const W = 92 * u, x0 = X + (i - (o.pick.length - 1) / 2) * (W + 8 * u) - W / 2, c = part(a, .5 + i * .12, .9 + i * .1), hot = i == 0 && o.press > 0; x.globalAlpha = c; x.fillStyle = hot ? '#fff' : 'rgba(6,8,10,.8)'; x.fillRect(x0, Y, W, 26 * u); x.strokeStyle = '#fff'; x.lineWidth = 1.2 * u; x.strokeRect(x0, Y, W, 26 * u); x.fillStyle = hot ? '#07090b' : '#fff'; x.font = `600 ${13 * u}px "PingFang SC",sans-serif`; x.textAlign = 'center'; x.textBaseline = 'middle'; x.fillText(q, x0 + W / 2, Y + 13.5 * u); x.textAlign = 'left'; }); x.globalAlpha = 1; } }); };
  const span = (a, b) => Math.min(part(t, a, a + .9), 1 - part(t, b, b + .25));
  aim(s.bayAt(4), [-1.1, .1, -1], [1.1, 2.95, 1], span(2.2, 6.0), { title: SUIT.suit_quantum, sub: 'MB-04', rows: [['耐久', '100%'], ['储能', '40.0M EU'], ['方案', '日常巡逻']], bar: .92, side: 1, pick: ['开始整备', '换方案', '详细'], press: part(t, 4.8, 4.9) });
  aim(s.rackAt(270, 1), [-1.4, 1.5, -.4], [1.4, 2.75, .5], span(6.9, 8.7), { title: '量子光刃', sub: 'WR-02 · 2/3', rows: [['耐久', '97%'], ['归位', '原位']], side: 1, pick: ['取出', '归还'], press: part(t, 7.7, 7.8) });
  aim(s.dockAt(225), [-1, -.1, -.6], [1, 2.9, 1], span(9.5, 11.3), { title: '僚机 三号', sub: 'WG-03', rows: [['状态', '停靠 · 可出击'], ['跟随', '自动']], side: 1, pick: ['出击'], press: 0 });
  if (v > .6) { // where power comes from: along the building, not across it
    for (const k of [2, 3, 4, 5, 6]) { const a = k * 45, r = route([ring(a, 8.9, 0, .05), ring(a, 12.3, 0, .05), ring(a, 12.3, 0, 7.4), ring(a + 22.5, 12.6, 0, 7.4)], .25); way(f, r, 0, 1, .38 * v, 1.1); const q = r.on((t * .28 + k * .2) % 1); cross(f, q, .09, v, 2); }
    ink.push((x, w, h) => { const u = h / 720, a = part(v, .6, 1); x.globalAlpha = a; x.fillStyle = '#fff'; x.fillRect(w / 2 - 1 * u, h / 2 - 1 * u, 2 * u, 2 * u); x.font = `600 ${14 * u}px "PingFang SC",sans-serif`; x.textBaseline = 'alphabetic'; x.fillText(settle('晶格视界', a), 26 * u, 38 * u); x.globalAlpha = a * .62; x.font = `${11 * u}px "SF Mono",Menlo,monospace`; x.fillText(settle('7/8 BAY  6/6 RACK  4/4 WING', a, 2), 26 * u, 56 * u); x.globalAlpha = 1; }); }
  const title = t < 1 ? ['第一人称', '按住原来的圆盘键就会进入；不进入也能照旧右键操作'] : t < 2.4 ? ['乙 · 晶格视界', '世界退后，能操作的东西走到前面'] : t < 6.4 ? ['看着它，它就回答', '状态、方案、能做的事，都在它旁边'] : t < 12.9 ? ['目光移到哪，操作就在哪', '命令照旧由服务器核对权限后执行'] : ['松开就结束', ''];
  return { frame: f, ink, title, cam: { eye, at: g, fov: 72 } };
} };

/** 丙 重构: a thing is taken apart into its cells in one place and put together in another. Only the eclipse can do it; and it can fail, for a reason. */
const rewrite = { base: chamber, long: 12, at(e, s, t) {
  const f = new Frame(), ink = [], from = s.bayAt(3), you = [0, .12, .6], A = M.mul(from, M.all(M.move(0, .45, 0), M.size(BODY))), B = M.all(M.move(...you), M.yaw(-26), M.size(BODY));
  const jam = t > 5.2 && t < 7.0, k = t < 5.2 ? .56 * E.inout(part(t, 1.6, 5.2)) : t < 7 ? .56 : mix(.56, 1, E.inout(part(t, 7, 9.2))), H = 2.6, y = H * k, base = A[13], floor = B[13];
  const busy = t > 1.6 && t < 9.25, suit = e.model('suit_eclipse'), all = v => Object.fromEntries(suit.parts.map(p => [p.name, v])), dig = .5 * part(t, 1.0, 1.6) * (1 - part(t, 9.2, 9.7));
  s.live(f, { gone: { 3: 1 }, podglow: { 3: 1, 4: why0(t) } });
  const slip = {}; if (jam || t >= 7 && t < 7.25) for (const p of suit.parts) { const q = Math.floor(t * 9), h = hash(p.index, q); if (h < .34 * (1 - part(t, 6.4, 7.2))) slip[p.name] = M.move((Math.floor(hash(p.index, q, 2) * 5) - 2) / 8, 0, (Math.floor(hash(p.index, q, 4) * 3) - 1) / 8); }
  if (k < 1) f.thing(e, 'suit_eclipse', A, { fx: all([1, busy ? 62 + base + y : 0, dig, 0]), pose: slip });
  if (k > 0) f.thing(e, 'suit_eclipse', B, { fx: all([1, k >= 1 ? 0 : 12 + floor + y, dig * .6, .3 * E.bump(part(t, 9.2, 9.7))]), pose: slip });
  f.round(V.add(you, [0, 1, 0]), .6 * k);
  f.ghost(e, 'suit_eclipse', B, { line: .5 * part(t, .7, 1.5) * (1 - part(t, 9.2, 9.7)), only: suit.parts.filter(p => p.faces.length && p.mid[1] * BODY > y - .2).map(p => p.name) });
  if (busy || t > 1 && t < 1.6) for (const [m, o] of [[A, base], [B, floor]]) { const a = part(t, 1, 1.5) * (1 - part(t, 9, 9.25)), w = .95 * E.out(part(t, 1, 1.5)); corners(f, M.all(M.move(m[12], o, m[14]), M.yaw(m == A ? 315 : -26)), [-w, y - .01, -w], [w, y + .01, w], { a, len: .35, w: 2 }); box(f, M.all(M.move(m[12], o, m[14]), M.yaw(m == A ? 315 : -26)), [-w, y, -w], [w, y, w], a * .35, 1); }
  // the cells on their way: a layer at a time, straight across
  if (busy) { const cells = s.cellsOf ??= (() => { const l = [], at = suit.place(); for (const b of suit.boxes) for (let i = 0; i < 6; i++) l.push(M.at(at[b.part], b.lo.map((v, c) => mix(v, b.hi[c], hash(b.part, i * 3 + c, b.faces.length + l.length))))); return l; })();
    for (let i = 0; i < cells.length; i++) { const c = cells[i], when = c[1] * BODY / H, rate = .11, q = (k - when) / rate + hash(i, 9) * .3; if (q <= 0 || q >= 1) continue; const a = M.at(A, c), b = M.at(B, c), g = jam ? q + .015 * Math.sin(t * 30 + i * 2) : E.inout(q), mid = V.mix(a, b, g), n = v => Math.round(v * 8) / 8; f.unit([n(mid[0]), mid[1] + E.bump(g) * .12, n(mid[2])], [0, 0, 0, 1], .11, jam ? hash(i, Math.floor(t * 9)) < .3 ? 1 : .1 : .75, .6); } }
  // why it stopped: the neighbour holds the same anchors
  const why = why0(t), N = s.bayAt(4); if (why > 0) { const r = route([M.at(N, [0, .1, 1.5]), [0, .1, -3.4], [0, .1, -1.3]], .3); way(f, r, 0, part(t, 5.3, 5.8), why, 2, 5); corners(f, N, ...BAY, { a: why, k: part(t, 5.3, 5.7), len: .3, w: 2 }); ink.push((x, w, h, spot) => tag(x, w, h, spot(M.at(N, [1.4, 3.45, 1.4])), { title: SUIT.suit_quantum, sub: 'MB-04 · 校准中', rows: [['占用', `0${(1.7 - (t - 5.3)).toFixed(1).slice(0, 3)} s`.replace('0-', '0')]], a: why, side: -1, up: 20 })); }
  ink.push((x, w, h, spot) => { const a = Math.min(part(t, 1.0, 1.8), 1 - part(t, 9.8, 10.2)), stop = why > .1; tag(x, w, h, spot(V.add(you, [-.85, 1.7, .5])), { title: '日蚀 · 重构', sub: stop ? '相位被占用，等待' : t < 9.2 ? '逐层搬移' : '完成', rows: [['已完成', `${Math.round(k * 100)}%`], stop ? ['占用者', 'MB-04', '#ff6a5c'] : ['锚点', '8/8']], bar: k, a, side: -1, up: 26, warn: stop }); });
  const title = t < 1.6 ? ['丙 · 重构', '只有日蚀能这样来：不搬零件，逐层搬晶格'] : t < 5.2 ? ['这边少一层，那边多一层', ''] : t < 7 ? ['卡住是有原因的', '邻位正在校准，占着同一组锚点；零件错开一格，不乱闪'] : t < 9.2 ? ['让开之后接着来', ''] : ['实体，不是投影', ''];
  return { frame: f, ink, title, cam: { eye: [-2.9, 2.3, 6.3], at: [1.0, 1.65, -1.2], fov: 56 } };
} };
const why0 = t => Math.min(part(t, 5.3, 5.7), 1 - part(t, 7.0, 7.3));
export const DIGITAL = { survey, sight: sightOf, rewrite };
