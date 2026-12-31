// Hypercar: the little that the any-hit shaders need to know about car surfaces.
#ifndef HYPERCAR_CAR_WINDOW_GLSL
#define HYPERCAR_CAR_WINDOW_GLSL

#include "scene/materials/car_rain.glsl"

const uint CAR_MARKER = 0xCA520000u;
const uint CAR_PAINT = 1u;
const uint CAR_TRIM = 2u;
const uint CAR_GLASS = 3u;
const uint CAR_RIM = 4u;
const uint CAR_TIRE = 5u;
const uint CAR_PROJECTOR = 6u;
// Opaque from outside, but the driver's rear view passes through it, like the camera picture in the real truck.
const uint CAR_COVER = 7u;
// Hyperarmor: cut crystal, see crystal.glsl.
const uint CAR_CRYSTAL = 8u;
// Polished metal that shares the crystal's studio lights.
const uint CAR_BRIGHT = 9u;
// Burning red: eyes, stones and the line in the black sword. Its colour says how strongly.
const uint CAR_EMBER = 10u;
// Hyperarmor: polished stone under a thick clear polish.
const uint CAR_STONE = 11u;
// Hyperarmor: clear, clouded rock crystal, see quartz.glsl. Its "metalness" says how clear it is.
const uint CAR_QUARTZ = 12u;
// Hyperarmor: burnt steel with fire in its cracks. Its "metalness" says how hot it is.
const uint CAR_LAVA = 13u;
// Flags next to the kind: a colour texture in textureID, and a (normal.xy, roughness, metalness) one in overlayUV.x.
const uint CAR_KIND_MASK = 0x1fu;
const uint CAR_DRY = 0x20u;         // sealed inside the cabin, found by scripts/export_car.py
const uint CAR_HAS_COLOR_MAP = 0x40u;
const uint CAR_HAS_DETAIL_MAP = 0x80u;

bool isCarSurface(uint geometryBufferIndex, MaterialVertex vertex) {
    return !isChunkGeometryBufferIndex(geometryBufferIndex) && !hasGlint(vertex.packedData) &&
           (vertex.glintTexture & 0xffff0000u) == CAR_MARKER;
}

// Is this ray on its way out of the cabin? Windows are single curved sheets, so orient them away from the car's middle.
bool isCarExit(vec3 localNormal, vec3 carPosition, vec3 localDirection) {
    float outward = dot(localNormal, carPosition - vec3(0.0, 0.6, 0.0)) < 0.0 ? -1.0 : 1.0;
    return dot(localNormal, localDirection) * outward > 0.0;
}

// Camera and mirror rays leave through a window as if it were not there. Otherwise the glass is the "first surface"
// and the denoiser smears the world behind it.
bool isCarWindowExit(uint geometryBufferIndex, uint i0, uint i1, uint i2, vec3 bary, vec3 localDirection,
                     vec3 partPosition, float cone) {
    if (isChunkGeometryBufferIndex(geometryBufferIndex)) { return false; }
    MaterialVertex m0 = loadMaterialVertex(geometryBufferIndex, i0);
    if (!isCarSurface(geometryBufferIndex, m0)) { return false; }
    uint kind = m0.glintTexture & CAR_KIND_MASK;
    // The bed cover slopes down towards the tail: rays that cross that plane from below are on their way out.
    if (kind == CAR_COVER) { return dot(localDirection, vec3(0.0, 0.990, -0.142)) > 0.0; }
    if (kind != CAR_GLASS) { return false; }
    vec3 normal = bary.x * m0.norm + bary.y * loadMaterialVertex(geometryBufferIndex, i1).norm +
                  bary.z * loadMaterialVertex(geometryBufferIndex, i2).norm;
    vec3 position = bary.x * loadPositionVertex(geometryBufferIndex, i0).pos +
                    bary.y * loadPositionVertex(geometryBufferIndex, i1).pos +
                    bary.z * loadPositionVertex(geometryBufferIndex, i2).pos;
    if (!isCarExit(normal, position, localDirection)) { return false; }
    // Raindrops on the pane do bend the view.
    CarRain rain;
    if (loadCarRain(partPosition, rain) && rain.isBody) {
        normal = normalize(normal);
        if (dot(normal, localDirection) < 0.0) { normal = -normal; }
        return carDropsAt(position, normal, true, rain, cone).cover < 0.5;
    }
    return true;
}

#endif
