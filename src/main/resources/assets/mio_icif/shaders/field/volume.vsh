#version 150
// A convex box turned inside out: its far faces are drawn, so it also works with the camera inside. The fragment shader finds
// the shape itself by intersecting the ray, and compares with the depth of the scene.
in vec3 Position;
in vec4 Color;
in vec4 P0;
in vec4 P1;
in vec4 P2;

uniform mat4 ViewProj;

flat out vec4 vColor;
flat out vec4 vP0;
flat out vec4 vP1;
flat out vec4 vP2;

void main() {
    vec4 clip = ViewProj * vec4(Position, 1.0);
    clip.z = min(clip.z, clip.w * 0.99999);   // the far side may lie past the far plane
    gl_Position = clip;
    vColor = Color;
    vP0 = P0;
    vP1 = P1;
    vP2 = P2;
}
