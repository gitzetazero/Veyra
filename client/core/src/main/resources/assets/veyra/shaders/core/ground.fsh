#version 330
// SPDX-License-Identifier: GPL-3.0-only
#extension GL_ARB_separate_shader_objects : require

#include <veyra:lens.glsl>

// What the ground is made of. It is painted over what the game has drawn, before creatures and things are.

uniform sampler2D Sampler0; // how far everything is
uniform sampler2D Sampler1; // the picture
uniform sampler2D Sampler2; // the height of what is under the open sky, see `Roofs`

layout(location = 0) in vec2 at;
layout(location = 1) flat in mat4 back;

layout(location = 0) out vec4 fragColor;

// TextureMat: 0 = colour, style; 1 = colour, amount; 2 = light of the sky, seconds; 3 = where the player is, size
const float SIDE = 256.0;

float roof(ivec2 block) {
    vec4 c = texelFetch(Sampler2, block & 255, 0);
    return floor(c.r * 255.0 + 0.5) * 256.0 + floor(c.g * 255.0 + 0.5) - 1024.0;
}

// How open to the sky a place is, with soft edges.
float open(vec3 p, float y) {
    vec2 q = p.xz - 0.5;
    ivec2 i = ivec2(floor(q));
    vec2 f = smoothstep(0.1, 0.9, fract(q));
    vec4 o = step(vec4(roof(i), roof(i + ivec2(1, 0)), roof(i + ivec2(0, 1)), roof(i + ivec2(1, 1))) - 1.02, vec4(y));
    return mix(mix(o.x, o.y, f.x), mix(o.z, o.w, f.x), f.y);
}

float veins(vec2 p) {
    vec2 g = floor(p), f = fract(p);
    float one = 9.0, two = 9.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 o = vec2(x, y);
            vec2 r = o + 0.15 + 0.7 * vec2(grain(g + o), grain(g + o + 57.0)) - f;
            float d = dot(r, r);
            if (d < one) { two = one; one = d; } else if (d < two) { two = d; }
        }
    }
    return sqrt(two) - sqrt(one);
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    vec4 scene = texelFetch(Sampler1, pixel, 0);
    fragColor = scene;
    float depth = texelFetch(Sampler0, pixel, 0).r;
    if (depth <= 0.0) {
        return;
    }
    vec3 rel = away(back, at, depth);
    float gone = hidden(rel);
    if (gone >= 1.0) {
        return;
    }
    vec3 n = facing(Sampler0, back, pixel, at, depth, rel);
    vec3 here = world(rel);
    float high = here.y + float(CameraBlockPos.y - (CameraBlockPos.y & 4095));
    int style = int(TextureMat[0].w + 0.5);
    float amount = TextureMat[1].w, t = TextureMat[2].w;
    vec3 a = TextureMat[0].rgb, b = TextureMat[1].rgb, sky = TextureMat[2].rgb;
    float up = smoothstep(0.80, 0.95, n.y);
    float covers;
    if (up > 0.0) {
        covers = up * open(here, high + 0.01);
    } else if (style == 0 && abs(n.y) < 0.2) {
        // Snow hangs a little over the edges of what it covers.
        vec3 inside = here - n * 0.5;
        float along = floor((here.x + here.z) * 16.0);
        float hang = (2.0 + 3.0 * grain(vec2(along, floor(high) + 3.0))) / 16.0 * amount;
        float top = roof(ivec2(floor(inside.xz)));
        covers = step(abs(top - ceil(high - 0.001)), 0.5) * step(1.0 - hang, fract(high - 0.001));
    } else {
        return;
    }
    if (covers <= 0.0) {
        return;
    }
    float far = length(rel);
    vec3 look = rel / far;
    vec3 light = max(sky, scene.rgb * 1.5);
    vec3 c;
    float strong = covers;
    if (style == 0) {
        vec2 p = here.xz;
        float drift = billow(p * 0.35 + vec2(0.0, high * 0.3));
        float fine = cloud(floor(p * 16.0) * 0.45);
        float patchy = smoothstep(1.05 - amount, 1.25 - amount, drift + 0.25);
        // The slope of the drifts, as if the light came from one side.
        float lean = billow(p * 0.35 + vec2(0.05, high * 0.3 + 0.03)) - drift;
        c = vec3(0.90, 0.945, 1.0) * (0.93 + 2.2 * lean + 0.07 * fine);
        float glint = step(0.9965, grain(floor(p * 16.0) + floor(look.xz * 24.0))) * smoothstep(28.0, 4.0, far);
        c = c * light + glint * light * 0.7;
        strong *= mix(patchy, 1.0, step(0.99, amount)) * 0.96;
    } else if (style == 1) {
        vec2 p = here.xz;
        float pool = smoothstep(0.62 - 0.35 * amount, 0.70 - 0.35 * amount, billow(p * 0.22 + 11.0));
        // Rings of drops that fall here and there.
        vec2 lean = vec2(0.0);
        for (int i = 0; i < 2; i++) {
            vec2 q = p * (1.3 + 0.7 * float(i)) + float(i) * 5.3;
            vec2 cell = floor(q);
            float born = grain(cell + float(i) * 31.0);
            float age = fract(t * 0.8 + born);
            vec2 to = fract(q) - 0.3 - 0.4 * vec2(born, grain(cell + 9.0));
            float d = length(to);
            lean += to / max(d, 0.01) * sin((d - age * 0.5) * 44.0) * smoothstep(0.10, 0.0, abs(d - age * 0.5)) * (1.0 - age) * smoothstep(24.0, 6.0, far);
        }
        vec3 m = normalize(vec3(lean.x * 0.07 * pool, 1.0, lean.y * 0.07 * pool) + vec3(cloud(p * 9.0) - 0.5, 0.0, cloud(p * 9.0 + 4.0) - 0.5) * 0.05 * (1.0 - pool));
        float edge = pow(1.0 - max(dot(-look, m), 0.0), 4.0);
        vec4 seen = mirrored(Sampler0, Sampler1, rel, reflect(look, m), grain(gl_FragCoord.xy + fract(t) * 61.0));
        vec3 shine = mix(sky * vec3(0.55, 0.68, 0.86), seen.rgb, seen.a);
        c = scene.rgb * mix(0.72, 0.42, pool) + shine * mix(0.05 + 0.40 * edge, 0.14 + 0.80 * edge, pool);
    } else if (style == 2) {
        vec2 p = floor(here.xz * 16.0) / 16.0;
        float sand = 0.55 + 0.45 * grain(p * 16.0) + 0.35 * billow(here.xz * 0.6);
        float edge = pow(1.0 - max(-look.y, 0.0), 3.0);
        c = (vec3(0.030, 0.031, 0.036) * sand + vec3(0.05, 0.06, 0.08) * edge * sand) * light * 1.6;
        c += step(0.997, grain(p * 16.0 + floor(look.xz * 20.0))) * light * 0.35 * smoothstep(30.0, 4.0, far);
        strong *= min(1.0, 0.45 + 0.55 * amount);
    } else {
        vec2 mid = here.xz - TextureMat[3].xy;
        float d = length(mid);
        float wave = pow(0.5 + 0.5 * sin(d * 0.55 - t * 2.2), 5.0);
        vec3 glow = mix(a, b, 0.5 + 0.5 * sin(d * 0.16 - t * 0.5));
        float lines;
        if (style == 3) {
            vec2 cell = abs(fract(here.xz) - 0.5);
            vec2 thin = fwidth(here.xz) + 0.004;
            vec2 near = smoothstep(vec2(0.5) - 0.022 - thin, vec2(0.5) - 0.022, cell);
            lines = max(near.x, near.y) + 0.30 * (exp(-(0.5 - cell.x) * 16.0) + exp(-(0.5 - cell.y) * 16.0));
            lines += 0.5 * step(0.93, grain(floor(here.xz))) * (0.5 + 0.5 * sin(t * 1.7 + 40.0 * grain(floor(here.xz) + 3.0)));
        } else {
            float gap = veins(here.xz * 0.62 + 0.10 * vec2(cloud(here.xz * 2.0), cloud(here.xz * 2.0 + 8.0)));
            lines = 1.25 * smoothstep(0.055, 0.012, gap) + 0.50 * exp(-gap * 11.0);
            lines *= 0.55 + 0.45 * cloud(here.xz * 0.8 + t * 0.35);
        }
        c = scene.rgb * 0.30 + glow * lines * (0.35 + 0.95 * wave) * amount;
        c += max(lines * wave - 0.7, 0.0) * 0.5;
        strong *= 0.95 * smoothstep(80.0, 40.0, d);
    }
    fragColor = vec4(mix(scene.rgb, c, strong * (1.0 - gone)), scene.a);
}
