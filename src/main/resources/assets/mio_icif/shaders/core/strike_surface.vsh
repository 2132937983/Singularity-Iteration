#version 150

// 0.1.11.428: see strike_surface.fsh. A mob's own model once more; the places are as seen from the camera, not turned.

in vec3 Position;
in vec2 UV0;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec3 at;
out vec3 facing;
out vec2 texel;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    at = Position;
    facing = Normal;
    texel = UV0;
}
