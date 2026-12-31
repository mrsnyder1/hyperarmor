"""The crystal knight king: faceted diamond plates in polished chrome rims, crown helm, chainmail, greatsword. usage: knight.py out.pkl
Same joints and space as samurai.py. Plates are cut like stones: an outline in surface coordinates is filled with flat triangles ("facets"), so silhouettes and reflections are faceted for real."""
import sys, numpy as np
from armorlib import *
import armorlib, samurai as sm
from samurai import SH, EL, WR, HI, KN, AN, tor, cyl, orient, mail, GRIP
from scipy.spatial import Delaunay
D, C, U, K = 'crystal', 'chrome', 'undersuit', 'chrome_dark'; rad = np.radians; X0 = np.array([1., 0, 0])
BONES = {k: v for k, v in sm.BONES.items() if k not in ('oxhorns', 'saya', 'katana') and not k.startswith('kz')}
BONES.update(greatsword=V3(0, 0, 0), headc=BONES['head'])

# ============================================================ cutting
def seg2(p, n=40):
    p = np.array(p, float)
    return np.stack([np.linspace(p[0, k], p[1, k], n) for k in (0, 1)], 1) if len(p) == 2 else spline(np.c_[p, np.zeros(len(p))], n)[:, :2]
def inside(q, poly):
    a, b = poly, np.roll(poly, -1, 0); x, y = q[:, 0, None], q[:, 1, None]; c = ((a[:, 1] > y) != (b[:, 1] > y)); d = np.where(np.abs(b[:, 1] - a[:, 1]) < 1e-12, 1e-12, b[:, 1] - a[:, 1])
    return (c & (x < (b[:, 0] - a[:, 0]) * (y - a[:, 1]) / d + a[:, 0])).sum(1) % 2 == 1
def at(f, q): return f(q[:, 0], q[:, 1])
def normal_at(f, q, axis, e=1e-3):
    du, dv = f(q[:, 0] + e, q[:, 1]) - f(q[:, 0] - e, q[:, 1]), f(q[:, 0], q[:, 1] + e) - f(q[:, 0], q[:, 1] - e); n = unit(np.cross(du, dv)); s = np.sign((n * (at(f, q) - np.asarray(axis, float))).sum(1, keepdims=True)); s[s == 0] = 1; return n * s
def cut(f, segs, bone, axis, step=.034, th=.0035, rim=.0024, mat=D, rimmat=C, seed=1, bstep=.013, open_=(), scale=None, lift=0., both_=False):
    """facets inside the outline 'segs' (list of control point lists in surface coordinates), rim beading along all sides but those listed in open_"""
    r = np.random.default_rng(seed); S = [seg2(s, 60) for s in segs]; mid = np.vstack(S).mean(0)[None]
    if scale is None: e = 1e-3; scale = [np.linalg.norm(f(mid[:, 0] + e, mid[:, 1]) - f(mid[:, 0] - e, mid[:, 1])) / 2 / e, np.linalg.norm(f(mid[:, 0], mid[:, 1] + e) - f(mid[:, 0], mid[:, 1] - e)) / 2 / e]
    scale = np.array(scale); B = []; keep = []
    for s in S:
        P = at(f, s); l = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(P, axis=0), axis=1))]); n = max(int(np.ceil(l[-1] / bstep)), 2); x = np.linspace(0, l[-1], n + 1); q = np.stack([np.interp(x, l, s[:, k]) for k in (0, 1)], 1); keep.append(q); B.append(q[:-1])
    poly = np.vstack(B) * scale; lo, hi = poly.min(0), poly.max(0); g = []
    for j, y in enumerate(np.arange(lo[1] + step * .3, hi[1], step * .87)):
        for x in np.arange(lo[0] + step * (.3 + .5 * (j % 2)), hi[0], step): g.append((x, y))
    g = np.array(g).reshape(-1, 2) + r.uniform(-.30, .30, (len(g), 2)) * step
    if len(g): g = g[inside(g, poly)]
    if len(g): g = g[np.sqrt(((g[:, None] - poly[None]) ** 2).sum(-1)).min(1) > step * .42]
    q = np.vstack([poly, g]) if len(g) else poly; t = Delaunay(q).simplices; c = q[t].mean(1); a = np.abs(np.cross(q[t[:, 1]] - q[t[:, 0]], q[t[:, 2]] - q[t[:, 0]])); t = t[inside(c, poly) & (a > 1e-8)]
    uv = q / scale; N = normal_at(f, uv, axis); P = at(f, uv) + N * lift; fn = np.cross(P[t[:, 1]] - P[t[:, 0]], P[t[:, 2]] - P[t[:, 0]]); fl = (fn * N[t].mean(1)).sum(1) < 0; t[fl] = t[fl][:, ::-1]
    F = np.c_[t, t[:, 2]]; V = np.vstack([P, P - N * th]); m = mesh(V, np.vstack([F, np.c_[t[:, ::-1], t[:, 0]] + len(P)]), np.vstack([q, q]), mat); m['flat'] = True; out = [m]
    if rim:
        for i, k in enumerate(keep):
            if i in open_: continue
            p = at(f, k); n = normal_at(f, k, axis); out.append(tube(p + n * (lift - th * .4), np.full(len(p), rim), rimmat, 8, r2=np.full(len(p), rim * 1.15), up=n))
    if bone: add(out, bone)
    return out
def flat(m): m = dict(m); m['flat'] = True; return m
def line(f, pts, bone, axis, r=.0022, mat=C, lift=.0008, n=40, taper=False):
    q = seg2(pts, n); p = at(f, q); N = normal_at(f, q, axis); w = np.full(n, r) * (np.sin(np.linspace(.12, np.pi - .12, n)) ** .5 if taper else 1); add(tube(p + N * lift, w, mat, 8, up=N), bone)
def gem(rx, ry, h, n=8, mat=D, back=.35):
    """brilliant cut stone in the xz plane, table towards +y"""
    a = np.arange(n) * 2 * np.pi / n; b = a + np.pi / n; ring = lambda w, k, y: np.stack([np.sin(w) * rx * k, np.full(n, y * h), np.cos(w) * ry * k], 1)
    V = np.vstack([ring(b, .52, 1.), ring(a, .80, .62), ring(b, 1., .10), ring(b, 1., 0.), [[0, h, 0], [0, -h * back, 0]]]); T = []
    for i in range(n):
        j = (i + 1) % n; A, B_, G, L = i, n + i, 2 * n + i, 3 * n + i; A2, B2, G2, L2 = j, n + j, 2 * n + j, 3 * n + j
        T += [(4 * n, A, A2), (A, B2, A2), (B2, A, G), (B2, G, G2), (A2, B2, G2), (G, L, L2), (G, L2, G2), (L, 4 * n + 1, L2)]
    T = np.array(T); m = np.cross(V[T[:, 1]] - V[T[:, 0]], V[T[:, 2]] - V[T[:, 0]]); fl = (m * (V[T].mean(1) - [0, h * .2, 0])).sum(1) < 0; T[fl] = T[fl][:, ::-1]
    return flat(mesh(V, np.c_[T, T[:, 2]], V[:, [0, 2]], mat))
def setgem(P, N, rx, ry, h, bone, up=(0, 1, 0), n=8, t=.0022):
    w = np.linspace(0, 2 * np.pi, 41); ring = tube(np.stack([np.sin(w) * rx * 1.03, 0 * w, np.cos(w) * ry * 1.03], 1), t, C, 8, closed=True, caps=False); add(orient([gem(rx, ry, h, n), ring], P, N, up), bone)
def rivets(f, uv, bone, axis, r=.0045, lift=.001):
    q = np.array(uv, float); P = at(f, q); N = normal_at(f, q, axis)
    for p, n in zip(P, N): setgem(p + n * lift, n, r, r, r * .7, bone, n=6, t=r * .28)
def spike(p, r, bone, sides=4, mat=D, edge=.0011, flatten=1., up=None, phase=np.pi / 4):
    """a crystal thorn along path p with chrome along its edges; r = radius along it"""
    p = np.asarray(p, float); r = np.maximum(np.asarray(r, float), .0004); t, a, b = frames(p, up); w = np.arange(sides + 1) * 2 * np.pi / sides + phase; R_ = p[:, None] + a[:, None] * (np.cos(w)[None, :, None] * r[:, None, None]) + b[:, None] * (np.sin(w)[None, :, None] * r[:, None, None] * flatten)
    out = [flat(grid(R_, mat))]
    if edge: out += [tube(R_[:, i], np.clip(r * .16, .0004, edge), C, 6) for i in range(sides)]
    add(out, bone)
def ringplate(f, y0, y1, bone, axis, n=2, **k):
    """a band all the way round, in n pieces"""
    for i in range(n): a, b = 2 * np.pi * i / n + .001, 2 * np.pi * (i + 1) / n - .001; ys = lambda y: y if callable(y) else (lambda w: np.full(np.shape(w), y)); w = np.linspace(a, b, 9); lo, hi = ys(y0)(w), ys(y1)(w); cut(f, [list(zip(w, hi)), [(b, hi[-1]), (b, lo[-1])], list(zip(w[::-1], lo[::-1])), [(a, lo[0]), (a, hi[0])]], bone, axis, open_=(1, 3), seed=7 + i, **k)

# ============================================================ HEAD
hx = curve([1.44, 1.50, 1.56, 1.63, 1.70, 1.765, 1.80], [.094, .096, .101, .107, .110, .108, .104]); hz = curve([1.44, 1.50, 1.56, 1.63, 1.70, 1.765, 1.80], [.128, .126, .124, .125, .126, .121, .115])
def helm(a, y, o=0.):
    q = np.abs(a); keel = np.exp(-(q / .30) ** 2) * (.017 * smooth(1.80, 1.70, y) + .010 * smooth(1.63, 1.50, y)); s, c = np.sin(a), np.cos(a); rx, rz = hx(y) + o, hz(y) + o; k = (np.abs(s / rx) ** 2.25 + np.abs(c / rz) ** 2.25) ** (-1 / 2.25) + keel; return np.stack([s * k, np.broadcast_to(y, np.shape(k)) + 0., c * k + .006], -1)
HA = (0, 1.64, .006)
def head():
    B = 'head'; pi = np.pi
    # the dark inside
    add(sdf_mesh(lambda X, Y, Z: sd_ellipsoid(X, Y, Z, (0, 1.665, -.002), (.092, .135, .104)), (-.10, 1.52, -.11), (.10, 1.81, .11), .006, 'void'), 'headc'); add(revolve([(.062, 1.41), (.060, 1.46), (.062, 1.55)], U, 40), 'headc')
    nose = [(0., 1.622), (.045, 1.640), (.10, 1.664), (.20, 1.688)]; brow = [(.20, 1.688), (.42, 1.703), (.68, 1.699), (.90, 1.672)]; lid = [(.90, 1.672), (.74, 1.655), (.52, 1.648), (.33, 1.645), (.23, 1.633)]; cheek = [(.23, 1.633), (.185, 1.605), (.20, 1.565), (.27, 1.52), (.20, 1.462), (.09, 1.418)]
    jaw = [(.09, 1.418), (.45, 1.452), (.85, 1.500), (1.35, 1.520)]; nape = [(1.35, 1.520), (1.8, 1.492), (2.5, 1.468), (pi, 1.458)]
    for sg in (1, -1):
        f = lambda a, y: helm(a * sg, y)
        # one shell from the nasal round to the nape, seams at front and back
        cut(f, [[(0, 1.772), (0, 1.622)], nose, brow, lid, cheek, jaw, nape, [(pi, 1.458), (pi, 1.772)], [(pi, 1.772), (0, 1.772)]], B, HA, step=.030, th=.004, rim=.0030, open_=(0, 7, 8), seed=3, scale=(.115, 1.))
        g = lambda a, y: helm(a * sg, y, .0045)
        # the arch over the eye, running into the nasal
        cut(g, [[(.012, 1.650), (.10, 1.684), (.24, 1.706), (.44, 1.719), (.70, 1.715), (.98, 1.684)], [(.98, 1.684), (1.02, 1.700)], [(1.02, 1.700), (.72, 1.738), (.44, 1.744), (.20, 1.730), (.012, 1.690)], [(.012, 1.690), (.012, 1.650)]], B, HA, step=.020, th=.003, rim=.0021, open_=(3,), seed=11, scale=(.115, 1.))
        # panel lines on cheek and neck
        line(f, [(.95, 1.672), (1.22, 1.690), (1.45, 1.765)], B, HA, .0022); line(f, [(.92, 1.668), (1.02, 1.60), (.98, 1.545), (.86, 1.502)], B, HA, .0022); line(f, [(1.10, 1.66), (1.9, 1.640), (2.6, 1.632), (pi, 1.630)], B, HA, .0024); line(f, [(1.36, 1.655), (1.42, 1.59), (1.35, 1.523)], B, HA, .0020)
        # breaths: a row of small stones down the cheek
        rivets(f, [(.40, 1.625), (.42, 1.600), (.45, 1.575), (.48, 1.550), (.52, 1.525)], B, HA, .0034); rivets(f, [(1.18, 1.67)], B, HA, .0062)
    line(lambda a, y: helm(a, y), [(0, 1.616), (0, 1.70), (0, 1.772)], B, HA, .0036, lift=.001); line(lambda a, y: helm(a, y), [(np.pi, 1.458), (np.pi, 1.60), (np.pi, 1.772)], B, HA, .0032)
    # dome in polar coordinates: x,z of the plan -> height
    def dome_(x, z): r = np.clip(np.sqrt((x / .108) ** 2 + (z / .120) ** 2), 0, 1); return np.stack([x, 1.772 + .078 * np.sqrt(np.maximum(1 - r ** 2.3, 0)), z + .006], -1)
    w = np.linspace(0, 2 * np.pi, 13); cut(dome_, [[(np.sin(a) * .1068, np.cos(a) * .1188) for a in w]], B, (0, 1.70, .006), step=.030, th=.004, rim=0, seed=5, scale=(1., 1.))
    for a in (0, np.pi / 4, np.pi / 2, 3 * np.pi / 4): t = np.linspace(-1, 1, 41) * .985; add(tube(dome_(np.sin(a) * .1068 * t, np.cos(a) * .1188 * t) + V3(0, .001, 0), .0026, C, 8), B)
    setgem(V3(0, 1.851, .006), (0, 1, 0), .017, .017, .012, B)
    # crown: a band that rises into thorns
    A = rad([0, 47, -47, 96, -96, 146, -146]); H = [.300, .180, .180, .150, .150, .125, .125]; cr = lambda a, y: helm(a, np.minimum(y, 1.79), .0085 + .10 * np.maximum(y - 1.765, 0)) * [1, 0, 1] + np.stack([0 * a, y + 0 * a, 0 * a], -1)
    pk = sorted(list(A) + [np.pi]); w = np.linspace(0, 2 * np.pi, 141); top = lambda q: 1.788 + .030 * np.exp(-(np.min([np.abs((q - a + np.pi) % (2 * np.pi) - np.pi) for a in A], axis=0) / .10) ** 1.4)
    for i in range(4):
        a, b = i * np.pi / 2 + .001, (i + 1) * np.pi / 2 - .001; q = np.linspace(a, b, 24); cut(cr, [list(zip(q, top(q))), [(b, float(top(np.array([b]))[0])), (b, 1.752)], [(b, 1.752), (a, 1.752)], [(a, 1.752), (a, float(top(np.array([a]))[0]))]], B, HA, step=.018, th=.004, rim=.0026, open_=(1, 3), seed=20 + i, scale=(.12, 1.), bstep=.008)
    for a, h in zip(A, H):
        b0 = cr(np.array([a]), np.array([1.795]))[0]; o = unit(b0 * [1, 0, 1] - V3(0, 0, .006)); t = np.linspace(0, 1, 16); lean = .030 if h > .2 else .040; p = b0 + o * (lean * np.sin(t * 1.9)[:, None]) + V3(0, 1, 0) * (h * t)[:, None]
        spike(p, (.0290 if h > .2 else .0185) * (1 - t) ** .86 * (1 + .25 * np.exp(-(t / .07) ** 2)), B, 4, up=o, phase=0.); setgem(cr(np.array([a]), np.array([1.782]))[0] + o * .001, o, .0105 if h > .2 else .008, .016 if h > .2 else .012, .009, B)
        for s in (-1, 1): e = np.cross([0, 1, 0], o) * s; t2 = np.linspace(0, 1, 9); spike(b0 + e * (.012 + .012 * t2)[:, None] + V3(0, 1, 0) * (-.004 + .040 * t2)[:, None] + o * (.008 * t2)[:, None], .0042 * (1 - t2) ** .8, B, 4, mat=C, edge=0)
    q = np.linspace(0, 2 * np.pi, 49)[:-1] + .065; rivets(cr, [(a, 1.762) for a in q[::2]], B, HA, .0036)

# ============================================================ TORSO
def tk(a, y, o=0.):
    q = np.abs((a + np.pi) % (2 * np.pi) - np.pi); fr = np.exp(-(q / .34) ** 2); chest = np.exp(-((q - .62) / .42) ** 2) * np.exp(-((y - 1.29) / .085) ** 2); return tor(a, y, .021 + o + .013 * fr * smooth(.96, 1.10, y) + .012 * chest)
TA = (0, 1.2, 0)
def torso():
    B = 'body'; pi = np.pi
    add(sheet(surf(lambda u, v: tor(u * 2 * pi, .93 + .52 * v, -.004), np.linspace(0, 1, 97), np.linspace(0, 1, 50)), .003, U, TA, closed=True), 'bodyc'); add(revolve([(.120, 1.440), (.090, 1.452), (.068, 1.462), (.062, 1.50)], U, 40), 'bodyc')
    for sg in (1, -1):
        f = lambda a, y: tk(a * sg, y); hole = [(.80, 1.432), (1.06, 1.390), (1.22, 1.320), (1.52, 1.262)]
        cut(f, [[(0, 1.395), (.28, 1.410), (.80, 1.432)], hole, [(1.52, 1.262), (1.52, 1.035)], [(1.52, 1.035), (.9, 1.020), (.45, 1.000), (0, .972)], [(0, .972), (0, 1.395)]], B, TA, step=.046, th=.005, rim=.0032, open_=(4,), seed=31, scale=(.19, 1.))
        # ribs sweeping down from the breastbone to the flanks
        for pts in ([(.70, 1.428), (.62, 1.33), (.78, 1.22), (1.15, 1.13), (1.52, 1.085)], [(.30, 1.410), (.24, 1.30), (.42, 1.17), (.85, 1.075), (1.25, 1.030)], [(0, 1.235), (.22, 1.165), (.50, 1.070), (.80, 1.018)], [(1.10, 1.292), (1.25, 1.215), (1.52, 1.165)]): line(f, pts, B, TA, .0028, lift=.0012)
        rivets(f, [(.86, 1.385), (.98, 1.315), (1.40, 1.215), (1.40, 1.050)], B, TA, .0055)
        # back plate
        g = lambda a, y: tk((pi - a) * sg, y); cut(g, [[(0, 1.432), (.45, 1.435), (.80, 1.425)], [(.80, 1.425), (1.00, 1.36), (1.12, 1.29), (1.56, 1.235)], [(1.56, 1.235), (1.56, 1.035)], [(1.56, 1.035), (.8, 1.010), (0, .985)], [(0, .985), (0, 1.432)]], B, TA, step=.050, th=.005, rim=.0030, open_=(4,), seed=33, scale=(.18, 1.))
        for pts in ([(0, 1.35), (.5, 1.31), (1.05, 1.32)], [(0, 1.22), (.6, 1.19), (1.56, 1.16)], [(0, 1.10), (.6, 1.08), (1.56, 1.09)]): line(g, pts, B, TA, .0026)
        # shoulder straps
        t = np.linspace(0, 1, 24); p = spline([f(np.array([.62]), np.array([1.425]))[0], (.142 * sg, 1.476, .055), (.140 * sg, 1.488, -.01), (.142 * sg, 1.474, -.075), g(np.array([.62]), np.array([1.430]))[0]], 40); add(tube(p, .0035, C, 10, r2=.019, up=(0, 1, 0)), B)
        for k in (8, 14, 25, 31): setgem(p[k] + V3(0, .003, 0), (0, 1, 0), .0075, .0075, .006, B, up=(0, 0, 1))
    line(lambda a, y: tk(a, y), [(0, .970), (0, 1.18), (0, 1.397)], B, TA, .0042, lift=.0015); line(lambda a, y: tk(a + pi, y), [(0, .985), (0, 1.2), (0, 1.432)], B, TA, .0034)
    # collar: two standing rings and points at the throat
    r = curve([1.40, 1.44, 1.47, 1.505], [.186, .150, .114, .102]); col = lambda a, y: np.stack([np.sin(a) * r(y), y + .016 * np.cos(a) * 0 + 0 * a, np.cos(a) * r(y) * .86 + .004], -1); ringplate(col, lambda a: 1.400 - .020 * np.exp(-((a + 0) / .5) ** 2) - .020 * np.exp(-((a - 2 * pi) / .5) ** 2), 1.450, B, (0, 1.43, 0), step=.026, rim=.0026, scale=(.12, 1.)); ringplate(lambda a, y: col(a, y), 1.444, lambda a: 1.480 + .018 * (1 - np.cos(a)) / 2, B, (0, 1.46, 0), step=.024, rim=.0028, scale=(.10, 1.))
    setgem(tk(np.array([0.]), np.array([1.372]))[0] + V3(0, 0, .004), (0, .15, 1), .017, .023, .014, B)
    # waist lames, belt, buckle
    ringplate(lambda a, y: tk(a, y, -.004), lambda a: .955 - .012 * np.cos(a), lambda a: 1.004 - .008 * np.cos(a), B, TA, step=.030, rim=.0026, scale=(.17, 1.))
    belt = lambda a, y: tk(a, y, .006); y0 = .966; w = np.linspace(0, 2 * pi, 121); P = np.stack([belt(w, np.full(121, y0 - .010 * np.cos(w)) + h) for h in (-.013, -.005, .005, .013)], 1); add(sheet(P, .004, K, TA, closed=True), B)
    for h in (-.013, .013): p = belt(w, y0 - .010 * np.cos(w) + h); p[-1] = p[0]; add(tube(p, .0021, C, 8, closed=True, caps=False), B)
    rivets(belt, [(a, y0 - .010 * np.cos(a)) for a in rad([32, 52, 72, 92, 112, 135, 160, 200, 225, 248, 268, 288, 308, 328])], B, TA, .0055, .002)
    c = belt(np.array([0.]), np.array([y0 - .010]))[0] + V3(0, 0, .006); q = np.array([(0, 1.), (1, 0), (0, -1), (-1, 0), (0, 1)]) * .040; add(tube(np.c_[resample(np.c_[q, 0 * q[:, :1]], 49)[:, :2], np.zeros(49)] + c, .0040, C, 8), B); setgem(c, (0, 0, 1), .025, .025, .020, B, n=8)
    for s in (1, -1): add(orient(gem(.012, .012, .008, 4), belt(np.array([.30 * s]), np.array([y0 - .009]))[0] + V3(0, 0, .004), (s * .3, 0, 1)), B)

# ============================================================ SKIRT: mail in front and behind, three great lames on each hip
hip = lambda a, y, o=0.: tor(a, np.full(np.shape(a), .955), .030 + o + .27 * np.maximum(.965 - y, 0) ** 1.12) * [1, 0, 1] + np.stack([0 * a, y + 0 * a, 0 * a], -1)
PANELS = (0, 50, 128, 180, -128, -50)
def skirt():
    ax = (0, .8, 0)
    for k, d in enumerate(PANELS): a = np.array([rad(d)]); BONES[f'kz{k}'] = hip(a, np.array([.962]), -.012)[0]
    for k, y1, w in ((0, .40, .088), (3, .52, .10)):       # hanging mail over dark cloth
        s = 1 if k == 0 else -1; g = lambda u, v, o=0.: np.stack([(u - .5) * 2 * (w - .012 * v) * s, .958 - (.958 - y1) * v + 0 * u, s * (BONES[f'kz{k}'][2] * s + .010 + o + .035 * v * (1 if k == 0 else .7) + .0055 * np.sin(u * 14 + v * 3) * v - .030 * np.abs(2 * u - 1) ** 2)], -1); ax_ = (0, .7, 0)
        n = int((.958 - y1) / .0088); add(sheet(surf(g, np.linspace(0, 1, 33), np.linspace(0, .985, 40)), .002, U, ax_), f'kz{k}'); m = mail(lambda u, v: g(u, v, .003), int(2 * w / .0094), n, ax_, 'mail', size=.0066); add(m, f'kz{k}')
    for sg, ks in ((1, (1, 2)), (-1, (5, 4))):
        b1, b2 = f'kz{ks[0]}', f'kz{ks[1]}'
        lames = [(.018, (12, .968), (112, .975), (106, .770), [(106, .770), (88, .820), (60, .850), (34, .868), (20, .880)]),
                 (.009, (20, .895), (110, .850), (108, .665), [(108, .665), (90, .725), (62, .752), (40, .762), (29, .790)]),
                 (.000, (31, .805), (108, .725), (104, .520), [(104, .520), (88, .605), (68, .635), (50, .630), (38, .645)])]
        for i, (o, tl, tr, tip, low) in enumerate(lames):
            f = lambda d, y, o=o: hip(rad(d) * sg, y, o); inner = [low[-1], ((low[-1][0] + tl[0]) / 2 + (7 if i else 2), (low[-1][1] + tl[1]) / 2), tl]
            cut(f, [[tl, ((tl[0] + tr[0]) / 2, (tl[1] + tr[1]) / 2 + .012), tr], [tr, ((tr[0] + tip[0]) / 2 + 3, (tr[1] + tip[1]) / 2), tip], low, inner], b1, ax, step=.062, th=.0045, rim=.0032, seed=41 + i, scale=(.0042, 1.))
            mid = [(tl[0] + 9, (tl[1] + low[-1][1]) / 2 + .02), (tl[0] + 10, (tl[1] + low[-1][1]) / 2 - .02), (99, tr[1] - .05)]; rivets(f, mid, b1, ax, .0062)
            line(f, [(tl[0] + 5, tl[1] - .035), (62, (tl[1] + tr[1]) / 2 - .045), (98, tr[1] - .085), (tip[0] - 1, tip[1] + .02)], b1, ax, .0020)
        for i, (o, y0, yb, tip) in enumerate(((.012, .972, .850, .800), (.002, .865, .735, .665))):
            f = lambda d, y, o=o: hip(rad(d) * sg, y, o); cut(f, [[(108, y0), (136, y0 + .006), (164, y0)], [(164, y0), (163, yb)], [(163, yb), (138, yb - .012), (122, yb - .02), (108, tip)], [(108, tip), (108, y0)]], b2, ax, step=.055, th=.0045, rim=.0030, seed=51 + i, scale=(.0042, 1.)); rivets(f, [(114, y0 - .035), (157, y0 - .035)], b2, ax, .0058)

# ============================================================ ARMS (left)
def shoulder():
    B = 'sode'; c0 = SH + V3(-.016, -.012, .0)
    def dm(p, t, o=0.): p, t = rad(p), rad(t); return c0 + np.stack([np.cos(t) * np.cos(p) * (.152 + o), np.sin(t) * np.cos(p) * (.134 + o), np.sin(p) * (.172 + o)], -1)
    axis = tuple(c0)
    # stacked lames under the dome
    for i in range(3):
        rr, y0, y1 = .134 - .007 * i, 1.385 - .050 * i, 1.305 - .052 * i; f = lambda a, y, rr=rr, y0=y0: c0 * [1, 0, 1] + np.stack([np.cos(a) * (rr + .14 * (y0 - y)), y + 0 * a, np.sin(a) * (rr + .14 * (y0 - y)) * 1.10], -1); A = rad(84 - 6 * i)
        cut(f, [[(-A, y0), (0, y0), (A, y0)], [(A, y0), (A * .98, y1 + .012)], [(A * .98, y1 + .012), (A * .62, y1 + .010), (A * .30, y1 - .010), (0, y1 - .024), (-A * .30, y1 - .010), (-A * .62, y1 + .010), (-A * .98, y1 + .012)], [(-A * .98, y1 + .012), (-A, y0)]], B, (c0[0] - .03, 1.33, c0[2]), step=.036, th=.004, rim=.0030, seed=61 + i, scale=(.115, 1.)); rivets(f, [(-A * .88, y1 + .026), (A * .88, y1 + .026)], B, (c0[0] - .03, 1.33, c0[2]), .0050)
    # the great dome: waved lower edge, long front point
    low = [(-72, -4), (-56, -16), (-40, -6), (-22, -13), (0, -25), (22, -13), (40, -6), (56, -20), (74, -14)]
    cut(dm, [low, [(74, -14), (76, 40), (66, 90), (50, 122)], [(50, 122), (0, 133), (-50, 122)], [(-50, 122), (-66, 90), (-74, 40), (-72, -4)]], B, axis, step=.052, th=.005, rim=.0036, seed=66, scale=(.0023, .0020))
    d2 = lambda p, t: dm(p, t, .0075); cut(d2, [[(-50, 60), (-26, 42), (0, 34), (26, 42), (52, 58)], [(52, 58), (54, 90), (42, 118)], [(42, 118), (0, 128), (-42, 118)], [(-42, 118), (-54, 90), (-50, 60)]], B, axis, step=.044, th=.004, rim=.0032, seed=67, scale=(.0023, .0020))
    for s in (1, -1): line(dm, [(8 * s, -8), (16 * s, 14), (30 * s, 36), (54 * s, 58)], B, axis, .0026)
    rivets(dm, [(62, 14), (-60, 18), (40, 20), (-40, 20), (0, 4)], B, axis, .0065); setgem(dm(np.array([0.]), np.array([62.]))[0] + dm(np.array([0.]), np.array([62.]), .009)[0] - dm(np.array([0.]), np.array([62.]))[0], unit(dm(np.array([0.]), np.array([62.]))[0] - c0), .017, .024, .014, B, up=(0, 0, 1))
    # standing neck guard: a crescent that rises from the inner side of the dome
    def fin(p, h): b = dm(p, np.full(np.shape(p), 112.), .004); return b + np.stack([-.012 * h + .030 * h ** 2, .078 * h * np.cos(rad(p) * 1.05), .010 * np.sin(rad(p)) * h], -1)
    cut(fin, [[(-62, 0), (0, 0), (62, 0)], [(62, 0), (52, .62), (28, .98), (0, 1.06), (-28, .98), (-52, .62), (-62, 0)]], B, (c0[0] + .5, 1.5, c0[2]), step=.034, th=.004, rim=.0034, seed=70, scale=(.0024, .075)); line(fin, [(-50, .25), (-25, .60), (0, .70), (25, .60), (50, .25)], B, (c0[0] + .5, 1.5, c0[2]), .0022)
def arm():
    B = 'arm'; ax = (SH[0], 1.25, SH[2]); r = curve([1.08, 1.12, 1.18, 1.26, 1.34, 1.42, 1.45], [.046, .054, .058, .060, .062, .062, .046]); c = cyl(SH, r); fold = lambda a, y: .0022 * np.sin(a * 5 + y * 60) + .0018 * np.sin(a * 9 - y * 95)
    add(grid(surf(lambda u, v: c(u * 2 * np.pi, 1.085 + .365 * v, fold(u * 2 * np.pi, 1.085 + .365 * v)), np.linspace(0, 1, 61), np.linspace(0, 1, 50)), U), 'armc')
    f = lambda a, y: c(a, y, .009); ringplate(f, 1.158, 1.300, B, ax, n=2, step=.036, rim=.0026, scale=(.066, 1.))
    for y in (1.200, 1.250): w = np.linspace(0, 2 * np.pi, 61); p = f(w, y + .010 * np.cos(w)); p[-1] = p[0]; add(tube(p, .0022, C, 8, closed=True, caps=False), B)
def forearm():
    B = 'fore'; ax = (EL[0], 1.0, EL[2]); r = curve([.862, .885, .92, .98, 1.05, 1.10, 1.135, 1.165], [.034, .034, .037, .043, .049, .051, .052, .040]); c = cyl(EL, r)
    add(grid(surf(lambda u, v: c(u * 2 * np.pi, .862 + .305 * v, .0016 * np.sin(u * 38 + v * 25)), np.linspace(0, 1, 61), np.linspace(0, 1, 48)), U), 'forec')
    v = lambda a, y: c(a, y, .009 + .010 * smooth(1.02, 1.085, y) + .008 * smooth(.915, .888, y)); ringplate(v, lambda a: .892 + 0 * a, lambda a: 1.082 + .014 * np.cos(a - np.pi / 2), B, ax, n=2, step=.040, rim=.0030, scale=(.055, 1.))
    for y0, y1 in ((.925, 1.000), (.945, 1.020), (1.020, 1.068)): w = np.linspace(0, 2 * np.pi, 61); p = v(w, (y0 + y1) / 2 + (y1 - y0) / 2 * np.cos(w - np.pi / 2)); p[-1] = p[0]; add(tube(p, .0024, C, 8, closed=True, caps=False), B)
    for a in (np.pi / 2, -np.pi / 2): line(v, [(a, .895), (a, .99), (a, 1.075)], B, ax, .0022)
    rivets(v, [(rad(d), .904) for d in range(20, 380, 45)], B, ax, .0045)
    # couter: a cut stone over the elbow with a shell on the outside
    P0 = c(np.array([np.pi]), np.array([1.115]), .010)[0]; setgem(P0, (0, .05, -1), .037, .043, .026, B, n=8, t=.0034)
    e = lambda a, t: V3(EL[0] + .056, 1.115, EL[2] - .010) + np.stack([.026 * np.cos(rad(t)), np.sin(rad(t)) * np.sin(rad(a)) * .056, -np.sin(rad(t)) * np.cos(rad(a)) * .066], -1)
    def shell(x, y): q = np.sqrt((x / .062) ** 2 + (y / .050) ** 2); return V3(EL[0] + .056, 1.115, EL[2] - .008) + np.stack([.022 * np.sqrt(np.maximum(1.15 - q ** 2, 0)), y + 0 * x, x + 0 * y], -1)
    w = np.linspace(0, 2 * np.pi, 11)[:-1]; k = [(np.cos(a) * .062 * (1 - .14 * np.cos(2 * a) ** 2), np.sin(a) * .050 * (1 + .10 * np.sin(3 * a))) for a in w]; cut(shell, [k + k[:1]], B, (EL[0], 1.115, EL[2]), step=.024, th=.004, rim=.0034, seed=80, scale=(1., 1.)); setgem(shell(np.array([0.]), np.array([0.]))[0], (1, 0, 0), .017, .021, .013, B, up=(0, 1, 0))
def hand():
    """polished steel gauntlets with cut crystal on the back"""
    def stones(e, ax): cut(e, [[(.06, .06), (.94, .06)], [(.94, .06), (.94, .62)], [(.94, .62), (.5, .96), (.06, .62)], [(.06, .62), (.06, .06)]], 'hand', ax, step=.013, th=.002, rim=.0012, seed=90, lift=.0012, scale=(.052, .040), bstep=.007)
    sm.two_hands(lambda: sm.gauntlet(C, D, C, C, C, U, stones))

# ============================================================ LEGS (left)
def leg():
    B = 'leg'; ax = (HI[0], .7, 0); r = curve([.44, .48, .53, .62, .75, .88, .96, .99], [.050, .070, .078, .086, .092, .096, .088, .066]); c = cyl(HI, r)
    add(grid(surf(lambda u, v: c(u * 2 * np.pi, .445 + .54 * v, .0025 * np.sin(u * 25 + v * 30)), np.linspace(0, 1, 73), np.linspace(0, 1, 70)), U), 'legc')
    f = lambda a, y: c(a, y, .010 + .010 * np.exp(-(a / .5) ** 2)); A = rad(150)
    cut(f, [[(-A * .62, .800), (0, .850), (A, .860)], [(A, .860), (A, .590)], [(A, .590), (.8, .572), (0, .600), (-.8, .572), (-A * .62, .585)], [(-A * .62, .585), (-A * .62, .800)]], B, ax, step=.052, th=.0045, rim=.0030, seed=100, scale=(.10, 1.))
    for pts in ([(0, .848), (0, .72), (0, .602)], [(-.9, .60), (-.55, .70), (0, .77), (.7, .72), (1.3, .60)], [(.5, .848), (1.2, .74), (2.3, .70)]): line(f, pts, B, ax, .0026)
    rivets(f, [(-1.3, .63), (1.6, .62), (2.4, .62), (2.4, .82)], B, ax, .0055)
def shin():
    B = 'shin'; ax = (KN[0], .3, -.004); r = curve([.085, .11, .16, .25, .33, .40, .47, .53, .56], [.046, .043, .043, .053, .059, .057, .060, .064, .048]); c = cyl(KN, r)
    add(grid(surf(lambda u, v: c(u * 2 * np.pi, .085 + .475 * v, .002 * np.sin(u * 25 + v * 40)), np.linspace(0, 1, 61), np.linspace(0, 1, 60)), U), 'shinc'); keel = lambda a: .020 * np.exp(-(np.abs(a) / .33) ** 1.5)
    # greave, closed behind, sharp ridge in front
    for sg in (1, -1):
        f = lambda a, y: c(a * sg, y, .009 + keel(a) * smooth(.10, .20, y)); cut(f, [[(0, .420), (0, .098)], [(0, .098), (.6, .118), (1.6, .112), (np.pi, .125)], [(np.pi, .125), (np.pi, .395)], [(np.pi, .395), (1.7, .385), (0, .420)]], B, ax, step=.044, th=.0045, rim=.0030, open_=(0, 2), seed=110, scale=(.062, 1.))
        for pts in ([(0, .385), (.55, .320), (.75, .22), (.45, .13), (0, .108)], [(.72, .26), (1.5, .30), (np.pi, .285)], [(.62, .16), (1.5, .185), (np.pi, .18)]): line(f, pts, B, ax, .0024)
    f = lambda a, y: c(a, y, .009 + keel(a)); line(f, [(0, .100), (0, .25), (0, .42)], B, ax, .0034, lift=.001); line(f, [(np.pi, .125), (np.pi, .26), (np.pi, .395)], B, ax, .0028)
    # chevron lames under the knee, and two rising above it
    for i, (y, o, h) in enumerate(((.392, .016, .058), (.436, .024, .058))):
        g = lambda a, yy, o=o: c(a, yy, o + keel(a) * 1.1); A = 1.50 - .1 * i; cut(g, [[(-A, y + h * .75), (0, y + h * .45), (A, y + h * .75)], [(A, y + h * .75), (A * 1.02, y + .012)], [(A * 1.02, y + .012), (A * .5, y - .010), (0, y - .046)], [(0, y - .046), (-A * .5, y - .010), (-A * 1.02, y + .012)], [(-A * 1.02, y + .012), (-A, y + h * .75)]], B, ax, step=.040, th=.004, rim=.0032, seed=120 + i, scale=(.075, 1.))
    for i, (y, o) in enumerate(((.560, .016), (.590, .012))):
        g = lambda a, yy, o=o: c(a, np.minimum(yy, .53), o + .012 * smooth(.52, .60, yy)) * [1, 0, 1] + np.stack([0 * a, yy + 0 * a, 0 * a], -1); A = 1.25 - .15 * i; cut(g, [[(-A, y - .034), (0, y - .040), (A, y - .034)], [(A, y - .034), (A * .55, y + .004), (0, y + .032)], [(0, y + .032), (-A * .55, y + .004), (-A, y - .034)]], B, ax, step=.034, th=.004, rim=.0028, seed=125 + i, scale=(.075, 1.))
    # the knee itself: a great cut stone
    setgem(V3(KN[0], .508, .070), (0, .04, 1), .062, .074, .062, B, n=8, t=.0042)
    for s, k in ((1, 1.), (-1, .72)):      # wings at the sides
        def wing(x, y): return V3(KN[0], .508, .018) + np.stack([s * (.066 + .020 * np.sin(np.clip(x / .09 + .3, 0, 1.4))) + 0 * y, y + 0 * x, -x + 0 * y], -1)
        cut(wing, [[(-.030, .034 * k), (.030, .040 * k), (.092 * k, .070 * k)], [(.092 * k, .070 * k), (.066 * k, .018), (.072 * k, 0.), (.066 * k, -.018), (.086 * k, -.062 * k)], [(.086 * k, -.062 * k), (.030, -.038 * k), (-.030, -.032 * k)], [(-.030, -.032 * k), (-.040, 0), (-.030, .034 * k)]], B, (KN[0], .508, .0), step=.028, th=.004, rim=.0030, seed=130, scale=(1., 1.)); setgem(wing(np.array([.018]), np.array([0.]))[0], (s, 0, .1), .013, .017, .012, B)
def foot():
    B = 'foot'; x0 = AN[0]; n0 = len(armorlib.PARTS); sm.foot(); keep = [m for m in armorlib.PARTS[n0:] if m['bone'] == 'footc' and m['mat'] == 'leather']; del armorlib.PARTS[n0:]
    for m in keep: m['mat'] = U; armorlib.PARTS.append(m)
    ax = (x0, .03, .03); top = curve([-.09, -.02, .02, .07, .125, .16, .20, .235], [.110, .128, .124, .098, .072, .058, .040, .018]); wd = curve([-.09, -.02, .07, .13, .16, .20, .235], [.036, .046, .045, .050, .045, .028, .004])
    s = lambda d, z, o=0.: (lambda a: np.stack([x0 + .003 + np.sin(a) * (wd(z) + .006 + o), .012 + np.maximum(np.cos(a), -.02) * (top(z) - .012 + .008 + o) + .010 * np.exp(-(a / .30) ** 2), z + 0 * a], -1))(rad(d))
    zs = [(-.080, .012), (.000, .052), (.040, .090), (.078, .126), (.114, .160)]
    for i, (a, b) in enumerate(zs[1:]): o = .008 - .0016 * i; f = lambda d, z, o=o: s(d, z, o); cut(f, [[(-90, a - .006), (0, a + .004), (90, a - .006)], [(90, a - .006), (90, b - .004)], [(90, b - .004), (45, b + .002), (0, b + .016), (-45, b + .002), (-90, b - .004)], [(-90, b - .004), (-90, a - .006)]], B, ax, step=.030, th=.004, rim=.0026, seed=140 + i, scale=(.0010, 1.)); rivets(f, [(-72, b - .016), (72, b - .016)], B, ax, .0042)
    cut(s, [[(-90, .148), (0, .152), (90, .148)], [(90, .148), (90, .195), (90, .233)], [(90, .233), (0, .235), (-90, .233)], [(-90, .233), (-90, .148)]], B, ax, step=.026, th=.004, rim=.0026, seed=150, scale=(.0009, 1.)); line(s, [(0, .150), (0, .19), (0, .234)], B, ax, .0030)
    h = lambda a, y: np.stack([x0 + np.sin(a) * (.047 + .10 * np.maximum(y - .10, 0)), y + 0 * a, -.016 - np.cos(a) * (.066 - .16 * np.maximum(y - .05, 0) + 0 * a)], -1); cut(h, [[(-1.7, .120), (0, .150), (1.7, .120)], [(1.7, .120), (1.7, .014)], [(1.7, .014), (0, .014), (-1.7, .014)], [(-1.7, .014), (-1.7, .120)]], B, ax, step=.034, th=.004, rim=.0028, seed=151, scale=(.055, 1.))
    q = np.linspace(-1, 1, 40); out = np.array([[x0 + .003 + .0 * t, 0, 0] for t in q]); z = np.concatenate([np.linspace(-.075, .230, 30)]); L = np.stack([x0 + .003 + wd(z) + .004, 0 * z + .008, z], 1); R_ = np.stack([x0 + .003 - wd(z) - .004, 0 * z + .008, z], 1)[::-1]; loop = np.vstack([L, R_, L[:1]]); add(tube(loop, .0065, K, 8, r2=.004, up=(0, 1, 0)), B)
    c0 = loop.mean(0); P = np.stack([c0 + (loop - c0) * t for t in np.linspace(0, 1, 5)], 1) * [1, 0, 1] + V3(0, .004, 0); add(grid(P, U), 'footc')

# ============================================================ GREATSWORD: origin in the right fist, blade along +z, edges at -y and +y, point at z = 1.20
def greatsword():
    B = 'greatsword'; z0, z1 = .150, 1.200
    half = curve([z0, .165, .20, .25, .32, .45, .80, .98, 1.04, 1.10, z1], [.098, .110, .082, .066, .060, .060, .067, .072, .070, .046, .0005]); ful = curve([z0, .25, .45, .90, 1.02, 1.09, z1], [.040, .031, .029, .032, .028, .010, .0003]); z = np.unique(np.concatenate([np.linspace(z0, .34, 34), np.linspace(.34, 1.0, 40), np.linspace(1.0, z1, 34)])); n = len(z)
    z_ = z - .030 * 0; hook = lambda t: -.022 * smooth(.30, z0, z) * t ** 2
    for sx in (1, -1):
        for sy in (1, -1):
            th = .0125 * smooth(z1 + .002, z1 - .16, z) ** .6 + .0004; rows = [(ful(z), th), (ful(z) + (half(z) - ful(z)) * .30, th * .97), (half(z) * .985, th * .10), (half(z), 0 * z)]
            pts = [np.stack([x * sx, y * sy, z + hook(y / .1)], 1) for y, x in rows]
            for i in range(3): m = grid(np.stack([pts[i], (pts[i] + pts[i + 1]) / 2, pts[i + 1]], 1) if (sx * sy) < 0 else np.stack([pts[i + 1], (pts[i] + pts[i + 1]) / 2, pts[i]], 1), 'mirror'); add(m, B)
            add(tube(pts[0] + V3(sx * .0002, 0, 0), np.interp(z, [z0, 1.05, z1], [.0026, .0022, .0004]), C, 8), B)
        u = np.linspace(-1, 1, 13); P = np.stack([np.stack([np.full(n, sx * 1.) * (.0125 * smooth(z1 + .002, z1 - .16, z) ** .6 - .0032 * np.sqrt(max(1 - t * t, 0)) * smooth(z1, 1.0, z)), ful(z) * t, z + hook(ful(z) * t / .1)], 1) for t in u], 1); add(grid(P if sx < 0 else P[:, ::-1], 'crinkle'), B)
    # grip, collars, pommel
    g = np.linspace(.078, -.205, 60); add(tube(np.stack([0 * g, 0 * g, g], 1), .0148 + .0016 * np.sin(np.linspace(0, np.pi, 60)), U, 20), B); t = np.linspace(0, 1, 420); w = t * 2 * np.pi * 15; p = np.stack([np.cos(w) * .0165, np.sin(w) * .0165, .074 - .275 * t], 1); add(tube(p, .0014, C, 6), B)
    for zz, r0 in ((.078, .021), (-.062, .0185), (-.205, .021)): add(xform(torus(r0 - .003, .0042, C, 40, 10), np.eye(3), (0, 0, zz)), B)
    M = np.array([[1, 0, 0], [0, 0, 1], [0, -1, 0]]).T
    for s in (1, -1): add(orient(gem(.026, .026, .022, 8), V3(0, 0, -.236), (s, 0, 0), up=(0, 0, 1)), B)
    w = np.linspace(0, 2 * np.pi, 41); add(tube(np.stack([0 * w, np.sin(w) * .027, np.cos(w) * .027 - .236], 1), .0050, C, 10, closed=True, caps=False), B); spike(np.stack([0 * t[:12], 0 * t[:12], -.262 - np.linspace(0, .045, 12)], 1), .010 * (1 - np.linspace(0, 1, 12)) ** .8, B)
    # the horned guard
    for s in (1, -1):
        h = np.linspace(0, 1, 40); p = spline([(0, .018 * s, .105), (0, .070 * s, .118), (0, .125 * s, .110), (0, .172 * s, .075), (0, .185 * s, .030), (0, .168 * s, -.002)], 40); add(tube(p, .0150 * (1 - h) ** .62 + .0008, C, 14, r2=.0120 * (1 - h) ** .62 + .0006, up=(1, 0, 0)), B)
        p = spline([(0, .118 * s, .112), (0, .152 * s, .118), (0, .188 * s, .100), (0, .206 * s, .066)], 24); add(tube(p, .0085 * (1 - np.linspace(0, 1, 24)) ** .7 + .0006, C, 12), B); spike(spline([(0, .090 * s, .118), (0, .110 * s, .140), (0, .125 * s, .168)], 12), .0070 * (1 - np.linspace(0, 1, 12)) ** .8, B)
        for q in (.35, .60): P0 = V3(0, 0, 0) + spline([(0, .018 * s, .105), (0, .070 * s, .118), (0, .125 * s, .110)], 20)[int(q * 19)]; [setgem(P0 + V3(sx * .010, 0, 0), (sx, 0, 0), .0065, .0065, .006, B, up=(0, 0, 1)) for sx in (1, -1)]
    for sx in (1, -1):
        setgem(V3(sx * .013, 0, .112), (sx, 0, 0), .040, .034, .024, B, up=(0, 1, 0), n=8, t=.0040)
        for j, d in enumerate(np.linspace(-84, 84, 13)):       # sunburst
            L = .060 + .055 * np.cos(rad(d)) ** 2 + (.012 if j % 2 else 0); a = rad(d); e = np.array([0, np.sin(a), np.cos(a)]); t2 = np.linspace(0, 1, 9)[:, None]; spike(V3(sx * .0165, 0, .118) + e * (.022 + L * t2) + V3(sx, 0, 0) * (.006 * np.sin(t2 * 3)), .0066 * (1 - t2[:, 0]) ** .75, B, 4, mat=D if j % 2 else C, edge=.0008 if j % 2 else 0, up=(sx, 0, 0), phase=0.)
        t2 = np.linspace(0, 1, 14)[:, None]; spike(V3(sx * .0175, 0, .125) + V3(0, 0, 1) * (.030 + .190 * t2), .0125 * (1 - t2[:, 0]) ** .7, B, 4, up=(sx, 0, 0), phase=0., flatten=.8)

# ============================================================ CAPE: rest shape only, for the simple version; the game hangs its own cloth
def cape():
    def f(u, v): w = lerp(.17, .44, v ** .8); fold = .020 * np.sin(u * 2 * np.pi * 4.5) * (.25 + v); return np.stack([(u - .5) * 2 * w, 1.425 - 1.38 * v + 0 * u, -.165 - .20 * v - .03 * np.sin(np.pi * u) + fold + .10 * np.maximum(v - .85, 0)], -1)
    add(sheet(surf(f, np.linspace(0, 1, 49), np.linspace(0, 1, 40)), .003, 'foil', (0, 1, 0)), 'cape')
BONES['cape'] = V3(0, 1.425, -.165)

def flat_normals(m):
    a, b, c, d = (m['V'][m['F'][:, k]] for k in range(4)); return np.repeat(unit(np.cross(b - a, np.where((m['F'][:, 2] == m['F'][:, 3])[:, None], c, d) - a))[:, None], 4, 1)
def build():
    head(); torso(); skirt(); shoulder(); arm(); forearm(); hand(); leg(); shin(); foot(); greatsword(); cape(); return armorlib.PARTS, BONES
if __name__ == '__main__':
    import pickle, time; t = time.time(); armorlib.PARTS.clear(); parts, bones = build(); tot = {}
    for m in parts: tot[m['bone']] = tot.get(m['bone'], 0) + len(m['F'])
    print(tot, 'quads', sum(tot.values()), f'{time.time() - t:.0f}s'); print('NaN in', [(m['bone'], m['mat']) for m in parts if not np.isfinite(m['V']).all()])
    merged = {}
    for m in parts: merged.setdefault((m['bone'], m['mat']), []).append(m)
    out = []
    for (b, mat), ms in merged.items(): N = np.concatenate([flat_normals(m) if m.get('flat') else normals(m) for m in ms]); j = join(ms); out.append(dict(bone=b, mat=mat, V=j['V'].astype(np.float32), F=j['F'].astype(np.int32), UV=j['UV'].astype(np.float32), N=N.astype(np.float32)))
    pickle.dump(dict(parts=out, bones={k: list(map(float, v)) for k, v in bones.items()}), open(sys.argv[1], 'wb'))
