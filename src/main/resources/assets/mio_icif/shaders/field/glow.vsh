#version 150
// Plain faces of light, as they are given: the marks of the units of a suit, and what a Wingman does.
in vec3 Position;
in vec4 Color;

uniform mat4 ViewProj;

out vec4 vLight;
out float vDistance;

void main() {
    gl_Position = ViewProj * vec4(Position, 1.0);
    vLight = Color;
    vDistance = max(length(Position), 0.05);
}
