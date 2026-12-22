#version 150
#include field
// The last step: bends the picture, lays the light on it, and shows the own speed. One pass for all of it.
in vec2 vUv;
uniform mat4 ViewProj;
uniform sampler2D Scene;
uniform sampler2D Light;
uniform sampler2D Bloom;
uniform sampler2D Warp;
uniform vec4 Flow;      // way of the eye while the shutter is open (blocks), a: taps
uniform vec4 Body;      // the own body: centre, radius the blur leaves out
uniform vec4 Optics;    // aberration, blue shift ahead, dimming at the edge, pulse of a breach
uniform vec4 Grade;     // red shift, colour drained, bloom, exposure of the light
uniform float HasWarp;
out vec4 fragColor;

vec3 place(vec2 uv) { return unproject(uv, texture(SceneDepth, uv).r * 2.0 - 1.0); }

vec3 scene(vec2 uv, vec2 part) {
    if (dot(part, part) < 1.0e-8) return texture(Scene, uv).rgb;
    return vec3(texture(Scene, uv + part).r, texture(Scene, uv).g, texture(Scene, uv - part).b);
}

void main() {
    float aspect = TargetSize.x / TargetSize.y;
    vec2 mid = vUv - 0.5;
    float r = length(mid) * 1.41421356;
    vec4 warp = HasWarp > 0.5 ? texture(Warp, vUv) : vec4(0.0);
    vec2 off = warp.xy / vec2(aspect, 1.0);
    // aberration of light: the world draws together ahead. Nothing moves under the crosshair or at the edge
    float inner = sq(1.0 - min(r * r, 1.0));
    vec2 uv = vUv + mid * (Optics.x * inner - Optics.w * 0.10 * r * r);
    // something nearer than this pixel must not be drawn into it: the picture of the body would run out over its edge
    vec2 bent = clamp(uv + off, 0.001, 0.999);
    float here = length(place(uv)), there = length(place(bent));
    if (there < here * 0.75 && there < 14.0) { bent = uv; off *= 0.0; }
    uv = clamp(bent, 0.001, 0.999);
    vec2 part = off * warp.z * 0.16 + mid * (Optics.x * 0.010 * r + Optics.w * 0.006 * r);

    vec3 col;
    float taps = Flow.w;
    vec3 p = place(uv);
    bool own = distance(p, Body.xyz) < Body.w || length(p) < 0.45;
    vec2 way = vec2(0.0);
    if (taps > 0.5 && !own) {
        vec4 was = ViewProj * vec4(p + Flow.xyz, 1.0), now = ViewProj * vec4(p, 1.0);
        if (was.w > 0.05 && now.w > 0.05) way = (was.xy / was.w - now.xy / now.w) * 0.5;
        float l = length(way * vec2(aspect, 1.0));
        way *= min(1.0, 0.075 / max(l, 1.0e-5)) * smoothstep(0.03, 0.30, r);
    }
    if (dot(way, way) > 1.0e-7) {
        vec3 sum = vec3(0.0);
        float n = 0.0, j = dither(gl_FragCoord.xy);
        for (int i = 0; i < 16; i++) {
            if (float(i) >= taps) break;
            vec2 q = clamp(uv + way * ((float(i) + j) / taps - 0.35), 0.001, 0.999);
            vec3 at = place(q);
            float k = distance(at, Body.xyz) < Body.w || length(at) < 0.45 ? 0.0 : 1.0;
            sum += scene(q, part) * k;
            n += k;
        }
        col = n > 0.0 ? sum / n : scene(uv, part);
    } else {
        col = scene(uv, part);
    }

    // frequency: blue ahead, red where time runs slow or a wave is stretched
    float luma = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, vec3(luma), Grade.y);
    col *= mix(vec3(1.0), vec3(0.90, 0.985, 1.12), Optics.y * (1.0 - r * 0.7));
    col *= mix(vec3(1.0), vec3(1.08, 0.95, 0.84), Grade.x);
    col *= 1.0 - Optics.z * smoothstep(0.45, 1.05, r);
    col *= 1.0 - warp.w;

    vec4 light = texture(Light, vUv);
    vec3 e = (light.rgb + texture(Bloom, vUv).rgb * Grade.z) * Grade.w;
    float top = max(e.r, max(e.g, e.b));
    if (top > 1.0e-4) {
        float lit = 1.0 - exp(-top);
        vec3 tone = mix(e / top, vec3(1.0), smoothstep(1.2, 5.0, top) * 0.75) * lit;
        // over a bright sky light is hard to see: the brighter the background, the more of it the wave takes away
        float cover = clamp(light.a, 0.0, 1.0) * mix(0.55, 1.0, smoothstep(0.35, 0.85, luma));
        col = col * (1.0 - cover);
        col = col + tone * (1.0 - col * 0.72);
    } else {
        col *= 1.0 - clamp(light.a, 0.0, 1.0);
    }
    fragColor = vec4(col, 1.0);
}
