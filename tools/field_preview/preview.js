// Draws one frame of tools/field_preview/src with the shaders of the mod. The passes are those of FieldPipeline.java.
const ROOT = '/src/main/resources/assets/mio_icif/', FIELD = ROOT + 'shaders/field/';
const canvas = document.getElementById('view'), log = document.getElementById('log');
const gl = canvas.getContext('webgl2', {antialias: false, preserveDrawingBuffer: true, alpha: false});
const say = s => { log.textContent += s + '\n'; };
if (!gl.getExtension('EXT_color_buffer_float')) say('no float targets');

// ---------------------------------------------------------------- programs
const HEAD = '#version 300 es\nprecision highp float;\nprecision highp int;\nprecision highp sampler2D;\n';
const texts = {};
const text = async name => texts[name] ??= await (await fetch(FIELD + name)).text();
async function source(name) {
  let s = (await text(name)).replace('#version 150', '');
  return HEAD + s.replace('#include field', await text('field.glsl'));
}
function compile(type, src, name) {
  const s = gl.createShader(type);
  gl.shaderSource(s, src);
  gl.compileShader(s);
  if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) say(name + ': ' + gl.getShaderInfoLog(s));
  return s;
}
function link(vs, fs, name) {
  const p = gl.createProgram();
  gl.attachShader(p, compile(gl.VERTEX_SHADER, vs, name + '.vsh'));
  gl.attachShader(p, compile(gl.FRAGMENT_SHADER, fs, name + '.fsh'));
  ['Position', 'Color', 'P0', 'P1', 'P2'].forEach((a, i) => gl.bindAttribLocation(p, i, a));
  gl.linkProgram(p);
  if (!gl.getProgramParameter(p, gl.LINK_STATUS)) say(name + ': ' + gl.getProgramInfoLog(p));
  const at = {};
  return {use: () => gl.useProgram(p), u: n => n in at ? at[n] : at[n] = gl.getUniformLocation(p, n)};
}
const programs = {};
async function program(vertex, fragment) { return programs[vertex + fragment] ??= link(await source(vertex + '.vsh'), await source(fragment + '.fsh'), fragment); }

const WORLD_VS = `${HEAD}
in vec3 Position; in vec2 Face; uniform mat4 ViewProj; uniform vec3 Shift; out vec3 vPos; flat out vec2 vFace; out vec3 vRel;
void main() { vPos = Position; vFace = Face; vRel = Position + Shift; gl_Position = ViewProj * vec4(vRel, 1.0); }`;
const WORLD_FS = `${HEAD}
in vec3 vPos; flat in vec2 vFace; in vec3 vRel; uniform vec3 Sky; uniform vec3 Sun; uniform float Lamp; out vec4 o;
float h(vec3 p) { p = fract(p * 0.1031); p += dot(p, p.yzx + 33.33); return fract((p.x + p.y) * p.z); }
void main() {
  float face = vFace.x, b = vFace.y;
  vec2 uv = face < 1.5 ? vPos.xz : face < 3.5 ? vPos.xy : vPos.zy;
  vec3 px = vec3(floor(uv * 16.0), face * 7.0 + b);
  float n = h(px), n2 = h(floor(vec3(uv * 8.0, b)));
  vec3 c = b == 0.0 ? (face == 1.0 ? vec3(0.36, 0.55, 0.22) : fract(uv.y) > 0.80 - 0.1 * n ? vec3(0.36, 0.55, 0.22) : vec3(0.47, 0.34, 0.23)) : b == 1.0 ? vec3(0.47, 0.34, 0.23)
    : b == 2.0 ? vec3(0.48) : b == 3.0 ? vec3(0.86, 0.80, 0.60) : b == 4.0 ? vec3(0.16, 0.30, 0.62) : b == 5.0 ? vec3(0.38, 0.29, 0.17) : b == 6.0 ? vec3(0.20, 0.40, 0.13)
    : b == 7.0 ? vec3(0.52, 0.52, 0.54) : vec3(1.0, 0.86, 0.55);
  if (b == 7.0) { vec2 g = fract(uv * vec2(1.0, 2.0) + vec2(floor(uv.y * 2.0) * 0.5, 0.0)); c *= min(g.x, g.y) < 0.07 ? 0.72 : 1.0; }
  c *= 0.82 + 0.26 * n + 0.10 * n2;
  float s = face == 1.0 ? 1.0 : face == 0.0 ? 0.5 : face < 3.5 ? 0.8 : 0.62;
  c = b == 8.0 ? c * (0.5 + Lamp) : c * s * Sun;
  o = vec4(mix(c, Sky, smoothstep(110.0, 210.0, length(vRel))), 1.0);
}`;
const MODEL_VS = `${HEAD}
in vec3 Position; in vec3 Normal; in vec3 Uv; uniform mat4 ViewProj; out vec3 vN; out vec3 vUv;
void main() { vN = Normal; vUv = Uv; gl_Position = ViewProj * vec4(Position, 1.0); }`;
const MODEL_FS = `${HEAD}
in vec3 vN; in vec3 vUv; uniform sampler2D Quantum; uniform sampler2D Nano; uniform vec3 Sun; uniform float Lamp; out vec4 o;
void main() {
  vec4 c = vUv.z < 0.5 ? texture(Quantum, vUv.xy) : vUv.z < 1.5 ? texture(Nano, vUv.xy) : vUv.z < 2.5 ? vec4(0.10, 0.11, 0.13, 1.0) : vec4(0.62, 0.42, 0.22, 1.0);
  if (c.a < 0.1) discard;
  vec3 n = normalize(vN);
  float l = min(1.0, 0.4 + 0.6 * max(0.0, dot(n, normalize(vec3(0.2, 1.0, -0.7)))) + 0.6 * max(0.0, dot(n, normalize(vec3(-0.2, 1.0, 0.7)))));
  o = vec4(c.rgb * l * max(Sun, vec3(Lamp * 0.25)), 1.0);
}`;
const SKY_FS = `${HEAD}
in vec2 vUv; uniform mat4 InvViewProj; uniform vec3 Sky; uniform vec3 Zenith; uniform float Stars; out vec4 o;
float h(vec3 p) { p = fract(p * 0.1031); p += dot(p, p.yzx + 33.33); return fract((p.x + p.y) * p.z); }
void main() {
  vec4 p = InvViewProj * vec4(vUv * 2.0 - 1.0, 0.9, 1.0); vec3 d = normalize(p.xyz / p.w);
  vec3 c = mix(Sky, Zenith, smoothstep(-0.02, 0.5, d.y));
  vec3 q = floor(d * 170.0); c += Stars * step(0.9975, h(q)) * h(q + 3.0);
  if (d.y > 0.03) { vec2 u = floor(d.xz / d.y * 9.0); float k = step(0.72, h(vec3(floor(u * 0.5), 1.0)) * 0.6 + h(vec3(floor(u * 0.22), 2.0)) * 0.55); c = mix(c, Sky + 0.12 * (1.0 - Stars), k * 0.8 * smoothstep(0.03, 0.2, d.y)); }
  o = vec4(c, 1.0);
}`;
const COPY_FS = `${HEAD} in vec2 vUv; uniform sampler2D Source; out vec4 o; void main() { o = texture(Source, vUv); }`;
function plain(vs, fs, name, attributes) {
  const p = gl.createProgram();
  gl.attachShader(p, compile(gl.VERTEX_SHADER, vs, name));
  gl.attachShader(p, compile(gl.FRAGMENT_SHADER, fs, name));
  attributes.forEach((a, i) => gl.bindAttribLocation(p, i, a));
  gl.linkProgram(p);
  if (!gl.getProgramParameter(p, gl.LINK_STATUS)) say(name + ': ' + gl.getProgramInfoLog(p));
  return {use: () => gl.useProgram(p), u: n => gl.getUniformLocation(p, n)};
}
const SCREEN = await source('screen.vsh');
const world = plain(WORLD_VS, WORLD_FS, 'world', ['Position', 'Face']), model = plain(MODEL_VS, MODEL_FS, 'model', ['Position', 'Normal', 'Uv']), sky = plain(SCREEN, SKY_FS, 'sky', ['Position']);

// ---------------------------------------------------------------- targets
let W = 0, H = 0, T = {};
function texture(w, h, internal, format, type, filter) {
  const t = gl.createTexture();
  gl.bindTexture(gl.TEXTURE_2D, t);
  gl.texImage2D(gl.TEXTURE_2D, 0, internal, w, h, 0, format, type, null);
  for (const [k, v] of [[gl.TEXTURE_MIN_FILTER, filter], [gl.TEXTURE_MAG_FILTER, filter], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v);
  return t;
}
function target(w, h, kind) {
  const f = gl.createFramebuffer(), t = kind === 'color' ? texture(w, h, gl.RGBA8, gl.RGBA, gl.UNSIGNED_BYTE, gl.LINEAR) : texture(w, h, gl.RGBA16F, gl.RGBA, gl.HALF_FLOAT, gl.LINEAR);
  gl.bindFramebuffer(gl.FRAMEBUFFER, f);
  gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, t, 0);
  const out = {f, t, w, h};
  if (kind === 'color') {
    out.depth = texture(w, h, gl.DEPTH_COMPONENT24, gl.DEPTH_COMPONENT, gl.UNSIGNED_INT, gl.NEAREST);
    gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.TEXTURE_2D, out.depth, 0);
  }
  return out;
}
function resize(w, h) {
  if (w === W && h === H) return;
  canvas.width = W = w;
  canvas.height = H = h;
  T = {scene: target(w, h, 'color'), light: target(w, h), warp: target(w >> 1, h >> 1), down: []};
  for (let i = 0, a = w >> 1, b = h >> 1; i < 5; i++, a >>= 1, b >>= 1) T.down.push(target(Math.max(1, a), Math.max(1, b)));
}

// ---------------------------------------------------------------- data
async function image(url) {
  const i = new Image();
  i.src = url;
  await i.decode();
  const t = gl.createTexture();
  gl.bindTexture(gl.TEXTURE_2D, t);
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, i);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
  return t;
}
const quantumTexture = await image(ROOT + 'textures/models/armor/quantum_chestplate.png'), nanoTexture = await image(ROOT + 'textures/models/armor/nano_chestplate.png');
function mesh(sizes) {
  const v = gl.createVertexArray(), b = gl.createBuffer(), stride = sizes.reduce((a, c) => a + c, 0) * 4;
  gl.bindVertexArray(v);
  gl.bindBuffer(gl.ARRAY_BUFFER, b);
  sizes.reduce((at, n, i) => { gl.enableVertexAttribArray(i); gl.vertexAttribPointer(i, n, gl.FLOAT, false, stride, at); return at + n * 4; }, 0);
  return {v, fill(data) { gl.bindVertexArray(v); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, data, gl.STREAM_DRAW); }, count: 0};
}
const worldMesh = mesh([3, 2]), modelMesh = mesh([3, 3, 3]), fieldMesh = mesh([3, 4, 4, 4, 4]), screenMesh = mesh([3]);
screenMesh.fill(new Float32Array([-1, -1, 0, 3, -1, 0, -1, 3, 0]));
const worldData = new Float32Array(await (await fetch('/world')).arrayBuffer());
worldMesh.fill(worldData);

// ---------------------------------------------------------------- matrices (column major)
const mul = (a, b) => { const o = new Float32Array(16); for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) for (let k = 0; k < 4; k++) o[c * 4 + r] += a[k * 4 + r] * b[c * 4 + k]; return o; };
function perspective(fov, aspect, near, far) { const f = 1 / Math.tan(fov * Math.PI / 360); return new Float32Array([f / aspect, 0, 0, 0, 0, f, 0, 0, 0, 0, (far + near) / (near - far), -1, 0, 0, 2 * far * near / (near - far), 0]); }
function view(d, u) { const s = [d[1] * u[2] - d[2] * u[1], d[2] * u[0] - d[0] * u[2], d[0] * u[1] - d[1] * u[0]]; return new Float32Array([s[0], u[0], -d[0], 0, s[1], u[1], -d[1], 0, s[2], u[2], -d[2], 0, 0, 0, 0, 1]); }
function invert(m) {   // of a perspective times a rotation, by elimination
  const a = Array.from({length: 4}, (_, r) => [...[0, 1, 2, 3].map(c => m[c * 4 + r]), ...[0, 1, 2, 3].map(c => c === r ? 1 : 0)]);
  for (let i = 0; i < 4; i++) {
    let p = i;
    for (let r = i; r < 4; r++) if (Math.abs(a[r][i]) > Math.abs(a[p][i])) p = r;
    [a[i], a[p]] = [a[p], a[i]];
    const k = a[i][i];
    a[i] = a[i].map(x => x / k);
    for (let r = 0; r < 4; r++) if (r !== i) { const f = a[r][i]; a[r] = a[r].map((x, c) => x - f * a[i][c]); }
  }
  const o = new Float32Array(16);
  for (let r = 0; r < 4; r++) for (let c = 0; c < 4; c++) o[c * 4 + r] = a[r][4 + c];
  return o;
}

// ---------------------------------------------------------------- one frame
const SKIES = {
  day: {sky: [0.72, 0.84, 1.0], zenith: [0.45, 0.65, 1.0], sun: [1, 1, 1], stars: 0, lamp: 0.5},
  dusk: {sky: [0.86, 0.52, 0.36], zenith: [0.18, 0.20, 0.42], sun: [0.55, 0.44, 0.46], stars: 0.3, lamp: 0.8},
  night: {sky: [0.03, 0.04, 0.08], zenith: [0.01, 0.012, 0.03], sun: [0.17, 0.19, 0.28], stars: 1, lamp: 1},
};
const bind = (unit, t) => { gl.activeTexture(gl.TEXTURE0 + unit); gl.bindTexture(gl.TEXTURE_2D, t); };
function into(t) { gl.bindFramebuffer(gl.FRAMEBUFFER, t ? t.f : null); gl.viewport(0, 0, t ? t.w : W, t ? t.h : H); }
const screen = () => { gl.bindVertexArray(screenMesh.v); gl.drawArrays(gl.TRIANGLES, 0, 3); };

export async function frame(options) {
  const o = {scene: 'hover', t: 1, eye: 'tp', sky: 'day', w: 1280, h: 720, effects: true, ...options};
  const query = new URLSearchParams(Object.entries(o).filter(([k]) => !['w', 'h', 'sky', 'effects'].includes(k)));
  const data = await (await fetch('/frame?' + query)).arrayBuffer();
  const size = new DataView(data).getUint32(0, true), head = JSON.parse(new TextDecoder().decode(new Uint8Array(data, 4, size))), floats = new Float32Array(data, 4 + size);
  resize(o.w, o.h);
  const near = 0.05, vp = mul(perspective(head.fov, W / H, near, 1024), view(head.look, head.up)), inv = invert(vp), s = SKIES[o.sky], e = head.eye;

  // the world
  into(T.scene);
  gl.disable(gl.BLEND);
  gl.enable(gl.DEPTH_TEST);
  gl.depthMask(true);
  gl.clearDepth(1);
  gl.clear(gl.DEPTH_BUFFER_BIT);
  gl.disable(gl.DEPTH_TEST);
  gl.disable(gl.CULL_FACE);
  sky.use();
  gl.uniformMatrix4fv(sky.u('InvViewProj'), false, inv);
  gl.uniform3fv(sky.u('Sky'), s.sky);
  gl.uniform3fv(sky.u('Zenith'), s.zenith);
  gl.uniform1f(sky.u('Stars'), s.stars);
  screen();
  gl.enable(gl.DEPTH_TEST);
  world.use();
  gl.uniformMatrix4fv(world.u('ViewProj'), false, vp);
  gl.uniform3fv(world.u('Sky'), s.sky);
  gl.uniform3fv(world.u('Sun'), s.sun);
  gl.uniform1f(world.u('Lamp'), s.lamp);
  gl.bindVertexArray(worldMesh.v);
  const cx = Math.floor(e[0] / 128), cz = Math.floor(e[2] / 128);
  for (let i = -2; i <= 2; i++) for (let j = -2; j <= 2; j++) {
    gl.uniform3f(world.u('Shift'), (cx + i) * 128 - e[0], -e[1], (cz + j) * 128 - e[2]);
    gl.drawArrays(gl.TRIANGLES, 0, worldData.length / 5);
  }
  if (head.model[1] > 0) {
    model.use();
    bind(0, quantumTexture);
    bind(1, nanoTexture);
    gl.uniform1i(model.u('Quantum'), 0);
    gl.uniform1i(model.u('Nano'), 1);
    gl.uniformMatrix4fv(model.u('ViewProj'), false, vp);
    gl.uniform3fv(model.u('Sun'), s.sun);
    gl.uniform1f(model.u('Lamp'), s.lamp);
    modelMesh.fill(floats.subarray(head.model[0], head.model[0] + head.model[1] * 9));
    gl.drawArrays(gl.TRIANGLES, 0, head.model[1]);
  }

  // the field
  gl.disable(gl.DEPTH_TEST);
  gl.depthMask(false);
  const pixel = 2 * Math.tan(head.fov * Math.PI / 360);
  const common = (p, w, h) => {
    gl.uniformMatrix4fv(p.u('ViewProj'), false, vp);
    gl.uniformMatrix4fv(p.u('InvViewProj'), false, inv);
    gl.uniform2f(p.u('TargetSize'), w, h);
    gl.uniform1f(p.u('PixelAngle'), pixel / h);
    gl.uniform1f(p.u('Time'), head.time);
    gl.uniform1i(p.u('SceneDepth'), 0);
    bind(0, T.scene.depth);
  };
  gl.enable(gl.BLEND);
  let bends = false;
  for (const [name, t] of [['LIGHT', T.light], ['WARP', T.warp]]) {
    into(t);
    gl.clearColor(0, 0, 0, 0);
    gl.clear(gl.COLOR_BUFFER_BIT);
    if (name === 'LIGHT') gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA); else gl.blendFunc(gl.ONE, gl.ONE);
    for (const m of head.meshes) {
      if (m.target !== name || !m.count || !o.effects) continue;
      if (name === 'WARP') bends = true;
      const p = await program(m.vertex, m.fragment);
      into(t);
      p.use();
      common(p, t.w, t.h);
      gl.uniform4fv(p.u('Impact'), floats.subarray(head.hits, head.hits + 192));
      gl.uniform4fv(p.u('ImpactGain'), floats.subarray(head.hits + 192, head.hits + 384));
      gl.uniform1f(p.u('Steps'), 26);
      if (m.volume) { gl.enable(gl.CULL_FACE); gl.cullFace(gl.BACK); } else gl.disable(gl.CULL_FACE);
      fieldMesh.fill(floats.subarray(m.first, m.first + m.count * 19));
      gl.drawArrays(gl.TRIANGLES, 0, m.count);
    }
  }
  gl.disable(gl.CULL_FACE);

  // the glow
  gl.disable(gl.BLEND);
  const down = await program('screen', 'bloom_down'), up = await program('screen', 'bloom_up');
  down.use();
  gl.uniform1i(down.u('Source'), 0);
  T.down.forEach((t, i) => {
    const from = i ? T.down[i - 1] : T.light;
    into(t);
    bind(0, from.t);
    gl.uniform2f(down.u('Texel'), 1 / from.w, 1 / from.h);
    gl.uniform1f(down.u('First'), i ? 0 : 1);
    screen();
  });
  gl.enable(gl.BLEND);
  gl.blendFunc(gl.ONE, gl.ONE);
  up.use();
  gl.uniform1i(up.u('Source'), 0);
  for (let i = T.down.length - 1; i > 0; i--) {
    into(T.down[i - 1]);
    bind(0, T.down[i].t);
    gl.uniform2f(up.u('Texel'), 1 / T.down[i].w, 1 / T.down[i].h);
    gl.uniform1f(up.u('Gain'), 0.75);
    screen();
  }
  gl.disable(gl.BLEND);

  // together
  const r = await program('screen', 'resolve');
  into(null);
  r.use();
  common(r, W, H);
  [['Scene', T.scene.t], ['Light', T.light.t], ['Bloom', T.down[0].t], ['Warp', T.warp.t]].forEach(([n, t], i) => { bind(i + 1, t); gl.uniform1i(r.u(n), i + 1); });
  gl.uniform4fv(r.u('Flow'), o.effects ? head.flow : [0, 0, 0, 0]);
  gl.uniform4fv(r.u('Body'), head.body);
  gl.uniform4fv(r.u('Optics'), o.effects ? head.optics : [0, 0, 0, 0]);
  gl.uniform4fv(r.u('Grade'), o.effects ? [head.grade[0], head.grade[1], head.grade[2] * 0.16, 1.0] : [0, 0, 0, 1]);
  gl.uniform1f(r.u('HasWarp'), bends ? 1 : 0);
  screen();
  head.words = o.hud ? await visor(o) : [];
  const error = gl.getError();
  if (error) say('gl error ' + error);
  return head;
}

/** The visor over the picture, as VisorCanvas.java draws it; returns the words, which the page writes itself. */
async function visor(o) {
  const data = await (await fetch('/hud?' + new URLSearchParams({hud: o.hud, t: o.t, w: W, h: H, ...(o.gui ? {gui: o.gui} : {}), ...(o.size ? {size: o.size} : {})}))).arrayBuffer();
  const size = new DataView(data).getUint32(0, true), head = JSON.parse(new TextDecoder().decode(new Uint8Array(data, 4, size))), floats = new Float32Array(data, 4 + size);
  const marks = await program('hud', 'hud'), rim = await program('hud', 'rim');
  into(null);
  gl.disable(gl.CULL_FACE);
  gl.enable(gl.BLEND);
  gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
  const use = p => {
    p.use();
    gl.uniform2f(p.u('TargetSize'), W, H);
    gl.uniform2f(p.u('Slip'), 0, 0);
    gl.uniform1f(p.u('Time'), o.t);
    gl.uniform1f(p.u('PixelScale'), head.unit);
    gl.uniform1f(p.u('Clarity'), o.clarity ?? head.clarity);
    gl.uniform1f(p.u('Grain'), 18);
    gl.uniform4fv(p.u('Front'), head.front);
    gl.uniform1f(p.u('Wake'), head.wake);
    gl.uniform4f(p.u('Tint'), 0, 0, 0, 0);
    gl.uniform4fv(p.u('Strokes'), floats.subarray(head.strokes, head.strokes + 176 * 4));
  };
  const some = (first, count) => { if (count) { fieldMesh.fill(floats.subarray(first, first + count * 19)); gl.drawArrays(gl.TRIANGLES, 0, count); } };
  use(rim);
  some(...head.rim);
  use(marks);
  for (const [a, n, b, m] of head.layers) { some(a, n); some(b, m); }
  gl.disable(gl.BLEND);
  return {list: head.words, gui: head.gui};
}

/** Words, and where the game has its own things: hotbar, hearts, crosshair. */
function overlay(g, x, y, w, h, words) {
  if (!words.list) return;
  const u = words.gui, mid = x + w / 2, foot = y + h;
  g.save();
  g.fillStyle = 'rgba(20,20,20,.55)';
  g.strokeStyle = 'rgba(190,190,190,.7)';
  g.lineWidth = Math.max(1, u);
  for (let i = 0; i < 9; i++) { g.fillRect(mid + (-91 + i * 20) * u, foot - 22 * u, 21 * u, 21 * u); g.strokeRect(mid + (-90.5 + i * 20) * u, foot - 21.5 * u, 20 * u, 20 * u); }
  for (let i = 0; i < 10; i++) { g.fillStyle = 'rgba(200,30,30,.9)'; g.fillRect(mid + (-90 + i * 8) * u, foot - 38 * u, 7 * u, 7 * u); g.fillStyle = 'rgba(150,100,50,.9)'; g.fillRect(mid + (12 + i * 8) * u, foot - 38 * u, 7 * u, 7 * u); }
  g.fillStyle = 'rgba(120,230,60,.8)';
  g.fillRect(mid - 91 * u, foot - 28 * u, 182 * u, 4 * u);
  g.fillStyle = 'rgba(255,255,255,.8)';
  g.fillRect(mid - 4.5 * u, y + h / 2 - .5 * u, 9 * u, u);
  g.fillRect(mid - .5 * u, y + h / 2 - 4.5 * u, u, 9 * u);
  for (const [text, tx, ty, step, rgb, a] of words.list) {
    let at = x + tx;
    g.fillStyle = `rgba(${rgb >> 16 & 255},${rgb >> 8 & 255},${rgb & 255},${a})`;
    for (const c of text) {
      const wide = c.codePointAt(0) >= 0x2000;
      g.font = `${(wide ? 15 : 13) * step}px ${wide ? '"PingFang SC"' : 'Menlo'}`;
      g.fillText(c, at, y + ty + 13 * step);
      at += (wide ? 18 : 8) * step;
    }
  }
  g.restore();
}

/** Several frames in one picture, saved by the server. shots: options of frame(). */
export async function sheet(name, shots, columns = 2, w = 960, h = 540) {
  const c = document.createElement('canvas'), g = c.getContext('2d');
  c.width = w * columns;
  c.height = h * Math.ceil(shots.length / columns);
  for (let i = 0; i < shots.length; i++) {
    const head = await frame({...shots[i], w, h});
    const x = i % columns * w, y = Math.floor(i / columns) * h;
    g.drawImage(canvas, x, y);
    overlay(g, x, y, w, h, head.words);
    g.fillStyle = '#fff';
    g.font = '15px sans-serif';
    g.fillText(`${head.note} t=${shots[i].t} ${shots[i].eye ?? 'tp'} ${shots[i].sky ?? 'day'}`, x + 10, y + h - 12);
  }
  const blob = await new Promise(done => c.toBlob(done, 'image/png'));
  await fetch('/shot?name=' + name, {method: 'POST', body: blob});
  return log.textContent;
}
/** The same shots side by side, picture by picture: <name>00000.png and so on. tools/advent/film.swift makes a film of them. */
export async function film(name, shots, from, to, rate = 30, columns = 2, w = 640, h = 360) {
  const c = document.createElement('canvas'), g = c.getContext('2d');
  c.width = w * columns;
  c.height = h * Math.ceil(shots.length / columns);
  const count = Math.round((to - from) * rate);
  for (let n = 0; n < count; n++) {
    for (let i = 0; i < shots.length; i++) {
      const head = await frame({...shots[i], t: from + n / rate, w, h}), x = i % columns * w, y = Math.floor(i / columns) * h;
      g.drawImage(canvas, x, y);
      overlay(g, x, y, w, h, head.words);
      g.fillStyle = 'rgba(0,0,0,.5)';
      g.font = '600 17px "PingFang SC",sans-serif';
      g.fillRect(x + 12, y + 12, g.measureText(shots[i].title).width + 20, 30);
      g.fillStyle = '#fff';
      g.fillText(shots[i].title, x + 22, y + 33);
    }
    const blob = await new Promise(done => c.toBlob(done, 'image/png'));
    await fetch('/shot?name=' + name + String(n).padStart(5, '0'), {method: 'POST', body: blob});
    window.filmed = n + 1;
  }
  window.filmed = 'done ' + count;
}
window.preview = {frame, sheet, film, log};

// ---------------------------------------------------------------- the page
const $ = id => document.getElementById(id);
for (const n of await (await fetch('/scenes')).json()) $('scene').append(new Option(n, n));
let playing = false, busy = false;
async function show() {
  if (busy) return;
  busy = true;
  $('at').textContent = (+$('time').value).toFixed(2) + ' s';
  await frame({scene: $('scene').value, t: $('time').value, eye: $('eye').value, sky: $('sky').value});
  busy = false;
}
for (const id of ['scene', 'eye', 'sky', 'time']) $(id).addEventListener('input', show);
$('play').onclick = () => { playing = !playing; $('play').textContent = playing ? 'stop' : 'play'; };
let last = 0;
requestAnimationFrame(async function tick(now) {
  if (playing) {
    $('time').value = (+$('time').value + Math.min(0.1, (now - last) / 1000)) % 4;
    await show();
  }
  last = now;
  requestAnimationFrame(tick);
});
await show();
// #name=<picture>&shots=<JSON list of frame() options>[&columns=n]: draws a sheet at once, for a browser without a window
const asked = new URLSearchParams(location.hash.slice(1));
if (asked.has('shots')) await sheet(asked.get('name') ?? 'sheet', JSON.parse(asked.get('shots')), +(asked.get('columns') ?? 2));
window.ready = true;
