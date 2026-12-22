#version 150
// What reaches the wearer from the side shows at the rim of the view: waves from where it came, in the pattern of the suit. The
// middle stays free. One quad over the screen for each event.
#include field

in vec4 vColor;
in vec4 vP0;                // place: x -aspect .. aspect, y -1 .. 1 (down), z aspect
in vec4 vP1;                // direction (clockwise from up), half width of the sector, depth of the rim, coherence
in vec4 vP2;                // order, seconds, kind, amount
in vec2 vPlace;
flat in int vKind;

uniform float PixelScale;

out vec4 fragColor;

const float WAVE = 0.0, DARK = 1.0, STREAKS = 2.0, CLOSE = 3.0;

void main() {
    vec2 p = vP0.xy;
    float aspect = vP0.z, kind = vP2.z, age = vP2.y, order = vP2.x, clear = vP1.w, depth = vP1.z, amount = vP2.w;
    vec2 n = abs(vec2(p.x / aspect, p.y));
    float edge = 1.0 - pow(pow(n.x, 3.4) + pow(n.y, 3.4), 1.0 / 3.4);   // 0 at the rim, 1 in the middle; corners below 0
    float px = 2.0 / TargetSize.y;
    // the sector the event comes from
    float turn = atan(p.x, -p.y) - vP1.x;
    turn -= TAU * floor((turn + PI) / TAU);
    float side = vP1.y >= 3.1 ? 1.0 : 1.0 - smoothstep(vP1.y * 0.45, vP1.y, abs(turn));
    if (side <= 0.0 || edge > depth && kind != STREAKS && kind != CLOSE) discard;
    float near = 1.0 - smoothstep(0.0, depth, edge);

    if (kind == DARK) {
        float a = near * near * side * vColor.a;
        fragColor = vec4(vColor.rgb * a, a * amount);
        return;
    }
    if (kind == CLOSE) {   // the lids of the visor: two fronts that meet at the horizon
        float y = abs(p.y), open = amount, d = (y - open) / px;
        float a = sat(d + 0.5);
        float line = exp(-sq(d / (0.8 * PixelScale))) + 0.35 * exp(-max(d, 0.0) / (5.0 * PixelScale)) * fringe(d / PixelScale * 1.4, 18.0, 1.4 / PixelScale);
        fragColor = vec4(vColor.rgb * line * vColor.a * step(0.001, 1.0 - open), max(a * 0.97, line * vColor.a));
        return;
    }
    if (kind == STREAKS) { // lines out of the middle: space draws together
        float r = length(p), a = atan(p.y, p.x), lane = floor(a / TAU * 180.0), f = a / TAU * 180.0 - lane - 0.5;
        float seed = hash1(vec3(lane, 3.0, 7.0)), run = fract(seed * 7.0 - age * (1.2 + seed));
        float from = 0.55 + 0.35 * seed, on = smoothstep(from, from + 0.35, r) * smoothstep(0.62, 1.0, seed);
        float body = on * exp(-sq(f / 0.16)) * smoothstep(0.0, 0.25, run) * (1.0 - smoothstep(0.45, 1.0, run)) * side;
        fragColor = vec4(vColor.rgb * body, body * 0.35) * vColor.a;
        return;
    }

    // where on the rim it came in
    vec2 dir = vec2(sin(vP1.x), -cos(vP1.x));
    float reach = pow(max(pow(abs(dir.x) / aspect, 3.4) + pow(abs(dir.y), 3.4), 1e-6), -1.0 / 3.4);
    vec2 from = dir * reach;
    bool round_ = vP1.y >= 3.1;
    float light, cell = 1.0;
    if (order > 1.5) {
        // two waves of slightly different place: their beat is what moves
        float r = round_ ? edge * 1.2 : length(p - from), k = 74.0, w = k * px;
        float a = fringe(r * k - age * 21.0, finesseOf(clear) * 0.5, w);
        vec2 off = vec2(-dir.y, dir.x) * 0.31;
        float b = round_ ? fringe((p.x * dir.y + p.y * dir.x) * 9.0 + r * 40.0 + age * 5.0, 3.0, 40.0 * px) : fringe(length(p - from - off) * k * 0.93 - age * 17.0, finesseOf(clear) * 0.35, w);
        light = a * (0.35 + 0.9 * b);
        if (clear < 0.5) light = mix(light, hash1(vec3(floor(gl_FragCoord.xy / (1.4 * PixelScale)), floor(age * 24.0))) * 0.8, (0.5 - clear) * 2.0);
    } else {
        float size = order > 0.5 ? 0.052 : 0.060;
        vec3 h = order > 0.5 ? hexCell(p / size) : vec3(floor(p / size) + 0.5, 0.5 - max(abs(fract(p.x / size) - 0.5), abs(fract(p.y / size) - 0.5)));
        vec2 at = h.xy * size;
        float r = round_ ? 1.0 - pow(pow(abs(at.x) / aspect, 3.4) + pow(abs(at.y), 3.4), 1.0 / 3.4) : length(at - from);
        // a cell answers as a whole, one ring after the other
        float beat = floor(age * 20.0) / 20.0, ring = exp(-sq((r - beat * (order > 0.5 ? 1.7 : 1.1)) / 0.10));
        cell = hash1(vec3(h.xy, 5.0));
        float d = h.z * size / px;
        float outline = 1.0 - smoothstep(0.5 * PixelScale, 0.5 * PixelScale + 1.2, d);
        light = outline * (0.30 + 0.9 * ring) + (0.10 + 0.55 * ring) * step(0.35, cell) * smoothstep(0.0, 1.5, d);
    }
    float a = near * side * vColor.a;
    float front = round_ ? 1.0 : 1.0 - smoothstep(0.9, 1.0, length(p - from) / max(0.001, amount));
    light *= a * front;
    fragColor = vec4(vColor.rgb * light, sat(light * 0.55 + 0.16 * a * near));
}
