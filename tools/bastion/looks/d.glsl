// D: the world as it was measured. Every surface is a set of points that stand still on it, eight to a block near by and fewer far away; how large a point is, is how bright the surface is.
float points(vec2 uv, vec2 w, float foot, float light) {
    float want = foot * 9.0, k = max(0.0, log2(want * 8.0)), s = exp2(floor(k)) / 8.0, fine = 1.0 - fract(k);
    vec2 g = (uv - 1.0 / 16.0) / s, near = floor(g + 0.5), off = (g - near) * s;
    bool coarse = mod(near.x, 2.0) < 0.5 && mod(near.y, 2.0) < 0.5;
    float size = mix(0.9, 2.9, sqrt(clamp(light, 0.0, 1.0))) * (coarse ? 1.0 : fine);
    float d = length(off / max(w, vec2(1.0e-5)));
    return clamp(size - d, 0.0, 1.0);
}
void main() {
    Spot o = spot(); vec2 uv, w; ivec2 ax; face(o, uv, w, ax);
    vec3 c = o.light * vec3(0.10, 0.115, 0.13) + vec3(0.008, 0.010, 0.013);
    if (o.n > 0.0) {
        float p = points(uv, w, o.foot, o.light);
        c += vec3(0.62, 0.72, 0.80) * p * (0.10 + 0.75 * o.light) * clamp(1.25 - o.far / 60.0, 0.25, 1.0);
    }
    c = mix(c, vec3(0.72, 0.80, 0.86), 0.6 * o.edge * clamp(1.2 - o.far / 44.0, 0.1, 1.0));
    fragColor = vec4(mix(o.c, c, Strength), 1.0);
}
