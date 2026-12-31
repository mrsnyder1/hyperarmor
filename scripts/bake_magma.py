"""Textures of the magma knight: burnt, pitted steel whose cracks are hot. The "metalness" picture says how hot each spot is (kind 13 in scene/materials/car.glsl). usage: bake_magma.py out_dir"""
import os, sys, numpy as np
src = open(os.path.dirname(os.path.abspath(__file__)) + '/bake_gold.py', encoding='utf8').read(); src = src[src.index('src = '):src.index("aged('oldgold'")]
__file__ = os.path.abspath(__file__).replace('bake_magma', 'bake_gold'); exec(src)
from scipy.spatial import cKDTree
pi_ = np.pi
def cells(n, seed, warp):
    """distance to the nearest border between cells, in parts of a cell, bent by noise, seamless"""
    r = np.random.default_rng(seed); p = r.uniform(0, 1, (n, 2)); q = np.vstack([p + [a, b] for a in (-1, 0, 1) for b in (-1, 0, 1)]); y, x = np.mgrid[0:N, 0:N] / N
    x = x + warp * (noise(N, 3, 16, seed + 1, .9) - .5) + warp * .10 * (noise(N, 30, 160, seed + 2, .6) - .5); y = y + warp * (noise(N, 3, 16, seed + 3, .9) - .5) + warp * .10 * (noise(N, 30, 160, seed + 4, .6) - .5)
    d, _ = cKDTree(q).query(np.stack([x.ravel(), y.ravel()], 1), k=2, workers=-1); return ((d[:, 1] - d[:, 0]) * np.sqrt(n)).reshape(N, N)
c1, c2, c3 = cells(14, 501, .13), cells(60, 511, .06), cells(260, 521, .03); pits = S(.62, .80, noise(N, 60, 420, 531, .5)); deep = S(.70, .86, noise(N, 24, 160, 532, .5)); lump = noise(N, 14, 120, 533, .7); where = noise(N, 2, 9, 534, .8); where2 = noise(N, 3, 16, 535, .8); grit = noise(N, 200, 900, 536, .3)
def magma(name, base, worn_, much, seep):
    """much = how many of the cracks are open, seep = how far the glow has eaten into the skin beside them"""
    m1, m2, m3 = S(.60 - much * .45, .72 - much * .45, where), S(.74 - much * .42, .84 - much * .42, where2), S(.80 - much * .36, .92 - much * .36, where * .5 + where2 * .5); wob = .55 + .9 * mid
    w1, w2, w3 = c1 / (.0125 * wob), c2 / (.021 * wob), c3 / (.045 * wob); core = (.42 + .75 * S(.30, .75, lump * .5 + mid * .5)) * np.maximum(np.maximum(m1 * np.exp(-w1 ** 2), .92 * m2 * np.exp(-w2 ** 2)), .7 * m3 * np.exp(-w3 ** 2))
    halo = np.maximum(m1 * np.exp(-w1 / 2.6), .8 * m2 * np.exp(-w2 / 2.4)); eat = S(.62, .74, halo * .62 + (fine * .35 + lump * .65) * .62) * S(.05, .3, halo); heat = np.clip(core + eat * seep * (.35 + .65 * halo) * .62 + .24 * halo * (.4 + .6 * lump), 0, 1)
    rubbed = np.clip(S(.50, .72, big * .4 + rub * .35 + lump * .25), 0, 1) * (1 - pits); col = mixc(np.broadcast_to(base, (N, N, 3)) * (.65 + .6 * lump)[..., None], worn_, rubbed * .8); col = mixc(col, rgb(.30, .29, .28), np.clip(sc * .45 + hair * .08, 0, 1) * (1 - pits)); col = col * (1 - .6 * pits - .3 * deep)[..., None].clip(.1, 1); col = mixc(col, rgb(.10, .016, .008), np.clip(halo * .6 * (.4 + .6 * fine), 0, 1))
    save(name, col, np.clip(.42 - .24 * rubbed + .30 * pits + .12 * grit + .1 * hair, .12, 1), heat, wave * 6 + lump * 7 + grit * 1.3 - pits * 3.2 - deep * 6 - 9 * np.clip(core, 0, 1) + 3 * np.exp(-(w1 - 2.2) ** 2) * m1 - sc * .5, 1.)
magma('magmasteel', rgb(.018, .0165, .016), rgb(.080, .075, .072), .44, .46)
magma('magmasteel_dark', rgb(.012, .011, .0105), rgb(.048, .045, .043), .28, .32)
magma('magmacrack', rgb(.015, .0135, .013), rgb(.065, .060, .057), .68, .52)
# across: how hot (0 the cold ridge, 1 the bottom of the groove), eaten into by noise that runs along
y, x = np.mgrid[0:N, 0:N] / N; g1, g2 = noise(N, 4, 60, 541, .6), noise(N, 60, 500, 542, .4); h = np.clip(x + (g1 - .5) * .42 + (g2 - .5) * .22, 0, 1); heat = S(.36, 1.05, h) ** 1.5 * (1 - S(.02, 0, x)); crust = S(.45, .25, h)
save('lavaflow', rgb(.030, .026, .025) * (.55 + .9 * g2)[..., None] + rgb(.055, .052, .050) * (crust * g1)[..., None], np.clip(.38 + .25 * g2 - .12 * crust, .1, 1), heat, 0 * x, 1.)
# a pool of it, 26 cm a tile: glowing streams that wind between thin skins of crust, seamless
f1, f2, f3 = noise(N, 2, 9, 561, .8), noise(N, 4, 22, 562, .8), noise(N, 12, 90, 563, .7); band = .5 + .5 * np.sin(2 * pi_ * (2 * x + 1.5 * f1 + 1.1 * f2 + .22 * f3)); skin = S(.80, 1.0, band) * S(.42, .66, noise(N, 3, 14, 564, .9)); veins = np.exp(-(cells(150, 571, .05) / .10) ** 2)
glow = np.clip(1.04 - .40 * band - .08 * f3 - .50 * skin * (1 - .75 * veins), .10, 1)
save('lavapool', mixc(rgb(.075, .018, .008), rgb(.022, .016, .014), skin), np.clip(.36 + .30 * skin + .15 * g2, .1, 1), glow, skin * 9 + f3 * 3 - veins * skin * 5, 1.)
# burnt red cloth, 0.8 m a tile
T = 760; iu, iv = x * T, y * T; over = (np.floor(iu) + np.floor(iv)) % 2; th = np.where(over > 0, np.abs(np.sin(iu * np.pi)), np.abs(np.sin(iv * np.pi))); slub = noise(N, 3, 300, 551, .7); burn = S(.52, .72, noise(N, 2, 24, 552, .7)); crease = noise(N, 6, 60, 553, .7)
save('bloodcloth', mixc(rgb(.052, .0062, .0050) * ((.35 + .75 * th) * (.55 + .9 * slub))[..., None], rgb(.009, .006, .0055), burn * .75), np.clip(.80 + .1 * slub, 0, 1), 0., th * 1.6 + crease * 10 + slub * 2, .9)
