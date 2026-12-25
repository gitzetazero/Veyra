#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
// The whole parts say which shape it is and what moment it is in; see `Glow`.
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out vec2 place;
layout(location = 1) out vec4 tint;
layout(location = 2) out float clear;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    place = UV0;
    tint = Color;
    #ifdef FLAT
    clear = 1.0;
    #else
    clear = 1.0 - total_fog_value(fog_spherical_distance(Position), fog_cylindrical_distance(Position), FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    #endif
}
