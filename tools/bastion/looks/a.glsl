// A: black and white, computed. Everything in three steps of grey, ordered like a printed screen; hard white outlines; each face says its number near the viewer.
void main() {
    Spot o = spot(); vec2 uv, w; ivec2 ax; face(o, uv, w, ax);
    float v = pow(o.light, 0.9);
    vec2 q = floor(uv * 16.0); float mask = fract(dot(mod(q, 2.0), vec2(0.5, 0.25)) + 0.125);
    float g = o.n > 0.0 ? floor(v * 4.0 + mask * 0.9) / 4.0 : 0.0;
    vec3 c = vec3(g * 0.55);
    c = mix(c, vec3(0.95), o.edge * clamp(1.3 - o.far / 50.0, 0.2, 1.0));
    float num = o.n > 0.0 ? number(o, uv, o.p - o.normal * 0.02) * clamp(1.0 - o.foot * 90.0, 0.0, 1.0) : 0.0;
    c = mix(c, vec3(0.9), num * 0.25);
    fragColor = vec4(mix(o.c, c, Strength), 1.0);
}
