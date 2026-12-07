#version 330

// 0.1.11.242 (SlashBlade collab R4): the singularity blade's black hole, a square that faces the camera. Position is
// relative to the camera, in the world's directions. Its depth is that of a square a little nearer, so the ground under
// the hole does not cut the bent picture off.

in vec3 Position;
in vec2 UV0;

#moj_import <siteration:event_horizon.glsl>

out vec3 at;
out vec2 square;

void main() {
    at = Position;
    square = UV0;
    vec4 v = View * vec4(Position, 1.0);
    gl_Position = Proj * v;
    vec4 near = Proj * vec4(v.xy, min(v.z + 1.2, -0.06), 1.0);
    gl_Position.z = near.z / near.w * gl_Position.w;
}
