// Drawing: solid parts with the light of the game, and one batch of light ribbons. No bloom, no screen effects:
// everything here can be drawn by the mod with what it has.
const V3 = (x = 0, y = 0, z = 0) => new THREE.Vector3(x, y, z);
const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
const lerp = (a, b, t) => a + (b - a) * t;
const span = (v, a, b) => clamp((v - a) / (b - a));
const smooth = t => t * t * (3 - 2 * t);
const outCubic = t => 1 - (1 - t) ** 3;
const outBack = t => 1 + 2.7 * (t - 1) ** 3 + 1.7 * (t - 1) ** 2;
let seed = 7;
const rnd = () => { seed = (seed * 1664525 + 1013904223) >>> 0; return seed / 4294967296; };
const rr = (a, b) => a + (b - a) * rnd();
const hash = (a, b = 0, c = 0) => { let h = Math.imul(a | 0, 374761393) ^ Math.imul(b | 0, 668265263) ^ Math.imul(c | 0, 1274126177); h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };

const MAXL = 12;
const shared = {
  amb: { value: new THREE.Color(.34, .38, .5) }, fogC: { value: new THREE.Color(.035, .045, .07) }, fogD: { value: V3(9, 30, 0) },
  lp: { value: Array.from({ length: MAXL }, () => V3()) }, lc: { value: Array.from({ length: MAXL }, () => V3()) }, lr: { value: new Array(MAXL).fill(1) }, ln: { value: 0 },
};
const solidVert = `attribute float glow; varying vec2 vU; varying vec3 vW, vN; varying float vG;
void main(){ vU=uv; vG=glow; vec4 w=modelMatrix*vec4(position,1.); vW=w.xyz; vN=normalize(mat3(modelMatrix)*normal); gl_Position=projectionMatrix*viewMatrix*w; }`;
const solidFrag = `precision highp float; uniform sampler2D map; uniform vec3 amb,fogC,fogD,tint,emit,hurt; uniform float soft,fade,emitK,rep,cut,heat;
uniform vec3 lp[${MAXL}]; uniform vec3 lc[${MAXL}]; uniform float lr[${MAXL}]; uniform int ln;
varying vec2 vU; varying vec3 vW,vN; varying float vG;
float h(vec2 p){ return fract(sin(dot(p,vec2(12.9898,78.233)))*43758.5453); }
void main(){ vec2 u= rep>0. ? fract(vW.xz/rep) : vU; vec4 t=texture2D(map,u); if(t.a<.1||vW.y<cut) discard;
  if(fade<1. && h(floor(vU*256.))>fade) discard;
  vec3 n=normalize(vN); float s=min(1., n.x*n.x*.6+n.y*n.y*((3.+n.y)/4.)+n.z*n.z*.8); s=mix(s,1.,soft);
  vec3 l=amb*s;
  for(int i=0;i<${MAXL};i++){ if(i>=ln) break; vec3 d=lp[i]-vW; float q=length(d); float a=max(0.,1.-q/lr[i]); a*=a; l+=lc[i]*a*(.3+.7*max(0.,dot(n,d/max(q,.001)))); }
  vec3 c=t.rgb*tint; vec3 o=c*(1.-exp(-l*1.5))*1.28; o=mix(o,c,vG); o=mix(o,t.rgb*emit,emitK); o=mix(o,vec3(.9,.12,.08)*max(l,vec3(.35)),hurt.x);
  if(heat>0.){ float T=heat*t.r*1.3; o+=vec3(smoothstep(.04,.42,T)*1.1, smoothstep(.1,1.05,T)*.95, smoothstep(.72,1.3,T)*.8); }
  float f=smoothstep(fogD.x,fogD.y,length(vW.xz)); gl_FragColor=vec4(mix(o,fogC,f),1.); }`;

function solid(map, o = {}) {
  return new THREE.ShaderMaterial({ vertexShader: solidVert, fragmentShader: solidFrag, side: THREE.DoubleSide, uniforms: { ...shared, map: { value: map }, tint: { value: new THREE.Color(o.tint || 0xffffff) }, emit: { value: new THREE.Color(0, 0, 0) }, emitK: { value: o.emitK || 0 }, hurt: { value: V3() }, soft: { value: o.soft ?? .45 }, fade: { value: 1 }, rep: { value: o.rep || 0 }, cut: { value: o.cut ?? -99 }, heat: { value: 0 } } });
}
function pixels(w, h, paint) {
  const c = document.createElement('canvas'); c.width = w; c.height = h; paint(c.getContext('2d'));
  const t = new THREE.CanvasTexture(c); t.magFilter = t.minFilter = THREE.NearestFilter; t.generateMipmaps = false; t.flipY = false; return t;
}
function quadGeometry(d) {
  const n = d.g.length, g = new THREE.BufferGeometry(), N = new Float32Array(n * 12), G = new Float32Array(n * 4), I = [];
  for (let i = 0; i < n; i++) { for (let k = 0; k < 4; k++) { N.set(d.n.slice(i * 3, i * 3 + 3), i * 12 + k * 3); G[i * 4 + k] = d.g[i]; } const a = i * 4; I.push(a, a + 3, a + 2, a, a + 2, a + 1); }
  g.setAttribute('position', new THREE.BufferAttribute(new Float32Array(d.p), 3)); g.setAttribute('uv', new THREE.BufferAttribute(new Float32Array(d.u), 2));
  g.setAttribute('normal', new THREE.BufferAttribute(N, 3)); g.setAttribute('glow', new THREE.BufferAttribute(G, 1)); g.setIndex(I); return g;
}

// ---------------------------------------------------------------- light: ribbons that face the eye, soft across; a torn veil is the same with a noise that eats it
class Ribbons {
  constructor(max, additive) {
    this.max = max; this.n = 0;
    this.P = new Float32Array(max * 3); this.C = new Float32Array(max * 4); this.A = new Float32Array(max * 4);
    const g = this.g = new THREE.BufferGeometry();
    g.setAttribute('position', new THREE.BufferAttribute(this.P, 3).setUsage(THREE.DynamicDrawUsage)); g.setAttribute('col', new THREE.BufferAttribute(this.C, 4).setUsage(THREE.DynamicDrawUsage)); g.setAttribute('aux', new THREE.BufferAttribute(this.A, 4).setUsage(THREE.DynamicDrawUsage));
    const I = new Uint32Array(max / 4 * 6); for (let i = 0, k = 0; i < max; i += 4) { I[k++] = i; I[k++] = i + 1; I[k++] = i + 2; I[k++] = i; I[k++] = i + 2; I[k++] = i + 3; } g.setIndex(new THREE.BufferAttribute(I, 1));
    this.mesh = new THREE.Mesh(g, new THREE.ShaderMaterial({
      transparent: true, depthWrite: false, side: THREE.DoubleSide, blending: additive ? THREE.AdditiveBlending : THREE.NormalBlending,
      vertexShader: `attribute vec4 col,aux; varying vec4 c,a; void main(){ c=col; a=aux; gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.); }`,
      fragmentShader: `precision highp float; varying vec4 c,a;
        float h(vec2 p){ return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453); }
        float n(vec2 p){ vec2 i=floor(p),f=fract(p); f=f*f*(3.-2.*f); return mix(mix(h(i),h(i+vec2(1,0)),f.x),mix(h(i+vec2(0,1)),h(i+vec2(1,1)),f.x),f.y); }
        void main(){ float s=abs(a.x), k=c.a;
          if(a.z<.5) k*=pow(max(0.,1.-s),1.6);                                                       // a hot line
          else if(a.z<1.5){ float q=n(vec2(a.y*1.1,a.x*2.4+a.y*.25))*.58+n(vec2(a.y*3.1,a.x*6.5))*.42; k*=smoothstep(a.w,a.w+.22,q)*(1.-s*s); }   // a torn veil
          else if(a.z<2.5){ float r=length(a.xy); float q=n(a.xy*2.3+a.w*17.)*.6+n(a.xy*6.+a.w*9.)*.4; k*=smoothstep(1.,.25,r)*smoothstep(.25,.6,q); }  // dust
          if(k<.004) discard; gl_FragColor=vec4(c.rgb,k); }` }));
    this.mesh.frustumCulled = false; this.mesh.renderOrder = additive ? 3 : 2;
  }
  begin() { this.n = 0; }
  vert(p, c, a, s, u, kind, w) { const i = this.n++; if (i >= this.max) return; this.P[i * 3] = p.x; this.P[i * 3 + 1] = p.y; this.P[i * 3 + 2] = p.z; this.C[i * 4] = c[0]; this.C[i * 4 + 1] = c[1]; this.C[i * 4 + 2] = c[2]; this.C[i * 4 + 3] = a; this.A[i * 4] = s; this.A[i * 4 + 1] = u; this.A[i * 4 + 2] = kind; this.A[i * 4 + 3] = w; }
  end() { this.n = Math.min(this.n, this.max); for (const k of ['position', 'col', 'aux']) { const a = this.g.attributes[k]; a.needsUpdate = true; a.updateRange.count = this.n * a.itemSize; } this.g.setDrawRange(0, this.n / 4 * 6); }
  /** pts: points; w, a: a number or a function of 0..1; kind 0 line, 1 veil (erode: how much is eaten), 3 flat; flat: lies on the ground */
  strip(pts, w, c, a, kind = 0, erode = 0, u0 = 0, flat = false) {
    const m = pts.length; if (m < 2) return; let L = u0; const W = typeof w === 'function' ? w : () => w, Al = typeof a === 'function' ? a : () => a; let pl, pr, pu, pa;
    for (let i = 0; i < m; i++) {
      const p = pts[i], q = pts[Math.min(m - 1, i + 1)], o = pts[Math.max(0, i - 1)], t = i / (m - 1); _t.subVectors(q, o);
      if (flat) _s.set(-_t.z, 0, _t.x); else { _e.subVectors(eye, p); _s.crossVectors(_t, _e); }
      const l = _s.length(); if (l > 1e-9) _s.multiplyScalar(W(t) / l);
      const r = V3(p.x + _s.x, p.y + _s.y, p.z + _s.z), q2 = V3(p.x - _s.x, p.y - _s.y, p.z - _s.z), al = Al(t); if (i) { L += p.distanceTo(o); this.vert(pl, c, pa, -1, pu, kind, erode); this.vert(pr, c, pa, 1, pu, kind, erode); this.vert(r, c, al, 1, L, kind, erode); this.vert(q2, c, al, -1, L, kind, erode); }
      pr = r; pl = q2; pu = L; pa = al;
    }
  }
  line(a, b, w, c, al, kind = 0, erode = 0, u0 = 0) { this.strip([a, b], w, c, al, kind, erode, u0); }
  puff(p, r, c, a, sd) { const q = (x, y) => V3(p.x + (camR.x * x + camU.x * y) * r, p.y + (camR.y * x + camU.y * y) * r, p.z + (camR.z * x + camU.z * y) * r); this.vert(q(-1, -1), c, a, -1, -1, 2, sd); this.vert(q(1, -1), c, a, 1, -1, 2, sd); this.vert(q(1, 1), c, a, 1, 1, 2, sd); this.vert(q(-1, 1), c, a, -1, 1, 2, sd); }
}
const _t = V3(), _e = V3(), _s = V3(), eye = V3(), camR = V3(), camU = V3();

/** A channel of lightning: the middle of each piece is pushed aside, again and again. */
function bolt(a, b, sd, rough = .16, deep = 5) {
  let pts = [a.clone(), b.clone()], amp = a.distanceTo(b) * rough, k = 0;
  for (let g = 0; g < deep; g++) { const out = [pts[0]]; for (let i = 1; i < pts.length; i++) { const m = pts[i - 1].clone().lerp(pts[i], .5); m.x += (hash(sd, k, 1) * 2 - 1) * amp; m.y += (hash(sd, k, 2) * 2 - 1) * amp; m.z += (hash(sd, k++, 3) * 2 - 1) * amp; out.push(m, pts[i]); } pts = out; amp *= .52; }
  return pts;
}
