#version 460
#extension GL_EXT_nonuniform_qualifier : enable
#extension GL_GOOGLE_include_directive : require

// Hypercar: wheel spray and bursting raindrops. Water in the air has no colour of its own; it scatters what is around it.
#include "common/shared.hpp"
#include "core/bindings.glsl"

layout(set = 0, binding = 0) uniform sampler2D textures[];

layout(set = 1, binding = 0) uniform WorldUniform {
    WorldUBO worldUBO;
};

layout(set = 4, binding = ADV_POST_SCENE_COLOR_BINDING) uniform sampler2D postSceneColorTexture;

layout(location = 0) in vec3 pos;
layout(location = 3) flat in uint useColorLayer;
layout(location = 4) in vec4 colorLayer;
layout(location = 5) flat in uint useTexture;
layout(location = 7) in vec2 textureUV;
layout(location = 10) flat in uint textureID;

layout(location = 0) out vec4 fragColor;

void main() {
    if (useTexture == 0u) { discard; }
    float alpha = texture(textures[nonuniformEXT(textureID)], textureUV).a * (useColorLayer > 0u ? colorLayer.a : 1.0);
    if (alpha < 0.004) { discard; }

    // Most of the light comes from the sky behind and above, some from close by (tail lamps, headlights).
    vec2 size = vec2(textureSize(postSceneColorTexture, 0)), at = gl_FragCoord.xy / size;
    vec3 near = vec3(0.0), sky = vec3(0.0);
    for (int i = 0; i < 8; ++i) {
        float angle = float(i) * 0.785398;
        vec2 ring = vec2(cos(angle) * size.y / size.x, sin(angle)) * 0.045;
        near += textureLod(postSceneColorTexture, clamp(at + ring, vec2(0.002), vec2(0.998)), 0.0).rgb;
        sky += textureLod(postSceneColorTexture, vec2((float(i) + 0.5) / 8.0, 0.06 + 0.05 * float(i & 1)), 0.0).rgb;
    }
    vec3 light = max(near / 8.0 * 1.15, mix(near / 8.0, sky / 8.0, 0.65));
    fragColor = vec4(clamp(light * 1.12 + 0.015, vec3(0.0), vec3(1.0)), clamp(alpha, 0.0, 1.0));

    float linearDepth = max(-(mat4(mat3(worldUBO.cameraEffectedViewMat)) * vec4(pos, 1.0)).z, 0.0);
    gl_FragDepth = clamp(linearDepth / 1000.0, 0.0, 1.0);
}
