#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <veyra:lens.glsl>

// Waves, reflections and light on the water that the game has already drawn.

uniform sampler2D Sampler0; // how far everything is
uniform sampler2D Sampler1; // the picture

layout(location = 0) in vec2 at;
layout(location = 1) flat in mat4 back;

layout(location = 0) out vec4 fragColor;

// TextureMat: 0 = colour, seconds; 1 = colour, waves; 2 = light of the sky, how much of a mirror; 3 = towards the sun

vec2 slope(vec2 p, float t) {
    vec2 s = vec2(0.0);
    float big = 1.0, wide = 0.55;
    for (int i = 0; i < 4; i++) {
        float turn = float(i) * 1.9 + 0.4;
        vec2 dir = vec2(cos(turn), sin(turn));
        float w = dot(p, dir) * wide * 2.6 + t * (0.9 + 0.35 * float(i)) + 2.5 * cloud(p * wide * 0.5 + float(i) * 7.0);
        s += dir * cos(w) * big;
        big *= 0.62;
        wide *= 1.9;
    }
    return s;
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    vec4 scene = texelFetch(Sampler1, pixel, 0);
    fragColor = scene;
    float depth = texelFetch(Sampler0, pixel, 0).r;
    if (depth <= 0.0) {
        return;
    }
    vec3 rel = away(back, at, depth);
    vec3 here = world(rel);
    // Still water is always at this height of its block, and nothing else is.
    float off = abs(fract(here.y) - 0.88889);
    float gone = hidden(rel);
    if (off > 0.004 + 0.0002 * length(rel) || rel.y > 0.0 || gone >= 1.0) {
        return;
    }
    vec3 n = facing(Sampler0, back, pixel, at, depth, rel);
    if (n.y < 0.98) {
        return;
    }
    float t = TextureMat[0].w, far = length(rel);
    vec3 look = rel / far, sky = TextureMat[2].rgb;
    vec2 lean = slope(here.xz, t) * 0.050 * TextureMat[1].w * smoothstep(120.0, 10.0, far);
    vec3 m = normalize(vec3(-lean.x, 1.0, -lean.y));
    float edge = 0.03 + 0.97 * pow(1.0 - max(dot(-look, m), 0.0), 5.0);
    vec4 seen = mirrored(Sampler0, Sampler1, rel, reflect(look, m), grain(gl_FragCoord.xy));
    vec3 above = mix(TextureMat[1].rgb, TextureMat[0].rgb, 0.4) * sky * 0.75;
    vec3 shine = mix(above, seen.rgb, seen.a);
    // What is under it, a little moved by the waves and with the colour of the water.
    vec2 moved = clamp(at + lean * 0.10, vec2(0.0), vec2(1.0));
    vec3 below = textureLod(Sampler1, moved, 0.0).rgb;
    below = mix(below, mix(TextureMat[0].rgb, TextureMat[1].rgb, 0.6) * sky * 0.55, 0.38);
    vec3 c = mix(below, shine, clamp(edge * 1.25 * TextureMat[2].w, 0.0, 0.95));
    vec3 sun = TextureMat[3].xyz;
    float spark = pow(max(dot(reflect(look, m), sun), 0.0), 380.0) + 0.16 * pow(max(dot(reflect(look, m), sun), 0.0), 40.0);
    c += spark * sky * 1.3 * step(0.02, sun.y);
    fragColor = vec4(mix(scene.rgb, c, 1.0 - gone), scene.a);
}
