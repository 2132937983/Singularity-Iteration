#version 150
#include field
// Out of phase: light goes through the body, bent a little by its surface.
in vec4 vColor;
in vec3 vPlace;
in vec3 vNormal;
in vec3 vRel;
flat in vec4 vP2;
flat in vec2 vKind;
uniform mat4 ViewProj;
out vec4 fragColor;

void main() {
    vec2 uv = screenUv();
    vec3 o, d;
    pixelRay(uv, o, d);
    float dist = dot(vRel - o, d);
    if (dist > sceneDistance(uv, o, d) + 0.05 + dist * 0.003) discard;
    vec3 n = normalize(vNormal);
    vec4 c0 = ViewProj * vec4(vRel, 1.0), c1 = ViewProj * vec4(vRel + n * 0.05, 1.0);
    vec2 s = (c1.xy / c1.w - c0.xy / c0.w) * vec2(TargetSize.x / TargetSize.y, 1.0);
    vec4 q = quasi(vPlace * 9.0, vP2.y, 0.0);
    fragColor = vec4((s * 1.6 + q.xy * 0.010 / max(dist * 0.35, 0.5)) * vColor.a, 0.55 * vColor.a, 0.0);
}
