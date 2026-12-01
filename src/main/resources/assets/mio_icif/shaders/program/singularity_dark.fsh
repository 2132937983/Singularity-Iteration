#version 150

// 0.1.11.242 (SlashBlade collab R4): the end of the black hole. Strength (0..1) darkens the picture, all but a point of light
// (Star) where the hole is (CenterX/Y). Then the burst: Flash, blue-white and strongest at the hole, and a ripple in the
// picture (Ripple) that runs outward (Wave: how far, in screen heights).

uniform sampler2D DiffuseSampler;
uniform float Strength;
uniform float Star;
uniform float Flash;
uniform float Ripple;
uniform float Wave;
uniform float CenterX;
uniform float CenterY;
uniform vec2 OutSize;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 d = (texCoord - vec2(CenterX, CenterY)) * vec2(aspect, 1.0);
    float r = length(d);
    vec2 uv = texCoord;
    if (Ripple > 0.0) uv -= d / max(r, 1e-4) / vec2(aspect, 1.0) * exp(-pow((r - Wave) * 9.0, 2.0)) * 0.04 * Ripple;
    vec3 c = texture(DiffuseSampler, uv).rgb * (1.0 - Strength);
    if (Star > 0.0) {
        float s = 0.0005 / (r * r + 0.0002) + exp(-abs(d.y) * 420.0) * exp(-abs(d.x) * 9.0) * 1.3 + exp(-abs(d.x) * 700.0) * exp(-abs(d.y) * 16.0) * 0.6;
        c += vec3(0.62, 0.80, 1.0) * s * Star;
    }
    if (Flash > 0.0) {
        vec3 f = vec3(0.78, 0.90, 1.0) * Flash * (0.16 + 1.3 * exp(-r * 3.0));
        c = 1.0 - (1.0 - min(c, 1.0)) * (1.0 - min(f, 1.0));
    }
    fragColor = vec4(c, 1.0);
}
