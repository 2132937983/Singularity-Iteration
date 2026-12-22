#version 150
#include field
// Cherenkov light: past the phase velocity all wave fronts of the flyer add up on a cone with sin(half angle) = 1 / index.
// At the threshold the cone is a flat disc; it folds back as the speed grows.
flat in vec4 vColor;   // rgb tint, a strength
flat in vec4 vP0;      // apex, slant length
flat in vec4 vP1;      // axis from the apex backwards, half angle
flat in vec4 vP2;      // coherence, shift, phase, slant length without light at the apex
out vec4 fragColor;

vec4 wall(vec3 o, vec3 d, float t, float cosA, float sinA, float sceneAt) {
    vec3 p = o + d * t - vP0.xyz;
    float s = length(p), len = vP0.w;
    if (t <= 0.0 || s >= len) return vec4(0.0);
    vec3 n = normalize(p / max(s, 1.0e-4) * cosA - vP1.xyz);
    float facing = abs(dot(n, d));
    // light is emitted along the whole wall: the longer the way through it, the brighter
    float path = min(1.0 / max(facing, 0.02), 9.0);
    float limb = (path - 1.0) / 8.0;
    limb = 0.16 + 0.50 * limb + 0.90 * limb * limb;
    float lit = max(len - vP2.w, 0.1), along = sat((s - vP2.w) / lit);
    float body = smoothstep(0.0, 0.16, along) * exp(-along * 1.5) * (1.0 - smoothstep(0.55, 1.0, along));
    float foot = t * PixelAngle / max(facing, 0.2);
    // crests, denser towards the tip like the fronts that pile up there
    float k = 46.0 / sqrt(len + 0.6);
    float crest = fringe(k * sqrt(s + 0.3) - vP2.z, finesseOf(vP2.x) * 0.45, k * 0.5 / sqrt(s + 0.3) * foot);
    vec4 q = quasi(p * 1.15, vP2.z * 0.08, 1.0 - vP2.x);
    float patchy = 0.72 + 0.42 * q.w;
    vec3 col = mix(vec3(0.86, 0.95, 1.0), shiftColor(vP2.y), sat(0.45 + along * 1.2));
    col = mix(col, vec3(0.30, 0.20, 1.0), sat(along * 1.2 - 0.25) * sat(vP2.y));
    float visible = smoothstep(0.0, 0.25, sceneAt - t);
    float contact = exp(-sq((sceneAt - t) / 0.22)) * step(t, sceneAt + 0.4) * exp(-along * 1.5) * (1.0 - smoothstep(0.7, 1.0, along));
    float e = limb * body * patchy * (0.13 + 1.9 * crest) * visible;
    return vec4(col * (e * 3.4 + contact * 0.4), e * 1.2);
}

void main() {
    vec2 uv = screenUv();
    vec3 o, d;
    pixelRay(uv, o, d);
    float sceneAt = sceneDistance(uv, o, d);
    float cosA = cos(vP1.w), sinA = sin(vP1.w), c2 = cosA * cosA;
    vec3 co = o - vP0.xyz;
    float dv = dot(d, vP1.xyz), cv = dot(co, vP1.xyz);
    if (cosA < 0.02) {   // a disc
        if (abs(dv) < 1.0e-5) discard;
        vec4 flat1 = wall(o, d, -cv / dv, cosA, sinA, sceneAt);
        fragColor = vec4(flat1.rgb * vColor.rgb * vColor.a, min(min(flat1.a, 0.6) * vColor.a, 1.0));
        return;
    }
    float a = dv * dv - c2, b = dv * cv - dot(d, co) * c2, c = cv * cv - dot(co, co) * c2;
    float h = b * b - a * c;
    if (h < 0.0 || abs(a) < 1.0e-6) discard;
    h = sqrt(h);
    float t0 = (-b - h) / a, t1 = (-b + h) / a;
    vec4 sum = vec4(0.0);
    if (cv + t0 * dv > 0.0) sum += wall(o, d, t0, cosA, sinA, sceneAt);
    if (cv + t1 * dv > 0.0) sum += wall(o, d, t1, cosA, sinA, sceneAt);
    fragColor = vec4(sum.rgb * vColor.rgb * vColor.a, min(min(sum.a, 0.6) * vColor.a, 1.0));
}
