#version 150
#include field
// How light is bent: rg the offset of the picture (in heights of the screen), b how far the colours part, a how much is swallowed.
flat in vec4 vColor;   // a strength
flat in vec4 vP0;      // centre, radius
flat in vec4 vP1;      // axis, kind parameter
flat in vec4 vP2;      // kind, dispersion, swallowed, phase
uniform mat4 ViewProj;
out vec4 fragColor;

const float LENS = 0.0, BUBBLE = 1.0, FRONT = 2.0, PINCH = 3.0;

vec2 onScreen(vec3 p) {
    vec4 c = ViewProj * vec4(p, 1.0);
    return c.xy / max(c.w, 0.05) * 0.5 * vec2(TargetSize.x / TargetSize.y, 1.0);
}

void main() {
    vec2 uv = screenUv();
    vec3 o, d;
    pixelRay(uv, o, d);
    float sceneAt = sceneDistance(uv, o, d);
    vec3 oc = o - vP0.xyz;
    float along = -dot(oc, d), radius = vP0.w;
    vec3 near = oc + d * along;            // the nearest point of the ray to the centre
    float b = length(near) / radius;
    if (b >= 1.0) discard;
    float at = max(along, 0.0);
    float behind = smoothstep(0.5, 1.5, sceneAt - at);   // only what lies behind the centre is bent, never the body in it
    vec3 here = o + d * max(along, 0.1);
    vec2 out2 = onScreen(here + near / max(b * radius, 1.0e-4) * 0.05) - onScreen(here);
    float ol = length(out2);
    vec2 radial = ol > 1.0e-6 ? out2 / ol : vec2(0.0);
    float size = radius / max(at, radius * 0.6);     // on the screen, in heights
    float soft = sq(1.0 - b * b), kind = vP2.x, power = 0.0, dark = 0.0;
    vec2 off = vec2(0.0);
    if (kind == LENS) {
        power = -soft * b * 0.62;                     // mass: what is behind closes in round it
        off = radial * power * size;
        dark = vP2.z * (1.0 - smoothstep(0.18, 0.42, b));
    } else if (kind == BUBBLE) {
        // space short in front, long behind: the picture is pushed along the axis, the most at the wall
        float wall = smoothstep(0.25, 0.62, b) * sq(1.0 - smoothstep(0.62, 1.0, b));
        off = radial * (wall * 0.085 - soft * b * 0.16) * size;
        vec2 ax = onScreen(here + vP1.xyz * 0.05) - onScreen(here);
        float al = length(ax);
        if (al > 1.0e-6) off += ax / al * wall * 0.05 * size * dot(near / max(b * radius, 1.0e-4), vP1.xyz);
        power = wall;
    } else if (kind == FRONT) {
        float ring = (b - vP1.w) / 0.085;
        off = radial * ring * exp(-ring * ring) * size * 0.075;
        power = exp(-ring * ring);
    } else {
        off = -radial * soft * b * size * 0.75 * vP1.w;
        power = soft;
    }
    float k = vColor.a * behind;
    fragColor = vec4(off * k, abs(power) * vP2.y * k, dark * k);
}
