#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <veyra:night.glsl>

// VEYRA's own skies.

layout(location = 0) in vec3 towards;
layout(location = 1) flat in vec4 near;
layout(location = 2) flat in vec4 far;
layout(location = 3) flat in vec2 which;

layout(location = 0) out vec4 fragColor;

float clouds(vec2 p) {
    float sum = 0.0, part = 0.5;
    for (int i = 0; i < 4; i++) {
        sum += part * noise(p);
        p = mat2(1.62, 1.18, -1.18, 1.62) * p + 7.3;
        part *= 0.5;
    }
    return sum;
}

float points(vec2 p, float t) {
    vec2 i = floor(p);
    float h = hash2(i);
    vec2 c = fract(p) - 0.5 - 0.6 * (vec2(hash2(i + 7.0), hash2(i + 19.0)) - 0.5);
    float size = 0.05 + 0.07 * hash2(i + 3.0);
    float d = max(abs(c.x), abs(c.y));
    return step(0.84, h) * smoothstep(size, size * 0.4, d) * (0.6 + 0.4 * sin(t * (0.5 + 2.0 * h) + h * 90.0));
}

// The curtains of the main menu, all around.
vec3 lights(vec3 dir, vec3 a, vec3 b, float t) {
    const float AROUND = 7.2;
    float turn = atan(dir.x, dir.z) / 6.2831853 + 0.5;
    float height = asin(dir.y) * 1.15;
    // Where the two ends meet, one goes little by little into the other.
    float join = smoothstep(0.90, 1.0, turn);
    vec3 sum = vec3(0);
    for (int i = 0; i < 3; i++) {
        float k = float(i);
        vec2 c = curtain(turn * AROUND, k, t, true);
        if (join > 0.0) {
            c = mix(c, curtain((turn - 1.0) * AROUND, k, t, true), join);
        }
        float up = height - c.x * 0.75 - 0.02;
        float body = smoothstep(-0.035, 0.03, up) * exp(-max(up, 0.0) * (2.9 - 0.5 * k));
        sum += mix(a, b, clamp(up * 1.7 + 0.14 * k, 0.0, 1.0)) * body * c.y;
    }
    return sum * smoothstep(1.52, 0.95, height / 1.15);
}

vec3 nebula(vec3 dir, vec3 a, vec3 b, float t) {
    vec2 p = dir.xz / (dir.y + 0.55) * 1.7;
    vec2 q = vec2(clouds(p + t * 0.010), clouds(p + vec2(5.2, 1.3) - t * 0.008));
    float n = clouds(p + 2.6 * q + vec2(1.7, 9.2));
    vec3 c = mix(b * 0.30, a, smoothstep(0.38, 0.78, n)) * smoothstep(0.22, 0.80, n + 0.35 * (q.x - 0.45));
    c += b * 0.65 * pow(clamp(q.y * 1.5 - 0.28, 0.0, 1.0), 3.0);
    c += vec3(1.0) * pow(clamp(n * 1.35 - 0.38, 0.0, 1.0), 6.0) * 0.9;
    return c;
}

vec2 middle(vec2 cell, float t) {
    vec2 h = vec2(hash2(cell), hash2(cell + 31.0));
    return cell + 0.5 + 0.36 * sin(t * (0.25 + 0.35 * h) + 6.2831 * h);
}

vec3 crystal(vec3 dir, vec3 a, vec3 b, float t) {
    vec2 p = dir.xz / (dir.y + 0.42) * 2.3 + t * 0.015;
    vec2 cell = floor(p), own = cell, to = vec2(9.0);
    for (int i = 0; i < 9; i++) {
        vec2 g = cell + vec2(i % 3, i / 3) - 1.0;
        vec2 r = middle(g, t) - p;
        if (dot(r, r) < dot(to, to)) {
            to = r;
            own = g;
        }
    }
    // How far the nearest side is.
    float wall = 9.0;
    for (int i = 0; i < 25; i++) {
        vec2 g = own + vec2(i % 5, i / 5) - 2.0;
        if (g != own) {
            vec2 r = middle(g, t) - p;
            wall = min(wall, dot(0.5 * (to + r), normalize(r - to)));
        }
    }
    float id = hash2(own);
    float pulse = 0.5 + 0.5 * sin(t * 0.6 + id * 40.0);
    // Each piece leans its own way and takes the light on one side.
    float lean = 0.5 + 0.9 * dot(to, vec2(cos(id * 6.28 + t * 0.1), sin(id * 6.28 + t * 0.1)));
    vec3 c = mix(a, b, id) * (0.08 + 0.30 * pulse * lean);
    c += mix(a, vec3(1.0), 0.35) * smoothstep(0.016, 0.003, wall) * 0.75;
    return c + mix(b, a, id) * 0.45 * exp(-wall * 11.0);
}

vec3 silk(vec3 dir, vec3 a, vec3 b, float t) {
    vec2 p = dir.xz / (dir.y + 0.62) * 3.4;
    float s = t * 0.10;
    for (int i = 1; i < 6; i++) {
        float k = float(i);
        p += vec2(0.70 / k * sin(k * 1.1 * p.y + s * 1.7 + 0.35 * k), 0.60 / k * cos(k * 1.2 * p.x - s + 1.7 * k));
    }
    float along = p.x * 1.6 + p.y * 1.3;
    // Three folds of cloth, one over another.
    vec3 sum = b * 0.10;
    for (int i = 0; i < 3; i++) {
        float k = float(i);
        float wave = 0.5 + 0.5 * sin(along * (0.9 + 0.55 * k) + k * 2.1 + s);
        float sheen = wave * wave * wave;
        vec3 color = mix(b, a, 0.5 + 0.5 * sin(p.y * 1.1 + k * 1.3));
        sum += color * sheen * (0.42 - 0.08 * k) + mix(a, vec3(1.0), 0.4) * 0.22 * pow(wave, 26.0);
    }
    return sum;
}

void main() {
    vec3 dir = normalize(towards);
    float t = near.w, strength = far.w;
    vec3 a = near.rgb, b = far.rgb;
    // What is far away in the world takes the same colour: see `Sky`.
    vec3 horizon = mix(a, b, 0.65) * 0.17;
    vec3 c = horizon;
    if (dir.y > 0.0) {
        c = mix(horizon, b * 0.035 + vec3(0.004, 0.006, 0.012), smoothstep(0.0, 0.55, dir.y));
        int style = int(which.x + 0.5);
        vec3 light = style == 0 ? lights(dir, a, b, t) : style == 1 ? nebula(dir, a, b, t) : style == 2 ? crystal(dir, a, b, t) : silk(dir, a, b, t);
        float clear = smoothstep(0.02, 0.32, dir.y);
        c += light * clear * strength;
        vec2 p = dir.xz / (dir.y + 0.75);
        float covered = clamp(dot(light, vec3(0.8)) * strength, 0.0, 1.0);
        c += (points(p * 60.0, t) + 0.6 * points(p * 110.0 + 5.0, t)) * (1.0 - covered) * clear * 0.9;
    }
    fragColor = vec4(c + (hash2(gl_FragCoord.xy + 3.0) - 0.5) / 255.0, 1.0);
}
