#version 150
// PROJECT LATTICE: what the trial looks share. Each look is this file and a body; the one that was chosen became shaders/program/lattice_sight.fsh.
uniform sampler2D DiffuseSampler;
uniform sampler2D DepthSampler;
uniform vec2 OutSize;
uniform float Strength, Front, DepthA, DepthB, TanX, TanY;
uniform float LookX, LookY, LookZ, UpX, UpY, UpZ, EyeX, EyeY, EyeZ, CellX, CellY, CellZ;
uniform mat4 Box0, Box1, Box2, Box3, Box4, Box5, Box6, Box7;
in vec2 texCoord;
out vec4 fragColor;
float near(vec2 at) { float d = texture(DepthSampler, at).r; return d >= 1.0 ? 0.0 : max(0.0, (d * 2.0 - 1.0 + DepthA) / DepthB); }
vec3 LOOK, UP, RIGHT, EYE;
void camera() { LOOK = vec3(LookX, LookY, LookZ); UP = vec3(UpX, UpY, UpZ); RIGHT = cross(LOOK, UP); EYE = vec3(EyeX, EyeY, EyeZ); }
vec3 way(vec2 at) { vec2 s = at * 2.0 - 1.0; return LOOK + RIGHT * s.x * TanX + UP * s.y * TanY; }
vec3 place(vec2 at, float n) { return EYE + way(at) / max(n, 1.0e-5); }
struct Spot { float n, far, edge, light, foot; vec3 c, p, normal, wide; };
Spot spot() {
    Spot o; camera();
    o.c = texture(DiffuseSampler, texCoord).rgb; o.light = dot(o.c, vec3(0.30, 0.59, 0.11));
    o.n = near(texCoord); o.far = o.n > 0.0 ? 1.0 / o.n : 1.0e6;
    o.p = place(texCoord, o.n); o.foot = o.far * 2.0 * TanY / OutSize.y;
    vec2 e = 1.0 / OutSize;
    float l = near(texCoord - vec2(e.x, 0.0)), r = near(texCoord + vec2(e.x, 0.0)), d = near(texCoord - vec2(0.0, e.y)), u = near(texCoord + vec2(0.0, e.y));
    vec3 x = abs(r - o.n) < abs(l - o.n) ? place(texCoord + vec2(e.x, 0.0), r) - o.p : o.p - place(texCoord - vec2(e.x, 0.0), l);
    vec3 y = abs(u - o.n) < abs(d - o.n) ? place(texCoord + vec2(0.0, e.y), u) - o.p : o.p - place(texCoord - vec2(0.0, e.y), d);
    o.wide = abs(x) + abs(y); o.normal = normalize(cross(x, y));
    float w = max(1.0, OutSize.y / 900.0), bend = 2.0 * TanY / OutSize.y * w; vec2 px = w / OutSize;
    float a = abs(near(texCoord + vec2(px.x, 0.0)) + near(texCoord - vec2(px.x, 0.0)) - 2.0 * o.n), b = abs(near(texCoord + vec2(0.0, px.y)) + near(texCoord - vec2(0.0, px.y)) - 2.0 * o.n);
    o.edge = o.n > 0.0 ? smoothstep(0.45, 1.1, max(a, b) / max(o.n, 1.0e-4) / bend) : 0.0;
    return o;
}
// The two axes along the face, and how steep the face is seen along each.
void face(Spot o, out vec2 uv, out vec2 w, out ivec2 ax) {
    vec3 a = abs(o.normal);
    if (a.y >= a.x && a.y >= a.z) { uv = o.p.xz; w = o.wide.xz; ax = ivec2(0, 2); } else if (a.x >= a.z) { uv = o.p.zy; w = o.wide.zy; ax = ivec2(2, 1); } else { uv = o.p.xy; w = o.wide.xy; ax = ivec2(0, 1); }
}
float line(float v, float w, float px) { float d = abs(fract(v + 0.5) - 0.5) / max(w, 1.0e-5); return (1.0 - smoothstep(px * 0.5, px * 0.5 + 1.0, d)) * clamp(0.35 / max(w, 1.0e-5) * 0.25, 0.0, 1.0); }
// A 3 x 5 figure: bit 14 is the top left one.
int FIGURES[10] = int[10](31599, 11415, 29671, 29647, 23497, 31183, 31215, 29257, 31727, 31695);
float figure(int n, vec2 at) { ivec2 i = ivec2(floor(at)); return i.x < 0 || i.x > 2 || i.y < 0 || i.y > 4 ? 0.0 : float((FIGURES[n] >> (i.y * 3 + 2 - i.x)) & 1); }
// The number of the block behind a face: its own coordinate along the face, two places, in the middle of the face.
float number(Spot o, vec2 uv, vec3 inside) {
    vec2 f = fract(uv); ivec3 c = ivec3(floor(inside)) + ivec3(int(CellX), int(CellY), int(CellZ)) + 1000;
    vec3 a = abs(o.normal); int v = a.y >= a.x && a.y >= a.z ? c.x : a.x >= a.z ? c.z : c.x, w = a.y >= a.x && a.y >= a.z ? c.z : c.y;
    vec2 g = (f - vec2(0.28, 0.5 - 2.5 / 16.0)) * 16.0;
    return max(figure(v % 10, g), figure(w % 10, g - vec2(4.0, 0.0)));
}
