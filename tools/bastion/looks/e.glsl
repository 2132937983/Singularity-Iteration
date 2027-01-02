// E: what was kept of the others. Black and white from A, the nodes from C, the measuring from D; colour only for what the lattice knows by name.
float hash(vec3 v) { return fract(sin(dot(v, vec3(12.9898, 78.233, 37.719))) * 43758.5453); }
void known(mat4 m, vec3 p, inout float keep, inout float stop) {
    for (int i = 0; i < 4; i += 2) if (all(greaterThan(p, m[i].xyz - 0.02)) && all(lessThan(p, m[i + 1].xyz + 0.02)) && m[i].w > keep) { keep = m[i].w; stop = m[i + 1].w; }
}
// Two rows of three places: where the block is, along the face and up it. Just behind the front the numbers still jump: a phase says only what comes after the point.
float numbers(vec3 p, vec3 normal, vec3 right, vec3 up, float behind) {
    float u = dot(p, right), v = dot(p, up); vec3 in_ = floor(p - normal * 0.01) + vec3(CellX, CellY, CellZ) + 3000.0;
    int a = int(dot(in_, abs(right)) + 0.5), b = int(dot(in_, abs(up)) + 0.5);
    vec2 g = vec2(fract(u), fract(v)) * 24.0 - vec2(2.0, 2.0); int row = g.y < 5.5 ? 0 : 1; g.y -= float(row) * 6.0;
    int k = int(floor(g.x / 4.0)); if (k < 0 || k > 2 || g.y < 0.0) return 0.0;
    int n = row == 1 ? a : b; for (int i = 2; i > k; i--) n /= 10;
    float h = hash(floor(p - normal * 0.01) + float(k + row * 3) + floor(behind * 7.0) * 1.7);
    if (behind < 0.9 + 0.8 * hash(floor(p) + float(k))) n = int(h * 10.0);
    return figure(n % 10, vec2(mod(g.x, 4.0), g.y));
}
void main() {
    Spot o = spot(); vec2 uv, w; ivec2 ax; face(o, uv, w, ax);
    vec3 q = o.n > 0.0 ? abs(o.p - EYE) : vec3(1.0e5); float d = max(q.x, max(q.y, q.z)), behind = Front - d;
    if (behind <= 0.0) { fragColor = vec4(o.c, 1.0); return; }
    float keep = 0.0, stop = 0.0;
    known(Box0, o.p, keep, stop); known(Box1, o.p, keep, stop); known(Box2, o.p, keep, stop); known(Box3, o.p, keep, stop);
    known(Box4, o.p, keep, stop); known(Box5, o.p, keep, stop); known(Box6, o.p, keep, stop); known(Box7, o.p, keep, stop);
    float dim = clamp(1.15 - o.far / 70.0, 0.25, 1.0);
    vec3 c = vec3(pow(o.light, 1.15)) * vec3(0.285, 0.30, 0.315);
    c += vec3(0.80, 0.86, 0.90) * 0.72 * o.edge * clamp(1.2 - o.far / 44.0, 0.10, 1.0);
    vec3 n = normalize(o.normal), a = abs(n); if (dot(n, o.p - EYE) > 0.0) n = -n;
    bool flat_ = max(a.x, max(a.y, a.z)) > 0.985;
    if (o.n > 0.0 && flat_ && keep <= 0.0) {
        vec2 t = abs(fract(uv + 0.5) - 0.5); float fade = clamp(1.0 - o.far / 34.0, 0.0, 1.0), wave = exp(-max(0.0, behind - 0.3) * 0.55);
        float arm = 0.07 + 0.43 * wave;
        float cross_ = max(step(t.x, arm) * line(uv.y, w.y, 1.2), step(t.y, arm) * line(uv.x, w.x, 1.2));
        c += vec3(0.72, 0.84, 0.95) * cross_ * (0.26 + 0.9 * wave) * fade;
        vec3 N = a.y >= a.x && a.y >= a.z ? vec3(0.0, sign(n.y), 0.0) : a.x >= a.z ? vec3(sign(n.x), 0.0, 0.0) : vec3(0.0, 0.0, sign(n.z));
        vec3 r = abs(N.y) > 0.5 ? (abs(RIGHT.x) > abs(RIGHT.z) ? vec3(sign(RIGHT.x), 0.0, 0.0) : vec3(0.0, 0.0, sign(RIGHT.z))) : cross(vec3(0.0, 1.0, 0.0), N), u = cross(N, r);
        float say = smoothstep(0.0, 0.25, behind) * (1.0 - smoothstep(2.0, 5.5, behind));
        if (say > 0.0) c += vec3(0.80, 0.90, 1.0) * numbers(o.p, N, r, u, behind) * say * 0.55 * clamp(1.7 - o.foot * 34.0, 0.0, 1.0);
    }
    c += vec3(0.75, 0.90, 1.0) * exp(-behind * 9.0) * 0.55;
    c *= dim;
    c = mix(c, o.c * 0.92 + vec3(0.9) * o.edge * 0.10, keep * smoothstep(0.4, 1.6, behind));
    if (stop > 0.0) c = mix(c, vec3(dot(c, vec3(0.3, 0.59, 0.11))) * vec3(1.5, 0.42, 0.36), 0.75 * stop);
    fragColor = vec4(mix(o.c, c, Strength), 1.0);
}
