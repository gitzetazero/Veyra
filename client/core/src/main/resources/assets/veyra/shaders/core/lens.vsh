#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:fullscreen_triangle.glsl>

// Covers the whole picture, for what VEYRA does to all of it at once.

layout(location = 0) out vec2 at;
layout(location = 1) flat out mat4 back;

void main() {
    vec2 position = fullscreen_triangle_position();
    #ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    gl_Position = vec4(position, 0.0, 1.0);
    #else
    gl_Position = vec4(position, -1.0, 1.0);
    #endif
    at = position * 0.5 + 0.5;
    back = inverse(ProjMat * ModelViewMat);
}
