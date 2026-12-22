#version 150
#include field
in vec4 vLight;
in vec3 vRel;
out vec4 fragColor;

void main() {
    vec2 uv = screenUv();
    vec3 o, d;
    pixelRay(uv, o, d);
    // many of these lie right on a face of the world: only what is clearly behind it is hidden
    float dist = length(vRel), room = 0.006 + 0.0015 * dist;
    float visible = smoothstep(-room, 0.0, sceneDistance(uv, o, d) - dist);
    if (visible <= 0.0) discard;
    // the last step rolls light off; this brings it back to the brightness it was painted with, and strong light into the bloom
    float a = vLight.a * visible;
    fragColor = vec4(vLight.rgb * a * (1.25 + 0.9 * a), 0.0);
}
