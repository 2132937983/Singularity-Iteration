// B: a military device: one amber phosphor, range rings every eight blocks, the picture in lines.
void main() {
    Spot o = spot(); vec2 uv, w; ivec2 ax; face(o, uv, w, ax);
    vec3 amber = vec3(1.0, 0.62, 0.18);
    float ring = line(length(o.p.xz - EYE.xz) / 8.0, o.foot / 8.0 * 1.5, 1.2);
    float scan = 0.86 + 0.14 * step(0.5, fract(gl_FragCoord.y / 4.0));
    vec3 c = amber * (o.light * 0.45 + 0.02) * scan;
    c += amber * o.edge * 0.7 * clamp(1.2 - o.far / 44.0, 0.1, 1.0);
    if (o.n > 0.0) c += amber * ring * 0.5;
    fragColor = vec4(mix(o.c, c, Strength), 1.0);
}
