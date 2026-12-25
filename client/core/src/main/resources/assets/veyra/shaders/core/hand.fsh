#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <veyra:lens.glsl>

// Light on the player's hands and on what they hold.

uniform sampler2D Sampler0; // only the hands have a depth here
uniform sampler2D Sampler1; // what is remembered of them, see `hand_past`

layout(location = 0) in vec2 at;
layout(location = 1) flat in mat4 back;

layout(location = 0) out vec4 fragColor;

// TextureMat, one column for each: the light, the fire, the past and the blade. Each has two colours, packed, and how
// strong it is. The last number of the first is the style and of the second the seconds.
vec3 color(float packed) {
    int c = int(packed + 0.5);
    return vec3((c >> 16) & 255, (c >> 8) & 255, c & 255) / 255.0;
}

void main() {
    float hand = texelFetch(Sampler0, ivec2(gl_FragCoord.xy), 0).r > 0.0 ? 1.0 : 0.0;
    vec4 past = textureLod(Sampler1, at, 0.0);
    float t = TextureMat[1].w;
    vec2 p = at * vec2(ScreenSize.x / ScreenSize.y, 1.0);
    vec3 sum = vec3(0.0);
    float solid = 0.0;
    if (TextureMat[2].z > 0.0 && hand < 0.5) {
        float k = past.r;
        sum += mix(color(TextureMat[2].y), color(TextureMat[2].x), k) * k * k * 0.85 * TextureMat[2].z;
        solid = max(solid, 0.45 * k * min(TextureMat[2].z, 1.0));
    }
    if (TextureMat[3].z > 0.0 && hand < 0.5) {
        float k = past.b;
        vec3 a = color(TextureMat[3].x), b = color(TextureMat[3].y);
        float dust = billow(p * 7.0 + vec2(t * 0.15, -t * 0.1));
        vec2 cell = floor(p * 70.0);
        float star = step(0.93, grain(cell)) * smoothstep(0.42, 0.05, length(fract(p * 70.0) - 0.5)) * (0.5 + 0.5 * sin(t * 6.0 + 50.0 * grain(cell + 4.0)));
        vec3 c = mix(b * 0.7, a, dust) * (0.45 + 0.9 * dust) + star * 1.3;
        float rim = smoothstep(0.02, 0.10, k) * smoothstep(0.30, 0.10, k);
        sum += (c * smoothstep(0.03, 0.45, k) + a * rim * 0.8) * TextureMat[3].z;
        solid = max(solid, 0.60 * smoothstep(0.0, 0.5, k) * min(TextureMat[3].z, 1.0));
    }
    if (TextureMat[1].z > 0.0) {
        float k = past.g * (1.0 - 0.72 * hand);
        vec3 a = color(TextureMat[1].x), b = color(TextureMat[1].y);
        vec3 c = mix(b * 0.8, a, smoothstep(0.15, 0.70, k));
        c = mix(c, vec3(1.0), 0.55 * smoothstep(0.72, 0.98, k) * (1.0 - hand));
        sum += c * smoothstep(0.10, 0.55, k) * TextureMat[1].z;
        solid = max(solid, 0.80 * smoothstep(0.08, 0.55, k) * min(TextureMat[1].z, 1.0));
    }
    if (TextureMat[0].z > 0.0) {
        int style = int(TextureMat[0].w + 0.5);
        vec3 a = color(TextureMat[0].x), b = color(TextureMat[0].y);
        vec3 c = mix(a, b, 0.5 + 0.5 * sin(p.x * 5.0 - p.y * 7.0 + t * 1.6));
        float near = 0.0, line = 0.0;
        vec2 one = 1.0 / vec2(ScreenSize.x / ScreenSize.y, 1.0);
        for (int i = 0; i < 16; i++) {
            float k = float(i) * 2.3999632, r = sqrt((float(i) + 0.5) / 16.0);
            near += textureLod(Sampler1, at + vec2(cos(k), sin(k)) * r * 0.040 * one, 0.0).a * (1.2 - r);
        }
        near /= 16.0 * 0.55;
        for (int i = 0; i < 8; i++) {
            float k = float(i) * 0.7853982;
            line = max(line, textureLod(Sampler0, at + vec2(cos(k), sin(k)) * 0.0032 * one, 0.0).r > 0.0 ? 1.0 : 0.0);
        }
        float much = TextureMat[0].z;
        if (hand < 0.5) {
            sum += c * (0.95 * pow(near, 1.25) + 0.95 * line) * much;
            solid = max(solid, min(0.55 * near + 0.6 * line, 1.0) * min(much, 1.0));
        } else if (style == 1) {
            // A solid colour with bands of light that go by.
            float band = pow(0.5 + 0.5 * sin(p.x * 26.0 + p.y * 20.0 - t * 4.0), 6.0);
            sum += (c * (0.55 + 0.35 * band) + band * 0.12) * min(much, 1.2);
            solid = 0.80 * min(much, 1.0);
        } else if (style == 2) {
            // Like glass: the edges have light and the inside almost none.
            float inside = clamp(near, 0.0, 1.0);
            sum += c * (0.10 + 1.1 * pow(1.0 - inside, 1.5)) * much + 0.10 * c * pow(0.5 + 0.5 * sin((p.x + p.y) * 30.0 - t * 2.0), 8.0);
            solid = 0.55 * min(much, 1.0);
        }
    }
    // What is solid hides the hand and the rest only adds light.
    fragColor = vec4(min(sum, vec3(1.0)), solid);
}
