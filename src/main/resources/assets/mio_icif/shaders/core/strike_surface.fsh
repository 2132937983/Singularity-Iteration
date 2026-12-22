#version 150

// 0.1.11.428: what a strike does to the faces of the bodies near it, drawn over them as they are: the light of the blow by how
// each face turns to it and how far it is (LightAt: place and strength), and on the one it hit a glowing cut along the blade
// (Blunt 0) or cracks running out from the blow (Blunt 1). Scar: how far it has run (0..1), how much of it is left, how cold it
// is (0 white hot, 1 dark), its size in blocks. The colours are already multiplied by their alpha.

uniform sampler2D Sampler0;
uniform vec4 LightAt;
uniform float Reach;
uniform vec3 Tint;
uniform vec3 HitAt;
uniform vec3 HitOut;
uniform vec3 HitAlong;
uniform vec4 Scar;
uniform float Blunt;

in vec3 at;
in vec3 facing;
in vec2 texel;

out vec4 fragColor;

// from x y, to x y; where each begins on the way out is in STARTS
const vec4 CRACKS[17] = vec4[17](
    vec4(0.03, 0.02, -0.05, 0.17), vec4(-0.05, 0.17, 0.02, 0.31), vec4(0.02, 0.31, -0.03, 0.44),
    vec4(0.03, 0.02, -0.04, -0.14), vec4(-0.04, -0.14, 0.05, -0.29), vec4(0.05, -0.29, -0.04, -0.50), vec4(-0.04, -0.50, 0.02, -0.67), vec4(0.02, -0.67, -0.02, -0.85),
    vec4(-0.04, -0.14, -0.15, -0.21), vec4(-0.15, -0.21, -0.27, -0.16), vec4(0.05, -0.29, 0.13, -0.39), vec4(0.13, -0.39, 0.26, -0.37),
    vec4(-0.04, -0.50, -0.16, -0.59), vec4(-0.16, -0.59, -0.21, -0.73), vec4(-0.05, 0.17, -0.18, 0.24), vec4(0.02, 0.31, 0.15, 0.36), vec4(0.03, 0.02, 0.19, 0.08));
const float STARTS[17] = float[17](0.0, 0.2, 0.36, 0.0, 0.2, 0.38, 0.6, 0.8, 0.2, 0.34, 0.38, 0.5, 0.6, 0.74, 0.2, 0.36, 0.0);

float toLine(vec2 p, vec2 a, vec2 b, out float u) {
    vec2 d = b - a;
    u = clamp(dot(p - a, d) / dot(d, d), 0.0, 1.0);
    return length(p - a - d * u);
}

void main() {
    if (texture(Sampler0, texel).a < 0.1) discard;
    vec3 n = normalize(facing);
    vec3 to = LightAt.xyz - at;
    float far = length(to);
    float k = LightAt.w * max(0.0, 0.12 + 0.88 * dot(n, to) / max(far, 0.01)) / (1.0 + pow(far / Reach, 2.4));
    vec3 light = Tint * 0.23 * (1.0 - exp(-k * 1.7));
    float cover = 0.0;
    if (Scar.y > 0.0) {
        vec3 side = cross(HitAlong, HitOut), d = (at - HitAt) / Scar.w;
        vec2 p = vec2(dot(d, side), dot(d, HitAlong));
        float line = 0.0, halo = 0.0, dark = 0.0, run = 0.0;
        if (Blunt < 0.5) {
            float half_ = 0.62 * Scar.x, u = clamp(abs(p.y + 0.62 - half_) / max(half_, 0.001), 0.0, 1.0);
            float w = 0.021 * sqrt(max(0.0, 1.0 - u)), off = abs(p.x);
            if (abs(p.y + 0.62 - half_) < half_) {
                line = 1.0 - smoothstep(w * 0.6, w, off);
                run = u;
                dark = 1.0 - smoothstep(w, w * 2.0, off);
                halo = exp(-off * 26.0) * (1.0 - u);
            }
        } else {
            for (int i = 0; i < 17; i++) {
                float u, off = toLine(p, CRACKS[i].xy, CRACKS[i].zw, u), out_ = STARTS[i] + u * 0.2;
                if (out_ > Scar.x) continue;
                float w = 0.024 * (1.0 - 0.75 * out_);
                float own = 1.0 - smoothstep(w * 0.5, w, off);
                if (own > line) { line = own; run = out_; }
                dark = max(dark, 1.0 - smoothstep(w, w * 1.9, off));
                halo = max(halo, exp(-off * 22.0) * (1.0 - out_));
            }
        }
        // only the side the blow came from, and not what lies deeper
        float here = smoothstep(0.05, 0.3, dot(n, HitOut)) * (1.0 - smoothstep(0.45, 0.6, abs(dot(at - HitAt, HitOut)))) * Scar.y;
        float cold = min(1.0, Scar.z * (1.0 + 0.6 * run));   // 0.1.11.429: the ends cool first
        vec3 hot = cold < 0.18 ? mix(vec3(1.0), Tint, cold / 0.18 * 0.6) : cold < 0.5 ? mix(mix(vec3(1.0), Tint, 0.6), Tint, (cold - 0.18) / 0.32)
            : mix(Tint, Tint * 0.3, (cold - 0.5) / 0.5);
        light += (hot * line + Tint * halo * 0.4 * (1.0 - cold)) * here;
        cover = max(line, dark * 0.75) * here;
    }
    if (cover + light.r + light.g + light.b < 0.004) discard;
    fragColor = vec4(light, cover);
}
