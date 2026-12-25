#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
// Where the feet are and how large a block is; the second colour and the moment. See `Shine`.
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

layout(location = 0) out vec2 skin;
layout(location = 1) out vec4 tint;
layout(location = 2) out vec3 tint2;
layout(location = 3) out vec3 way;
layout(location = 4) out vec3 side;
layout(location = 5) out vec3 more;

float small(int bits) {
    bits &= 0xFFFF;
    float sign = (bits & 0x8000) != 0 ? -1.0 : 1.0;
    int power = (bits >> 10) & 31;
    float part = float(bits & 1023) / 1024.0;
    return sign * (power == 0 ? part * exp2(-14.0) : (1.0 + part) * exp2(float(power - 15)));
}

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    skin = UV0 * 64.0;
    tint = Color;
    int packed = UV2.x & 0xFFFF;
    tint2 = vec3(float(packed >> 11), float((packed >> 5) & 63), float(packed & 31)) / vec3(31.0, 63.0, 31.0);
    float block = small(UV1.y);
    // In a menu a block takes many pixels and everything is seen from the front.
    bool menu = abs(block) > 4.0;
    way = menu ? vec3(0.0, 0.0, -1.0) : Position;
    side = Normal;
    float clear = menu ? 1.0 : 1.0 - total_fog_value(fog_spherical_distance(Position), fog_cylindrical_distance(Position), FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    more = vec3((Position.y - small(UV1.x)) / block, float(UV2.y & 4095) / 4096.0, clear);
}
