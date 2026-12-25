#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <veyra:night.glsl>

// `Position.z` is the time, in seconds.
layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out vec2 place;
layout(location = 1) flat out vec3 moment;
layout(location = 2) out vec2 look;
layout(location = 3) out vec2 opening;
layout(location = 4) out vec3 edges;
layout(location = 5) out vec3 rays;
layout(location = 6) out vec3 shore;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    // From 0 to 1 whichever way the screen is seen: 1 is its top.
    place = vec2(gl_Position.x, gl_Position.y) * 0.5 + 0.5;
    moment = vec3(Position.z, ScreenSize.x / ScreenSize.y, 0.0);
    look = UV0;
    opening = Color.rg;
    float x = (place.x - 0.5) * moment.y + look.x * 0.02;
    shore = vec3(0);
    for (int i = 0; i < 3; i++) {
        vec2 lights = curtain(x, float(i), Position.z, true);
        edges[i] = lights.x;
        rays[i] = lights.y;
        shore += shine(0.36, float(i), lights);
    }
}
