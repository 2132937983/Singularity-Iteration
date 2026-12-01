#version 150

// 0.1.11.242 (SlashBlade collab R4): light near a black hole, followed step by step. Lengths are in horizon radii. Each ray
// is bent by the acceleration -1.5 h^2 p / r^5 (h its angular momentum), which is how light moves round a black hole that
// does not spin. A ray that comes within the horizon is black. Where a ray crosses the plane of the disk it takes the
// disk's light, brighter on the side that turns toward the eye; rays from behind the hole are bent over and under it,
// which is why the disk seems to rise round it. Other rays show the picture behind (Scene) where they end up.
// What is nearer than the hole is not bent (SceneDepth). Hot and Heat: the colour it glows in as it evaporates.

uniform sampler2D Scene;
uniform sampler2D SceneDepth;
uniform mat4 View;
uniform mat4 Proj;
uniform vec3 Centre;
uniform vec3 Axis;
uniform vec3 Hot;
uniform float Radius;
uniform float Size;
uniform float Time;
uniform float Disk;
uniform float Heat;
uniform float Glow;

in vec3 at;
in vec2 square;

out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

float fbm(vec2 p) { return noise(p) * 0.55 + noise(p * 2.1 + 3.0) * 0.28 + noise(p * 4.3 + 7.0) * 0.17; }

vec2 screen(vec3 p) {
    vec4 c = Proj * View * vec4(p, 1.0);
    return c.xy / max(c.w, 0.01) * 0.5 + 0.5;
}

// how far in front of the camera the picture is at a point of the screen
float distanceAt(vec2 uv) {
    float ndc = texture(SceneDepth, uv).r * 2.0 - 1.0;
    return Proj[3][2] / (ndc + Proj[2][2]);
}

void main() {
    float rho = length(square);
    if (rho > 1.0) discard;
    vec3 ray = normalize(at);
    float along = dot(Centre, ray);
    vec3 p = (ray * (along - Size) - Centre) / Radius;
    vec3 v = ray;
    vec3 turn = cross(p, v);
    float h2 = dot(turn, turn);
    float limit = Size / Radius;

    vec3 a1 = normalize(cross(Axis, vec3(0.31, 0.1, 0.9)));
    vec3 a2 = cross(Axis, a1);
    vec3 light = vec3(0.0);
    float through = 1.0, nearest = 99.0, side = dot(p, Axis);
    bool caught = false;
    for (int i = 0; i < 100; i++) {
        float r = length(p);
        nearest = min(nearest, r);
        if (r < 1.0) { caught = true; break; }
        if (r > limit * 1.05 && dot(p, v) > 0.0) break;
        float dt = clamp(r * 0.14, 0.05, 1.3);
        vec3 before = p;
        v += -1.5 * h2 * p / pow(r, 5.0) * dt;
        p += v * dt;
        float now = dot(p, Axis);
        if (now * side < 0.0) {
            vec3 x = mix(before, p, abs(side) / (abs(side) + abs(now)));
            float R = length(x);
            if (R > 1.9 && R < 6.0) {
                float turned = atan(dot(x, a2), dot(x, a1)) - Time * 7.2 / pow(R, 1.5);
                vec2 u = vec2(cos(turned), sin(turned));
                float n = fbm(u * 2.4 + vec2(R * 1.7, R * 0.6)) * 0.65 + fbm(vec2(R * 11.0, u.x * 1.5 + u.y)) * 0.55;
                float edge = smoothstep(1.9, 2.5, R) * smoothstep(6.0, 3.2, R);
                float toward = pow(clamp(1.0 - 0.62 * dot(normalize(cross(Axis, x)), ray), 0.25, 1.8), 2.4);
                float inner = exp(-(R - 2.0) * 0.95);
                vec3 c = mix(vec3(1.0, 0.16, 0.10), vec3(1.0, 0.62, 0.32), inner);
                c = mix(c, vec3(1.0, 0.94, 0.88), pow(inner, 4.0));
                c = mix(c, Hot, Heat * 0.9);
                float some = edge * smoothstep(0.32, 0.9, n) * Disk;
                light += through * c * some * toward * (0.8 + 3.2 * inner) * (1.0 + Heat);
                through *= 1.0 - some * 0.72;
            }
        }
        side = now;
    }

    // the bending fades out toward the edge of the square, so the square itself is never seen
    float keep = smoothstep(0.3, 0.94, rho);
    keep = 1.0 - pow(1.0 - keep, 1.6);
    vec3 col = vec3(0.0);
    if (!caught) {
        vec2 straight = screen(at);
        vec3 out_ = normalize(mix(normalize(v), ray, keep));
        vec3 far = mix(Centre + p * Radius, ray * (along + Size), keep) + out_ * 7.0;
        vec2 uv = screen(far);
        uv = 1.0 - abs(1.0 - mod(uv, 2.0));
        float hole = -(View * vec4(Centre, 1.0)).z;
        if (distanceAt(uv) < hole - Radius * 2.0) uv = straight;
        col = texture(Scene, uv).rgb;
        float ring = exp(-pow((nearest - 1.5) * 5.5, 2.0));
        light += mix(vec3(1.0, 0.56, 0.26), Hot, Heat) * ring * (1.0 + Heat * 1.6) * Disk;
    }
    light += Hot * Glow * (exp(-rho * rho * 26.0) * 1.8 + exp(-rho * 5.0) * 0.5) * (1.0 - smoothstep(0.6, 1.0, rho));
    col = col * through;
    // bright light keeps its colour and only the brightest turns white (a limit on each colour by itself turns orange yellow)
    float most = max(light.r, max(light.g, light.b));
    if (most > 1e-4) {
        float shown = 1.0 - exp(-most * 1.25);
        light = mix(light / most, vec3(1.0), smoothstep(1.6, 5.0, most) * 0.7) * shown;
    }
    col = 1.0 - (1.0 - col) * (1.0 - light);
    fragColor = vec4(col, 1.0 - smoothstep(0.9, 1.0, rho));
}
