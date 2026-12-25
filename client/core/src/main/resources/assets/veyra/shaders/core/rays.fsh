#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <veyra:lens.glsl>

// Light that comes between things from the sun or the moon.

uniform sampler2D Sampler0; // how far everything is
uniform sampler2D Sampler1; // the picture

layout(location = 0) in vec2 at;
layout(location = 1) flat in mat4 back;

layout(location = 0) out vec4 fragColor;

// TextureMat: 0 = where the light is on the screen, how much it shows, strength; 1 = its colour
void main() {
    vec4 scene = texelFetch(Sampler1, ivec2(gl_FragCoord.xy), 0);
    vec2 sun = TextureMat[0].xy;
    vec2 wide = vec2(ScreenSize.x / ScreenSize.y, 1.0);
    vec2 way = (sun - at);
    float reach = min(1.0, 0.75 / max(length(way * wide), 0.001));
    float shift = grain(gl_FragCoord.xy);
    float sum = 0.0;
    for (int i = 0; i < 26; i++) {
        float k = (float(i) + shift) / 26.0 * reach;
        vec2 uv = at + way * k;
        if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0)))) {
            continue;
        }
        float open = textureLod(Sampler0, uv, 0.0).r <= 0.0 ? 1.0 : 0.0;
        float near = exp(-length((uv - sun) * wide) * 5.0);
        sum += open * near * (1.0 - 0.55 * k);
    }
    float glow = sum / 26.0 * TextureMat[0].z * TextureMat[0].w;
    vec3 light = TextureMat[1].rgb * glow * 1.9;
    // It adds light without ever burning what is already bright.
    fragColor = vec4(1.0 - (1.0 - scene.rgb) * (1.0 - clamp(light, 0.0, 0.9)), scene.a);
}
