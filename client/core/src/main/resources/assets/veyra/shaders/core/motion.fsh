#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <veyra:lens.glsl>

// Smears the world along the way that each point has gone on the screen. Nothing is kept from other pictures, so it
// never leaves ghosts behind.

uniform sampler2D Sampler0; // how far everything is
uniform sampler2D Sampler1; // the picture

layout(location = 0) in vec2 at;
layout(location = 1) flat in mat4 back;

layout(location = 0) out vec4 fragColor;

const int STEPS = 14;

void main() {
    float depth = texelFetch(Sampler0, ivec2(gl_FragCoord.xy), 0).r;
    vec2 now = at * 2.0 - 1.0;
    // TextureMat takes a point of the screen to where it was before.
    vec4 before = TextureMat * vec4(now, deep(max(depth, 1e-6)), 1.0);
    vec2 way = (now - before.xy / before.w) * 0.5 * ColorModulator.x;
    float far = length(way * ScreenSize);
    float most = 0.045 * ScreenSize.x;
    if (far < 0.75 || before.w <= 0.0) {
        fragColor = texelFetch(Sampler1, ivec2(gl_FragCoord.xy), 0);
        return;
    }
    way *= min(1.0, most / far);
    float shift = grain(gl_FragCoord.xy) - 0.5;
    vec3 sum = vec3(0.0);
    for (int i = 0; i < STEPS; i++) {
        float k = (float(i) + 0.5 + shift) / float(STEPS) - 0.5;
        sum += textureLod(Sampler1, clamp(at + way * k, vec2(0.001), vec2(0.999)), 0.0).rgb;
    }
    fragColor = vec4(sum / float(STEPS), 1.0);
}
