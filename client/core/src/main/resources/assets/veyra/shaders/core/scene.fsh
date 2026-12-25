#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <veyra:night.glsl>

// The place behind the menus: a lake at night, made of blocks. Everything here is worked out, there are no pictures.

layout(location = 0) in vec2 place;
layout(location = 1) flat in vec3 moment;
layout(location = 2) in vec2 look;
layout(location = 3) in vec2 opening;
// The lights over this column: see `curtain`.
layout(location = 4) in vec3 edges;
layout(location = 5) in vec3 rays;
// What they give to the land.
layout(location = 6) in vec3 shore;

layout(location = 0) out vec4 fragColor;

vec3 aurora(float y) {
    vec3 sum = vec3(0);
    for (int i = 0; i < 3; i++) {
        sum += shine(y, float(i), vec2(edges[i], rays[i]));
    }
    return sum;
}

// The same, somewhere else: the water moves it.
vec3 reflected(vec2 p, float t) {
    return shine(p.y, 0.0, curtain(p.x, 0.0, t, false)) + shine(p.y, 1.0, curtain(p.x, 1.0, t, false));
}

float stars(vec2 p, float t) {
    vec2 g = p * 46.0, i = floor(g);
    float h = hash2(i);
    vec2 c = fract(g) - 0.5 - 0.6 * (vec2(hash2(i + 7.0), hash2(i + 19.0)) - 0.5);
    float size = 0.035 + 0.05 * hash2(i + 3.0);
    // Square, as everything here.
    float d = max(abs(c.x), abs(c.y));
    return step(0.86, h) * smoothstep(size, size * 0.5, d) * (0.55 + 0.45 * sin(t * (0.6 + 2.0 * h) + h * 90.0));
}
vec3 sky(vec2 p, float t, float glow, bool water) {
    vec3 c = mix(vec3(0.050, 0.085, 0.125), vec3(0.012, 0.018, 0.034), smoothstep(-0.05, 0.75, p.y));
    vec3 a = (water ? reflected(p, t) : aurora(p.y)) * glow;
    c += a * 0.95;
    c += stars(p, t) * (1.0 - clamp(dot(a, vec3(0.7)), 0.0, 1.0)) * smoothstep(0.02, 0.25, p.y);
    if (water) {
        return c;
    }
    vec2 m = p - vec2(0.62, 0.62);
    m = mat2(0.94, 0.34, -0.34, 0.94) * m;
    float d = max(abs(m.x), abs(m.y));
    float pix = hash2(floor((m + 0.036) * 111.0));
    c += vec3(0.75, 0.88, 1.0) * exp(-max(d - 0.036, 0.0) * 13.0) * 0.20;
    c = mix(c, vec3(0.86, 0.92, 0.97) * (0.86 + 0.14 * step(0.6, pix)), smoothstep(0.037, 0.035, d));
    return c;
}
// Height of a ridge made of blocks, and of the trees on it.
float ridge(float x, float cell, float seed, float tall, float trees) {
    float i = floor(x / cell);
    float h = noise(vec2(i * cell * 2.1 + seed, seed)) * 0.65 + noise(vec2(i * cell * 6.3 + seed, seed + 4.0)) * 0.35;
    h = floor(h * tall / cell) * cell;
    if (trees > 0.0) {
        for (int k = -2; k <= 2; k++) {
            float j = i + float(k);
            if (hash(j + seed * 3.0) > 1.0 - trees) {
                float g = noise(vec2(j * cell * 2.1 + seed, seed)) * 0.65 + noise(vec2(j * cell * 6.3 + seed, seed + 4.0)) * 0.35;
                g = floor(g * tall / cell) * cell;
                float a = abs(float(k));
                float top = a < 0.5 ? 7.0 : a < 1.5 ? 5.0 : 3.0;
                h = max(h, g + (top + floor(3.0 * hash(j * 1.7 + seed))) * cell);
            }
        }
    }
    return h;
}
vec3 scene(vec2 uv, vec2 look, float t, float rise, float glow) {
    // `uv.y` goes from 0 at the bottom to 1; `uv.x` is centred and as wide as the screen.
    float bank = 0.235 - 0.10 * (1.0 - rise);
    vec2 p = vec2(uv.x, uv.y - bank);
    bool water = p.y < 0.0;
    float depth = -p.y / max(bank, 0.01);
    if (water) {
        float wave = noise(vec2(p.x * 5.0 / (0.12 + depth), 26.0 * depth + t * 0.55)) - 0.5;
        p.x += wave * 0.055 * (0.25 + depth);
        p.y = -p.y * (1.5 + 1.1 * depth) + abs(wave) * 0.02;
    }
    vec3 light = shore * glow;
    vec3 c = vec3(0);
    bool hit = false;
    // Nearest first: what is behind something is never worked out.
    for (int i = 3; i >= 0; i--) {
        float k = float(i);
        float cell = 0.0052 + 0.0022 * k;
        float side = smoothstep(0.10, 1.0, abs(p.x + 0.12 * sin(k * 2.0)));
        float tall = (0.30 - 0.055 * k) * (0.45 + 0.9 * side);
        float low = 0.035 - 0.012 * k - (1.0 - side) * 0.05 * k;
        if (p.y > tall + low + 11.0 * cell) {
            continue;
        }
        float x = p.x + look.x * (0.02 + 0.022 * k) + (1.0 - rise) * 0.05 * k;
        float h = ridge(x, cell, 11.0 + 7.0 * k, tall, i < 1 ? 0.0 : 0.10 + 0.05 * k) + low;
        if (p.y < h) {
            float down = (h - p.y) / cell;
            vec3 rock = mix(vec3(0.060, 0.092, 0.120), vec3(0.010, 0.015, 0.021), k / 3.0);
            rock += light * (0.13 - 0.03 * k) * exp(-down * 0.16);
            rock += (i == 0 ? vec3(0.10, 0.14, 0.17) : light * 0.16) * step(down, 1.0);
            rock *= 0.90 + 0.16 * hash2(vec2(floor(x / cell), floor(p.y / cell)) + k * 31.0);
            c = mix(rock, vec3(0.055, 0.095, 0.125) + light * 0.10, (0.34 - 0.09 * k) * exp(-p.y * 9.0));
            hit = true;
            break;
        }
    }
    if (!hit) {
        c = sky(p + look * 0.02, t, glow, water);
    }
    if (water) {
        c = c * (0.78 - 0.30 * depth) + vec3(0.006, 0.012, 0.018);
        float glint = noise(vec2(p.x * 60.0, depth * 90.0 - t * 0.8));
        c += light * smoothstep(0.80, 0.98, glint) * 0.20 * (1.0 - depth);
    }
    c += (light * 0.16 + vec3(0.02, 0.035, 0.045)) * exp(-abs(uv.y - bank) * 26.0) * (0.55 + 0.9 * noise(vec2(uv.x * 2.4 + t * 0.03, t * 0.05)));
    // Slow flakes, nearer ones bigger.
    for (int i = 0; i < 2; i++) {
        float k = float(i);
        vec2 g = (uv + look * 0.05 * (k + 1.0)) * (16.0 - 6.0 * k) + vec2(0.35 * t * 0.25 + 0.3 * sin(t * 0.2 + k), t * (0.26 + 0.12 * k));
        vec2 cell = floor(g);
        vec2 q = fract(g) - 0.5 - 0.7 * (vec2(hash2(cell + k * 5.0), hash2(cell + 9.0)) - 0.5);
        c += vec3(0.62, 0.78, 0.86) * step(0.72, hash2(cell + 2.0)) * smoothstep(0.034, 0.016, max(abs(q.x), abs(q.y))) * (0.26 + 0.18 * k);
    }
    float edge = dot(uv - vec2(0.0, 0.5), uv - vec2(0.0, 0.5));
    c *= 1.0 - 0.30 * smoothstep(0.25, 1.2, edge);
    return pow(c, vec3(0.88)) + (hash2(gl_FragCoord.xy + fract(t)) - 0.5) / 255.0;
}

void main() {
    fragColor = vec4(scene(vec2((place.x - 0.5) * moment.y, place.y), look, moment.x, opening.x, opening.y), 1.0);
}
