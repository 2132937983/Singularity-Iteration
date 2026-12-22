#version 150
#include field
// The scar a slipstream leaves: a line of bent space that heals.
in vec4 vLight;
in vec3 vLine;
flat in vec4 vP1;
flat in vec4 vP2;
out vec4 fragColor;

void main() {
    vec2 uv = screenUv();
    vec3 o, d;
    pixelRay(uv, o, d);
    if (vLine.z > sceneDistance(uv, o, d)) discard;
    float x = vLine.x;
    vec2 g = vec2(dFdx(x), dFdy(x));
    float l = length(g);
    if (l < 1.0e-6) discard;
    float push = x * exp(-x * x * 5.0) * 1.9;
    fragColor = vec4(g / l * push * vP1.x / max(vLine.z, 0.5) * vLight.a, abs(push) * 0.5 * vLight.a, 0.0);
}
