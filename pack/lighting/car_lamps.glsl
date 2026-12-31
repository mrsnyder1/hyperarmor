// Hypercar: headlights as real spot lights. The mod writes the lit cars into the unused end of the texture table.
#ifndef HYPERCAR_CAR_LAMPS_GLSL
#define HYPERCAR_CAR_LAMPS_GLSL

#include "scene/materials/car_rain.glsl"

#ifndef CAR_HEADLIGHT_STRENGTH
#    define CAR_HEADLIGHT_STRENGTH 1.0
#endif
#ifndef CAR_HEADLIGHT_HAZE
#    define CAR_HEADLIGHT_HAZE 1.0
#endif

const float CAR_LAMP_RANGE = 128.0;
const float CAR_LAMP_INTENSITY = 850.0;
const float CAR_LAMP_RADIUS = 0.03;
// The two projector lenses of a headlight, from the models: x to the left, y up, z ahead. One entry per CarType.java.
// Some cars have a single lens a side, listed twice.
const vec3 CAR_LAMP_INNER[5] = vec3[5](vec3(0.634, 0.700, 2.36), vec3(0.594, 0.702, 2.985), vec3(0.747, 0.670, 2.04), vec3(0.755, 0.767, 1.90), vec3(0.695, 0.983, 2.36));
const vec3 CAR_LAMP_OUTER[5] = vec3[5](vec3(0.813, 0.715, 2.24), vec3(0.814, 0.702, 2.930), vec3(0.747, 0.670, 2.04), vec3(0.755, 0.767, 1.90), vec3(0.695, 0.983, 2.36));

struct CarLamps {
    vec3 position;
    vec3 left;
    vec3 up;
    vec3 ahead;
    float power;
    float high;
    uint type;
};

struct CarLampSample {
    bool isValid;
    vec3 direction;
    float distance;
    vec3 irradiance;
};

uint carLampCarCount() {
    TextureMapEntry head = mapping.entries[CAR_TABLE];
    return head.specular == CAR_TABLE_MAGIC ? uint(clamp(head.normal, 0, int(CAR_TABLE_MAX_CARS))) : 0u;
}

CarLamps loadCarLamps(uint car) {
    uint row = 1u + car * CAR_TABLE_ROWS;
    CarLamps lamps;
    lamps.position = carTableRow(row);
    lamps.left = carTableRow(row + 1u);
    lamps.ahead = carTableRow(row + 2u);
    lamps.up = cross(lamps.ahead, lamps.left);
    vec3 state = carTableRow(row + 3u);
    lamps.power = state.x * float(CAR_HEADLIGHT_STRENGTH);
    lamps.high = state.y;
    lamps.type = uint(clamp(state.z, 0.0, 4.0) + 0.5);
    return lamps;
}

vec3 carLampPosition(CarLamps lamps, uint index) {
    vec3 p = (index & 2u) == 0u ? CAR_LAMP_INNER[lamps.type] : CAR_LAMP_OUTER[lamps.type];
    if ((index & 1u) != 0u) { p.x = -p.x; }
    return lamps.position + lamps.left * p.x + lamps.up * p.y + lamps.ahead * p.z;
}

// Light leaving a projector in a direction given in the car's own axes; 1 is the brightest spot of the low beam.
// Low beam: flat, sharp cut-off just below the horizon that rises on the kerb side. High beam adds a long narrow core.
vec3 carBeam(vec3 d, float high) {
    if (d.z <= 0.03) { return vec3(0.0); }
    float right = degrees(atan(-d.x, d.z));
    float elevation = degrees(atan(d.y, length(d.xz)));
    float cutoff = -0.6 + min(max(right, 0.0) * 0.268, 1.4);
    float below = cutoff - elevation;
    float depth = max(below, 0.0);
    float side = right * right * 0.5;
    float low = exp(-depth / 1.6) * exp(-side / 121.0) + 0.30 * exp(-depth / 5.0) * exp(-side / 576.0) +
                0.07 * exp(-depth / 16.0) * exp(-side / 1225.0);
    float edge = smoothstep(-0.15, 0.35, below);
    float beam = low * edge + 0.0025 * exp(-side / 1600.0) * exp(min(below, 0.0) / 12.0);
    float core = exp(-side / 49.0 - (elevation - 0.3) * (elevation - 0.3) / 9.7) * 1.8 +
                 exp(-side / 400.0 - elevation * elevation / 50.0) * 0.35;
    // A projector lens splits colours a little at the cut-off.
    float fringe = (1.0 - smoothstep(0.1, 0.6, below)) * (1.0 - high) * 0.6;
    vec3 color = mix(vec3(0.95, 0.975, 1.0), vec3(0.50, 0.66, 1.0), fringe);
    // The reflector ends somewhere: fade out to the sides.
    float spread = smoothstep(68.0, 35.0, abs(right));
    return (color * beam + vec3(0.90, 0.95, 1.0) * core * high) * spread * spread;
}

vec3 carLampIrradiance(CarLamps lamps, vec3 lampPosition, vec3 position) {
    vec3 toPoint = position - lampPosition;
    float distanceSquared = max(dot(toPoint, toPoint), 0.09);
    if (distanceSquared > CAR_LAMP_RANGE * CAR_LAMP_RANGE) { return vec3(0.0); }
    vec3 d = toPoint * inversesqrt(distanceSquared);
    vec3 beam = carBeam(vec3(dot(d, lamps.left), dot(d, lamps.up), dot(d, lamps.ahead)), lamps.high);
    float fade = 1.0 - smoothstep(0.75, 1.0, sqrt(distanceSquared) / CAR_LAMP_RANGE);
    return beam * (CAR_LAMP_INTENSITY * lamps.power * fade / distanceSquared);
}

float carLampLuminance(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }

// Picks one projector in proportion to what it would add here, so a single shadow ray is enough.
// Pass a zero normal for a point in the air.
CarLampSample sampleCarLamps(vec3 position, vec3 normal, vec3 random) {
    CarLampSample result;
    result.isValid = false;
    result.direction = vec3(0.0, 1.0, 0.0);
    result.distance = 0.0;
    result.irradiance = vec3(0.0);
    uint cars = carLampCarCount();
    if (cars == 0u) { return result; }

    bool hasNormal = dot(normal, normal) > 0.5;
    float total = 0.0, chosen = 0.0, u = random.x;
    vec3 chosenIrradiance = vec3(0.0), chosenPosition = vec3(0.0), chosenAxisA = vec3(0.0), chosenAxisB = vec3(0.0);
    for (uint car = 0u; car < cars; ++car) {
        CarLamps lamps = loadCarLamps(car);
        vec3 offset = position - lamps.position;
        if (dot(offset, lamps.ahead) < 1.8 || dot(offset, offset) > CAR_LAMP_RANGE * CAR_LAMP_RANGE) { continue; }
        for (uint i = 0u; i < 4u; ++i) {
            vec3 lampPosition = carLampPosition(lamps, i);
            vec3 irradiance = carLampIrradiance(lamps, lampPosition, position);
            float weight = carLampLuminance(irradiance);
            if (hasNormal) { weight *= max(dot(normal, normalize(lampPosition - position)), 0.0); }
            if (weight <= 1e-7) { continue; }
            total += weight;
            float keep = weight / total;
            if (u < keep) {
                u /= keep;
                chosen = weight;
                chosenIrradiance = irradiance;
                chosenPosition = lampPosition;
                chosenAxisA = lamps.left;
                chosenAxisB = lamps.up;
            } else {
                u = (u - keep) / max(1.0 - keep, 1e-6);
            }
        }
    }
    if (chosen <= 0.0) { return result; }

    float angle = random.y * 6.2831853, radius = sqrt(random.z) * CAR_LAMP_RADIUS;
    vec3 toLamp = chosenPosition + chosenAxisA * (cos(angle) * radius) + chosenAxisB * (sin(angle) * radius) - position;
    // Stop short of the lens, so that the lamp's own housing and cover glass cast no shadow.
    result.distance = length(toLamp);
    result.direction = toLamp / max(result.distance, 1e-4);
    result.distance -= 0.28;
    result.irradiance = chosenIrradiance * (total / chosen);
    result.isValid = result.distance > 0.02;
    return result;
}

vec3 carLampRandom(vec3 position, uint seed) {
    uvec3 v = floatBitsToUint(position) ^ uvec3(seed, seed * 0x9e3779b9u, seed * 0x85ebca6bu);
    v = v * 1664525u + 1013904223u;
    v += v.yzx * v.zxy;
    v ^= v >> 16u;
    v += v.yzx * v.zxy;
    return vec3(v >> 8u) / 16777216.0;
}

// The glowing lens itself: blinding from within the beam, a bright spot from anywhere else in front.
vec3 carProjectorGlow(vec3 position, vec3 toViewer) {
    uint cars = carLampCarCount();
    for (uint car = 0u; car < cars; ++car) {
        CarLamps lamps = loadCarLamps(car);
        vec3 offset = position - lamps.position;
        if (dot(offset, offset) > 12.0) { continue; }
        vec3 local = vec3(abs(dot(offset, lamps.left)), dot(offset, lamps.up), dot(offset, lamps.ahead));
        if (min(distance(local, CAR_LAMP_INNER[lamps.type]), distance(local, CAR_LAMP_OUTER[lamps.type])) > 0.15) { continue; }
        vec3 d = vec3(dot(toViewer, lamps.left), dot(toViewer, lamps.up), dot(toViewer, lamps.ahead));
        return (vec3(0.90, 0.95, 1.0) * 16.0 * smoothstep(-0.1, 0.6, d.z) + carBeam(d, lamps.high) * 60.0) *
               clamp(sqrt(lamps.power), 0.25, 1.0);
    }
    return vec3(0.0);
}

#endif
