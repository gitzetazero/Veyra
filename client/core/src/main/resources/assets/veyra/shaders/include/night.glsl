#ifndef VEYRA_NIGHT_GLSL
#define VEYRA_NIGHT_GLSL
// SPDX-License-Identifier: GPL-3.0-only

float hash(float n) { return fract(sin(n * 127.1) * 43758.5453); }
float hash2(vec2 p) { vec3 q = fract(vec3(p.xyx) * 0.1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash2(i), hash2(i + vec2(1, 0)), f.x), mix(hash2(i + vec2(0, 1)), hash2(i + vec2(1, 1)), f.x), f.y);
}
// The curtains of light over the place `x`. Neither value changes with the height, so they are worked out once for each
// column of the screen: where the curtain `k` ends, and how bright it is.
vec2 curtain(float px, float k, float t, bool fine) {
    float x = px * (0.9 + 0.35 * k) + k * 3.7;
    float fold = noise(vec2(x * 1.7 - t * 0.05, k * 9.0 + t * 0.035)) * 2.0 - 1.0;
    fold += 0.35 * (noise(vec2(x * 4.6 + t * 0.07, k * 13.0)) * 2.0 - 1.0);
    float edge = 0.22 + 0.13 * k + 0.24 * fold + 0.035 * sin(x * 5.0 + t * 0.25 + 6.0 * fold);
    float rays = noise(vec2((x + 0.9 * fold) * 16.0, t * 0.22 + k * 5.0));
    rays = 0.40 + 0.60 * rays * rays + (fine ? 0.35 * noise(vec2((x + 0.7 * fold) * 52.0, t * 0.5)) : 0.17);
    float patches = 0.22 + 0.78 * smoothstep(0.22, 0.70, noise(vec2(x * 0.75 + t * 0.03, k * 4.0 + 20.0)));
    return vec2(edge, rays * patches * (1.0 - 0.22 * k));
}

// What a curtain looks like at a height: bright at its lower edge, and thinner and bluer upwards.
vec3 shine(float y, float k, vec2 curtain) {
    float up = y - curtain.x;
    float body = smoothstep(-0.035, 0.03, up) * exp(-max(up, 0.0) * (4.2 - 0.6 * k));
    return mix(vec3(0.22, 0.95, 0.72), vec3(0.28, 0.42, 1.0), clamp(up * 2.6 + 0.14 * k, 0.0, 1.0)) * body * curtain.y;
}

#endif
