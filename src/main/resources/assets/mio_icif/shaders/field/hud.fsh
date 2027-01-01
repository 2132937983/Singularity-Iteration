#version 150
// Marks of the visor from their distance: lines, arcs, digits, glass and the three gauges. Every edge is as wide as a pixel at any
// size of the screen. Output is premultiplied: a mark brings its light and a thin shadow, so it reads before snow and before night.
#include field

in vec4 vColor;
in vec4 vP0;
in vec4 vP1;
in vec4 vP2;
in vec2 vPlace;
flat in int vKind;

uniform float PixelScale;   // pixels of one unit of the visor
uniform float Grain;        // how often a second its grains change when it is lost
uniform float Clarity;      // coherence of the wearer's core: 1 sharp, 0 lost
uniform vec4 Front;         // the visor comes on: middle xy, radius and width of the front in pixels; radius < 0: all is there
uniform float Wake;         // how it comes on: 0 relay after relay, 1 cell after cell, 2 out of its own fringes, 3 from a ring, both ways
uniform vec4 Tint;          // rgb of a copy, a: its strength
uniform vec4 Strokes[176];  // digits (HudGlyphs), in tenths of their height

out vec4 fragColor;

const int LINE = 0, LINE_SHADE = 1, ARC = 2, ARC_SHADE = 3, PLATE = 4, GLYPH = 5, GLYPH_SHADE = 6, FILL = 7, BAND = 8, BOW = 9, SOFT = 10;

float soft() { return 0.62 + (1.0 - Clarity) * 1.1 * PixelScale; }
float cover(float d) { return 1.0 - smoothstep(-soft(), soft(), d); }
float shade(float d) { return 0.62 * exp(-sq(max(d, 0.0) / (1.15 * PixelScale))); }

vec4 light(float d, vec4 c) {
    float glow = 0.20 * exp(-max(d, 0.0) / (1.3 * PixelScale));
    float a = cover(d);
    return vec4(c.rgb * (a + glow * (1.0 - a)), a * 0.94) * c.a;
}

float segment(vec2 p, vec2 a, vec2 b) {
    vec2 q = p - a, e = b - a;
    return length(q - e * sat(dot(q, e) / max(dot(e, e), 1.0e-6)));
}

// Angle clockwise from straight up, relative to the middle of the arc.
float turned(vec2 p, float middle) {
    float a = atan(p.x, -p.y) - middle;
    return a - TAU * floor((a + PI) / TAU);
}

float arcDistance() {
    float a = turned(vP0.xy, vP1.x), r = length(vP0.xy);
    if (abs(a) <= vP1.y) return abs(r - vP0.z) - vP0.w;
    float e = vP1.x + sign(a) * vP1.y;
    return length(vP0.xy - vP0.z * vec2(sin(e), -cos(e))) - vP0.w;
}

float glyphDistance() {
    vec2 p = vP0.xy;
    float d = 1.0e5;
    int first = int(vP1.x + 0.5), count = int(vP1.y + 0.5);
    for (int i = 0; i < count; i++) {
        vec4 s = Strokes[first + i] * vP0.w;
        d = min(d, segment(p, s.xy, s.zw));
    }
    return d - vP0.z;
}

// ---------------------------------------------------------------- gauges: the same number, told by three technologies

// s along, t across, both in pixels. x light, y how much of the backdrop is covered
vec2 gauge(float s, float t, float size, float wide) {
    float clear = vP1.z * Clarity, order = vP1.w, full = vP2.x * size, next = vP2.y * size, drift = vP2.z, pitch = vP2.w;
    float on = sat(full - s + 0.5), ahead = max(0.0, sat(next - s + 0.5) - on), inside = sat(min(s, size - s) + 0.5);
    float thin = 1.0 - smoothstep(0.2, 1.0, abs(t) - 0.22 * PixelScale);
    if (order > 1.5) {
        // a grating: the value is how far the light reaches, the sharpness of its lines is the coherence
        float strip = 1.0 - smoothstep(-0.7, 0.7, abs(t) - wide);
        float rule = fringe(TAU * (s + drift) / pitch, finesseOf(clear), TAU / pitch);
        float grain = clear < 0.55 ? mix(1.0, 0.35 + 1.3 * hash1(vec3(floor(vec2(s, t) / (0.8 * PixelScale)), floor(Time * 14.0))), (0.55 - clear) / 0.55) : 1.0;
        float crest = exp(-sq((s - full) / (0.55 * PixelScale))) * (1.0 - smoothstep(-0.7, 0.7, abs(t) - wide * 1.75)) * step(0.004, vP2.x);
        float lit = strip * grain * (on * (0.20 + 0.95 * rule * (0.55 + 0.45 * s / max(full, 1.0))) + ahead * (0.10 + 0.55 * rule));
        return vec2(max(lit, crest) + 0.24 * thin * (1.0 - on), max(strip * (0.30 + 0.2 * on), crest)) * vec2(inside, inside);
    }
    float step_ = (order > 0.5 ? 1.7320508 : 2.0) * wide + 0.8 * PixelScale, cells = max(1.0, floor(size / step_)), pace = size / cells;
    float i = clamp(floor(s / pace), 0.0, cells - 1.0), x = s - (i + 0.5) * pace;
    float mine = sat(vP2.x * cells - i), wanted = sat(vP2.y * cells - i);
    float d;
    if (order > 0.5) {   // cells: each is there or not
        vec2 q = abs(vec2(x, t));
        d = max(q.x, dot(q, vec2(0.5, 0.8660254))) - 0.8660254 * wide;
        mine = mine >= 0.999 ? 1.0 : 0.62 * floor(mine * 3.0) / 3.0;
    } else {             // relays: closed or open
        d = max(abs(x) - 0.5 * pace + 0.6 * PixelScale, abs(t) - wide);
        mine = step(0.5, mine);
    }
    float body = cover(d), ring = cover(abs(d + 0.35 * PixelScale) - 0.28 * PixelScale);
    float lit = max(body * mine * (order > 0.5 ? 0.72 + 0.28 * smoothstep(-wide, 0.0, d) : 0.92), ring * (0.30 + 0.45 * step(0.01, wanted - mine)));
    return vec2(lit, max(body * (0.30 + 0.55 * mine), ring * 0.4));
}

vec4 gaugeColor(vec2 g) { return vec4(vColor.rgb * g.x, g.y) * vColor.a; }

// ---------------------------------------------------------------- glass

vec4 plate() {
    vec2 p = vP0.xy, h = vP0.zw, q = abs(p) - h;
    float c = vP1.x, d;
    if (vP1.w > 1.5) d = length(max(q + c, 0.0)) + min(max(q.x, q.y) + c, 0.0) - c;
    else {
        d = max(q.x, q.y);
        // cells cut two opposite corners, relays none
        if (vP1.w > 0.5) d = max(d, ((p.x * p.y < 0.0 ? q.x + q.y + c : q.x + q.y) * 0.70710678));
    }
    float body = cover(d), from = sat((p.x + h.x) / max(2.0 * h.x, 1.0));
    float rim = cover(abs(d + 0.35 * PixelScale) - 0.30 * PixelScale) * (0.16 + 0.84 * exp(-from * 5.0)) * vP1.y;
    float a = body * vP1.z * (0.92 - 0.18 * from);
    return vec4(vec3(0.016, 0.028, 0.043) * a + vColor.rgb * rim, a * (1.0 - rim) + rim * 0.9) * vColor.a;
}

void main() {
    vec4 o = vec4(0.0);
    if (vKind == LINE || vKind == LINE_SHADE) {
        float x = vP0.x, on = 1.0;
        if (vP1.x > 0.5) {   // dashes, with ends of their own
            float u = x + vP0.z + vP1.z, m = u - vP1.x * floor(u / vP1.x) - 0.5 * vP1.x;
            on = cover(abs(m) - 0.5 * vP1.x * vP1.y);
        }
        float d = length(vec2(max(abs(x) - vP0.z, 0.0), vP0.y)) - vP0.w;
        o = vKind == LINE ? light(d, vColor) * on : vec4(0.0, 0.0, 0.0, shade(d) * vColor.a * on);
    } else if (vKind == ARC || vKind == ARC_SHADE) {
        float d = arcDistance();
        o = vKind == ARC ? light(d, vColor) : vec4(0.0, 0.0, 0.0, shade(d) * vColor.a);
    } else if (vKind == PLATE) {
        o = plate();
    } else if (vKind == GLYPH || vKind == GLYPH_SHADE) {
        float d = glyphDistance();
        o = vKind == GLYPH ? light(d, vColor) : vec4(0.0, 0.0, 0.0, shade(d) * vColor.a);
    } else if (vKind == FILL) {
        float a = sat(min(min(vP0.x, vP0.y), min(vP0.z, vP0.w)) + 0.5) * vColor.a;
        o = vec4(vColor.rgb * a, a);
    } else if (vKind == BAND) {
        o = gaugeColor(gauge(vP0.x, vP0.y, vP0.z, vP0.w));
    } else if (vKind == BOW) {
        float a = turned(vP0.xy, vP1.x + 0.5 * vP1.y) + 0.5 * vP1.y, way = sign(vP1.y);
        o = gaugeColor(gauge(a * way * vP0.z, length(vP0.xy) - vP0.z, abs(vP1.y) * vP0.z, vP0.w));
    } else if (vKind == SOFT) {   // a shadow without an edge, behind words
        float d = length(max(abs(vP0.xy) - vP0.zw, 0.0));
        o = vec4(0.0, 0.0, 0.0, vColor.a * (1.0 - smoothstep(0.0, vP1.x, d)));
    }
    if (Clarity < 0.6) {   // the phase is lost: the picture falls into grains
        float lost = (0.6 - Clarity) / 0.6;
        o *= mix(1.0, step(lost * 0.72, hash1(vec3(floor(vPlace / (1.1 * PixelScale)), floor(Time * Grain)))), 0.85);
    }
    if (Front.z >= 0.0) {
        float on, flare;
        if (Wake > 2.5) {          // the last light of the eclipse is a ring; the picture comes back from there, and nothing flares
            float r = abs(length(vPlace - Front.xy) - 0.44 * TargetSize.y);
            on = 1.0 - smoothstep(Front.z - 1.6 * Front.w, Front.z, r);
            flare = 0.25 * exp(-sq(r / (0.3 * Front.w))) * on;
        } else if (Wake > 1.5) {   // light that is not in step yet: fringes, and behind them the picture
            float r = length(vPlace - Front.xy), in_ = (Front.z - r) / Front.w, k = exp(-max(in_ - 0.6, 0.0) * 1.1);
            float rule = fringe(r / PixelScale * 0.9 - Front.z / PixelScale * 0.35, 9.0, 0.9 / PixelScale);
            on = smoothstep(0.0, 0.8, in_) * mix(1.0, 0.15 + 1.1 * rule, k);
            flare = 1.3 * k * rule;
        } else {                   // whole rows of relays, or whole cells: each is there or not
            vec2 at;
            float late = 0.0, s = (Wake > 0.5 ? 8.0 : 13.0) * PixelScale;
            if (Wake > 0.5) {
                vec3 h = hexCell(vPlace / s);
                at = h.xy * s;
                late = hash1(vec3(h.xy, 2.0)) * 0.9;
            } else at = (floor(vPlace / vec2(3.0 * s, s)) + 0.5) * vec2(3.0 * s, s);
            float in_ = Front.z / Front.w - length(at - Front.xy) / Front.w - late;
            on = step(0.0, in_);
            flare = 2.0 * exp(-max(in_, 0.0) * 2.6);
        }
        o *= on;
        o.rgb *= 1.0 + flare;
    }
    o.rgb = mix(o.rgb, dot(o.rgb, vec3(0.34)) * Tint.rgb, step(0.001, Tint.a));
    o *= mix(1.0, Tint.a, step(0.001, Tint.a));
    if (o.a + o.r + o.g + o.b < 0.002) discard;
    fragColor = o;
}
