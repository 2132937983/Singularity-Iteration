#version 330

// 0.1.11.240 (SlashBlade collab R2): the stillness of the nano cut. Strength (0..1) drains the colours to a cool grey and
// darkens the corners; orange (the cut, its glow) keeps its colour.

uniform sampler2D InSampler;
uniform sampler2D ParamsSampler;

in vec2 texCoord;

out vec4 fragColor;

float parameter(int slot) {
    uvec4 bytes = uvec4(round(texelFetch(ParamsSampler, ivec2(slot, 0), 0) * 255.0));
    return uintBitsToFloat((bytes.r << 24u) | (bytes.g << 16u) | (bytes.b << 8u) | bytes.a);
}

void main() {
    float Strength = parameter(0);
    vec3 c = texture(InSampler, texCoord).rgb;
    float grey = dot(c, vec3(0.25, 0.64, 0.11));
    float orange = smoothstep(0.22, 0.45, c.r - c.b) * smoothstep(0.30, 0.55, c.r) * smoothstep(0.05, 0.16, c.r - c.g) * smoothstep(0.22, 0.38, c.g / max(c.r, 0.01));
    vec3 still = grey * vec3(0.80, 0.87, 0.98) * 0.86;
    c = mix(c, still, Strength * 0.88 * (1.0 - orange));
    float corner = smoothstep(0.4, 0.95, length(texCoord - 0.5) * 1.3);
    fragColor = vec4(c * (1.0 - 0.30 * corner * Strength), 1.0);
}
