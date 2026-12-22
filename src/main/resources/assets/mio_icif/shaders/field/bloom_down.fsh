#version 150
// 13 taps, half the size (Jimenez 2014): bright dots do not flicker when they move.
in vec2 vUv;
uniform sampler2D Source;
uniform vec2 Texel;
uniform float First;   // 1: from the full light
out vec4 fragColor;

// A pixel that is no number would grow to a hole as wide as the glow: it counts as dark.
vec3 tap(vec2 o) {
    vec3 c = texture(Source, vUv + o * Texel).rgb;
    return isnan(c.r + c.g + c.b) ? vec3(0.0) : clamp(c, 0.0, 64.0);
}
vec3 tame(vec3 c) { return First > 0.5 ? c / (1.0 + max(c.r, max(c.g, c.b)) * 0.35) : c; }

void main() {
    vec3 a = tap(vec2(-2.0, 2.0)), b = tap(vec2(0.0, 2.0)), c = tap(vec2(2.0, 2.0));
    vec3 d = tap(vec2(-2.0, 0.0)), e = tap(vec2(0.0, 0.0)), f = tap(vec2(2.0, 0.0));
    vec3 g = tap(vec2(-2.0, -2.0)), h = tap(vec2(0.0, -2.0)), i = tap(vec2(2.0, -2.0));
    vec3 j = tap(vec2(-1.0, 1.0)), k = tap(vec2(1.0, 1.0)), l = tap(vec2(-1.0, -1.0)), m = tap(vec2(1.0, -1.0));
    vec3 sum = tame((j + k + l + m) * 0.25) * 0.5;
    sum += (tame((a + b + d + e) * 0.25) + tame((b + c + e + f) * 0.25) + tame((d + e + g + h) * 0.25) + tame((e + f + h + i) * 0.25)) * 0.125;
    fragColor = vec4(sum, 1.0);
}
