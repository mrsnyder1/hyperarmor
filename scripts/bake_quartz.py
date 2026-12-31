"""The one picture the quartz knight needs: his tabard of smoky glass, clouds and long cracks in it, a gold vein down one edge. usage: bake_quartz.py out_dir"""
import os, sys, numpy as np
here = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, here); from scrolls import *
src = open(here + '/bake_gold.py', encoding='utf8').read(); src = src[src.index('src = '):src.index("aged('oldgold'")]
__file__ = here + '/bake_gold.py'; exec(src)
from scipy.spatial import cKDTree
from scipy.ndimage import map_coordinates
W, H, LEN = 768, 3072, .78; v, u = np.mgrid[0:H, 0:W] / np.array([H, W]).reshape(2, 1, 1); X, Y = (u - .5) * 2 * (.096 + .012 * v), v * LEN
n = lambda lo, hi, s, p=.9: cv2.resize(noise(N, lo, hi, s, p), (H, H))[:, :W]
def cracks(count, seed, bend):
    g = np.random.default_rng(seed); p = np.stack([g.uniform(-.2, .2, count), g.uniform(-.1, .9, count) * .55], 1); q = np.stack([X + bend * (n(2, 14, seed + 1) - .5), Y * .55 + bend * (n(2, 14, seed + 2) - .5)], -1).reshape(-1, 2); d, _ = cKDTree(p).query(q, k=2, workers=-1); return (d[:, 1] - d[:, 0]).reshape(H, W)
c1, c2, c3, c4 = n(1, 7, 31, 1.), n(5, 50, 32), n(40, 420, 33, .5), n(2, 12, 34, 1.)
col = mixc(np.broadcast_to(rgb(.030, .024, .021), (H, W, 3)), rgb(.105, .092, .085), S(.35, .80, .6 * c1 + .4 * c2)); veil = S(.52, .80, .55 * c4 + .30 * c2 + .15 * c3) * (.25 + .75 * v ** 1.3); col = mixc(col, rgb(.50, .54, .54), np.clip(veil * .85, 0, 1))
e1, e2 = cracks(26, 41, .10), cracks(120, 42, .05); fray = .4 + 1.4 * n(60, 400, 35, .4); on = S(.46, .60, n(2, 9, 36, .9)); k = np.maximum(S(.0024, .0002, e1 / fray) * on, S(.0012, .0001, e2 / fray) * S(.56, .68, n(3, 15, 37, .9)) * .8); halo = np.exp(-np.maximum(e1, 0) / .010) * on; col = mixc(col, rgb(.42, .44, .43), np.clip(halo * .45, 0, 1)); col = mixc(col, rgb(.86, .87, .84), np.clip(k, 0, 1))
side = (.096 + .012 * v) - np.abs(X); band = S(.0150, .0130, side); col = mixc(col, rgb(.52, .56, .56), band * (.45 + .3 * c2)); line_ = S(.0011, .0003, np.abs(side - .0160)); col = mixc(col, rgb(.75, .77, .75), line_ * .8)
gold = S(.0075, .001, np.abs(np.where(X > 0, side, 9) - .0215 - .010 * (c4 - .5))) * S(.50, .60, .5 * n(8, 90, 38, .8) + .5 * c3) + S(.68, .74, c3 * .6 + c4 * .4) * .5 * (X > 0); gold = np.clip(gold, 0, 1); col = mixc(col, rgb(.62, .40, .19), gold)
save('smokeglass', np.clip(col, 0, 1), np.clip(.045 + .10 * veil + .28 * k + .20 * gold, .03, 1), np.clip(gold, 0, 1) * .9, wave_ if 'wave_' in globals() else blur(c2.astype(np.float32), 8) * 5 + blur(k.astype(np.float32), 1.) * .8 + gold * .8, .8)
