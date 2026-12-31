#ifndef ADV_SCENE_MATERIALS_LABPBR_GLSL
#define ADV_SCENE_MATERIALS_LABPBR_GLSL

#include "util/color_space.glsl"
#include "util/alpha_mode.glsl"
#include "util/labpbr.glsl"
#include "util/sampling_helpers.glsl"

// Hyperplane meshes (marker 0xCA52 in glintTexture) cut windows out with alpha: read it bilinearly at full resolution so
// the edge stays smooth however the ray cone picks the mip level.
float carCutoutAlpha(sampler2D tex, vec2 uv) {
    ivec2 size = textureSize(tex, 0);
    vec2 p = uv * vec2(size) - 0.5;
    ivec2 i = ivec2(floor(p));
    vec2 f = p - floor(p);
    ivec2 i0 = ((i % size) + size) % size, i1 = ((i + 1) % size + size) % size;
    float a00 = texelFetch(tex, ivec2(i0.x, i0.y), 0).a, a10 = texelFetch(tex, ivec2(i1.x, i0.y), 0).a;
    float a01 = texelFetch(tex, ivec2(i0.x, i1.y), 0).a, a11 = texelFetch(tex, ivec2(i1.x, i1.y), 0).a;
    return mix(mix(a00, a10, f.x), mix(a01, a11, f.x), f.y);
}

float resolveLabPbrAlbedoAlpha(sampler2D tex, vec2 uv, vec2 atlasUvMin, vec2 atlasUvMax, float filteredAlpha) {
    ivec2 size = textureSize(tex, 0);
    if (size.x <= 0 || size.y <= 0) { return filteredAlpha; }

    vec2 clampedUv = clampAtlasTextureUv(uv, atlasUvMin, atlasUvMax, size);
    ivec2 texel = clamp(ivec2(floor(fract(clampedUv) * vec2(size))), ivec2(0), size - ivec2(1));
    float texelAlpha = texelFetch(tex, texel, 0).a;
    return texelAlpha >= 1.0 - (0.5 / 255.0) ? 1.0 : filteredAlpha;
}

vec4 sampleLabPbrAlbedo(sampler2D tex, vec2 uv, vec2 atlasUvMin, vec2 atlasUvMax, float lod, uint alphaMode) {
    vec4 albedo = sampleAtlasTexture(tex, uv, atlasUvMin, atlasUvMax, lod, false);
    albedo.a = resolveLabPbrAlbedoAlpha(tex, uv, atlasUvMin, atlasUvMax, albedo.a);
    return resolveSurfaceTextureColor(albedo, alphaMode);
}

vec4 sampleLabPbrSpecular(sampler2D tex, vec2 uv, vec2 atlasUvMin, vec2 atlasUvMax, float lod, uint samplingMode) {
    return samplePBRSpecularTexture(tex, uv, atlasUvMin, atlasUvMax, lod, samplingMode);
}

#endif
