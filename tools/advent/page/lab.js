// The lab: takes the frames that the classes of the mod worked out, and draws them with the real meshes. Everything is drawn round the feet of the wearer.
const canvas = document.getElementById('view'), gl = new THREE.WebGLRenderer({ canvas, antialias: true, preserveDrawingBuffer: true }), scene = new THREE.Scene(), cam = new THREE.PerspectiveCamera(50, 1, .03, 400);
/** what a film shows of it: worn: pieces that are on already; bare: only what goes; wing: two Wingmen beside */
const SHOW = { worn: [], bare: false, wing: false };
const add = new Ribbons(60000, true), dustB = new Ribbons(6000, false); scene.add(dustB.mesh, add.mesh);
const LIT = { nano: [.32, 1, .48], quantum: [.56, .84, 1], apex: [1, .74, .34] };
const Q = { suit: 'quantum', formation: 'FLIGHT', tempo: 'STANDARD', scene: 'stand', seed: 1, old: '', detail: 2, amount: 1, rate: 2, route: '' };
let D = null, suitNew = null, suitOld = null, t = 0, speed = 1, paused = false, first = false, last = 0, loop = true, baked = null;
const figure = new Figure(); scene.add(figure.g);
const C = { a: .55, e: .12, d: 5.2, y: 1.05 }, G = { ...C };

// ---------------------------------------------------------------- the world outside: a floor of blocks, and clouds to fall past
const mk = (geo, mat) => { const g = geo.attributes; if (!g.glow) geo.setAttribute('glow', new THREE.BufferAttribute(new Float32Array(g.position.count), 1)); return new THREE.Mesh(geo, mat); };
const noise = (g, x, y, w, h, base, d, sd) => { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) { const k = base + Math.round((hash(x + i, y + j, sd) - .5) * d); g.fillStyle = `rgb(${k},${k + 2},${k + 5})`; g.fillRect(x + i, y + j, 1, 1); } };
const floorT = pixels(128, 128, g => { for (let by = 0; by < 8; by++) for (let bx = 0; bx < 8; bx++) { noise(g, bx * 16, by * 16, 16, 16, 102 + Math.round(hash(bx, by, 5) * 14), 9, 1); g.fillStyle = 'rgba(0,0,0,.24)'; g.fillRect(bx * 16, by * 16, 16, 1); g.fillRect(bx * 16, by * 16, 1, 16); } });
const groundMat = new THREE.ShaderMaterial({ uniforms: { ...shared, map: { value: floorT }, off: { value: V3() } }, vertexShader: 'varying vec3 w; void main(){ w=(modelMatrix*vec4(position,1.)).xyz; gl_Position=projectionMatrix*viewMatrix*vec4(w,1.); }',
  fragmentShader: `precision highp float; uniform sampler2D map; uniform vec3 off,amb,fogC; uniform vec3 lp[${MAXL}]; uniform vec3 lc[${MAXL}]; uniform float lr[${MAXL}]; uniform int ln; varying vec3 w; void main(){ vec3 t=texture2D(map,fract((w.xz+off.xz)/8.)).rgb; vec3 l=amb; for(int i=0;i<${MAXL};i++){ if(i>=ln) break; vec3 d=lp[i]-w; float q=length(d),a=max(0.,1.-q/lr[i]); l+=lc[i]*a*a*(.3+.7*max(0.,d.y/max(q,.001))); } gl_FragColor=vec4(mix(t*(1.-exp(-l*1.5))*1.25,fogC,smoothstep(14.,60.,length(w.xz))),1.); }` });
const ground = new THREE.Mesh(new THREE.PlaneGeometry(300, 300), groundMat); ground.rotation.x = -Math.PI / 2; ground.frustumCulled = false; scene.add(ground);
const clouds = []; { const m = solid(pixels(4, 4, g => { g.fillStyle = '#e9eef5'; g.fillRect(0, 0, 4, 4); }), { soft: .5 }); for (let i = 0; i < 90; i++) { const c = mk(new THREE.BoxGeometry(rr(3, 12), rr(1, 2.5), rr(3, 12)), m); c.home = V3(rnd() * 120, rnd() * 120, rnd() * 120); scene.add(c); clouds.push(c); } }
const armoury = mk(new THREE.BoxGeometry(1, 1, 1), solid(pixels(16, 16, g => { noise(g, 0, 0, 16, 16, 196, 8, 2); g.fillStyle = '#23272d'; g.fillRect(3, 3, 10, 6); g.fillStyle = '#9fd8ff'; g.fillRect(4, 11, 8, 1); }), { soft: .1 })); scene.add(armoury);
const SKY = { day: [[1, 1, 1], [.56, .7, .88]], dusk: [[.84, .76, .8], [.47, .42, .49]], night: [[.3, .34, .46], [.03, .04, .065]], studio: [[.95, .95, .98], [.13, .14, .16]] };
function sky(n) { shared.amb.value.setRGB(...SKY[n][0]); shared.fogC.value.setRGB(...SKY[n][1]); gl.setClearColor(shared.fogC.value, 1); Q.sky = n; }

// ---------------------------------------------------------------- frames
function open(buf) {
  const dv = new DataView(buf), n = dv.getInt32(0, true), head = JSON.parse(new TextDecoder().decode(new Uint8Array(buf, 4, n)));
  head.f = new Float32Array(buf, 4 + n); return head;
}
function dress(s) { if (!s) return null; const o = new Suit(s); o.list = []; for (const piece of ['boots', 'leggings', 'chestplate', 'helmet']) for (const c of o.comps.filter(c => c.piece === piece)) o.list.push(c);
  for (const c of o.list) { c.ghosts = []; if (c.ring) { c.m2 = new THREE.Mesh(c.m.geometry, suitMaterial(s, LIGHT[s])); c.m2.matrixAutoUpdate = false; c.m2.frustumCulled = false; o.g.add(c.m2); } } scene.add(o.g); return o; }
function take(d) {
  for (const s of [suitNew, suitOld]) if (s) scene.remove(s.g);
  D = d; suitNew = dress(d.suit); suitOld = dress(d.old); t = 0; window.onTake?.(d);
}
let asked = 0;
async function ask() {
  const id = ++asked; if (baked) { take(open(baked())); return; }
  const q = Object.entries(Q).filter(([k, v]) => v !== '' && k !== 'sky').map(([k, v]) => `${k}=${v}`).join('&'), r = await fetch('/frames?' + q); if (!r.ok) { console.error(await r.text()); return; }
  const b = await r.arrayBuffer(); if (id === asked) take(open(b));
}
const at = (i, k) => D.f[i * D.width + k];
/** numbers of the row at column k, between two frames; q: a quaternion of 4 numbers */
function num(tt, k) { const x = clamp(tt * D.rate, 0, D.frames - 1.001), i = x | 0; return lerp(at(i, k), at(i + 1, k), x - i); }
function vec(tt, k, o) { const x = clamp(tt * D.rate, 0, D.frames - 1.001), i = x | 0, f = x - i; return o.set(lerp(at(i, k), at(i + 1, k), f), lerp(at(i, k + 1), at(i + 1, k + 1), f), lerp(at(i, k + 2), at(i + 1, k + 2), f)); }
const q0 = new THREE.Quaternion(), q1 = new THREE.Quaternion();
function quat(tt, k, o) { const x = clamp(tt * D.rate, 0, D.frames - 1.001), i = x | 0; q0.set(at(i, k), at(i, k + 1), at(i, k + 2), at(i, k + 3)); q1.set(at(i + 1, k), at(i + 1, k + 1), at(i + 1, k + 2), at(i + 1, k + 3)); return o.copy(q0).slerp(q1, x - i); }
const BASE = new THREE.Matrix4().makeScale(.9375, -.9375, -.9375), HEAD = 3 + 42 + 28;

// ---------------------------------------------------------------- one frame
const pos = V3(), turn = new THREE.Quaternion(), m4 = new THREE.Matrix4(), m5 = new THREE.Matrix4(), feet = V3(), a = V3(), b = V3(), c3 = V3(), eyeAt = V3();
function part(c, k, tt, o) {
  const flags = Math.round(at(Math.round(clamp(tt * D.rate, 0, D.frames - 1)), k + 13)), there = flags & 1, home = flags & 2;
  o.there = there; o.home = home; vec(tt, k, o.p); quat(tt, k + 3, o.q); o.size = num(tt, k + 7); o.stock = num(tt, k + 8); o.open = num(tt, k + 9); o.spread = num(tt, k + 10); o.front = at(Math.round(clamp(tt * D.rate, 0, D.frames - 1)), k + 11); if (o.front < 900) o.front = num(tt, k + 11); o.blow = num(tt, k + 12); return o;
}
function matrix(c, o, out, shift) {
  out.compose(shift ? a.copy(o.p).add(shift) : o.p, o.q, b.setScalar(o.size)).multiply(BASE); const x = c.axis || [0, 0, 0];
  if (o.stock) out.multiply(m5.makeScale(1 + o.stock * Math.abs(x[0]), 1 + o.stock * Math.abs(x[1]), 1 + o.stock * Math.abs(x[2])));
  return out.multiply(m5.makeTranslation(-c.mid[0] / 16, -c.mid[1] / 16, -c.mid[2] / 16));
}
const P = { p: V3(), q: new THREE.Quaternion() }, P0 = { p: V3(), q: new THREE.Quaternion() }, P2 = { p: V3(), q: new THREE.Quaternion() };
const lights = [];
const streaks = [];
const AX = V3(), DOCK = V3();
function axisOf(c, q, out) { const x = c.axis || [0, 0, 0]; return out.set(x[0], -x[1], -x[2]).applyQuaternion(q); }
const sources = {};
function drawSuit(s, col, leaving) {
  const L = LIT[s.name], done = D.end, sweep = leaving ? 9 : (t - done) / 7; let n = 0;
  s.list.forEach((c, i) => {
    if (!leaving && SHOW.worn.includes(c.piece)) { worn(c, s, sweep > 0 && sweep < 2.2 ? Math.exp(-(((sweep * 1.1 - 1) * 3.2) ** 2)) : 0); return; }
    const k = HEAD + (col + i) * D.row, o = part(c, k, t, P), m = c.m, U = m.material.uniforms; m.visible = !!o.there && !(o.spread > .001 && !o.home);
    if (c.m2) c.m2.visible = m.visible; for (const g of c.ghosts) g.visible = false; if (!o.there) return;
    if (first && o.home && (c.piece === 'helmet')) { m.visible = false; return; }
    matrix(c, o, m.matrix);
    // what its lamps show: asleep on the way, awake at home, bright when the whole suit starts
    const wave = sweep > 0 && sweep < 2.2 ? Math.exp(-(((sweep * 1.1 - o.p.distanceTo(CORE)) * 3.2) ** 2)) : 0;
    U.lit.value = (leaving ? .5 : o.home ? (sweep > 0 ? 1 : .55) : .3) + 2.2 * wave + Math.max(0, o.blow) * 1.3; U.rimK.value = 0; U.cutAt.value = 99; U.cutEdge.value = 0; U.grow.value = 0;
    if (o.front < 900) { U.grow.value = 1; U.front.value = o.front; U.source.value.set(...sourceOf(c, s)); U.edge.value = D.route === 'NANO' ? 1 : .25; }
    if (c.ring && o.open > .002) { const v = c3.set(0, 0, 1).applyQuaternion(o.q); m.matrix.premultiply(m5.makeTranslation(v.x * o.open, v.y * o.open, v.z * o.open)); matrix(c, o, c.m2.matrix, v.clone().multiplyScalar(-o.open)); U.cutAxis.value.set(0, 0, 1); U.cutAt.value = c.mid[2]; const V = c.m2.material.uniforms; V.cutAxis.value.set(0, 0, -1); V.cutAt.value = -c.mid[2]; V.lit.value = U.lit.value; } else if (c.m2) c.m2.visible = false;
    if (!o.home && o.spread > .001) phases(c, o, s);
    if (!leaving && !o.home && o.there && o.front > 900) wake(c, k, o, s, L);
    if (!leaving && o.blow > .02 && t - D.parts[i].lock < 7) strike(c, o, L, D.parts[i].lock, i);
  });
}
const CORE = V3(0, 1.2, 0);
/** a part that is on: it goes with the limb */
function worn(c, s, more = 0, at = figure.at) { const m = c.m, U = m.material.uniforms; m.visible = true; if (c.m2) c.m2.visible = false; for (const g of c.ghosts || []) g.visible = false; m.matrix.copy(at[jointOf(c.part)]); U.lit.value = 1 + more; U.rimK.value = 0; U.cutAt.value = 99; U.cutEdge.value = 0; U.grow.value = 0; }
const wing = [];
/** Two Wingmen keep their places, farther out while the parts fly in between (WingmanFormation.ROOM). The places are drawn by hand here, not worked out. */
function wingmen() {
  if (SHOW.wing && !wing.length) for (const side of [-1, 1]) { const f = new Figure(), s = new Suit(side < 0 ? 'nano' : 'quantum'); f.g.visible = false; scene.add(s.g); wing.push({ side, f, s, r: 1 }); }
  for (const w of wing) {
    w.s.g.visible = SHOW.wing; if (!SHOW.wing) continue; const r = 1 + .45 * (1 - span(t, D.end, D.end + 16)), m = figure.at.body, z = V3(0, 0, 1).transformDirection(m), flat = Math.atan2(-z.x, -z.z), fly = feet.y > 12;
    w.f.yaw = -flat; w.f.lean = fly ? -1.05 : 0; w.f.pos.set(w.side * 2.1 * r, .25 * Math.sin(t * .11 + w.side), -1.5 * r).applyAxisAngle(V3(0, 1, 0), flat); for (const a of ['right_arm', 'left_arm']) w.f.pose[a] = [.25, 0, a === 'right_arm' ? .12 : -.12]; w.f.solve(); for (const c of w.s.comps) worn(c, w.s, 0, w.f.at);
    const L = LIT[w.s.name]; for (const x of [-1, 1]) { const p = V3(x * 2 / 16, 11 / 16, 3 / 16).applyMatrix4(w.f.at.body), d = V3(0, 1, 0).transformDirection(w.f.at.body); add.strip([p, p.clone().addScaledVector(d, .35), p.clone().addScaledVector(d, .8)], q => .07 * (1 - q * .7), L, q => .5 * (1 - q), 1, .25, t * .9 + x); }
  }
}
function sourceOf(c, s) { return c.src || (c.src = D.parts.find(p => p.piece === c.piece && p.id === c.id)?.source || c.mid); }
/** several phases of one part: pale bodies along its axis that close on one place */
function phases(c, o, s) {
  const L = LIT[s.name]; axisOf(c, o.q, AX); if (!AX.lengthSq()) AX.set(0, 1, 0);
  for (let g = 0; g < 4; g++) { let m = c.ghosts[g]; if (!m) { m = c.ghosts[g] = new THREE.Mesh(c.m.geometry, new THREE.ShaderMaterial({ transparent: true, depthWrite: false, blending: THREE.AdditiveBlending, side: THREE.DoubleSide, uniforms: { map: { value: suitTex[s.name].skin }, tone: { value: new THREE.Color(...L) }, k: { value: 1 } }, vertexShader: 'varying vec2 u; varying vec3 n,w; void main(){ u=uv; n=normalize(mat3(modelMatrix)*normal); w=(modelMatrix*vec4(position,1.)).xyz; gl_Position=projectionMatrix*viewMatrix*vec4(w,1.); }', fragmentShader: 'precision highp float; uniform sampler2D map; uniform vec3 tone; uniform float k; varying vec2 u; varying vec3 n,w; void main(){ vec3 t=texture2D(map,u).rgb; float f=1.-abs(dot(normalize(n),normalize(cameraPosition-w))); gl_FragColor=vec4(tone*(.25+.75*dot(t,vec3(.33)))*(.35+.65*f),k); }' })); m.matrixAutoUpdate = false; m.frustumCulled = false; s.g.add(m); }
    const side = [1, -.55, .3, -1][g]; m.visible = true; matrix(c, o, m.matrix, AX.clone().multiplyScalar(side * o.spread)); m.material.uniforms.k.value = (.05 + .1 * (1 - span(o.spread, 0, .6))) * span(.86 - o.spread, 0, .2); }
}
/** what moves a part: a jet of its own, or the line along which it is led */
function wake(c, k, o, s, L) {
  const p = D.parts[D.parts.findIndex(x => x.piece === c.piece && x.id === c.id)]; if (!p || t < p.leave - 30) return;
  const dt = .6; part(c, k, t - dt, P0); part(c, k, t + dt, P2); vec(t - dt, 0, a); vec(t + dt, 0, b); vec(t, 0, c3);
  const w0 = P0.p.clone().add(a).sub(c3), w2 = P2.p.clone().add(b).sub(c3), acc = w0.clone().add(w2).addScaledVector(o.p, -2).multiplyScalar(1 / (dt * dt)), v = w2.clone().sub(w0).multiplyScalar(.5 / dt), push = acc.multiplyScalar(1.6).add(V3(0, .05, 0)).addScaledVector(v, .03), f = push.length();
  const big = c.weight >= 2 || c.kind === 'frame', route = D.route;
  if ((route === 'NANO' || route === 'CARRIER') && big && f > .03) { const d = push.normalize().multiplyScalar(-1), len = Math.min(.9, .12 + f * 1.5), e = o.p.clone().addScaledVector(d, len), w = .05 + .02 * c.weight, j = hash(t * 3 | 0, k); add.strip([o.p.clone().addScaledVector(d, .05), o.p.clone().addScaledVector(d, len * .45), e], x => w * (1 - x * .7), L, x => .5 * (1 - x) * (.7 + .3 * j), 1, .25, t * .9 + k); add.line(o.p.clone().addScaledVector(d, .04), o.p.clone().addScaledVector(d, len * .5), x => w * .22 * (1 - x), [1, 1, 1], x => .7 * (1 - x)); }
  if (route === 'QUANTUM' && o.spread < .001 && t > p.swing) { // the constraint: a hairline to where it belongs, tighter as it closes
    const q = span(t, p.swing, p.lock); jointDock(c, DOCK); const d = o.p.distanceTo(DOCK); if (d > .12) add.line(o.p, DOCK, x => .0045 + .004 * q, L, x => .7 * q * q * (1 - Math.abs(x * 2 - 1) * .5)); }
}
function jointDock(c, out) { const i = ['head', 'body', 'right_arm', 'left_arm', 'right_leg', 'left_leg'].indexOf(jointOf(c.part)); return out.set(c.mid[0] / 16, c.mid[1] / 16, c.mid[2] / 16).applyMatrix4(figure.at[jointOf(c.part)]); }
/** home: the seam lights up along the edge of the part for a moment, a few sparks from metal that is driven in */
function strike(c, o, L, lock, i) {
  const s = t - lock, k = Math.exp(-s * .75); if (c.kind === 'lining') return; axisOf(c, o.q, AX); const heavy = c.weight;
  const e = [0, 1, 2].map(x => (c.hi[x] - c.lo[x]) / 32 * .9375 + .004), n = c.axis ? c.axis.findIndex(x => x) : 1, [u, v] = [0, 1, 2].filter(x => x !== (n < 0 ? 1 : n)), corner = (x, y) => { const q = [0, 0, 0]; q[u] = e[u] * x; q[v] = e[v] * y; q[n < 0 ? 1 : n] = -e[n < 0 ? 1 : n] * (c.axis ? (c.axis[n] || 1) : 1) * .6; return V3(q[0], -q[1], -q[2]).applyQuaternion(o.q).add(o.p); };
  const loop = [corner(-1, -1), corner(1, -1), corner(1, 1), corner(-1, 1)]; for (let q = 0; q < 4; q++) add.line(loop[q], loop[(q + 1) % 4], .007 + .004 * heavy * k, [lerp(L[0], 1, k), lerp(L[1], 1, k), lerp(L[2], 1, k)], .85 * k);
  if (D.route === 'CARRIER' && heavy > 1) for (let q = 0; q < 3 * heavy; q++) { const h = (x) => hash(i, q, x) * 2 - 1, d = V3(h(1), h(2), h(3)).normalize().multiplyScalar(.09 * (.5 + hash(i, q, 4))), p = o.p.clone().addScaledVector(d, s * 1.6 + 1.5); p.y -= .012 * s * s; add.line(p, p.clone().addScaledVector(d, -.5).add(V3(0, .012 * s, 0)), .006, [1, .8, .5], .9 * (1 - s / 7)); }
  if (heavy > 1) lights.push({ p: o.p.clone(), c: L, r: 1.6, k: .8 * k });
}
function draw() {
  add.begin(); dustB.begin(); lights.length = 0; if (!D) return;
  vec(t, 0, feet); for (let k = 0; k < 6; k++) { const n = ['head', 'body', 'right_arm', 'left_arm', 'right_leg', 'left_leg'][k]; vec(t, 3 + k * 7, pos); quat(t, 6 + k * 7, turn); figure.at[n].compose(pos, turn, b.set(1, 1, 1)).multiply(BASE); figure.parts[n].matrix.copy(figure.at[n]); }
  figure.parts.head.visible = !first; CORE.copy(V3(0, .25, 0).applyMatrix4(figure.at.body));
  suitNew.g.visible = !SHOW.bare; if (!SHOW.bare) drawSuit(suitNew, 0, false); if (suitOld) drawSuit(suitOld, suitNew.list.length, true); wingmen();
  ground.position.y = -feet.y; ground.visible = feet.y < 80; groundMat.uniforms.off.value.copy(feet);
  const high = feet.y > 12; for (const c of clouds) { c.visible = high; if (high) c.position.set(...['x', 'y', 'z'].map(k => ((c.home[k] - feet[k]) % 120 + 180) % 120 - 60)); }
  armoury.visible = !high; armoury.position.set(-11 - feet.x, .5 - feet.y, -8 - feet.z); if (Q.scene === 'rack') armoury.position.set(0, .5, 3.4); if (Q.scene === 'close') armoury.position.set(-1.5, .5, -14);
  lights.sort((x, y) => y.k - x.k); const n = Math.min(MAXL, lights.length); shared.ln.value = n; for (let i = 0; i < n; i++) { shared.lp.value[i].copy(lights[i].p); shared.lc.value[i].set(...lights[i].c.map(v => v * lights[i].k)); shared.lr.value[i] = lights[i].r; }
  look(); add.end(); dustB.end(); gl.render(scene, cam); window.onDraw?.(t);
}
function look() {
  for (const i in C) C[i] += (G[i] - C[i]) * (window.still ? 1 : .18); const w = canvas.clientWidth, h = canvas.clientHeight, r = gl.getPixelRatio(); if (canvas.width !== Math.round(w * r) || canvas.height !== Math.round(h * r)) { gl.setSize(w, h, false); } cam.aspect = w / h;
  if (first) { cam.fov = 72; eyeAt.set(0, -.29, 0).applyMatrix4(figure.at.head); cam.position.copy(eyeAt); const f = V3(0, 0, -1).transformDirection(figure.at.body); cam.up.set(0, 1, 0); cam.lookAt(eyeAt.clone().add(f)); } else { cam.fov = 46; const d = C.d * Math.max(1, 1.1 / cam.aspect), k = Math.cos(C.e); cam.position.set(Math.sin(C.a) * k * d, C.y + Math.sin(C.e) * d, Math.cos(C.a) * k * d); if (feet.y < 1) cam.position.y = Math.max(.15 - feet.y, cam.position.y); cam.lookAt(0, C.y, 0); }
  cam.updateProjectionMatrix(); cam.updateMatrixWorld(); eye.copy(cam.position); camR.setFromMatrixColumn(cam.matrixWorld, 0); camU.setFromMatrixColumn(cam.matrixWorld, 1);
}
function tick(now) { requestAnimationFrame(tick); const dt = Math.min(.1, (now - last) / 1000); last = now; if (window.still || !D) return; if (!paused) { t += dt * 20 * speed; if (t > D.end + 26) { if (loop) t = 0; else t = D.end + 26; } } draw(); }
requestAnimationFrame(n => { last = n; tick(n); });
let drag = null; canvas.addEventListener('pointerdown', e => { drag = [e.clientX, e.clientY]; canvas.setPointerCapture(e.pointerId); }); canvas.addEventListener('pointermove', e => { if (!drag) return; G.a -= (e.clientX - drag[0]) * .008; G.e = clamp(G.e + (e.clientY - drag[1]) * .006, -1.3, 1.3); drag = [e.clientX, e.clientY]; }); canvas.addEventListener('pointerup', () => { drag = null; });
canvas.addEventListener('wheel', e => { e.preventDefault(); G.d = clamp(G.d * Math.exp(e.deltaY * .0012), 1.5, 26); }, { passive: false });
/** A film: list of {q, from, to (ticks; counted from the end of the call when negative or 'end+n'), pace, cam: [start, stop], first, worn, bare, wing, text}; its pictures go to build/advent/film/NAME/. */
window.film = async (name, list, w = 1280, h = 720, rate = 30) => {
  window.still = true; canvas.style.width = w + 'px'; canvas.style.height = h + 'px'; gl.setPixelRatio(1); const o = document.createElement('canvas'), g = o.getContext('2d'); o.width = w; o.height = h; let n = 0; window.filmed = 0; const sent = [];
  for (const s of list) {
    Object.assign(Q, { old: '', amount: 1, seed: 1, tempo: 'STANDARD', detail: 2, route: '' }, s.q); sky(s.q.sky || 'day'); await ask(); Object.assign(SHOW, { worn: s.worn || [], bare: !!s.bare, wing: !!s.wing }); first = !!s.first;
    const point = x => typeof x === 'string' ? D.end + +x.slice(3) : x, from = Math.max(0, point(s.from)), to = point(s.to), step = 20 / rate * (s.pace || 1), count = Math.round((to - from) / step);
    for (let i = 0; i < count; i++) {
      const u = i / count, k = u * u * (3 - 2 * u); t = from + i * step; if (s.cam) for (const q in C) C[q] = G[q] = lerp(s.cam[0][q] ?? C[q], s.cam[1][q] ?? s.cam[0][q] ?? C[q], k); draw(); if (!i) { gl.getContext().finish(); await new Promise(r => setTimeout(r, 120)); draw(); }
      g.globalAlpha = 1; g.drawImage(canvas, 0, 0, w, h); const a = Math.min(1, (i + 1) / rate / .25, (count - i) / rate / .2); if (a < 1) { g.globalAlpha = 1 - a; g.fillStyle = '#000'; g.fillRect(0, 0, w, h); g.globalAlpha = 1; }
      if (s.text) { g.globalAlpha = a; g.fillStyle = 'rgba(0,0,0,.45)'; g.font = '600 26px "PingFang SC",sans-serif'; const wide = Math.max(g.measureText(s.text[0]).width, s.text[1].length * 17); g.fillRect(28, h - 96, wide + 32, 70); g.fillStyle = '#fff'; g.fillText(s.text[0], 44, h - 64); g.font = '16px "PingFang SC",sans-serif'; g.fillStyle = '#c9d0d8'; g.fillText(s.text[1], 44, h - 40); g.globalAlpha = 1; }
      const b = await new Promise(r => o.toBlob(r, 'image/jpeg', .93)), at = String(n++).padStart(5, '0'); sent.push(fetch('/shot/film/' + name + '/' + at + '.jpg', { method: 'POST', body: b })); if (sent.length > 8) await sent.shift(); window.filmed = n;
    }
  }
  await Promise.all(sent); canvas.style.width = canvas.style.height = ''; Object.assign(SHOW, { worn: [], bare: false, wing: false }); window.filmed = 'done ' + n; return n;
};
/** for pictures: one moment, standing still */
window.shot = async (q, tt, v = {}) => { window.still = true; if (q) { Object.assign(Q, q); await ask(); } t = tt; first = !!v.first; Object.assign(G, v.cam || {}); Object.assign(C, G); draw(); draw(); return D.end; };
window.sheet = async (name, q, times, v = {}, cols = 6, w = 320, h = 360) => { // a strip of moments into build/advent
  if (q) { Object.assign(Q, q); await ask(); } window.still = true; const o = document.createElement('canvas'), g = o.getContext('2d'); o.width = cols * w; o.height = Math.ceil(times.length / cols) * h; canvas.style.width = w + 'px'; canvas.style.height = h + 'px'; gl.setPixelRatio(1);
  times.forEach((x, i) => { t = x; first = !!v.first; Object.assign(G, v.cam || {}); Object.assign(C, G); draw(); draw(); g.drawImage(canvas, (i % cols) * w, (i / cols | 0) * h, w, h); g.fillStyle = '#fff'; g.font = '13px sans-serif'; g.fillText((x / 20).toFixed(2) + ' s', (i % cols) * w + 8, (i / cols | 0) * h + 18); });
  canvas.style.width = canvas.style.height = ''; const blob = await new Promise(r => o.toBlob(r, 'image/jpeg', .88)); await fetch('/shot/' + name + '.jpg', { method: 'POST', body: blob }); return D.end; };
