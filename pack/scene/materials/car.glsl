// Hypercar: smooth-shaded, physically based car surfaces for Radiance "Advanced".
// Geometry opts in through a marker in the glint texture field while the glint bit is off; nothing else is touched.
#ifndef HYPERCAR_CAR_GLSL
#define HYPERCAR_CAR_GLSL

#include "scene/materials/car_window.glsl"
#include "lighting/car_lamps.glsl"
#include "scene/materials/crystal.glsl"

// Interpolated vertex normal in world space, kept in the hemisphere the ray can see.
vec3 carShadingNormal(AccelerationStructureInstance instance, vec3 bary, MaterialVertex m0, MaterialVertex m1,
                      MaterialVertex m2, vec3 geometryNormal, vec3 viewDirection) {
    vec3 n = transformVector(instance, bary.x * m0.norm + bary.y * m1.norm + bary.z * m2.norm);
    n = normalize(n, geometryNormal);
    if (dot(n, geometryNormal) < 0.0) { n = -n; }
    float facing = dot(n, viewDirection);
    if (facing < 0.02) { n = normalize(n + viewDirection * (0.02 - facing), geometryNormal); }
    return n;
}

ivec2 carWrap(ivec2 texel, ivec2 size) { return texel - size * ivec2(floor(vec2(texel) / vec2(size))); }

// Smooth, repeating lookup that does not depend on how the game configured the sampler.
vec4 carTexture(uint id, vec2 uv) {
    ivec2 size = max(textureSize(textures[nonuniformEXT(id)], 0), ivec2(1));
    vec2 p = uv * vec2(size) - 0.5;
    ivec2 a = ivec2(floor(p));
    vec2 f = p - floor(p);
    vec4 c00 = texelFetch(textures[nonuniformEXT(id)], carWrap(a, size), 0);
    vec4 c10 = texelFetch(textures[nonuniformEXT(id)], carWrap(a + ivec2(1, 0), size), 0);
    vec4 c01 = texelFetch(textures[nonuniformEXT(id)], carWrap(a + ivec2(0, 1), size), 0);
    vec4 c11 = texelFetch(textures[nonuniformEXT(id)], carWrap(a + ivec2(1, 1), size), 0);
    return mix(mix(c00, c10, f.x), mix(c01, c11, f.x), f.y);
}

// Replaces colour, roughness, metalness and normal with the model's own textures, where it has them.
void applyCarTextures(AccelerationStructureInstance instance, vec3 bary, vec3 p0, vec3 p1, vec3 p2, MaterialVertex m0,
                      MaterialVertex m1, MaterialVertex m2, float coneRadius, vec3 viewDirection, inout vec3 tint,
                      inout vec3 normal, out vec2 roughMetal) {
    roughMetal = m0.glintUV;
    vec2 uv = bary.x * m0.textureUV + bary.y * m1.textureUV + bary.z * m2.textureUV;
    if ((m0.glintTexture & CAR_HAS_COLOR_MAP) != 0u) { tint = m0.colorLayer.rgb * srgbToLinear(carTexture(m0.textureID, uv).rgb); }
    if ((m0.glintTexture & CAR_HAS_DETAIL_MAP) == 0u) { return; }
    uint id = uint(m0.overlayUV.x);
    vec4 detail = carTexture(id, uv);
    if ((m0.glintTexture & CAR_HAS_COLOR_MAP) != 0u) { roughMetal = detail.zw; }
    vec3 dPdu, dPdv;
    vec2 d1 = m1.textureUV - m0.textureUV, d2 = m2.textureUV - m0.textureUV;
    if (abs(d1.x * d2.y - d1.y * d2.x) < 1e-12) { return; }
    computedposduDv(p0, p1, p2, m0.textureUV, m1.textureUV, m2.textureUV, dPdu, dPdv);
    // Relief finer than a pixel would only sparkle, so let it fade into a rougher surface.
    float lod = lodWithCone(textures[nonuniformEXT(id)], uv, coneRadius, dPdu, dPdv);
    float strength = 1.0 - smoothstep(0.5, 3.0, lod);
    vec2 slope = (detail.xy * 255.0 - 128.0) / 127.0;
    roughMetal.x = min(roughMetal.x + dot(slope, slope) * (1.0 - strength) * 0.5, 1.0);
    vec3 t = transformVector(instance, dPdu), b = transformVector(instance, dPdv);
    t = normalize(t - normal * dot(normal, t), vec3(0.0));
    b = normalize(b - normal * dot(normal, b), vec3(0.0));
    vec3 mapped = normalize(t * slope.x * strength - b * slope.y * strength +
                            normal * sqrt(max(1.0 - dot(slope, slope), 0.05)), normal);
    float facing = dot(mapped, viewDirection);
    if (facing < 0.02) { mapped = normalize(mapped + viewDirection * (0.02 - facing), normal); }
    normal = mapped;
}

float carHash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

float carNoise(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(carHash(i), carHash(i + vec3(1, 0, 0)), f.x),
                   mix(carHash(i + vec3(0, 1, 0)), carHash(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(carHash(i + vec3(0, 0, 1)), carHash(i + vec3(1, 0, 1)), f.x),
                   mix(carHash(i + vec3(0, 1, 1)), carHash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

float carFbm(vec3 p) {
    return 0.5 * carNoise(p) + 0.25 * carNoise(p * 2.03 + 7.1) + 0.15 * carNoise(p * 4.1 + 3.7) +
           0.10 * carNoise(p * 8.3 + 1.9);
}

#include "scene/materials/quartz.glsl"

// Wind-blown snow: settles on upward faces, sprays the lower body, rims and tires.
float carSnow(uint kind, float amount, vec3 carPosition, vec3 normal) {
    if (amount <= 0.0 || kind == 0u) { return 0.0; }
    float noise = carFbm(carPosition * 16.0) * 0.3 + carFbm(carPosition * 70.0) * 0.7;
    float settled = smoothstep(0.80, 0.98, normal.y) * 0.45;
    float spray = 1.0 - smoothstep(0.0, 0.42, carPosition.y);
    if (kind == CAR_RIM || kind == CAR_TIRE) { spray *= 1.15; }
    if (kind == CAR_GLASS) { spray = 0.0; settled *= 0.4; }
    return smoothstep(0.42, 0.86, noise * 0.75 + amount * max(settled, spray) * 0.55) * 0.85;
}

bool leavesCabin(AccelerationStructureInstance instance, vec3 bary, MaterialVertex m0, MaterialVertex m1,
                 MaterialVertex m2, vec3 carPosition, vec3 rayDirection) {
    vec3 local = bary.x * m0.norm + bary.y * m1.norm + bary.z * m2.norm;
    float outward = dot(local, carPosition - vec3(0.0, 0.6, 0.0)) < 0.0 ? -1.0 : 1.0;
    return dot(transformVector(instance, local), rayDirection) * outward > 0.0;
}

bool isCarProjector(MaterialVertex vertex) { return (vertex.glintTexture & CAR_KIND_MASK) == CAR_PROJECTOR; }

// Stronger than water's 1.33, because the ray only crosses the curved side here. It also marks the drop for surface.glsl.
const float CAR_DROP_IOR = 1.75;

// Wets a surface and leans its normal where a drop sits. Returns how much of the point is under a drop.
float applyCarRain(inout LabPBRMat material, inout vec3 tint, uint kind, bool isDry, vec3 p, inout vec3 normal,
                   AccelerationStructureInstance instance, vec3 localNormal, float cone, vec3 viewDirection) {
    if (isDry || kind == 0u || kind == CAR_PROJECTOR) { return 0.0; }
    CarRain rain;
    if (!loadCarRain(transformPoint(instance, vec3(0.0)), rain)) { return 0.0; }
    if (rain.isBody && kind != CAR_GLASS && isInCabin(p, rain.type)) { return 0.0; }
    if (kind == CAR_TRIM || kind == CAR_TIRE || kind == CAR_COVER) {
        // Rubber and plastic soak up a film: darker and shinier.
        float film = rain.wet * (kind == CAR_TIRE ? 1.0 : 0.8) * smoothstep(0.12, 0.45, material.roughness);
        tint *= 1.0 - 0.35 * film * (1.0 - material.metallic);
        material.albedo = tint;
        material.roughness = mix(material.roughness, min(material.roughness, 0.14), film);
    }
    if (!rain.isBody) { return 0.0; }
    vec3 outward = normalize(localNormal, vec3(0.0, 1.0, 0.0));
    // Panels and windows are single sheets, so point away from the middle of the car.
    if (dot(outward, p - vec3(0.0, 0.6, clamp(p.z, -1.2, 1.2))) < 0.0) { outward = -outward; }
    CarDrops drops = carDropsAt(p, outward, kind == CAR_GLASS, rain, cone);
    material.roughness = clamp(material.roughness + drops.blur * 0.09 * rain.wet, 0.0, 1.0);
    if (drops.cover <= 0.0) { return 0.0; }
    vec3 leaning = normalize(normal + transformVector(instance, drops.tilt) * drops.cover, normal);
    float facing = dot(leaning, viewDirection);
    if (facing < 0.04) { leaning = normalize(leaning + viewDirection * (0.04 - facing), normal); }
    normal = leaning;
    material.roughness = mix(material.roughness, 0.02, drops.cover);
    if (kind != CAR_GLASS) {
        material.f0 = mix(material.f0, max(material.f0, vec3(0.04)), drops.cover);
        tint *= 1.0 - 0.10 * drops.cover * (1.0 - material.metallic);
        material.albedo = tint;
    }
    return drops.cover;
}

// glintTexture carries marker | snow << 8 | map flags | kind.
void applyCarMaterial(inout LabPBRMat material, inout vec3 tint, inout float surfaceAlpha, MaterialVertex m0,
                      vec3 carPosition, inout vec3 normal, vec2 roughMetal, bool isLeavingCabin,
                      AccelerationStructureInstance instance, vec3 localNormal, float cone, vec3 viewDirection) {
    uint kind = m0.glintTexture & CAR_KIND_MASK;
    float snow = carSnow(kind, float((m0.glintTexture >> 8u) & 0xffu) / 255.0, carPosition, normal);
    material.roughness = clamp(roughMetal.x, 0.005, 1.0);
    material.metallic = clamp(roughMetal.y, 0.0, 1.0);
    material.emission = 0.0;
    if (snow > 0.0) {
        tint = mix(tint, vec3(0.86, 0.89, 0.93), snow);
        material.roughness = mix(material.roughness, 0.75, snow);
        material.metallic *= 1.0 - snow;
        surfaceAlpha = mix(surfaceAlpha, 1.0, snow);
        material.transmission = 1.0 - surfaceAlpha;
    }
    // Solid paint under clear coat is a diffuse base below a sharp n=1.5 dielectric reflection.
    material.albedo = tint;
    material.f0 = mix(vec3(0.04), tint, material.metallic);
    material.ior = 1.5;
    if (kind == CAR_CRYSTAL) {
        // The mosaic lives in the plate's own space, so it stays put while the wearer moves.
        mat3 toWorld = mat3(transformVector(instance, vec3(1.0, 0.0, 0.0)), transformVector(instance, vec3(0.0, 1.0, 0.0)),
                            transformVector(instance, vec3(0.0, 0.0, 1.0)));
        vec3 n = normalize(normal * toWorld), v = normalize(viewDirection * toWorld), f0;
        vec3 facet = crystalFacet(carPosition, n, v, cone, f0, material.roughness);
        facet = normalize(toWorld * facet, normal);
        float facing = dot(facet, viewDirection);
        if (facing < 0.02) { facet = normalize(facet + viewDirection * (0.02 - facing), normal); }
        normal = facet;
        material.metallic = 1.0;
        // The crystals of the bastion are green, and there is light in them.
        float green = floor(m0.textureUV.y / 8.0 + 0.5), inside = 0.0;
        if (green > 0.5) {
            f0 *= vec3(0.05, 0.60, 0.26);
            float level = clamp((green - 1.0) / 62.0, 0.0, 1.0), deep = 0.35 + 0.65 * exp(-max(carPosition.y, 0.0) * 1.3);
            inside = deep * (0.05 + 1.7 * level * level);
        }
        tint = f0 * vec3(1.0, 1.10, 1.27);       // the lamps are white; only the world's blue needs the warm tint
        material.f0 = f0 * 0.30;
        material.albedo = material.f0;
        // The caller multiplies emission by the tint; lift dark faces so the studio shows in them as well.
        material.emission = crystalStudio(reflect(-viewDirection, normal)) * crystalLight(m0.textureUV) * 0.30 / (0.30 + max(f0.r, max(f0.g, f0.b))) + inside * crystalLight(m0.textureUV);
        return;
    }
    if (kind == CAR_QUARTZ) {
        mat3 toWorld = mat3(transformVector(instance, vec3(1.0, 0.0, 0.0)), transformVector(instance, vec3(0.0, 1.0, 0.0)),
                            transformVector(instance, vec3(0.0, 0.0, 1.0)));
        float veil = 0.35, spark = 0.0;
        vec3 plane = normal;
        if ((m0.glintTexture & CAR_HAS_COLOR_MAP) == 0u) {
            // Thick and cut by hand: the polished skin is never quite flat.
            vec3 n = normalize(normal * toWorld), v = normalize(viewDirection * toWorld);
            vec3 q = carPosition * 21.0;
            vec3 swell = vec3(carNoise(q), carNoise(q + 17.3), carNoise(q + 41.9)) - 0.5;
            n = normalize(n + (swell - n * dot(swell, n)) * 0.10);
            if (dot(n, v) < 0.03) { n = normalize(n + v * (0.04 - dot(n, v))); }
            tint = quartzInside(carPosition, n, v, material.metallic, cone, tint, veil, plane, spark);
            normal = normalize(toWorld * n, normal);
            plane = normalize(toWorld * plane, normal);
            material.metallic = 0.0;
        }
        material.f0 = mix(vec3(0.050), tint, material.metallic);
        material.albedo = tint;
        // The lamps on the skin, the lamps on the planes below it, and light that wanders about in the milky parts.
        float skin = 0.05 + 0.95 * pow(1.0 - clamp(dot(normal, viewDirection), 0.0, 1.0), 5.0), bright = max(tint.r, max(tint.g, tint.b));
        float lamps = min(crystalStudio(reflect(-viewDirection, normal)), 14.0) * (0.10 + skin) + min(crystalStudio(reflect(-viewDirection, plane)), 10.0) * spark * 0.22;
        material.emission = (lamps * 0.24 / (0.14 + bright) + veil * 0.11) * crystalLight(m0.textureUV);
        return;
    }
    if (kind == CAR_LAVA) {
        // The mod counts 1 to 63 through a slow round: the fire wanders along the cracks and breathes.
        float turn = floor(m0.textureUV.y / 8.0 + 0.5) * (6.2831853 / 63.0);
        vec3 q = carPosition * 9.0;
        float wander = carNoise(q + 0.8 * vec3(cos(turn), sin(turn), cos(turn + 2.0))), grain = carNoise(carPosition * 110.0);
        float heat = clamp(material.metallic * (0.62 + 0.70 * wander) * (0.86 + 0.28 * grain), 0.0, 1.0);
        // An alpha above one is how hot the wearer has fought himself: 2 as ever, up to 3 about to erupt, down to 1 under a crust.
        float temper = m0.colorLayer.a > 1.001 ? clamp(m0.colorLayer.a - 2.0, -1.0, 1.0) : 0.0;
        heat = clamp(heat * (temper > 0.0 ? 1.0 + 0.45 * temper : 1.0 + 0.90 * temper), 0.0, 1.0);
        surfaceAlpha = 1.0;
        material.transmission = 0.0;
        float lit = smoothstep(0.03, 0.34, heat);
        vec3 fire = mix(vec3(1.0, 0.010, 0.0015), vec3(1.0, 0.095, 0.006), smoothstep(0.18, 0.72, heat));
        fire = mix(fire, vec3(1.0, 0.42, 0.060), smoothstep(0.74, 1.0, heat));
        material.metallic = 0.85 * (1.0 - lit);
        material.f0 = mix(vec3(0.04), tint, material.metallic) + 0.02;
        tint = mix(tint, fire, lit);
        material.albedo = tint;
        // Steps in stops, like the eye sees them.
        material.emission = (exp2(7.0 * heat) - 1.0) * 0.045 * lit * crystalLight(m0.textureUV) * exp2(0.9 * max(temper, 0.0));
        return;
    }
    if (kind == CAR_BRIGHT) { material.emission = crystalStudio(reflect(-viewDirection, normal)) * crystalLight(m0.textureUV) * 0.12; }
    if (kind == CAR_STONE) {
        // The shield keeps the blows it stops: its veins light up from the boss outwards. Read before the stone is darkened.
        float kept = floor(m0.textureUV.y / 8.0 + 0.5), light = 0.0;
        if (kept > 1.5) {
            float level = clamp((kept - 1.0) / 62.0, 0.0, 1.0), far = length(carPosition.xy - vec2(0.0, 0.117)) / 0.70, front = 0.10 + 1.02 * level;
            float vein = smoothstep(0.10, 0.30, min(tint.r, tint.b)), lit = 1.0 - smoothstep(front - 0.10, front, far), wave = lit * smoothstep(front - 0.26, front - 0.10, far) * (1.0 - level);
            light = lit * (vein * (0.5 + 1.5 * level * level) + 0.008 + 0.022 * level) + wave * (0.06 + 0.9 * vein);
        }
        // Light sinks into the dark parts and comes back from the clouds and veins; the polish above mirrors white, not green.
        float bright = max(tint.r, max(tint.g, tint.b)), facing = clamp(dot(normal, viewDirection), 0.0, 1.0);
        tint *= mix(0.44, 1.0, smoothstep(0.02, 0.35, bright));
        material.metallic *= 0.35;
        float skin = 0.10 + 0.90 * pow(1.0 - facing, 5.0), lamps = min(crystalStudio(reflect(-viewDirection, normal)), 12.0);
        float shine = clamp(lamps * (0.35 + skin) * 0.55, 0.0, 0.62);
        tint = mix(tint, vec3(0.62, 0.90, 0.74), shine * 0.26);
        material.albedo = tint;
        material.f0 = mix(vec3(0.036, 0.062, 0.050), tint, material.metallic);
        material.emission = lamps * crystalLight(m0.textureUV) * 0.16;
        if (light > 0.0) {
            tint = mix(tint, vec3(0.06, 1.0, 0.36), clamp(light * 0.8, 0.0, 0.92));
            material.albedo = tint;
            material.emission += light * 3.4 * crystalLight(m0.textureUV);
        }
    }
    if (kind == CAR_EMBER) { 
        // Unlit it is dark glass, not red paint; what is taken from the colour is given back to the light.
        float glow = emberGlow(m0.textureUV, carPosition), lit = clamp(glow / 6.0, 0.02, 1.0);
        tint *= lit;
        material.albedo = tint;
        material.emission = max(glow / lit, 0.0) * crystalLight(m0.textureUV);
    }
    float drop = applyCarRain(material, tint, kind, (m0.glintTexture & CAR_DRY) != 0u, carPosition, normal, instance, localNormal, cone, viewDirection);
    if (kind == CAR_GLASS && isLeavingCabin) {
        if (drop > 0.5) {
            // A drop seen from the seats is a small lens that turns the view upside down.
            surfaceAlpha = 0.03;
            material.transmission = 1.0 - surfaceAlpha;
            material.ior = CAR_DROP_IOR;
            return;
        }
        // Seen from the seats a window must not bend or darken the road. Grazing reflections remain.
        surfaceAlpha = mix(0.06, surfaceAlpha, snow);
        material.transmission = 1.0 - surfaceAlpha;
        material.ior = 1.01;
        material.f0 = mix(vec3(0.0025), material.f0, snow);
    }
}

#endif
