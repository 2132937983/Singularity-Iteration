#version 150
// Plain faces of light, as they are given: the marks of the units of a suit, and what a Wingman does.
in vec3 Position;
in vec4 Color;

uniform mat4 ViewProj;

out vec4 vLight;
out vec3 vRel;     // the place itself: the distance between two far corners is not the mean of theirs

void main() {
    gl_Position = ViewProj * vec4(Position, 1.0);
    vLight = Color;
    vRel = Position;
}
