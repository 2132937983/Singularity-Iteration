// The wearer: a figure of the game's own proportions (drawn here, no skin of the game), its six joints, and the components on it.
// Model space is that of the game: pixels, y down, the face towards -z. `frame` turns it into the world: feet, yaw, and a half turn.
const JOINT = { head: [0, 0, 0], body: [0, 0, 0], right_arm: [-5, 2, 0], left_arm: [5, 2, 0], right_leg: [-1.9, 12, 0], left_leg: [1.9, 12, 0] };
const jointOf = part => part.replace('_hand', '_arm');
function image(src) { const i = new Image(), t = new THREE.Texture(i); t.magFilter = t.minFilter = THREE.NearestFilter; t.generateMipmaps = false; t.flipY = false; i.onload = () => { t.needsUpdate = true; }; i.src = src; return t; }
const suitTex = {}; for (const k in SUITS) suitTex[k] = { skin: image(SUITS[k].skin), glow: image(SUITS[k].glow) };
function compGeometry(c) {
  const n = c.v.length / 20, P = new Float32Array(n * 12), U = new Float32Array(n * 8), N = new Float32Array(n * 12), I = [];
  const lo = [99, 99, 99], hi = [-99, -99, -99];
  for (let q = 0; q < n; q++) {
    for (let k = 0; k < 4; k++) { for (let a = 0; a < 3; a++) { const x = c.v[q * 20 + k * 5 + a]; P[q * 12 + k * 3 + a] = x / 16; N[q * 12 + k * 3 + a] = c.n[q * 3 + a]; lo[a] = Math.min(lo[a], x); hi[a] = Math.max(hi[a], x); } U[q * 8 + k * 2] = c.v[q * 20 + k * 5 + 3]; U[q * 8 + k * 2 + 1] = c.v[q * 20 + k * 5 + 4]; }
    const a = q * 4; I.push(a, a + 1, a + 2, a, a + 2, a + 3);
  }
  const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.BufferAttribute(P, 3)); g.setAttribute('uv', new THREE.BufferAttribute(U, 2)); g.setAttribute('normal', new THREE.BufferAttribute(N, 3)); g.setAttribute('glow', new THREE.BufferAttribute(new Float32Array(n * 4), 1)); g.setIndex(I);
  c.lo = lo; c.hi = hi; c.mid = lo.map((v, a) => (v + hi[a]) / 2); return g;
}
const suitVert = `varying vec2 vU; varying vec3 vW,vN,vL; void main(){ vU=uv; vL=position*16.; vec4 w=modelMatrix*vec4(position,1.); vW=w.xyz; vN=normalize(mat3(modelMatrix)*normal); gl_Position=projectionMatrix*viewMatrix*w; }`;
const suitFrag = `precision highp float; uniform sampler2D map,glowMap; uniform vec3 amb,light,tint,rim; uniform float lit,rimK,cutAt,cutEdge,grow,front,edge; uniform vec3 cutAxis,source; uniform vec3 lp[${MAXL}]; uniform vec3 lc[${MAXL}]; uniform float lr[${MAXL}]; uniform int ln;
varying vec2 vU; varying vec3 vW,vN,vL;
void main(){ vec4 t=texture2D(map,vU); if(t.a<.1) discard; float e=dot(vL,cutAxis)-cutAt; if(e>0.) discard; float band=0.;
  if(grow>.5){ vec3 c=floor(vL+.001)+.5; float j=fract(sin(dot(c,vec3(12.9,78.2,37.7)))*43758.5); float g=front-length(c-source)-j*1.6; if(g<0.) discard; band=smoothstep(2.2,0.,g); }
  vec3 n=normalize(vN); if(!gl_FrontFacing) n=-n; float s=min(1., n.x*n.x*.6+n.y*n.y*((3.+n.y)/4.)+n.z*n.z*.8); vec3 l=amb*s;
  for(int i=0;i<${MAXL};i++){ if(i>=ln) break; vec3 d=lp[i]-vW; float q=length(d); float a=max(0.,1.-q/lr[i]); a*=a; l+=lc[i]*a*(.3+.7*max(0.,dot(n,d/max(q,.001)))); }
  vec3 o=t.rgb*tint*(1.-exp(-l*1.5))*1.28; vec4 g=texture2D(glowMap,vU); o+=g.rgb*g.a*light*lit; o=mix(o,rim,rimK); o+=light*smoothstep(-cutEdge,0.,e)*step(.001,cutEdge)+light*band*edge;
  gl_FragColor=vec4(o,1.); }`;
function suitMaterial(suit, light) {
  return new THREE.ShaderMaterial({ vertexShader: suitVert, fragmentShader: suitFrag, side: THREE.DoubleSide, uniforms: { ...shared, map: { value: suitTex[suit].skin }, glowMap: { value: suitTex[suit].glow }, light: { value: new THREE.Color(light) }, tint: { value: new THREE.Color(1, 1, 1) }, rim: { value: new THREE.Color(light) }, lit: { value: 1 }, rimK: { value: 0 }, cutAxis: { value: V3() }, cutAt: { value: 99 }, cutEdge: { value: 0 }, grow: { value: 0 }, front: { value: 0 }, edge: { value: 1 }, source: { value: V3() } } });
}
const LIGHT = { nano: 0x52ff7a, quantum: 0x8fd4ff, apex: 0xffc45a };
const PIECE = ['helmet', 'chestplate', 'leggings', 'boots'];
class Suit {
  constructor(name) { this.name = name; this.comps = []; this.g = new THREE.Group(); for (const piece of PIECE) for (const c of SUITS[name].pieces[piece]) { const o = { ...c, piece }; const geo = compGeometry(o); o.m = new THREE.Mesh(geo, suitMaterial(name, LIGHT[name])); o.m.matrixAutoUpdate = false; o.m.frustumCulled = false; this.g.add(o.m); this.comps.push(o); } this.by = Object.fromEntries(this.comps.map(c => [c.piece + '/' + c.id, c])); }
}
// ---------------------------------------------------------------- the figure under the suit: plain grey-brown cloth, so that nothing of a real skin is shown
const clothT = pixels(64, 64, g => { const f = (x, y, w, h, c, d = 10) => { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) { const k = (hash(x + i, y + j, 9) - .5) * d; g.fillStyle = `rgb(${c[0] + k | 0},${c[1] + k | 0},${c[2] + k | 0})`; g.fillRect(x + i, y + j, 1, 1); } }; f(0, 0, 64, 64, [84, 88, 96]); f(0, 0, 32, 16, [198, 158, 128]); f(0, 0, 32, 10, [70, 52, 42]); f(8, 8, 8, 2, [70, 52, 42]); g.fillStyle = '#fff'; g.fillRect(9, 12, 2, 1); g.fillRect(13, 12, 2, 1); g.fillStyle = '#3a5a8a'; g.fillRect(10, 12, 1, 1); g.fillRect(13, 12, 1, 1); f(40, 16, 16, 16, [84, 88, 96]); f(40, 28, 16, 4, [198, 158, 128]); });
function cuboid(u, v, x, y, z, w, h, d) { const g = new THREE.BufferGeometry(), P = [], U = [], N = [], I = []; const X = x + w, Y = y + h, Z = z + d; const face = (a, n, u0, v0, uw, vh) => { const b = P.length / 3; for (const p of a) P.push(p[0] / 16, p[1] / 16, p[2] / 16); for (let i = 0; i < 4; i++) N.push(...n); U.push(u0 / 64, v0 / 64, u0 / 64, (v0 + vh) / 64, (u0 + uw) / 64, (v0 + vh) / 64, (u0 + uw) / 64, v0 / 64); I.push(b, b + 1, b + 2, b, b + 2, b + 3); };
  face([[x, y, z], [x, Y, z], [X, Y, z], [X, y, z]], [0, 0, -1], u + d, v + d, w, h); face([[X, y, Z], [X, Y, Z], [x, Y, Z], [x, y, Z]], [0, 0, 1], u + 2 * d + w, v + d, w, h); face([[x, y, Z], [x, Y, Z], [x, Y, z], [x, y, z]], [-1, 0, 0], u, v + d, d, h); face([[X, y, z], [X, Y, z], [X, Y, Z], [X, y, Z]], [1, 0, 0], u + d + w, v + d, d, h); face([[x, y, Z], [x, y, z], [X, y, z], [X, y, Z]], [0, -1, 0], u + d, v, w, d); face([[x, Y, z], [x, Y, Z], [X, Y, Z], [X, Y, z]], [0, 1, 0], u + d + w, v, w, d);
  g.setAttribute('position', new THREE.BufferAttribute(new Float32Array(P), 3)); g.setAttribute('uv', new THREE.BufferAttribute(new Float32Array(U), 2)); g.setAttribute('normal', new THREE.BufferAttribute(new Float32Array(N), 3)); g.setAttribute('glow', new THREE.BufferAttribute(new Float32Array(P.length / 3), 1)); g.setIndex(I); return g; }
class Figure {
  constructor() { this.g = new THREE.Group(); this.parts = {}; this.mat = solid(clothT, { soft: .2 }); const put = (n, ...b) => { const m = new THREE.Mesh(cuboid(...b), this.mat); m.matrixAutoUpdate = false; m.frustumCulled = false; this.g.add(m); this.parts[n] = m; }; put('head', 0, 0, -4, -8, -4, 8, 8, 8); put('body', 16, 16, -4, 0, -2, 8, 12, 4); put('right_arm', 40, 16, -3, -2, -2, 4, 12, 4); put('left_arm', 40, 16, -1, -2, -2, 4, 12, 4); put('right_leg', 0, 16, -2, 0, -2, 4, 12, 4); put('left_leg', 0, 16, -2, 0, -2, 4, 12, 4);
    this.pose = {}; for (const k in JOINT) this.pose[k] = [0, 0, 0]; this.at = {}; for (const k in JOINT) this.at[k] = new THREE.Matrix4(); this.frame = new THREE.Matrix4(); this.pos = V3(); this.yaw = 0; this.lean = 0; this.roll = 0; }
  /** feet, yaw (0 looks to +z, as in the game), pitch of the whole body */
  solve() { const q = new THREE.Quaternion().setFromEuler(new THREE.Euler(this.lean, -this.yaw + Math.PI, this.roll, 'YXZ')); const half = new THREE.Matrix4().makeScale(-.9375, -.9375, .9375); this.frame.compose(this.pos, q, V3(1, 1, 1)).multiply(half).multiply(new THREE.Matrix4().makeTranslation(0, -1.501, 0));
    for (const k in JOINT) { const r = this.pose[k], j = JOINT[k], m = this.at[k]; m.makeRotationFromEuler(new THREE.Euler(r[0], r[1], r[2], 'ZYX')); const o = this.shift?.[k] || [0, 0, 0]; m.setPosition((j[0] + o[0]) / 16, (j[1] + o[1]) / 16, (j[2] + o[2]) / 16); m.premultiply(this.frame); this.parts[k].matrix.copy(m); } }
}
