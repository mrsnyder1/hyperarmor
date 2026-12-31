// Hyperarmor: cut crystal. The plates' own flat facets come from the mesh; this adds the stones' inside.
// Real refraction through dozens of shells would be slow and noisy, so a crystal is an opaque mirror whose mirrors lie partly
// below the surface: the ray is bent into the stone, finds the inner facet (one shard of a 3D pattern of cuts) that sends it back, and the
// surface then reflects along the way the light would leave. Inner facets shift against the outer ones as you move, and each
// splits light a little differently, which gives the rainbow fire. Everything is a tint on reflected light: no light, no fire.
#ifndef HYPERARMOR_CRYSTAL_GLSL
#define HYPERARMOR_CRYSTAL_GLSL

// How bright the studio is follows the light around the wearer: the mod adds 32 whole texture tiles per step to the instance's uvs.
float crystalLight(vec2 uv) { return 0.17 * exp2(floor(uv.x / 32.0 + 0.5) * (1.95 / 24.0)); }

// The black knight's red. The mod adds 8 whole tiles down per step: 0 shines evenly, 1-63 is how full his sword is, and 64 more marks the blade itself, up which the light climbs.
float emberGlow(vec2 uv, vec3 p) {
    float code = floor(uv.y / 8.0 + 0.5);
    if (code < 0.5) { return 9.0; }
    bool blade = code > 63.5;
    float level = clamp(((blade ? code - 64.0 : code) - 1.0) / 62.0, 0.0, 1.0);
    if (!blade) { return 0.22 * exp2(6.0 * level); }     // the eye sees steps in stops, not in sums
    float front = 0.105 + 0.590 * level;
    float lit = smoothstep(0.0, 0.04, level) * (1.0 - smoothstep(front - 0.050, front + 0.004, p.z)), rim = lit * smoothstep(front - 0.13, front - 0.03, p.z);
    return 0.003 + lit * 0.9 * exp2(3.8 * level) + 5.0 * rim * (1.0 - level) * smoothstep(0.0, 0.04, level);
}

uvec3 crystalHash(ivec3 c) {
    uvec3 v = uvec3(c) * 1664525u + 1013904223u;
    v.x += v.y * v.z; v.y += v.z * v.x; v.z += v.x * v.y;
    v ^= v >> 16u;
    v.x += v.y * v.z; v.y += v.z * v.x; v.z += v.x * v.y;
    return v;
}

vec3 crystalRandom(ivec3 c) { return vec3(crystalHash(c) >> 8u) * (1.0 / 16777216.0); }

// Three skew families of cuts, unevenly spaced, split the stone into slanted shards with straight edges.
ivec3 crystalShard(vec3 p, float scale, out float seam) {
    vec3 q = vec3(dot(p, vec3(0.83, 0.44, 0.34)), dot(p, vec3(-0.52, 0.80, 0.30)), dot(p, vec3(0.26, -0.55, 0.79))) * scale;
    q += vec3(0.42, 0.38, 0.45) * sin(q.yzx * 0.9 + vec3(0.4, 2.1, 4.0)) + 0.30 * sin(q * 2.1 + vec3(1.7, 0.2, 3.1));
    vec3 f = abs(fract(q) - 0.5);
    seam = 0.5 - max(f.x, max(f.y, f.z));
    return ivec3(floor(q));
}

vec3 crystalSpectrum(float t) { return clamp(abs(fract(t + vec3(0.0, 0.6667, 0.3333)) * 6.0 - 3.0) - 1.0, 0.0, 1.0); }

// All directions in the mesh's own space. Returns the normal that mirrors the view along the way out.
vec3 crystalFacet(vec3 p, vec3 n, vec3 view, float cone, out vec3 f0, out float roughness) {
    float facing = clamp(dot(n, view), 0.0, 1.0);
    float skin = 0.13 + 0.87 * pow(1.0 - facing, 5.0);
    vec3 inward = refract(-view, n, 1.0 / 2.1);
    float slant = 1.0 / max(-dot(inward, n), 0.35);
    float seam, thin;
    // Broad planes well below the surface, and a few slivers just under it.
    vec3 h = crystalRandom(crystalShard(p + inward * 0.020 * slant, 17.0, seam) + 71);
    vec3 near = p + inward * 0.007 * slant;
    vec3 k = crystalRandom(crystalShard(near * vec3(1.0, 0.42, 1.0) + near.yzx * 0.25, 105.0, thin) - 53);
    float sliverBlur = smoothstep(0.0016, 0.007, cone), blur = smoothstep(0.006, 0.030, cone);
    bool isSliver = k.x > 0.945;
    // Half of the stone shows only its polished face over the dark inside.
    bool isFace = !isSliver && h.z < 0.52;
    vec3 r = isSliver ? k.yzx : h;
    vec3 lean = normalize(n + (r - 0.5) * (isSliver ? 1.20 : 0.62));
    vec3 back = reflect(inward, lean);
    float up = dot(back, n);
    if (up < 0.05) { back = normalize(back + n * (0.10 - up)); }
    vec3 leaving = refract(back, -n, 2.1);
    if (dot(leaving, leaving) < 0.5) { leaving = reflect(-view, lean); }       // total reflection: out through another facet
    if (dot(leaving, n) < 0.04) { leaving = normalize(leaving + n * (0.06 - dot(leaving, n))); }
    float strength = fract(r.x * 7.3 + r.y * 3.1);
    float glow = isFace ? 0.10 * strength : isSliver ? 0.75 + 0.25 * strength : mix(0.12, 0.78, strength * strength);
    vec3 color = vec3(1.0, 0.89, 0.77);     // clear stone, a little against the blue of the sky
    if (isSliver) {
        // Dispersion: a sliver of the spectrum that runs along the shard and turns with the angle of view.
        float phase = dot(leaving, normalize(r - 0.5)) * 2.2 + dot(near, r - 0.5) * 70.0 + r.y * 3.0;
        color = mix(crystalSpectrum(phase) * 1.2, vec3(1.0), step(0.72, k.z));
    } else if (h.y > 0.86) {
        color = mix(color, crystalSpectrum(dot(leaving, normalize(r - 0.5)) * 1.6 + dot(p, r - 0.5) * 22.0), 0.55);
    }
    // Smaller than a pixel they settle into an even shine.
    glow = isSliver ? mix(glow, 0.40, sliverBlur) : mix(glow, 0.26, blur);
    color = mix(color, vec3(1.0, 0.89, 0.77), isSliver ? sliverBlur * 0.7 : blur * 0.7);
    vec3 facet = isFace ? n : normalize(mix(normalize(leaving + view), n, 0.6 * blur));
    float edge = (1.0 - smoothstep(0.012, 0.030 + cone * 20.0, seam)) * (1.0 - blur);
    glow = max(glow, edge * 0.55);
    f0 = clamp(vec3(1.0, 0.92, 0.83) * skin + color * glow * (1.0 - skin), vec3(0.0), vec3(1.0));
    roughness = 0.008 + 0.04 * blur;
    return facet;
}

// A photographer's lights that only the crystal and its settings can see: tall soft boxes in a ring, a skylight, and pinpoints
// that make a star of a facet for a moment. Weak beside daylight, they keep the stones alive in the dark.
#ifndef CRYSTAL_STUDIO
#    define CRYSTAL_STUDIO 1.0
#endif
float crystalStudio(vec3 d) {
    float around = atan(d.x, d.z) * 0.9549297 + 0.35;      // three boxes
    float box = 1.0 - smoothstep(0.13, 0.17, abs(fract(around) - 0.5));
    box *= smoothstep(-0.30, -0.22, d.y) * (1.0 - smoothstep(0.62, 0.70, d.y)) * mix(0.35, 1.0, smoothstep(-0.2, 0.6, d.y));
    float sky = smoothstep(0.80, 0.90, d.y) * 0.7;
    float rim = smoothstep(0.015, 0.0, abs(fract(around * 2.0 + 0.2) - 0.5)) * smoothstep(-0.5, 0.2, d.y) * 1.6;
    vec3 g = d * 14.0;      // so small that a lamp lights a spot within a facet, which lens.frag turns into a star
    vec3 c = floor(g) + 0.5;
    float point = (1.0 - smoothstep(0.03, 0.075, length(g - c))) * step(0.66, fract(sin(dot(c, vec3(12.99, 78.23, 37.72))) * 43758.5));
    // A white tent behind the lamps, brighter above and uneven all round, so that every plane finds its own shade of silver.
    float tent = 0.5 + 0.5 * sin(d.x * 5.3 + 1.1) * sin(d.y * 6.1 + 0.4) * sin(d.z * 4.7 + 2.3) + 0.35 * d.y;
    float fill = 0.03 + 0.42 * pow(smoothstep(0.30, 1.05, tent), 2.0);
    return (fill + box * 1.3 + sky + rim + point * 90.0 + 0.02) * float(CRYSTAL_STUDIO);
}

#endif
