#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>
#include <veyra:night.glsl>

// Light over a body: how high each point is, how it faces and its place in the skin say what it looks like.

uniform sampler2D Sampler0;

layout(location = 0) in vec2 skin;
layout(location = 1) in vec4 tint;
layout(location = 2) in vec3 tint2;
layout(location = 3) in vec3 way;
layout(location = 4) in vec3 side;
layout(location = 5) in vec3 more;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

const float LAP = 6.2831853;

vec4 calculateFinalColor(vec4 color) {
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif
    return color;
}

float line(float d, float wide) {
    float edge = max(fwidth(d), 0.0005);
    return smoothstep(wide + edge, wide - edge, abs(d));
}

void main() {
    float high = more.x, moment = more.y;
    float t = moment * LAP;
    float faces = abs(dot(normalize(side), normalize(way)));
    float rim = pow(1.0 - faces, 1.6);
    vec3 color = mix(tint2, tint.rgb, clamp(high / 1.9, 0.0, 1.0));
    float light = 0.0;
#if STYLE != 5
    if (texture(Sampler0, skin / 64.0).a < 0.1) {
        discard;
    }
#endif
#if STYLE == 0
    // Thin lines that climb, and a wider one that goes over all of it.
    float lines = 0.5 + 0.5 * sin((high * 34.0 - moment * 48.0) * LAP);
    float band = fract(high * 0.42 - moment * 6.0);
    light = 0.20 + 0.34 * lines * lines + 0.95 * pow(band, 14.0) + 0.75 * rim;
    light *= 0.92 + 0.08 * sin(t * 160.0);
#elif STYLE == 1
    // A piece of night: it does not move with the body, as if the body were a hole.
    vec3 d = normalize(way);
    vec2 sky = vec2(atan(d.x, d.z) * 3.2, d.y * 4.2 + high * 0.55);
    float cloud = noise(sky * 1.6 + vec2(sin(t), cos(t)) * 0.35);
    cloud = 0.6 * cloud + 0.4 * noise(sky * 3.7 - vec2(cos(t), sin(t)) * 0.45);
    color = mix(tint2, tint.rgb, smoothstep(0.25, 0.75, cloud));
    light = 0.16 + 0.95 * smoothstep(0.30, 0.85, cloud) + 0.45 * rim;
    vec2 cell = sky * 15.0, at = fract(cell) - 0.5;
    float star = hash2(floor(cell) + 40.0);
    float twinkle = 0.55 + 0.45 * sin(t * floor(6.0 + 20.0 * star) + star * 90.0);
    float shine_ = step(0.86, star) * smoothstep(0.20, 0.02, length(at)) * twinkle;
    light += 1.5 * shine_;
    color = mix(color, vec3(1.0), shine_);
#elif STYLE == 2
    // Tongues that go up. Two pieces of noise at once, so that the lap has no end.
    vec2 p = vec2(skin.x * 0.42 + side.x * 3.0, high * 5.5);
    float go = moment * 40.0;
    float f = fract(go * 0.25);
    float one = noise(p - vec2(0.0, f * 8.0)) , two = noise(p + 31.0 - vec2(0.0, (f - 1.0) * 8.0));
    float n = mix(one, two, f);
    n = 0.62 * n + 0.38 * noise(vec2(p.x * 2.3 + sin(t * 8.0), p.y * 1.7 - 8.0 * mix(f, f, 0.0)));
    float heat = smoothstep(0.32, 0.86, n);
    color = mix(tint2, tint.rgb, heat);
    light = 1.25 * heat + 0.5 * rim + 0.10;
#elif STYLE == 3
    // Glass: bright where it turns away, with a gleam that crosses it.
    float gleam = fract(high * 0.50 + (skin.x + skin.y) * 0.010 - moment * 5.0);
    light = 0.12 + 1.25 * pow(1.0 - faces, 1.1) + 1.0 * smoothstep(0.90, 0.97, gleam) * smoothstep(1.0, 0.98, gleam);
    light += 0.35 * smoothstep(0.80, 0.86, gleam) * smoothstep(0.89, 0.87, gleam);
    vec2 q = abs(fract(skin / 4.0) - 0.5);
    light += 0.22 * smoothstep(0.44, 0.5, max(q.x, q.y));
#elif STYLE == 4
    // Lines on the pixels of the skin, with light running along them.
    vec2 cell = floor(skin * 0.5), at = fract(skin * 0.5) - 0.5;
    float lit = 0.0;
    for (int i = 0; i < 4; i++) {
        vec2 out_ = i == 0 ? vec2(1, 0) : i == 1 ? vec2(0, 1) : i == 2 ? vec2(-1, 0) : vec2(0, -1);
        vec2 edge = cell + max(out_, vec2(0.0));
        float on = step(0.52, hash2(edge * vec2(1.7, 3.1) + abs(out_.x) * 57.0));
        float along = clamp(dot(at, out_), 0.0, 0.5);
        lit = max(lit, on * line(length(at - out_ * along), 0.10));
    }
    float pulse = pow(0.5 + 0.5 * sin(high * 5.0 - t * 14.0 + 3.0 * hash2(floor(cell / 3.0))), 4.0);
    light = lit * (0.42 + 1.2 * pulse) + 0.40 * rim + 0.05;
#elif STYLE == 5
    // The air around the body: only what is behind it, so that the body covers all but its edge.
    if (gl_FrontFacing) {
        discard;
    }
    vec2 p = vec2(skin.x * 0.35 + side.x * 4.0, high * 3.2);
    float f = fract(moment * 9.0);
    float n = mix(noise(p - vec2(0.0, f * 6.0)), noise(p + 17.0 - vec2(0.0, (f - 1.0) * 6.0)), f);
    light = 0.35 + 0.95 * n;
#else
    // The skin itself, in one colour.
    vec3 paint = texture(Sampler0, skin / 64.0).rgb;
    light = 0.28 + 0.75 * dot(paint, vec3(0.30, 0.59, 0.11)) + 0.12 * rim;
#endif
    light *= tint.a * more.z;
    if (light <= 0.004) {
        discard;
    }
    vec3 bright = mix(color, vec3(1.0), clamp(light - 0.9, 0.0, 1.0) * 0.6);
    vec4 all = vec4(bright, min(light, 1.0)) * ColorModulator;
    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, all.a);
    #else
    fragColor = calculateFinalColor(all);
    #endif
}
