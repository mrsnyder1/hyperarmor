#version 460
#extension GL_GOOGLE_include_directive : require

#include "common/shared.hpp"
#include "core/bindings.glsl"

// Hypercar: thin-lens depth of field with centre autofocus, plus a soft highlight glow.
// Blur grows with |1/focus - 1/depth|, so it is subtle while walking up and strong in close-ups.

#ifndef CAR_DOF_STRENGTH
#    define CAR_DOF_STRENGTH 1.0
#endif
#ifndef CAR_GLOW_STRENGTH
#    define CAR_GLOW_STRENGTH 1.0
#endif

#ifndef ARMOR_STARS
#    define ARMOR_STARS 1.0
#endif

#ifndef WORLD_LOOK
#    define WORLD_LOOK 1.0
#endif

layout(set = 1, binding = 0) uniform WorldUniform {
    WorldUBO worldUBO;
};
layout(set = 3, binding = 1) uniform sampler2D depthTexture;
layout(set = 4, binding = ADV_POST_SCENE_COLOR_BINDING) uniform sampler2D sceneTexture;

layout(location = 0) out vec4 outColor;

const float GOLDEN_ANGLE = 2.39996323;
const float APERTURE = 0.012;      // blur radius, as a fraction of image height, per dioptre of defocus
const float MAX_RADIUS = 0.011;    // largest blur radius, same unit
const float HAND_DEPTH = 0.75;     // the held item stays readable instead of melting into the lens
const int BLUR_TAPS = 64;
const int GLOW_TAPS = 40;

float sceneDepth(vec2 uv) {
    float depth = texture(depthTexture, uv).r;
    return depth > 0.0 ? min(depth, 4096.0) : 4096.0;
}

vec3 sceneColor(vec2 uv) {
    vec3 c = texture(sceneTexture, uv).rgb;
    return c * c; // approximate linear light so that bright points bloom into discs
}

float focusDistance() {
    float sum = 0.0;
    for (int y = -2; y <= 2; ++y) {
        for (int x = -2; x <= 2; ++x) { sum += 1.0 / max(sceneDepth(vec2(0.5) + vec2(x, y) * 0.006), HAND_DEPTH); }
    }
    return 25.0 / sum;
}

float blurRadius(float depth, float focus) {
    if (depth < HAND_DEPTH) { return 0.0; }
    float radius = APERTURE * CAR_DOF_STRENGTH * abs(1.0 / focus - 1.0 / depth);
    return min(max(radius - 0.0006, 0.0), MAX_RADIUS * max(CAR_DOF_STRENGTH, 1.0));
}

void main() {
    vec2 size = vec2(textureSize(sceneTexture, 0));
    vec2 uv = gl_FragCoord.xy / size;
    vec2 toUv = vec2(size.y / size.x, 1.0);
    vec3 sharp = sceneColor(uv);
    vec3 color = sharp;
    float rotation = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) * 6.2831853;

    // The mod flags this otherwise unused field while the player sits in a car. From the seats everything stays sharp:
    // the centre of the view often rests on the dashboard, which would put the whole road out of focus.
    bool isInCar = (worldUBO.fogType & 0x10000u) != 0u;
    if (CAR_DOF_STRENGTH > 0.0 && !isInCar) {
        float focus = focusDistance();
        float centerDepth = sceneDepth(uv);
        float centerRadius = blurRadius(centerDepth, focus);
        float searchRadius = MAX_RADIUS * max(CAR_DOF_STRENGTH, 1.0);
        vec3 sum = sharp;
        float weight = 1.0;
        for (int i = 0; i < BLUR_TAPS; ++i) {
            float r = sqrt((float(i) + 0.5) / float(BLUR_TAPS)) * searchRadius;
            float a = float(i) * GOLDEN_ANGLE + rotation * 0.15;
            vec2 tapUv = uv + vec2(cos(a), sin(a)) * r * toUv;
            float tapDepth = sceneDepth(tapUv);
            float tapRadius = blurRadius(tapDepth, focus);
            // Background blur must not bleed over sharper surfaces in front of it.
            if (tapDepth > centerDepth) { tapRadius = min(tapRadius, centerRadius * 1.5); }
            float w = smoothstep(r - 0.0008, r + 0.0008, tapRadius);
            sum += mix(sum / weight, sceneColor(tapUv), w);
            weight += 1.0;
        }
        color = sum / weight;
    }

    if (CAR_GLOW_STRENGTH > 0.0) {
        vec3 glow = vec3(0.0);
        float total = 0.0;
        for (int i = 0; i < GLOW_TAPS; ++i) {
            float t = (float(i) + 0.5) / float(GLOW_TAPS);
            float a = float(i) * GOLDEN_ANGLE + rotation;
            vec3 c = sceneColor(uv + vec2(cos(a), sin(a)) * t * 0.06 * toUv);
            float w = exp(-4.0 * t);
            glow += c * smoothstep(0.80, 1.0, max(c.r, max(c.g, c.b))) * w;
            total += w;
        }
        color += glow / total * 0.22 * CAR_GLOW_STRENGTH;
    }

    // Hyperarmor: a small, blown-out point with darkness around it throws a star. Skies, lamps and snow are too large to count.
    if (ARMOR_STARS > 0.0) {
        vec3 stars = vec3(0.0);
        for (int ray = 0; ray < 6; ++ray) {
            float a = (float(ray) + 0.5) * 1.0471976 + 0.12;
            vec2 way = vec2(cos(a), sin(a));
            for (int i = 1; i <= 20; ++i) {
                float t = (float(i) - 0.5 + 0.5 * rotation * 0.159) / 20.0, r = t * t * 0.080;
                vec2 at = uv + way * r * toUv;
                vec3 c = textureLod(sceneTexture, at, 0.0).rgb;
                float hot = smoothstep(0.745, 0.80, min(c.r, min(c.g, c.b)));      // the tone mapper ends near 0.85
                if (hot <= 0.0) { continue; }
                float around = 0.0;     // the brightest of eight neighbours: a line or an edge has one as bright as itself
                for (int k = 0; k < 8; ++k) {
                    float b = float(k) * 0.7853982 + 0.2;
                    around = max(around, dot(textureLod(sceneTexture, at + vec2(cos(b), sin(b)) * 0.0085 * toUv, 0.0).rgb, vec3(0.333)));
                }
                stars += c * hot * (1.0 - smoothstep(0.42, 0.66, around)) * exp(-2.6 * t) * (1.0 - t);
            }
        }
        color += stars * 0.80 * ARMOR_STARS;
    }

    // WORLD_LOOK: gentle contrast and extra colour in muted areas. Neutral paint stays neutral.
    vec3 display = sqrt(clamp(color, vec3(0.0), vec3(1.0)));
    vec3 graded = mix(display, display * display * (3.0 - 2.0 * display), 0.22);
    float gradedLuminance = dot(graded, vec3(0.2126, 0.7152, 0.0722));
    float saturation = max(graded.r, max(graded.g, graded.b)) - min(graded.r, min(graded.g, graded.b));
    graded = mix(vec3(gradedLuminance), graded, 1.0 + 0.28 * (1.0 - saturation));
    display = mix(display, clamp(graded, vec3(0.0), vec3(1.0)), float(WORLD_LOOK));
    color = display * display;

    outColor = vec4(sqrt(clamp(color, vec3(0.0), vec3(1.0))), 1.0);
}
