#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// 0.1.11.247: see blade_hole.fsh. Everything about one hole comes with its vertices, so holes can share a draw call.

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;


out vec2 square;
out vec3 axis;
out vec4 hot;
out float time;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    square = UV0;
    axis = Normal;
    hot = Color;
    time = (float(UV2.x) + float(UV2.y) * 16384.0) / 100.0;
}
