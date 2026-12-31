"""The winged paladin: smooth plates of old, scratched gold with rolled rims, winged helm, studded straps, burlap cape, slim sword. usage: gold.py out.pkl
Same joints and space as samurai.py and knight.py, whose surfaces and cutting tools it borrows."""
import sys, numpy as np
from armorlib import *
import armorlib, samurai as sm, knight as kn
from samurai import SH, EL, WR, HI, KN, AN, tor, cyl, orient, mail
from knight import tk, hip, helm, line, spike, PANELS
G, E, R, L, M_ = 'oldgold', 'oldgold_dark', 'goldrim', 'leather', 'goldmail'; rad = np.radians; pi = np.pi; X0 = np.array([1., 0, 0])
kn.C, kn.D, kn.U, kn.K = R, G, L, E
BONES = {k: v for k, v in kn.BONES.items() if k != 'greatsword'}; BONES.update(longsword=V3(0, 0, 0), cape=V3(0, 1.425, -.165))
ls = lambda n: np.linspace(0, 1, n)
_n = [0]
def shift(m):
    """every plate gets its own piece of the scratched texture"""
    _n[0] += 1; g = np.random.default_rng(_n[0]); a = g.uniform(0, 2 * pi) if g.random() < .5 else 0; c, s = np.cos(a), np.sin(a); m = dict(m); m['UV'] = m['UV'] @ np.array([[c, -s], [s, c]]) + g.uniform(0, 1, 2); return m
def pl(f, nu, nv, bone, axis, r=.0026, mat=G, th=.0032, closed=False, edges='all', rimmat=R):
    """a plate over u,v in 0..1 with a rolled rim"""
    P = surf(f, ls(nu), ls(nv)); add(shift(sheet(P, th, mat, axis, closed=closed)), bone)
    if not r: return
    N = grid_normals(P, closed); N = N if (N * (P - np.asarray(axis, float))).sum() > 0 else -N; Q = P - N * th * .4; e = dict(v0=Q[:, 0], v1=Q[:, -1], u0=Q[0], u1=Q[-1])
    if closed:
        for k in ('v0', 'v1') if edges == 'all' else edges: p = e[k].copy(); p[-1] = p[0]; add(tube(p, r, rimmat, 10, closed=True, caps=False), bone)
    elif edges == 'all':
        p = np.vstack([e['v0'], e['u1'][1:], e['v1'][::-1][1:], e['u0'][::-1][1:]]); d = np.concatenate([[True], np.linalg.norm(np.diff(p, axis=0), axis=1) > 1e-5]); p = p[d]; p = resample(p, max(int(length(p) / .006), 24)); add(tube(p, r, rimmat, 10, closed=True, caps=False), bone)
    else:
        for k in edges: add(tube(e[k], r, rimmat, 10), bone)
def free(f, segs, bone, axis, step=.011, r=.0026, mat=G, th=.0032, seed=1, scale=None, open_=(), lift=0.):
    """a plate of any outline, smooth"""
    out = kn.cut(f, segs, None, axis, step=step, th=th, rim=r, mat=mat, rimmat=R, seed=seed, bstep=.006, open_=open_, scale=scale, lift=lift); m = shift(out[0]); m['flat'] = False; add([m] + out[1:], bone)
def eng(f, pts, bone, axis, r=.0018, lift=.0004, n=50): line(f, pts, bone, axis, r, R, lift, n, taper=True)
def stud(f, uv, bone, axis, r=.0040, h=.0030, mat=R, lift=.0004):
    q = np.array(uv, float); add(studs(f, q[:, 0], q[:, 1], axis, mat, r, h, 14, 4, .22, lift), bone)
def rondel(P, N, r, bone, up=(0, 1, 0), mat=G):
    """the round shoulder boss: rolled rim, dished ring, cone in the middle"""
    p = [(r, 0), (r * 1.02, r * .10), (r * .97, r * .20), (r * .88, r * .22), (r * .82, r * .12), (r * .66, r * .06), (r * .46, r * .12), (r * .40, r * .20), (r * .33, r * .22), (r * .27, r * .16), (r * .10, r * .34), (0, r * .37)]; q = spline(np.c_[np.array(p), np.zeros(len(p))], 60)[:, :2]
    add(orient([shift(revolve(q, mat, 72)), xform(torus(r * .985, r * .055, R, 60, 10), np.array([[1, 0, 0], [0, 0, 1], [0, -1, 0]]), (0, r * .11, 0)), xform(torus(r * .37, r * .032, R, 40, 8), np.array([[1, 0, 0], [0, 0, 1], [0, -1, 0]]), (0, r * .20, 0))], P, N, up), bone)
def chain(p, bone, s=.0052, t=.0014, mat=R):
    n = max(int(length(p) / (s * 1.55)), 2); q = resample(np.asarray(p, float), n); T, a, b = frames(q, (0, 0, 1)); base = xform(torus(1., t / s, mat, 14, 6), np.diag([1.25, .85, 1.]) * s); w = np.where(np.arange(n) % 2, 1, -1)[:, None] * .75; Y = a * np.cos(w) + b * np.sin(w); add(scatter(base, q, T, Y, np.cross(T, Y), mat), bone)

# ============================================================ HEAD
HA = (0, 1.64, .006)
def hh(a, y, o=0.):
    """helmet: egg-shaped dome, flat strip down the face with bevelled cheeks"""
    q = np.abs((a + pi) % (2 * pi) - pi); y = np.asarray(y, float); up = np.clip((y - 1.690) / .1635, 0, 1); k = np.sqrt(np.maximum(1 - up ** 2.15, 0)); rx = np.interp(y, [1.48, 1.56, 1.66, 1.70], [.098, .107, .114, .115]) * k + o; rz = np.interp(y, [1.48, 1.56, 1.66, 1.70], [.134, .134, .130, .128]) * k + o
    e = 2.25; s, c = np.sin(a), np.cos(a); m = (np.abs(s / np.maximum(rx, 1e-5)) ** e + np.abs(c / np.maximum(rz, 1e-5)) ** e) ** (-1 / e); low = smooth(1.70, 1.64, y); ridge = .0105 * np.exp(-(q / .085) ** 1.3) * k * (1 - low) + low * (.012 * smooth(.62, .16, q)) + .0045 * np.exp(-((q - pi) / .10) ** 2) * k * (1 - low); m = m + ridge
    return np.stack([s * m, y + 0 * m, c * m + .004], -1)
def head():
    B = 'head'
    add(sdf_mesh(lambda X, Y, Z: sd_ellipsoid(X, Y, Z, (0, 1.665, -.002), (.092, .135, .106)), (-.10, 1.52, -.12), (.10, 1.81, .12), .006, 'void'), 'headc'); add(revolve([(.066, 1.41), (.063, 1.46), (.066, 1.56)], L, 48), 'headc')
    for y in (1.462, 1.478, 1.494): add(xform(torus(.0655, .0050, L, 48, 8), np.array([[1, 0, 0], [0, 0, 1], [0, -1, 0]]), (0, y, 0)), 'headc')
    # dome with the brow that dives between the eyes
    q = lambda a: np.abs((a + pi) % (2 * pi) - pi); brow = curve([0, .06, .16, .36, .62, .84, 1.10, 1.5, 2.2, pi], [1.618, 1.640, 1.6625, 1.678, 1.6955, 1.704, 1.700, 1.680, 1.655, 1.645])
    f = lambda u, v: (lambda a: hh(a, brow(q(a)) + (1.853 - brow(q(a))) * np.sin(np.minimum(v, .9985) * pi / 2), .0050 + .0040 * np.exp(-((1 - v) / .02) ** 2) * 0 + .0045 * smooth(.10, 0., v) * smooth(1.2, .7, q(a))))((u * 2 - 1) * pi)
    pl(f, 241, 60, B, HA, .0030, edges=('v0',), closed=True); d = lambda a, y: hh(a, y, .0052)
    for s in (1, -1):
        g = lambda a, y: hh(a * s, y); g5 = lambda a, y: hh(a * s, y, .0052)
        eng(g5, [(.07, 1.660), (.16, 1.715), (.36, 1.765), (.62, 1.800), (1.05, 1.822)], B, HA, .0022); eng(g5, [(.84, 1.712), (.98, 1.745), (1.02, 1.780), (.95, 1.815)], B, HA, .0018); eng(g5, [(1.75, 1.675), (1.9, 1.74), (2.0, 1.80)], B, HA, .0018)
        # face: from the middle strip round to the ear, with the slit left open under the brow
        free(g, [[(0, 1.640), (0, 1.484)], [(0, 1.484), (.17, 1.488), (.50, 1.503), (.86, 1.500)], [(.86, 1.500), (1.02, 1.545), (1.16, 1.60), (1.24, 1.70)], [(1.24, 1.70), (.98, 1.699), (.80, 1.690)], [(.80, 1.690), (.60, 1.672), (.38, 1.655), (.14, 1.641), (0, 1.640)]], B, HA, step=.007, r=.0026, scale=(.125, 1.), open_=(0,), seed=3)
        eng(g, [(.165, 1.638), (.165, 1.56), (.165, 1.490)], B, HA, .0024); line(g, [(.80, 1.688), (.60, 1.670), (.38, 1.6535), (.14, 1.6395)], B, HA, .0030, R, .0015)
        eng(g, [(.40, 1.500), (.41, 1.540), (.52, 1.578), (.75, 1.592), (1.02, 1.584)], B, HA, .0024); eng(g, [(.56, 1.504), (.57, 1.530), (.68, 1.552), (.90, 1.553)], B, HA, .0018); eng(g, [(.42, 1.650), (.46, 1.612), (.60, 1.596)], B, HA, .0016)
        stud(g, [(.48, 1.515), (.95, 1.535), (1.12, 1.65)], B, HA, .0034)
        # back of the head and neck
        free(g, [[(1.02, 1.512), (1.6, 1.500), (2.4, 1.486), (pi, 1.480)], [(pi, 1.480), (pi, 1.662)], [(pi, 1.662), (2.2, 1.670), (1.5, 1.694), (1.16, 1.700)], [(1.16, 1.700), (1.10, 1.60), (1.02, 1.512)]], B, HA, step=.010, r=.0026, scale=(.118, 1.), open_=(1, 2), seed=4)
        for y in (1.535, 1.585): eng(g, [(1.35, y + .012), (2.2, y), (pi, y - .004)], B, HA, .0020)
        # ear disc and the wing: a fan of ridged blades, the foremost the longest, short rays below
        c = V3(.121 * s, 1.655, -.004); o = V3(s, 0, 0); rondel(c, (s, .02, .10), .027, B)
        fan = [(13, .375, .0165), (19, .325, .0160), (26, .275, .0155), (34, .228, .0150), (43, .185, .0145), (54, .150, .0135), (67, .122, .0120), (82, .100, .0100), (98, .085, .0080), (114, .078, .0062), (129, .076, .0055), (143, .080, .0052), (156, .088, .0050)]
        for i, (deg, l, w) in enumerate(fan):
            t = rad(deg); up = np.array([0, np.cos(t), -np.sin(t)]); side = np.array([0, np.sin(t), np.cos(t)]); h = ls(40); out = .003 + .0016 * (len(fan) - i) * .5 + .050 * (h * l / .375) ** 1.5 * (deg < 60) + .012 * h
            wd = w * .80 * (.55 + .45 * smooth(0, .45, h)) * (1 - .97 * np.clip((h - .86) / .14, 0, 1) ** 1.25); p = c + up * (.018 + l * h)[:, None] + side * (-.012 * np.sin(h * pi * .5) * (deg < 60) + .75 * w * smooth(.84, 1, h))[:, None] + o * out[:, None]
            tip = kn.flat(tube(p, np.maximum(wd * .20, .0005), G if i % 2 == 0 else E, 4, r2=wd, up=(s, 0, 0))); add(shift(tip), B); T, a, b = frames(p, (s, 0, 0))
            for e in (1, -1): add(tube(p + b * (wd * e * .96)[:, None], np.maximum(.0016 * (1 - .6 * h), .0005), R, 8), B)
            if deg < 100: add(tube(p[2:-3] + a[2:-3] * (wd[2:-3] * .20)[:, None], .0013 * (1 - .7 * h[2:-3]), R, 6), B)
        # root plate that binds the blades behind the disc
        rp = lambda u, v: (lambda t, r: c + np.stack([s * (.0085 + .004 * np.sin(v * pi)) + 0 * t, np.cos(t) * r, -np.sin(t) * r], -1))(rad(4 + 84 * u), .024 + .034 * v * (1 - .25 * u)); pl(rp, 21, 7, B, c - o * .05, .0017)

# ============================================================ TORSO
TA = (0, 1.2, 0)
def torso():
    B = 'body'
    add(sheet(surf(lambda u, v: tor(u * 2 * pi, .93 + .52 * v, -.004), ls(97), ls(50)), .003, L, TA, closed=True), 'bodyc'); add(revolve([(.120, 1.440), (.090, 1.452), (.068, 1.462), (.062, 1.50)], L, 48), 'bodyc')
    # smooth upper chest
    for s in (1, -1):
        f = lambda a, y: tk(a * s, y, .004)
        free(f, [[(0, 1.400), (.28, 1.412), (.80, 1.432)], [(.80, 1.432), (1.06, 1.390), (1.22, 1.320), (1.50, 1.268)], [(1.50, 1.268), (1.50, 1.232)], [(1.50, 1.232), (1.18, 1.236), (.86, 1.262), (.62, 1.306), (.32, 1.336), (0, 1.346)], [(0, 1.346), (0, 1.400)]], B, TA, step=.013, r=.0032, scale=(.19, 1.), open_=(4,), seed=30)
        eng(f, [(.74, 1.420), (.80, 1.360), (.98, 1.305), (1.30, 1.255)], B, TA, .0024); stud(f, [(.94, 1.395), (1.08, 1.340), (1.24, 1.290)], B, TA, .0045)
    # ribs: each lame laps over the next, arching up to the middle, with cusped and riveted ends over the flank plates
    def lap(top, bottom, a0, a1, o0, o1, sg=1):
        def f(u, v): a = lerp(a0(v) if callable(a0) else a0, a1(v) if callable(a1) else a1, u); t, b = top(a), bottom(a); return tk(a * sg, t + (b - t) * v, lerp(o0, o1, v) + .0022 * np.sin(v * pi))
        return f
    n = 7; cusp = lambda v: .74 + .155 * np.sin(np.clip(v * 1.12, 0, 1) * pi) ** .8 - .02 * v
    for s in (1, -1):
        for k in range(6):
            t = lambda a, k=k: 1.270 - .0410 * k - .085 * (a - .7) ** 1.15 - .012 * k * (a - .7) if True else 0; aa = lambda a, k=k: t(np.maximum(a, .7), k)
            g = lap(aa, lambda a, k=k: aa(a, k) - .054, .62, 1.62, -.0085, -.0015, s); pl(g, 41, 9, B, TA, .0022, mat=G if k % 2 else E, edges=('v1',))
            stud(lambda a, y: tk(a * s, y, -.0015), [(1.46, float(aa(np.array([1.46]), k)[0]) - .030)], B, TA, .0036)
    for k in range(n):
        c = lambda a, k=k: 1.352 - .0415 * k - (.066 + .002 * k) * (np.abs(a) / .8) ** 1.7 + .010 * np.exp(-(np.abs(a) / .07) ** 1.3) * -1
        g = lap(c, lambda a, k=k: c(a, k) - .0560, lambda v: -cusp(v), cusp, -.0035, .0040); pl(g, 101, 13, B, TA, .0027, edges=('v1', 'u0', 'u1'))
        for s in (1, -1): stud(lambda a, y: tk(a * s, y, .0028), [(.785, float(c(np.array([.785]), k)[0]) - .026), (.69, float(c(np.array([.69]), k)[0]) - .040)], B, TA, .0042, .0034)
    line(lambda a, y: tk(a, y, .0045), [(0, 1.345), (0, 1.20), (0, 1.055)], B, TA, .0030, R, .001)
    # back
    for s in (1, -1):
        g = lambda a, y: tk((pi - a) * s, y, .002); free(g, [[(0, 1.432), (.45, 1.435), (.80, 1.425)], [(.80, 1.425), (1.00, 1.36), (1.12, 1.29), (1.52, 1.250)], [(1.52, 1.250), (1.52, 1.150)], [(1.52, 1.150), (.8, 1.165), (0, 1.130)], [(0, 1.130), (0, 1.432)]], B, TA, step=.015, r=.0030, scale=(.18, 1.), open_=(4,), seed=33)
        for pts in ([(.06, 1.40), (.35, 1.30), (.95, 1.25), (1.5, 1.24)], [(.06, 1.30), (.35, 1.20), (.9, 1.18)]): eng(g, pts, B, TA, .0026)
        t = ls(24); f = lambda a, y: tk(a * s, y, .004); p = spline([f(np.array([.62]), np.array([1.425]))[0], (.142 * s, 1.478, .055), (.140 * s, 1.491, -.01), (.142 * s, 1.476, -.075), g(np.array([.62]), np.array([1.430]))[0]], 40); add(shift(tube(p, .0038, G, 12, r2=.020, up=(0, 1, 0))), B)
    for k in range(3): c = lambda a, k=k: 1.165 - .043 * k - .022 * np.abs(a - pi) ** 1.5 * -1 - .030 * np.abs(a - pi) ** 2; pl(lap(c, lambda a, k=k: c(a, k) - .056, pi - 1.62, pi + 1.62, -.004, .003), 81, 9, B, TA, .0026, edges=('v1',))
    # gorget: a flared collar and a high standing one, open at the throat
    r = curve([1.395, 1.43, 1.46, 1.480], [.190, .156, .124, .116]); col = lambda a, y, o=0.: np.stack([np.sin(a) * (r(y) + o), y + 0 * a, np.cos(a) * (r(y) + o) * .88 + .004], -1); w = lambda u: u * 2 * pi; dip = lambda a: np.exp(-((np.minimum(a, 2 * pi - a)) / .5) ** 2)
    pl(lambda u, v: col(w(u), lerp(1.388 - .026 * dip(w(u)), 1.458, v)), 97, 12, B, (0, 1.38, 0), .0030, closed=True); r2 = curve([1.445, 1.47, 1.512], [.128, .116, .124])
    st = lambda u, v: (lambda a: (lambda y: np.stack([np.sin(a) * r2(y), y, np.cos(a) * r2(y) * .92 + .002], -1))(1.446 + (.052 + .016 * (1 - np.cos(a)) / 2) * v))(rad(22) + u * rad(316)); pl(st, 81, 10, B, (0, 1.44, 0), .0030, mat=E); stud(st, [(u, .22) for u in np.linspace(.03, .97, 14)], B, (0, 1.44, 0), .0034)
    # the great bosses at the front of the shoulders, chain between them
    ends = []
    for s in (1, -1): P = tk(np.array([.93 * s]), np.array([1.392]))[0] + V3(.012 * s, .004, .024); rondel(P, unit(V3(.42 * s, .16, 1)), .043, B); ends.append(P + V3(-.030 * s, .012, .008))
    for sag, r0 in ((.036, .0050), (.052, .0042)):
        x = np.linspace(-1, 1, 60); p = np.stack([x * ends[0][0], ends[0][1] - sag * (1 - x ** 2) + 0 * x, 0 * x], 1); a = np.arctan2(p[:, 0], .16); q = tk(a, p[:, 1], .0125); q[:, 1] = p[:, 1]; b = smooth(.78, 1., np.abs(x))[:, None]; q = q * (1 - b) + (np.c_[p[:, :2], np.full(60, ends[0][2])]) * b; chain(q, B, r0)
    # waist: pointed fauld, belt, the angular buckle
    fp = lambda a: .957 - .0 * a; wt = lambda a: 1.066 - .060 * (np.minimum(a, 2 * pi - a) / 1.2) ** 2 * (np.minimum(a, 2 * pi - a) < 1.2) - .060 * (np.minimum(a, 2 * pi - a) >= 1.2)
    pl(lambda u, v: tk(w(u), lerp(wt(w(u)), .958, v), lerp(-.008, .006, v ** 1.4)), 121, 14, B, TA, .0028, closed=True)
    for s in (1, -1):
        g = lambda a, y: tk(a * s, y, -.0005)
        for i in range(3): eng(g, [(.42 + .30 * i, 1.040 - .010 * i), (.60 + .30 * i, 1.018 - .006 * i), (.62 + .28 * i, .985)], B, TA, .0024, .002); stud(g, [(.62 + .28 * i, .982)], B, TA, .0042, lift=.003)
    belt = lambda a, y: tk(a, y, .0100); y0 = .962; a = np.linspace(0, 2 * pi, 121); P = np.stack([belt(a, np.full(121, y0 + h)) for h in (-.015, -.005, .005, .015)], 1); add(sheet(P, .004, 'strap', TA, closed=True), B)
    for h in (-.015, .015): p = belt(a, np.full(121, y0 + h)); p[-1] = p[0]; add(tube(p, .0030, R, 10, closed=True, caps=False), B)
    stud(belt, [(x, y0) for x in rad([36, 48, 60, 72, 84, 96, 110, 125, 140, 160, 180, 200, 220, 235, 250, 264, 276, 288, 300, 312, 324])], B, TA, .0046, .0036, lift=.001)
    z0 = belt(np.array([0.]), np.array([y0]))[0][2]; bk = lambda x, y: np.stack([x, y0 + y, z0 + .010 + .024 * np.maximum(1 - np.abs(x) / .070, 0) ** .9 - .10 * np.maximum(-y - .02, 0) ** 1.3 - 1.2 * np.maximum(y - .02, 0) ** 1.5], -1); BA = (0, y0, z0 - .08)
    for s in (1, -1):
        g = lambda x, y: bk(x * s, y); free(g, [[(0, .046), (.034, .034)], [(.034, .034), (.066, .040)], [(.066, .040), (.060, .006), (.038, -.034), (0, -.082)], [(0, -.082), (0, .046)]], B, BA, step=.006, r=.0030, th=.005, scale=(1., 1.), open_=(3,), seed=36, mat=E)
        for i in range(4): eng(g, [(.056 - .003 * i, .030 - .017 * i), (.030 - .004 * i, .014 - .020 * i), (.006, .004 - .021 * i)], B, BA, .0022, .001)
        spike(np.stack([bk(np.array([s * .010]), np.array([.022 - .006 * 0]))[0] + V3(s * .022 * t, .010 * t, .004 * np.sin(pi * t)) for t in ls(9)]), .0050 * (1 - ls(9)) ** .8 + .0004, B, 4, G, 0)
    add(tube(bk(np.zeros(30), np.linspace(.046, -.082, 30)) + V3(0, 0, .001), .0034, R, 10), B); add(orient(dome(.0085, .009, 20, 6, .15), bk(np.array([0.]), np.array([.014]))[0], (0, 0, 1)), B, R)

# ============================================================ HIPS: straps in front, mail over the thighs, angular tassets
def skirt():
    ax = (0, .8, 0)
    for k, d in enumerate(PANELS): a = np.array([rad(d)]); BONES[f'kz{k}'] = hip(a, np.array([.962]), -.012)[0]
    # five studded straps with pointed tips
    zf = BONES['kz0'][2]
    for i in range(5):
        x = (i - 2) * .0305; y1 = (.500, .478, .468, .482, .496)[i]; wd = .0138; ph = i * 1.7
        def st(u, v, o=0.): return np.stack([x * (1 + .10 * v) + (u - .5) * 2 * wd, .958 - (.958 - y1) * v + 0 * u, zf + .013 + (.0025 if i % 2 else 0) + .030 * v + .004 * np.sin(v * 7 + ph) * v - .5 * x * x / .04 * .3 + o - .0015 * (2 * u - 1) ** 2], -1)
        add(shift(sheet(surf(st, ls(7), ls(60)), .0036, 'strap', (0, .7, 0))), 'kz0')
        for e in (.09, .91): add(lace(st, np.full(62, e), np.linspace(.03, .96, 62), (0, .7, 0), 'thread', L=.0050, w=.0016, h=.0011), 'kz0')
        stud(st, [(.5, v) for v in np.linspace(.07, .93, 13)], 'kz0', (0, .7, 0), .0043, .0036)
        tp = lambda u, v: st(np.clip(u, 0, 1), np.full(np.shape(u), .995)) + np.stack([(u - .5) * .006, .014 - v * (.030 + .024 * (1 - np.abs(2 * u - 1))), .0032 + .0045 * (1 - np.abs(2 * u - 1)) - .002 * v], -1); pl(tp, 11, 9, 'kz0', (0, .5, 0), .0016, th=.0050); stud(tp, [(.5, .30)], 'kz0', (0, .5, 0), .0036, .0036)
    add(sheet(surf(lambda u, v: np.stack([(u - .5) * .150, .958 - .30 * v + 0 * u, zf - .004 + .012 * v - .010 * (2 * u - 1) ** 2], -1), ls(9), ls(20)), .003, L, (0, .7, 0)), 'kz0')
    # behind: leather under short mail, hidden by the cape most of the time
    g = lambda u, v, o=0.: np.stack([(u - .5) * -2 * .098, .958 - .36 * v + 0 * u, -(-BONES['kz3'][2] + .010 + o + .022 * v - .030 * np.abs(2 * u - 1) ** 2)], -1); add(sheet(surf(g, ls(25), ls(30)), .002, L, ax), 'kz3'); add(mail(lambda u, v: g(u, v, .003), 22, 40, ax, M_, size=.0066), 'kz3')
    for s, ks in ((1, (1, 2)), (-1, (5, 4))):
        b1, b2 = f'kz{ks[0]}', f'kz{ks[1]}'
        # mail over the thigh with a ragged lower edge
        low = lambda u: .690 + .020 * np.sin(u * 9.5) + .012 * np.sin(u * 23) + .10 * np.maximum(u - .55, 0); m = lambda u, v, o=0.: hip(rad(12 + 62 * u) * s, .958 - (.958 - low(u)) * v, -.006 + o + .002 * np.sin(u * 12 + v * 6))
        add(sheet(surf(lambda u, v: m(u, v * .97), ls(33), ls(36)), .0018, L, ax), b1); add(mail(lambda u, v: m(u, v, .0025), 24, 34, ax, M_, size=.0062), b1)
        # long pointed plate that frames the mail
        f = lambda d, y: hip(rad(d) * s, y, .004); free(f, [[(15, .966), (40, .970), (68, .972)], [(68, .972), (74, .88), (66, .775)], [(66, .775), (60, .735), (52, .715)], [(52, .715), (50, .79), (40, .862), (26, .905), (15, .932)], [(15, .932), (15, .966)]], b1, ax, step=.011, r=.0030, scale=(.0042, 1.), seed=41)
        eng(f, [(22, .944), (42, .916), (56, .840), (59, .755)], b1, ax, .0024); eng(f, [(40, .955), (58, .900), (65, .800)], b1, ax, .0020); stud(f, [(30, .953), (64, .955), (69, .90)], b1, ax, .0046)
        # three angular tassets, slanting down and back
        for i, (o, t0, t1, l0, l1, tip) in enumerate(((.020, .966, .974, .858, .812, .775), (.013, .872, .856, .752, .705, .665), (.006, .768, .742, .660, .600, .558))):
            f = lambda d, y, o=o: hip(rad(d) * s, y, o + .010 * np.exp(-((d - 92) / 7) ** 2)); d0 = 60 + 3 * i
            free(f, [[(d0, t0 - .012), (92, (t0 + t1) / 2 + .010), (116, t1)], [(116, t1), (115, l1)], [(115, l1), (104, (l1 + tip) / 2 - .006), (92, tip)], [(92, tip), (78, (tip + l0) / 2 + .012), (d0, l0)], [(d0, l0), (d0, t0 - .012)]], b1, ax, step=.012, r=.0032, scale=(.0042, 1.), seed=44 + i, mat=G if i % 2 == 0 else E)
            line(f, [(92, t1 + .002), (92, (t1 + tip) / 2), (92, tip + .004)], b1, ax, .0028, R, .0006); eng(f, [(d0 + 4, l0 + .020), (78, (tip + l0) / 2 + .032), (90, tip + .024)], b1, ax, .0020); eng(f, [(111, l1 + .014), (103, (l1 + tip) / 2 + .014), (94, tip + .024)], b1, ax, .0020); stud(f, [(d0 + 6, t0 - .045), (111, t1 - .045)], b1, ax, .0050)
        for i, (o, y0, yb, tip) in enumerate(((.012, .972, .850, .800), (.002, .865, .735, .665))):
            f = lambda d, y, o=o: hip(rad(d) * s, y, o); free(f, [[(110, y0), (136, y0 + .006), (164, y0)], [(164, y0), (163, yb)], [(163, yb), (138, yb - .012), (122, yb - .02), (110, tip)], [(110, tip), (110, y0)]], b2, ax, step=.014, r=.0030, seed=51 + i, scale=(.0042, 1.)); stud(f, [(115, y0 - .035), (158, y0 - .035)], b2, ax, .0046)

# ============================================================ ARMS (left)
def shoulder():
    B = 'sode'; ax = (.215, 1.36, -.01)
    def blade(inner, tip, corner, deep, lift, o=0.):
        """a wing of plate from the neck over the shoulder: q across (-1 back .. 1 front), s outwards; the outer edge is a sickle from the point down to the corners"""
        def f(u, s):
            q = u * 2 - 1; k = np.abs(q); a = np.stack([inner[0] + .012 * k ** 2, inner[1] - .062 * k ** 2, SH[2] + inner[2] * q], -1); m = 1 - k; e = np.stack([corner[0] + (tip[0] - corner[0]) * m ** 2.1, corner[1] + (tip[1] - corner[1]) * m ** 1.75, SH[2] + tip[2] * m + corner[2] * np.sign(q) * k ** .85], -1)
            P = a + (e - a) * s[..., None]; w = np.sin(pi * np.clip(s, 0, 1) ** .85); P[..., 1] += w * (lift * (1 - k ** 2.2) + .004) + o; P[..., 0] += w * .012 * k; P[..., 2] += np.sign(q) * k ** 1.5 * w * deep; return P
        return f
    lo = blade((.150, 1.470, .094), (.430, 1.555, -.030), (.318, 1.292, .112), .030, .026); hi = blade((.128, 1.492, .086), (.440, 1.632, -.035), (.292, 1.392, .104), .034, .022, .006)
    for f, m in ((lo, G), (hi, G)):
        pl(f, 81, 34, B, ax, .0034, mat=m, th=.0038)
        for q in (.14, .30, .70, .86): eng(f, [(.5 + (q - .5) * .55, .06), (.5 + (q - .5) * .85, .45), (.5 + (q - .5) * 1.0, .96)], B, ax, .0024, .0008)
        eng(f, [(.5, .03), (.5, .5), (.5, .97)], B, ax, .0034, .0012); eng(f, [(.05, .86), (.28, .80), (.5, .86), (.72, .80), (.95, .86)], B, ax, .0022, .0008)
    stud(lo, [(.80, .72), (.83, .78), (.77, .79), (.20, .72), (.17, .78), (.23, .79)], B, ax, .0042); stud(hi, [(.93, .30), (.93, .60), (.07, .30), (.07, .60)], B, ax, .0044)
def arm():
    B = 'arm'; ax = (SH[0], 1.25, SH[2]); r = curve([1.08, 1.12, 1.18, 1.26, 1.34, 1.42, 1.45], [.046, .054, .058, .060, .062, .062, .046]); c = cyl(SH, r)
    add(grid(surf(lambda u, v: c(u * 2 * pi, 1.085 + .365 * v, .0022 * np.sin(u * 31 + v * 22)), ls(61), ls(50)), L), 'armc'); add(mail(lambda u, v: c(rad(-140) + rad(130) * u, 1.27 + .13 * v, .003), 18, 20, ax, M_, size=.0055), B)
    for k in range(5):
        t = 1.330 - .037 * k; A = rad(128 - 5 * k); f = lambda u, v, k=k, t=t, A=A: (lambda a: c(a + pi / 2, t - .052 * v - .014 * np.cos(a * 1.1) * v + .010 * np.cos(a), lerp(.011, .0175, v) - .0008 * k))((u * 2 - 1) * A)
        pl(f, 61, 8, B, ax, .0025, mat=G if k % 2 == 0 else E, edges=('v1', 'u0', 'u1')); stud(f, [(.05, .55), (.95, .55), (.86, .55)], B, ax, .0036)
def forearm():
    B = 'fore'; ax = (EL[0], 1.0, EL[2]); r = curve([.862, .885, .92, .98, 1.05, 1.10, 1.135, 1.165], [.034, .034, .037, .043, .049, .051, .052, .040]); c = cyl(EL, r)
    add(grid(surf(lambda u, v: c(u * 2 * pi, .862 + .305 * v, .0016 * np.sin(u * 38 + v * 25)), ls(61), ls(48)), L), 'forec')
    # vambrace that runs up into one long point behind the elbow
    P0 = rad(138); dq = lambda a: np.abs((a - P0 + pi) % (2 * pi) - pi); top = lambda a: 1.064 + .020 * np.exp(-(dq(a) / .95) ** 2) + .148 * np.exp(-(dq(a) / .36) ** 1.15); rv = curve([.862, .92, .98, 1.05, 1.09], [.0365, .040, .045, .051, .053])
    def v(a, y, o=0.): R_ = rv(np.minimum(y, 1.09)) + .0085 + o + .010 * smooth(.925, .885, y) + .012 * smooth(1.00, 1.07, y) + .34 * np.maximum(y - 1.078, 0) + .006 * np.exp(-(dq(a) / .16) ** 1.4) * smooth(.93, 1.02, y); return np.stack([EL[0] + np.sin(a) * R_, y + 0 * a, EL[2] + np.cos(a) * R_], -1)
    pl(lambda u, t: (lambda a: v(a, lerp(.884, top(a), t)))(P0 - pi + u * 2 * pi), 145, 44, B, ax, .0032, closed=True, th=.0036)
    for s in (1, -1):
        eng(v, [(P0 + .02 * s, 1.175), (P0 + .42 * s, 1.060), (P0 + .62 * s, .985), (P0 + .30 * s, .915), (P0 + .02 * s, .896)], B, ax, .0026); eng(v, [(P0 + .95 * s, 1.066), (P0 + 1.05 * s, .99), (P0 + .85 * s, .905)], B, ax, .0022)
    eng(v, [(P0, 1.20), (P0, 1.05), (P0, .890)], B, ax, .0032); stud(v, [(P0 + 1.3, 1.045), (P0 - 1.3, 1.045), (P0 + 1.3, .915), (P0 - 1.3, .915)], B, ax, .0042)
    # a second, smaller cop between the point and the upper arm, and the cuff
    cp = lambda u, t: (lambda a, y: np.stack([EL[0] + np.sin(a) * (.060 + .010 * np.sin(t * pi)), y + 0 * a, EL[2] + np.cos(a) * (.060 + .010 * np.sin(t * pi))], -1))(P0 + (u * 2 - 1) * 1.15, 1.080 + (.075 * (1 - .55 * np.abs(2 * u - 1) ** 2)) * t); pl(cp, 41, 14, B, ax, .0024, mat=E)
    pl(lambda u, t: v(u * 2 * pi, .876 + .026 * t, .004), 73, 7, B, ax, .0026, closed=True, mat=E)
def hand():
    """black glove under gold lames, a short spike on every knuckle"""
    def make():
        sm.gauntlet(G, E, R, R, G, 'leather', lambda e, ax: [eng(e, q, 'hand', ax, .0016) for q in ([(.12, .10), (.5, .62), (.88, .10)], [(.12, .45), (.5, .97), (.88, .45)])])
        for zz in sm.FZ: t = ls(8); q = WR + V3(.0195, -.0905, zz) + unit(V3(.80, -.55, 0)) * (.0110 * t)[:, None]; add(kn.flat(tube(q, .0066 * (1 - t) ** .8 + .0004, G, 4, r2=.0054 * (1 - t) ** .8 + .0004, up=(0, 0, 1))), 'hand')
    sm.two_hands(make)

# ============================================================ LEGS (left)
def leg():
    B = 'leg'; ax = (HI[0], .7, 0); r = curve([.44, .48, .53, .62, .75, .88, .96, .99], [.050, .070, .078, .086, .092, .096, .088, .066]); c = cyl(HI, r)
    add(grid(surf(lambda u, v: c(u * 2 * pi, .445 + .54 * v, .0025 * np.sin(u * 25 + v * 30)), ls(73), ls(70)), L), 'legc'); f = lambda a, y: c(a, y, .010 + .010 * np.exp(-(a / .40) ** 2))
    pl(lambda u, v: (lambda a: f(a, lerp(.592 + .012 * np.cos(a), .838 + .020 * np.cos(a - .8), v)))((u * 2 - 1) * pi), 97, 34, B, ax, .0030, closed=True)
    eng(f, [(0, .855), (.02, .72), (0, .606)], B, ax, .0030); eng(f, [(.62, .84), (.70, .74), (.42, .66), (.10, .610)], B, ax, .0024); eng(f, [(-.62, .84), (-.70, .74), (-.42, .66), (-.10, .610)], B, ax, .0024); eng(f, [(1.25, .84), (1.40, .72), (1.15, .60)], B, ax, .0022); eng(f, [(2.0, .83), (2.1, .72), (1.9, .60)], B, ax, .0022); stud(f, [(.95, .625), (1.05, .612), (1.55, .625), (-.95, .625)], B, ax, .0046)
    for k, (y, o) in enumerate(((.560, .018), (.592, .0145))): pl(lambda u, v, y=y, o=o: (lambda a: c(a, y + .046 * v - .016 * np.exp(-(a / .35) ** 2) * (1 - v), o + .006 * (1 - v) + .010 * np.exp(-(a / .40) ** 2)))((u * 2 - 1) * 1.95), 61, 8, B, ax, .0026, mat=E if k else G)
def shin():
    B = 'shin'; ax = (KN[0], .3, -.004); r = curve([.085, .11, .16, .25, .33, .40, .47, .53, .56], [.046, .043, .043, .053, .059, .057, .060, .064, .048]); c = cyl(KN, r); keel = lambda a: .018 * np.exp(-(np.abs(a) / .30) ** 1.5)
    add(grid(surf(lambda u, v: c(u * 2 * pi, .085 + .475 * v, .002 * np.sin(u * 25 + v * 40)), ls(61), ls(60)), L), 'shinc'); wa = lambda u: (u * 2 - 1) * pi
    f = lambda a, y: c(a, y, .0095 + keel(a) * smooth(.10, .20, y)); pl(lambda u, v: f(wa(u), lerp(.128, .415 - .022 * (1 - np.cos(wa(u))) / 2, v)), 109, 46, B, ax, .0030, closed=True)
    eng(f, [(0, .135), (0, .27), (0, .41)], B, ax, .0034)
    for s in (1, -1): eng(f, [(.10 * s, .400), (.62 * s, .330), (.72 * s, .23), (.34 * s, .150), (.06 * s, .134)], B, ax, .0026); eng(f, [(.95 * s, .395), (1.25 * s, .30), (1.10 * s, .20), (.80 * s, .134)], B, ax, .0022); eng(f, [(1.9 * s, .385), (2.0 * s, .27), (1.7 * s, .136)], B, ax, .0020)
    # flared cuff over the ankle
    pl(lambda u, v: c(wa(u), lerp(.156, .108 - .012 * np.cos(wa(u)), v), .013 + .017 * v ** 1.6 + keel(wa(u)) * .6), 85, 9, B, ax, .0034, closed=True, mat=E)
    # knee: faceted cop with a hard ridge, lames above and below
    K0 = V3(KN[0], .505, .004); KA = tuple(K0); tri = lambda x, w: np.maximum(1 - np.abs(x) / w, 0)
    def cop(a, y): f_ = np.abs(a); h = (y - .505); r_ = .0745 + .026 * tri(a, .62) + .010 * tri(f_ - .62, .5) - .16 * np.maximum(np.abs(h) - .016, 0) - .5 * np.maximum(np.abs(h) - .055, 0); return K0 * [1, 0, 1] + np.stack([np.sin(a) * r_, y + 0 * a, np.cos(a) * r_], -1)
    up_ = lambda a: .505 + .082 - .030 * np.minimum(np.abs(a) / .62, 1) - .016 * np.maximum(np.abs(a) - .62, 0); dn = lambda a: .505 - .098 + .046 * np.minimum(np.abs(a) / .62, 1) + .012 * np.maximum(np.abs(a) - .62, 0)
    pl(lambda u, v: (lambda a: cop(a, lerp(dn(a), up_(a), v)))((u * 2 - 1) * 1.95), 105, 28, B, KA, .0032, th=.004)
    line(cop, [(0, .586), (0, .408)], B, KA, .0032, R, .0005, 60)
    for s in (1, -1):
        line(cop, [(0, .505), (.62 * s, .505), (1.35 * s, .505)], B, KA, .0026, R, .0005, 60)
        for y0, y1 in ((.584, .554), (.411, .454)): line(cop, [(.62 * s, .505), (.62 * s, y1)], B, KA, .0022, R, .0004); eng(cop, [(.05 * s, lerp(.505, y0, .85)), (.30 * s, lerp(.505, y0, .55)), (.56 * s, .505 + (.010 if y0 > .5 else -.010))], B, KA, .0018)
    pl(lambda u, v: (lambda a: c(a, lerp(.462, .372 - .030 * np.exp(-(a / .34) ** 2), v), lerp(.024, .015, v) + keel(a) * 1.2))((u * 2 - 1) * 1.55), 61, 14, B, ax, .0030, mat=E)
    # butterfly wings at the sides of the knee
    for s, k in ((1, 1.), (-1, .62)):
        wing = lambda x, y, s=s: K0 + np.stack([s * (.080 + .030 * np.sin(np.clip(x / .10 + .25, 0, 1.5)) + .10 * np.abs(y) * np.clip(x / .10, 0, 1)) + 0 * y, y + 0 * x, .010 - x + 0 * y], -1); WA = (KN[0], .505, .004)
        free(wing, [[(-.034, .020), (.018, .030), (.060 * k, .066 * k), (.104 * k, .100 * k)], [(.104 * k, .100 * k), (.082 * k, .050 * k), (.074 * k, 0), (.080 * k, -.044 * k), (.098 * k, -.088 * k)], [(.098 * k, -.088 * k), (.056 * k, -.060 * k), (.018, -.028), (-.034, -.020)], [(-.034, -.020), (-.034, .020)]], B, WA, step=.007, r=.0032, scale=(1., 1.), th=.004, seed=62)
        for q in (1, -1): eng(wing, [(-.020, .010 * q), (.030 * k, .026 * q * k), (.088 * k, .078 * q * k)], B, WA, .0022); eng(wing, [(.010, .004 * q), (.050 * k, .016 * q), (.072 * k, .034 * q * k)], B, WA, .0018)
        stud(wing, [(-.022, 0), (.006, 0)], B, WA, .0060, .0050)
def foot():
    B = 'foot'; x0 = AN[0]; n0 = len(armorlib.PARTS); sm.foot(); keep = [m for m in armorlib.PARTS[n0:] if m['bone'] == 'footc' and m['mat'] == 'leather']; del armorlib.PARTS[n0:]; armorlib.PARTS.extend(keep); ax = (x0, .03, .03)
    top = curve([-.09, -.02, .02, .07, .125, .16, .20, .240], [.110, .130, .126, .100, .074, .060, .042, .013]); wd = curve([-.09, -.02, .07, .13, .16, .20, .240], [.037, .047, .047, .053, .049, .034, .0005])
    s = lambda a, z, o=0.: np.stack([x0 + .003 + np.sin(a) * (wd(z) + .006 + o), .012 + np.maximum(np.cos(a), 0) ** .85 * (top(z) - .012 + .008 + o) + .009 * np.exp(-(a / .22) ** 2), z + 0 * a], -1); H = pi / 2
    pl(lambda u, v: (lambda a: s(a, lerp(.146 + .010 * np.cos(a), .2395, v), .0005))((u * 2 - 1) * H), 49, 20, B, ax, .0028); eng(s, [(0, .160), (0, .20), (0, .236)], B, ax, .0030)
    for q in (1, -1): eng(s, [(.10 * q, .165), (.55 * q, .185), (.70 * q, .215)], B, ax, .0020)
    for i in range(5): b = .166 - .030 * i; pl(lambda u, v, b=b, i=i: (lambda a: s(a, lerp(b - .046, b + .012 * np.cos(a) ** 2, v), lerp(.002, .0065, v) + .0012 * i))((u * 2 - 1) * H), 49, 8, B, ax, .0026, mat=G if i % 2 else E); stud(lambda a, z, i=i: s(a, z, .0055 + .0012 * i), [(1.25, b - .012), (-1.25, b - .012)], B, ax, .0036)
    h = lambda u, v: (lambda a, y: np.stack([x0 + np.sin(a) * (.048 + .10 * np.maximum(y - .10, 0)), y, -.016 - np.cos(a) * (.066 - .16 * np.maximum(y - .05, 0))], -1))((u * 2 - 1) * 1.75, lerp(.014, .122 + .026 * np.cos((u * 2 - 1) * 1.75), v)); pl(h, 41, 16, B, ax, .0028)
    z = np.linspace(-.075, .236, 40); A, B_ = np.stack([x0 + .003 + wd(z) + .004, 0 * z + .008, z], 1), np.stack([x0 + .003 - wd(z) - .004, 0 * z + .008, z], 1)[::-1]; loop = np.vstack([A, B_, A[:1]]); add(tube(loop, .0065, E, 8, r2=.004, up=(0, 1, 0)), B); c0 = loop.mean(0); P = np.stack([c0 + (loop - c0) * t for t in ls(5)], 1) * [1, 0, 1] + V3(0, .004, 0); add(grid(P, L), 'footc')

# ============================================================ LONGSWORD: origin in the right fist, slim blade along +z
def longsword():
    B = 'longsword'; z0, z1 = .092, 1.020; z = np.concatenate([np.linspace(z0, .90, 50), np.linspace(.90, z1, 24)[1:]]); w = np.interp(z, [z0, .5, .90], [.0175, .0145, .0118]) * np.maximum(1 - (np.maximum(z - .90, 0) / (z1 - .90)) ** 1.35, .02); th = np.interp(z, [z0, .9, z1], [.0062, .0040, .0006])
    P = lambda x, y: np.stack([x, y, z], 1); ring_ = [P(th, 0 * z), P(th * .55, w * .62), P(0 * z, w), P(-th * .55, w * .62), P(-th, 0 * z), P(-th * .55, -w * .62), P(0 * z, -w), P(th * .55, -w * .62), P(th, 0 * z)]; add(kn.flat(shift(grid(np.stack(ring_, 1), G))), B)
    for s in (1, -1): add(tube(P(s * th * 1.0, 0 * z)[2:-4], .0014 * np.linspace(1, .4, len(z) - 6), R, 6), B); add(tube(P(0 * z, s * w)[:-1], .0009, R, 6), B)
    # collar and short quillons that hug the blade
    add(shift(tube(np.stack([0 * ls(20), 0 * ls(20), np.linspace(.066, .118, 20)], 1), .0135 * (1 - .45 * ls(20) ** 2), G, 20, r2=.0215 * (1 - .25 * ls(20) ** 2), up=(1, 0, 0))), B)
    for s in (1, -1): h = ls(30); p = spline([(0, .010 * s, .074), (0, .034 * s, .078), (0, .058 * s, .092), (0, .070 * s, .118)], 30); add(shift(tube(p, .0072 * (1 - h) ** .5 + .0008, G, 14, r2=.0100 * (1 - h) ** .5 + .0008, up=(1, 0, 0))), B); add(orient(dome(.0060, .0055, 16, 5, .15), V3(s * .0135, 0, .084), (s, 0, 0), up=(0, 0, 1)), B, R)
    # leather grip bound with wire, three gold fittings, a worked pommel
    g = np.linspace(.066, -.170, 60); gr = .0125 + .0018 * np.sin(ls(60) * pi); add(shift(tube(np.stack([0 * g, 0 * g, g], 1), gr, 'strap', 20, r2=gr * 1.15, up=(1, 0, 0))), B); t = ls(700); a = t * 2 * pi * 21; add(tube(np.stack([np.cos(a) * (.0132 + .0018 * np.sin(t * pi)), np.sin(a) * (.0149 + .0020 * np.sin(t * pi)), .064 - .232 * t], 1), .0011, R, 6), B)
    for zz in (.062, -.056, -.066, -.166): add(xform(torus(.0148, .0040, R, 40, 10), np.diag([.95, 1.1, 1.]), (0, 0, zz)), B)
    M = np.array([[1, 0, 0], [0, 0, 1], [0, -1, 0]]).T; pr = spline(np.c_[np.array([(.0135, 0), (.0100, .006), (.0170, .014), (.0205, .024), (.0170, .035), (.0095, .041), (.0120, .047), (.0070, .054), (0, .056)]), np.zeros(9)], 60)[:, :2]; add(xform(shift(revolve(pr, G, 48, 'y', lambda a_, y: 1 + .07 * np.cos(a_ * 8) * np.exp(-((y - .024) / .010) ** 2))), np.array([[1, 0, 0], [0, 0, 1], [0, -1, 0]]), (0, 0, -.168)), B)
    for i in range(8): a = i * pi / 4 + pi / 8; add(orient(dome(.0030, .0030, 10, 4), V3(np.cos(a) * .0200, np.sin(a) * .0200, -.192), (np.cos(a), np.sin(a), 0), up=(0, 0, 1)), B, R)

def cape():
    """rest shape for the simple version; the game hangs its own torn cloth"""
    def f(u, v): w = lerp(.20, .50, v ** .8); fold = .022 * np.sin(u * 2 * pi * 4) * (.25 + v); return np.stack([(u - .5) * 2 * w, 1.425 - 1.39 * v + 0 * u, -.175 - .26 * v - .03 * np.sin(pi * u) + fold + .10 * np.maximum(v - .85, 0)], -1)
    add(sheet(surf(f, ls(49), ls(40)), .003, 'burlap', (0, 1, 0)), 'cape')
def build():
    head(); torso(); skirt(); shoulder(); arm(); forearm(); hand(); leg(); shin(); foot(); longsword(); cape(); return armorlib.PARTS, BONES
if __name__ == '__main__':
    import pickle, time; t = time.time(); armorlib.PARTS.clear(); parts, bones = build(); tot = {}
    for m in parts: tot[m['bone']] = tot.get(m['bone'], 0) + len(m['F'])
    print(tot, 'quads', sum(tot.values()), f'{time.time() - t:.0f}s'); print('NaN in', [(m['bone'], m['mat']) for m in parts if not np.isfinite(m['V']).all()])
    merged = {}
    for m in parts: merged.setdefault((m['bone'], m['mat']), []).append(m)
    out = []
    for (b, mat), ms in merged.items(): N = np.concatenate([kn.flat_normals(m) if m.get('flat') else normals(m) for m in ms]); j = join(ms); out.append(dict(bone=b, mat=mat, V=j['V'].astype(np.float32), F=j['F'].astype(np.int32), UV=j['UV'].astype(np.float32), N=N.astype(np.float32)))
    pickle.dump(dict(parts=out, bones={k: list(map(float, v)) for k, v in bones.items()}), open(sys.argv[1], 'wb'))
