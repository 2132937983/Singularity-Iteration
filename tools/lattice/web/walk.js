// PROJECT BASTION II: the same program in a browser. Walk through the four bases, or play any film and stand where you like.
import { Engine, draw, spot, Frame } from './gl.js';
import { V, M, E, part, mix, clamp } from './math.js';
import { chamber, deep, skybow, wafer, ring, at, BODY } from './bases.js';
import { overlay, tag, sight } from './ink.js';
import { corners } from './lattice.js';
import { person, pose, walk as stride, stand } from './actor.js';
import { body } from './model.js';
import { hash, solid } from './check.js';
import { frameOf, SUIT, BAY, RACK, DOCK } from './f_digital.js';
import { FILMS } from './films.js';
const $ = i => document.getElementById(i), gl = $('gl'), ink = $('ink'), x = ink.getContext('2d'), made = {}, still = matchMedia('(prefers-reduced-motion: reduce)');
const Z8 = [-22, -14, -6, 2].map(z => z + 4), SU = ['suit_quantum', 'suit_nano', 'suit_eclipse'], GUNS = { electric_rifle: '电磁步枪', quantum_saber: '量子光刃', plasma_gun: '等离子枪', nano_saber: '纳米剑', laser: '采矿激光', drill: '钻头', wrench: '扳手' };
const RA = [['electric_rifle', 'quantum_saber', 'plasma_gun'], ['plasma_gun', 'nano_saber', 'laser'], ['drill', 'wrench', 'electric_rifle']];
const suitSpot = (id, m, suit, n) => ({ id, kind: 'bay', m, lo: BAY[0], hi: BAY[1], title: SUIT[suit], sub: `MB-${String(n).padStart(2, '0')}`, rows: [['耐久', `${100 - (n * 7) % 23}%`], ['状态', '已就绪']], verb: ['整备', '放回'] });
const rackSpot = (id, m, guns, n) => ({ id, kind: 'rack', m, lo: RACK[0], hi: RACK[1], title: '武器架', sub: `WR-${String(n).padStart(2, '0')}`, rows: guns.map((g, i) => [`${i + 1} 层`, GUNS[g]]), verb: ['推出', '收回'] });
const dockSpot = (id, m, n) => ({ id, kind: 'dock', m, lo: DOCK[0], hi: DOCK[1], title: `僚机 ${n} 号`, sub: `WG-${String(n).padStart(2, '0')}`, rows: [['状态', '停靠'], ['跟随', '自动']], verb: ['解除停靠', '召回'] });
const wing = (m, k, t) => k > .001 ? { hold: 1 - part(k, 0, .3), glow: .4 + .6 * k, off: M.mul(m, M.all(M.move(0, .05 + .9 * E.inout(part(k, .2, 1)) + (still.matches ? 0 : .06 * Math.sin(t * 2)) * k, .28 + 2.4 * E.inout(part(k, .25, 1))), M.pitch(8 * k), M.size(BODY))), gear: { SHUT: .8 * k, POWER: k } } : {};
/** start: where one comes in; near: what opens by itself; acts: what a button does; live: the state that the place is drawn from. */
const PLACES = {
  chamber: { name: '枪膛', base: chamber, start: [0, .1, 25, 180], say: '一座基地就是一支枪：弹仓会转，竖井是枪管，天门是枪口', gate: 13.4,
    acts: [['turn', '弹仓转一格', '弹仓转一格', v => v + 1], ['sky', '打开天门', '关上天门']], rate: { turn: .7, sky: .26 },
    list: (s, v) => [...[1, 2, 3, 4, 5, 6, 7].map(k => suitSpot('b' + k, s.bayAt(k, v.turn2), [null, 'suit_nano', 'suit_quantum', 'suit_eclipse', 'suit_quantum', 'suit_nano', 'suit_eclipse', 'suit_quantum'][k], k)), ...[90, 270].flatMap((a, i) => [-1, 0, 1].map((u, j) => rackSpot(`r${a},${u}`, s.rackAt(a, u), [RA[0], RA[2], RA[1]][(u + 1 + i) % 3], i * 3 + j + 1))), ...[45, 135, 225, 315].map((a, i) => dockSpot('d' + i, s.dockAt(a), i + 1))],
    live: (s, f, v, g, near, t) => { const o = {}; for (const a of [90, 270]) for (const u of [-1, 0, 1]) { const k = g(`r${a},${u}`); o[`${a},${u}`] = { open: near(`r${a},${u}`), out: [k, k, k].map((q, i) => .45 * E.heavy(part(q, i * .2, .6 + i * .2))) }; }
      s.live(f, { turn: v.turn2, gate: v.gate, sky: v.sky, racks: o, docks: [45, 135, 225, 315].map((a, i) => wing(s.dockAt(a), g('d' + i), t)), yoke: Object.fromEntries([1, 2, 3, 4, 5, 6, 7].map(k => [k, .42 * E.heavy(g('b' + k))])), podglow: Object.fromEntries([1, 2, 3, 4, 5, 6, 7].map(k => [k, .5 + .5 * near('b' + k)])) }); f.exp = mix(1, .74, E.soft(v.sky)); } },
  deep: { name: '岩心', base: deep, start: [3, .1, 27, 180], say: '山里凿出来的大厅：拱架承重，行车吊重物，竖井出击', gate: 15,
    acts: [['crane', '开动行车', '行车停下'], ['lift', '升起平台', '降下平台']], rate: { crane: 1, lift: .3 }, init: { ride: 0 },
    list: s => { const l = []; let i = 0; for (const z of Z8) for (const o of [-1.7, 1.7]) { i++; l.push(suitSpot('b' + i, at([-13.4, .02, z + o], 90), SU[i % 3], i), rackSpot('r' + i, s.rackOf ? s.rackOf(z, o) : at([14.2, .02, z + o], -90), RA[i % 3], i)); } [-18, -10, -2, 6].forEach((z, j) => l.push(dockSpot('d' + j, at([-14.1, 7.4, z], 90), j + 1))); return l; },
    live: (s, f, v, g, near, t, dt) => { v.ride += dt * 1.9 * E.soft(v.crane); const q = ((v.ride + 9) % 56 + 56) % 56, z = 9 - (q < 28 ? q : 56 - q); const ids = [1, 2, 3, 4, 5, 6, 7, 8];
      s.live(f, { gate: v.gate, crane: z, lift: mix(-3.9, .08, E.heavy(v.lift)), open: Object.fromEntries(ids.map(i => ['' + i, Math.max(near('b' + i), g('b' + i))])), racks: Object.fromEntries(ids.map(i => [i, { out: [0, 1, 2].map(j => .45 * E.heavy(part(g('r' + i), j * .2, .6 + j * .2))) }])), docks: [0, 1, 2, 3].map(i => wing(at([-14.1, 7.4, [-18, -10, -2, 6][i]], 90), g('d' + i), t)) }); } },
  skybow: { name: '天弓', base: skybow, start: [9.4, .1, 30.5, 186], say: '飞在云上的机库：十道肋拱没有一根柱子，屋顶从脊线让开',
    acts: [['roof', '打开屋顶', '合上屋顶']], rate: { roof: .22 },
    list: s => [...[0, 1, 2, 4, 5, 6].map((k, i) => suitSpot('b' + k, at(V.add(ring(k * 45 + 45, 5.1, 0, .48), [0, 0, s.centre[1]]), k * 45 + 225), SU[k % 3], i + 1)), ...[-1, 1].flatMap((u, i) => [13, 17, 21].map((z, j) => rackSpot(`r${u},${z}`, at([u * 20.9, .05, z], -u * 90), RA[(z / 4 | 0) % 3], i * 3 + j + 1))), ...Array.from({ length: 10 }, (_, i) => dockSpot('d' + i, s.dockAt(i), i + 1))],
    live: (s, f, v, g, near, t) => s.live(f, { roof: v.roof, docks: Array.from({ length: 10 }, (_, i) => wing(s.dockAt(i), g('d' + i), t)), yoke: Object.fromEntries([0, 1, 2, 4, 5, 6].map(k => [k, .42 * E.heavy(g('b' + k))])) }) },
  wafer: { name: '晶圆', base: wafer, start: [3.9, .1, 18.6, 189], say: '天花就是灯，货在头顶走，地面只留给人',
    acts: [['stop', '运载车停下', '运载车开动'], ['all', '玻璃门全开', '玻璃门全关']], rate: { stop: .8, all: .8 }, init: { ride: 0 },
    list: s => [...[-1, 1].flatMap((u, a) => [-6, -2, 2, 6].map((z, b) => suitSpot('b' + (a * 4 + b + 1), at([u * 5.3, .03, z], -u * 90), ['suit_quantum', 'suit_eclipse', 'suit_quantum', 'suit_nano'][(a * 4 + b + 1) % 4], a * 4 + b + 1))), ...[-12, -8, 8, 12].map((X, i) => rackSpot('r' + X, at([X, .03, 21.5], 180), RA[Math.abs(X / 4) % 3], i + 1))],
    live: (s, f, v, g, near, t, dt) => { v.ride += dt * 2.6 * (1 - E.soft(v.stop)); s.live(f, { ride: v.ride, open: Object.fromEntries([1, 2, 3, 4, 5, 6, 7, 8].map(i => [i, Math.max(E.heavy(v.all), E.heavy(Math.max(near('b' + i), g('b' + i))))])) }); } },
};
const SHOW = [['旗舰场景', [['flag', '十三步：从待机到出击再恢复', 54.9]]], ['四座基地', [['tour_chamber', '枪膛', 15], ['tour_deep', '岩心', 16], ['tour_sky', '天弓', 16], ['tour_wafer', '晶圆', 15]]], ['数字视觉', [['survey', '甲 测绘', 11], ['sight', '乙 晶格视界', 15], ['rewrite', '丙 重构', 12]]], ['微型集群', [['lock', '甲 角锁', 9.5], ['roll', '乙 滚木', 11], ['build', '丙 拼装', 12.5]]], ['着装', [['quantum', '量子：立体爆炸图合上', 7.4], ['nano', '纳米：走进去，机械咬合', 6.6], ['eclipse', '日蚀：环从脚走到头', 6.2]]]];
const LONG = Object.fromEntries(SHOW.flatMap(g => g[1].map(f => [f[0], f[2]])));
let e, mode = 'walk', place = 'chamber', film = 'flag', T = 0, play = true, speed = 1, view = '', free = null, man = null, V3 = false, lat = 0, latOn = false, pick = null, pickT = 0, scale = 1, slow = 0, quick = 0, near = 0, dynT = 0, dyn = null, busy = true, S = {}, goal = {}, shown = {}, keys = {}, stick = null, gaze = null, last = 0;
const scene = async base => { const k = base.name; if (!made[k]) { busy = true; $('wait').hidden = false; $('waitword').textContent = '正在算这座建筑的光'; await new Promise(r => setTimeout(r, 60)); const s = made[k] = base(e).bake(() => {}); s.full = [...s.level]; } $('wait').hidden = true; busy = false; return made[k]; };
const now = () => made[(mode == 'walk' ? PLACES[place].base : FILMS[film].base).name];

async function enter(p) { place = p; mode = 'walk'; const P = PLACES[p]; S = { turn: 0, turn2: 0, gate: 0, sky: 0, lift: 0, crane: 0, roof: 0, stop: 0, all: 0, ...P.init }; goal = {}; shown = {}; pick = null; lat = 0; dyn = null; const [X, Y, Z, yaw] = P.start; man = { p: [X, Y, Z], vy: 0, yaw, pitch: 0, d: 0, go: 0, land: false }; panel(); await scene(P.base); }
async function screen(n) { film = n; mode = 'film'; T = 0; play = true; free = null; view = ''; panel(); await scene(FILMS[n].base); }

// ---- where one can stand
function full(p) { const s = now(); return !!(s.at(Math.floor(p[0]), Math.floor(p[1]), Math.floor(p[2])) || solid(e, s)(p) || dyn && dyn(p)); }
function fits(p) { for (const y of [.06, .5, .95, 1.4, 1.72]) for (const a of [-.27, 0, .27]) for (const b of [-.27, 0, .27]) if (full([p[0] + a, p[1] + y, p[2] + b])) return false; return true; }
function step(dt, wish, jump) {
  const m = man, v = 4.3 * (keys.ShiftLeft || keys.ShiftRight ? 1.7 : 1); let moved = 0;
  for (const i of [0, 2]) { const d = wish[i] * v * dt; if (!d) continue; const q = m.p.slice(); q[i] += d; if (fits(q)) { m.p = q; moved += d * d; } else if (m.land) for (let u = .1; u <= .65; u += .11) { const r = q.slice(); r[1] += u; if (fits(r)) { m.p = r; moved += d * d; break; } } }
  m.vy = jump && m.land ? 7.4 : Math.max(-30, m.vy - 24 * dt); let d = m.vy * dt; m.land = false; for (let n = Math.ceil(Math.abs(d) / .1), i = 0; i < n; i++) { const q = m.p.slice(); q[1] += d / n; if (fits(q)) m.p = q; else { if (d < 0) { m.land = true; for (let j = 0; j < 4; j++) { const r = m.p.slice(); r[1] += d / n / 2 ** (j + 1); if (fits(r)) m.p = r; } } m.vy = 0; break; } }
  if (!fits(m.p)) for (let u = .1; u < 1.2; u += .1) { const q = V.add(m.p, [0, u, 0]); if (fits(q)) { m.p = q; break; } } // a platform that comes up takes him with it
  if (m.p[1] < -20) { const P = PLACES[place].start; m.p = P.slice(0, 3); m.vy = 0; }
  m.go += ((moved > 0 ? 1 : 0) - m.go) * Math.min(1, dt * 10); m.d += Math.sqrt(moved);
}
const dir = (yaw, pitch) => { const a = yaw * Math.PI / 180, b = pitch * Math.PI / 180; return [Math.sin(a) * Math.cos(b), Math.sin(b), Math.cos(a) * Math.cos(b)]; };
const wishOf = yaw => { const f = (keys.KeyW || keys.ArrowUp ? 1 : 0) - (keys.KeyS || keys.ArrowDown ? 1 : 0) - (stick ? stick.y : 0), r = (keys.KeyD || keys.ArrowRight ? 1 : 0) - (keys.KeyA || keys.ArrowLeft ? 1 : 0) + (stick ? stick.x : 0), a = yaw * Math.PI / 180, l = Math.max(1, Math.hypot(f, r)); return [(Math.sin(a) * f - Math.cos(a) * r) / l, 0, (Math.cos(a) * f + Math.sin(a) * r) / l]; };

function walkFrame(dt, t) {
  const P = PLACES[place], s = now(), f = new Frame(), q = { frame: f, ink: [] }; for (const [k] of P.acts) { const g = goal[k] || 0, r = P.rate[k]; if (k == 'turn') { S.turnT = Math.min(1, (S.turnT ?? 1) + dt * r); S.turn2 = 45 * mix(S.turnA || 0, g, E.heavy(S.turnT)); } else S[k] = clamp((S[k] || 0) + Math.sign(g - (S[k] || 0)) * Math.min(r * dt, Math.abs(g - (S[k] || 0)))); }
  if (P.gate) S.gate = clamp((S.gate || 0) + (Math.abs(man.p[2] - P.gate) < 6.5 && Math.abs(man.p[0]) < 8 ? 1 : -1) * dt * .55);
  const L = P.list(s, S), ease = (k, g, r) => shown[k] = clamp((shown[k] || 0) + Math.sign(g - (shown[k] || 0)) * Math.min(r * dt, Math.abs(g - (shown[k] || 0)))), by = Object.fromEntries(L.map(o => [o.id, V.len(V.sub(M.at(o.m, [0, 1, .6]), V.add(man.p, [0, 1, 0])))]));
  for (const o of L) { ease('g' + o.id, goal[o.id] || 0, o.kind == 'dock' ? .6 : 1.1); ease('n' + o.id, by[o.id] < (o.kind == 'rack' ? 5.2 : 3.6) ? 1 : 0, 1.1); }
  P.live(s, f, S, k => shown['g' + k] || 0, k => shown['n' + k] || 0, t, dt);
  // what moves stands in the way too
  dynT -= dt; if (dynT <= 0) { dynT = .12; dyn = hash(f.things.filter(T => !/^suit|^player|^oht|^case/.test(T.k.name) && !GUNS[T.k.name] && V.len(V.sub([T.at[0][12], man.p[1], T.at[0][14]], man.p)) < 11).map(T => { const drop = T.o.drop && new Set(T.o.drop); return { k: T.k, at: T.at, name: '', skip: drop && (n => drop.has(n)) }; })); }
  const jump = keys.Space; for (let i = 0; i < 2; i++) step(dt / 2, wishOf(man.yaw), jump);
  const eye = V.add(man.p, [0, 1.56, 0]), D = dir(man.yaw, man.pitch); let cam = { eye, at: V.add(eye, D), fov: 72 };
  if (V3) { const c = V.add(man.p, [0, 1.45, 0]); let d = 3.4; for (let i = .4; i < 3.4; i += .2) if (full(V.sub(c, V.mul(D, i + .25)))) { d = i - .1; break; } cam = { eye: V.sub(c, V.mul(D, Math.max(.3, d))), at: V.add(c, D), fov: 66 }; person(f, e, stand(man.p, man.yaw), pose([stride(man.d, man.go), 1], ['rest', 1 - man.go], [{ head: [-man.pitch * .7, 0, 0] }, 1])); }
  // the lattice: the world steps back, what can be worked with steps forward
  lat = clamp(lat + (latOn ? 1 : -1) * dt * (still.matches ? 20 : 1.1)); const v = E.inout(lat); if (v > 0) { f.view = [...eye, v * 42]; f.lineworld = .32 * v; f.through = v > .5; }
  let best = null, top = 1e9; for (const o of L) { const mid = M.at(o.m, V.mix(o.lo, o.hi, .5)), to = V.sub(mid, eye), d = V.len(to), a = Math.acos(clamp(V.dot(V.unit(to), D), -1, 1)) * 57.3, lim = Math.max(7, 70 / d); if (d < (v > .5 ? 18 : 4.6) && a < lim && a + d * .8 < top) { top = a + d * .8; best = o; } if (v > .3 && d < 30) corners(f, o.m, o.lo, o.hi, { a: .55 * v * (1 - part(d, 20, 30)), k: v, len: .28, w: 1.4 }); }
  if (pick?.id != best?.id) { pick = best; pickT = 0; } else if (pick) { pick = best; pickT = Math.min(1, pickT + dt * 1.7); }
  if (pick) { const o = pick, on = goal[o.id]; q.ink.push((x, w, h, at) => { const b = frameOf(o.m, o.lo, o.hi, at); if (!b) return; for (const i of [0, 2]) b[i] = clamp(b[i], 0, w); for (const i of [1, 3]) b[i] = clamp(b[i], 0, h); const k = E.out(part(pickT, 0, .5)), g = 22 * (1 - k) * h / 720; if (v > .3) sight(x, h, [b[0] - g, b[1] - g, b[2] + g, b[3] + g], k); const right = b[2] < w * .74; tag(x, w, h, [right ? b[2] : b[0], clamp(b[1] + (b[3] - b[1]) * .22, 90, h - 200)], { title: o.title, sub: o.sub, rows: [...o.rows, [touch ? '点一下屏幕' : '按 E', o.verb[on ? 1 : 0]]], a: pickT, side: right ? 1 : -1 }); }); }
  q.cam = cam; return q;
}
function filmFrame(dt) {
  const F = FILMS[film], s = now(), long = LONG[film]; if (play) { T += dt * speed; if (T >= long) { T = long - .001; play = false; panel(); } } const q = F.at(e, s, T, { view });
  if (free) { const D = dir(free.yaw, free.pitch), w = wishOf(free.yaw), up = (keys.KeyE ? 1 : 0) - (keys.KeyQ ? 1 : 0), fwd = (keys.KeyW || keys.ArrowUp ? 1 : 0) - (keys.KeyS || keys.ArrowDown ? 1 : 0) - (stick ? stick.y : 0), v = dt * 5 * (keys.ShiftLeft ? 3 : 1); free.p = V.add(free.p, [w[0] * v, (up + fwd * D[1]) * v, w[2] * v]); q.cam = { eye: free.p, at: V.add(free.p, D), fov: 66 }; }
  else gaze = q.cam; const b = $('bar'); if (document.activeElement != b || play) b.value = T / long * 1000; $('time').textContent = `${T.toFixed(1)} / ${long} 秒`; return q;
}
function loop(ms, own) {
  if (!own) requestAnimationFrame(loop); const dt = Math.max(0, Math.min(.05, (ms - last) / 1000 || .016)), real = ms - last; last = ms; if (busy || !e || document.hidden && !own) return;
  // as sharp as this machine can do it
  if (own) { } else if (real > 30) { slow++; quick = 0; } else if (real < 19) { quick++; slow = Math.max(0, slow - 1); } if (slow > 20 && scale > .4) { scale *= .85; slow = 0; } if (quick > 240 && scale < 1) { scale = Math.min(1, scale / .9); quick = 0; }
  const W = innerWidth, H = innerHeight, d = Math.min(devicePixelRatio || 1, 2), w = Math.max(2, Math.round(W * d * scale)), h = Math.max(2, Math.round(H * d * scale)), s = now(); s.full.forEach((l, i) => s.level[i] = l);
  const q = mode == 'walk' ? walkFrame(dt, ms / 1000) : filmFrame(dt); if (W < H) q.cam.fov = Math.min(100, q.cam.fov * 1.25); draw(e, s, q.frame, q.cam, w, h, 1); const iw = Math.round(W * d), ih = Math.round(H * d); if (ink.width != iw || ink.height != ih) { ink.width = iw; ink.height = ih; } x.clearRect(0, 0, iw, ih); e.view = [iw, ih]; overlay(x, e, s, q, iw, ih, { bare: true });
  const t = mode == 'film' && !free && q.title; $('say').textContent = t ? [].concat(t)[0] : ''; $('sub').textContent = t ? [].concat(t)[1] || '' : '';
}

// ---- the panel
const touch = matchMedia('(pointer: coarse)').matches, act = (id, on) => `<button id="${id}"${on == null ? '' : ` aria-pressed="${!!on}"`}>`;
function panel() {
  document.querySelectorAll('[data-place]').forEach(b => b.setAttribute('aria-pressed', mode == 'walk' && b.dataset.place == place)); $('films').value = mode == 'film' ? film : ''; $('walkbar').hidden = mode != 'walk'; $('filmbar').hidden = mode != 'film';
  if (mode == 'walk') { const P = PLACES[place]; $('about').textContent = P.say; $('acts').innerHTML = P.acts.map(([k, a, b]) => `${act('a_' + k, k == 'turn' ? null : goal[k])}${goal[k] && k != 'turn' ? b : a}</button>`).join(''); for (const [k, , , next] of P.acts) $('a_' + k).onclick = () => { if (k == 'turn') { if ((S.turnT ?? 1) < 1) return; S.turnA = goal.turn || 0; S.turnT = 0; goal.turn = next(goal.turn || 0); } else goal[k] = goal[k] ? 0 : 1; panel(); }; $('lat').setAttribute('aria-pressed', latOn); $('third').setAttribute('aria-pressed', V3); }
  else { $('play').textContent = play ? '暂停' : T >= LONG[film] - .01 ? '重放' : '播放'; $('free').setAttribute('aria-pressed', !!free); $('views').hidden = !['quantum', 'nano', 'eclipse'].includes(film); $('views').value = view; $('speed').value = speed; }
}
const useIt = () => { if (mode == 'walk' && pick) { goal[pick.id] = goal[pick.id] ? 0 : 1; } };
$('films').innerHTML = '<option value="" disabled>选一段动画</option>' + SHOW.map(([g, l]) => `<optgroup label="${g}">${l.map(([k, n, s]) => `<option value="${k}">${n}（${s} 秒）</option>`).join('')}</optgroup>`).join('');
$('films').onchange = ev => { screen(ev.target.value); ev.target.blur(); }; document.querySelectorAll('[data-place]').forEach(b => b.onclick = () => { enter(b.dataset.place); b.blur(); });
$('lat').onclick = () => { latOn = !latOn; panel(); }; $('third').onclick = () => { V3 = !V3; panel(); };
$('play').onclick = () => { if (T >= LONG[film] - .01) T = 0; play = !play; panel(); }; $('bar').oninput = ev => { T = Math.min(LONG[film] - .001, ev.target.value / 1000 * LONG[film]); play = false; panel(); }; $('speed').onchange = ev => { speed = +ev.target.value; }; $('views').onchange = ev => { view = ev.target.value; free = null; panel(); };
$('free').onclick = () => { if (free) free = null; else if (gaze) { const d = V.unit(V.sub(gaze.at, gaze.eye)); free = { p: gaze.eye.slice(), yaw: Math.atan2(d[0], d[2]) * 57.2958, pitch: Math.asin(d[1]) * 57.2958 }; } panel(); };
// ---- hands
const turn = (dx, dy, k = .16) => { const o = mode == 'walk' ? man : free; if (!o) return; o.yaw -= dx * k; o.pitch = clamp(o.pitch - dy * k, -86, 86); };
addEventListener('keydown', ev => { if (/^(INPUT|SELECT)$/.test(ev.target.tagName) && ev.code != 'Escape') return; if (ev.target.tagName == 'BUTTON' && (ev.code == 'Space' || ev.code == 'Enter')) return; if (/^(Arrow|Space|Key[WASDEQGVR])/.test(ev.code) && !ev.metaKey && !ev.ctrlKey) ev.preventDefault(); if (!ev.repeat) { if (mode == 'walk') { if (ev.code == 'KeyE') useIt(); if (ev.code == 'KeyG') $('lat').click(); if (ev.code == 'KeyV') $('third').click(); } else if (ev.code == 'Space') $('play').click(); } keys[ev.code] = true; });
addEventListener('keyup', ev => { keys[ev.code] = false; }); addEventListener('blur', () => { keys = {}; });
const pad = $('pad'), hold = new Map(); pad.onpointerdown = ev => { document.activeElement?.blur(); try { pad.setPointerCapture(ev.pointerId); } catch { } const left = ev.pointerType != 'mouse' && ev.clientX < innerWidth * .42 && ev.clientY > innerHeight * .3; hold.set(ev.pointerId, { x: ev.clientX, y: ev.clientY, x0: ev.clientX, y0: ev.clientY, t: performance.now(), left }); if (left) { const k = $('stick'); k.hidden = false; k.style.left = ev.clientX + 'px'; k.style.top = ev.clientY + 'px'; } };
pad.onpointermove = ev => { if (document.pointerLockElement == pad) { turn(ev.movementX, ev.movementY, .11); return; } const h = hold.get(ev.pointerId); if (!h) return; if (h.left) { stick = { x: clamp((ev.clientX - h.x0) / 46, -1, 1), y: clamp((ev.clientY - h.y0) / 46, -1, 1) }; $('knob').style.transform = `translate(${stick.x * 30}px,${stick.y * 30}px)`; } else turn(ev.clientX - h.x, ev.clientY - h.y, ev.pointerType == 'mouse' ? .16 : .24); h.x = ev.clientX; h.y = ev.clientY; };
const up = ev => { const h = hold.get(ev.pointerId); hold.delete(ev.pointerId); if (!h) return; if (h.left) { stick = null; $('stick').hidden = true; $('knob').style.transform = ''; } if (Math.hypot(ev.clientX - h.x0, ev.clientY - h.y0) < 6 && performance.now() - h.t < 350) { if (ev.pointerType == 'mouse') { if (document.pointerLockElement == pad) useIt(); else if (mode == 'walk' || free) { const r = pad.requestPointerLock?.(); r?.catch?.(() => { }); } } else useIt(); } };
pad.onpointerup = up; pad.onpointercancel = up;
window.tick = (n = 1, ms = 16) => { const a = performance.now(); for (let i = 0; i < n; i++) loop(last + ms, true); gl.toDataURL(); return ((performance.now() - a) / n).toFixed(1) + ' ms a frame'; };
window.peek = () => ({ mode, place, film, T, p: man?.p, land: man?.land, scale, pick: pick?.id, W: gl.width, err: e?.g.getError() }); window.put = (p, yaw, pitch = 0) => { man.p = p; man.yaw = yaw; man.pitch = pitch; man.vy = 0; };
gl.addEventListener('webglcontextlost', ev => { ev.preventDefault(); busy = true; $('waitword').textContent = '显卡刚刚重置，正在重新载入'; $('wait').hidden = false; setTimeout(() => location.reload(), 1200); });
window.onerror = m => { $('waitword').textContent = '出错了：' + m; $('wait').hidden = false; };
(async () => { try { e = await new Engine(gl).load(); } catch (q) { $('waitword').textContent = '这个浏览器跑不了（需要 WebGL 2）：' + q.message; return; } const h = location.hash.slice(1); requestAnimationFrame(loop); if (LONG[h]) await screen(h); else await enter(PLACES[h] ? h : 'chamber'); loop(performance.now(), true); })(); // one picture at once, also while the page is in the background
addEventListener('hashchange', () => { const h = location.hash.slice(1); if (LONG[h]) screen(h); else if (PLACES[h]) enter(h); });
