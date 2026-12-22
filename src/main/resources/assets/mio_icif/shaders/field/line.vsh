#version 150
// Lines of light: a strip that always faces the eye. A line thinner than a pixel is drawn one pixel wide and dimmer.
in vec3 Position;
in vec4 Color;    // HDR rgb, a strength
in vec4 P0;       // tangent, side -1 / 1; a ribbon: no tangent, place across in orders
in vec4 P1;       // half width, u along the line in blocks, kind, softness against the scene in blocks
in vec4 P2;       // free: coherence, phase, light taken from the scene, -

uniform mat4 ViewProj;
uniform float PixelAngle;

out vec4 vLight;
out vec2 vLine;   // across -1..1, u
out vec3 vRel;    // the place on the line: a long piece may pass close by the eye with both ends far away
flat out vec4 vP1;
flat out vec4 vP2;

void main() {
    float dist = max(length(Position), 0.05);
    vP1 = P1;
    vP2 = P2;
    vRel = Position;
    vLine = vec2(P0.w, P1.y);
    if (P1.z > 2.5) {   // a ribbon stands as it is
        gl_Position = ViewProj * vec4(Position, 1.0);
        vLight = Color;
        return;
    }
    vec3 side = cross(P0.xyz, Position / dist);
    float l = length(side);
    side = l > 1.0e-4 ? side / l : vec3(0.0, 1.0, 0.0);
    float least = dist * PixelAngle * 1.1, wide = max(P1.x, least);
    vec3 p = Position + side * P0.w * wide;
    vec4 clip = ViewProj * vec4(p, 1.0);
    gl_Position = clip;
    vLight = vec4(Color.rgb, Color.a * P1.x / wide);
}
