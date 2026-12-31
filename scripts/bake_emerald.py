"""Textures of the emerald knight, apart from the others so those stay bit-identical. usage: bake_emerald.py out_dir"""
import os, sys, numpy as np
here = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, here); from scrolls import *
src = open(here + '/bake_gold.py', encoding='utf8').read(); src = src[src.index('src = '):src.index("aged('oldgold'")]      # its helpers and noises
__file__ = here + '/bake_gold.py'; exec(src)
from scipy.spatial import cKDTree
from scipy.ndimage import map_coordinates
yy, xx = np.mgrid[0:N, 0:N].astype(float)
def warp(a, dx, dy): return map_coordinates(a, [yy + dy, xx + dx], order=1, mode='wrap')
def cracks(count, seed, width, bend):
    """edges of a broken-glass pattern, bent and fading in and out"""
    g = np.random.default_rng(seed); pts = g.uniform(0, N, (count, 2)); q = np.stack([(xx + bend * (noise(N, 2, 14, seed + 1, 1.) - .5) + .12 * bend * (noise(N, 20, 200, seed + 2, .7) - .5)).ravel(), (yy + bend * (noise(N, 2, 14, seed + 3, 1.) - .5) + .12 * bend * (noise(N, 20, 200, seed + 4, .7) - .5)).ravel()], 1)
    d, i = cKDTree(np.vstack([pts + [a, b] for a in (-N, 0, N) for b in (-N, 0, N)])).query(q % N, k=2, workers=-1); e = (d[:, 1] - d[:, 0]).reshape(N, N); return e, g.random(count)[i[:, 0] % count].reshape(N, N)
def marble(name, seed, lift, veins, teal, r0):
    """deep green stone, clouded in layers, split into blocks of slightly different green, pale cracks between some of them"""
    n = lambda lo, hi, k, s: noise(N, lo, hi, seed + k, s); c1, c2, c3 = n(1, 9, 1, 1.), n(4, 50, 2, .9), n(30, 420, 3, .5)
    flow = warp(n(3, 60, 4, .8), 260 * (n(1, 6, 5, 1.) - .5), 260 * (n(1, 6, 6, 1.) - .5))
    e1, id1 = cracks(26, seed + 10, 3, 260); e2, _ = cracks(120, seed + 20, 2, 130); depth = np.clip(.42 * c1 + .33 * flow + .25 * c2 + .22 * (id1 - .5), 0, 1); depth = S(.36, .82, depth)
    col = mixc(np.broadcast_to(rgb(.0030, .016, .0085), (N, N, 3)), rgb(.013, .125, .050), depth); col = mixc(col, rgb(.030, .30, .105), S(.60, 1., depth) * S(.40, .75, c2) * .85)
    soft = lambda k, lo, hi: warp(n(lo, hi, k, 1.), 150 * (c2 - .5), 150 * (flow - .5)) * .6 + .4 * flow; col = mixc(col, rgb(.010, .070, .078), S(.46, .74, soft(7, 1, 7)) * teal * (.35 + .65 * c3)); col = mixc(col, rgb(.052, .115, .022), S(.54, .80, soft(8, 2, 12)) * .32 * (.3 + .7 * c3))
    glint = S(.66, .86, n(14, 160, 9, .7)) * S(.50, .72, c1); col = mixc(col, rgb(.07, .62, .19), glint * .42 * S(.35, .75, c3))
    spot = S(.86, .95, n(140, 800, 11, .1)) * S(.45, .7, n(4, 30, 12, .8)); col = mixc(col, rgb(.40, .80, .58), spot * .55)
    on1, on2 = S(.50, .64, n(2, 10, 13, .9)), S(.56, .70, n(3, 16, 14, .9)); fray = np.minimum(.35 + 1.5 * n(40, 400, 15, .4), 1.5); e1 = np.maximum(e1, 0) + 9 * S(.9, .97, S(60, 0, e1) * S(.80, .95, n(1, 5, 16, 1.)))
    v = np.maximum(S(5.2, .4, e1 / fray) * on1, S(3.0, .2, e2 / fray) * on2 * .8) * veins; halo = np.exp(-e1 / 26) * on1 * veins
    col = mixc(col, rgb(.05, .42, .16), np.clip(halo * .55, 0, 1)); col = mixc(col, rgb(.50, .82, .64), np.clip(v, 0, 1) * .85)
    save(name, np.clip(col * lift, 0, 1), np.clip(r0 + .10 * v + .03 * c3 * c2 + .05 * spot, .03, 1), .22 + .30 * depth, wave * 5 + blur(v, 1.) * .35 + blur(c2, 6) * 1.2, .8)
marble('emerald', 700, 1.0, .85, .75, .040); marble('emerald_dark', 760, .55, .45, .5, .060); marble('emerald_vein', 820, 1.0, 1.25, .35, .045)
# pale green stone of the blade, streaked along its length (v), frosty
st = noise(N, 12, 500, 871, .6); st = cv2.resize(st[:N // 14], (N, N)); st = np.clip((blur(st, .8) - .5) * 1.5 + .5, 0, 1); cl = noise(N, 2, 30, 872, 1.); hz = S(.55, .85, noise(N, 5, 120, 873, .8))
save('jade', mixc(mixc(np.broadcast_to(rgb(.035, .115, .062), (N, N, 3)), rgb(.20, .36, .24), S(.25, .85, st * .6 + cl * .4)), rgb(.55, .72, .58), S(.72, .95, st) * hz * .8), np.clip(.09 + .16 * hz + .05 * st, .05, 1), .30, blur(st, 1.5) * 1.6 + cl * 5, .8)
# rose gold with a breath of tarnish in the lows
aged('rosegold', rgb(.67, .425, .285), rgb(.17, .075, .040), .66, .055, .26)
# belt leather, 0.16 m
M = 1024; r = np.random.default_rng(562); pts = r.uniform(0, M, (4600, 2)); y, x = np.mgrid[0:M, 0:M]; d, _ = cKDTree(np.vstack([pts + [a, b] for a in (-M, 0, M) for b in (-M, 0, M)])).query(np.stack([x.ravel(), y.ravel()], 1), k=2); cell = S(0, 4.2, (d[:, 1] - d[:, 0]).reshape(M, M)); w5 = noise(M, 2, 20, 563, 1); cr = np.abs(noise(M, 4, 30, 564, .8) - .5); crease = 1 - S(0, .022, cr)
save('umber', mixc(rgb(.050, .033, .025) * (.5 + .55 * cell + .7 * (w5 - .5))[..., None], rgb(.13, .085, .06), crease * .35), .38 + .20 * (1 - cell) + .14 * w5, 0., blur(cell, .8) * 1.4 + w5 * 6 - blur(crease, 1.) * 1.2)
# ---------------------------------------------------------------- embroidered cloth: whole pictures, 0..1 over cape and tabard
BW, PER = .088, .230        # border width and repeat, metres
def border():
    """one repeat of the border, y along the edge, x from the edge inwards; symmetric curls around a wavering stem"""
    K = 4096; m = BW / 2; st = []; y = np.linspace(-.05, PER + .05, 200); st.append((np.stack([m + .013 * np.sin(y / PER * 2 * np.pi), y], 1), np.full(200, .0013)))
    for i in range(2):
        s = 1 if i == 0 else -1; y0 = PER * (.02 + .5 * i); x0 = m + .013 * np.sin(y0 / PER * 2 * np.pi)
        st += sprig((x0, y0), np.pi / 2 - s * .5, .105, s * 5.6, .0021, ((.22, -s), (.42, s), (.62, -s)), size=.30, pw=1.5); st += sprig((x0 + s * .004, y0 + PER * .22), np.pi / 2 + s * .7, .070, -s * 5.2, .0018, ((.35, s),), size=.36, pw=1.5)
        c = np.array([m - s * .020, y0 + PER * .43]); st += [(c + np.array([[0, -.009], [0, 0], [0, .009]]), np.array([.0002, .0036, .0002])), (c + np.array([[-.009, 0], [0, 0], [.009, 0]]), np.array([.0002, .0036, .0002]))]
    return raster(st, int(BW * K), int(PER * K), K, wrap=True), K
BO, BK = border()
def sample(along, inward):
    h, w = BO.shape; return map_coordinates(BO, [(along % PER) * BK, np.clip(inward * BK, 0, w - 1)], order=1, mode='wrap') * ((inward > .010) & (inward < BW - .010))
def cloth(name, W, H, X, Y, side, hem, picture=None):
    """X, Y metres on the cloth; side, hem: metres to those edges"""
    d = np.minimum(side, hem); low = hem < side; pat = np.where(low, sample(X + PER / 2, hem), sample(Y, side)); ln = lambda at, w: S(w + .0009, w, np.abs(d - at))
    twist = .5 + .5 * np.sin((np.where(low, X, Y) + d * .8) / .0052 * 2 * np.pi); cordy = S(.0062, .0050, d); gold = np.maximum.reduce([pat, ln(.0105, .0010), ln(BW - .004, .0013), ln(BW - .0085, .0005), cordy * (.45 + .55 * twist)])
    if picture is not None: gold = np.maximum(gold, picture * (d > BW * .2))
    g = np.random.default_rng(5); th = .00105; iu, iv = X / th, Y / (th * .8); rib = .5 + .5 * np.cos(iv * 2 * np.pi); weave = rib * (.72 + .28 * np.cos(iu * 2 * np.pi + np.pi * np.floor(iv))); slub = np.interp(Y.ravel(), np.linspace(0, 2, 2000), g.uniform(.78, 1.18, 2000)).reshape(Y.shape)
    n1 = cv2.resize(noise(1024, 1, 9, 911, 1.), (W, H)); n2 = cv2.resize(noise(1024, 20, 300, 912, .5), (W, H)); inner = S(BW - .003, BW, d)
    base = mixc(np.broadcast_to(rgb(.0075, .052, .029), (H, W, 3)), rgb(.014, .098, .056), inner) * ((.55 + .5 * weave) * slub * (.75 + .5 * n1))[..., None]; stitchy = .72 + .28 * np.sin((X + Y) / .0011 * 2 * np.pi)
    save(name, mixc(base, rgb(.60, .435, .235) * stitchy[..., None], np.clip(gold, 0, 1) * (.88 + .12 * n2)), np.clip(.80 - .06 * n2 - .42 * gold, .2, 1), np.clip(gold, 0, 1) * .72, weave * .9 * (1 - gold) + blur(gold.astype(np.float32), 1.2) * 2.2 + stitchy * gold * .7 + twist * cordy * 2., .9)
def cape():
    W, H = 2048, 2816; v, u = np.mgrid[0:H, 0:W] / np.array([H, W]).reshape(2, 1, 1) + 1e-6; half = .225 + (.56 - .225) * v ** .8; X, Y = (u - .5) * 2 * half, v * 1.56; cloth('emcape', W, H, X, Y, half - np.abs(X), 1.56 - Y)
def tabard():
    """the hem runs to a point; a palmette grows out of it"""
    W, H = 640, 2560; L, w0 = .80, .094; v, u = np.mgrid[0:H, 0:W] / np.array([H, W]).reshape(2, 1, 1) + 1e-6; half = w0 + .010 * v; X, Y = (u - .5) * 2 * half, v * L; k = .62; hem = (L * (1 - .085 * np.abs(2 * u - 1)) - Y) / np.sqrt(1 + .40)
    global BW; old = BW; m = candelabra(.150, .0022, 2); px = 3000; P = []
    for s in (1, -1):
        for y0, l, t, w_ in ((.004, .125, 5.4, .0017), (.050, .105, 5.6, .0015), (.092, .078, 5.4, .0013)): P += sprig((0, y0), np.pi / 2 - s * .55, l, -s * t, w_, ((.22, s), (.45, s)), size=.24, pw=1.45); P += leaf((s * .004, y0 + .016), np.pi / 2 - s * .18, l * .36, s * .5, w_ * 2.0, 2)
    y = np.linspace(.0, .205, 60); P += [(np.stack([0 * y, y], 1), .0012 + 0 * y)]
    for c, h in ((.150, .014), (.186, .010), (.212, .007)): P += [(np.array([[0, c - h], [0, c], [0, c + h]]), np.array([.0002, h * .42, .0002]))]
    arch = np.stack([np.linspace(-1, 1, 80) * .052, .132 + .035 * np.cos(np.linspace(-1, 1, 80) * np.pi / 2) ** .5 * 1.], 1); PW, PH = int(.20 * px), int(.25 * px); pic = raster(P, PW, PH, px, (.10, .01)); Ym = L - Y; pic = map_coordinates(pic, [(Ym - .040 + .01) * px, (X + .10) * px], order=1, mode='constant')
    BW = .052; cloth('emtabard', W, H, X, Y, half - np.abs(X), hem, pic); BW = old
cape(); BO = cv2.resize(BO, (int(.052 * BK), int(PER * BK)), interpolation=cv2.INTER_AREA); tabard()
# the cloth's back and the lining
