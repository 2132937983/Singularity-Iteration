// PROJECT BASTION II: the programs for the graphics card. GLSL ES 3.00; what they use (textures of three dimensions, several targets, instances) the game's GLSL 150 has too.
const HEAD = `#version 300 es
precision highp float; precision highp int; precision highp sampler3D;
`;
// ---- the light that stands in the room: for each cell how much comes (x) and from where (yzw), one texture for each colour
const LIGHT = `
uniform sampler3D uR, uG, uB, uRad; uniform vec3 uLo, uDim; uniform float uVox;
uniform vec3 uSkyTop, uSkyLow, uSunDir, uSunCol; uniform float uHeaven; uniform vec2 uOpenAir; // how much of the sky comes in; what the sky and the sun give outside
float sh(vec4 s, vec3 n) { float l = s.x; if (l < 1e-5) return 0.; vec3 d = s.yzw / l; float r = min(length(d), .999), p = 1. + 2. * r, a = (1. - r) / (1. + r); float q = .5 + .5 * dot(d, n) / max(r, 1e-4); return l * (a + (1. - a) * (p + 1.) * pow(max(q, 0.), p)); }
vec3 come(vec3 p, vec3 n) { vec3 t = (p - uLo) / uDim; if (any(lessThan(t, vec3(0))) || any(greaterThan(t, vec3(1)))) return uOpenAir.x * vec3(.86, .96, 1.12) * (.55 + .45 * n.y) * 1.3 + uOpenAir.y * uSunCol * max(0., dot(n, uSunDir)); return vec3(sh(texture(uR, t), n), sh(texture(uG, t), n), sh(texture(uB, t), n)); }
vec3 heaven(vec3 d) { return mix(uSkyLow, uSkyTop, smoothstep(-.02, .5, d.y)); }
`;
const SCAN = `
uniform vec4 uScanA[4], uScanB[4]; uniform vec4 uView; // A: middle, kind (0 none 1 cube 2 plane 3 ball); B: front, tail, strength, -; uView: middle, front
vec2 scan(vec3 p) {
  vec2 o = vec2(0); vec3 c = (floor(p * 8.) + .5) / 8.;
  for (int i = 0; i < 4; i++) { float k = uScanA[i].w; if (k < .5) continue;
    vec3 q = c - uScanA[i].xyz; float d = k < 1.5 ? max(abs(q.x), max(abs(q.y), abs(q.z))) : k < 2.5 ? dot(c, uScanA[i].xyz) : length(q);
    d = uScanB[i].x - d; if (d < 0. || d > uScanB[i].y) continue;
    o = max(o, uScanB[i].z * vec2(pow(1. - d / uScanB[i].y, 1.5), d < .13 ? 1. : 0.)); }
  return o; }
float seen(vec3 p) { if (uView.w <= 0.) return 0.; vec3 q = abs((floor(p * 8.) + .5) / 8. - uView.xyz); return clamp((uView.w - max(q.x, max(q.y, q.z))) * 1.2, 0., 1.); }
`;
const SHADE = LIGHT + SCAN + `
uniform vec3 uEye; uniform vec4 uOcc[24]; uniform int uOccN; uniform vec4 uLamp[24]; uniform int uLampN; uniform float uExp, uQual; uniform vec4 uFog, uCut; uniform vec3 uPoche; uniform vec3 uMood; uniform float uKeep; // uKeep: this thing stays as it is when the world steps back
vec3 cone(vec3 p, vec3 d, float ap, int steps) {
  vec3 c = vec3(0), q = vec3(.5); float a = 0., t = uVox * (1.1 + .5 * fract(52.9829 * fract(dot(gl_FragCoord.xy, vec2(.06711, .00584))))); bool out_ = false;
  for (int i = 0; i < steps; i++) { float w = max(uVox, ap * t); q = (p + d * t - uLo) / uDim; if (any(lessThan(q, vec3(0))) || any(greaterThan(q, vec3(1)))) { out_ = true; break; }
    vec4 s = textureLod(uRad, q, log2(w / uVox)); float k = smoothstep(0., uVox * 2.5, t); c += (1. - a) * s.rgb * k; a += (1. - a) * min(1., s.a) * k; if (a > .96) break; t += w * .62; }
  return c + (1. - a) * (out_ ? heaven(d) * uHeaven : come(uLo + clamp(q, 0., 1.) * uDim, -d) * .12); }
vec3 tone(vec3 c) { c *= uExp; c = (c * (2.35 * c + .10)) / (c * (2.28 * c + .62) + .16); return pow(clamp(c, 0., 1.), vec3(1. / 2.2)); }
// kinds: 0 worked metal, 1 a floor, 2 rock and plain blocks, 3 cloth and skin, 4 equipment
vec3 shade(vec3 alb, vec3 P, vec3 N, float ao, int kind, float glow) {
  vec3 Ve = normalize(uEye - P), q = P + N * uVox * .75; float nv = max(dot(N, Ve), 0.);
  float sat = max(alb.r, max(alb.g, alb.b)) - min(alb.r, min(alb.g, alb.b));
  float metal = kind == 2 || kind == 3 ? 0. : clamp(1. - sat * 1.6, .25, 1.);
  float shut = 1.;
  for (int i = 0; i < uOccN; i++) { vec3 d = uOcc[i].xyz - P; float r = uOcc[i].w, l = length(d); if (l > r * 7.) continue;
    shut *= 1. - clamp(dot(N, d) / l * r * r / (l * l) * .9, 0., .8);
    if (N.y > .4 && d.y > 0.) { float w = length(d.xz); shut *= 1. - .55 * smoothstep(r * 1.15 + d.y * .22, r * .25, w) * exp(-d.y * .28); } }
  float o = ao * shut; vec3 light = come(q, N);
  vec3 ao3 = o / (o + (1. - o) * (1. - alb * .8));
  for (int i = 0; i < uLampN; i += 2) { vec3 d = uLamp[i].xyz - P; float l = length(d), r = uLamp[i].w; if (l > r) continue; float f = 1. - l / r; light += uLamp[i + 1].rgb * f * f * (.25 + .75 * max(0., dot(N, d / l))); }
  vec3 c = alb * light * ao3 * mix(1., .46, metal) / 3.1416;
  if (kind != 3) {
    float f = pow(1. - nv, 5.); vec3 R = reflect(-Ve, N);
    float ap = kind == 1 ? .16 : kind == 2 ? .9 : kind == 4 ? .34 : .42, k = kind == 1 ? .30 + .55 * f : kind == 2 ? .05 + .12 * f : metal * (.72 + .28 * f);
    vec3 F = kind == 2 ? vec3(k) : mix(vec3(1), alb, .8) * k;
    c += F * cone(q, R, ap, kind == 2 ? 6 : kind == 1 ? int(44. * uQual) : int(26. * uQual)) * mix(.35, 1., o);
    for (int i = 0; i < uLampN; i += 2) { vec3 d = uLamp[i].xyz - P; float l = length(d), r = uLamp[i].w; if (l > r) continue; float h = max(0., dot(N, normalize(d / l + Ve))); c += F * uLamp[i + 1].rgb * pow(h, 40.) * (1. - l / r) * .8; }
  }
  return c + alb * glow; }
vec3 finish(vec3 c, vec3 alb, vec3 P, vec3 N, float lit) {
  float d = distance(P, uEye); c = mix(c, uFog.rgb, 1. - exp(-pow(d * uFog.w, 1.5))); c = tone(c) * uMood;
  vec2 s = scan(P); float v = seen(P) * (1. - uKeep);
  if (v + s.x > 0.) {
    float l = dot(c, vec3(.3, .6, .1)); vec3 n = abs(N); vec2 w = n.y > .6 ? P.xz : n.x > .6 ? P.zy : P.xy;
    vec2 g = fract(w * 4. + .5) - .5, b = fract(w + .5) - .5; vec2 px = fwidth(w);
    float near = clamp(1.6 - max(px.x, px.y) * 22., 0., 1.), dot4 = step(max(abs(g.x), abs(g.y)), .11) * near, plus = step(min(abs(b.x), abs(b.y)), .014) * step(max(abs(b.x), abs(b.y)), .075);
    vec3 dig = vec3(.012, .016, .022) + floor(l * 5.) / 5. * .2 + dot4 * .17 + plus * .6;
    vec3 look = vec3(l) * vec3(.34, .37, .41) * .85 + plus * .2;                      // the view of the lattice: the world steps back
    c = mix(c, look, v * .92); c = mix(c, dig, min(1., s.x * 1.25)); c = mix(c, vec3(1), s.y); }
  return c; }
`;
export const S = {
  wall: [HEAD + `layout(location=0) in vec3 aP; layout(location=1) in vec2 aT; layout(location=2) in vec4 aN; layout(location=3) in vec4 aM; // M: part, open, kind, group
#ifdef MOVES
struct Part { mat4 m; vec4 fx; }; layout(std140) uniform Parts { Part p[64]; }; flat out vec4 vFx; out vec3 vO;
#endif
uniform mat4 uCam; out vec3 vP, vN; out vec2 vT; out float vA; flat out ivec3 vK;
void main() { vec3 P = aP, N = aN.xyz;
#ifdef MOVES
  int i = int(aM.x + .5); mat4 m = p[i].m; P = (m * vec4(aP, 1)).xyz; N = mat3(m) * N; vFx = p[i].fx; vO = aP;
#endif
  vP = P; vN = N; vT = aT; vA = aM.y / 255.; vK = ivec3(int(aN.w * 127. + .5), int(aM.z + .5), int(aM.w + .5)); gl_Position = uCam * vec4(P, 1); }`,
  HEAD + `in vec3 vP, vN; in vec2 vT; in float vA; flat in ivec3 vK; out vec4 o; uniform sampler2D uTex; uniform float uLevel[16];
#ifdef MOVES
flat in vec4 vFx; in vec3 vO; uniform vec3 uTint;
#endif
` + SHADE + `
float hash(vec3 p) { p = fract(p * vec3(.1031, .1030, .0973)); p += dot(p, p.yxz + 33.33); return fract((p.x + p.y) * p.z); }
void main() { if (dot(vP, uCut.xyz) > uCut.w) discard; if (uCut.w < 900. && !gl_FrontFacing) { o = vec4(uPoche, 1); return; } float edge = 0., give = uLevel[vK.z];
#ifdef MOVES
  if (vFx.y > 0. && vFx.y < 2.) { vec3 c = floor(vO * 8. + .001 * vN); float h = hash(c + 7.); if (h < vFx.y) discard; edge = step(h, vFx.y + .10) * step(.001, vFx.y); }
  if (vFx.y >= 2.) { bool up = vFx.y > 50.; float cut = vFx.y - (up ? 62. : 12.), y = floor(vP.y * 8. + .001) / 8. + hash(floor(vO * 8. + .001 * vN) + 3.) * .34, d = up ? y - cut : cut - y; if (d < 0.) discard; edge = step(d, .11); } // gone 2..50: there up to the height gone - 12; 52..: there from the height gone - 62
  give = vFx.x;
#endif
  vec3 t = texture(uTex, vT).rgb, a = pow(t, vec3(2.2)), N = normalize(vN); bool lit = (vK.x & 1) != 0;
#ifdef MOVES
  a *= uTint;
#endif
  vec3 c = shade(a, vP, N, lit ? 1. : mix(.28, 1., vA), vK.y, lit ? give * 2.6 : 0.);
  c = finish(c, a, vP, N, lit ? give : 0.);
#ifdef MOVES
  if (vFx.z > 0.) { float l = dot(c, vec3(.3, .6, .1)); vec2 g = fract(vT * vec2(textureSize(uTex, 0)) / 4.) ; c = mix(c, vec3(floor(l * 4.) / 4. * .4) + step(g.x, .25) * step(g.y, .25) * .3, vFx.z); }
  c = mix(c, vec3(1), edge * .9); c += vFx.w;
#endif
  o = vec4(c, 1); }`],
  glass: [null, HEAD + `in vec3 vP, vN; in vec2 vT; in float vA; flat in ivec3 vK; out vec4 o; uniform sampler2D uTex; uniform float uLevel[16];
` + SHADE + `void main() { if (dot(vP, uCut.xyz) > uCut.w) discard; vec3 N = normalize(vN), V = normalize(uEye - vP); float f = pow(1. - abs(dot(N, V)), 4.); vec3 R = reflect(-V, N); vec3 c = tone(cone(vP + N * uVox, R, .12, 24)); c = mix(vec3(.04, .06, .075), c, .35 + .6 * f); o = vec4(c, .22 + .6 * f); }`],
  unit: [HEAD + `layout(location=0) in vec3 iP; layout(location=1) in vec4 iQ; layout(location=2) in vec3 iS; // S: size, white, glow
uniform mat4 uCam; out vec3 vP, vN; out vec2 vU; flat out vec3 vS; flat out int vF;
vec3 turn(vec4 q, vec3 v) { return v + 2. * cross(q.xyz, cross(q.xyz, v) + q.w * v); }
void main() { int f = gl_VertexID / 6, c = gl_VertexID % 6; vec2 u = vec2((0x32 >> c) & 1, (0x2c >> c) & 1); int a = f / 2; float s = float(f % 2) * 2. - 1.;
  vec3 v; v[a] = s; v[(a + 1) % 3] = (s > 0. ? u.x : 1. - u.x) * 2. - 1.; v[(a + 2) % 3] = u.y * 2. - 1.; vec3 n = vec3(0); n[a] = s;
  vP = iP + turn(iQ, v * iS.x * .5); vN = turn(iQ, n); vU = u; vS = iS; vF = f; gl_Position = uCam * vec4(vP, 1); }`,
  HEAD + `in vec3 vP, vN; in vec2 vU; flat in vec3 vS; flat in int vF; out vec4 o;
` + SHADE + `void main() { if (dot(vP, uCut.xyz) > uCut.w) discard; vec2 e = min(vU, 1. - vU); float b = min(e.x, e.y), rim = step(b, .16); vec3 a = vF == 5 ? vec3(.62, .66, .70) : mix(vec3(.030, .034, .040), vec3(.10, .115, .13), rim); a = mix(a, vec3(.8), vS.y);
  float core = vF == 5 ? step(.34, b) * vS.z : 0.; vec3 N = normalize(vN); vec3 c = shade(a, vP, N, 1., 4, 0.); c = finish(c, a, vP, N, 0.); o = vec4(mix(c, vec3(.86, .95, 1.), core), 1); }`],
  // ---- lines: each a strip that keeps its width on the screen
  line: [HEAD + `layout(location=0) in vec3 aA; layout(location=1) in vec3 aB; layout(location=2) in vec4 aC; // C: weight or alpha, width, part or grey, dash
#ifdef MOVES
struct Part { mat4 m; vec4 fx; }; layout(std140) uniform Parts { Part p[64]; }; uniform vec4 uGhost;
#endif
` + SCAN + `uniform mat4 uCam; uniform vec2 uPix; uniform vec3 uEye; uniform vec4 uLine; out float vA, vL, vX; flat out vec3 vC; flat out float vD;
void main() { vec3 a = aA, b = aB; float al = aC.x, w = aC.y;
#ifdef MOVES
  mat4 m = p[int(aC.z + .5)].m; a = (m * vec4(a, 1)).xyz; b = (m * vec4(b, 1)).xyz; if (length(m[0].xyz) < 1e-4) al = 0.; vC = uGhost.rgb;
#else
  vC = vec3(aC.z);
#endif
  vec4 A = uCam * vec4(a, 1), B = uCam * vec4(b, 1); float n = .06;
  if (A.w < n && B.w < n) { gl_Position = vec4(2, 2, 2, 1); return; }
  if (A.w < n) { float t = (n - A.w) / (B.w - A.w); A = mix(A, B, t); a = mix(a, b, t); } else if (B.w < n) { float t = (n - B.w) / (A.w - B.w); B = mix(B, A, t); b = mix(b, a, t); }
  vec2 s = (B.xy / B.w - A.xy / A.w) / uPix, d = s / max(length(s), 1e-4); int i = gl_VertexID; vec4 P = i < 2 ? A : B; vec3 W = i < 2 ? a : b; float q = float(i & 1) * 2. - 1.;
  float far = clamp(1.25 - distance(W, uEye) * uLine.z, .12, 1.);
  if (uLine.x > 0.) { float v = seen(W), g = uLine.x; vec2 r = scan(W);
#ifdef MOVES
    g = uGhost.w; r.x *= min(1., g * 2.) * smoothstep(.5, .95, al); // a sweep shows the outline of a thing, not all of its edges
#else
    g *= smoothstep(.55, 1., al);
#endif
    vA = max(v * al * g, min(1., r.x * 1.3) * al) * far; } else
#ifdef MOVES
  vA = al * uGhost.w;
#else
  vA = al;
#endif
  vL = length(s); vX = i < 2 ? 0. : vL; vD = aC.w; vec2 e = vec2(-d.y, d.x) * q * (w * uLine.y * .5) + d * (i < 2 ? -.5 : .5);
  gl_Position = P + vec4(e * uPix * P.w, -uLine.w * P.w * .0006, 0); }`,
  HEAD + `in float vA, vL, vX; flat in vec3 vC; flat in float vD; out vec4 o; uniform float uDot; void main() { if (vA < .01) discard; float s = max(uDot, vD); if (s > 0. && fract(vX / s) > .42) discard; o = vec4(vC, vA); }`],
  glow: [HEAD + `layout(location=0) in vec3 aP; layout(location=1) in vec4 aC; uniform mat4 uCam; out vec4 vC; void main() { vC = aC; gl_Position = uCam * vec4(aP, 1); }`, HEAD + `in vec4 vC; out vec4 o; void main() { o = vec4(vC.rgb * vC.a, 1); }`],
  sky: [HEAD + `out vec2 vU; void main() { vU = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2); gl_Position = vec4(vU * 2. - 1., .9999999, 1); }`, HEAD + `in vec2 vU; out vec4 o; uniform mat4 uInv; uniform vec3 uEye; ` + LIGHT + `uniform float uExp; uniform vec3 uMood; uniform vec4 uView;
void main() { vec4 p = uInv * vec4(vU * 2. - 1., 1, 1); vec3 d = normalize(p.xyz / p.w - uEye); vec3 c = heaven(d); vec3 a = abs(d - uSunDir); c += uSunCol * (max(a.x, max(a.y, a.z)) < .045 ? 3. : 0.) * .2; c *= uExp; c = (c * (2.35 * c + .05)) / (c * (2.28 * c + .62) + .16); c = pow(clamp(c, 0., 1.), vec3(1. / 2.2)) * uMood; float l = dot(c, vec3(.3, .6, .1)); o = vec4(mix(c, vec3(l) * .3, uView.w > 30. ? .9 : 0.), 1); }`],
};
// ---- what is worked out once: the light of each group of lamps, cell by cell
const MARCH = `
uniform sampler3D uCell; uniform ivec3 uN; uniform int uLayer; uniform vec3 uLo; uniform float uVox;
float rnd(ivec3 p, int k) { uint h = uint(p.x) * 374761393u + uint(p.y) * 668265263u + uint(p.z) * 2246822519u + uint(k) * 3266489917u; h = (h ^ (h >> 13)) * 1274126177u; return float((h ^ (h >> 16)) & 0xffffffu) / 16777216.; }
bool go(vec3 o, vec3 d, float far, float thr, out ivec3 cell, out vec3 n) { // places in cells
  ivec3 c = ivec3(floor(o)), st = ivec3(sign(d)); vec3 inv = 1. / max(abs(d), vec3(1e-6)), t = (mix(vec3(c) + 1. - o, o - vec3(c), lessThan(d, vec3(0)))) * inv; n = vec3(0); float at = 0.;
  for (int i = 0; i < 300; i++) {
    if (t.x < t.y && t.x < t.z) { at = t.x; c.x += st.x; t.x += inv.x; n = vec3(-st.x, 0, 0); } else if (t.y < t.z) { at = t.y; c.y += st.y; t.y += inv.y; n = vec3(0, -st.y, 0); } else { at = t.z; c.z += st.z; t.z += inv.z; n = vec3(0, 0, -st.z); }
    if (at > far) return false; cell = c; if (any(lessThan(c, ivec3(0))) || any(greaterThanEqual(c, uN))) return false; if (texelFetch(uCell, c, 0).r > thr) return true; }
  return false; }
`;
const FULL = HEAD + `void main() { gl_Position = vec4(vec2((gl_VertexID << 1) & 2, gl_VertexID & 2) * 2. - 1., 0, 1); }`;
export const BAKE = {
  direct: [FULL, HEAD + MARCH + `out vec4 o; uniform vec4 uL[96]; uniform int uLn; uniform vec3 uSunDir; uniform float uSun;
void main() { ivec3 c = ivec3(ivec2(gl_FragCoord.xy), uLayer); o = vec4(0); if (texelFetch(uCell, c, 0).r > .5) return; vec3 p = vec3(c) + .5, W = uLo + p * uVox; ivec3 h; vec3 n;
  for (int i = 0; i < uLn; i++) { vec4 a = uL[i * 4], b = uL[i * 4 + 1]; if (dot(W - a.xyz, b.xyz) <= 0.) continue; vec3 q = a.xyz - W; if (a.w / dot(q, q) < .0015) continue;
    for (int k = 0; k < 2; k++) { vec3 s = a.xyz + uL[i * 4 + 2].xyz * (rnd(c, i * 4 + k * 2) + float(k) - 1.) + uL[i * 4 + 3].xyz * (rnd(c, i * 4 + k * 2 + 1) * 2. - 1.) + b.xyz * uVox * .55, d = s - W; float l = length(d); d /= l;
      float f = a.w * .5 * max(0., dot(-d, b.xyz)) / max(l * l, .12); if (go(p, d, l / uVox - .6, .15 + .7 * rnd(c, 99 + i + k), h, n)) continue; o += vec4(f, f * d) * .25; } }
  if (uSun > 0.) { int ok = 0; for (int k = 0; k < 4; k++) { vec3 j = vec3(rnd(c, k * 3), rnd(c, k * 3 + 1), rnd(c, k * 3 + 2)) - .5; if (!go(p + j * .9, uSunDir, 999., .5, h, n)) ok++; } float f = uSun * float(ok) * .25; o += vec4(f, f * uSunDir) * .25; } }`],
  bounce: [FULL, HEAD + MARCH + `out vec4 o; uniform sampler3D uBefore; uniform float uSky, uGround;
float sh(vec4 s, vec3 n) { float l = s.x; if (l < 1e-6) return 0.; vec3 d = s.yzw / l; float r = min(length(d), .999), p = 1. + 2. * r, a = (1. - r) / (1. + r); float q = .5 + .5 * dot(d, n) / max(r, 1e-4); return l * (a + (1. - a) * (p + 1.) * pow(max(q, 0.), p)); }
void main() { ivec3 c = ivec3(ivec2(gl_FragCoord.xy), uLayer); o = vec4(0); if (texelFetch(uCell, c, 0).r > .5) return; vec3 p = vec3(c) + .5; const int N = 64; float a0 = rnd(c, 5) * 6.2832; ivec3 h; vec3 n;
  for (int i = 0; i < N; i++) { float y = 1. - (float(i) + .5) * 2. / float(N), r = sqrt(1. - y * y), a = a0 + float(i) * 2.39996; vec3 d = vec3(cos(a) * r, y, sin(a) * r); float f;
    if (go(p, d, 999., .15 + .7 * rnd(c, i), h, n)) { ivec3 e = h + ivec3(n); vec4 m = texelFetch(uCell, h, 0); f = m.g * sh(texelFetch(uBefore, clamp(e, ivec3(0), uN - 1), 0), n) / 3.1416; } else f = d.y > 0. ? uSky : uSky * uGround;
    f *= 12.566 / float(N); o += vec4(f, f * d) * .25; } }`],
  smooth: [FULL, HEAD + `out vec4 o; uniform sampler3D uCell, uBefore; uniform int uLayer; uniform ivec3 uN; uniform int uFill;
void main() { ivec3 c = ivec3(ivec2(gl_FragCoord.xy), uLayer); bool in_ = texelFetch(uCell, c, 0).r > .5; vec4 s = texelFetch(uBefore, c, 0); if (uFill == 1 && !in_) { o = s; return; } if (uFill == 0 && in_) { o = vec4(0); return; } vec4 a = vec4(0); float w = 0.;
  for (int z = -1; z <= 1; z++) for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) { ivec3 q = c + ivec3(x, y, z); if (any(lessThan(q, ivec3(0))) || any(greaterThanEqual(q, uN)) || texelFetch(uCell, q, 0).r > .5) continue; float k = float((2 - abs(x)) * (2 - abs(y)) * (2 - abs(z))); a += k * texelFetch(uBefore, q, 0); w += k; }
  o = w > 0. ? a / w : vec4(0); }`],
  sum: [FULL, HEAD + `layout(location=0) out vec4 oR; layout(location=1) out vec4 oG; layout(location=2) out vec4 oB; layout(location=3) out vec4 oX; uniform sampler3D uCell, uSet[6]; uniform vec3 uCol[6]; uniform vec3 uGive[16]; uniform int uLayer;
void main() { ivec3 c = ivec3(ivec2(gl_FragCoord.xy), uLayer); vec4 s[6]; s[0] = texelFetch(uSet[0], c, 0); s[1] = texelFetch(uSet[1], c, 0); s[2] = texelFetch(uSet[2], c, 0); s[3] = texelFetch(uSet[3], c, 0); s[4] = texelFetch(uSet[4], c, 0); s[5] = texelFetch(uSet[5], c, 0);
  oR = oG = oB = vec4(0); for (int i = 0; i < 6; i++) { oR += s[i] * uCol[i].r; oG += s[i] * uCol[i].g; oB += s[i] * uCol[i].b; } vec4 m = texelFetch(uCell, c, 0);
  vec3 e = m.g * 1.5 * vec3(oR.x, oG.x, oB.x) / 3.1416 + m.b * uGive[int(m.a * 255. + .5)]; oX = vec4(e * m.r, m.r); }`],
};
