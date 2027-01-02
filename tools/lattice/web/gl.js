// PROJECT BASTION II: the engine. One sheet, one vertex layout; what stands still is one mesh, what moves is drawn with a table of matrices, the units are instances.
import { V, M, clamp, hash } from './math.js';
import { Model } from './model.js';
import { S, BAKE } from './shaders.js';

const STRIDE = 28;
export class Engine {
  constructor(canvas) {
    this.canvas = canvas; const g = this.g = canvas.getContext('webgl2', { antialias: false, alpha: true, preserveDrawingBuffer: true, powerPreference: 'high-performance' });
    if (!g) throw new Error('WebGL2'); g.getExtension('EXT_color_buffer_float'); g.getExtension('OES_texture_float_linear');
    this.P = {}; const mk = (n, p, def = '') => this.P[n] = this.program(n, p[0].replace('precision highp float;', def + 'precision highp float;'), p[1].replace('precision highp float;', def + 'precision highp float;'));
    const MV = '#define MOVES\n';
    mk('wall', S.wall); mk('move', S.wall, MV); mk('glass', [S.wall[0], S.glass[1]]); mk('glassm', [S.wall[0], S.glass[1]], MV); mk('unit', S.unit); mk('line', S.line); mk('linem', S.line, MV); mk('glow', S.glow); mk('sky', S.sky);
    for (const k in BAKE) mk('b_' + k, BAKE[k]);
    this.ubo = g.createBuffer(); g.bindBuffer(g.UNIFORM_BUFFER, this.ubo); g.bufferData(g.UNIFORM_BUFFER, 64 * 80, g.DYNAMIC_DRAW); g.bindBufferBase(g.UNIFORM_BUFFER, 0, this.ubo); this.table = new Float32Array(64 * 20);
    this.none = g.createVertexArray(); this.models = {}; this.stat = { draws: 0, tris: 0 };
  }
  program(name, vs, fs) {
    const g = this.g, p = g.createProgram();
    for (const [t, s] of [[g.VERTEX_SHADER, vs], [g.FRAGMENT_SHADER, fs]]) { const h = g.createShader(t); g.shaderSource(h, s); g.compileShader(h); if (!g.getShaderParameter(h, g.COMPILE_STATUS)) throw new Error(name + ': ' + g.getShaderInfoLog(h)); g.attachShader(p, h); }
    g.linkProgram(p); if (!g.getProgramParameter(p, g.LINK_STATUS)) throw new Error(name + ': ' + g.getProgramInfoLog(p));
    const u = {}; for (let i = g.getProgramParameter(p, g.ACTIVE_UNIFORMS) - 1; i >= 0; i--) { const a = g.getActiveUniform(p, i), n = a.name.replace('[0]', ''); u[n] = { at: g.getUniformLocation(p, a.name), type: a.type }; }
    const b = g.getUniformBlockIndex(p, 'Parts'); if (b !== g.INVALID_INDEX) g.uniformBlockBinding(p, b, 0);
    return { p, u };
  }
  /** Only for looking for mistakes: it waits for the card. */
  check(w) { if (!this.debug) return; const r = this.g.getError(); if (r) console.log('GL', r, 'after', w); }
  use(n, v = {}) {
    const g = this.g, p = this.P[n]; g.useProgram(p.p);
    for (const k in v) { const u = p.u[k]; if (!u) continue; const x = v[k];
      switch (u.type) { case g.FLOAT: x.length ? g.uniform1fv(u.at, x) : g.uniform1f(u.at, x); break; case g.FLOAT_VEC2: g.uniform2fv(u.at, x); break; case g.FLOAT_VEC3: g.uniform3fv(u.at, x); break; case g.FLOAT_VEC4: g.uniform4fv(u.at, x); break; case g.FLOAT_MAT4: g.uniformMatrix4fv(u.at, false, x); break; case g.INT_VEC3: g.uniform3iv(u.at, x); break; default: x.length ? g.uniform1iv(u.at, x) : g.uniform1i(u.at, x); } }
    return p;
  }
  async load(dir = '') { this.check('programs');
    const g = this.g, j = await (await fetch(dir + 'pack.json')).json(), bin = j.data ? Uint8Array.from(atob(j.data), c => c.charCodeAt(0)) : new Uint8Array(await (await fetch(dir + 'pack.bin')).arrayBuffer()), im = new Image(); im.src = dir + 'atlas.png'; await im.decode();
    const c = document.createElement('canvas'); c.width = j.w; c.height = j.h; const x = c.getContext('2d', { willReadFrequently: true }); x.drawImage(im, 0, 0); const px = x.getImageData(0, 0, j.w, j.h).data;
    const lin = v => (v / 255) ** 2.2, pixel = uv => { let s = 0; for (const [a, b] of [[.25, .25], [.5, .5], [.75, .75], [.25, .75], [.75, .25]]) { const u = V.mix([...uv[0], 0], [...uv[1], 0], a), w = V.mix([...uv[3], 0], [...uv[2], 0], a), q = V.mix(u, w, b), i = ((Math.min(j.h - 1, q[1] * j.h | 0)) * j.w + Math.min(j.w - 1, q[0] * j.w | 0)) * 4; s += .3 * lin(px[i]) + .6 * lin(px[i + 1]) + .1 * lin(px[i + 2]); } return s / 5; };
    this.tex = g.createTexture(); g.bindTexture(g.TEXTURE_2D, this.tex); g.texImage2D(g.TEXTURE_2D, 0, g.RGBA8, g.RGBA, g.UNSIGNED_BYTE, c); g.generateMipmap(g.TEXTURE_2D);
    g.texParameteri(g.TEXTURE_2D, g.TEXTURE_MIN_FILTER, g.NEAREST_MIPMAP_LINEAR); g.texParameteri(g.TEXTURE_2D, g.TEXTURE_MAG_FILTER, g.NEAREST); g.texParameteri(g.TEXTURE_2D, g.TEXTURE_MAX_LEVEL, 2);
    this.check('load'); this.tiles = j.tiles; this.sheet = [j.w, j.h]; this.index = j.models; this.bin = bin; this.pixel = pixel;
    return this;
  }
  model(n) {
    let m = this.models[n]; if (m) return m;
    const i = this.index[n]; if (!i) throw new Error('no model ' + n);
    m = this.models[n] = new Model(n, this.bin.subarray(i.at, i.at + i.len), this.bin.subarray(i.at + i.len, i.at + i.len + i.open), i, ...this.sheet, this.pixel);
    for (const k of ['', 'g']) { const b = new Mesh(); for (const p of m.parts) if ((p.kind == 'glass') == (k == 'g')) for (const q of p.faces) b.face(q.v, q.uv, q.n, q.flags, p.index, q.open, m.mat, 0); m['mesh' + k] = b.n ? this.mesh(b) : null; }
    m.lines = this.lines(m.edges.map(e => [e.a, e.b, e.w, e.w > .6 ? 1.3 : 1, e.part, 0]));
    return m;
  }
  mesh(b) {
    const g = this.g, v = g.createVertexArray(), q = g.createBuffer(); g.bindVertexArray(v); g.bindBuffer(g.ARRAY_BUFFER, q); g.bufferData(g.ARRAY_BUFFER, new Uint8Array(b.a, 0, b.n * STRIDE), g.STATIC_DRAW);
    for (const [i, n, t, norm, o] of [[0, 3, g.FLOAT, 0, 0], [1, 2, g.FLOAT, 0, 12], [2, 4, g.BYTE, 1, 20], [3, 4, g.UNSIGNED_BYTE, 0, 24]]) { g.enableVertexAttribArray(i); g.vertexAttribPointer(i, n, t, !!norm, STRIDE, o); }
    g.bindVertexArray(null); return { v, n: b.n };
  }
  /** [a, b, weight or alpha, width, part or grey, dash] */
  lines(l, old) {
    const g = this.g, f = new Float32Array(l.length * 10); l.forEach((e, i) => f.set([...e[0], ...e[1], e[2], e[3], e[4], e[5] || 0], i * 10));
    const o = old || { v: g.createVertexArray(), b: g.createBuffer() }; g.bindVertexArray(o.v); g.bindBuffer(g.ARRAY_BUFFER, o.b); g.bufferData(g.ARRAY_BUFFER, f, old ? g.DYNAMIC_DRAW : g.STATIC_DRAW);
    if (!old || !old.set) { [[0, 3, 0], [1, 3, 12], [2, 4, 24]].forEach(([i, n, s]) => { g.enableVertexAttribArray(i); g.vertexAttribPointer(i, n, g.FLOAT, false, 40, s); g.vertexAttribDivisor(i, 1); }); o.set = 1; }
    g.bindVertexArray(null); o.n = l.length; return o;
  }
  volume(n, kind, mips) {
    const g = this.g, t = g.createTexture(); g.bindTexture(g.TEXTURE_3D, t); g.texStorage3D(g.TEXTURE_3D, mips ? Math.floor(Math.log2(Math.max(...n))) + 1 : 1, kind, ...n);
    g.texParameteri(g.TEXTURE_3D, g.TEXTURE_MIN_FILTER, kind == g.RGBA8 ? g.NEAREST : mips ? g.LINEAR_MIPMAP_LINEAR : g.LINEAR); g.texParameteri(g.TEXTURE_3D, g.TEXTURE_MAG_FILTER, kind == g.RGBA8 ? g.NEAREST : g.LINEAR);
    for (const w of [g.TEXTURE_WRAP_S, g.TEXTURE_WRAP_T, g.TEXTURE_WRAP_R]) g.texParameteri(g.TEXTURE_3D, w, g.CLAMP_TO_EDGE); return t;
  }
  bind(i, kind, t) { const g = this.g; g.activeTexture(g.TEXTURE0 + i); g.bindTexture(kind, t); return i; }
  target(w, h) {
    const g = this.g; if (this.fb && this.fw == w && this.fh == h) return; for (const r of this.rb || []) g.deleteRenderbuffer(r); if (this.fb) g.deleteFramebuffer(this.fb);
    this.fb = g.createFramebuffer(); g.bindFramebuffer(g.FRAMEBUFFER, this.fb); this.rb = [[g.RGBA8, g.COLOR_ATTACHMENT0], [g.DEPTH_COMPONENT24, g.DEPTH_ATTACHMENT]].map(([f, a]) => { const r = g.createRenderbuffer(); g.bindRenderbuffer(g.RENDERBUFFER, r); g.renderbufferStorageMultisample(g.RENDERBUFFER, 4, f, w, h); g.framebufferRenderbuffer(g.FRAMEBUFFER, a, g.RENDERBUFFER, r); return r; }); this.fw = w; this.fh = h;
  }
}

export class Mesh {
  constructor() { this.a = new ArrayBuffer(STRIDE * 6000); this.n = 0; this.view(); }
  view() { this.f = new Float32Array(this.a); this.u = new Uint8Array(this.a); this.i = new Int8Array(this.a); }
  face(v, uv, n, flags, part, open, kind, group) {
    if ((this.n + 6) * STRIDE > this.a.byteLength) { const b = new ArrayBuffer(this.a.byteLength * 2); new Uint8Array(b).set(new Uint8Array(this.a)); this.a = b; this.view(); }
    const flip = open[0] + open[2] < open[1] + open[3];
    for (const c of flip ? [1, 2, 3, 1, 3, 0] : [0, 1, 2, 0, 2, 3]) { const o = this.n++ * STRIDE, f = o / 4; this.f.set(v[c], f); this.f.set(uv[c], f + 3); this.i.set([n[0] * 127, n[1] * 127, n[2] * 127, flags], o + 20); this.u.set([part, open[c] * 255, kind, group], o + 24); }
  }
}

/** A base: plain blocks, modules that stand still, and the light that falls in it. */
export class Scene {
  constructor(e, { lo, hi, res = 2, groups = {}, sky = { top: [.18, .32, .62], low: [.55, .66, .78], power: 0, ground: .2 }, sun = { dir: [.3, .8, .4], col: [0, 0, 0], power: 0 }, exp = 1, fog = [.02, .025, .03, .004], name = '' }) {
    Object.assign(this, { e, lo, hi, res, sky, sun, exp, fog, name }); this.dim = V.sub(hi, lo); this.vox = 1 / res; this.N = this.dim.map(d => Math.round(d * res));
    this.names = Object.keys(groups); this.cols = Object.values(groups); this.level = this.names.map(() => 1); this.items = []; this.fills = []; this.extra = []; this.block = new Map(); this.edge = [];
  }
  g(n) { const i = this.names.indexOf(n); if (i < 0) throw new Error('no lamps ' + n); return i; }
  put(model, at, yaw = 0, o = {}) { this.items.push({ model, m: o.m || M.all(M.move(...at), M.yaw(yaw), o.pitch ? M.pitch(o.pitch) : M.id(), o.roll ? M.roll(o.roll) : M.id(), o.size ? M.size(...[].concat(o.size)) : M.id()), ...o }); return this; }
  fill(x0, y0, z0, x1, y1, z1, t = null) { this.fills.push([x0, y0, z0, x1, y1, z1, t]); for (let y = y0; y < y1; y++) for (let z = z0; z < z1; z++) for (let x = x0; x < x1; x++) { const k = (y + 64) * 1048576 + (z + 512) * 1024 + x + 512; t ? this.block.set(k, typeof t == 'function' ? t(x, y, z) : t) : this.block.delete(k); } return this; }
  at(x, y, z) { return this.block.get((y + 64) * 1048576 + (z + 512) * 1024 + x + 512); }

  bake(log = () => {}) {
    const e = this.e, g = e.g, mesh = new Mesh(), glass = new Mesh(), [W, H] = e.sheet, edges = [], lamps = this.cols.map(() => []);
    const N = this.N, cells = new Float32Array(N[0] * N[1] * N[2] * 2), glow = new Float32Array(N[0] * N[1] * N[2] * 2), index = (x, y, z) => (z * N[1] + y) * N[0] + x, r = this.res, lo = this.lo; let t0 = performance.now();
    // plain blocks
    const D = [[0, 0, 1], [0, 0, -1], [1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0]], C = [[[0, 0, 1], [1, 0, 1], [1, 1, 1], [0, 1, 1]], [[1, 0, 0], [0, 0, 0], [0, 1, 0], [1, 1, 0]], [[1, 0, 1], [1, 0, 0], [1, 1, 0], [1, 1, 1]], [[0, 0, 0], [0, 0, 1], [0, 1, 1], [0, 1, 0]], [[0, 1, 1], [1, 1, 1], [1, 1, 0], [0, 1, 0]], [[0, 0, 0], [1, 0, 0], [1, 0, 1], [0, 0, 1]]];
    const TONE = { rock: .12, deep: .06, dirt: .09, turf: .13, snow: .8, shell: .055, pale: .36 };
    for (const [k, t] of this.block) {
      const y = Math.floor(k / 1048576) - 64, q = k - (y + 64) * 1048576, z = Math.floor(q / 1024) - 512, x = q % 1024 - 512;
      for (let c = 0; c < r ** 3; c++) { const a = (x - lo[0]) * r + c % r, b = (y - lo[1]) * r + (c / r | 0) % r, d = (z - lo[2]) * r + (c / r / r | 0); if (a < 0 || b < 0 || d < 0 || a >= N[0] || b >= N[1] || d >= N[2]) continue; const i = index(a, b, d); cells[i * 2] = 1; cells[i * 2 + 1] = TONE[t] ?? .1; }
      for (let s = 0; s < 6; s++) {
        const n = D[s]; if (this.at(x + n[0], y + n[1], z + n[2])) continue;
        const tile = e.tiles[t == 'turf' ? s == 4 ? 'turf' : s == 5 ? 'dirt' : 'turf_side' : t], uv = [[0, 1], [1, 1], [1, 0], [0, 0]].map(c => [(tile[0] + .02 + c[0] * 15.96) / W, (tile[1] + .02 + c[1] * 15.96) / H]);
        const open = C[s].map(p => { const a1 = n[0] ? 1 : 0, a2 = n[2] ? 1 : 2, u = [0, 0, 0], w = [0, 0, 0]; u[a1] = p[a1] * 2 - 1; w[a2] = p[a2] * 2 - 1; const o = (d) => this.at(x + n[0] + d[0], y + n[1] + d[1], z + n[2] + d[2]) ? 1 : 0, e1 = o(u), e2 = o(w), e3 = e1 && e2 || o(V.add(u, w)); return 1 - (e1 + e2 + e3) * .24; });
        mesh.face(C[s].map(p => [x + p[0], y + p[1], z + p[2]]), uv, n, 0, 0, open, 2, 0);
      }
    }
    // modules
    for (const it of this.items) {
      const m = e.model(it.model), at = m.place(it.gear || {}, it.pose || {}), gi = it.g ? this.g(it.g) : 0, mats = at.map(a => M.mul(it.m, a)), only = it.only && new Set(it.only), drop = it.drop && new Set(it.drop), skip = p => only && !only.has(m.parts[p].name) || drop && drop.has(m.parts[p].name);
      const turn = Math.sign(M.det(it.m));
      for (const p of m.parts) { if (skip(p.index)) continue; const a = mats[p.index]; for (const q of p.faces) (p.kind == 'glass' ? glass : mesh).face(q.v.map(v => M.at(a, v)), q.uv, V.unit(M.dir(a, q.n)), q.flags, 0, q.open, it.kind ?? m.mat, gi); }
      for (const l of m.edges) if (!skip(l.part)) edges.push([M.at(mats[l.part], l.a), M.at(mats[l.part], l.b), l.w, l.w > .6 ? 1.2 : .9, 1, 0]);
      for (const b of m.boxes) {
        if (b.glass || skip(b.part)) continue;
        const a = mats[b.part], k = V.len([a[0], a[1], a[2]]), inv = M.mul(M.size(1 / k), [a[0] / k, a[4] / k, a[8] / k, 0, a[1] / k, a[5] / k, a[9] / k, 0, a[2] / k, a[6] / k, a[10] / k, 0, 0, 0, 0, 1]), org = [a[12], a[13], a[14]];
        let l = [9e9, 9e9, 9e9], h = [-9e9, -9e9, -9e9]; for (let c = 0; c < 8; c++) { const p = M.at(a, [c & 1 ? b.hi[0] : b.lo[0], c & 2 ? b.hi[1] : b.lo[1], c & 4 ? b.hi[2] : b.lo[2]]); for (let i = 0; i < 3; i++) { l[i] = Math.min(l[i], p[i]); h[i] = Math.max(h[i], p[i]); } }
        const i0 = l.map((v, i) => Math.max(0, Math.floor((v - lo[i]) * r))), i1 = h.map((v, i) => Math.min(N[i] - 1, Math.floor((v - lo[i]) * r - 1e-4)));
        for (let z = i0[2]; z <= i1[2]; z++) for (let y = i0[1]; y <= i1[1]; y++) for (let x = i0[0]; x <= i1[0]; x++) {
          let n = 0; for (let c = 0; c < 27; c++) { const p = M.dir(inv, [lo[0] + (x + (c % 3 * 2 + 1) / 6) / r - org[0], lo[1] + (y + ((c / 3 | 0) % 3 * 2 + 1) / 6) / r - org[1], lo[2] + (z + ((c / 9 | 0) * 2 + 1) / 6) / r - org[2]]); if (Model.inside(b, ...p)) n++; }
          let cov = n / 27; if (!n) { const v = (h[0] - l[0]) * (h[1] - l[1]) * (h[2] - l[2]) * r ** 3 / ((i1[0] - i0[0] + 1) * (i1[1] - i0[1] + 1) * (i1[2] - i0[2] + 1)); cov = Math.min(.5, v); }
          const i = index(x, y, z), o = cells[i * 2], s = o + cov - o * cov; if (b.glow) { glow[i * 2] = Math.min(1, glow[i * 2] + Math.max(cov, .12) * 2.2); glow[i * 2 + 1] = gi; } cells[i * 2 + 1] = s > 0 ? (cells[i * 2 + 1] * o + b.tone * cov) / (o + cov + 1e-6) : 0; cells[i * 2] = s;
        }
        if (b.glow) { const area = q => V.len(V.cross(V.sub(q.v[1], q.v[0]), V.sub(q.v[3], q.v[0]))), big = Math.max(...b.faces.map(area)); for (const q of b.faces) { const s = area(q) * k * k; if (area(q) < big * .35) continue; const c = q.v.map(v => M.at(a, v)); lamps[gi].push({ c: V.mul(c.reduce((x, y) => V.add(x, y), [0, 0, 0]), .25), n: V.unit(M.dir(a, q.n)), u: V.mul(V.sub(c[1], c[0]), .5), v: V.mul(V.sub(c[3], c[0]), .5), a: s * 3.2 * (it.power || 1) }); } }
      }
    }
    for (const x of this.extra) lamps[this.g(x.g)].push(x);
    const u8 = new Uint8Array(N[0] * N[1] * N[2] * 4); for (let i = 0; i < u8.length / 4; i++) { u8[i * 4] = Math.min(1, cells[i * 2]) * 255; u8[i * 4 + 1] = cells[i * 2 + 1] * 255; u8[i * 4 + 2] = glow[i * 2] * 255; u8[i * 4 + 3] = glow[i * 2 + 1]; }
    e.check('cells'); this.solid = u8; this.cell = e.volume(N, g.RGBA8); g.texSubImage3D(g.TEXTURE_3D, 0, 0, 0, 0, ...N, g.RGBA, g.UNSIGNED_BYTE, u8);
    this.mesh = e.mesh(mesh); this.glass = glass.n ? e.mesh(glass) : null; this.lines = e.lines(edges); this.edges = edges;
    log(`${this.name}: ${this.items.length} modules, ${mesh.n / 3 | 0} triangles, ${edges.length} lines, ${N.join('x')} cells, lamps ${lamps.map(l => l.length)}, ${performance.now() - t0 | 0} ms`);
    this.light(lamps); g.finish(); log(`light ${performance.now() - t0 | 0} ms`); this.made = [mesh.n / 3, edges.length, lamps.flat().length]; return this;
  }

  light(lamps) {
    const e = this.e, g = e.g, N = this.N, half = g.RGBA16F, common = { uCell: e.bind(1, g.TEXTURE_3D, this.cell), uN: N, uLo: this.lo, uVox: this.vox }, fb = g.createFramebuffer(); g.bindFramebuffer(g.FRAMEBUFFER, fb); g.viewport(0, 0, N[0], N[1]); g.disable(g.DEPTH_TEST); g.disable(g.CULL_FACE); g.disable(g.BLEND); g.bindVertexArray(e.none);
    const each = (t, f) => { for (let z = 0; z < N[2]; z++) { g.framebufferTextureLayer(g.FRAMEBUFFER, g.COLOR_ATTACHMENT0, t, 0, z); f(z); } g.flush(); }, full = () => g.drawArrays(g.TRIANGLES, 0, 3);
    this.sets = this.cols.map((c, k) => {
      const sky = this.names[k] == 'sky', sum = e.volume(N, half); let now = e.volume(N, half), next = e.volume(N, half);
      const lay = (t, prog, v) => { const p = e.use(prog, { ...common, uCell: e.bind(1, g.TEXTURE_3D, this.cell), ...v }); each(t, z => { g.uniform1i(p.u.uLayer.at, z); full(); }); };
      each(now, () => { g.clearColor(0, 0, 0, 0); g.clear(g.COLOR_BUFFER_BIT); });
      g.enable(g.BLEND); g.blendFunc(g.ONE, g.ONE); const l = lamps[k];
      for (let i = 0; i < l.length || sky && i == 0; i += 24) { const a = new Float32Array(384); l.slice(i, i + 24).forEach((q, j) => a.set([...q.c, q.a, ...q.n, 0, ...q.u, 0, ...q.v, 0], j * 16)); lay(now, 'b_direct', { uL: a, uLn: Math.min(24, l.length - i), uSunDir: V.unit(this.sun.dir), uSun: sky ? this.sun.power : 0 }); }
      g.disable(g.BLEND); const before = t => e.bind(2, g.TEXTURE_3D, t);
      lay(next, 'b_smooth', { uBefore: before(now), uFill: 0 });[now, next] = [next, now];
      const add = () => { g.enable(g.BLEND); lay(sum, 'b_smooth', { uBefore: before(now), uFill: 2 }); g.disable(g.BLEND); };
      each(sum, () => g.clear(g.COLOR_BUFFER_BIT)); add();
      for (let b = 0; b < 2; b++) { lay(next, 'b_bounce', { uBefore: before(now), uSky: sky && b == 0 ? this.sky.power : 0, uGround: this.sky.ground }); lay(now, 'b_smooth', { uBefore: before(next), uFill: 0 }); add(); }
      lay(next, 'b_smooth', { uBefore: before(sum), uFill: 1 }); g.deleteTexture(now); g.deleteTexture(sum); e.check('light ' + k); return next;
    });
    while (this.sets.length < 6) this.sets.push(this.zero ??= (() => { const t = e.volume(N, half); each(t, () => g.clear(g.COLOR_BUFFER_BIT)); return t; })());
    this.rgb = [0, 1, 2].map(() => e.volume(N, half)); this.rad = e.volume(N, half, true); this.fb = fb; this.was = '';
  }
  /** The lamps as they are now: their light is only added up, not worked out again. */
  mixLight() {
    const key = this.level.map(l => l.toFixed(3)).join() + this.cols.flat().join(); if (key == this.was) return; this.was = key;
    const e = this.e, g = e.g, N = this.N; g.bindFramebuffer(g.FRAMEBUFFER, this.fb); g.viewport(0, 0, N[0], N[1]); g.disable(g.DEPTH_TEST); g.disable(g.CULL_FACE); g.disable(g.BLEND); g.bindVertexArray(e.none);
    const col = new Float32Array(18), give = new Float32Array(48); this.cols.forEach((c, i) => { const k = this.level[i]; col.set(V.mul(c, k), i * 3); give.set(V.mul(c, k * 3.2 / 1), i * 3); });
    const p = e.use('b_sum', { uCell: e.bind(1, g.TEXTURE_3D, this.cell), uSet: this.sets.map((t, i) => e.bind(2 + i, g.TEXTURE_3D, t)), uCol: col, uGive: give }); g.drawBuffers([0, 1, 2, 3].map(i => g.COLOR_ATTACHMENT0 + i));
    for (let z = 0; z < N[2]; z++) { [...this.rgb, this.rad].forEach((t, i) => g.framebufferTextureLayer(g.FRAMEBUFFER, g.COLOR_ATTACHMENT0 + i, t, 0, z)); g.uniform1i(p.u.uLayer.at, z); g.drawArrays(g.TRIANGLES, 0, 3); }
    for (let i = 1; i < 4; i++) g.framebufferTextureLayer(g.FRAMEBUFFER, g.COLOR_ATTACHMENT0 + i, null, 0, 0); g.drawBuffers([g.COLOR_ATTACHMENT0]); g.bindTexture(g.TEXTURE_3D, this.rad); g.generateMipmap(g.TEXTURE_3D); e.check('sum');
  }
  /** Is it free (for paths and for labels)? */
  free(p) { const c = p.map((v, i) => Math.floor((v - this.lo[i]) * this.res)); if (c.some((v, i) => v < 0 || v >= this.N[i])) return true; return this.solid[((c[2] * this.N[1] + c[1]) * this.N[0] + c[0]) * 4] < 128; }
}

/** What there is to see in one moment besides the base itself. */
export class Frame {
  constructor() { this.things = []; this.units = []; this.line = []; this.quads = []; this.ghosts = []; this.lamps = []; this.shade = []; this.scans = []; this.view = [0, 0, 0, 0]; this.texts = []; this.mood = [1, 1, 1]; this.mist = null; }
  /** A thing of components. o: gear, own, pose, bones, glow, kind, only, drop, fx {part: [glow dissolve digital flash]}, tint */
  thing(e, name, m, o = {}) { const k = e.model(name), at = k.place(o.gear || {}, o.pose || {}, o.bones, o.own, o.lift).map(a => M.mul(m, a)); const t = { k, at, o }; this.things.push(t); return t; }
  /** Only its lines: where it will be. */
  ghost(e, name, m, o = {}) { const k = e.model(name), at = k.place(o.gear || {}, o.pose || {}, o.bones, o.own, o.lift).map(a => M.mul(m, a)); const t = { k, at, o }; this.ghosts.push(t); return t; }
  seg(a, b, al = 1, w = 1.4, grey = 1, dash = 0) { this.line.push([a, b, al, w, grey, dash]); }
  unit(p, q = [0, 0, 0, 1], s = .11, white = 0, core = 0) { this.units.push(...p, ...q, s, white, core); }
  quad(a, b, c, d, col, al = [1, 1, 1, 1]) { for (const [p, k] of [[a, 0], [b, 1], [c, 2], [a, 0], [c, 2], [d, 3]]) this.quads.push(...p, ...col, al[k]); }
  lamp(p, r, c) { if (this.lamps.length < 12) this.lamps.push([...p, r, ...c, 0]); }
  round(p, r) { if (this.shade.length < 24) this.shade.push([...p, r]); }
}

export function draw(e, s, f, cam, w, h, ss = 1, qual = 1) {
  const g = e.g, W = w * ss, H = h * ss; e.stat.draws = e.stat.tris = 0; s.mixLight(); if (e.canvas.width != W || e.canvas.height != H) { e.canvas.width = W; e.canvas.height = H; }
  e.target(W, H); g.bindFramebuffer(g.FRAMEBUFFER, e.fb); g.viewport(0, 0, W, H); g.enable(g.DEPTH_TEST); g.depthMask(true); g.depthFunc(g.LEQUAL); cam.cut ? g.clearColor(...(cam.paper || [.86, .88, .89]), 1) : g.clearColor(0, 0, 0, 1); g.clear(g.COLOR_BUFFER_BIT | g.DEPTH_BUFFER_BIT); g.disable(g.BLEND); cam.cut ? g.disable(g.CULL_FACE) : g.enable(g.CULL_FACE);
  const up = cam.roll ? V.unit(V.add([0, 1, 0], V.unit(V.cross(V.sub(cam.at, cam.eye), [0, 1, 0])), Math.sin(cam.roll * Math.PI / 180))) : cam.up || [0, 1, 0];
  const cm = M.mul(cam.size ? M.flat(cam.size, w / h, .1, 400) : M.lens(cam.fov || 70, w / h, .05, 420), M.look(cam.eye, cam.at, up)); e.cam = cm; e.view = [w, h];
  const four = (l, n) => { const a = new Float32Array(n * 4); l.flat().forEach((v, i) => a[i] = v); return a; };
  const scans = [0, 1, 2, 3].map(i => f.scans[i] || { at: [0, 0, 0], kind: 0, front: 0, tail: 1, power: 0 });
  const level = new Float32Array(16); s.level.forEach((l, i) => level[i] = l);
  const c = { uCam: cm, uEye: cam.eye, uTex: e.bind(0, g.TEXTURE_2D, e.tex), uR: e.bind(1, g.TEXTURE_3D, s.rgb[0]), uG: e.bind(2, g.TEXTURE_3D, s.rgb[1]), uB: e.bind(3, g.TEXTURE_3D, s.rgb[2]), uRad: e.bind(4, g.TEXTURE_3D, s.rad), uLo: s.lo, uDim: s.dim, uVox: s.vox, uSkyTop: V.mul(s.sky.top, s.sky.show ?? 1), uSkyLow: V.mul(s.sky.low, s.sky.show ?? 1), uSunDir: V.unit(s.sun.dir), uSunCol: s.sun.col, uHeaven: s.names.includes('sky') ? s.level[s.g('sky')] * s.sky.power : 0, uOpenAir: [s.sky.power, s.sun.power], uExp: s.exp * (f.exp || 1), uQual: qual, uFog: f.mist || s.fog, uMood: f.mood,
    uOcc: four(f.shade, 24), uOccN: f.shade.length, uLamp: four(f.lamps, 24), uLampN: f.lamps.length * 2, uScanA: four(scans.map(q => [...q.at, q.kind]), 4), uScanB: four(scans.map(q => [q.front, q.tail, q.power, 0]), 4), uView: f.view, uCut: cam.cut || [0, 0, 0, 999], uPoche: cam.poche || [.10, .11, .12], uLevel: level, uTint: [1, 1, 1], uKeep: 0 };
  const go = (v, n) => { g.bindVertexArray(v); g.drawArrays(g.TRIANGLES, 0, n); e.stat.draws++; e.stat.tris += n / 3; };
  e.use('wall', c); go(s.mesh.v, s.mesh.n);
  e.check('wall');
  const table = t => { const a = e.table, o = t.o, only = o.only && (o.set ??= new Set(o.only)), drop = o.drop && (o.out ??= new Set(o.drop)); t.k.parts.forEach((p, i) => { const off = only && !only.has(p.name) || drop && drop.has(p.name); a.set(off ? M.size(0) : t.at[i], i * 20); a.set(o.fx?.[p.name] || [o.glow ?? 1, o.gone || 0, o.digital || 0, o.flash || 0], i * 20 + 16); }); g.bindBuffer(g.UNIFORM_BUFFER, e.ubo); g.bufferSubData(g.UNIFORM_BUFFER, 0, a, 0, t.k.parts.length * 20); };
  if (f.things.length) { const p = e.use('move', c); for (const t of f.things) { if (!t.k.mesh) continue; table(t); g.uniform3fv(p.u.uTint.at, t.o.tint || [1, 1, 1]); g.uniform1f(p.u.uKeep.at, t.o.keep || 0); go(t.k.mesh.v, t.k.mesh.n); } }
  e.check('things');
  if (f.units.length) { const b = e.ub ??= (() => { const v = g.createVertexArray(), q = g.createBuffer(); g.bindVertexArray(v); g.bindBuffer(g.ARRAY_BUFFER, q); [[0, 3, 0], [1, 4, 12], [2, 3, 28]].forEach(([i, n, o]) => { g.enableVertexAttribArray(i); g.vertexAttribPointer(i, n, g.FLOAT, false, 40, o); g.vertexAttribDivisor(i, 1); }); return { v, q }; })();
    e.use('unit', c); g.bindVertexArray(b.v); g.bindBuffer(g.ARRAY_BUFFER, b.q); g.bufferData(g.ARRAY_BUFFER, new Float32Array(f.units), g.DYNAMIC_DRAW); g.drawArraysInstanced(g.TRIANGLES, 0, 36, f.units.length / 10); e.stat.draws++; e.stat.tris += f.units.length / 10 * 12; }
  if (!cam.cut && (s.sky.power > 0 || s.sky.show)) { g.disable(g.CULL_FACE); e.use('sky', { ...c, uInv: inverse(cm) }); g.bindVertexArray(e.none); g.drawArrays(g.TRIANGLES, 0, 3); g.enable(g.CULL_FACE); }
  e.check('sky');
  // glass, light that is added, lines
  g.enable(g.BLEND); g.depthMask(false); g.disable(g.CULL_FACE); g.blendFunc(g.SRC_ALPHA, g.ONE_MINUS_SRC_ALPHA);
  if (s.glass) { e.use('glass', c); go(s.glass.v, s.glass.n); }
  for (const t of f.things) if (t.k.meshg) { e.use('glassm', c); table(t); go(t.k.meshg.v, t.k.meshg.n); }
  if (f.quads.length) { g.blendFunc(g.ONE, g.ONE); const b = e.qb ??= (() => { const v = g.createVertexArray(), q = g.createBuffer(); g.bindVertexArray(v); g.bindBuffer(g.ARRAY_BUFFER, q); [[0, 3, 0], [1, 4, 12]].forEach(([i, n, o]) => { g.enableVertexAttribArray(i); g.vertexAttribPointer(i, n, g.FLOAT, false, 28, o); }); return { v, q }; })(); e.use('glow', c); g.bindVertexArray(b.v); g.bindBuffer(g.ARRAY_BUFFER, b.q); g.bufferData(g.ARRAY_BUFFER, new Float32Array(f.quads), g.DYNAMIC_DRAW); g.drawArrays(g.TRIANGLES, 0, f.quads.length / 7); e.stat.draws++; g.blendFunc(g.SRC_ALPHA, g.ONE_MINUS_SRC_ALPHA); }
  e.check('glass');
  const lc = { ...c, uPix: [2 / W, 2 / H], uLine: [0, ss * h / 720, .012, 1], uDot: 0 }, strip = l => { g.bindVertexArray(l.v); g.drawArraysInstanced(g.TRIANGLE_STRIP, 0, 4, l.n); e.stat.draws++; };
  if (f.view[3] > 0 || f.scans.length) { e.use('line', { ...lc, uLine: [f.lineworld ?? .8, ss * h / 720, .012, 1] }); strip(s.lines); const p = e.use('linem', { ...lc, uLine: [1, ss * h / 720, .012, 1] }); for (const t of f.things) { if (t.o.quiet) continue; table(t); g.uniform4fv(p.u.uGhost.at, [1, 1, 1, t.o.keep ? f.view[3] > 0 ? .55 : .2 : .5 * (f.lineworld ?? .8)]); strip(t.k.lines); } }
  const ghosts = f.ghosts, moved = f.things.filter(t => t.o.line);
  if (ghosts.length || moved.length) { const p = e.use('linem', lc); for (const t of [...ghosts, ...moved]) { table(t); const o = t.o; g.uniform4fv(p.u.uGhost.at, [...(o.ink || [1, 1, 1]), o.line ?? 1]); strip(t.k.lines);
    if (o.behind) { g.depthFunc(g.GREATER); g.uniform1f(p.u.uDot.at, 5 * ss); g.uniform4fv(p.u.uGhost.at, [...(o.ink || [1, 1, 1]), o.behind]); strip(t.k.lines); g.uniform1f(p.u.uDot.at, 0); g.depthFunc(g.LEQUAL); } } }
  if (f.line.length) { e.lb = e.lines(f.line, e.lb || { v: g.createVertexArray(), b: g.createBuffer() }); e.use('line', lc); strip(e.lb); if (f.through) { g.depthFunc(g.GREATER); e.use('line', { ...lc, uDot: 5 * ss }); strip(e.lb); g.depthFunc(g.LEQUAL); } }
  e.check('lines');
  g.depthMask(true); g.bindFramebuffer(g.READ_FRAMEBUFFER, e.fb); g.bindFramebuffer(g.DRAW_FRAMEBUFFER, null); g.blitFramebuffer(0, 0, W, H, 0, 0, W, H, g.COLOR_BUFFER_BIT, g.NEAREST); g.bindFramebuffer(g.FRAMEBUFFER, null); e.check('end');
}
/** Where a place lies in the picture: x y in pixels, how far away; null: behind. */
export function spot(e, p) { const m = e.cam, w = m[3] * p[0] + m[7] * p[1] + m[11] * p[2] + m[15]; if (w < .05) return null; const q = M.at(m, p); return [(q[0] / w * .5 + .5) * e.view[0], (.5 - q[1] / w * .5) * e.view[1], w]; }
function inverse(m) { const a = m, b = []; const [a00, a01, a02, a03, a10, a11, a12, a13, a20, a21, a22, a23, a30, a31, a32, a33] = a, b00 = a00 * a11 - a01 * a10, b01 = a00 * a12 - a02 * a10, b02 = a00 * a13 - a03 * a10, b03 = a01 * a12 - a02 * a11, b04 = a01 * a13 - a03 * a11, b05 = a02 * a13 - a03 * a12, b06 = a20 * a31 - a21 * a30, b07 = a20 * a32 - a22 * a30, b08 = a20 * a33 - a23 * a30, b09 = a21 * a32 - a22 * a31, b10 = a21 * a33 - a23 * a31, b11 = a22 * a33 - a23 * a32, d = 1 / (b00 * b11 - b01 * b10 + b02 * b09 + b03 * b08 - b04 * b07 + b05 * b06);
  return [(a11 * b11 - a12 * b10 + a13 * b09) * d, (a02 * b10 - a01 * b11 - a03 * b09) * d, (a31 * b05 - a32 * b04 + a33 * b03) * d, (a22 * b04 - a21 * b05 - a23 * b03) * d, (a12 * b08 - a10 * b11 - a13 * b07) * d, (a00 * b11 - a02 * b08 + a03 * b07) * d, (a32 * b02 - a30 * b05 - a33 * b01) * d, (a20 * b05 - a22 * b02 + a23 * b01) * d, (a10 * b10 - a11 * b08 + a13 * b06) * d, (a01 * b08 - a00 * b10 - a03 * b06) * d, (a30 * b04 - a31 * b02 + a33 * b00) * d, (a21 * b02 - a20 * b04 - a23 * b00) * d, (a11 * b07 - a10 * b09 - a12 * b06) * d, (a00 * b09 - a01 * b07 + a02 * b06) * d, (a31 * b01 - a30 * b03 - a32 * b00) * d, (a20 * b03 - a21 * b01 + a22 * b00) * d]; }
