#version 150

// 0.1.11.247: the small black hole in the guard of the singularity blade, followed step by step as event_horizon.fsh does,
// but without the picture behind it: a ray that misses the hole and its disk shows nothing. Lengths are in radii of the
// black ball. square: the point of the square that faces the eye (x right, y up, the eye far along z); axis: of the disk,
// in the same directions; hot: its colour, and half its brightness; time: what it turns by. The bending is weaker than it is
// in nature, or the shadow would fill the crescent.

in vec2 square;
in vec3 axis;
in vec4 hot;
in float time;

out vec4 fragColor;

const float REACH = 2.5;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

void main() {
    if (dot(square, square) > 1.0) discard;
    vec3 n = normalize(axis);
    vec3 a1 = normalize(cross(n, abs(n.z) < 0.9 ? vec3(0, 0, 1) : vec3(1, 0, 0))), a2 = cross(n, a1);
    vec3 p = vec3(square * REACH, sqrt(1.0 - dot(square, square)) * REACH + 0.05), v = vec3(0, 0, -1);
    vec3 light = vec3(0.0);
    float covered = 0.0, side = dot(p, n);
    for (int i = 0; i < 64; i++) {
        float r = length(p);
        if (r < 1.0) { covered = 1.0; break; }
        if (r > REACH + 0.1 && dot(p, v) > 0.0) break;
        float dt = 0.04 + 0.045 * r;
        vec3 turn = cross(p, v), before = p;
        v = normalize(v - 0.62 * dot(turn, turn) * p / pow(r, 5.0) * dt);
        p += v * dt;
        float now = dot(p, n);
        if (now * side < 0.0) {
            vec3 x = mix(before, p, abs(side) / (abs(side) + abs(now)));
            float R = length(x);
            if (R > 1.3 && R < REACH) {
                float turned = atan(dot(x, a2), dot(x, a1)) - time * 1.8 / pow(R, 1.5);
                float streaks = noise(vec2(R * 9.0, 3.0)) * 0.5 + noise(vec2(cos(turned), sin(turned)) * 3.0 + R * 2.0) * 0.8;
                float some = smoothstep(1.3, 1.5, R) * (1.0 - smoothstep(1.85, REACH, R)) * (0.55 + streaks);
                some *= (1.0 + 0.6 * normalize(cross(n, x)).z) * hot.a * 2.0;
                vec3 c = mix(hot.rgb, vec3(1.0, 0.93, 0.82), clamp(1.0 - (R - 1.3) / 0.5, 0.0, 1.0) * 0.75);
                light += (1.0 - covered) * c * some;
                covered += (1.0 - covered) * clamp(some * 0.9, 0.0, 0.95);
            }
        }
        side = now;
    }
    if (covered < 0.01) discard;
    fragColor = vec4(min(light, vec3(1.0)), covered);
}
