#version 150
#include field
// Light goes through the body, bent a little by its surface: out of phase, in waves; hidden by the cells of a nano suit, in facets,
// each a small screen that stands a little askew.
in vec4 vColor;
in vec3 vPlace;
in vec3 vNormal;
in vec3 vRel;
flat in vec4 vP2;
flat in vec2 vKind;
uniform mat4 ViewProj;
out vec4 fragColor;

void main() {
    vec3 turn = cross(dFdx(vPlace), dFdy(vPlace));   // before any pixel is left out
    vec2 uv = screenUv();
    vec3 o, d;
    pixelRay(uv, o, d);
    float dist = dot(vRel - o, d);
    if (dist > sceneDistance(uv, o, d) + 0.05 + dist * 0.003) discard;
    vec3 n = normalize(vNormal);
    vec4 c0 = ViewProj * vec4(vRel, 1.0), c1 = ViewProj * vec4(vRel + n * 0.05, 1.0);
    vec2 s = (c1.xy / c1.w - c0.xy / c0.w) * vec2(TargetSize.x / TargetSize.y, 1.0);
    vec2 bend;
    float parts = 0.55;
    if (vKind.x == 1.0) {
        vec3 cell = hexCell(facePlane(vPlace, turn) * 5.5);
        float a = TAU * hash1(vec3(cell.xy, 7.0 + floor(vP2.y * 1.5 + 5.0 * hash1(vec3(cell.xy, 2.0)))));
        bend = vec2(cos(a), sin(a)) * 1.1;
        parts = 0.12;
    } else bend = quasi(vPlace * 9.0, vP2.y, 0.0).xy;
    fragColor = vec4((s * 1.6 + bend * 0.010 / max(dist * 0.35, 0.5)) * vColor.a, parts * vColor.a, 0.0);
}
