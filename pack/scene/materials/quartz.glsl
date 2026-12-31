// Hyperarmor: clear rock crystal with weather inside. Refraction through dozens of shells would be slow and noisy, so the stone is opaque
// and its inside is drawn: the ray is bent at the polished skin and looks up what lies at several depths under it. Clear stone shows the
// dark of the armour's inside; veils, healed cracks and grown planes catch light and whiten it. All of it shifts under the skin as you move.
#ifndef HYPERARMOR_QUARTZ_GLSL
#define HYPERARMOR_QUARTZ_GLSL

// Position and directions in the plate's own space; clear: 0 milky, 1 like glass. Returns the colour of the inside, how much light passes on through it, and the plane that mirrors back out.
vec3 quartzInside(vec3 p, vec3 n, vec3 view, float clear, float cone, vec3 white, out float veil, out vec3 plane, out float spark) {
    float facing = clamp(dot(n, view), 0.0, 1.0);
    vec3 inward = refract(-view, n, 1.0 / 1.54);
    float slant = 1.0 / max(-dot(inward, n), 0.45), fine = 1.0 - smoothstep(0.0012, 0.0060, cone);
    vec3 near = p + inward * 0.004 * slant, mid = p + inward * 0.013 * slant, deep = p + inward * 0.034 * slant;
    // clouds: broad ones deep down, combed wisps above them
    float broad = carFbm(deep * 13.0 + 5.0), wisps = carFbm(mid * vec3(46.0, 17.0, 46.0) + 3.0 * broad);
    float cloud = smoothstep(0.42, 0.74, broad * 0.62 + wisps * 0.42);
    // planes the stone grew in, each with its own grey, and the seams between them
    float seam, hair;
    vec3 grown = crystalRandom(crystalShard(deep, 15.0, seam) + 19);
    vec3 split = crystalRandom(crystalShard(mid + 0.010 * (carNoise(mid * 60.0) - 0.5), 34.0, hair) - 7);
    float plate = grown.x * grown.x, edge = 1.0 - smoothstep(0.006, 0.030, seam);
    float crack = split.y > 0.62 ? (1.0 - smoothstep(0.004, 0.022 + 5.0 * cone, hair)) * smoothstep(0.35, 0.62, wisps) : 0.0;
    // a few cracks open to the skin like frosted sheets
    float sheet = split.z > 0.86 ? smoothstep(0.46, 0.70, carNoise(near * 150.0) * 0.45 + wisps * 0.6) : 0.0;
    float dust = smoothstep(0.80, 0.90, carNoise(near * 520.0)) * smoothstep(0.45, 0.62, broad) * fine;
    // more stone lies under a grazing eye
    float thick = pow(1.0 - facing, 1.6);
    veil = (1.0 - clear) * 0.30 + cloud * mix(0.66, 0.34, clear) + plate * 0.16 + thick * mix(0.60, 0.40, clear) - 0.10 * clear;
    veil = clamp(max(veil, max(edge * 0.34, max(crack * 0.85, max(sheet * 0.80, dust * 0.7)))), 0.0, 1.0);
    vec3 dark = mix(vec3(0.105, 0.112, 0.112), vec3(0.052, 0.046, 0.042), clear) * (0.55 + 0.9 * plate);
    plane = normalize(n + (grown - 0.5) * 0.85);
    // a grown plane throws the light back when it lies right, with a breath of colour
    spark = plate * (1.0 - veil * 0.6) + crack * 0.8 + edge * 0.4;
    vec3 color = mix(dark, white, veil);
    float hue = dot(plane, view) * 3.1 + grown.y;
    return mix(color, color * (0.60 + 0.70 * crystalSpectrum(hue)), (0.015 + 0.22 * max(crack, edge * 0.5)) * fine);
}

#endif
