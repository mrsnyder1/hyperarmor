"""Textures of the gold paladin, apart from the others so those stay bit-identical. usage: bake_gold.py out_dir"""
import re, os, sys, numpy as np, cv2
src = open(os.path.dirname(os.path.abspath(__file__)) + '/bake_textures.py', encoding='utf8').read(); exec(src[:src.index("N = 1024")])      # only its helpers
rng = np.random.default_rng(77); N = 2048
def scratches(n, count, seed, lo, hi, spread=9., wmax=1.1):
    """bundles of scratches: many short strokes that run nearly the same way"""
    r = np.random.default_rng(seed); a = np.zeros((n, n), np.float32)
    for i in range(count):
        p = r.uniform(0, n, 2); w = r.uniform(0, np.pi)
        for j in range(int(r.integers(1, 9))):
            q0 = p + r.normal(0, spread, 2); L = np.exp(r.uniform(np.log(lo), np.log(hi))); q1 = q0 + L * np.array([np.cos(w + r.normal(0, .10)), np.sin(w + r.normal(0, .10))]); s = float(r.uniform(.15, 1) ** 1.5); lay = None
            for ox in (-n, 0, n):
                for oy in (-n, 0, n):
                    b = [int(min(q0[0], q1[0]) + ox) - 3, int(min(q0[1], q1[1]) + oy) - 3, int(max(q0[0], q1[0]) + ox) + 4, int(max(q0[1], q1[1]) + oy) + 4]; x0, y0, x1, y1 = max(b[0], 0), max(b[1], 0), min(b[2], n), min(b[3], n)
                    if x0 >= x1 or y0 >= y1: continue
                    t = np.zeros((y1 - y0, x1 - x0), np.float32); cv2.line(t, tuple(int((v + o - c) * 16) for v, o, c in zip(q0, (ox, oy), (x0, y0))), tuple(int((v + o - c) * 16) for v, o, c in zip(q1, (ox, oy), (x0, y0))), s, 1 if r.random() < .8 else 2, cv2.LINE_AA, 4); a[y0:y1, x0:x1] = np.maximum(a[y0:y1, x0:x1], t)
    return a
sc = scratches(N, 800, 5, 14, 210); hair = scratches(N, 1500, 6, 20, 360, 30.) * .6
big = noise(N, 2, 11, 301, .9); mid = noise(N, 9, 70, 302, .8); fine = noise(N, 60, 700, 303, .3); wave = noise(N, 1, 6, 304, 1.); pit = S(.80, .92, noise(N, 120, 600, 305, .2))
rub = noise(N, 12, 420, 306, .6); rub = cv2.resize(rub[:, :N // 8], (N, N)); rub = np.clip((blur(rub, 1.) - .5) * 1.4 + .5, 0, 1)      # wiped one way
def aged(name, light, dark, cover, r0, r1):
    """polished metal under a broken skin of tarnish: the skin is worn off in flakes and along scratches"""
    skin = .30 * S(cover - .22, cover + .20, big) + .70 * S(cover - .10, cover + .15, big * .52 + mid * .18 + fine * .16 + rub * .14); skin = np.clip(skin * (1 - .9 * sc) * (1 - .55 * hair) * (.62 + .5 * fine) + pit * .4 * S(.35, .6, mid), 0, 1)
    col = mixc(np.broadcast_to(light, (N, N, 3)) * (.86 + .22 * mid)[..., None], dark, skin * .93); col = mixc(col, light * 1.12, np.clip(sc * .8, 0, 1))
    save(name, col, np.clip(r0 + (r1 - r0) * skin + .05 * fine + .10 * hair + .05 * sc, .04, 1), 1 - .12 * skin, blur(skin, 1.5) * -.45 + wave * 9 + blur(mid, 4) * .5 - sc * .55 - hair * .3 - pit * .8, 1.)
aged('oldgold', rgb(.75, .585, .325), rgb(.075, .052, .030), .515, .060, .36)
aged('oldgold_dark', rgb(.46, .335, .165), rgb(.036, .025, .014), .44, .13, .42)
# strap leather, 0.12 m: brown, creased, darker in the pores
M = 1024; from scipy.spatial import cKDTree
r = np.random.default_rng(62); pts = r.uniform(0, M, (5200, 2)); y, x = np.mgrid[0:M, 0:M]; d, _ = cKDTree(np.vstack([pts + [a, b] for a in (-M, 0, M) for b in (-M, 0, M)])).query(np.stack([x.ravel(), y.ravel()], 1), k=2); cell = S(0, 4.2, (d[:, 1] - d[:, 0]).reshape(M, M)); w5 = noise(M, 2, 20, 63, 1); cr = np.abs(noise(M, 4, 30, 64, .8) - .5); crease = 1 - S(0, .025, cr)
save('strap', mixc(rgb(.062, .029, .017) * (.45 + .6 * cell + .7 * (w5 - .5))[..., None], rgb(.15, .085, .05), crease * .30), .40 + .22 * (1 - cell) + .14 * w5, 0., blur(cell, .8) * 1.5 + w5 * 6 - blur(crease, 1.) * 1.2)
# burlap, 0.8 m: 1.75 mm threads, over and under, uneven, with flakes of old gilding still sticking to it
T = 460; y, x = np.mgrid[0:N, 0:N].astype(float); wob = (noise(N, 4, 40, 311, .7) - .5) * 4; u, v = (x + wob) * T / N, (y + np.roll(wob, 311, 0)) * T / N; iu, iv = np.floor(u).astype(int) % T, np.floor(v).astype(int) % T; g = np.random.default_rng(9); wu, wv = .72 + .28 * g.random((T,)), .72 + .28 * g.random((T,))
ru, rv = np.abs(u % 1 - .5) * 2, np.abs(v % 1 - .5) * 2; over = ((iu + iv) % 2).astype(float); hu = np.sqrt(np.maximum(1 - (ru / wu[iu]) ** 2, 0)) * (.55 + .45 * np.cos((v % 1 - .5) * np.pi)) * over; hv = np.sqrt(np.maximum(1 - (rv / wv[iv]) ** 2, 0)) * (.55 + .45 * np.cos((u % 1 - .5) * np.pi)) * (1 - over); h = np.maximum(hu, hv)
tint = np.where(over > 0, g.uniform(.75, 1.2, T)[iu], g.uniform(.75, 1.2, T)[iv]); dirt = noise(N, 1, 9, 312, 1.)
fl = S(.63, .645, noise(N, 4, 60, 313, .9) * .62 + noise(N, 40, 400, 314, .5) * .38) * S(.60, .74, noise(N, 1, 4, 316, .8)); gilt = np.clip(fl * (.55 + .45 * h), 0, 1)
col = rgb(.40, .305, .165) * ((.16 + .84 * h) * tint * (.62 + .75 * dirt))[..., None]
save('burlap', mixc(col, rgb(.78, .60, .33), gilt), mixc((.86 + .08 * fine)[..., None], np.array([.24]), gilt)[..., 0], gilt * .97, h * (1.9 - 1.1 * gilt) + gilt * 1.3 + wave * 4, 1.)
