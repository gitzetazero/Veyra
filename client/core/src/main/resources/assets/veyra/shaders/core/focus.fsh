#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <veyra:lens.glsl>

// Only what is as far as what the player looks at is sharp.

uniform sampler2D Sampler0; // how far everything is
uniform sampler2D Sampler1; // the picture

layout(location = 0) in vec2 at;
layout(location = 1) flat in mat4 back;

layout(location = 0) out vec4 fragColor;

// TextureMat: 0 = how far the sharp part is, strength
float blurred(vec2 uv) {
    float depth = textureLod(Sampler0, uv, 0.0).r;
    float far = depth <= 0.0 ? 400.0 : min(length(away(back, uv, depth)), 400.0);
    float sharp = TextureMat[0].x;
    float off = far > sharp ? (far - sharp) / (far + 5.0) : 0.5 * (sharp - far) / (sharp + 1.0);
    return clamp((off - 0.10) * 1.25, 0.0, 1.0) * TextureMat[0].y;
}

void main() {
    float own = blurred(at);
    vec2 most = vec2(ScreenSize.y / ScreenSize.x, 1.0) * 0.0125;
    vec3 middle = texelFetch(Sampler1, ivec2(gl_FragCoord.xy), 0).rgb;
    vec3 sum = middle;
    float all = 1.0;
    float turn = 6.2831853 * grain(gl_FragCoord.xy);
    for (int i = 0; i < 22; i++) {
        float r = sqrt((float(i) + 0.6) / 22.0);
        float k = float(i) * 2.3999632 + turn;
        vec2 uv = clamp(at + vec2(cos(k), sin(k)) * r * most * max(own, 0.02), vec2(0.001), vec2(0.999));
        float there = blurred(uv);
        // What is sharp does not leave its place.
        float counts = smoothstep(0.0, 0.25, min(own, there) + 0.001) ;
        vec3 c = textureLod(Sampler1, uv, 0.0).rgb;
        // Lights open like flowers.
        counts *= 1.0 + 2.2 * smoothstep(0.75, 1.0, max(c.r, max(c.g, c.b)));
        sum += c * counts;
        all += counts;
    }
    fragColor = vec4(mix(middle, sum / all, smoothstep(0.02, 0.12, own)), 1.0);
}
