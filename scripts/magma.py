"""The magma knight: burnt plate with fire in its cracks, demon faces on breast and belt, one shoulder of flowing lava, torn red cloth, a sword with molten edges. usage: magma.py out.pkl
Same joints and space as the other suits, whose surfaces and cutting tools it borrows."""
import sys, numpy as np
from armorlib import *
import armorlib, samurai as sm, knight as kn, black as bk
from samurai import SH, EL, WR, HI, KN, AN, tor, cyl, orient
from knight import tk, hip, PANELS
M1, M2, MC, RM, HR, MO, FL, L, U, ML = 'magmasteel', 'magmasteel_dark', 'magmacrack', 'magmarim', 'hotrim', 'lavapool', 'lavaflow', 'blackstrap', 'void', 'darkmail'; rad = np.radians; pi = np.pi
BONES = {k: v for k, v in kn.BONES.items() if k != 'greatsword'}; BONES.update(magmasword=V3(0, 0, 0), sodex=SH, sodey=SH * [-1, 1, 1], cape=V3(0, .965, -.20), tabard=V3(0, .93, .15))
ls = lambda n: np.linspace(0, 1, n); shift = bk.shift; qa = lambda a: np.abs((a + pi) % (2 * pi) - pi)

# ============================================================ tools
def pl(f, nu, nv, bone, axis, r=.0026, mat=M1, **k): bk.pl(f, nu, nv, bone, axis, r, mat, rimmat=RM, **k)
def free(f, segs, bone, axis, step=.011, r=.0028, mat=M1, hot=(), **k):
    """a plate with a black rolled rim; along the sides listed in hot a line of fire runs inside the rim"""
    bk.free(f, segs, bone, axis, step, r, mat, rimmat=RM, **k); sc = np.asarray(k.get('scale', (1., 1.)), float); q = [kn.seg2(s, 50) for s in segs]; mid = np.vstack(q).mean(0)
    for i in hot: m = q[i] * sc; d = mid * sc - m; m = m + unit(d) * r * 1.5; p = kn.at(f, m / sc); N = kn.normal_at(f, m / sc, axis); add(tube(p + N * (k.get('lift', 0) - .0002), np.full(50, .0011), HR, 6, r2=np.full(50, .0021) * (.5 + .5 * np.sin(ls(50) * 23 + i) ** 2), up=N), bone)
def seam(f, pts, bone, axis, r=.0024, hot=.0030, lift=.0006, n=60):
    """a raised black line with fire along its foot"""
    kn.line(f, pts, bone, axis, r, RM, lift, n, True)
    if hot: q = kn.seg2(pts, n); p = kn.at(f, q); N = kn.normal_at(f, q, axis); g = .5 + .5 * np.sin(ls(n) * 17 + pts[0][0] * 40) ** 2; add(tube(p + N * .0002, np.full(n, .0008), HR, 6, r2=(r + hot * g) * np.sin(np.linspace(.05, pi - .05, n)) ** .4, up=N), bone)
def stud(f, uv, bone, axis, r=.0040, h=.0032): bk.stud(f, uv, bone, axis, r, h, RM, .0010)
def horn(p, w, bone, mat=M1, th=.55, up=None, hot=True, sides=8):
    """a spike along control points, thick at the root; w = half width there"""
    t = ls(26); q = spline(p, 26); r = w * (1 - t) ** .75 + .0004; add(shift(tube(q, r * th, mat, sides, r2=r, up=up)), bone)
    if hot: T = unit(np.gradient(q, axis=0)); _, n, b = frames(q, up); k = slice(1, 19); [add(tube((q + b * s * r[:, None] * .86 + n * r[:, None] * th * .35)[k], .0013 * (1 - t[k]) + .0003, HR, 6), bone) for s in (1, -1)]
def relief(f, field, U_, V_, bone, axis, back=.004):
    """a surface carved by field(u, v) -> height in metres and heat 0..1"""
    P = f(U_, V_); h, heat = field(U_, V_); N = grid_normals(P); N = N if (N * (P - np.asarray(axis, float))).sum() > 0 else -N; Q = P + N * h[..., None]; g = np.random.default_rng(len(armorlib.PARTS)).uniform(0, 1); along = np.cumsum(np.concatenate([np.zeros((1,) + Q.shape[1:2]), np.linalg.norm(np.diff(Q, axis=0), axis=2)]), 0)
    m = grid(Q, FL, np.stack([.015 + .97 * np.clip(heat, 0, 1), g + (along + .37 * V_) * 1.9], -1)); 
    if (np.cross(Q[1:, :-1] - Q[:-1, :-1], Q[:-1, 1:] - Q[:-1, :-1]) * N[:-1, :-1]).sum() < 0: m['F'] = m['F'][:, ::-1]
    add(m, bone)
    if back: b = grid(P - N * back, RM); s = m['F'][0]; b['F'] = m['F'][:, ::-1]; add(b, bone)
    return Q, N
def cords(X, Y, lines, base=0., out=1.35, glow=1.):
    """cooled ropes of lava: lines = (points in metres, half width at the start, at the end, height). Between them it glows."""
    X0, Y0 = X, Y; X = X0 + .0030 * np.sin(Y0 * 95 + 2.1 * np.sin(X0 * 52)) + .0014 * np.sin(Y0 * 260 + X0 * 170); Y = Y0 + .0034 * np.sin(X0 * 88 + 1.7 * np.sin(Y0 * 61)) + .0014 * np.sin(X0 * 240 - Y0 * 150)      # nothing that flowed is straight
    lump = .5 + .25 * np.sin(X0 * 310 + 3 * np.sin(Y0 * 140)) + .25 * np.sin(Y0 * 270 + 3 * np.sin(X0 * 120)); patch = .5 + .28 * np.sin(X0 * 41 + 2 * np.sin(Y0 * 33) + 1) + .28 * np.sin(Y0 * 57 + 2 * np.sin(X0 * 29))
    h, near = np.zeros(X.shape), np.full(X.shape, 9.); shp = X.shape; q = np.stack([X.ravel(), Y.ravel()], 1)
    for pts, w0, w1, ht in lines:
        p = kn.seg2(pts, 40); t = ls(len(p)); a, b = p[:-1], p[1:]; d = b - a; s = np.clip(((q[:, None] - a) * d).sum(-1) / np.maximum((d * d).sum(-1), 1e-12), 0, 1); D = np.linalg.norm(q[:, None] - a - d * s[..., None], axis=-1); k = D.argmin(1); i = np.arange(len(q)); at = (k + s[i, k]) / (len(p) - 1); w = (w0 + (w1 - w0) * at) * (.35 + .65 * np.sin(np.clip(at * .9 + .08, 0, 1) * pi) ** .5); r = (D[i, k] / w).reshape(shp); w = w.reshape(shp)
        c = ht * np.sqrt(np.maximum(1 - r ** 2, 0)) * (w / max(w0, w1)) ** .5; h = np.maximum(h, c); near = np.minimum(near, r)
    heat = glow * np.exp(-((np.maximum(near, 1.) - 1.05) / (out - .75)) ** 2) * smooth(.72, 1.05, near) * (.42 + .62 * patch) + base * (near > 1) * (.3 + lump); return h * (.80 + .30 * lump) + .0012 * lump, np.clip(heat, 0, 1)

# ============================================================ HEAD
HA = (0, 1.64, .006)
def mh(a, y, o=0.):
    q = qa(a); y = np.asarray(y, float); up = np.clip((y - 1.690) / .152, 0, 1); k = np.sqrt(np.maximum(1 - up ** 2.2, 0)); Y = [1.44, 1.50, 1.58, 1.65, 1.70]; rx = np.interp(y, Y, [.072, .088, .104, .111, .112]) * k + o; rz = np.interp(y, Y, [.112, .121, .129, .131, .130]) * k + o; s, c = np.sin(a), np.cos(a); e = 2.15
    m = (np.abs(s / np.maximum(rx, 1e-5)) ** e + np.abs(c / np.maximum(rz, 1e-5)) ** e) ** (-1 / e); m = m + .020 * np.exp(-(q / .32) ** 1.25) * smooth(1.76, 1.64, y) * k; return np.stack([s * m, y + 0 * m, c * m + .002], -1)
SL = curve([0, .25, .60, 1.00, 1.25], [1.652, 1.666, 1.686, 1.712, 1.722])       # the slit climbs to the temples
def head():
    B = 'head'; add(sdf_mesh(lambda X, Y, Z: sd_ellipsoid(X, Y, Z, (0, 1.655, -.002), (.090, .130, .104)), (-.10, 1.52, -.12), (.10, 1.80, .12), .006, U), 'headc'); add(revolve([(.066, 1.41), (.063, 1.46), (.066, 1.56)], L, 48), 'headc'); add(sm.mail(lambda u, v: np.stack([np.sin(u * 2 * pi) * (.078 + .03 * (1 - v) ** 2), 1.425 + .12 * v, np.cos(u * 2 * pi) * (.082 + .03 * (1 - v) ** 2)], -1), 64, 20, HA, ML, size=.0062), 'headc')
    # the fire inside: along the slit and down to the chin
    a, v = np.meshgrid(np.linspace(-1.16, 1.16, 93), ls(40), indexing='ij'); add(sheet(mh(a, lerp(1.474 + 0 * a, SL(np.abs(a)) + .0115 - .005 * np.abs(a) / 1.16, v), -.0050), .002, MO, HA), B)
    brow = curve([0, .25, .60, 1.00, 1.25, 1.45, 2.2, pi], [1.6555, 1.6720, 1.6920, 1.7170, 1.7250, 1.700, 1.668, 1.660])
    def dm(a, t, o=0.): b = brow(qa(a)); return mh(a, b + (1.8415 - b) * np.sin(np.minimum(t, .9985) * pi / 2), .0050 + o + .0050 * smooth(.10, 0., t) * smooth(1.5, 1.2, qa(a)))
    pl(lambda u, v: dm((u * 2 - 1) * pi, v), 241, 56, B, HA, .0030, edges=('v0',), closed=True)
    for s in (1, -1):
        d = lambda a, t: dm(a * s, t); g = lambda a, y: mh(a * s, y); c_ = lambda a, y: mh(a * s, y, .0055)
        # pleats of the skull run together over the nose
        for a1, a2, a3 in ((.10, .20, .45), (.22, .48, .95), (.36, .80, 1.40), (.52, 1.10, 1.90)): seam(d, [(a1 * .45, .03 + a1 * .12), (a1, .22), (a2, .52), (a3, .82)], B, HA, .0030, .0028)
        # one long plate from temple to chin, a second behind it over the jaw
        free(g, [[(.085, 1.636), (.30, 1.658), (.62, 1.676), (1.02, 1.700)], [(1.02, 1.700), (1.10, 1.62), (.98, 1.545), (.74, 1.494)], [(.74, 1.494), (.40, 1.474), (.085, 1.452)], [(.085, 1.452), (.085, 1.636)]], B, HA, step=.008, scale=(.120, 1.), seed=3, hot=(0, 3), th=.0042)
        free(c_, [[(.86, 1.690), (1.20, 1.716), (1.48, 1.694)], [(1.48, 1.694), (1.75, 1.60), (1.72, 1.508)], [(1.72, 1.508), (1.20, 1.486), (.56, 1.470)], [(.56, 1.470), (.86, 1.53), (1.00, 1.60), (.86, 1.690)]], B, HA, step=.008, scale=(.115, 1.), seed=5, hot=(3,))
        seam(g, [(.24, 1.632), (.40, 1.56), (.26, 1.476)], B, HA, .0018, .0016); seam(g, [(.52, 1.654), (.66, 1.58), (.46, 1.490)], B, HA, .0018, .0016); seam(c_, [(1.12, 1.690), (1.34, 1.60), (1.10, 1.496)], B, HA, .0022, .0020); stud(c_, [(1.40, 1.672), (1.58, 1.530), (.90, 1.494)], B, HA, .0036)
        free(g, [[(1.42, 1.700), (2.2, 1.672), (pi, 1.664)], [(pi, 1.664), (pi, 1.478)], [(pi, 1.478), (2.3, 1.484), (1.55, 1.500)], [(1.55, 1.500), (1.42, 1.700)]], B, HA, step=.011, scale=(.118, 1.), open_=(1, 3), seed=6, mat=MC); seam(g, [(1.8, 1.585), (2.4, 1.576), (pi, 1.572)], B, HA, .0024, .0022)
        # horns grow out of the ends of the brow, a small pair behind them
        p = d(np.array([1.06]), np.array([.05]))[0]; horn([p + V3(-.006 * s, -.016, .012), p + V3(.010 * s, .022, -.004), p + V3(.013 * s, .060, -.014), p + V3(.004 * s, .104, -.010)], .0165, B, th=.42, up=(s, 0, .4)); p = d(np.array([1.75]), np.array([.22]))[0]; horn([p + V3(-.006 * s, -.008, 0), p + V3(.012 * s, .018, -.016), p + V3(.014 * s, .046, -.036)], .0110, B, th=.5, up=(s, 0, 0))
    # the crown: a tall flame over the forehead, a ridge behind it
    f0 = d(np.array([0.]), np.array([.46]))[0]; horn([f0 + V3(0, -.030, .010), f0 + V3(0, .022, .004), f0 + V3(0, .062, -.012), f0 + V3(0, .104, -.018)], .0250, B, th=.36, up=(1, 0, 0)); t = np.linspace(.03, .62, 40); add(shift(tube(dm(0 * t, t, .001), .0042, M1, 10, r2=.0060)), B); t = np.linspace(.99, .1, 50); add(shift(tube(dm(0 * t + pi, t, .001), .0040, M1, 10, r2=.0060)), B)

# ============================================================ TORSO
TA = (0, 1.2, 0); CF = lambda a, y: tk(a, y, .0100)
def chestface(a, y):
    """a demon looks out of the breastplate: brows, burning eyes, a muzzle that runs to a point, ropes of lava like a mane"""
    X, Y = np.abs(a) * .185, y; G = [([(.000, 1.350), (.012, 1.328), (.034, 1.332), (.058, 1.348), (.082, 1.372)], .0110, .0040, .0160), ([(.004, 1.330), (.006, 1.295), (.006, 1.250), (.000, 1.196)], .0085, .0035, .0170), ([(.018, 1.300), (.022, 1.276), (.014, 1.240), (.006, 1.206)], .0050, .0025, .0110), ([(.014, 1.296), (.040, 1.296), (.068, 1.316)], .0052, .0030, .0120), ([(.000, 1.372), (.018, 1.352), (.044, 1.360), (.066, 1.386)], .0080, .0030, .0110), ([(.000, 1.392), (.024, 1.378), (.048, 1.396)], .0070, .0028, .0080)]
    G += [([(.030, 1.292), (.060, 1.300 + .4 * k), (.095, 1.318 + .9 * k), (.150, 1.330 + 1.9 * k)], .0062, .0022, .0100) for k in (.016, .003)] + [([(.030 - .004 * i, 1.276 - .015 * i), (.058, 1.268 - .017 * i), (.092 - .006 * i, 1.274 - .017 * i), (.142 - .012 * i, 1.300 - .020 * i)], .0058, .0020, .0095) for i in range(4)] + [([(.070, 1.352), (.100, 1.350), (.135, 1.372), (.160, 1.402)], .0060, .0022, .0095), ([(.062, 1.376), (.094, 1.378), (.120, 1.404)], .0055, .0020, .0080)]
    h, heat = cords(X, Y, G, .10); x_, y_ = X - .040, Y - 1.3150; r = np.hypot((x_ * .92 + y_ * .39) / .0195, (y_ * .92 - x_ * .39) / (.0085 * (1 - .012 / .0195 * np.clip(x_ / .02, -1, 1) * .5))); e = np.maximum(1 - r ** 2, 0) ** .5; h = h + .016 * np.exp(-(X / .030) ** 2 - ((Y - 1.275) / .055) ** 2) + .010 * np.exp(-((X - .035) / .045) ** 2 - ((Y - 1.350) / .020) ** 2) - .007 * np.exp(-(r / 1.5) ** 2); h = h * smooth(.8, 1.6, r) + .0075 * e; heat = np.maximum(heat * 1.15 * smooth(1.0, 2.0, r), smooth(1.12, .80, r)); return h, heat
def beltface(x, y):
    X = np.abs(x); G = [([(.000, .040), (.012, .022), (.030, .024), (.052, .046)], .0090, .0040, .0130), ([(.000, .058), (.016, .046), (.038, .062)], .0070, .0030, .0095), ([(.000, .016), (.002, -.010), (.000, -.032)], .0085, .0060, .0170), ([(.014, .000), (.018, -.022), (.010, -.040)], .0050, .0030, .0100), ([(.024, .002), (.036, -.014), (.030, -.042), (.012, -.072)], .0055, .0030, .0110), ([(.040, .012), (.052, -.006), (.044, -.036), (.020, -.074)], .0048, .0024, .0085), ([(.034, .010), (.052, .022), (.066, .040)], .0050, .0026, .0090)]
    G += [([(.004 + .0065 * i, -.045 - .001 * i), (.004 + .006 * i, -.058 - .001 * i)], .0026, .0010, .0080) for i in range(3)] + [([(.000, -.066), (.004, -.078), (.000, -.094)], .0080, .0030, .0110)]
    h, heat = cords(X, y, G, .14); x_, y_ = X - .0265, y - .0100; r = np.hypot((x_ * .90 + y_ * .43) / .0125, (y_ * .90 - x_ * .43) / .0060); e = np.maximum(1 - r ** 2, 0) ** .5; h = h + .010 * np.exp(-(X / .020) ** 2 - ((y + .02) / .035) ** 2); return h * smooth(.8, 1.5, r) + .0060 * e, np.maximum(heat * 1.10 * smooth(1., 1.9, r), smooth(1.12, .80, r))
def torso():
    B = 'body'; add(sheet(surf(lambda u, v: tor(u * 2 * pi, .93 + .52 * v, -.004), ls(97), ls(50)), .003, L, TA, closed=True), 'bodyc'); add(revolve([(.120, 1.440), (.090, 1.452), (.068, 1.462), (.062, 1.50)], L, 48), 'bodyc')
    a, y = np.meshgrid(np.linspace(-.90, .90, 190), np.linspace(1.186, 1.408, 128), indexing='ij'); lo = 1.190 + .118 * np.minimum(np.abs(a) / .90, 1) ** 1.05; y = lo + (1.404 + .022 * np.abs(a) - lo) * (y - 1.186) / .222; relief(CF, chestface, a, y, B, TA)
    for s in (1, -1):
        ch = lambda a, y: tk(a * s, y, .0060); g = lambda a, y: tk((pi - a) * s, y, .003)
        free(ch, [[(0, 1.402), (.28, 1.414), (.78, 1.434)], [(.78, 1.434), (1.04, 1.392), (1.20, 1.325), (1.52, 1.280)], [(1.52, 1.280), (1.52, 1.205)], [(1.52, 1.205), (1.0, 1.205), (.45, 1.180), (0, 1.142)], [(0, 1.142), (0, 1.402)]], B, TA, step=.012, r=.0030, scale=(.19, 1.), open_=(4,), seed=30, th=.005, mat=MC, hot=(3,))
        # a heavy frame round the face, down to its point
        p = kn.seg2([(0, 1.178), (.28, 1.214), (.62, 1.262), (.95, 1.312)], 70); q = kn.at(ch, p); N = kn.normal_at(ch, p, TA); add(shift(tube(q + N * .003, .0050 * (1 - .5 * ls(70)), RM, 10, r2=.0085 * (1 - .4 * ls(70)), up=N)), B); add(tube(q + N * .0006 - V3(0, .007, 0), .0010, HR, 6, r2=.0030, up=N), B); seam(ch, [(1.02, 1.330), (1.20, 1.285), (1.45, 1.262)], B, TA, .0026, .0030); seam(ch, [(.80, 1.420), (.98, 1.370), (1.10, 1.300)], B, TA, .0026, .0030); stud(ch, [(1.30, 1.228), (.92, 1.226)], B, TA)
        # belly: broad lames with a point in the middle
        for k in range(4):
            y0 = 1.182 - .047 * k; t = lambda a, y0=y0: y0 - .034 * np.exp(-(a / .42) ** 1.3) + .012 * np.maximum(a - .8, 0); f = lambda u, v, t=t: (lambda a: tk(a * s, t(a) - .056 * v, -.0070 + .0072 * v))(1.60 * u); pl(f, 57, 8, B, TA, .0030, mat=(MC, M1)[k % 2], edges=('v1',)); w = ls(50); e = f(w, 0 * w + .90); add(tube(e, .0010, HR, 6, r2=.0016 + .0018 * np.sin(w * 21 + k) ** 2), B); stud(f, [(.80, .55)], B, TA, .0034)
        free(g, [[(0, 1.432), (.45, 1.435), (.80, 1.425)], [(.80, 1.425), (1.00, 1.36), (1.12, 1.30), (1.62, 1.268)], [(1.62, 1.268), (1.62, 1.170)], [(1.62, 1.170), (.8, 1.175), (0, 1.140)], [(0, 1.140), (0, 1.432)]], B, TA, step=.015, r=.0030, scale=(.18, 1.), open_=(4,), seed=33, hot=(3,))
        for pts in ([(.05, 1.40), (.35, 1.31), (.95, 1.26), (1.5, 1.25)], [(.05, 1.30), (.35, 1.22), (.9, 1.20)], [(.5, 1.42), (.62, 1.34), (.70, 1.27)]): seam(g, pts, B, TA, .0028, .0034)
    for k in range(4): c = lambda a, k=k: 1.180 - .046 * k - .030 * np.abs(a - pi) ** 2; pl(lambda u, v, c=c: (lambda a: tk(a, c(a) - .060 * v, lerp(-.006, .0015, v)))(pi - 1.62 + 3.24 * u), 81, 8, B, TA, .0028, edges=('v1',), mat=M1 if k % 2 else MC)
    for y in np.linspace(1.17, 1.40, 5): p = tk(np.array([pi]), np.array([y]), .004)[0]; horn([p + V3(0, -.012, .006), p + V3(0, .006, -.018), p + V3(0, .024, -.034)], .013, B, th=.7, up=(0, 1, 0))
    # collar
    w = lambda u: u * 2 * pi; r = curve([1.395, 1.43, 1.46, 1.480], [.186, .152, .124, .116]); col = lambda a, y, o=0.: np.stack([np.sin(a) * (r(y) + o), y + 0 * a, np.cos(a) * (r(y) + o) * .88 + .004], -1); dip = lambda a: np.exp(-((np.minimum(a, 2 * pi - a)) / .5) ** 2); pl(lambda u, v: col(w(u), lerp(1.392 - .014 * dip(w(u)), 1.462, v)), 97, 12, B, (0, 1.38, 0), .0032, closed=True, edges=('v1',), mat=MC); stud(lambda a, y: col(a, y, .001), [(x, 1.432) for x in (.55, -.55, 1.4, -1.4)], B, (0, 1.38, 0), .0046)
    # waist: a lame, two belts, buckles on the hips, a bit of chain
    pl(lambda u, v: tk(w(u), lerp(1.030, .958, v), lerp(-.010, .004, v ** 1.4)), 121, 12, B, TA, .0026, closed=True, mat=M2); a = np.linspace(0, 2 * pi, 121)
    for yf, o, hw in ((lambda a: 1.012 + .010 * np.cos(a * 2), .0055, .014), (lambda a: .966 + .010 * np.cos(a), .0110, .017)):
        P = np.stack([tk(a, yf(a) + h, o + .0010 * (1 - (h / hw) ** 2)) for h in np.linspace(-hw, hw, 6)], 1); add(sheet(P, .0044, L, TA, closed=True), B); bf = lambda a, y, o=o: tk(a, y, o + .001)
        for h in (-hw * .88, hw * .88): p = tk(a, yf(a) + h, o + .0012); p[-1] = p[0]; add(tube(p, .0014, RM, 6, closed=True, caps=False), B)
        x = np.array([v for v in np.linspace(0, 2 * pi, 26)[1:-1] if min(v, 2 * pi - v) > .5]); stud(bf, np.stack([x, yf(x)], 1), B, TA, .0036)
        for x in (.74, -.74): P0 = bf(np.array([x]), np.array([yf(x)]))[0]; n0 = len(armorlib.PARTS); bk.buckle(P0 + unit(P0 * [1, 0, 1]) * .003, unit(P0 * [1, 0, 1]), (0, 1, 0), .018, hw + .004, B); [m.update(mat='chrome_dark') for m in armorlib.PARTS[n0:]]
    import quartz as qz
    for s in (1, -1): x = np.linspace(.86, 1.40, 24); p = tk(x * s, .952 - .026 * np.sin((x - .86) / .54 * pi), .016); qz.chain(p, B, .0120, .0045, .0014, 'chrome_dark')

# ============================================================ HIPS
ZF = hip(np.array([0.]), np.array([.962]), -.012)[0][2]
def tabard():
    f = lambda u, v: (lambda x: np.stack([x * (.105 + .014 * v), .930 - .80 * v, ZF + .002 + .020 * v], -1))(u * 2 - 1); add(sheet(surf(f, ls(21), ls(50)), .003, 'bloodcloth', (0, .6, 0)), 'tabard')
def cape():
    def f(u, v): a = (u * 2 - 1) * 1.30; r = 1 + .75 * v; return np.stack([np.sin(a) * .235 * r, .965 - .80 * v + 0 * u, -np.cos(a) * .215 * r + .012 * np.sin(u * 40) * v], -1)
    add(sheet(surf(f, ls(49), ls(40)), .003, 'bloodcloth', (0, .8, 0)), 'cape')
def skirt():
    ax = (0, .8, 0)
    for k, d in enumerate(PANELS): a = np.array([rad(d)]); BONES[f'kz{k}'] = hip(a, np.array([.962]), -.012)[0]
    # the demon's head on the buckle, a plate behind it
    W = lambda y: np.interp(y, [-.098, -.080, -.040, .000, .030, .055, .070], [.004, .020, .046, .060, .068, .070, .058]); c = V3(0, .938, ZF + .040); sf = lambda x, y: c + np.stack([x, y + 0 * x, .016 - 3.4 * x ** 2 - 1.2 * (y - .01) ** 2], -1); u, v = np.meshgrid(np.linspace(-1, 1, 110), np.linspace(-.098, .070, 120), indexing='ij'); Q, N = relief(sf, beltface, u * W(v), v, 'kz0', tuple(c - V3(0, 0, .3)), .006); e = np.vstack([Q[0], Q[:, -1], Q[-1][::-1], Q[:, 0][::-1]]); add(tube(resample(e, 160), .0034, RM, 8, closed=False), 'kz0')
    pl(lambda u, v: c + np.stack([(u * 2 - 1) * (.052 - .040 * v ** 2), .058 - .140 * v + 0 * u, -.012 + 0 * u - .9 * ((u * 2 - 1) * .05) ** 2], -1), 21, 20, 'kz0', ax, .002, mat=M2)
    for s in (1, -1): horn([c + V3(.040 * s, .040, .006), c + V3(.066 * s, .062, .008), c + V3(.074 * s, .092, .012)], .0130, 'kz0', th=.6, up=(0, 0, 1)); horn([c + V3(.058 * s, .010, .000), c + V3(.082 * s, .012, .002), c + V3(.098 * s, .030, .004)], .0100, 'kz0', th=.6, up=(0, 0, 1))
    g = lambda u, v, o=0.: np.stack([(u - .5) * -2 * .098, .958 - .30 * v + 0 * u, BONES['kz3'][2] - .006 - o - .018 * v + .030 * np.abs(2 * u - 1) ** 2], -1); add(sheet(surf(g, ls(25), ls(30)), .003, L, ax), 'kz3')
    for s, ks in ((1, (1, 2)), (-1, (5, 4))):
        b1, b2 = f'kz{ks[0]}', f'kz{ks[1]}'; f0 = lambda u, v: hip(rad(16 + 62 * u) * s, .958 - .075 * v, -.008); add(sheet(surf(f0, ls(33), ls(20)), .0025, L, ax), b1); f0 = lambda u, v: hip(rad(104 + 62 * u) * s, .958 - .20 * v, -.010); add(sheet(surf(f0, ls(33), ls(20)), .0025, L, ax), b2)
        # three angular plates that lock into each other like the arms of a cross
        f = lambda d, y: hip(rad(d) * s, y, .008 + .006 * np.sin(np.clip((d - 30) / 70, 0, 1) * pi)); h = lambda d, y: f(d, y) + .006 * np.stack([np.sin(rad(d) * s), 0 * d, np.cos(rad(d) * s)], -1); k_ = lambda d, y: hip(rad(d) * s, y, .003); P_ = lambda *p: [[p[i], p[(i + 1) % len(p)]] for i in range(len(p))]
        free(h, [[(52, .952), (72, .960), (96, .952)], [(96, .952), (101, .86), (92, .800)], [(92, .800), (74, .776), (62, .812)], [(62, .812), (56, .850), (52, .952)]], b1, ax, step=.010, r=.0034, scale=(.0042, 1.), seed=41, hot=(2, 3))
        free(f, P_((30, .925), (54, .932), (56, .880), (50, .862), (31, .858)), b1, ax, step=.009, r=.0032, scale=(.0042, 1.), seed=42, hot=(2, 3), mat=MC)
        free(k_, [[(58, .856), (88, .840)], [(88, .840), (90, .72), (80, .600)], [(80, .600), (68, .630), (60, .690)], [(60, .690), (50, .694), (43, .702)], [(43, .702), (43, .752), (50, .764)], [(50, .764), (56, .800), (58, .856)]], b1, ax, step=.010, r=.0034, scale=(.0042, 1.), seed=43, hot=(2, 3, 5))
        free(lambda d, y: hip(rad(d) * s, y, .002), [[(94, .955), (116, .962), (136, .950)], [(136, .950), (134, .84), (120, .765)], [(120, .765), (100, .800), (94, .955)]], b2, ax, step=.012, r=.0032, scale=(.0042, 1.), seed=44, hot=(2,), mat=M2)
        seam(h, [(60, .935), (80, .92), (88, .84)], b1, ax, .0022, .0024); seam(k_, [(66, .83), (74, .74), (78, .64)], b1, ax, .0024, .0026); stud(h, [(58, .940), (91, .940), (90, .815)], b1, ax, .0042); stud(f, [(34, .914), (34, .870), (49, .871)], b1, ax, .0042); stud(k_, [(48, .714), (48, .742), (82, .640)], b1, ax, .0042)
        for d in (62, 84): x = h(np.array([float(d)] * 2), np.array([.985, .915])); p = np.linspace(x[0] * [.97, 1, .97], x[1], 12); N = unit(p * [1, 0, 1]); T = unit(np.cross([0, 1, 0], N)); add(sheet(np.stack([p + N * .004 + T * q for q in (-.010, 0, .010)], 1), .003, L, ax), b1); n0 = len(armorlib.PARTS); bk.buckle(p[7] + N[7] * .007, N[7], (0, 1, 0), .012, .010, b1); [m.update(mat='chrome_dark') for m in armorlib.PARTS[n0:]]

# ============================================================ SHOULDERS: both a plain plate; over it lava on the right one, a crest of spikes on the left
ax_ = (.215, 1.34, -.01); _Q = [-1, -.72, -.38, 0, .38, .72, 1]; _c3 = lambda x, y, z: (curve(_Q, x), curve(_Q, y), curve(_Q, z))
_in = _c3([.176, .160, .136, .122, .136, .160, .176], [1.322, 1.420, 1.520, 1.562, 1.524, 1.424, 1.318], [-.118, -.112, -.066, 0, .070, .122, .134]); _out = _c3([.392, .366, .372, .438, .372, .364, .396], [1.240, 1.318, 1.398, 1.452, 1.398, 1.316, 1.232], [-.110, -.108, -.062, 0, .066, .114, .120])
def P_(q, s, o=0.):
    q = np.clip(q, -1, 1); a, b = np.stack([c(q) for c in _in], -1), np.stack([c(q) for c in _out], -1); w = np.sin(pi * np.clip(s, 0, 1) ** .9); k = np.abs(q); p = a + (b - a) * np.asarray(s)[..., None]; p[..., 1] += w * (.034 * (1 - k ** 2) - .006 * k ** 2) - .030 * np.sin(np.clip(s / .32, 0, 1) * pi) * (1 - k) ** 1.5; p[..., 2] += SH[2] + np.sign(q) * w * .024 * k ** 1.2; p[..., 0] += .010 * w * k
    return p + np.asarray(o)[..., None] * unit(p - np.array(ax_)) if np.ndim(o) else p + o * unit(p - np.array(ax_))
def shoulder():
    B = 'sode'; pl(lambda u, s: P_(u * 2 - 1, s, -.006), 81, 24, B, ax_, .0034, th=.0044, mat=MC); u = np.linspace(-1, 1, 100)
    # standing collar plate against blows at the neck
    c = lambda u, v: P_(u * 1.0 - .5, 0 * u + .03) + np.stack([-.010 * v + 0 * u, (.052 * np.sin(u * pi) ** .7) * v, 0 * u], -1); pl(c, 49, 12, B, (.30, 1.45, 0), .0032, mat=M1); add(tube(P_(u, 0 * u + .985, .0005), .0012, HR, 6, r2=.0026), B)
    pl(lambda u, s: P_(u * 2 - 1, .34 + .66 * s, -.014) + np.stack([0 * u, -.034 * np.abs(2 * u - 1) ** 1.5 - .006, 0 * u], -1), 81, 14, B, ax_, .0030, mat=M2)
def lavashoulder():
    """built on the left, mirrored to his right"""
    n0 = len(armorlib.PARTS); B = 'sodey'; g = np.random.default_rng(12); G = []
    # ropes start at the neck and the front edge, wind over the ball and run together at the horn behind
    for i in range(10): q0 = -.62 + .165 * i; s0 = .06 + .05 * (i % 2); w = g.uniform(-1, 1, 3); G.append(([(q0 * .30, s0 * .24), (q0 * .27 + .020 * w[0], .070), (q0 * .21 - .020 + .016 * w[1], .125), (q0 * .15 - .055 + .012 * w[2], .185), (-.075 + q0 * .06, .236)], g.uniform(.009, .0135), g.uniform(.006, .009), g.uniform(.014, .022)))
    for i in range(6): y = .035 + .034 * i; w = g.uniform(-1, 1, 2); G.append(([(.262, y + .01), (.205, y + .012 * w[0]), (.140, y + .020 + .012 * w[1]), (.085, y + .034)], .0085, .0045, .014))
    for i in range(5): y = .050 + .036 * i; G.append(([(-.262, y), (-.200, y + .010), (-.140, y + .030)], .0085, .0050, .013))
    for i in range(7): x = -.17 + .058 * i; w = g.uniform(-1, 1); G.append(([(x, .245), (x + .012 * w, .205), (x * .85 - .010 * w, .165)], .0105, .0050, .017))
    fd = lambda q, s: (lambda h, t: (h * smooth(0, .05, s) * smooth(1., .90, np.abs(q)), t))(*cords(q * .27, s * .25, G, .22, 1.5)); q, s = np.meshgrid(np.linspace(-1, 1, 250), np.linspace(.045, 1, 130), indexing='ij'); Q, N = relief(lambda q, s: P_(q, s, .004 + .012 * np.sin(pi * s)), fd, q, s, B, ax_, .008)
    e = np.vstack([Q[0], Q[:, -1], Q[-1][::-1]]); add(shift(tube(resample(e, 200), .0050, RM, 10)), B)
    # a front wing that drops to a point over the chest, the horn behind, a tall one by the neck
    f = lambda u, v: P_(np.array(.55 + .45 * u), v, .010); p = P_(np.array([-.20]), np.array([.80]), .012)[0]; horn([p + V3(-.045, -.020, .020), p + V3(.020, .016, -.012), p + V3(.066, .044, -.044), p + V3(.108, .096, -.074)], .0300, B, mat=MC, th=.80, up=(0, 1, .4), sides=12); p = P_(np.array([-.05]), np.array([.16]), .010)[0]; horn([p + V3(.006, -.030, 0), p + V3(0, .030, 0), p + V3(-.004, .078, -.006), p + V3(-.004, .122, -.012)], .0300, B, th=.45, up=(1, 0, 0))
    for q_, s_, l in ((-.52, .62, .040), (.22, .84, .030), (-.70, .90, .034)): p = P_(np.array([q_]), np.array([s_]), .010)[0]; D = unit(p - V3(*ax_)); horn([p - D * .012, p + D * l * .5 + V3(0, .008, -.004), p + D * l + V3(0, .024, -.012)], .0120, B, th=.8)
    armorlib.PARTS[n0:] = [dict(mirror(m), bone=B) for m in armorlib.PARTS[n0:]]
def crestshoulder():
    B = 'sodex'
    for k in range(3):      # lames that climb over each other, fire between them
        a0, a1 = .10 + .26 * k, .42 + .29 * k; f = lambda u, s, k=k, a0=a0, a1=a1: (lambda q: P_(q, lerp(a0, a1 + .06 * np.cos(q * pi / 2) ** 2, s), .012 - .003 * k + .010 * s))((u * 2 - 1) * (1 - .04 * k)); pl(f, 97, 12, B, ax_, .0034, mat=(M1, MC, M1)[k]); w = ls(80); add(tube(f(w, 0 * w + .90), .0011, HR, 6, r2=.0020 + .0022 * np.sin(w * 31 + k) ** 2), B); stud(f, [(.08, .5), (.92, .5), (.30, .6), (.70, .6)], B, ax_, .0044)
        for u, l in ((.36, .050), (.56, .062), (.76, .046)): p = f(np.array([u]), np.array([.55]))[0]; D = unit(p - V3(*ax_)); horn([p - D * .012, p + D * l * .45, p + D * l * .85 + V3(0, .016 - .006 * k, -.010)], .0150 - .0012 * k, B, mat=MC, th=.85)
    f = lambda q, s: P_(q, s, .018); free(f, [[(-.55, .10), (0, .055), (.55, .10)], [(.55, .10), (.62, .24), (.40, .33)], [(.40, .33), (0, .40), (-.40, .33)], [(-.40, .33), (-.62, .24), (-.55, .10)]], B, ax_, step=.009, r=.0034, scale=(.24, .25), seed=66, hot=(2,), mat=MC)
def arm():
    B = 'arm'; ax = (SH[0], 1.25, SH[2]); r = curve([1.08, 1.12, 1.18, 1.26, 1.34, 1.42, 1.45], [.046, .054, .060, .063, .065, .064, .046]); c = cyl(SH, r); add(grid(surf(lambda u, v: c(u * 2 * pi, 1.085 + .365 * v), ls(61), ls(40)), U), 'armc'); add(sm.mail(lambda u, v: c(u * 2 * pi, 1.095 + .13 * v, .002), 44, 22, ax, ML, size=.0058), 'armc')
    for k in range(5):
        t = 1.336 - .040 * k; f = lambda u, v, t=t, k=k: (lambda a: c(a, t - .052 * v + .012 * np.cos(a - pi / 2) - .010 * np.exp(-((qa(a - pi / 2)) / .5) ** 2) * v, .0060 + .0085 * v))(u * 2 * pi); pl(f, 73, 8, B, ax, .0030, closed=True, mat=(M1, MC)[k % 2], edges=('v1',)); w = ls(73); p = f(w, 0 * w + .88); p[-1] = p[0]; add(tube(p, .0010, HR, 6, r2=.0014 + .0024 * np.sin(w * 2 * pi * 3 + k * 2) ** 2, closed=True, caps=False), B); stud(f, [(.12, .5), (.38, .5)], B, ax, .0036)
def forearm():
    B = 'fore'; ax = (EL[0], 1.0, EL[2]); r = curve([.862, .885, .92, .98, 1.05, 1.10, 1.135, 1.165], [.034, .034, .038, .046, .053, .057, .057, .042]); c = cyl(EL, r); add(grid(surf(lambda u, v: c(u * 2 * pi, .862 + .305 * v), ls(49), ls(30)), U), 'forec'); add(sm.mail(lambda u, v: c(u * 2 * pi, 1.050 + .110 * v, .002), 40, 17, ax, ML, size=.0056), 'forec'); P0 = rad(75); w = lambda u: P0 - pi + u * 2 * pi
    v = lambda a, y, o=0.: c(a, y, .0070 + .009 * smooth(.915, .888, y) + o); pl(lambda u, t: v(w(u), lerp(.892, 1.058 + .016 * np.cos(w(u) - P0), t)), 97, 24, B, ax, .0030, closed=True, mat=M1)
    # outer guard: chevron and a fan of ribs with fire between them
    o = lambda a, y: c(P0 + a, y, .0155 + .010 * np.exp(-(np.abs(a) / .7) ** 2)); free(o, [[(-1.10, 1.052), (0, 1.084), (1.10, 1.052)], [(1.10, 1.052), (1.16, 1.000), (.98, .985)], [(.98, .985), (0, 1.020), (-.98, .985)], [(-.98, .985), (-1.16, 1.000), (-1.10, 1.052)]], B, ax, step=.008, r=.0032, scale=(.066, 1.), seed=61, hot=(2,), mat=MC)
    G = [([(.060 * np.sin(b) * 0 + .003 * np.sign(b), .912), (.030 * np.sin(b), .940 + .010 * np.cos(b)), (.075 * np.sin(b), .915 + .092 * np.cos(b) ** .8)], .0032, .0058, .0075) for b in rad(np.array([-68, -50, -33, -16, 0, 16, 33, 50, 68]))]; fd = lambda a, y: cords(a * .062, y, G, .25, 1.6); a, y = np.meshgrid(np.linspace(-1.02, 1.02, 110), ls(80), indexing='ij'); y = lerp(.902 + 0 * a, 1.014 - .034 * np.abs(a) ** 1.2, y); Q, _ = relief(lambda a, y: c(P0 + a, y, .0120 + .006 * np.exp(-(np.abs(a) / .7) ** 2)), fd, a, y, B, ax); e = np.vstack([Q[0], Q[:, -1], Q[-1][::-1], Q[:, 0][::-1]]); add(tube(resample(e, 150), .0028, RM, 8), B); stud(o, [(-.95, 1.030), (.95, 1.030)], B, ax, .0042)
    # elbow: winged cop with three horns to the back
    K = V3(EL[0], 1.120, EL[2]); KA = tuple(K); E0 = rad(130); cp = lambda a, y, o=0.: (lambda r_: np.stack([K[0] + np.sin(E0 + a) * r_, y + 0 * a, K[2] + np.cos(E0 + a) * r_], -1))(.0715 + o + .024 * np.exp(-(np.abs(a) / .5) ** 1.6) * np.maximum(1 - np.abs(y - 1.122) / .080, 0) ** .8 - 2.6 * np.maximum(np.abs(y - 1.12) - .014, 0) ** 2)
    for y0, h, o, m in ((1.152, .020, -.001, M1), (1.120, .026, .004, MC), (1.088, .020, .000, M1)): pl(lambda u, t, y0=y0, h=h, o=o: (lambda a: cp(a, y0 + (t * 2 - 1) * h * (1 - .30 * np.minimum(np.abs(a) / 2, 1)) + .010 * np.exp(-(a / .5) ** 2), o))((u * 2 - 1) * 2.0), 85, 9, B, KA, .0030, mat=m)
    for a_, y_, l in ((0, 1.128, .066), (-.55, 1.140, .042), (.55, 1.112, .042)): p = cp(np.array([a_]), np.array([y_]), .002)[0]; D = unit((p - K) * [1, .3, 1]); horn([p - D * .014, p + D * l * .45 + V3(0, .008, 0), p + D * l + V3(0, .030, 0)], .0150, B, mat=MC, th=.75)
def hand():
    def glow(e, ax): [kn.line(lambda x, y: e(x, y), q, 'hand', ax, .0015, HR, .0002) for q in ([(.12, .10), (.5, .62), (.88, .10)], [(.12, .45), (.5, .97), (.88, .45)], [(.5, .05), (.44, .3), (.55, .6)])]
    sm.two_hands(lambda: sm.gauntlet(M1, M2, RM, RM, M1, L, glow))

# ============================================================ LEGS (left)
def leg():
    B = 'leg'; ax = (HI[0], .7, 0); r = curve([.44, .48, .53, .62, .75, .88, .96, .99], [.052, .072, .080, .088, .094, .097, .088, .066]); c = cyl(HI, r); add(grid(surf(lambda u, v: c(u * 2 * pi, .445 + .54 * v), ls(49), ls(40)), U), 'legc'); add(sm.mail(lambda u, v: c(u * 2 * pi, .455 + .20 * v, .002), 60, 28, ax, ML, size=.0060), 'legc'); f = lambda a, y: c(a, y, .009 + .010 * np.exp(-((a - .15) / .75) ** 2))
    pl(lambda u, v: (lambda a: f(a, lerp(.600 + .012 * np.cos(a), .842 + .020 * np.cos(a - .8), v)))((u * 2 - 1) * pi), 97, 34, B, ax, .0030, closed=True, mat=MC); g = lambda a, y: f(a, y) + .0055 * np.stack([np.sin(a), 0 * a, np.cos(a)], -1)
    free(g, [[(-.50, .845), (.1, .862), (.85, .850)], [(.85, .850), (1.02, .76), (.84, .660)], [(.84, .660), (.45, .622), (.05, .606)], [(.05, .606), (-.42, .650), (-.66, .74), (-.50, .845)]], B, ax, step=.010, scale=(.10, 1.), seed=70, hot=(1, 2, 3)); seam(g, [(-.20, .84), (.30, .75), (.10, .64)], B, ax, .0030, .0040); seam(g, [(.60, .84), (.62, .74), (.40, .65)], B, ax, .0026, .0036); stud(g, [(-.40, .825), (.74, .828), (.86, .720), (-.48, .715)], B, ax, .0044)
    for k, (y, o) in enumerate(((.558, .019), (.594, .0155))): pl(lambda u, v, y=y, o=o: (lambda a: c(a, y + .046 * v - .020 * np.exp(-(a / .40) ** 2) * (1 - v), o + .006 * (1 - v) + .012 * np.exp(-(a / .40) ** 2)))((u * 2 - 1) * 1.95), 61, 8, B, ax, .0030, mat=M1 if k else MC)
def shin():
    B = 'shin'; ax = (KN[0], .3, -.004); r = curve([.085, .11, .16, .25, .33, .40, .47, .53, .56], [.046, .043, .043, .053, .059, .057, .060, .064, .048]); c = cyl(KN, r); keel = lambda a: .017 * np.exp(-(np.abs(a) / .30) ** 1.5); wa = lambda u: (u * 2 - 1) * pi; add(grid(surf(lambda u, v: c(u * 2 * pi, .085 + .475 * v), ls(49), ls(40)), U), 'shinc')
    f = lambda a, y: c(a, y, .0090 + keel(a) * smooth(.10, .20, y) + .012 * smooth(.150, .110, y)); pl(lambda u, v: f(wa(u), lerp(.112 + .008 * np.cos(wa(u)), .415 - .022 * (1 - np.cos(wa(u))) / 2, v)), 109, 46, B, ax, .0034, closed=True, mat=M1); a = np.linspace(-pi, pi, 80); p = f(a, .124 + .008 * np.cos(a)); p[-1] = p[0]; add(tube(p, .0012, HR, 6, r2=.0022 + .0034 * np.sin(a * 3.5) ** 2, closed=True, caps=False), B); seam(f, [(0, .150), (0, .27), (0, .34)], B, ax, .0034, .0044)
    # an upper shield that ends in a point, lines that sweep down to the ankle
    g = lambda a, y: c(a, y, .0165 + keel(a) * 1.1); free(g, [[(-1.45, .425), (0, .445), (1.45, .425)], [(1.45, .425), (1.40, .365), (.70, .325)], [(.70, .325), (.25, .285), (0, .245)], [(0, .245), (-.25, .285), (-.70, .325)], [(-.70, .325), (-1.40, .365), (-1.45, .425)]], B, ax, step=.009, scale=(.064, 1.), seed=71, hot=(1, 2, 3, 4), mat=MC, r=.0034)
    for s in (1, -1): seam(f, [(1.30 * s, .345), (.95 * s, .27), (.42 * s, .20), (.36 * s, .135)], B, ax, .0030, .0040); seam(g, [(1.20 * s, .425), (.62 * s, .375), (.10 * s, .275)], B, ax, .0026, .0034); seam(f, [(2.1 * s, .39), (2.2 * s, .27), (1.9 * s, .13)], B, ax, .0026, .0034); stud(g, [(1.30 * s, .400)], B, ax, .0046)
    # knee: a cop, a fan of ribs over it that runs out to the side, spikes
    K0 = V3(KN[0], .505, .004); KA = tuple(K0); tri = lambda x, w: np.maximum(1 - np.abs(x) / w, 0)
    def cop(a, y, o=0.): h = y - .500; r_ = .0750 + o + .022 * tri(a, .80) - .14 * np.maximum(np.abs(h) - .020, 0) - .5 * np.maximum(np.abs(h) - .055, 0); return K0 * [1, 0, 1] + np.stack([np.sin(a) * r_, y + 0 * a, np.cos(a) * r_], -1)
    up_ = lambda a: .590 - .030 * np.minimum(np.abs(a) / .9, 1); dn = lambda a: .398 + .056 * np.minimum(np.abs(a) / .9, 1); G = [([(.004 * np.sign(b), .420), (.040 * np.sin(b), .420 + .045 * np.cos(b)), (.135 * np.sin(b), .425 + .150 * np.cos(b) ** .9)], .0036, .0072, .0085) for b in rad(np.array([-78, -62, -47, -32, -16, 0, 16, 32, 47, 62, 78]))]
    a, v = np.meshgrid(np.linspace(-1.75, 1.75, 170), ls(110), indexing='ij'); Q, _ = relief(lambda a, y: cop(a, y, .001), lambda a, y: cords(a * .080, y, G, .25, 1.6), a, lerp(dn(a), up_(a), v), B, KA); e = np.vstack([Q[0], Q[:, -1], Q[-1][::-1], Q[:, 0][::-1]]); add(shift(tube(resample(e, 200), .0038, RM, 8)), B)
    p = cop(np.array([1.35]), np.array([.545]), .004)[0]; horn([p + V3(-.012, -.018, .006), p + V3(.012, .018, -.004), p + V3(.022, .062, -.014)], .0170, B, th=.5, up=(1, 0, 0)); p = cop(np.array([1.50]), np.array([.470]), .004)[0]; horn([p + V3(-.012, .010, .006), p + V3(.014, -.012, -.002), p + V3(.020, -.046, -.010)], .0150, B, th=.5, up=(1, 0, 0))
    pl(lambda u, v: (lambda a: c(a, lerp(.455, .380 - .034 * np.exp(-(a / .34) ** 2), v), lerp(.024, .0230, v) + keel(a) * 1.2))((u * 2 - 1) * 1.55), 61, 14, B, ax, .0030, mat=M2)
def foot():
    B = 'foot'; x0 = AN[0]; n0 = len(armorlib.PARTS); sm.foot(); keep = [dict(m, mat=L) for m in armorlib.PARTS[n0:] if m['bone'] == 'footc' and m['mat'] == 'leather']; del armorlib.PARTS[n0:]; armorlib.PARTS.extend(keep); ax = (x0, .03, .03); H = pi / 2; fs = (.055, 1.)
    top = curve([-.09, -.02, .02, .07, .125, .16, .20, .285], [.110, .130, .126, .102, .080, .066, .048, .012]); wd = curve([-.09, -.02, .07, .13, .16, .20, .285], [.038, .048, .050, .056, .052, .038, .0008]); s = lambda a, z, o=0.: np.stack([x0 + .003 + np.sin(a) * (wd(z) + .006 + o), .012 + np.maximum(np.cos(a), 0) ** .85 * (top(z) - .012 + .008 + o) + .013 * np.exp(-(a / .22) ** 2), z + 0 * a], -1)
    pl(lambda u, v: (lambda a: s(a, lerp(.140 + .020 * np.cos(a), .2845, v), .0005))((u * 2 - 1) * H), 49, 24, B, ax, .0030, mat=MC); seam(s, [(0, .165), (0, .21), (0, .280)], B, ax, .0030, .0030)
    for q in (1, -1): seam(s, [(1.40 * q, .165), (.80 * q, .205), (.25 * q, .250)], B, ax, .0024, .0030)
    for i in range(4): b = .164 - .040 * i; g = lambda u, v, b=b, i=i: (lambda a: s(a, lerp(b - .060, b + .030 * np.cos(a) ** 3, v), lerp(.002, .0080, v) + .0012 * i))((u * 2 - 1) * H); pl(g, 49, 9, B, ax, .0030, mat=M1 if i % 2 else MC, edges=('v1',)); w = ls(40); add(tube(g(w, 0 * w + .90), .0010, HR, 6, r2=.0012 + .0022 * np.sin(w * 13 + i) ** 2), B)
    h = lambda u, v: (lambda a, y: np.stack([x0 + np.sin(a) * (.050 + .10 * np.maximum(y - .10, 0)), y, -.016 - np.cos(a) * (.068 - .16 * np.maximum(y - .05, 0))], -1))((u * 2 - 1) * 1.75, lerp(.014, .122 + .020 * np.cos((u * 2 - 1) * 1.75), v)); pl(h, 41, 16, B, ax, .0030, mat=MC); p = V3(x0, .100, -.078); horn([p + V3(0, -.020, .012), p + V3(0, .008, -.018), p + V3(0, .046, -.042)], .0160, B, th=.6, up=(0, 1, .4))
    z = np.linspace(-.075, .280, 40); A, B_ = np.stack([x0 + .003 + wd(z) + .004, 0 * z + .008, z], 1), np.stack([x0 + .003 - wd(z) - .004, 0 * z + .008, z], 1)[::-1]; loop = np.vstack([A, B_, A[:1]]); add(tube(loop, .0065, M2, 8, r2=.004, up=(0, 1, 0)), B); c0 = loop.mean(0); P = np.stack([c0 + (loop - c0) * t for t in ls(5)], 1) * [1, 0, 1] + V3(0, .004, 0); add(grid(P, L), 'footc')

# ============================================================ SWORD: origin in the right fist, blade along +z
def sword():
    B = 'magmasword'; E = [(.150, .030), (.185, .050), (.240, .061), (.252, .050), (.300, .057), (.309, .044), (.355, .050), (.366, .039), (.420, .047), (.500, .049), (.514, .041), (.700, .0395), (.930, .0355), (1.040, .025), (1.130, .0004)]; z = np.unique(np.concatenate([np.linspace(.150, 1.130, 260), [e[0] for e in E]])); w = np.interp(z, *zip(*E)); n = len(z); g = np.random.default_rng(4); w = w * (1 - .035 * (np.interp(z, np.linspace(.15, 1.13, 70), g.uniform(0, 1, 70)) > .78)); th = np.interp(z, [.15, .5, 1.0, 1.13], [.0100, .0078, .0056, .0006]); fu = np.minimum(np.interp(z, [.15, .22, .80, .90, .96], [.0150, .0105, .0085, .0050, .0002]), w * .5); band = np.interp(z, [.15, .35, .8, 1.13], [.010, .012, .015, .014])
    for s in (1, -1):
        for sy in (1, -1):      # (height, distance from the middle, heat)
            wb = np.maximum(w - band, fu + (w - fu) * .35); rows = [(th * .30, 0 * z, .52), (th * .34, fu * .82, .66), (th, fu, .40), (th * 1.02, fu + (wb - fu) * .22, .46), (th * .92, fu + (wb - fu) * .75, .56), (th * .80, wb, .74), (th * .42, w - (w - wb) * .35, .90), (0 * z, w, 1.)]
            P = np.stack([np.stack([s * a, sy * b, z], 1) for a, b, _ in rows], 1); heat = np.stack([0 * z + h for *_, h in rows], 1); m = grid(P, FL, np.stack([.015 + .965 * heat, np.repeat(z[:, None] * 1.9, len(rows), 1) + .11 * np.arange(len(rows)) + .5 * (s > 0) + .23 * (sy > 0)], -1)); add(m if s * sy < 0 else dict(m, F=m['F'][:, ::-1]), B)
            add(tube(P[:200, 2], .0011, RM, 6), B)
    # block with a four-pointed star on each side, arms that end in claws
    box = lambda p, w, h, mat=M1, up=(1, 0, 0): add(kn.flat(shift(tube(np.asarray(p, float), np.asarray(w, float) * 1.414, mat, 4, r2=np.asarray(h, float) * 1.414, up=up, phase=pi / 4))), B)
    box([(0, 0, .058), (0, 0, .066), (0, 0, .138), (0, 0, .150)], [.0120, .0165, .0165, .0110], [.030, .040, .040, .030]); box([(0, 0, .146), (0, 0, .176), (0, 0, .215)], [.0140, .0125, .0060], [.026, .018, .0015], MC)
    for s in (1, -1):
        a, b = np.meshgrid(np.linspace(-1, 1, 61), np.linspace(-1, 1, 61), indexing='ij'); R = np.maximum(np.abs(a), np.abs(b)); pin = 1 - .16 * (1 - np.minimum(np.abs(a), np.abs(b)) / np.maximum(R, 1e-6)) * R; ridge = np.exp(-(np.abs(np.abs(a) - np.abs(b)) / .16) ** 2); X = .0165 + .011 * (1 - R) ** 1.0 + .004 * ridge * R; P = np.stack([s * X, a * pin * .048, .102 + b * pin * .048], -1); heat = np.clip(.95 * (1 - ridge) * np.sin(np.clip(R, 0, 1) * pi) ** .7 * (.55 + .45 * np.sin(R * 26) ** 2), 0, 1); m = grid(P, FL, np.stack([.015 + .97 * heat, .3 * b + .2 * a + .5 * s], -1)); add(m if s > 0 else dict(m, F=m['F'][:, ::-1]), B); e = np.vstack([P[:, 0], P[-1], P[::-1, -1], P[0][::-1]]); add(tube(resample(e, 120), .0030, RM, 8), B)
        # the claw: out, forward, and hooked back in
        p = spline([(0, .036 * s, .100), (0, .070 * s, .096), (0, .104 * s, .104), (0, .126 * s, .136), (0, .122 * s, .176), (0, .092 * s, .214)], 60); t = ls(60); r = np.interp(t, [0, .25, .5, .8, 1], [.0165, .0140, .0185, .0120, .0006]); add(shift(tube(p, r * .52, M1, 10, r2=r, up=(1, 0, 0))), B); T, n_, b_ = frames(p, (1, 0, 0)); inner = np.sign((b_ * (V3(0, .080 * s, .160) - p)).sum(1))[:, None]; add(tube((p + b_ * inner * r[:, None] * .93)[14:], np.interp(t[14:], [.23, .6, 1], [.0022, .0040, .0006]), MO, 8), B); horn([(0, .098 * s, .094), (0, .122 * s, .084), (0, .148 * s, .086)], .0100, B, th=.6, up=(1, 0, 0))
    # long grip, steel collars, a spiked head
    zz = np.linspace(.062, -.200, 60); add(shift(tube(np.stack([0 * zz, 0 * zz, zz], 1), .0126, L, 20, r2=.0142, up=(1, 0, 0))), B); t = ls(700); a = t * 2 * pi * 17; add(tube(np.stack([np.cos(a) * .0130, np.sin(a) * .0146, .052 - .176 * t], 1), .0014, L, 6), B)
    q = spline(np.c_[np.array([(.0125, -.124), (.0165, -.132), (.0165, -.150), (.0125, -.158), (.0115, -.180), (.0150, -.196), (.0190, -.204), (.0190, -.214), (.0110, -.226), (.0100, -.240)]), np.zeros(10)], 70)[:, :2]; add(shift(revolve(q, M1, 24, axis='z')), B); add(xform(torus(.0170, .0016, HR, 32, 6), t=(0, 0, -.141)), B)
    box([(0, 0, -.236), (0, 0, -.250), (0, 0, -.276), (0, 0, -.318)], [.0080, .0165, .0150, .0006], [.0080, .0165, .0150, .0006], MC)
    for i in range(4): e = i * pi / 2 + pi / 4; d = V3(np.cos(e), np.sin(e), 0); horn([d * .008 + V3(0, 0, -.246), d * .022 + V3(0, 0, -.250), d * .031 + V3(0, 0, -.242)], .0080, B, th=.7, hot=False)
def build():
    head(); torso(); skirt(); tabard(); cape(); shoulder(); lavashoulder(); crestshoulder(); arm(); forearm(); hand(); leg(); shin(); foot(); sword(); return armorlib.PARTS, BONES
if __name__ == '__main__':
    import pickle, time; t = time.time(); armorlib.PARTS.clear(); parts, bones = build(); tot = {}
    for m in parts: tot[m['bone']] = tot.get(m['bone'], 0) + len(m['F'])
    print(tot, 'quads', sum(tot.values()), f'{time.time() - t:.0f}s'); print('NaN in', [(m['bone'], m['mat']) for m in parts if not np.isfinite(m['V']).all()])
    merged = {}
    for m in parts: merged.setdefault((m['bone'], m['mat']), []).append(m)
    out = []
    for (b, mat), ms in merged.items(): N = np.concatenate([kn.flat_normals(m) if m.get('flat') else normals(m) for m in ms]); j = join(ms); out.append(dict(bone=b, mat=mat, V=j['V'].astype(np.float32), F=j['F'].astype(np.int32), UV=j['UV'].astype(np.float32), N=N.astype(np.float32)))
    pickle.dump(dict(parts=out, bones={k: list(map(float, v)) for k, v in bones.items()}), open(sys.argv[1], 'wb'))
