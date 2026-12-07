#version 330

// 0.1.11.241 (SlashBlade collab R3): the quantum blade's open paths. Strength (0..1) shows the picture twice, side by side
// as through a double slit, a little cooler. Pulse (0..1) is the click: the two are one again, and the colours part for a
// moment away from the middle.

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
    float Pulse = parameter(1);
    vec2 slit = vec2(0.0034, 0.0) * Strength;
    vec3 one = texture(InSampler, texCoord).rgb;
    vec3 two = 0.5 * (texture(InSampler, texCoord + slit).rgb + texture(InSampler, texCoord - slit).rgb);
    vec3 c = mix(one, two, 0.85 * Strength);
    float grey = dot(c, vec3(0.25, 0.64, 0.11));
    c = mix(c, grey * vec3(0.82, 0.96, 1.10), 0.34 * Strength);
    if (Pulse > 0.0) {
        vec2 away = (texCoord - 0.5) * 0.022 * Pulse;
        c.r = mix(c.r, texture(InSampler, texCoord - away).r, Pulse);
        c.b = mix(c.b, texture(InSampler, texCoord + away).b, Pulse);
        c += vec3(0.015, 0.032, 0.04) * Pulse * Pulse;
    }
    float corner = smoothstep(0.45, 1.0, length(texCoord - 0.5) * 1.3);
    fragColor = vec4(c * (1.0 - 0.22 * corner * Strength), 1.0);
}
