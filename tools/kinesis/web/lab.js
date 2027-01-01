'use strict';
/* The page only paints. Poses, putting on, hinges: all from the classes of the mod, compiled for the browser. */
const J = KINESIS;                                            // the compiled classes put their functions here
const $ = q => document.querySelector(q), el = (t, p = {}, ...k) => { const e = Object.assign(document.createElement(t), p); e.append(...k); return e; };
const TITLE = { suit_nano: '墨脉 · 纳米', suit_quantum: '白弧 · 量子', suit_eclipse: '日蚀 · 高级量子', suit_nano_b: '墨脉方向二：夜幕', suit_nano_c: '墨脉方向三：甲壳', suit_quantum_b: '白弧方向二：骑士', suit_quantum_c: '白弧方向三：舱壳', suit_eclipse_b: '日蚀方向二：方尖碑', suit_eclipse_c: '日蚀方向三：冠冕', suit_bronze: '青铜甲', suit_hazmat: '防化服',
  old_suit_nano: '旧版纳米', old_suit_quantum: '旧版量子', old_suit_eclipse: '旧版高级量子', drill: '采矿钻头', iridium_drill: '铱钻头', chainsaw: '链锯', wrench: '电动扳手', scanner: '扫描仪', nano_saber: '纳米剑', quantum_saber: '量子剑', laser: '采矿镭射枪', bow: '复合弓', shield: '防爆盾', player: '玩家' };
for (const k in NAMES) TITLE[k] ??= NAMES[k];
const GEARNAME = { SPIN: '旋转', OPEN: '展开', WIDE: '加宽', MODE: '模式', DRAW: '拉弓', KICK: '后坐', WORK: '工作', ENERGY: '能量', LOAD: '装填', HEAT: '发热', USE: '使用', SNAP: '咬合', SPEED: '转速', AIM: '瞄准', READY: '就绪', SWING: '挥动', CROSS: '交叉', TIME: '时间', LOCK: '锁止', FLIGHT: '飞行形态', POWER: '满功率', FACE: '面甲', FOLD: '收拢' };
const S = { tab: 'act', look: 0, scene: 'drill', suit: 'suit_nano', model: 'suit_nano', yaw: 32, pitch: 10, dist: 92, at: [0, 16, 0], ortho: false, first: false, play: true, speed: 1, t: 0, seed: 7, pace: 1, order: -1, open: 0, apart: 0, body: true, far: '', hide: {}, pick: -1, gear: {}, bones: false, wire: false, nrm: false, paths: false, sock: false };

/* ---------- graphics ---------- */
const cv = $('#c'), gl = cv.getContext('webgl2', { antialias: true, alpha: false });
if (!gl) $('#note').textContent = '这个浏览器没有 WebGL2，无法显示。';
const prog = (v, f) => { const p = gl.createProgram(); for (const [t, s] of [[gl.VERTEX_SHADER, v], [gl.FRAGMENT_SHADER, f]]) { const h = gl.createShader(t); gl.shaderSource(h, '#version 300 es\nprecision highp float;\n' + s); gl.compileShader(h); if (!gl.getShaderParameter(h, gl.COMPILE_STATUS)) throw Error(gl.getShaderInfoLog(h)); gl.attachShader(p, h); } ['a', 'b', 'n', 'f'].forEach((n, i) => gl.bindAttribLocation(p, i, n)); gl.linkProgram(p); const u = {}; for (let i = 0; i < gl.getProgramParameter(p, gl.ACTIVE_UNIFORMS); i++) { const n = gl.getActiveUniform(p, i).name; u[n] = gl.getUniformLocation(p, n); } return { p, u }; };
const P = prog(`in vec3 a;in vec2 b;in vec3 n;in float f;uniform mat4 M,V;out vec2 t;out vec3 N,W;flat out float F;void main(){vec4 w=M*vec4(a,1.);W=w.xyz;N=normalize(mat3(M)*n);t=b;F=f;gl_Position=V*w;}`,
`in vec2 t;in vec3 N,W;flat in float F;uniform sampler2D T;uniform highp sampler2DShadow H;uniform mat4 L;uniform int K;uniform float lit,ghost;uniform vec3 E,lamp;uniform vec4 flatc;uniform float pick;out vec4 o;
void main(){vec3 n=normalize(N);if(flatc.a>0.){o=flatc;return;}vec3 c=texture(T,t).rgb;float g=mod(F,2.)>=1.?lit:0.;bool G=mod(F,2.)>=1.;
if(ghost>0.){o=vec4(c*.5+vec3(.1,.45,.6),ghost);return;}
if(K==0){float l=min(1.,.4+.6*(max(0.,dot(n,normalize(vec3(.2,1.,-.7))))+max(0.,dot(n,normalize(vec3(-.2,1.,.7))))));float s=max(l,g);if(G&&g<=0.)s*=.45;c*=s;}
else{float nl=dot(n,lamp);vec4 h=L*vec4(W+n*.25,1.);vec3 q=h.xyz*.5+.5;float s=0.;for(int i=-1;i<2;i++)for(int j=-1;j<2;j++)s+=texture(H,vec3(q.xy+vec2(i,j)*.0008,q.z-.0006));s=nl<=0.?1.:s/9.;
float sky=.5+.5*n.y,key=max(0.,nl)*s;vec3 e=normalize(E-W),hv=normalize(lamp+e);float sp=pow(max(0.,dot(n,hv)),26.)*.35*s*(nl>0.?1.:0.),r=pow(1.-max(0.,dot(n,e)),4.)*.16*sky;
if(K==1){c=vec3(.6);sp*=.25;}vec3 d=vec3(.36,.37,.41)+vec3(.16,.18,.22)*sky+vec3(.88,.85,.78)*key;float lu=.3+.7*dot(c,vec3(.3,.6,.1));if(K==2&&G&&g>0.)c*=1.05;else c=c*d+(sp+r)*lu;}
o=vec4(mix(c,vec3(.45,.75,1.),pick),1.);}`);
const D = prog(`in vec3 a;uniform mat4 M,V;void main(){gl_Position=V*M*vec4(a,1.);}`, `void main(){}`);
const B = prog(`out vec2 t;void main(){t=vec2(gl_VertexID==1?3.:-1.,gl_VertexID==2?3.:-1.);gl_Position=vec4(t,.9999,1.);}`, `in vec2 t;uniform vec3 a,b;out vec4 o;void main(){o=vec4(mix(b,a,t.y*.5+.5),1.);}`);
const Q = prog(`in vec3 a;in vec2 b;in vec3 n;in float f;uniform mat4 V;out vec2 t;out vec3 c;void main(){t=b;c=n;gl_Position=V*vec4(a,1.);}`, `in vec2 t;in vec3 c;uniform float soft;out vec4 o;void main(){float d=soft>0.?pow(1.-abs(t.x),2.)*t.y:1.;o=vec4(c*d,1.);}`);
const SM = 2048, sh = gl.createTexture(), fb = gl.createFramebuffer();
gl.bindTexture(gl.TEXTURE_2D, sh); gl.texStorage2D(gl.TEXTURE_2D, 1, gl.DEPTH_COMPONENT24, SM, SM);
for (const [k, v] of [[gl.TEXTURE_COMPARE_MODE, gl.COMPARE_REF_TO_TEXTURE], [gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v);
gl.bindFramebuffer(gl.FRAMEBUFFER, fb); gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.TEXTURE_2D, sh, 0); gl.drawBuffers([gl.NONE]); gl.bindFramebuffer(gl.FRAMEBUFFER, null);

const M4 = {
  mul(a, b) { const o = new Float32Array(16); for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) { let s = 0; for (let k = 0; k < 4; k++) s += a[k * 4 + r] * b[c * 4 + k]; o[c * 4 + r] = s; } return o; },
  move(x, y, z) { return new Float32Array([1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, x, y, z, 1]); },
  persp(f, a, n, r) { const t = 1 / Math.tan(f / 2), o = new Float32Array(16); o[0] = t / a; o[5] = t; o[10] = (r + n) / (n - r); o[11] = -1; o[14] = 2 * r * n / (n - r); return o; },
  ortho(w, h, n, r) { const o = new Float32Array(16); o[0] = 1 / w; o[5] = 1 / h; o[10] = 2 / (n - r); o[14] = (r + n) / (n - r); o[15] = 1; return o; },
  look(e, a, up) { const s = (p, q) => p.map((v, i) => v - q[i]), N = p => { const l = Math.hypot(...p); return p.map(v => v / l); }, X = (p, q) => [p[1] * q[2] - p[2] * q[1], p[2] * q[0] - p[0] * q[2], p[0] * q[1] - p[1] * q[0]], d = (p, q) => p[0] * q[0] + p[1] * q[1] + p[2] * q[2], z = N(s(e, a)), x = N(X(up, z)), y = X(z, x); return new Float32Array([x[0], y[0], z[0], 0, x[1], y[1], z[1], 0, x[2], y[2], z[2], 0, -d(x, e), -d(y, e), -d(z, e), 1]); },
  at(m, x, y, z) { return [m[0] * x + m[4] * y + m[8] * z + m[12], m[1] * x + m[5] * y + m[9] * z + m[13], m[2] * x + m[6] * y + m[10] * z + m[14]]; }
};

/* ---------- models ---------- */
const models = [], byName = {};
function vao(f25, usage = gl.STATIC_DRAW) {                  // 25 numbers a face: component, flags, four corners, normal
  const n = f25.length / 25, v = new Float32Array(n * 36), ix = new Uint32Array(n * 6), wx = new Uint32Array(n * 8);
  for (let i = 0, k = 0; i < n; i++) {
    const o = i * 25;
    for (let c = 0; c < 4; c++) { for (let d = 0; d < 5; d++) v[k++] = f25[o + 2 + c * 5 + d]; for (let d = 0; d < 3; d++) v[k++] = f25[o + 22 + d]; v[k++] = f25[o + 1]; }
    ix.set([0, 1, 2, 0, 2, 3].map(q => q + i * 4), i * 6); wx.set([0, 1, 1, 2, 2, 3, 3, 0].map(q => q + i * 4), i * 8);
  }
  const a = gl.createVertexArray(), b = gl.createBuffer(), e = gl.createBuffer(), all = new Uint32Array(ix.length + wx.length);
  all.set(ix); all.set(wx, ix.length);
  gl.bindVertexArray(a); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, v, usage); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, e); gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, all, usage);
  [[3, 0], [2, 12], [3, 20], [1, 32]].forEach(([c, o], i) => { gl.enableVertexAttribArray(i); gl.vertexAttribPointer(i, c, gl.FLOAT, false, 36, o); });
  gl.bindVertexArray(null);
  return { a, b, e, n };
}
for (const [name, [arms, png]] of Object.entries(ASSETS)) {
  const id = J.load(atob(arms)), raw = J.mesh(id), m = { id, name, raw, ...vao(raw), parts: [] };
  let from = 0;
  for (const l of J.parts(id).trim().split('\n')) { const [n, bone, parent, level, faces, blocks, gears] = l.split('|'); m.parts.push({ name: n, bone, parent: +parent, level: +level, from, faces: +faces, blocks: +blocks, gears: gears.split(',').filter(Boolean) }); from += +faces; }
  m.tex = gl.createTexture(); m.png = 'data:image/png;base64,' + png;
  const im = new Image(); im.onload = () => { m.w = im.width; m.h = im.height; gl.bindTexture(gl.TEXTURE_2D, m.tex); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, im); for (const k of [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER]) gl.texParameteri(gl.TEXTURE_2D, k, gl.NEAREST); dirty = true; if (S.tab === 'gear') side(); }; im.src = m.png;
  models[id] = m; byName[name] = m;
}
const scenes = J.scenes().trim().split('\n').map(l => { const [id, title, s, item] = l.split('|'); return { id, title, s: +s, item }; }), gears = J.gears().split('|');
const RANK = Object.keys(TITLE), rank = n => (RANK.indexOf(n) + 99) % 99, suits = Object.keys(byName).filter(n => /^suit_/.test(n) && !/_far\d+$/.test(n)).sort((a, b) => rank(a) - rank(b)), items = Object.keys(byName).filter(n => !/^(suit_|old_|floor_|player|ref_)/.test(n)).sort((a, b) => rank(a) - rank(b));

/* ---------- a picture ---------- */
let dirty = true, draws = [], rays = [], floor = null, V, E, sun, lamp = (l => l.map(v => v / Math.hypot(...l)))([-.45, .9, .75]), cost = { calls: 0, faces: 0 }, temp = [];
function read() {
  draws = []; rays = []; floor = null;
  for (const t of temp) { gl.deleteVertexArray(t.a); gl.deleteBuffer(t.b); gl.deleteBuffer(t.e); } temp = [];
  if (S.tab === 'gear') {
    for (const g of gears) if (g) J.gear(gears.indexOf(g), S.gear[g] ?? (g === 'ENERGY' ? 1 : g === 'FOLD' && /eclipse/.test(S.model) ? 1 : 0));
    J.open(S.open);
    const put = (m, pose) => m.parts.forEach((p, i) => { let h = m.name === S.model && S.hide[p.name]; if (!h) draws.push({ m, p, i, lit: S.gear.ENERGY ?? 1, ghost: 0, at: pose.slice(i * 16, i * 16 + 16) }); });
    const m = byName[S.model + S.far] || byName[S.model];
    put(m, J.pose(m.id, S.apart));
    if (/suit_/.test(S.model) && S.body && S.apart === 0) put(byName.player, J.pose(byName.player.id, 0));
  } else {
    J.first(S.first);
    const f = J.frame();
    let k = 0;
    while (f[k] !== -1) {
      const m = models[f[k]], i = f[k + 1], d = { m, p: m.parts[i], i, lit: f[k + 2], ghost: f[k + 4], at: f.slice(k + 5, k + 21) };
      if (f[k + 3] < 1) { const v = J.grown(m.id, i, f[k + 3]); if (v.length) { d.own = vao(v, gl.STREAM_DRAW); temp.push(d.own); } else { k += 21; continue; } }
      draws.push(d); k += 21;
    }
    for (k++; k < f.length; k += 11) rays.push(f.slice(k, k + 11));
    const e = J.eye();
    floor = e[4] > 300 ? null : [-(((e[5] % 16) + 16) % 16), -e[4], -(((e[6] % 16) + 16) % 16)];
    S.eye = e;
  }
}
function paint() {
  const r = Math.min(2, devicePixelRatio || 1), w = Math.max(1, Math.round(cv.clientWidth * r)), h = Math.max(1, Math.round(cv.clientHeight * r));
  if (cv.width !== w || cv.height !== h) { cv.width = w; cv.height = h; }
  const ya = S.yaw * Math.PI / 180, pa = S.pitch * Math.PI / 180, as = w / h, narrow = Math.max(1, (S.tab === 'act' && /^(nano|quantum|wrench)$/.test(S.scene) ? 1.35 : .8) / as);
  if (S.first && S.tab !== 'gear') { E = [S.eye[0], S.eye[1], S.eye[2]]; const d = S.eye[3] * Math.PI / 180; V = M4.mul(M4.persp(70 * Math.PI / 180, as, .5, 4000), M4.look(E, [E[0], E[1] - Math.sin(d), E[2] + Math.cos(d)], [0, 1, 0])); }
  else { const q = S.dist * narrow; E = [S.at[0] + Math.sin(ya) * Math.cos(pa) * q, S.at[1] + Math.sin(pa) * q, S.at[2] + Math.cos(ya) * Math.cos(pa) * q]; const s = q * Math.tan(14 * Math.PI / 180); V = M4.mul(S.ortho ? M4.ortho(s * as, s, -2000, 4000) : M4.persp(28 * Math.PI / 180, as, 1, 4000), M4.look(E, S.at, Math.abs(S.pitch) > 89 ? [-Math.sin(ya), 0, -Math.cos(ya)] : [0, 1, 0])); }
  const list = draws.filter(d => !d.ghost), gh = draws.filter(d => d.ghost), fm = byName[/^(drill|iridium)/.test(S.scene) || S.tab === 'wear' ? 'floor_stone' : 'floor_grass'], grounds = [];
  if (floor && fm) for (const x of [-192, 0, 192]) for (const z of [-192, 0, 192]) grounds.push(M4.move(floor[0] + x, floor[1], floor[2] + z));
  gl.enable(gl.DEPTH_TEST); gl.disable(gl.BLEND); gl.depthMask(true);
  if (S.look) {
    const z = Math.max(34, S.dist * .36), c = S.at;
    sun = M4.mul(M4.ortho(z, z, .1, z * 6), M4.look(lamp.map((v, i) => v * z * 3 + c[i]), c, [0, 1, 0]));
    gl.bindFramebuffer(gl.FRAMEBUFFER, fb); gl.viewport(0, 0, SM, SM); gl.clear(gl.DEPTH_BUFFER_BIT); gl.useProgram(D.p); gl.uniformMatrix4fv(D.u.V, false, sun);
    for (const d of list) { gl.uniformMatrix4fv(D.u.M, false, d.at); tri(d); }
    gl.bindFramebuffer(gl.FRAMEBUFFER, null);
  }
  gl.viewport(0, 0, w, h); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
  gl.useProgram(B.p); const bg = S.look ? [[.74, .76, .79], [.50, .52, .55]] : [[.553, .592, .635], [.40, .43, .46]];
  gl.uniform3fv(B.u.a, bg[0]); gl.uniform3fv(B.u.b, bg[1]); gl.depthMask(false); gl.bindVertexArray(null); gl.drawArrays(gl.TRIANGLES, 0, 3); gl.depthMask(true);
  gl.useProgram(P.p); const u = P.u;
  gl.uniformMatrix4fv(u.V, false, V); gl.uniform1i(u.K, S.look); gl.uniform3fv(u.E, E); gl.uniform3fv(u.lamp, lamp); gl.uniform1i(u.T, 0); gl.uniform1i(u.H, 1); gl.uniform4f(u.flatc, 0, 0, 0, 0); gl.uniform1f(u.ghost, 0); gl.uniform1f(u.pick, 0);
  gl.activeTexture(gl.TEXTURE1); gl.bindTexture(gl.TEXTURE_2D, sh); gl.activeTexture(gl.TEXTURE0); if (sun) gl.uniformMatrix4fv(u.L, false, sun);
  gl.uniform1f(u.lit, 1);
  for (const g of grounds) { gl.bindTexture(gl.TEXTURE_2D, fm.tex); gl.uniformMatrix4fv(u.M, false, g); gl.bindVertexArray(fm.a); gl.drawElements(gl.TRIANGLES, fm.n * 6, gl.UNSIGNED_INT, 0); }
  cost = { calls: 0, faces: 0 };
  const sel = S.tab === 'gear' && S.pick >= 0 ? S.pick : -1;
  let hands = S.first && S.tab !== 'gear';                                         // as the game does it: the hands are drawn over the world
  for (const d of list) { if (hands && !d.m.name.startsWith('ref_')) { hands = false; gl.clear(gl.DEPTH_BUFFER_BIT); } gl.bindTexture(gl.TEXTURE_2D, d.m.tex); gl.uniformMatrix4fv(u.M, false, d.at); gl.uniform1f(u.lit, d.lit); gl.uniform1f(u.pick, sel === d.i && d.m.name.startsWith(S.model) ? .45 : 0); tri(d); cost.calls++; cost.faces += d.own ? d.own.n : d.p.faces; }
  gl.uniform1f(u.pick, 0);
  if (S.wire) { gl.uniform4f(u.flatc, .05, .9, 1, 1); gl.disable(gl.DEPTH_TEST); for (const d of list) if (d.m.name !== 'player' && !d.own) { gl.uniformMatrix4fv(u.M, false, d.at); gl.bindVertexArray(d.m.a); gl.drawElements(gl.LINES, d.p.faces * 8, gl.UNSIGNED_INT, (d.m.n * 6 + d.p.from * 8) * 4); } gl.enable(gl.DEPTH_TEST); gl.uniform4f(u.flatc, 0, 0, 0, 0); }
  gl.enable(gl.BLEND); gl.depthMask(false);
  if (gh.length) { gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA); for (const d of gh) { gl.bindTexture(gl.TEXTURE_2D, d.m.tex); gl.uniform1f(u.ghost, d.ghost); gl.uniformMatrix4fv(u.M, false, d.at); tri(d); } gl.uniform1f(u.ghost, 0); }
  gl.useProgram(Q.p); gl.uniformMatrix4fv(Q.u.V, false, V);
  const dark = r => r[7] + r[8] + r[9] === 0, band = (r, c) => [r.slice(0, 3), r.slice(3, 6), r[6], c, r[10]], cut = rays.filter(dark), lit = rays.filter(r => !dark(r));
  gl.uniform1f(Q.u.soft, 1);
  if (cut.length) { gl.blendFunc(gl.ZERO, gl.ONE_MINUS_SRC_COLOR); ribbons(cut.map(r => band(r, [1.6, 1.6, 1.6]))); }      // a ray of no colour takes light away
  if (lit.length) { gl.blendFunc(gl.ONE, gl.ONE); ribbons(lit.map(r => band(r, [r[7], r[8], r[9]]))); }
  const over = overlay();
  if (over.length) { gl.disable(gl.DEPTH_TEST); gl.blendFunc(gl.ONE, gl.ZERO); gl.uniform1f(Q.u.soft, 0); ribbons(over); gl.enable(gl.DEPTH_TEST); }
  gl.disable(gl.BLEND); gl.depthMask(true); gl.bindVertexArray(null);
}
function tri(d) { const g = d.own || d.m; gl.bindVertexArray(g.a); gl.drawElements(gl.TRIANGLES, (d.own ? d.own.n : d.p.faces) * 6, gl.UNSIGNED_INT, d.own ? 0 : d.p.from * 24); }
const rb = gl.createVertexArray(), rbb = gl.createBuffer();
gl.bindVertexArray(rb); gl.bindBuffer(gl.ARRAY_BUFFER, rbb); [[3, 0], [2, 12], [3, 20], [1, 32]].forEach(([c, o], i) => { gl.enableVertexAttribArray(i); gl.vertexAttribPointer(i, c, gl.FLOAT, false, 36, o); }); gl.bindVertexArray(null);
function ribbons(list) {
  const v = [];
  for (const [a, b, w, c, s] of list) {
    const d = [b[0] - a[0], b[1] - a[1], b[2] - a[2]], e = [E[0] - a[0], E[1] - a[1], E[2] - a[2]], n = [d[1] * e[2] - d[2] * e[1], d[2] * e[0] - d[0] * e[2], d[0] * e[1] - d[1] * e[0]], l = Math.hypot(...n) || 1, q = n.map(x => x / l * w);
    const p = (o, k) => v.push(o[0] + q[0] * k, o[1] + q[1] * k, o[2] + q[2] * k, k, s, ...c, 0);
    p(a, -1); p(a, 1); p(b, 1); p(a, -1); p(b, 1); p(b, -1);
  }
  gl.bindVertexArray(rb); gl.bindBuffer(gl.ARRAY_BUFFER, rbb); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(v), gl.STREAM_DRAW); gl.drawArrays(gl.TRIANGLES, 0, v.length / 9);
}
function overlay() {
  const o = [], cross = (p, r, c) => { for (let i = 0; i < 3; i++) { const a = [...p], b = [...p]; a[i] -= r; b[i] += r; o.push([a, b, .12, c, 1]); } };
  if (S.tab !== 'gear' && S.bones && !S.first) {
    const b = J.bones(), n = b.length / 4 - 4, at = i => [b[i * 4], b[i * 4 + 1], b[i * 4 + 2]];
    for (let i = 0; i < n; i++) { if (b[i * 4 + 3] >= 0) o.push([at(b[i * 4 + 3]), at(i), .22, [1, .62, .2], 1]); cross(at(i), .5, [1, 1, 1]); }
    for (let i = n; i < n + 4; i++) if (b[i * 4 + 3] >= 0) cross(at(i), 1.1, b[i * 4 + 3] > .25 ? [1, .25, .2] : [.3, 1, .45]);
  }
  if (S.tab === 'wear' && S.paths) { const f = J.paths(); for (let i = 0; i < f.length; i += 75) { const h = (i / 75 * .381) % 1, c = [0, 1, 2].map(k => .55 + .45 * Math.cos(6.283 * (h + k / 3))); for (let k = 0; k < 24; k++) o.push([f.slice(i + k * 3, i + k * 3 + 3), f.slice(i + k * 3 + 3, i + k * 3 + 6), .16, c, 1]); } }
  if (S.nrm) for (const d of draws) if (d.m.name !== 'player' && !d.own && !d.ghost && d.m.name !== 'floor') for (let i = d.p.from; i < d.p.from + d.p.faces; i++) { const r = d.m.raw, k = i * 25, c = [0, 1, 2].map(j => (r[k + 2 + j] + r[k + 7 + j] + r[k + 12 + j] + r[k + 17 + j]) / 4), e = c.map((x, j) => x + r[k + 22 + j] * 1.2); o.push([M4.at(d.at, ...c), M4.at(d.at, ...e), .05, [1, .85, .2], 1]); }
  return o;
}

/* ---------- controls ---------- */
const sceneNow = () => scenes.find(s => s.id === S.scene) || scenes[0];
function start() { if (S.tab === 'gear') return; J.dress(S.pace, S.seed, S.order); J.stage(S.scene, S.suit); S.t = 0; J.to(0); dirty = true; }
const group = (title, ...k) => [el('h2', { textContent: title }), ...k];
const opts = (list, now, set) => el('div', { className: 'list' }, ...list.map(([v, t]) => el('button', { textContent: t, className: v === now ? 'on' : '', onclick: () => { set(v); side(); dirty = true; } })));
const chips = (list, now, set) => el('div', { className: 'row' }, ...list.map(([v, t]) => el('button', { textContent: t, className: v === now ? 'on' : '', onclick: () => { set(v); side(); dirty = true; } })));
const slide = (title, v, lo, hi, step, set) => { const o = el('output', { textContent: (+v).toFixed(2) }), i = el('input', { type: 'range', min: lo, max: hi, step, value: v, oninput: () => { o.textContent = (+i.value).toFixed(2); set(+i.value); dirty = true; } }); return el('label', { className: 's' }, title, i, o); };
const tick = (title, key, then) => el('label', { className: 'c' }, el('input', { type: 'checkbox', checked: S[key], onchange: e => { S[key] = e.target.checked; dirty = true; then && then(); } }), title);
function side() {
  const L = $('#left'), R = $('#right'), keep = L.scrollTop, keepR = R.scrollTop;
  L.replaceChildren(); R.replaceChildren();
  const suitList = suits.filter(s => !/_[bc]$/.test(s)).map(s => [s, TITLE[s] || s]);
  if (S.tab === 'act') {
    L.append(...group('装甲', opts([...suitList, ['', '不穿装甲']], S.suit, v => { S.suit = v; start(); })));
    L.append(...group('动作', opts(scenes.filter(s => !/^(wear|strip|swap)/.test(s.id)).map(s => [s.id, s.title]), S.scene, v => { S.scene = v; S.first = S.first && !!sceneNow().item; stand(); start(); })));
  }
  if (S.tab === 'wear') {
    L.append(...group('装甲', opts(suitList, S.suit, v => { S.suit = v; start(); })));
    L.append(...group('情境', opts(scenes.filter(s => /^(wear|strip|swap)/.test(s.id)).map(s => [s.id, s.title]), S.scene, v => { S.scene = v; start(); })));
    L.append(...group('飞来的方式', opts([[-1, '这套自己的方式'], [0, '骨架先到，板件长出'], [1, '三个位置收成一个'], [2, '从一点展开']], S.order, v => { S.order = v; start(); })));
    L.append(...group('节奏', slide('快慢', S.pace, .5, 2, .05, v => { S.pace = v; const t = S.t; start(); J.to(t); S.t = t; }), el('div', { className: 'row' }, el('button', { textContent: '换一条飞行路线（' + S.seed + '）', onclick: () => { S.seed++; start(); side(); } }))));
  }
  if (S.tab === 'gear') {
    const pick = v => { S.model = v; S.hide = {}; S.pick = -1; S.gear = {}; S.open = S.apart = 0; S.far = ''; frameModel(); };
    L.append(...group('装甲', opts(suits.map(s => [s, TITLE[s] || s]), S.model, pick)), ...group('工具与武器', opts(items.map(s => [s, TITLE[s] || s]), S.model, pick)));
    const old = Object.keys(byName).filter(n => n.startsWith('old_')); if (old.length) L.append(...group('旧版', opts(old.map(s => [s, TITLE[s] || TITLE[s.slice(4)] && '旧版' + TITLE[s.slice(4)] || s]), S.model, pick)));
  }
  if (S.tab === 'gear') {
    const m = byName[S.model], used = [...new Set(m.parts.flatMap(p => p.gears))].filter(g => g !== 'SHUT'), k = [];
    k.push(slide('拆开', S.apart, 0, 1.5, .01, v => S.apart = v));
    if (/^suit_/.test(S.model)) k.push(slide('机械展开', S.open, 0, 1, .01, v => S.open = v));
    for (const g of used) k.push(slide(GEARNAME[g] || g, S.gear[g] ?? (g === 'FOLD' ? +/eclipse/.test(S.model) : g === 'ENERGY' ? 1 : 0), 0, 1, .01, v => S.gear[g] = v));
    if (/^(old_)?suit_/.test(S.model)) k.push(tick('穿在玩家身上', 'body'));
    L.prepend(...group('摆弄', ...k));
    if (S.model + '_far16' in byName) R.append(...group('远处的精简版', chips([['', '近处'], ['_far16', '中距离'], ['_far26', '远处']], S.far, v => S.far = v)));
    const now = byName[S.model + S.far], t = el('table');
    for (const [a, b] of [['面', now.n], ['组件', now.parts.length], ['方块', now.parts.reduce((s, p) => s + p.blocks, 0)], ['贴图', (now.w || '…') + ' × ' + (now.h || '…')], ['模型字节', Math.round(ASSETS[now.name][0].length * .75)], ['贴图字节', Math.round(ASSETS[now.name][1].length * .75)]]) t.append(el('tr', {}, el('td', { textContent: a }), el('td', { textContent: b })));
    R.append(...group('统计', t));
    R.append(...group('贴图（像素不经缩放滤波）', el('img', { id: 'tex', src: now.png, alt: '贴图' })));
    const box = el('div', { className: 'parts' });
    m.parts.forEach((p, i) => { const d = el('div', { className: S.pick === i ? 'on' : '', style: 'padding-left:' + (p.parent >= 0 ? 14 : 0) + 'px', onclick: e => { if (e.target.type !== 'checkbox') { S.pick = S.pick === i ? -1 : i; dirty = true; side(); } } }, el('input', { type: 'checkbox', checked: !S.hide[p.name], title: '显示', onchange: e => { S.hide[p.name] = !e.target.checked; dirty = true; } }), el('span', { textContent: p.name + ' · ' + p.faces, title: p.bone })); box.append(d); });
    R.append(...group('组件', el('div', { className: 'row' }, el('button', { textContent: '全部显示', onclick: () => { S.hide = {}; dirty = true; side(); } }), el('button', { textContent: '只看选中', onclick: () => { if (S.pick < 0) return; m.parts.forEach((p, i) => { let q = i; while (q >= 0 && q !== S.pick) q = m.parts[q].parent; S.hide[p.name] = q !== S.pick; }); dirty = true; side(); } })), box));
  }
  R.prepend(...group('显示', tick('线框', 'wire'), tick('法线', 'nrm'), ...(S.tab === 'gear' ? [] : [tick('骨骼和手脚目标', 'bones')]), ...(S.tab === 'wear' ? [tick('飞行轨迹', 'paths')] : []), tick('正交投影', 'ortho')));
  if (S.tab !== 'gear') R.append(...group('实时', el('table', { id: 'live' })));
  if (S.tab === 'wear') R.append(...group('每个组件的时间', el('canvas', { id: 'tracks' })));
  L.scrollTop = keep; R.scrollTop = keepR;
  $('#foot').hidden = S.tab === 'gear';
  const v = $('#views'); v.replaceChildren(...[['正面', 0, 4], ['四分之三', 35, 10], ['侧面', 90, 4], ['背面', 180, 6], ['背后四分之三', 215, 12], ['俯视', 30, 55]].map(([t, y, p]) => el('button', { textContent: t, onclick: () => { S.yaw = y; S.pitch = p; S.first = false; dirty = true; side(); } })));
  if (S.tab === 'act' && sceneNow().item) v.append(el('button', { textContent: '第一人称', className: S.first ? 'on' : '', onclick: () => { S.first = !S.first; dirty = true; side(); } }));
}
function stand() {
  if (S.tab === 'act' && /^(nano|quantum|wrench)$/.test(S.scene)) { S.at = [0, 17, 19]; S.dist = 116; S.yaw = S.scene === 'wrench' ? -118 : -72; S.pitch = S.scene === 'wrench' ? 16 : 10; return; }       // what they work on stands in front of them
  const i = S.tab === 'act' && sceneNow().item, w = S.tab === 'act' && /^(drill|iridium|saw)$/.test(S.scene); S.at = [0, w ? 14 : 16, w ? 20 : i ? 6 : 0]; S.dist = S.tab === 'wear' ? 126 : w ? 124 : i ? 110 : 100; S.yaw = w ? 122 : 32; S.pitch = w ? 14 : 10; }
function frameModel() {
  const m = byName[S.model], lo = [1e9, 1e9, 1e9], hi = [-1e9, -1e9, -1e9];
  for (let i = 0; i < m.n; i++) for (let c = 0; c < 4; c++) for (let d = 0; d < 3; d++) { const v = m.raw[i * 25 + 2 + c * 5 + d]; lo[d] = Math.min(lo[d], v); hi[d] = Math.max(hi[d], v); }
  S.at = lo.map((v, i) => (v + hi[i]) / 2); S.dist = Math.max(20, Math.hypot(...lo.map((v, i) => hi[i] - v)) * 2.3);
}
function live() {
  const t = $('#live'); if (!t || !document.body.classList.contains('debug')) return;
  const [a, ...rest] = J.state().split('\n'), v = a.split('|'), b = J.bones(), n = b.length / 4 - 4, miss = i => b[(n + i) * 4 + 3] < 0 ? '—' : b[(n + i) * 4 + 3].toFixed(2) + ' px';
  t.replaceChildren(...[['左肘 / 右肘', v[0] + '° / ' + v[1] + '°'], ['左膝 / 右膝', v[2] + '° / ' + v[3] + '°'], ['步态相位', v[4] + '%'], ['握法', v[5]], ['左手 / 右手离目标', miss(0) + ' / ' + miss(1)], ['左脚 / 右脚离目标', miss(2) + ' / ' + miss(3)], ['面 / 绘制', cost.faces + ' / ' + cost.calls]].map(([x, y]) => el('tr', {}, el('td', { textContent: x }), el('td', { textContent: y }))));
  const c = $('#tracks'); if (!c || !rest.length) return;
  const w = c.clientWidth, h = rest.length * 15 + 4, r = devicePixelRatio || 1; c.style.height = h + 'px'; c.width = w * r; c.height = h * r;
  const g = c.getContext('2d'), end = Math.max(...rest.map(l => { const q = l.split('|'); return +q[1] + +q[2]; })); g.scale(r, r); g.font = '10px sans-serif';
  rest.forEach((l, i) => { const [name, s, len, at] = l.split('|'), x = s / end * w, k = len / end * w, y = i * 15 + 2; g.fillStyle = '#3a434b'; g.fillRect(x, y, k, 11); g.fillStyle = at >= 1 ? '#8fa0ad' : '#dfe6eb'; g.fillRect(x, y, k * at, 11); for (const m of [.56, .76, .93]) { g.fillStyle = '#15181b'; g.fillRect(x + k * m, y, 1, 11); } g.fillStyle = '#e6e9ec'; const tw = g.measureText(name).width; g.fillText(name, x + k + tw + 4 > w ? Math.max(0, x - tw - 4) : x + k + 4, y + 9); });
}
document.querySelectorAll('[data-tab]').forEach(b => b.onclick = () => { S.tab = b.dataset.tab; document.querySelectorAll('[data-tab]').forEach(o => o.classList.toggle('on', o === b)); S.first = false; S.pick = -1; if (S.tab === 'gear') { S.yaw = 35; S.pitch = 10; frameModel(); } else { if (S.tab === 'wear' && !/^(wear|strip|swap)/.test(S.scene)) S.scene = 'wear'; if (S.tab === 'act' && /^(wear|strip|swap)/.test(S.scene)) S.scene = 'drill'; if (S.tab === 'wear' && !S.suit) S.suit = 'suit_nano'; stand(); start(); } side(); dirty = true; });
document.querySelectorAll('[data-look]').forEach(b => b.onclick = () => { S.look = +b.dataset.look; document.querySelectorAll('[data-look]').forEach(o => o.classList.toggle('on', o === b)); dirty = true; });
$('#debug').onclick = e => { e.target.classList.toggle('on', document.body.classList.toggle('debug')); dirty = true; };
const playing = on => { S.play = on; $('#play').textContent = on ? '暂停' : '播放'; };
$('#play').onclick = () => playing(!S.play);
const seek = t => { S.t = Math.max(0, Math.min(sceneNow().s, t)); J.to(S.t); dirty = true; };
$('#back').onclick = () => { playing(false); seek(S.t - 1 / 30); };
$('#fwd').onclick = () => { playing(false); seek(S.t + 1 / 30); };
$('#speed').onchange = e => S.speed = +e.target.value;
$('#scrub').oninput = e => { playing(false); seek(e.target.value * sceneNow().s); };
const touch = new Map(); let pinch = 0;
cv.addEventListener('pointerdown', e => { cv.setPointerCapture(e.pointerId); touch.set(e.pointerId, [e.clientX, e.clientY]); pinch = 0; });
cv.addEventListener('pointermove', e => { const o = touch.get(e.pointerId); if (!o) return; const dx = e.clientX - o[0], dy = e.clientY - o[1]; touch.set(e.pointerId, [e.clientX, e.clientY]); if (touch.size === 2) { const [a, b] = [...touch.values()], d = Math.hypot(a[0] - b[0], a[1] - b[1]); if (pinch) S.dist = Math.max(8, Math.min(500, S.dist * pinch / d)); pinch = d; } else if (e.buttons === 2 || e.shiftKey) { const k = S.dist / cv.clientHeight * .5, y = S.yaw * Math.PI / 180; S.at = [S.at[0] - Math.cos(y) * dx * k, S.at[1] + dy * k, S.at[2] + Math.sin(y) * dx * k]; } else { S.yaw -= dx * .45; S.pitch = Math.max(-89, Math.min(89, S.pitch + dy * .35)); } dirty = true; });
for (const t of ['pointerup', 'pointercancel']) cv.addEventListener(t, e => { touch.delete(e.pointerId); pinch = 0; });
cv.addEventListener('contextmenu', e => e.preventDefault());
cv.addEventListener('wheel', e => { e.preventDefault(); S.dist = Math.max(8, Math.min(500, S.dist * Math.exp(e.deltaY * .0012))); dirty = true; }, { passive: false });
addEventListener('keydown', e => { if (/INPUT|SELECT/.test(e.target.tagName)) return; if (e.key === ' ') { e.preventDefault(); playing(!S.play); } if (e.key === ',') $('#back').click(); if (e.key === '.') $('#fwd').click(); });
addEventListener('resize', () => dirty = true);
let last = 0, sizeWas = '';
function loop(now) {
  requestAnimationFrame(loop);
  const dt = Math.min(.05, (now - last) / 1000); last = now;
  const z = cv.clientWidth + 'x' + cv.clientHeight; if (z !== sizeWas) { sizeWas = z; dirty = true; }
  if (S.tab !== 'gear' && S.play) { const s = sceneNow().s; S.t += dt * S.speed; if (S.t > s + .6) start(); else J.to(Math.min(S.t, s)); dirty = true; }
  if (dirty) { dirty = false; read(); paint(); live(); if (S.tab !== 'gear') { const s = sceneNow().s, t = Math.min(S.t, s); if (document.activeElement !== $('#scrub') || S.play) $('#scrub').value = t / s; $('#clock').textContent = t.toFixed(2) + ' / ' + s.toFixed(1) + ' 秒'; $('#note').textContent = sceneNow().title; } else $('#note').textContent = TITLE[S.model] || TITLE[S.model.replace('old_', '')] || S.model; }
}
window.LAB = S; window.labRefresh = () => { side(); dirty = true; };
stand(); start(); side(); requestAnimationFrame(loop);
