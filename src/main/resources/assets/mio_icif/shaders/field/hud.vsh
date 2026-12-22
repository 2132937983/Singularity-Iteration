#version 150
// The marks of the visor (HudInk): everything is laid out in pixels, the kind of a mark sits in the third coordinate.
in vec3 Position;
in vec4 Color;
in vec4 P0;
in vec4 P1;
in vec4 P2;

uniform vec2 TargetSize;
uniform vec2 Slip;          // pixels a copy of the whole picture is moved

out vec4 vColor;
out vec4 vP0;
out vec4 vP1;
out vec4 vP2;
out vec2 vPlace;
flat out int vKind;

void main() {
    vec2 at = Position.xy + Slip;
    gl_Position = vec4(at.x / TargetSize.x * 2.0 - 1.0, 1.0 - at.y / TargetSize.y * 2.0, 0.0, 1.0);
    vColor = Color;
    vP0 = P0;
    vP1 = P1;
    vP2 = P2;
    vPlace = at;
    vKind = int(Position.z + 0.5);
}
