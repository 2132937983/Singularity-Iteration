#version 150
#include field
// The hover: a standing wave between the soles and the ground carries the flyer. Its antinodes stand still as discs, half a
// wavelength apart; their number is the height. The graviton core draws its rings in instead and takes light away.
flat in vec4 vColor;   // rgb tint, a strength
flat in vec4 vP0;      // top centre, radius at the top
flat in vec4 vP1;      // height, wavelength, phase, coherence
flat in vec4 vP2;      // shear x, shear z, shift, graviton 0 / 1
out vec4 fragColor;

void main() {
    vec2 uv = screenUv();
    vec3 o, d;
    pixelRay(uv, o, d);
    float sceneAt = sceneDistance(uv, o, d);
    float height = vP1.x, apart = vP1.y * 0.5, phase = vP1.z, coherence = vP1.w, pull = vP2.w;
    vec3 light = vec3(0.0);
    float dark = 0.0;
    int discs = int(min(ceil(height / apart), 18.0));
    // a disc has a thickness: seen from the side it is a line and does not vanish
    float dy = abs(d.y) < 0.012 ? (d.y < 0.0 ? -0.012 : 0.012) : d.y;
    for (int i = 0; i < 18; i++) {
        if (i >= discs) break;
        float up = (float(i) + 0.5) * apart, down = height - up;   // counted from the ground, where the wave is tied
        if (down < 0.0) break;
        float t = (vP0.y - down - o.y) / dy;
        if (t <= 0.0) continue;
        vec3 p = o + d * t - vP0.xyz;
        float part = down / height;
        vec2 q = p.xz - vec2(vP2.x, vP2.y) * part * part;
        float breath = 1.0 + 0.05 * sin(phase * 1.3 - up * 2.0);
        float draw = pull > 0.5 ? 1.6 - 1.1 * fract(phase * 0.16 + up * 0.35) : 1.0;
        float rad = vP0.w * (0.72 + 0.95 * part) * breath * draw, r = length(q) / rad;
        if (r > 1.5) continue;
        float px = t * PixelAngle / (rad * max(abs(dy), 0.05));
        float thin = mix(0.16, 0.030, coherence), wide = max(thin, px);
        float rim = exp(-sq((r - 1.0) / wide)) * thin / wide;
        float glow = exp(-sq((r - 1.0) / 0.22)) * 0.10;
        float inner = fringe(r * 15.0 - phase * (pull > 0.5 ? -1.6 : 1.0), finesseOf(coherence) * 0.4, px * 15.0) * (1.0 - smoothstep(0.55, 1.0, r)) * 0.34;
        float side = min(1.0 / abs(dy), 5.0) * 0.30 + 0.70;
        float ends = smoothstep(0.0, 0.06, down) * mix(1.0, 0.42, part);
        float seen = smoothstep(0.0, 0.05, sceneAt - t);
        float e = (rim * 1.5 + glow + inner) * ends * side * seen;
        light += mix(shiftColor(vP2.z), film(part * 0.8 + r * 0.2), 0.30) * e;
        dark += (rim * 0.45 + inner * 0.25 + (pull > 0.5 ? 0.35 * (1.0 - smoothstep(0.6, 1.1, r)) : 0.0)) * ends * seen;
    }
    if (light.r + light.g + light.b + dark < 0.002) discard;
    fragColor = vec4(light * vColor.rgb * vColor.a, min(min(dark, 0.75) * vColor.a, 1.0));
}
