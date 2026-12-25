#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <veyra:lens.glsl>

// The colours of the whole picture, as a film would have them.

uniform sampler2D Sampler0; // the picture

layout(location = 0) in vec2 at;
layout(location = 1) flat in mat4 back;

layout(location = 0) out vec4 fragColor;

// TextureMat: 0 = style, strength, dark edges, seconds; 1 = bloom
float grey(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

vec3 vivid(vec3 c, float much) { return max(mix(vec3(grey(c)), c, much), 0.0); }

vec3 bent(vec3 c, float much) { return mix(c, c * c * (3.0 - 2.0 * c), much); }

void main() {
    vec3 c = texelFetch(Sampler0, ivec2(gl_FragCoord.xy), 0).rgb;
    float much = TextureMat[0].y, t = TextureMat[0].w;
    if (TextureMat[1].x > 0.0) {
        vec3 light = vec3(0.0);
        vec2 one = vec2(ScreenSize.y / ScreenSize.x, 1.0);
        float turn = 6.2831853 * grain(gl_FragCoord.xy);
        for (int i = 0; i < 20; i++) {
            float r = (float(i) + 0.5) / 20.0, k = float(i) * 2.3999632 + turn;
            vec3 l = textureLod(Sampler0, clamp(at + vec2(cos(k), sin(k)) * r * r * 0.055 * one, 0.001, 0.999), 0.0).rgb;
            light += l * smoothstep(0.55, 1.0, max(l.r, max(l.g, l.b))) * (1.0 - r);
        }
        light *= TextureMat[1].x * 0.16;
        c = 1.0 - (1.0 - c) * (1.0 - clamp(light, 0.0, 1.0));
    }
    vec3 g = c;
    switch (int(TextureMat[0].x + 0.5)) {
        case 0: g = bent(vivid(c, 1.38), 0.32); break;
        case 1: g = bent(vivid(c, 1.08) * vec3(1.10, 1.00, 0.84) + vec3(0.020, 0.008, 0.0), 0.22); break;
        case 2: g = bent(vivid(c, 0.95) * vec3(0.86, 0.99, 1.13) + vec3(0.0, 0.006, 0.022), 0.22); break;
        case 3: {
            // Shadows towards blue green and lights towards orange.
            float l = grey(c);
            g = bent(vivid(c, 1.05), 0.42) + mix(vec3(-0.022, 0.014, 0.040), vec3(0.055, 0.016, -0.040), smoothstep(0.12, 0.75, l));
            break;
        }
        case 4: g = vec3(bent(vec3(grey(c)), 0.75).r) * vec3(1.0, 0.995, 0.98); break;
        case 5: {
            vec3 p = c * 0.86 + 0.085;
            g = vivid(p, 0.80) * vec3(1.05, 1.0, 0.93);
            g += (grain(gl_FragCoord.xy + floor(t * 18.0) * 7.0) - 0.5) * 0.045;
            break;
        }
        default: g = vivid(mix(c, sqrt(max(c, 0.0)), 0.30), 1.12) * vec3(1.03, 0.97, 1.05); break;
    }
    c = mix(c, g, much);
    vec2 p = at * 2.0 - 1.0;
    c *= 1.0 - TextureMat[0].z * 0.75 * smoothstep(0.35, 1.75, dot(p, p));
    fragColor = vec4(clamp(c, 0.0, 1.0) + (grain(gl_FragCoord.xy) - 0.5) / 255.0, 1.0);
}
