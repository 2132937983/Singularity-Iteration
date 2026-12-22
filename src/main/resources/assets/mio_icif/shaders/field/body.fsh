#version 150
#include field
// The surface of a suit. Its order tells the technology without any colour: square cells switch, hexagons hand on, waves flow.
in vec4 vColor;
in vec3 vPlace;
in vec3 vNormal;
in vec3 vRel;
flat in vec4 vP2;
flat in vec2 vKind;
uniform vec4 Impact[48];
uniform vec4 ImpactGain[48];
out vec4 fragColor;

void main() {
    // which way the face looks on the standing body: the normal of the world would change the pattern when the wearer turns
    vec3 face3 = cross(dFdx(vPlace), dFdy(vPlace));
    vec2 uv = screenUv();
    vec3 o, d;
    pixelRay(uv, o, d);
    float dist = dot(vRel - o, d);
    float behind = dist - sceneDistance(uv, o, d);
    float visible = 1.0 - smoothstep(0.03 + dist * 0.0015, 0.06 + dist * 0.003, behind);
    if (visible <= 0.0) discard;
    vec3 n = normalize(vNormal);
    float facing = abs(dot(n, d)), rim = turned(facing, 2.2), foot = dist * PixelAngle / max(facing, 0.2);
    float order = vKind.x, coherence = vKind.y, boot = vP2.x;

    float hot = 0.0, wave = 0.0, spark = 0.0;
    int first = int(vP2.z), count = int(vP2.w);
    for (int i = 0; i < 6; i++) {
        if (i >= count) break;
        vec4 hit = Impact[first + i], gain = ImpactGain[first + i];
        float along = length(vPlace - hit.xyz);
        if (order == 1.0) along = floor(along * 9.0) / 9.0;                       // from cell to cell
        if (order == 0.0) along = floor((abs(vPlace.x - hit.x) + abs(vPlace.y - hit.y)) * 8.0) / 8.0;
        float front = hit.w * 2.8;
        float packet = exp(-sq((along - front) / 0.13)) * exp(-hit.w * 3.4) * gain.x;
        hot += packet;
        wave += packet * cos((along - front) * 34.0);
        spark += gain.x * exp(-along * along * 55.0) * exp(-hit.w * 9.0);
    }

    vec3 light = vec3(0.0);
    float cover = 0.0;
    // the field comes up from the core outwards
    float reach = length(vPlace - vec3(0.0, 1.15, 0.0)), edge = boot * 1.55 - reach;
    float up = boot >= 1.0 ? 1.0 : smoothstep(0.0, 0.10, edge);
    float seam = boot >= 1.0 ? 0.0 : exp(-sq(edge / 0.055));

    if (order == 2.0) {
        float blur = 1.0 - coherence * mix(0.15, 1.0, smoothstep(0.0, 0.5, edge + step(1.0, boot)));
        float k = 30.0;
        vec4 q = quasi(vPlace * k, vP2.y, blur);
        float value = q.w + wave * 0.9, slope = length(q.xyz) * k * foot;
        float line = contour(value, 0.36, slope, mix(2.2, 1.0, coherence)) * (1.0 - smoothstep(0.35, 1.0, slope));
        float node = smoothstep(0.55, 0.9, value);
        float sheen = 0.5 + 0.5 * cos(vPlace.y * 5.0 - vP2.y * 1.7);
        vec3 thin = film(0.25 + facing * 0.85 + value * 0.12);
        light = mix(thin, vColor.rgb, 0.45) * (rim * 0.42 + (line * 0.55 + node * 0.30) * (0.20 + 0.80 * rim + 0.30 * sheen * sheen));
        light += (vec3(0.75, 0.88, 1.0) * line * 1.8 + vec3(0.4, 0.6, 1.0) * 0.5) * hot + vec3(1.0) * spark * 1.6;
        // on white plates light alone cannot be seen: the troughs of the wave take some away
        cover = line * 0.25 + rim * 0.10 + hot * 0.15 + max(-wave, 0.0) * 0.95;
        // waves out of step: speckle, a new one many times a second
        float loose = 1.0 - smoothstep(0.10, 0.55, coherence);
        float speck = step(0.90 - 0.10 * loose, hash1(vec3(floor(vPlace * 34.0)) + floor(vP2.y * 14.0)));
        light = light * (1.0 - 0.6 * loose) + mix(vec3(0.75), vColor.rgb, 0.3) * speck * loose * 0.55;
    } else if (order == 1.0) {
        vec3 cell = hexCell(facePlane(vPlace, face3) * 13.0);
        float id = hash1(vec3(cell.xy, 3.0));
        float turn = floor(vP2.y * 2.0 + id * 7.0);                               // each cell changes at its own moment
        float awake = step(0.90, hash1(vec3(cell.xy, turn)));
        float wall = 1.0 - smoothstep(0.02, 0.05 + foot * 13.0, cell.z);
        light = vColor.rgb * (wall * (0.05 + 0.30 * rim) + awake * 0.16 + rim * 0.08);
        light += vColor.rgb * hot * (0.6 + 1.6 * wall) + vec3(1.0, 0.9, 0.75) * spark;
        cover = wall * 0.10 + hot * 0.2;
    } else {
        vec2 face = facePlane(vPlace, face3);
        vec2 cell = floor(face * 8.0), f = fract(face * 8.0);
        float on = step(0.93, hash1(vec3(cell, floor(vP2.y * 1.5))));
        float frame = step(0.86, max(abs(f.x - 0.5), abs(f.y - 0.5)) * 2.0);
        light = vColor.rgb * (on * 0.30 + frame * hot * 1.8 + hot * 0.35) + vec3(1.0, 0.8, 0.5) * spark * 0.8;
        cover = on * 0.08 + frame * hot * 0.4;
    }
    light = light * up + vColor.rgb * seam * 1.6 + vec3(1.0) * seam * 0.5;
    float a = vColor.a * visible;
    fragColor = vec4(light * a, min(min(cover * up + seam * 0.2, 0.82) * a, 1.0));
}
