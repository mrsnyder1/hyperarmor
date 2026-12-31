// Hypercar: rain on cars. Beads that grow and burst, runs down the sides that the wind drags back, and wiped glass.
// All of it is drawn from numbers the mod keeps per car (CarRain.java), written into the end of the texture table.
#ifndef HYPERCAR_CAR_RAIN_GLSL
#define HYPERCAR_CAR_RAIN_GLSL

#include "scene/materials/car_wipers.glsl"

#ifndef CAR_RAIN_DROPS
#    define CAR_RAIN_DROPS 1.0
#endif

// Keep in step with CarLights.java.
const uint CAR_TABLE = 3968u;
const int CAR_TABLE_MAGIC = 0x4C414D50;
const uint CAR_TABLE_MAX_CARS = 8u;
const uint CAR_TABLE_ROWS = 8u;
const float CAR_WIPE_SECONDS = 1.35;        // CarRain.WIPE
const float CAR_DRY_FOREVER = 1000.0;

// Cabins, from the models: half width, floor, roof; then back and front. Whatever lies inside stays dry.
const vec3 CAR_CABIN[5] = vec3[5](vec3(0.66, 0.30, 1.36), vec3(0.74, 0.45, 1.84), vec3(0.64, 0.25, 1.20), vec3(0.64, 0.28, 1.24), vec3(0.74, 0.60, 2.06));
const vec2 CAR_CABIN_LENGTH[5] = vec2[5](vec2(-1.55, 0.80), vec2(-1.30, 1.75), vec2(-0.75, 1.05), vec2(-1.30, 0.80), vec2(-2.20, 0.72));

struct CarRain {
    bool isBody;        // only the body's own space is the car's space
    uint type;
    float wet;
    float time;
    float rain;
    float sides;
    float screen;
    float back;
    float phase;
    float wiping;
    float parked;
    float speed;
};

// What the drops do to the surface at one point.
struct CarDrops {
    float cover;        // 0 bare, 1 under water
    vec3 tilt;          // how the water's surface leans, in the part's own space
    float blur;         // drops too small to resolve
};

vec3 carTableRow(uint row) {
    TextureMapEntry e = mapping.entries[CAR_TABLE + row];
    return vec3(intBitsToFloat(e.specular), intBitsToFloat(e.normal), intBitsToFloat(e.flag));
}

uint carTableCount() {
    TextureMapEntry head = mapping.entries[CAR_TABLE];
    return head.specular == CAR_TABLE_MAGIC ? uint(clamp(head.flag, 0, int(CAR_TABLE_MAX_CARS))) : 0u;
}

// The car that a part at this place belongs to. False where there is nothing to draw, which is every dry day.
bool loadCarRain(vec3 partPosition, out CarRain rain) {
    uint cars = carTableCount();
    uint found = 0u;
    float nearest = 9.0;
    for (uint car = 0u; car < cars; ++car) {
        vec3 offset = partPosition - carTableRow(1u + car * CAR_TABLE_ROWS);
        float d = dot(offset, offset);
        if (d < nearest) {
            nearest = d;
            found = 1u + car * CAR_TABLE_ROWS;
        }
    }
    if (found == 0u) { return false; }
    vec3 a = carTableRow(found + 4u);
    if (a.x * float(CAR_RAIN_DROPS) <= 0.004) { return false; }
    vec3 b = carTableRow(found + 5u), c = carTableRow(found + 6u);
    rain.isBody = nearest < 0.0025;
    rain.type = uint(clamp(carTableRow(found + 3u).z, 0.0, 4.0) + 0.5);
    rain.wet = clamp(a.x, 0.0, 1.0);
    rain.time = a.y;
    rain.rain = a.z;
    rain.sides = b.x;
    rain.screen = b.y;
    rain.back = b.z;
    rain.phase = c.x;
    rain.wiping = c.y;
    rain.parked = c.z;
    rain.speed = carTableRow(found + 7u).x;
    return true;
}

// The ground below a car that was parked before the rain began is still dry.
float carShelter(vec3 position) {
    uint cars = carTableCount();
    float dry = 0.0;
    for (uint car = 0u; car < cars; ++car) {
        uint row = 1u + car * CAR_TABLE_ROWS;
        vec3 offset = position - carTableRow(row);
        if (dot(offset, offset) > 16.0 || offset.y > 0.6 || offset.y < -1.5) { continue; }
        float shelter = carTableRow(row + 7u).y;
        if (shelter <= 0.0) { continue; }
        vec2 p = abs(vec2(dot(offset, carTableRow(row + 1u)), dot(offset, carTableRow(row + 2u))));
        vec2 d = p - vec2(0.80, 2.15);
        float outside = length(max(d, vec2(0.0))) + min(max(d.x, d.y), 0.0);
        dry = max(dry, shelter * (1.0 - smoothstep(-0.12, 0.16, outside)));
    }
    return dry;
}

vec3 carRainHash(vec3 p) {
    uvec3 v = uvec3(ivec3(p)) * uvec3(1597334673u, 3812015801u, 2798796415u);
    uint n = v.x ^ v.y ^ v.z;
    uvec3 r = n * uvec3(1597334673u, 3812015801u, 2798796415u);
    r ^= r >> 15u;
    r *= 2246822519u;
    return vec3(r >> 8u) / 16777216.0;
}

// Seconds since a blade last passed this point of the windscreen.
float carWipedSince(vec3 p, CarRain rain) {
    float since = CAR_DRY_FOREVER;
    for (uint i = rain.type * 2u; i < rain.type * 2u + 2u; ++i) {
        float sweep = CAR_WIPER_PIVOT[i].w;
        if (sweep == 0.0) { continue; }
        vec3 axis = CAR_WIPER_AXIS[i].xyz, arm = CAR_WIPER_ARM[i].xyz;
        vec3 d = p - CAR_WIPER_PIVOT[i].xyz;
        if (abs(dot(d, axis)) > 0.28) { continue; }
        vec2 q = vec2(dot(d, arm), dot(d, cross(axis, arm)) * sign(sweep));
        float reach = length(q);
        if (reach < CAR_WIPER_INNER[i] || reach > CAR_WIPER_AXIS[i].w) { continue; }
        float angle = atan(q.y, q.x) - asin(clamp(CAR_WIPER_ARM[i].w / reach, -1.0, 1.0));
        float share = angle / abs(sweep);
        if (share < 0.0 || share > 1.0) { continue; }
        float up = acos(1.0 - 2.0 * share) / 6.2831853;
        float age = min(fract(rain.phase - up), fract(rain.phase - 1.0 + up)) * CAR_WIPE_SECONDS;
        if (age > rain.wiping) { continue; }
        since = min(since, age + rain.parked);
    }
    return since;
}

void addCarDrop(inout CarDrops drops, float x, vec3 lean, float radius, float cone) {
    float cover = 1.0 - smoothstep(0.80, 1.0, x);
    float seen = 1.0 - smoothstep(0.35, 1.1, cone / radius);
    drops.blur = max(drops.blur, cover * (1.0 - seen));
    cover *= seen;
    if (cover > drops.cover) {
        drops.cover = cover;
        drops.tilt = lean;
    }
}

// Standing drops, scattered over the surface as seen along the axis it faces most. Each grows, bursts, and comes back elsewhere.
void carBeads(inout CarDrops drops, vec3 p, vec3 n, CarRain rain, float cell, float largest, float amount, float seed,
              float fresh, float cone) {
    vec3 facing = abs(n);
    uint axis = facing.y >= max(facing.x, facing.z) ? 1u : facing.x > facing.z ? 0u : 2u;
    vec2 q = axis == 1u ? p.xz : axis == 0u ? p.zy : p.xy;
    vec2 index = floor(q / cell);
    vec3 h = carRainHash(vec3(index, seed + float(axis) * 100.0));
    float life = rain.time / mix(4.0, 13.0, h.x) + h.y;
    float turn = floor(life), age = life - turn;
    vec3 k = carRainHash(vec3(index, seed + float(axis) * 100.0 + 1000.0 + turn * 7.0));
    if (k.z > amount * smoothstep(0.0, 0.55, rain.wet + (k.x - 0.5) * 0.3)) { return; }
    float landed = k.y * 3.2;                    // wiped glass fills up again one drop at a time
    if (fresh < landed) { return; }
    float radius = largest * mix(0.30, 1.0, h.z * h.z) * mix(0.45, 1.0, smoothstep(0.0, 0.5, age)) *
                   (1.0 - smoothstep(0.97, 1.0, age)) * mix(0.5, 1.0, smoothstep(0.0, 0.6, rain.wet)) *
                   mix(0.5, 1.0, smoothstep(0.0, 2.5, fresh - landed));
    if (radius < largest * 0.1) { return; }
    vec2 center = (index + 0.5 + (k.xy - 0.5) * (1.0 - 2.0 * largest / cell)) * cell;
    // Back onto the surface, so that drops are round on slopes as well.
    vec2 d = q - center;
    vec3 flat_ = axis == 1u ? vec3(d.x, 0.0, d.y) : axis == 0u ? vec3(0.0, d.y, d.x) : vec3(d, 0.0);
    float rise = -dot(flat_, n) / max(facing[axis], 0.5) * (n[axis] < 0.0 ? -1.0 : 1.0);
    flat_[axis] = rise;
    // Real drops are not perfect circles.
    float bulge = 1.0 + 0.16 * sin(atan(d.y, d.x) * 2.0 + h.y * 6.28) + 0.07 * sin(atan(d.y, d.x) * 3.0 + k.x * 6.28);
    float x = dot(flat_, flat_) * bulge * bulge / (radius * radius);
    if (x >= 1.0) { return; }
    addCarDrop(drops, x, flat_ * (1.15 / radius), radius, cone);
}

// Drops on the move with a wet trail behind them. "along" grows in the direction they run when "run" does.
void carRuns(inout CarDrops drops, float across, float along, vec3 sideways, vec3 onwards, float run, float lane,
             float span, float amount, float seed, CarRain rain, float fresh, float heading, float cone) {
    float index = floor(across / lane);
    vec3 h = carRainHash(vec3(index, seed, 11.0));
    // Every lane has its own speed, and drops hesitate before they let go.
    float moved = run * mix(0.55, 1.6, h.x);
    moved += 0.32 * span * sin(moved / span * 6.2831853 + h.y * 6.28) / 6.2831853 * 2.4;
    float y = along - moved + h.y * 37.0;
    float row = floor(y / span);
    vec3 k = carRainHash(vec3(index, row, seed + 5.0));
    if (k.x > amount * rain.wet || fresh < k.z * 2.5 + 0.35) { return; }
    float b = y - row * span;
    float wobble = sin(along * 31.0 + k.y * 6.28) * 0.55 + sin(along * 77.0 + k.z * 6.28) * 0.25;
    float a = across - (index + 0.5 + (k.y - 0.5) * 0.45 + wobble * 0.11) * lane;
    float radius = lane * mix(0.085, 0.15, k.z);
    float headAt = heading >= 0.0 ? 0.80 * span : 0.20 * span;
    float ahead = (b - headAt) * (heading >= 0.0 ? 1.0 : -1.0);
    vec2 q = vec2(a, ahead > 0.0 ? ahead : ahead * 0.55) / radius;
    float x = dot(q, q);
    if (x < 1.0) {
        addCarDrop(drops, x, (sideways * q.x + onwards * q.y * (heading >= 0.0 ? 1.0 : -1.0)) * 1.15, radius, cone);
        return;
    }
    float behind = -ahead / (0.74 * span);
    if (behind <= 0.0 || behind >= 1.0) { return; }
    // The trail thins out and breaks up into beads.
    float beads = 0.72 + 0.28 * sin(b * 210.0 / (lane * 20.0) + k.y * 6.28);
    float width = radius * mix(0.72, 0.22, behind) * mix(1.0, beads, smoothstep(0.15, 0.6, behind));
    float t = a / width;
    if (abs(t) < 1.0) { addCarDrop(drops, t * t, sideways * t * 0.75, width, cone); }
}

// n: the surface's outward normal. glass: is this a window (then wipers count)?
CarDrops carDropsAt(vec3 p, vec3 n, bool glass, CarRain rain, float cone) {
    CarDrops drops;
    drops.cover = 0.0;
    drops.tilt = vec3(0.0);
    drops.blur = 0.0;
    float exposed = smoothstep(-0.30, 0.05, n.y);
    if (exposed <= 0.0 || cone > 0.03) {
        drops.blur = exposed * 0.5;
        return drops;
    }
    float fresh = CAR_DRY_FOREVER;
    if (glass && p.z > 0.0 && n.z > 0.2) { fresh = carWipedSince(p, rain); }
    float amount = exposed * float(CAR_RAIN_DROPS);
    float level = smoothstep(0.35, 0.9, n.y);

    carBeads(drops, p, n, rain, 0.0115, 0.0046, amount * 0.55, 3.0, fresh, cone);
    carBeads(drops, p + 0.0071, n, rain, 0.0230, 0.0088, amount * mix(0.24, 0.42, level), 19.0, fresh, cone);
    carBeads(drops, p + 0.0163, n, rain, 0.0430, 0.0140, amount * mix(0.09, 0.22, level), 41.0, fresh, cone);

    float slope = sqrt(max(1.0 - n.y * n.y, 0.0));
    float steep = smoothstep(0.24, 0.50, slope);
    if (steep <= 0.0) { return drops; }
    bool isSide = abs(n.x) > abs(n.z);
    vec3 down = normalize(vec3(0.0, -1.0, 0.0) + n * n.y);
    vec3 sideways = isSide ? vec3(0.0, 0.0, 1.0) : vec3(1.0, 0.0, 0.0);
    sideways = normalize(sideways - n * dot(n, sideways));
    if (isSide) {
        // Slow: straight down. Fast: along the car towards the tail.
        float wind = clamp(rain.speed * 0.025 / 0.09, 0.0, 3.0);
        float share = wind / (1.0 + wind);
        carRuns(drops, p.z + rain.back * 0.2, -p.y, sideways, down, rain.sides, 0.050, 0.20, amount * steep * 0.55 * (1.0 - share), 1.0, rain, fresh, 1.0, cone);
        carRuns(drops, p.z + 0.4 + rain.back * 0.2, -p.y, sideways, down, rain.sides * 1.3, 0.029, 0.13, amount * steep * 0.45 * (1.0 - share), 2.0, rain, fresh, 1.0, cone);
        if (share > 0.05) {
            carRuns(drops, p.y, -p.z, down, -sideways, rain.back, 0.034, 0.26, amount * steep * 0.75 * share, 3.0, rain, fresh, 1.0, cone);
            carRuns(drops, p.y + 0.3, -p.z, down, -sideways, rain.back * 1.4, 0.021, 0.17, amount * steep * 0.6 * share, 4.0, rain, fresh, 1.0, cone);
        }
    } else {
        // Measured along the car on a raked windscreen, and by height on an upright one.
        float along = n.y > 0.6 ? p.z * sign(n.z) : -p.y;
        bool isFront = n.z > 0.0;
        float run = isFront ? rain.screen : rain.sides;
        float heading = isFront && rain.speed > 5.4 ? -1.0 : 1.0;
        carRuns(drops, p.x, along, sideways, down, run, 0.050, 0.20, amount * steep * 0.50, 6.0, rain, fresh, heading, cone);
        carRuns(drops, p.x + 0.4, along, sideways, down, run * 1.3, 0.029, 0.13, amount * steep * 0.42, 7.0, rain, fresh, heading, cone);
    }
    return drops;
}

bool isInCabin(vec3 p, uint type) {
    vec3 box = CAR_CABIN[type];
    vec2 ends = CAR_CABIN_LENGTH[type];
    // The roof comes down towards the windscreen and the tail.
    float middle = 0.5 * (ends.x + ends.y), half_ = 0.5 * (ends.y - ends.x);
    float roof = mix(box.z, box.z * 0.72, smoothstep(0.35, 1.0, abs(p.z - middle) / half_));
    return abs(p.x) < box.x && p.y > box.y && p.y < roof && p.z > ends.x && p.z < ends.y;
}

#endif
