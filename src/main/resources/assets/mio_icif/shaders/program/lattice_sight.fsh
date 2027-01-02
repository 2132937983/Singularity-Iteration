#version 150

// 0.1.11.470 (BASTION): the world steps back. What is nearer than Front blocks turns into a dark drawing of itself: a little of its light, and its edges. The front goes out in steps of
// an eighth of a block, along the axes of the world. An edge is where the depth bends: one over the distance is a straight line on the screen along any flat face, however steep it is.

uniform sampler2D DiffuseSampler;
uniform sampler2D DepthSampler;
uniform vec2 OutSize;
uniform float Strength, Front;
uniform float DepthA, DepthB, TanX, TanY;
uniform float LookX, LookY, LookZ, UpX, UpY, UpZ, EyeX, EyeY, EyeZ;

in vec2 texCoord;

out vec4 fragColor;

// One over the distance along the line of sight; 0 for the sky.
float near(vec2 at) {
    float d = texture(DepthSampler, at).r;
    return d >= 1.0 ? 0.0 : max(0.0, (d * 2.0 - 1.0 + DepthA) / DepthB);
}

void main() {
    vec3 c = texture(DiffuseSampler, texCoord).rgb;
    float n = near(texCoord), far = n > 0.0 ? 1.0 / n : 1.0e6;
    vec3 look = vec3(LookX, LookY, LookZ), up = vec3(UpX, UpY, UpZ), right = cross(look, up), eye = vec3(EyeX, EyeY, EyeZ);
    vec2 s = texCoord * 2.0 - 1.0;
    vec3 way = look + right * s.x * TanX + up * s.y * TanY;
    vec3 q = n > 0.0 ? abs((floor((eye + way * far) * 8.0 + 0.01) + 0.5) / 8.0 - eye) : vec3(1.0e5);
    float gone = clamp((Front - max(q.x, max(q.y, q.z))) * 1.2, 0.0, 1.0) * Strength;
    if (gone <= 0.0) { fragColor = vec4(c, 1.0); return; }
    float wide = max(1.0, OutSize.y / 900.0), bend = 2.0 * TanY / OutSize.y * wide;
    vec2 px = wide / OutSize;
    float a = abs(near(texCoord + vec2(px.x, 0.0)) + near(texCoord - vec2(px.x, 0.0)) - 2.0 * n), b = abs(near(texCoord + vec2(0.0, px.y)) + near(texCoord - vec2(0.0, px.y)) - 2.0 * n);
    float edge = n > 0.0 ? smoothstep(0.45, 1.1, max(a, b) / max(n, 1.0e-4) / bend) : 0.0;
    edge *= clamp(1.2 - far / 44.0, 0.10, 1.0);
    float light = dot(c, vec3(0.30, 0.59, 0.11));
    vec3 still = light * vec3(0.27, 0.30, 0.33);
    still = mix(still, vec3(0.62, 0.66, 0.70), 0.62 * edge);
    fragColor = vec4(mix(c, still, gone), 1.0);
}
