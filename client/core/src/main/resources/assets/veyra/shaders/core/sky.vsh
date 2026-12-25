#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#ifndef FLAT
#include <minecraft:fullscreen_triangle.glsl>
#endif

#ifdef FLAT
// A picture of the sky on a screen. `Position.z` is the time; `UV0` has the kind of sky with the corner, and one colour.
layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
#endif

layout(location = 0) out vec3 towards;
layout(location = 1) flat out vec4 near;
layout(location = 2) flat out vec4 far;
layout(location = 3) flat out vec2 which;

void main() {
    #ifdef FLAT
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    int coded = int(UV0.x + 0.5);
    int corner = coded & 3;
    int color = int(UV0.y + 0.5);
    float x = corner == 0 || corner == 1 ? -1.0 : 1.0;
    float y = corner == 0 || corner == 3 ? 1.0 : 0.0;
    towards = vec3(x * 0.95, 0.08 + 0.85 * y, 1.0);
    near = vec4(Color.rgb, Position.z);
    far = vec4(vec3((color >> 16) & 255, (color >> 8) & 255, color & 255) / 255.0, Color.a * 2.0);
    which = vec2(coded >> 2, 0.0);
    #else
    vec2 position = fullscreen_triangle_position();
    gl_Position = vec4(position, 1.0, 1.0);
    mat4 back = inverse(ProjMat);
    vec4 end = back * vec4(position, 0.0, 1.0);
    vec4 start = back * vec4(position, 1.0, 1.0);
    vec3 seen = end.xyz / end.w - start.xyz / start.w;
    // The view only turns, so going back is reading it the other way.
    towards = transpose(mat3(ModelViewMat)) * seen;
    near = TextureMat[0];
    far = TextureMat[1];
    which = TextureMat[2].xy;
    #endif
}
