#version 150
#include field
in vec4 vLight;
in vec2 vLine;
in vec3 vRel;
flat in vec4 vP1;
flat in vec4 vP2;
out vec4 fragColor;

const float FILAMENT = 0.0, MOTE = 1.0, THREAD = 2.0, RIBBON = 3.0;

void main() {
    float across = fwidth(vLine.x);   // before any pixel is left out
    vec2 uv = screenUv();
    vec3 o, d;
    pixelRay(uv, o, d);
    float dist = max(length(vRel), 0.05);
    float visible = smoothstep(0.0, max(vP1.w, 0.01), sceneDistance(uv, o, d) - dist + 0.02);
    if (visible <= 0.0) discard;
    float x = abs(vLine.x), kind = vP1.z;
    float core = exp(-x * x * 14.0), halo = exp(-x * x * 3.2) * (1.0 - smoothstep(0.75, 1.0, x));
    float e = core + halo * 0.22;
    if (kind == FILAMENT) {
        // along the line the wave shows as beats
        float beat = fringe(vLine.y * 2.2 - vP2.y, mix(0.4, 5.0, vP2.x), PixelAngle * dist * 2.2);
        e *= 0.45 + 0.85 * beat;
    } else if (kind == MOTE) {
        e = halo;
    } else if (kind == THREAD) {
        float beat = fringe(vLine.y * 5.0 - vP2.y, 9.0, PixelAngle * dist * 5.0);
        e = core * (0.18 + 1.6 * beat) + halo * 0.12;
    } else if (kind == RIBBON) {
        // the pattern of two slits: bright orders under the envelope of one slit, crests that cross it
        float m = vLine.x, wide = across * TAU;
        float s = abs(m) < 0.01 ? 1.0 : sin(m * 0.86) / (m * 0.86);
        float order = fringe(m * TAU, mix(0.6, 9.0, vP2.x), wide);
        float beat = fringe(vLine.y * 1.4 + m * m * 0.35 - vP2.y, mix(0.3, 3.0, vP2.x), PixelAngle * dist * 1.4);
        e = s * s * (0.16 + 0.84 * order) * (0.45 + 0.75 * beat) * (1.0 - smoothstep(3.0, 3.6, abs(m)));
    }
    float a = e * vLight.a * visible;
    fragColor = vec4(vLight.rgb * a, min(a * vP2.z, 0.7));
}
