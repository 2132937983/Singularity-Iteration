#version 150
// The skin of the armour again, with its place on the body, so a pattern stays on it when it moves.
in vec3 Position;
in vec4 Color;    // accent rgb, a strength
in vec4 P0;       // place on the body in blocks, order (0 electric, 1 nano, 2 quantum)
in vec4 P1;       // normal, coherence
in vec4 P2;       // boot 0..1 (1 done), drift, first impact, impacts

uniform mat4 ViewProj;

out vec4 vColor;
out vec3 vPlace;
out vec3 vNormal;
out vec3 vRel;
flat out vec4 vP2;
flat out vec2 vKind;   // order, coherence

void main() {
    gl_Position = ViewProj * vec4(Position, 1.0);
    vColor = Color;
    vPlace = P0.xyz;
    vNormal = P1.xyz;
    vRel = Position;
    vP2 = P2;
    vKind = vec2(P0.w, P1.w);
}
