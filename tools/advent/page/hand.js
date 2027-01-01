// The things in the hand: each group of faces at the place the server gives, for the eye of the one who holds it and for the others.
const canvas = document.getElementById('view'), gl = new THREE.WebGLRenderer({ canvas, antialias: true, preserveDrawingBuffer: true }); gl.setPixelRatio(Math.min(2, devicePixelRatio));
const scene = new THREE.Scene(), cam = new THREE.PerspectiveCamera(40, 1, .02, 200); scene.background = new THREE.Color(0x6e7780);
const heldFrag = `precision highp float; uniform sampler2D map; uniform vec3 tint; uniform float full,heat; varying vec2 vU; varying vec3 vW,vN; varying float vG;
void main(){ vec4 t=texture2D(map,vU); if(t.a<.1) discard; vec3 n=normalize(vN); float a=max(0.,dot(n,normalize(vec3(.2,1.,-.7)))), b=max(0.,dot(n,normalize(vec3(-.2,1.,.7)))); float s=min(1.,.4+.6*(a+b)); s=mix(s,1.,full);
  vec3 c=t.rgb*tint*s; c=mix(c,vec3(1.,.42,.12)*(.35+.9*t.rgb),heat*.8); gl_FragColor=vec4(c,1.); }`;
const heldMat = (map, full = 0) => new THREE.ShaderMaterial({ vertexShader: solidVert, fragmentShader: heldFrag, side: THREE.FrontSide, uniforms: { map: { value: map }, tint: { value: new THREE.Color(1, 1, 1) }, full: { value: full }, heat: { value: 0 } } });
function quadsGeometry(q) {
  const n = q.length / 23, P = new Float32Array(n * 12), U = new Float32Array(n * 8), N = new Float32Array(n * 12), I = [];
  for (let i = 0; i < n; i++) { const o = i * 23; for (let k = 0; k < 4; k++) { for (let a = 0; a < 3; a++) { P[i * 12 + k * 3 + a] = q[o + k * 5 + a]; N[i * 12 + k * 3 + a] = q[o + 20 + a]; } U[i * 8 + k * 2] = q[o + k * 5 + 3]; U[i * 8 + k * 2 + 1] = q[o + k * 5 + 4]; } const a = i * 4; I.push(a, a + 1, a + 2, a, a + 2, a + 3); }
  const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.BufferAttribute(P, 3)); g.setAttribute('uv', new THREE.BufferAttribute(U, 2)); g.setAttribute('normal', new THREE.BufferAttribute(N, 3)); g.setAttribute('glow', new THREE.BufferAttribute(new Float32Array(n * 4), 1)); g.setIndex(I); return g;
}
const mat4 = a => new THREE.Matrix4().fromArray(a);
const TEX = {};
class Held {
  constructor(d, name) {
    this.d = d; this.g = new THREE.Group(); this.sets = []; const map = this.map = TEX[name] ||= image('textures/item/handheld/' + name + '.png');
    d.groups.forEach((g, i) => { const geo = quadsGeometry(g.quads), m = heldMat(map), lamps = g.lamps.map(q => [quadsGeometry(q), heldMat(map, 1)]), copies = []; for (let k = 0; k < Math.max(1, g.links); k++) { const c = new THREE.Group(); c.matrixAutoUpdate = false; const a = new THREE.Mesh(geo, m); a.frustumCulled = false; c.add(a); for (const [x, y] of lamps) { const l = new THREE.Mesh(x, y); l.frustumCulled = false; c.add(l); } this.g.add(c); copies.push(c); } this.sets.push({ copies, m, lamps, hot: /bit|cone|barrel|hot/.test(g.name) }); });
  }
  show(f, base) { this.sets.forEach((s, i) => { s.copies.forEach((c, k) => { const a = f.g[i][k]; c.visible = !!a; if (a) c.matrix.multiplyMatrices(base, mat4(a)); }); s.lamps.forEach((l, k) => l[1].uniforms.tint.value.setHex(f.lamps[i][k])); s.m.uniforms.heat.value = s.hot ? f.heat : 0; }); }
}
const figure = new Figure(); scene.add(figure.g); shared.amb.value.setRGB(1.5, 1.55, 1.7); shared.fogD.value.set(99, 199, 0);
const eyeArms = [0, 1].map(k => { const m = new THREE.Mesh(k ? cuboid(40, 16, -1, -2, -2, 4, 12, 4) : cuboid(40, 16, -3, -2, -2, 4, 12, 4), figure.mat); m.matrixAutoUpdate = false; m.frustumCulled = false; scene.add(m); return m; });
let held = null, D = null, t = 0, paused = false, pace = 1, loads = {}; const Q = { name: '', scene: 'work', side: 'right', look: 0, draw: 0 }, V = { mode: 'model', a: .9, e: .35, d: 2.2, still: false };
async function ask(o = {}) { Object.assign(Q, o); const key = JSON.stringify(Q); if (!loads[key]) { const r = await fetch('/hand?' + new URLSearchParams(Q)); if (!r.ok) throw new Error(await r.text()); loads[key] = await r.json(); loads[key].held = new Held(loads[key], Q.name); await new Promise(r => { const c = () => loads[key].held.map.version > 0 ? r() : setTimeout(c, 10); c(); }); } if (held) scene.remove(held.g); D = loads[key]; held = D.held; scene.add(held.g); }
const HANDFRAME = side => new THREE.Matrix4().makeRotationX(-Math.PI / 2).multiply(new THREE.Matrix4().makeRotationY(Math.PI)).multiply(new THREE.Matrix4().makeTranslation(side / 16, .125, -.625));
function draw(w, h, dt = 0) {
  if (!D) return; const f = D.frames[Math.min(D.frames.length - 1, Math.round(t * D.rate))], side = D.right ? 1 : -1, base = new THREE.Matrix4();
  const first = V.mode === 'first', third = V.mode === 'third'; figure.g.visible = third; eyeArms.forEach(m => m.visible = false); cam.aspect = w / h;
  if (first) {
    base.copy(mat4(f.first)); eyeArms[D.right ? 0 : 1].visible = true; const arm = (k, m) => { eyeArms[k].visible = true; eyeArms[k].matrix.copy(mat4(m)).multiply(new THREE.Matrix4().makeTranslation((k ? 5 : -5) / 16, 2 / 16, 0)); };
    arm(D.right ? 0 : 1, f.main); if (f.other) arm(D.right ? 1 : 0, f.other); cam.fov = 70; cam.position.set(0, 0, 0); cam.up.set(0, 1, 0); cam.lookAt(0, 0, -1);
  } else if (third) {
    const P = figure.pose, a = f.arms; for (const k in P) P[k] = [0, 0, 0]; P.head = [Q.look * 1, 0, 0]; const m = D.right ? 'right_arm' : 'left_arm', o = D.right ? 'left_arm' : 'right_arm';
    const sw = f.swing, q = 1 - Math.pow(1 - sw, 4), rest = [-.314 - (Math.sin(q * Math.PI) * 1.2 + Math.sin(sw * Math.PI) * .525), Math.sin(Math.sqrt(sw) * Math.PI * 2) * .4 * side, -Math.sin(sw * Math.PI) * .4 * side]; P[m] = rest.map((v, i) => v + (a[i] - v) * f.carries); if (!f.carries) P[m][1] += f.twist; P.body = [0, f.twist, 0]; const tw = f.twist, sx = 5 - 5 * Math.cos(tw), sz = 5 * Math.sin(tw); figure.shift = { right_arm: [sx, 0, sz], left_arm: [-sx, 0, -sz] }; if (!(a[3] > -90)) P[o] = [0, tw, 0]; if (a[3] > -90) P[o] = a.slice(3); figure.yaw = Math.PI; figure.solve(); base.copy(figure.at[m]).multiply(HANDFRAME(side)).multiply(mat4(f.third));
  } else base.makeScale(1 / 16, 1 / 16, 1 / 16);
  held.show(f, base);
  if (!first) { cam.fov = third ? 34 : 30; const c = third ? V3(0, 1.05, 0) : V3(...[0, 1, 2].map(i => (D.lo[i] + D.hi[i]) / 32)), size = third ? 1 : Math.max(.35, Math.hypot(...[0, 1, 2].map(i => D.hi[i] - D.lo[i])) / 32); const d = V.d * size * (third ? 1.9 : 1.75) * Math.max(1, .95 / cam.aspect); cam.position.set(c.x + Math.sin(V.a) * Math.cos(V.e) * d, c.y + Math.sin(V.e) * d, c.z - Math.cos(V.a) * Math.cos(V.e) * d); cam.up.set(0, 1, 0); cam.lookAt(c); }
  cam.updateProjectionMatrix(); gl.render(scene, cam);
}
function fit() { const w = canvas.clientWidth, h = canvas.clientHeight, r = gl.getPixelRatio(); if (canvas.width !== Math.round(w * r) || canvas.height !== Math.round(h * r)) gl.setSize(w, h, false); return [w, h]; }
let last = 0; function tick(n) { requestAnimationFrame(tick); const dt = Math.min(.1, (n - last) / 1000); last = n; if (V.still || !D) return; if (!paused) { t += dt * pace; if (t > D.frames.length / D.rate) t = 0; $('time').value = t / (D.frames.length / D.rate); } draw(...fit()); }
const $ = i => document.getElementById(i);
/** cells: [{name, scene, t, mode, a, e, d, side, draw, label}] into build/advent/NAME.jpg */
window.cells = async (name, list, cols = 6, w = 300, h = 260) => {
  V.still = true; const o = document.createElement('canvas'), g = o.getContext('2d'); o.width = cols * w; o.height = Math.ceil(list.length / cols) * h; gl.setPixelRatio(1); gl.setSize(w, h, false); g.font = '12px sans-serif';
  for (let i = 0; i < list.length; i++) { const c = { scene: 'idle', side: 'right', draw: 0, look: 0, t: 0, mode: 'model', a: .9, e: .35, d: 2.2, ...list[i] }; await ask({ name: c.name, scene: c.scene, side: c.side, draw: c.draw, look: c.look }); Object.assign(V, { mode: c.mode, a: c.a, e: c.e, d: c.d }); t = c.t; draw(w, h); gl.getContext().finish(); draw(w, h); g.drawImage(canvas, (i % cols) * w, (i / cols | 0) * h, w, h); g.fillStyle = '#fff'; g.fillText(c.label ?? c.name.replace(/item_|tool_/g, '') + ' ' + c.scene + ' ' + c.t, (i % cols) * w + 6, (i / cols | 0) * h + 14); }
  const b = await new Promise(r => o.toBlob(r, 'image/jpeg', .9)); await fetch('/shot/' + name + '.jpg', { method: 'POST', body: b }); return list.length;
};
fetch('/hands').then(r => r.json()).then(async all => { window.all = all; for (const n of all) $('name').add(new Option(n.replace('item_', ''), n)); const S = new URLSearchParams(location.search); Q.name = S.get('name') || all[0]; $('name').value = Q.name; await ask(); requestAnimationFrame(tick); });
$('name').onchange = e => ask({ name: e.target.value }); $('scene').onchange = e => { t = 0; ask({ scene: e.target.value }); }; $('side').onchange = e => ask({ side: e.target.value }); $('view3').onchange = e => { V.mode = e.target.value; }; $('stop').onclick = () => { paused = !paused; }; $('pace').onchange = e => { pace = +e.target.value; }; $('time').oninput = e => { paused = true; t = e.target.value * D.frames.length / D.rate; };
let drag = null; canvas.addEventListener('pointerdown', e => { drag = [e.clientX, e.clientY]; canvas.setPointerCapture(e.pointerId); }); canvas.addEventListener('pointermove', e => { if (!drag) return; V.a -= (e.clientX - drag[0]) * .008; V.e = clamp(V.e + (e.clientY - drag[1]) * .008, -1.4, 1.4); drag = [e.clientX, e.clientY]; }); canvas.addEventListener('pointerup', () => { drag = null; }); canvas.addEventListener('wheel', e => { e.preventDefault(); V.d = clamp(V.d * Math.exp(e.deltaY * .001), .6, 8); }, { passive: false });
