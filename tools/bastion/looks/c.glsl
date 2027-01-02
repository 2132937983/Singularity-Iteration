// C: the coherent lattice. A node at each corner of each block, a hair of light between them; the faces themselves go dark.
void main() {
    Spot o = spot(); vec2 uv, w; ivec2 ax; face(o, uv, w, ax);
    vec3 c = o.light * vec3(0.20, 0.23, 0.26);
    c = mix(c, vec3(0.62, 0.66, 0.70), 0.55 * o.edge * clamp(1.2 - o.far / 44.0, 0.1, 1.0));
    if (o.n > 0.0) {
        float fade = clamp(1.0 - o.far / 40.0, 0.0, 1.0);
        float l = max(line(uv.x, w.x, 0.8), line(uv.y, w.y, 0.8));
        c += vec3(0.5, 0.62, 0.72) * l * 0.10 * fade;
        vec2 d = abs(fract(uv + 0.5) - 0.5); float arm = 0.11;
        float cross = max(step(d.x, arm) * line(uv.y, w.y, 1.4), step(d.y, arm) * line(uv.x, w.x, 1.4));
        c += vec3(0.85, 0.93, 1.0) * cross * 0.55 * fade;
    }
    fragColor = vec4(mix(o.c, c, Strength), 1.0);
}
