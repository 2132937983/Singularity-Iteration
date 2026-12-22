#version 150
#include field
// A sphere of field: the force field, its collapse, the edge of slowed time, and a wave front that runs out.
flat in vec4 vColor;   // rgb tint, a strength
flat in vec4 vP0;      // centre, radius
flat in vec4 vP1;      // coherence, shift, seed, age
flat in vec4 vP2;      // mode, seen from inside by its owner 0..1, first impact, impacts
uniform vec4 Impact[48];      // direction from the centre (or a point on the body), age in seconds
uniform vec4 ImpactGain[48];  // strength, shift, spread, -
out vec4 fragColor;

const float HOLD = 0.0, BREAK = 1.0, SLOW = 2.0, FRONT = 3.0;

vec4 face(vec3 n, vec3 dir, float t, float sceneAt, bool far, float centreCut) {
    float radius = vP0.w, coherence = vP1.x, shift = vP1.y, seed = vP1.z, age = vP1.w, mode = vP2.x;
    float facing = abs(dot(n, dir));
    float foot = t * PixelAngle / max(facing, 0.12);
    float visible = smoothstep(0.0, 0.10, sceneAt - t);
    float contact = exp(-sq((sceneAt - t) / 0.16)) * step(t, sceneAt + 0.3);
    float rim = turned(facing, 2.6);
    vec3 light = vec3(0.0);
    float cover = 0.0;

    if (mode == FRONT) {
        // a front is seen where the line of sight runs along it, and where it touches the ground
        float bands = fringe(facing * radius * 5.0 - age * 9.0, finesseOf(coherence), PixelAngle * t * 5.0);
        float edge = turned(facing, 5.0);
        if (seed > 0.5) {
            // nano: nothing flows, the front is handed on from cell to cell
            vec3 cell = hexCell(facePlane(n, n) * 7.0);
            float wall = 1.0 - smoothstep(0.02, 0.05 + foot * 7.0 / radius, cell.z), rim2 = turned(facing, 1.6);
            float awake = step(0.80, hash1(vec3(cell.xy, floor(age * 26.0 + n.y * 3.0))));
            light = shiftColor(shift) * (wall * (0.06 + 0.85 * rim2) + awake * (0.05 + 0.40 * rim2) + contact * (0.5 + awake));
            return vec4(light, 0.2 * wall * rim2) * visible;
        }
        light = shiftColor(shift) * (edge * (0.55 + 0.9 * bands) + contact * 1.1);
        cover = edge * 0.25;
        return vec4(light, cover) * visible;
    }

    float k = mode == SLOW ? 1.9 : 5.4;
    float wave = 0.0, flash = 0.0, hot = 0.0;
    int first = int(vP2.z), count = int(vP2.w);
    for (int i = 0; i < 12; i++) {
        if (i >= count) break;
        vec4 hit = Impact[first + i], gain = ImpactGain[first + i];
        float along = acos(clamp(dot(n, hit.xyz), -1.0, 1.0)) * radius;
        float front = hit.w * 7.5;
        float packet = exp(-sq((along - front) / (0.45 + 0.5 * hit.w))) * exp(-hit.w * 2.9) * gain.x;
        wave += packet * cos((along - front) * 8.0);
        hot += packet;
        flash += gain.x * exp(-along * along * 3.2) * exp(-hit.w * 8.5);
    }

    vec4 q = quasi(n * radius * k + seed, Time * (mode == SLOW ? 0.10 : 0.55), 1.0 - coherence);
    float value = q.w + wave * 0.75;
    float slope = length(q.xyz - n * dot(q.xyz, n)) * k * foot;
    float fade = 1.0 - smoothstep(0.25, 0.8, slope);
    float line = contour(value, 0.34, slope, mix(2.4, 1.1, coherence)) * fade;
    float node = smoothstep(0.52, 0.86, value);
    float grain = mix(0.55 + 0.9 * hash1(floor(n * radius * 26.0) + floor(Time * 24.0)), 1.0, sat(coherence * 1.6));

    vec3 thin = film(0.35 + facing * 0.9 + value * 0.10);
    vec3 base = mix(thin, shiftColor(shift), 0.35 + 0.65 * abs(shift));
    if (mode == SLOW) {
        float lat = n.y * radius;   // long waves that sink and hardly move
        float rings = fringe(lat * 5.0 + Time * 0.35, 18.0, foot * 5.0);
        light = shiftColor(shift) * (rim * 0.60 + rim * rings * 0.55 + contact * 0.95 + node * 0.05);
        cover = rim * 0.20;
    } else {
        light = base * (rim * 0.75 + line * (0.16 + 0.85 * rim) + node * (0.07 + 0.42 * rim) + contact * 0.85);
        light += shiftColor(shift + 0.55) * hot * (0.25 + 1.5 * line + 0.9 * node);
        light += vec3(1.0, 0.98, 0.95) * flash * 1.7;
        cover = rim * 0.12 + line * 0.18 * (0.3 + rim) + 0.35 * hot * line;
    }
    if (mode == BREAK) {
        // it goes along its own pattern: the dark parts first, the nodes last
        float order = value * 0.5 + 0.5 + 0.25 * (waver(n * radius * 2.2 + seed) - 0.5);
        float left = smoothstep(age * 1.25 - 0.18, age * 1.25 - 0.02, order);
        float burn = left * (1.0 - smoothstep(age * 1.25 - 0.02, age * 1.25 + 0.10, order));
        light = light * left * (1.0 - age * age) + shiftColor(shift > 0.05 ? 0.8 : -0.9) * burn * (0.9 + 1.4 * line + node) * (1.0 - age * age);
        cover *= left * (1.0 - age);
    }
    light *= grain;
    if (vP2.y > 0.0) {   // inside the own field the middle of the view stays clear
        float quiet = mix(1.0, centreCut * 0.75 + sat(hot + flash) * 0.5, vP2.y);
        light *= quiet;
        cover *= quiet;
    }
    return vec4(light, cover) * visible * (far ? 0.55 : 1.0);
}

void main() {
    vec2 uv = screenUv();
    vec3 o, d;
    pixelRay(uv, o, d);
    float sceneAt = sceneDistance(uv, o, d);
    vec3 oc = o - vP0.xyz;
    float radius = vP0.w, b = dot(oc, d), c = dot(oc, oc) - radius * radius, h = b * b - c;
    if (h <= 0.0) discard;
    h = sqrt(h);
    float near = -b - h, farther = -b + h;
    float centreCut = smoothstep(0.25, 0.75, length((uv - 0.5) * vec2(TargetSize.x / TargetSize.y, 1.0)));
    vec4 sum = vec4(0.0);
    if (farther > 0.0) sum += face((oc + d * farther) / radius, d, farther, sceneAt, near > 0.0, centreCut);
    if (near > 0.0) sum += face((oc + d * near) / radius, d, near, sceneAt, false, centreCut);
    fragColor = vec4(sum.rgb * vColor.rgb * vColor.a, min(min(sum.a, 0.85) * vColor.a, 1.0));
}
