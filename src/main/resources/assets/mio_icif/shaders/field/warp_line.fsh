#version 150
#include field
// The scar a slipstream leaves: a line of bent space that heals.
in vec4 vLight;
in vec2 vLine;
in vec3 vRel;
flat in vec4 vP1;
flat in vec4 vP2;
out vec4 fragColor;

void main() {
    float x = vLine.x, dist = length(vRel);
    vec2 g = vec2(dFdx(x), dFdy(x));
    vec2 uv = screenUv();
    vec3 o, d;
    pixelRay(uv, o, d);
    if (dist > sceneDistance(uv, o, d)) discard;
    float l = length(g);
    if (l < 1.0e-6) discard;
    float push = x * exp(-x * x * 5.0) * 1.9;
    fragColor = vec4(g / l * push * vP1.x / max(dist, 0.5) * vLight.a, abs(push) * 0.5 * vLight.a, 0.0);
}
