#version 150

// 0.1.11.428: the light a Wingman's strike leaves: 0 a thin line and 1 its soft halo (place.y: -1..1 across), 2 a round glow
// (place: -1..1), 3 the veil behind the edge of the blade (place.x: its age 0..1, place.y: 0 inside .. 1 at the edge, along:
// blocks of path), which wears away in torn streaks along the path. 8 more: it only adds light. The colours leave multiplied by
// their alpha, so what adds and what covers share a draw call.

in vec4 colour;
in vec2 place;
flat in int kind;
in float along;

out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(12.99, 78.23))) * 43758.5); }

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

void main() {
    float a = colour.a;
    vec3 c = colour.rgb;
    int form = kind & 7;
    if (form == 0) {
        a *= smoothstep(0.0, 0.55, 1.0 - abs(place.y));
    } else if (form == 1) {
        float p = max(0.0, 1.0 - abs(place.y));
        a *= p * p * p;
    } else if (form == 2) {
        float p = max(0.0, 1.0 - length(place));
        a *= p * p;
    } else {
        float t = place.x, v = place.y;
        float s = noise(vec2(along * 1.1, v * 17.0)) * 0.62 + noise(vec2(along * 3.0, v * 46.0 + 7.0)) * 0.38;
        a *= smoothstep(t * 0.95 - 0.12, t * 0.95 + 0.16, s) * v * v * (0.3 + 1.1 * s * s);
        c = mix(c, vec3(1.0), pow(v, 9.0) * 0.7 * (1.0 - t));
    }
    if (a < 0.004) discard;
    a = min(a, 1.0);
    fragColor = vec4(c * a, kind >= 8 ? 0.0 : a);
}
