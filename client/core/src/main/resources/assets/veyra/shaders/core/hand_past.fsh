#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <veyra:lens.glsl>

// Remembers where the hands have been. Each colour of the picture keeps one thing: the past of the hands, their fire,
// the past of the blade while it swings, and where they are now.

uniform sampler2D Sampler0; // only the hands have a depth here
uniform sampler2D Sampler1; // what was remembered

layout(location = 0) in vec2 at;
layout(location = 1) flat in mat4 back;

layout(location = 0) out vec4 fragColor;

// How recent the way of the blade is here, if it went by between the last picture and this one, and how far from the hand.
vec2 swept(vec2 p, vec2 a, vec2 b, vec2 c, vec3 when, vec3 far) {
    vec2 u = b - a, v = c - a, w = p - a;
    float area = u.x * v.y - u.y * v.x;
    if (abs(area) < 1e-7) {
        return vec2(-1.0);
    }
    vec3 k = vec3(0.0, w.x * v.y - w.y * v.x, u.x * w.y - u.y * w.x) / area;
    k.x = 1.0 - k.y - k.z;
    return min(k.x, min(k.y, k.z)) < 0.0 ? vec2(-1.0) : vec2(dot(k, when), dot(k, far));
}

// 2 = where the blade was, from the hand to its end; 3 = where it is now.
//
// TextureMat: 0 = how much is left of the past, of the fire and of the blade, whether it swings; 1 = seconds, step
void main() {
    vec4 left = TextureMat[0];
    float t = TextureMat[1].x, passed = TextureMat[1].y;
    float hand = 0.0;
    vec2 one = 0.5 / ScreenSize;
    for (int i = 0; i < 4; i++) {
        hand += textureLod(Sampler0, at + one * (vec2(i & 1, i >> 1) * 2.0 - 1.0), 0.0).r > 0.0 ? 0.25 : 0.0;
    }
    vec2 p = at * vec2(ScreenSize.x / ScreenSize.y, 1.0);
    // Fire goes up, and more or less to the sides.
    float wind = cloud(p * 13.0 - vec2(0.0, t * 2.6)) - 0.5 + 0.5 * (cloud(p * 31.0 - vec2(5.0, t * 4.4)) - 0.5);
    vec2 from = at - vec2(wind * 0.22 * ScreenSize.y / ScreenSize.x, 0.30 + 0.16 * cloud(p * 8.0 + t)) * passed;
    vec4 old = texelFetch(Sampler1, ivec2(gl_FragCoord.xy), 0);
    float fire = textureLod(Sampler1, from, 0.0).g;
    fire *= left.y * (0.965 + 0.05 * cloud(p * 22.0 - vec2(0.0, t * 3.0)));
    vec2 way_ = max(swept(at, TextureMat[2].xy, TextureMat[2].zw, TextureMat[3].zw, vec3(0.0, 0.0, 1.0), vec3(0.0, 1.0, 1.0)),
        swept(at, TextureMat[2].xy, TextureMat[3].zw, TextureMat[3].xy, vec3(0.0, 1.0, 1.0), vec3(0.0, 1.0, 0.0)));
    float way = way_.x < 0.0 ? 0.0 : left.w * smoothstep(0.15, 0.95, way_.y);
    float went = max(way_.x, 0.0);
    const float least = 1.0 / 255.0;
    fragColor = vec4(
        max(hand, old.r * left.x - least),
        max(max(hand * 0.92, way * way * mix(left.y, 1.0, went) * 0.7), fire - least),
        max(way * mix(left.z, 1.0, went), old.b * left.z - least),
        hand);
}
