#version 150

// 0.1.11.482 (LATTICE): the world as the lattice reads it. A front runs out along the axes of the blocks. Just behind it every block says its own coordinates, two rows of three places that jump
// until they are certain, because a phase tells only what comes after the point. Then the faces are dark, the edges white, and a node stands at each corner of a block. What the lattice knows
// by name keeps its colours. An edge is where the depth bends: one over the distance is a straight line on the screen along any flat face, however steep it is.
// tools/bastion draws offline pictures with this very file.

uniform sampler2D Scene;
uniform sampler2D SceneDepth;
// One point for each block of a cube of 64 round the eye: red, how much of its colour it keeps; green, it stands still. See Names.
uniform sampler2D Named;
uniform mat4 Back;          // from the screen to the world, counted from the block of the eye
uniform vec2 Size;          // of the picture
uniform vec3 Eye;           // in its block
uniform vec3 Cell;          // the block of the eye, its last places (LatticeWorld.places)
uniform vec3 Corner;        // from the lowest corner of the cube to the block of the eye
uniform vec2 Depth;         // of the projection
uniform float Foot;         // how wide one point of the picture is, one block away
uniform float Strength, Front;
uniform float Speak;        // 1 while the front runs: the numbers
uniform float Nodes;        // blocks up to which nodes are drawn; 0: no nodes and no numbers

in vec2 texCoord;

out vec4 fragColor;

// One over the distance along the line of sight; 0 for the sky.
float near(vec2 at) {
    float d = texture(SceneDepth, at).r;
    return d >= 1.0 ? 0.0 : max(0.0, (d * 2.0 - 1.0 + Depth.x) / Depth.y);
}

vec3 place(vec2 at) {
    vec4 p = Back * vec4(at * 2.0 - 1.0, texture(SceneDepth, at).r * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

float line(float v, float w, float px) {
    float d = abs(fract(v + 0.5) - 0.5) / max(w, 1.0e-5);
    return (1.0 - smoothstep(px * 0.5, px * 0.5 + 1.0, d)) * clamp(0.0875 / max(w, 1.0e-5), 0.0, 1.0);
}

float hash(vec3 v) { return fract(sin(dot(v, vec3(12.9898, 78.233, 37.719))) * 43758.5453); }

// A figure of 3 x 5 points; bit 14 is the top left one.
const int FIGURES[10] = int[10](31599, 11415, 29671, 29647, 23497, 31183, 31215, 29257, 31727, 31695);

float numbers(vec3 p, vec3 normal, vec3 right, vec3 up, float behind) {
    vec3 block = floor(p - normal * 0.01);
    ivec2 v = abs(ivec2(round(vec2(dot(block + Cell, abs(right)), dot(block + Cell, abs(up))))));
    vec2 g = vec2(fract(dot(p, right)), fract(dot(p, up))) * 24.0 - 2.0;
    int row = g.y < 5.5 ? 0 : 1;
    g.y -= float(row) * 6.0;
    int k = int(floor(g.x / 4.0));
    if (k < 0 || k > 2 || g.y < 0.0) return 0.0;
    int n = row == 1 ? v.x : v.y;
    for (int i = 2; i > k; i--) n /= 10;
    if (behind < 0.9 + 0.8 * hash(block + float(k))) n = int(hash(block + float(k + row * 3) + floor(behind * 7.0) * 1.7) * 10.0);
    ivec2 i = ivec2(floor(vec2(mod(g.x, 4.0), g.y)));
    return i.x > 2 || i.y > 4 ? 0.0 : float((FIGURES[n % 10] >> (i.y * 3 + 2 - i.x)) & 1);
}

vec2 named(vec3 p) {
    ivec3 at = ivec3(floor(p + Corner));
    return any(lessThan(at, ivec3(0))) || any(greaterThanEqual(at, ivec3(64))) ? vec2(0.0) : texelFetch(Named, ivec2(at.x + 64 * (at.y & 7), at.z + 64 * (at.y >> 3)), 0).rg;
}

void main() {
    vec3 c = texture(Scene, texCoord).rgb;
    float n = near(texCoord), far = n > 0.0 ? 1.0 / n : 1.0e6;
    vec3 p = n > 0.0 ? place(texCoord) : Eye + 1.0e5;
    vec3 q = abs(p - Eye);
    float behind = Front - max(q.x, max(q.y, q.z));
    if (behind <= 0.0) { fragColor = vec4(c, 1.0); return; }

    // the face: from the neighbour on the side where the depth goes on
    vec2 e = 1.0 / Size;
    float l = near(texCoord - vec2(e.x, 0.0)), r = near(texCoord + vec2(e.x, 0.0)), d = near(texCoord - vec2(0.0, e.y)), u = near(texCoord + vec2(0.0, e.y));
    vec3 x = abs(r - n) < abs(l - n) ? place(texCoord + vec2(e.x, 0.0)) - p : p - place(texCoord - vec2(e.x, 0.0));
    vec3 y = abs(u - n) < abs(d - n) ? place(texCoord + vec2(0.0, e.y)) - p : p - place(texCoord - vec2(0.0, e.y));
    vec3 wide = abs(x) + abs(y), normal = normalize(cross(x, y) + vec3(0.0, 1.0e-12, 0.0)), a = abs(normal);
    if (dot(normal, p - Eye) > 0.0) normal = -normal;

    float w = max(1.0, Size.y / 900.0);
    vec2 px = w / Size;
    float bend = max(abs(near(texCoord + vec2(px.x, 0.0)) + near(texCoord - vec2(px.x, 0.0)) - 2.0 * n), abs(near(texCoord + vec2(0.0, px.y)) + near(texCoord - vec2(0.0, px.y)) - 2.0 * n));
    float edge = n > 0.0 ? smoothstep(0.45, 1.1, bend / max(n, 1.0e-4) / (Foot * w)) : 0.0;
    // near by every edge counts; farther away only where something ends and what is behind it begins: a wall full of ribs is then a wall, and the marks on it can be read
    float ends = smoothstep(0.15, 0.7, bend / max(n * n, 1.0e-6)), drawnEdge = edge * mix(clamp(1.0 - far / 20.0, 0.14, 1.0), clamp(1.1 - far / 44.0, 0.30, 0.95), ends);

    vec2 name = vec2(0.0);
    if (n > 0.0) { name = named(p - normal * 0.02); if (name.r <= 0.0) name = named(p - normal * 0.2); }      // a part may stand out of its block a little

    float light = dot(c, vec3(0.30, 0.59, 0.11));
    vec3 drawn = pow(light, 1.15) * vec3(0.285, 0.30, 0.315) + vec3(0.576, 0.619, 0.648) * drawnEdge;
    if (Nodes > 0.0 && n > 0.0 && name.r <= 0.0 && max(a.x, max(a.y, a.z)) > 0.985) {
        bool floor_ = a.y >= a.x && a.y >= a.z, side = a.x >= a.z;
        vec2 uv = floor_ ? p.xz : side ? p.zy : p.xy, step_ = floor_ ? wide.xz : side ? wide.zy : wide.xy, t = abs(fract(uv + 0.5) - 0.5);
        float wave = exp(-max(0.0, behind - 0.3) * 0.55) * Speak, arm = 0.07 + 0.43 * wave;
        float node = max(step(t.x, arm) * line(uv.y, step_.y, 1.2), step(t.y, arm) * line(uv.x, step_.x, 1.2));
        drawn += vec3(0.72, 0.84, 0.95) * node * (0.26 + 0.9 * wave) * clamp(1.0 - far / Nodes, 0.0, 1.0);
        float say = Speak * smoothstep(0.0, 0.25, behind) * (1.0 - smoothstep(2.0, 5.5, behind));
        if (say > 0.0) {
            vec3 N = floor_ ? vec3(0.0, sign(normal.y), 0.0) : side ? vec3(sign(normal.x), 0.0, 0.0) : vec3(0.0, 0.0, sign(normal.z));
            vec3 to = (Back * vec4(1.0, 0.0, 1.0, 1.0)).xyz / (Back * vec4(1.0, 0.0, 1.0, 1.0)).w - (Back * vec4(-1.0, 0.0, 1.0, 1.0)).xyz / (Back * vec4(-1.0, 0.0, 1.0, 1.0)).w;
            vec3 right = floor_ ? (abs(to.x) > abs(to.z) ? vec3(sign(to.x), 0.0, 0.0) : vec3(0.0, 0.0, sign(to.z))) : cross(vec3(0.0, 1.0, 0.0), N);
            drawn += vec3(0.80, 0.90, 1.0) * numbers(p, N, right, cross(N, right), behind) * say * 0.55 * clamp(1.7 - far * Foot * 34.0, 0.0, 1.0);
        }
    }
    drawn += vec3(0.75, 0.90, 1.0) * exp(-behind * 9.0) * 0.55;
    drawn *= clamp(1.15 - far / 70.0, 0.25, 1.0);
    drawn = mix(drawn, c * 0.92 + 0.09 * edge, name.r * smoothstep(0.4, 1.6, behind));
    if (name.g > 0.5) drawn = mix(drawn, dot(drawn, vec3(0.30, 0.59, 0.11)) * vec3(1.5, 0.42, 0.36), 0.75);
    fragColor = vec4(mix(c, drawn, Strength), 1.0);
}
