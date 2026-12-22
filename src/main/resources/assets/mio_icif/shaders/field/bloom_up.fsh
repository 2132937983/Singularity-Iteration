#version 150
in vec2 vUv;
uniform sampler2D Source;
uniform vec2 Texel;
uniform float Gain;
out vec4 fragColor;

vec3 tap(float x, float y) { return texture(Source, vUv + vec2(x, y) * Texel).rgb; }

void main() {
    vec3 s = tap(0.0, 0.0) * 4.0;
    s += (tap(-1.0, 0.0) + tap(1.0, 0.0) + tap(0.0, -1.0) + tap(0.0, 1.0)) * 2.0;
    s += tap(-1.0, -1.0) + tap(1.0, -1.0) + tap(-1.0, 1.0) + tap(1.0, 1.0);
    fragColor = vec4(s / 16.0 * Gain, 1.0);
}
