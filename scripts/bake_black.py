"""Textures of the black knight, apart from the others so those stay bit-identical. usage: bake_black.py out_dir"""
import os, sys, numpy as np
src = open(os.path.dirname(os.path.abspath(__file__)) + '/bake_gold.py', encoding='utf8').read(); src = src[src.index('src = '):src.index("aged('oldgold'")]      # its helpers and noises, none of its pictures
__file__ = os.path.abspath(__file__).replace('bake_black', 'bake_gold'); exec(src)
sc2 = scratches(N, 420, 15, 20, 260); nick = S(.86, .93, noise(N, 60, 340, 405, .3)) * S(.50, .68, noise(N, 3, 16, 406, 1.))
def black(name, base, worn_, cover, r0, r1):
    """mirror-black steel: wiped oil in the lows, paler where it has been rubbed down, bright scratches and nicks"""
    w = np.clip(S(cover, cover + .24, big * .5 + mid * .3 + rub * .2) * (.45 + .75 * fine), 0, 1); s = np.clip(np.maximum(sc2, sc * .7), 0, 1)
    col = mixc(np.broadcast_to(base, (N, N, 3)) * (.75 + .5 * mid)[..., None], worn_, w * .75); col = mixc(col, rgb(.34, .32, .31), np.clip(s * .50 + nick * .35 + hair * .06, 0, 1))
    save(name, col, np.clip(r0 + (r1 - r0) * w + .06 * fine + .10 * hair + .10 * s + .12 * nick, .04, 1), 1., wave * 10 + blur(mid, 4) * .5 - s * .6 - hair * .25 - nick * .9 - blur(w, 2) * .3, 1.)
black('blacksteel', rgb(.021, .0195, .0195), rgb(.075, .069, .066), .54, .045, .30)
black('blacksteel_dark', rgb(.014, .0125, .012), rgb(.044, .038, .034), .50, .11, .40)
# trimming gold, darker and redder than the paladin's
aged('trimgold', rgb(.50, .325, .135), rgb(.045, .027, .014), .50, .085, .40)
# embossed brocade, 0.56 m a tile, mirrored left and right: fans of raised ribs that curl over each other
y, x = np.mgrid[0:N, 0:N] / N; mx = np.minimum(x, 1 - x) * 2; H = np.zeros((N, N)); edge = np.zeros((N, N)); g = np.random.default_rng(21); fans = []
for j in range(6):
    for i in range(3): fans.append(((i + .5 * (j % 2)) / 2.5, (j + g.uniform(-.2, .2)) / 6, g.uniform(-1.0, 1.0) + (1 if i % 2 else -1) * .7, g.uniform(.23, .34), g.uniform(3, 7) * (1 if (i + j) % 2 else -1)))
for cx, cy, phi, L, curl in fans:
    for oy in (-1, 0, 1):
        dx, dy = (mx - cx) * .5, y - cy - oy; r = np.hypot(dx, dy); th = (np.arctan2(dx, -dy) - phi - curl * r + np.pi) % (2 * np.pi) - np.pi; w = 1.05 * np.sqrt(np.clip(1 - (r / L) ** 2, 0, 1)) * S(0, .05, r) + .02; q = np.abs(th) / w; on = S(1.0, .93, q) * (r < L); n = 9
        rib = (.5 + .5 * np.cos(th / w * np.pi * n)) ** .8 * (1 - .35 * q ** 2) * S(0, .03, r); h = .35 + .65 * rib; H = H * (1 - on) + h * on; e = S(.80, .90, q) * on; edge = np.maximum(edge * (1 - on), e)
T = 640; iu, iv = x * T, y * T; weave = .5 + .5 * np.sin((iu + iv) * 2 * np.pi / 2) * np.cos((iu - iv) * np.pi / 2); crease = noise(N, 30, 180, 411, .8); dust = noise(N, 1, 8, 412, 1.); H = np.clip(H, 0, 1)
gl = np.clip(edge * .42 + S(.80, 1., H) * .20, 0, 1) * S(.30, .65, fine * .4 + dust * .6)
save('damask', mixc(rgb(.034, .033, .037) * ((.45 + .8 * H) * (.75 + .4 * dust) * (.8 + .3 * weave))[..., None], rgb(.40, .27, .13), gl), np.clip(.62 - .22 * H + .10 * crease - .16 * gl, .2, 1), np.clip(.20 * H + .75 * gl, 0, 1), blur(H, 1.6) * 9 + crease * 4.5 * (1 - .5 * H) + weave * .5 + edge * 2, .9)
# black harness leather, 0.16 m
M = 1024; from scipy.spatial import cKDTree
r = np.random.default_rng(162); pts = r.uniform(0, M, (4200, 2)); yy, xx = np.mgrid[0:M, 0:M]; d, _ = cKDTree(np.vstack([pts + [a, b] for a in (-M, 0, M) for b in (-M, 0, M)])).query(np.stack([xx.ravel(), yy.ravel()], 1), k=2); cell = S(0, 4.2, (d[:, 1] - d[:, 0]).reshape(M, M)); w5 = noise(M, 2, 20, 163, 1); cr = np.abs(noise(M, 4, 30, 164, .8) - .5); crease = 1 - S(0, .02, cr)
save('blackstrap', mixc(rgb(.020, .016, .014) * (.5 + .6 * cell + .8 * (w5 - .5))[..., None], rgb(.095, .068, .050), crease * .45), .34 + .22 * (1 - cell) + .16 * w5, 0., blur(cell, .8) * 1.4 + w5 * 6 - blur(crease, 1.) * 1.3)
