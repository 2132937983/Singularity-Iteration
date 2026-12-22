#version 150

// 0.1.11.428: see strike_light.fsh. What a piece of light is comes with its vertices, so all of them share a draw call.

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec4 colour;
out vec2 place;
flat out int kind;
out float along;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    colour = Color;
    place = UV0;
    kind = UV2.x;
    along = float(UV2.y) / 1000.0;
}
