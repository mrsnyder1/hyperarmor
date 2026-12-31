"""Textures of the stone golem: one dark wet stone in four coats (bare, mossy, with ochre lichen, pale where it is chipped). They share their relief, so that they meet without a seam. usage: bake_golem.py out_dir"""
import os, sys, numpy as np
src = open(os.path.dirname(os.path.abspath(__file__)) + '/bake_gold.py', encoding='utf8').read(); src = src[src.index('src = '):src.index("aged('oldgold'")]
__file__ = os.path.abspath(__file__).replace('bake_golem', 'bake_gold'); exec(src)
ridge = lambda lo, hi, seed, p=.8: 1 - np.abs(noise(N, lo, hi, seed, p) - .5) * 2
hew = noise(N, 3, 26, 701, .9); grit = noise(N, 60, 420, 702, .35); sand = noise(N, 260, 1000, 703, .1); veins = S(.965, .995, ridge(3, 40, 704, .9)) * S(.42, .62, noise(N, 2, 10, 705, 1.)); cracks = S(.985, .998, ridge(4, 60, 706, 1.)) * S(.45, .6, noise(N, 3, 14, 707, 1.)); pits = S(.72, .86, noise(N, 50, 260, 708, .4)) * S(.4, .65, noise(N, 3, 18, 709, .9))
relief = hew * 13 + ridge(5, 60, 710, 1.1) * 6 + mid * 2.5 + grit * 1.3 + sand * .7 - cracks * 5 - pits * 3.2; damp = S(.35, .68, noise(N, 2, 22, 711, .9) * .7 + fine * .3)
def stone(name, a, b, r0, r1, coat=None, cover=None, rough=.0, bump=0.):
    col = mixc(np.broadcast_to(a, (N, N, 3)) * (.72 + .56 * mid)[..., None] * (.86 + .28 * grit)[..., None], b, .55 * S(.35, .75, hew)); col = mixc(col, rgb(.36, .37, .35), veins * .35); col = col * (1 - .75 * np.maximum(cracks, pits * .8))[..., None]; rg = np.clip(r0 + (r1 - r0) * (1 - damp) + .10 * (sand - .5) + .15 * pits, .08, 1); h = relief
    if coat is not None:
        c0, c1 = coat; col = mixc(col, mixc(np.broadcast_to(c0, (N, N, 3)) * (.55 + .9 * grit)[..., None], c1, S(.4, .7, fine * .5 + mid * .5)), cover); rg = np.clip(rg + rough * cover, 0, 1); h = h + cover * (sand * 3 + grit * 3) * bump
    save(name, col, rg, 0., h, 1.)
stone('golemrock', rgb(.034, .037, .037), rgb(.062, .066, .063), .13, .40)
stone('golemgreen', rgb(.034, .040, .031), rgb(.060, .070, .048), .26, .55, (rgb(.045, .075, .016), rgb(.085, .120, .028)), S(.40, .62, noise(N, 3, 60, 721, .6) * .75 + grit * .25) * .85, .25, 1.)
stone('golemochre', rgb(.044, .042, .034), rgb(.074, .068, .048), .28, .58, (rgb(.150, .088, .014), rgb(.225, .145, .030)), S(.48, .63, noise(N, 8, 130, 722, .55) * .7 + grit * .3) * .85, .25, .8)
stone('golempale', rgb(.120, .127, .120), rgb(.190, .198, .185), .24, .50)
