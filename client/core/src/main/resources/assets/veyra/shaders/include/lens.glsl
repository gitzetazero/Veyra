#ifndef VEYRA_LENS_GLSL
#define VEYRA_LENS_GLSL
// SPDX-License-Identifier: GPL-3.0-only

// From what is on the screen back to the world. The game keeps 1 for what touches the camera and 0 for the sky.

#include <minecraft:globals.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:fog.glsl>

float deep(float depth) {
    #ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    return depth;
    #else
    return depth * 2.0 - 1.0;
    #endif
}

float shallow(float z) {
    #ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    return z;
    #else
    return z * 0.5 + 0.5;
    #endif
}

// Where something is, counted from the camera.
vec3 away(mat4 back, vec2 uv, float depth) {
    vec4 p = back * vec4(uv * 2.0 - 1.0, deep(depth), 1.0);
    return p.xyz / p.w;
}

// The same place counted from a corner of the world that is near, so that numbers are never too big.
vec3 world(vec3 rel) {
    return rel - CameraOffset + vec3(CameraBlockPos & 4095);
}

float hidden(vec3 rel) {
    return total_fog_value(length(rel), fog_cylindrical_distance(rel), FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
}

// Which way a surface looks. Of its two neighbours at each side it takes the one that is on the same surface.
vec3 facing(sampler2D depths, mat4 back, ivec2 at, vec2 uv, float depth, vec3 here) {
    vec2 one = 1.0 / vec2(textureSize(depths, 0));
    float l = texelFetch(depths, at - ivec2(1, 0), 0).r, r = texelFetch(depths, at + ivec2(1, 0), 0).r;
    float d = texelFetch(depths, at - ivec2(0, 1), 0).r, u = texelFetch(depths, at + ivec2(0, 1), 0).r;
    vec3 x = abs(l - depth) < abs(r - depth) ? here - away(back, uv - vec2(one.x, 0.0), l) : away(back, uv + vec2(one.x, 0.0), r) - here;
    vec3 y = abs(d - depth) < abs(u - depth) ? here - away(back, uv - vec2(0.0, one.y), d) : away(back, uv + vec2(0.0, one.y), u) - here;
    vec3 n = cross(x, y);
    n = n / max(length(n), 1e-9);
    return dot(n, here) > 0.0 ? -n : n;
}

float grain(vec2 p) { vec3 q = fract(vec3(p.xyx) * 0.1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }

float cloud(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(grain(i), grain(i + vec2(1, 0)), f.x), mix(grain(i + vec2(0, 1)), grain(i + vec2(1, 1)), f.x), f.y);
}

float billow(vec2 p) { return 0.55 * cloud(p) + 0.30 * cloud(p * 2.1 + 7.0) + 0.15 * cloud(p * 4.3 + 19.0); }

// What a surface like a mirror shows from here: what the ray meets on the screen, or the sky where it goes out.
vec4 mirrored(sampler2D depths, sampler2D colors, vec3 from, vec3 dir, float jitter) {
    mat4 seen = ProjMat * ModelViewMat;
    float far = 0.35 + 0.02 * length(from);
    float at = far * (0.4 + jitter);
    vec2 last = vec2(0.5);
    for (int i = 0; i < 22; i++) {
        vec4 p = seen * vec4(from + dir * at, 1.0);
        if (p.w <= 0.0) {
            break;
        }
        vec3 q = p.xyz / p.w;
        vec2 uv = q.xy * 0.5 + 0.5;
        if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0)))) {
            break;
        }
        last = uv;
        float there = textureLod(depths, uv, 0.0).r;
        float mine = shallow(q.z);
        // Near things have bigger numbers. What is much nearer than the ray is only in front of it.
        if (there > mine && there < mine * (1.0 + 2.6 * far / max(p.w, 0.1)) + 1e-6) {
            vec2 edge = smoothstep(vec2(0.0), vec2(0.08), uv) * smoothstep(vec2(1.0), vec2(0.92), uv);
            return vec4(textureLod(colors, uv, 0.0).rgb, edge.x * edge.y);
        }
        far *= 1.26;
        at += far;
    }
    vec2 edge = smoothstep(vec2(0.0), vec2(0.10), last) * smoothstep(vec2(1.0), vec2(0.90), last);
    float sky = textureLod(depths, last, 0.0).r <= 0.0 ? 1.0 : 0.0;
    return vec4(textureLod(colors, last, 0.0).rgb, sky * edge.x);
}

#endif
