#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>

// Every shape of light that VEYRA draws. They are worked out here, so that they are sharp from any distance and a
// single call draws them all.

layout(location = 0) in vec2 place;
layout(location = 1) in vec4 tint;
layout(location = 2) in float clear;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

const float TURN = 6.2831853;

float line(float distance, float width) {
    return smoothstep(width, 0.0, abs(distance));
}

// A thin bright line with a soft halo.
float neon(float distance, float width) {
    float away = abs(distance);
    float edge = max(fwidth(distance), 0.0005);
    return smoothstep(width + edge, width - edge, away) + 0.45 * exp(-max(away - width, 0.0) * 9.0 / (width + 0.06));
}

vec2 turned(vec2 p, float angle) {
    float c = cos(angle), s = sin(angle);
    return vec2(c * p.x - s * p.y, s * p.x + c * p.y);
}

float disc(vec2 p) {
    float d = length(p);
    return pow(max(1.0 - d, 0.0), 2.4) + 0.7 * smoothstep(0.22, 0.0, d);
}

float ring(vec2 p) {
    return neon(length(p) - 0.78, 0.045) * smoothstep(1.0, 0.9, length(p));
}

float sparkle(vec2 p) {
    vec2 a = abs(p);
    float arms = max(0.0, 1.0 - 9.0 * min(a.x, a.y) / max(1.0 - max(a.x, a.y), 0.02)) * (1.0 - max(a.x, a.y));
    return arms * 1.3 + 0.8 * pow(max(1.0 - length(p) * 1.6, 0.0), 3.0);
}

// Two circles with marks between them and a star inside that turns the other way.
float seal(vec2 p, float moment) {
    float d = length(p);
    float around = atan(p.y, p.x);
    float sum = neon(d - 0.88, 0.014) + 0.8 * neon(d - 0.68, 0.010);
    float mark = fract((around / TURN + moment) * 24.0) - 0.5;
    float wide = 0.12 + 0.26 * step(0.5, fract(floor((around / TURN + moment) * 24.0) * 0.382));
    sum += 0.75 * smoothstep(0.04, 0.0, abs(d - 0.78) - 0.045) * smoothstep(wide, wide - 0.10, abs(mark));
    vec2 q = turned(p, -moment * TURN);
    for (int i = 0; i < 2; i++) {
        // An equal triangle, twice.
        vec2 t = i == 0 ? q : -q;
        float side = max(t.y, max(dot(t, vec2(0.8660254, -0.5)), dot(t, vec2(-0.8660254, -0.5))));
        sum += 0.7 * neon(side - 0.34, 0.009) * step(d, 0.70);
    }
    sum += 0.5 * neon(d - 0.24, 0.008);
    return sum * smoothstep(1.0, 0.94, d);
}

// Waves that go out from the middle.
float ripple(vec2 p, float moment) {
    float d = length(p);
    float sum = 0.0;
    for (int i = 0; i < 3; i++) {
        float at = moment * 1.25 - float(i) * 0.17;
        if (at > 0.0) {
            sum += neon(d - 0.86 * min(at, 1.0), 0.012 + 0.02 * (1.0 - min(at, 1.0))) * (1.0 - 0.28 * float(i));
        }
    }
    return sum * smoothstep(1.0, 0.92, d);
}

// Folds that open like petals.
float bloom(vec2 p, float moment) {
    float d = length(p);
    float around = atan(p.y, p.x) + moment * 1.4;
    float petal = abs(fract(around / TURN * 6.0) - 0.5) * 2.0;
    float edge = 0.86 * mix(0.45, 1.0, pow(petal, 0.6));
    return neon(d - edge, 0.014) + 0.6 * neon(d - edge * 0.62, 0.010) + 0.35 * smoothstep(edge, 0.0, d) * smoothstep(0.1, 0.9, d);
}

// `x` goes along it and `y` across.
float ribbon(vec2 p) {
    float a = abs(p.y);
    return smoothstep(0.16, 0.10, a) * 0.95 + 0.55 * pow(max(1.0 - a, 0.0), 2.2);
}

// A feather that starts at `from` and points to `angle`: a soft inside, a bright edge and its line in the middle.
float feather(vec2 uv, vec2 from, float angle, float far, float wide) {
    vec2 q = turned(uv - from, -angle);
    float along = q.x / far;
    if (along <= 0.0 || along >= 1.0) {
        return 0.0;
    }
    // It bends a little, and is widest near its end.
    float off = abs(q.y + 0.07 * far * along * along);
    float width = wide * smoothstep(0.0, 0.25, along) * (0.72 + 0.28 * along) * sqrt(max(1.0 - pow(along, 7.0), 0.0));
    if (off > width * 1.2) {
        return 0.0;
    }
    float inside = smoothstep(width, width * 0.7, off);
    float rim = smoothstep(width * 0.62, width, off) * smoothstep(width * 1.2, width, off);
    float vein = smoothstep(0.0045, 0.0, off) * (1.0 - along);
    return (0.13 + 0.15 * along) * inside + 0.62 * rim * (0.35 + 0.65 * along) + 0.45 * vein;
}

// The arm goes up from the root and then outwards. The feathers hang from it, the longest ones at its end.
vec2 arm(float k) {
    vec2 a = vec2(0.02, 0.34), b = vec2(0.16, 0.93), c = vec2(0.52, 0.86);
    return mix(mix(a, b, k), mix(b, c, k), k);
}

float wing(vec2 uv, float moment) {
    float sum = 0.0;
    float sway = sin(moment * TURN);
    for (int i = 0; i < 12; i++) {
        float k = float(i) / 11.0;
        float angle = mix(-1.42, 0.10, pow(k, 1.25)) + 0.035 * sin(moment * TURN - k * 2.6);
        sum += feather(uv, arm(0.10 + 0.90 * k), angle, mix(0.27, 0.47, k) + 0.13 * sin(k * 3.1), 0.036);
    }
    // A second row, shorter, over the first one.
    for (int i = 0; i < 9; i++) {
        float k = float(i) / 8.0;
        float angle = mix(-1.25, 0.0, k) + 0.02 * sway;
        sum += 0.75 * feather(uv, arm(0.12 + 0.84 * k), angle, mix(0.13, 0.24, k), 0.030);
    }
    // The arm itself.
    float near = 9.0;
    vec2 last = arm(0.0);
    for (int i = 1; i <= 8; i++) {
        vec2 next = arm(float(i) / 8.0);
        vec2 side = next - last, to = uv - last;
        near = min(near, length(to - side * clamp(dot(to, side) / dot(side, side), 0.0, 1.0)));
        last = next;
    }
    sum += smoothstep(0.012, 0.004, near) + 0.35 * exp(-near * 42.0);
    vec2 edge = smoothstep(vec2(0.0), vec2(0.015), uv) * smoothstep(vec2(1.0), vec2(0.985), uv);
    return min(sum, 1.7) * edge.x * edge.y;
}

// The outline of a square, with light inside near its edges.
float pane(vec2 p) {
    float edge = 1.0 - max(abs(p.x), abs(p.y));
    float thin = max(fwidth(edge), 0.0005);
    return smoothstep(0.035 + thin, 0.035 - thin, edge) + 0.30 * exp(-edge * 7.0);
}

float beam(vec2 p) {
    float a = abs(p.x);
    return (smoothstep(0.35, 0.0, a) * 0.6 + pow(max(1.0 - a, 0.0), 2.0) * 0.6) * pow(1.0 - (p.y * 0.5 + 0.5), 1.6);
}

float flake(vec2 p) {
    float d = max(abs(p.x), abs(p.y));
    return smoothstep(0.42, 0.34, d) * 0.9 + 0.5 * pow(max(1.0 - length(p), 0.0), 2.0);
}

// Its head is at the end of `x` and it gets thinner and weaker behind.
float streak(vec2 p) {
    float along = p.x * 0.5 + 0.5;
    float a = abs(p.y) / max(pow(along, 0.8), 0.02);
    float body = pow(max(1.0 - a, 0.0), 2.0) * along * along;
    vec2 head = vec2((p.x - 0.90) * 7.0, p.y * 1.2);
    return 1.25 * body + 1.1 * pow(max(1.0 - length(head), 0.0), 1.5);
}

float hash(float n) { return fract(sin(n * 127.1) * 43758.5453); }

// A line that breaks at every step, with another way each moment.
float bolt(vec2 p, float moment) {
    float at = (p.x * 0.5 + 0.5) * 9.0;
    float k = floor(at), f = at - k, seed = floor(moment * 48.0) * 17.0;
    float held = min(at, 9.0 - at) > 0.0 ? 1.0 : 0.0;
    float one = k < 0.5 ? 0.0 : hash(k + seed) - 0.5;
    float two = k > 7.5 ? 0.0 : hash(k + 1.0 + seed) - 0.5;
    float off = abs(p.y - mix(one, two, f) * 1.3);
    return held * (1.2 * smoothstep(0.09, 0.02, off) + 0.45 * exp(-off * 8.0));
}

// Sharp lines on a grid that light up one after another.
float glyph(vec2 uv, float moment) {
    vec2 q = uv * 4.0;
    vec2 cell = floor(q), f = fract(q) - 0.5;
    float seed = floor(moment * 8.0) + 3.0;
    float sum = 0.0;
    for (int i = 0; i < 4; i++) {
        vec2 way = i == 0 ? vec2(1, 0) : i == 1 ? vec2(0, 1) : i == 2 ? vec2(-1, 0) : vec2(0, -1);
        vec2 edge = cell + max(way, vec2(0.0));
        float on = step(0.52, hash(edge.x * 7.0 + edge.y * 31.0 + abs(way.x) * 53.0 + seed * 3.0));
        vec2 out_ = cell + way;
        on *= out_.x < 0.0 || out_.y < 0.0 || out_.x > 3.0 || out_.y > 3.0 ? 0.0 : 1.0;
        float along = clamp(dot(f, way), 0.0, 0.5);
        float d = length(f - way * along);
        sum = max(sum, on * (smoothstep(0.075, 0.035, d) + 0.35 * exp(-d * 13.0)));
    }
    return sum * smoothstep(0.0, 0.12, fract(moment * 8.0)) * smoothstep(1.0, 0.8, fract(moment * 8.0));
}

// The sole of a boot.
float foot(vec2 p) {
    vec2 q = p * vec2(1.0, 1.0);
    float front = length((q - vec2(0.0, 0.28)) / vec2(0.40, 0.58));
    float heel = length((q + vec2(0.0, 0.62)) / vec2(0.31, 0.28));
    float d = min(front, heel);
    float bars = 0.55 + 0.45 * step(0.35, fract(p.y * 5.0));
    return smoothstep(1.0, 0.86, d) * bars * 0.8 + 0.35 * exp(-max(d - 1.0, 0.0) * 6.0) * smoothstep(1.0, 0.7, max(abs(p.x), abs(p.y)));
}

float flame(vec2 uv, float moment) {
    float y = uv.y;
    float sway = 0.10 * sin(y * 7.0 - moment * TURN * 3.0) * y + 0.05 * sin(y * 15.0 - moment * TURN * 5.0) * y;
    float wide = 0.42 * pow(1.0 - y, 0.75) * smoothstep(-0.12, 0.22, y);
    float off = abs(uv.x - 0.5 - sway);
    float body = smoothstep(wide, wide * 0.15, off);
    return body * (0.55 + 0.75 * (1.0 - y)) * smoothstep(1.0, 0.75, y);
}

float shape(int kind, vec2 uv, float moment) {
    vec2 p = uv * 2.0 - 1.0;
    switch (kind) {
        case 0: return disc(p);
        case 1: return ring(p);
        case 2: return sparkle(p);
        case 3: return ribbon(p);
        case 4: return wing(uv, moment);
        case 5: return seal(p, moment);
        case 6: return ripple(p, moment);
        case 7: return bloom(p, moment);
        case 8: return pane(p);
        case 9: return beam(p);
        case 10: return flake(p);
        case 12: return streak(p);
        case 13: return bolt(p, moment);
        case 14: return glyph(uv, moment);
        case 15: return foot(p);
        case 16: return flame(uv, moment);
        default: return 1.0;
    }
}

vec4 calculateFinalColor(vec4 color) {
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif
    return color;
}

void main() {
    vec2 whole = floor(place * 0.5);
    vec2 uv = place - whole * 2.0 - 0.5;
    float light = shape(int(whole.x), uv, whole.y / 1024.0) * tint.a * clear;
    if (light <= 0.003) {
        discard;
    }
    // The brightest parts go towards white.
    vec3 bright = mix(tint.rgb, vec3(1.0), clamp(light - 0.85, 0.0, 1.0) * 0.65);
    vec4 color = vec4(bright, min(light, 1.0)) * ColorModulator;
    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    #ifdef COVERS
    fragColor = vec4(color.rgb * color.a, 0.62 * color.a);
    #else
    fragColor = calculateFinalColor(color);
    #endif
    #endif
}
