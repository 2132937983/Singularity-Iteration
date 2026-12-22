#version 150
#include field
// Waves on the world itself: the place every pixel shows is worked out from the depth, so the wave runs over stairs, walls,
// water and mobs alike.
flat in vec4 vColor;   // rgb tint, a strength
flat in vec4 vP0;      // centre, reach
flat in vec4 vP1;      // kind, phase or age 0..1, coherence, shift
flat in vec4 vP2;      // direction or second source (relative to the centre), free parameter
out vec4 fragColor;

const float FRONT = 0.0, PAIR = 1.0, WAKE = 2.0, SLOW = 3.0, INWARD = 4.0, SCAN = 5.0, CELLS = 6.0;

void main() {
    vec2 uv = screenUv();
    vec3 o, d;
    pixelRay(uv, o, d);
    float t = sceneDistance(uv, o, d);
    vec3 p = o + d * t - vP0.xyz;
    vec3 face = cross(dFdx(p), dFdy(p));   // before any pixel is left out
    if (t >= FAR_AWAY || t < 0.3) discard;   // so near is only the hand, which a shader pack may draw into the level
    float reach = vP0.w, kind = vP1.x, phase = vP1.y, coherence = vP1.z;
    float dist = length(p);
    if (dist > reach) discard;
    float foot = t * PixelAngle * 2.0;
    float edge = 1.0 - smoothstep(0.62, 1.0, dist / reach), fin = finesseOf(coherence);
    float e = 0.0, dark = 0.0;
    vec3 col = shiftColor(vP1.w);

    if (kind == FRONT) {
        // the front and, behind it, the shorter waves it leaves
        float front = reach * (1.0 - sq(1.0 - phase)), behind = front - dist;
        float body = smoothstep(-0.12, 0.05, behind) * exp(-behind / (0.7 + 0.22 * front));
        float k = 6.5 / (0.55 + 0.30 * max(behind, 0.0));
        float ripple = fringe(k * behind, fin, k * foot);
        float lead = exp(-sq(behind / 0.16));
        e = (body * ripple * 0.9 + lead * 1.5) * sq(1.0 - phase);
        dark = lead * 0.45 * (1.0 - phase);
        col = mix(col, vec3(0.92, 0.97, 1.0), lead * 0.7);
    } else if (kind == PAIR) {
        // two soles, two coherent sources: hyperbolic fringes
        float k = 24.0, r1 = length(p - vP2.xyz), r2 = length(p + vP2.xyz);
        float a = cos(k * r1 - phase), b = cos(k * r2 - phase);
        float still = fringe(k * (r1 - r2), fin * 0.16, k * foot * 0.5);
        float run = 0.5 + 0.25 * (a + b);
        e = still * (0.45 + 0.9 * run * run) * exp(-dist * 1.1 / max(vP2.w, 0.2));
        dark = e * 0.18;
    } else if (kind == WAKE) {
        // the wake on ground or water under a fast flyer: two arms, waves between them
        vec3 dir = vP2.xyz;
        float along = -dot(p.xz, dir.xz), side = abs(dot(p.xz, vec2(-dir.z, dir.x)));
        float slope = vP2.w;
        float arm = side - along * slope;
        float inside = (1.0 - smoothstep(-0.35, 0.25, arm)) * smoothstep(-0.8, 0.6, along);
        // feathers along the arms, crests across between them, as behind a boat
        float open = 0.30 + 0.09 * max(along, 0.0);
        float feather = fringe(along * 3.2 - side * 4.4 - phase, fin * 0.12, foot * 5.5) * exp(-sq((arm + open * 0.5) / open));
        float crest = fringe(along * 1.7 + side * side * 0.10 - phase, fin * 0.25, foot * 1.7);
        float arms = exp(-sq(arm / (0.05 + 0.02 * max(along, 0.0))));
        e = (arms * 0.40 + feather * 1.0 + inside * crest * 0.22) * smoothstep(0.0, 2.5, along) * exp(-max(along, 0.0) * 1.6 / reach);
        dark = arms * 0.25 * edge;
    } else if (kind == SLOW) {
        // slowed time: rings that all but stand, wide apart, a dial of sixty marks at the edge
        float band = fringe(dist * 2.4 + phase * 0.6, fin * 0.5, foot * 2.4);
        float ang = atan(p.z, p.x) / TAU * 60.0, mark = abs(fract(ang) - 0.5) * 2.0;
        float five = step(abs(fract(ang / 5.0 + 0.1) - 0.5) * 10.0, 1.0);
        float rimAt = reach * 0.955, inner = reach * mix(0.925, 0.89, five);
        float dial = smoothstep(0.80, 0.90, mark) * step(inner, dist) * step(dist, rimAt);
        float rimLine = exp(-sq((dist - rimAt) / max(0.04, foot)));
        float hand = fract(atan(p.z, p.x) / TAU - phase * 0.05);
        // what is left of the time goes round the dial
        float spent = step(vP2.w, fract(atan(p.x, p.z) / TAU));
        e = band * 0.16 * smoothstep(0.05, 0.6, dist / reach) + dial * mix(0.95, 0.22, spent) + rimLine * 0.75 + exp(-hand * 26.0) * 0.20 * (1.0 - smoothstep(0.9, 0.93, dist / reach));
        e *= (1.0 - smoothstep(rimAt + 0.06, rimAt + 0.10, dist)) * (1.0 - smoothstep(0.8, 2.2, abs(p.y)));
        dark = 0.10 + rimLine * 0.25;
    } else if (kind == INWARD) {
        // gravity draws the rings in; between them the light is missing
        float rings = fringe(sqrt(dist + 0.15) * 16.0 + phase, fin * 0.5, foot * 8.0 / sqrt(dist + 0.15));
        float pull = exp(-dist * 1.6 / reach) * edge;
        e = rings * pull * 0.75;
        dark = (0.55 * (1.0 - rings) + 0.15) * pull;
    } else if (kind == CELLS) {
        // nano: the ground is taken cell by cell; each lights once as the front reaches it
        vec2 at = facePlane(p, face) * vP2.w;
        vec3 cell = hexCell(at);
        float cellAt = length(cell.xy) / vP2.w, front = reach * (1.0 - sq(1.0 - phase));
        float since = front - cellAt - 0.5 * hash1(vec3(cell.xy, 5.0));
        float lit = step(0.0, since) * exp(-max(since, 0.0) * 1.5);
        float wall = 1.0 - smoothstep(0.03, 0.07 + foot * vP2.w, cell.z);
        e = (lit * (0.30 + 1.1 * wall) + wall * 0.10 * step(0.0, since)) * (1.0 - phase);
        dark = lit * 0.2 * (1.0 - phase);
    } else {
        // a plane that passes through the world
        float at = dot(p, vP2.xyz) - (phase * 2.0 - 1.0) * reach;
        float plane = exp(-sq(at / 0.09)) + 0.35 * exp(at * 1.5) * step(at, 0.0) * fringe(at * 14.0, fin, foot * 14.0);
        e = plane * edge;
        dark = e * 0.2;
    }
    if (kind == SLOW) edge = 1.0;   // the dial stands at the very rim
    e *= edge;
    fragColor = vec4(col * vColor.rgb * e * vColor.a, min(min(dark * edge, 0.8) * vColor.a, 1.0));
}
