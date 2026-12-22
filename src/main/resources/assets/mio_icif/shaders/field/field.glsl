// Coherent field: what all materials share. Included by name ("#include field"), so the same files run in the game (GLSL 150)
// and in tools/field_preview (WebGL 2). Keep to the common subset: float literals, no implicit conversions.
//
// Space: camera-relative world axes (camera at the origin, blocks). Light is written as premultiplied HDR colour, alpha is how
// much of the scene behind it is taken away.

uniform mat4 InvViewProj;
uniform vec2 TargetSize;    // pixels of the target being drawn
uniform float PixelAngle;   // radians one pixel spans at the centre of the view
uniform float Time;         // seconds, wrapped at 1024 pi
uniform sampler2D SceneDepth;

const float PI = 3.14159265;
const float TAU = 6.28318531;
const float FAR_AWAY = 1.0e5;

vec2 screenUv() { return gl_FragCoord.xy / TargetSize; }

vec3 unproject(vec2 uv, float ndcZ) {
    vec4 p = InvViewProj * vec4(uv * 2.0 - 1.0, ndcZ, 1.0);
    return p.xyz / p.w;
}

// View bobbing moves the eye a little, so the origin of the ray is not exactly the camera.
void pixelRay(vec2 uv, out vec3 origin, out vec3 dir) {
    origin = unproject(uv, -1.0);
    dir = normalize(unproject(uv, 0.92) - origin);
}

// Distance along the ray to what the world shows there.
float sceneDistance(vec2 uv, vec3 origin, vec3 dir) {
    float d = texture(SceneDepth, uv).r;
    if (d >= 0.999999) return FAR_AWAY;
    return dot(unproject(uv, d * 2.0 - 1.0) - origin, dir);
}

float sat(float x) { return clamp(x, 0.0, 1.0); }
float sq(float x) { return x * x; }

// How far a face is turned away, to a power. Rounding makes a face seen straight on a little more than 1, and the power of a
// negative number is no number: one such pixel would spread through the whole glow.
float turned(float facing, float power) { return pow(max(1.0 - facing, 0.0), power); }

float hash1(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float waver(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = mix(hash1(i), hash1(i + vec3(1.0, 0.0, 0.0)), f.x);
    float b = mix(hash1(i + vec3(0.0, 1.0, 0.0)), hash1(i + vec3(1.0, 1.0, 0.0)), f.x);
    float c = mix(hash1(i + vec3(0.0, 0.0, 1.0)), hash1(i + vec3(1.0, 0.0, 1.0)), f.x);
    float d = mix(hash1(i + vec3(0.0, 1.0, 1.0)), hash1(i + vec3(1.0, 1.0, 1.0)), f.x);
    return mix(mix(a, b, f.y), mix(c, d, f.y), f.z);
}

// Interleaved gradient noise: hides the steps of a march.
float dither(vec2 px) { return fract(52.9829189 * fract(dot(px, vec2(0.06711056, 0.00583715)))); }

// ---------------------------------------------------------------- the three laws

// Coherence is contrast. Many-beam interference (Airy function): the finesse makes razor lines out of soft bands.
// w: phase that one pixel spans; a line never gets thinner than a pixel, and too fine a pattern turns into its mean.
float fringe(float phase, float finesse, float w) {
    float f = min(finesse, 7.0 / max(w * w, 1.0e-5));
    float s = sin(phase * 0.5);
    float mean = 1.0 / sqrt(1.0 + finesse);
    return mix(1.0 / (1.0 + f * s * s), mean, smoothstep(1.4, 3.0, w));
}

float finesseOf(float coherence) { return mix(0.6, 46.0, coherence * coherence); }

// Frequency shift is colour. -1 stretched (red), 0 at rest (cold white), +1 compressed (blue).
vec3 shiftColor(float s) {
    vec3 rest = vec3(0.80, 0.91, 1.00);
    vec3 blue = vec3(0.20, 0.42, 1.00), red = vec3(1.00, 0.33, 0.10);
    return s >= 0.0 ? mix(rest, blue, sat(s)) : mix(rest, red, sat(-s));
}

// Colour of a thin film for an optical path: the only place where the suit shows more than one hue, and it stays pale.
vec3 film(float path) {
    vec3 c = 0.5 + 0.5 * cos(TAU * (path * vec3(1.00, 1.19, 1.43) + vec3(0.00, 0.06, 0.18)));
    return mix(vec3(dot(c, vec3(0.30, 0.50, 0.20))), c, 0.62);
}

// Phase is form. Six standing waves along the five-fold axes of an icosahedron: a quasicrystal, ordered and never repeating.
const vec3 A0 = vec3(0.0, 0.525731, 0.850651);
const vec3 A1 = vec3(0.0, -0.525731, 0.850651);
const vec3 A2 = vec3(0.850651, 0.0, 0.525731);
const vec3 A3 = vec3(-0.850651, 0.0, 0.525731);
const vec3 A4 = vec3(0.525731, 0.850651, 0.0);
const vec3 A5 = vec3(-0.525731, 0.850651, 0.0);

// x: position in wavelengths / 2 pi. drift moves the phases against each other (the pattern flows, it does not slide).
// blur 0..1 loses the phase relation. Returns the value -1..1 and its gradient.
vec4 quasi(vec3 x, float drift, float blur) {
    float n = blur * 5.0;
    vec3 j = blur > 0.001 ? vec3(waver(x * 1.3 + 7.0), waver(x * 1.7 + 31.0), waver(x * 2.1 + 53.0)) - 0.5 : vec3(0.0);
    float p0 = dot(A0, x) + drift + n * j.x;
    float p1 = dot(A1, x) - drift * 0.83 + n * j.y;
    float p2 = dot(A2, x) + drift * 0.71 + n * j.z;
    float p3 = dot(A3, x) - drift * 0.59 - n * j.x;
    float p4 = dot(A4, x) + drift * 0.47 - n * j.y;
    float p5 = dot(A5, x) - drift * 0.41 - n * j.z;
    float v = cos(p0) + cos(p1) + cos(p2) + cos(p3) + cos(p4) + cos(p5);
    vec3 g = -(A0 * sin(p0) + A1 * sin(p1) + A2 * sin(p2) + A3 * sin(p3) + A4 * sin(p4) + A5 * sin(p5));
    return vec4(g, v) / 6.0;
}

// A line where the value crosses a level, of constant width: grad is the change of value per pixel.
float contour(float value, float level, float grad, float widthPx) {
    return 1.0 - smoothstep(widthPx * 0.5, widthPx * 0.5 + 1.0, abs(value - level) / max(grad, 1.0e-5));
}

// Hexagon cells of a plane: xy the cell, z the distance to its edge (0 at the edge).
vec3 hexCell(vec2 p) {
    const vec2 r = vec2(1.0, 1.7320508);
    vec2 h = r * 0.5;
    vec2 a = mod(p, r) - h, b = mod(p - h, r) - h;
    vec2 g = dot(a, a) < dot(b, b) ? a : b;
    vec2 q = abs(g);
    return vec3(p - g, 0.5 - max(dot(q, normalize(r)), q.x));
}

// A place on a surface as two coordinates: seen along the axis its normal is nearest to.
vec2 facePlane(vec3 p, vec3 n) {
    vec3 a = abs(n);
    return a.x > a.y && a.x > a.z ? p.zy : (a.y > a.z ? p.xz : p.xy);
}
