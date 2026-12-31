"""The black knight: scratched black plate with aged gold edges, skulls and glowing red stones, embossed cape and tabard, a sword with a burning fuller. usage: black.py out.pkl
Same joints and space as the other suits, whose surfaces and cutting tools it borrows."""
import sys, numpy as np
from armorlib import *
import armorlib, samurai as sm, knight as kn
from samurai import SH, EL, WR, HI, KN, AN, tor, cyl, orient
from knight import tk, hip, line, PANELS
B1, B2, G, GR, BR, RM, L, EM, GA = 'blacksteel', 'blacksteel_dark', 'trimgold', 'agold', 'bronze', 'blackrim', 'blackstrap', 'ember', 'garnet'; rad = np.radians; pi = np.pi
BONES = {k: v for k, v in kn.BONES.items() if k != 'greatsword'}; BONES.update(blacksword=V3(0, 0, 0), cape=V3(0, 1.425, -.165), tabard=V3(0, .93, .15))
ls = lambda n: np.linspace(0, 1, n); FLAT = np.array([[1, 0, 0], [0, 0, 1], [0, -1, 0]])
_n = [0]
def shift(m):
    """every plate gets its own piece of the scratched texture"""
    _n[0] += 1; g = np.random.default_rng(900 + _n[0]); a = g.uniform(0, 2 * pi); c, s = np.cos(a), np.sin(a); m = dict(m); m['UV'] = m['UV'] @ np.array([[c, -s], [s, c]]) + g.uniform(0, 1, 2); return m
def pl(f, nu, nv, bone, axis, r=.0024, mat=B1, th=.0036, closed=False, edges='all', rimmat=RM):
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
def free(f, segs, bone, axis, step=.011, r=.0024, mat=B1, th=.0036, seed=1, scale=None, open_=(), lift=0., rimmat=RM):
    """a plate of any outline, smooth"""
    out = kn.cut(f, segs, None, axis, step=step, th=th, rim=r, mat=mat, rimmat=rimmat, seed=seed, bstep=.006, open_=open_, scale=scale, lift=lift); m = shift(out[0]); m['flat'] = False; add([m] + out[1:], bone)
def eng(f, pts, bone, axis, r=.0013, mat=BR, lift=.0003, n=50): line(f, pts, bone, axis, r, mat, lift, n, taper=True)
def band(f, pts, bone, axis, w=.0055, r=.0020, mat=GR, lift=.0016, n=70):
    """a flat strip of gold laid on the plate"""
    q = kn.seg2(pts, n); p = kn.at(f, q); N = kn.normal_at(f, q, axis); add(shift(tube(p + N * lift, np.full(n, r), mat, 10, r2=np.full(n, w), up=N)), bone)
def stud(f, uv, bone, axis, r=.0036, h=.0028, mat=RM, lift=.0004):
    q = np.array(uv, float); add(studs(f, q[:, 0], q[:, 1], axis, mat, r, h, 12, 4, .22, lift), bone)
def ringm(R_, t, mat, n=48): return xform(torus(R_, t, mat, n, 10), FLAT)
def jewel(P, N, r, bone, up=(0, 1, 0), set_=GR, rx=1.):
    """a glowing cabochon in a gold setting"""
    d = dome(r, r * .55, 32, 8); d = xform(d, np.diag([rx, 1, 1])); add(orient([dict(d, mat=GA), xform(dict(dome(r * .42, r * .30, 20, 6), mat=EM), np.diag([rx, 1, 1]), (0, r * .36, 0)), xform(ringm(r * 1.10, r * .20, set_), np.diag([rx, 1, 1]))], P, N, up), bone)
def _skull():
    def f(X, Y, Z):
        d = sd_ellipsoid(X, Y, Z, (0, .30, -.10), (.56, .60, .66)); d = smin(d, sd_box(X, Y, Z, (0, -.22, .16), (.30, .26, .24), .12), .16); d = smin(d, sd_box(X, Y, Z, (0, -.56, .18), (.22, .17, .20), .10), .08)
        for s in (1, -1): d = smin(d, sd_capsule(X, Y, Z, (.42 * s, .04, .20), (.22 * s, -.14, .40), .10, .10), .06); d = smax(d, -sd_ellipsoid(X, Y, Z, (.22 * s, .12, .50), (.165, .15, .24)), .05); d = smin(d, sd_capsule(X, Y, Z, (.38 * s, .30, .40), (.06 * s, .24, .54), .06, .06), .06)
        d = smax(d, -sd_ellipsoid(X, Y, Z, (0, -.12, .46), (.075, .14, .16)), .03); d = smax(d, -sd_box(X, Y, Z, (0, -.44, .40), (.24, .018, .14), .01), .02)
        for x in (-.15, -.05, .05, .15): d = smax(d, -sd_box(X, Y, Z, (x, -.43, .40), (.012, .13, .06), .008), .015)
        return d
    m = sdf_mesh(f, (-.75, -.85, -.85), (.75, 1.0, .75), .030, G); return [xform(m, FLAT)] + [xform(dome(.10, .12, 12, 5), np.eye(3), (.22 * s, .30, -.12)) | {'mat': EM} for s in (1, -1)]
SKULL = _skull()
def skull(P, N, h, bone, up=(0, 1, 0)): add(orient([xform(m, np.eye(3) * h * .62) for m in SKULL], P, N, up), bone)
def blade_(p, w, bone, mat=G, th=.35, up=None): add(shift(tube(p, np.maximum(w * th, .0003), mat, 8, r2=np.maximum(w, .0004), up=up)), bone)
def medal(P, N, r, bone, up=(0, 1, 0)):
    """round black boss, gold star and skull on it"""
    p = [(r, 0), (r * 1.04, r * .16), (r * .98, r * .30), (r * .86, r * .30), (r * .80, r * .16), (r * .40, r * .20), (0, r * .22)]; q = spline(np.c_[np.array(p), np.zeros(len(p))], 50)[:, :2]; t = ls(10); ray = []
    for i in range(8): a = i * pi / 4 + pi / 8; e = np.array([np.cos(a), 0, np.sin(a)]); w = r * .13 * (1 - t) ** .8 + .0003; ray.append(tube(e * (r * (.25 + (.50 if i % 2 else .42) * t))[:, None] + [0, r * .24, 0], w * .5, GR, 6, r2=w, up=(0, 1, 0)))
    add(orient([shift(revolve(q, B2, 64)), xform(ringm(r * .84, r * .055, GR), t=(0, r * .27, 0)), xform(ringm(r * 1.02, r * .05, RM), t=(0, r * .14, 0))] + ray, P, N, up), bone); skull(P + unit(N) * r * .30, N, r * .80, bone, up)
def buckle(P, N, up, w, h, bone):
    c = np.array([(-w, 0, -h), (w, 0, -h), (w, 0, h), (-w, 0, h)]); loop = spline(np.vstack([np.linspace(c[i], c[(i + 1) % 4], 8)[:-1] for i in range(4)]), 60, closed=True); add(orient([tube(loop, .0020, GR, 8, closed=True, caps=False), tube(np.array([(0, .0015, -h), (0, .0030, 0), (0, .0015, h)]), .0014, GR, 8)], P, N, up), bone)

# ============================================================ HEAD
HA = (0, 1.64, .006); SLIT = 1.647
def kh(a, y, o=0.):
    """egg dome, straight cheeks, a keel down the face that ends in the chin"""
    q = np.abs((a + pi) % (2 * pi) - pi); y = np.asarray(y, float); up = np.clip((y - 1.690) / .150, 0, 1); k = np.sqrt(np.maximum(1 - up ** 2.2, 0)); rx = np.interp(y, [1.46, 1.55, 1.65, 1.70], [.090, .104, .110, .111]) * k + o; rz = np.interp(y, [1.46, 1.55, 1.65, 1.70], [.122, .127, .127, .126]) * k + o
    s, c = np.sin(a), np.cos(a); e = 2.2; m = (np.abs(s / np.maximum(rx, 1e-5)) ** e + np.abs(c / np.maximum(rz, 1e-5)) ** e) ** (-1 / e); m = m + .013 * np.exp(-(q / .30) ** 1.4) * smooth(1.66, 1.60, y); return np.stack([s * m, y + 0 * m, c * m + .004], -1)
def head():
    B = 'head'
    add(sdf_mesh(lambda X, Y, Z: sd_ellipsoid(X, Y, Z, (0, 1.655, -.002), (.094, .130, .110)), (-.10, 1.52, -.12), (.10, 1.80, .12), .006, 'void'), 'headc'); add(revolve([(.066, 1.41), (.063, 1.46), (.066, 1.56)], L, 48), 'headc')
    q = lambda a: np.abs((a + pi) % (2 * pi) - pi); brow = curve([0, .12, .5, .95, 1.15, 1.4, 2.2, pi], [SLIT + .0015, SLIT + .004, SLIT + .0055, SLIT + .006, 1.650, 1.640, 1.628, 1.622])
    dm = lambda a, t, o=0.: kh(a, brow(q(a)) + (1.8395 - brow(q(a))) * np.sin(np.minimum(t, .9985) * pi / 2), .0035 + o + .0050 * smooth(.09, 0., t) * smooth(1.25, .9, q(a)))
    pl(lambda u, v: dm((u * 2 - 1) * pi, v), 241, 56, B, HA, .0028, edges=('v0',), closed=True)
    # two raised ribs from the brow over the crown to the nape, and the pair down the face
    for s in (1, -1):
        x = .0095 * s; t = np.linspace(-1, 1, 90); path = []
        for k in t:
            a0 = 0. if k < 0 else pi; v = 1 - abs(k); y = float(brow(np.array([q(np.array([a0]))[0]]))[0]); yy = y + (1.8395 - y) * np.sin(min(v, .9985) * pi / 2); p = kh(np.array([a0]), np.array([yy]), .0045)[0]; path.append(p + V3(x, 0, 0))
        add(shift(tube(resample(np.array(path), 90), .0038, B1, 12, r2=.0062, up=V3(1, 0, 0) @ np.array([[0, 0, 0], [0, 0, 0], [0, 0, 0]]) + V3(0, 1, .02))), B)
        yy = np.linspace(SLIT - .006, 1.478, 40); p = kh(0 * yy, yy, .0020); add(shift(tube(p + V3(x * .75, 0, 0), .0036, B1, 12, r2=.0046, up=(0, 0, 1))), B)
        g = lambda a, y: kh(a * s, y); d = lambda a, y: kh(a * s, y, .0042)
        # face plate, from the slit to a pointed chin
        free(g, [[(0, SLIT - .0065), (.5, SLIT - .0055), (1.02, SLIT - .003)], [(1.02, SLIT - .003), (1.08, 1.60), (1.00, 1.535), (.86, 1.496)], [(.86, 1.496), (.45, 1.482), (0, 1.462)], [(0, 1.462), (0, SLIT - .0065)]], B, HA, step=.008, scale=(.118, 1.), open_=(3,), seed=3, r=.0026)
        for pts in ([(.13, 1.634), (.15, 1.56), (.11, 1.474)], [(.30, 1.632), (.42, 1.56), (.34, 1.486)], [(.72, 1.634), (.64, 1.56), (.52, 1.492)]): eng(g, pts, B, HA, .0012)
        # the cheek guard sweeps from the temple down and forward
        free(lambda a, y: kh(a * s, y, .0048), [[(.90, 1.652), (1.25, 1.668), (1.62, 1.660)], [(1.62, 1.660), (1.72, 1.57), (1.66, 1.500)], [(1.66, 1.500), (1.20, 1.478), (.74, 1.470)], [(.74, 1.470), (.92, 1.54), (.96, 1.60), (.90, 1.652)]], B, HA, step=.008, scale=(.115, 1.), seed=5, r=.0028)
        c_ = lambda a, y: kh(a * s, y, .0060); eng(c_, [(1.04, 1.638), (1.10, 1.57), (.92, 1.486)], B, HA, .0014); eng(c_, [(1.30, 1.655), (1.44, 1.57), (1.30, 1.490)], B, HA, .0012); stud(c_, [(1.54, 1.640), (1.60, 1.520), (1.02, 1.492)], B, HA, .0032)
        # back of the neck
        free(g, [[(1.55, 1.655), (2.3, 1.636), (pi, 1.628)], [(pi, 1.628), (pi, 1.478)], [(pi, 1.478), (2.3, 1.484), (1.55, 1.500)], [(1.55, 1.500), (1.55, 1.655)]], B, HA, step=.011, scale=(.118, 1.), open_=(1, 3), seed=6)
        for y in (1.530, 1.580): eng(g, [(1.8, y + .006), (2.4, y), (pi, y - .004)], B, HA, .0016)
        # sweeping seams of the dome, a disc over the ear
        for pts in ([(.16, SLIT + .012), (.30, 1.705), (.55, 1.755), (1.0, 1.795)], [(.98, SLIT + .012), (.92, 1.70), (1.15, 1.765), (1.7, 1.800)], [(1.32, 1.655), (1.40, 1.71), (1.8, 1.755), (2.5, 1.775)]): eng(d, pts, B, HA, .0014)
        free(lambda a, y: kh(a * s, y, .0070), [[(1.28, 1.700), (1.52, 1.716), (1.80, 1.700)], [(1.80, 1.700), (1.88, 1.672), (1.76, 1.640)], [(1.76, 1.640), (1.50, 1.634), (1.30, 1.646)], [(1.30, 1.646), (1.22, 1.672), (1.28, 1.700)]], B, HA, step=.007, scale=(.115, 1.), seed=8, mat=B2); add(orient([dome(.0100, .0050, 24, 5, .2)], kh(np.array([1.52 * s]), np.array([1.674]), .0068)[0], (s, 0, 0)), B, B1)
        # the eyes
        e = lambda u, v: kh((.27 + .34 * u) * s, SLIT - .0033 + .0060 * v, -.0050); add(sheet(surf(e, ls(20), ls(5)), .002, EM, HA), B)

# ============================================================ TORSO
TA = (0, 1.2, 0)
def torso():
    B = 'body'
    add(sheet(surf(lambda u, v: tor(u * 2 * pi, .93 + .52 * v, -.004), ls(97), ls(50)), .003, L, TA, closed=True), 'bodyc'); add(revolve([(.120, 1.440), (.090, 1.452), (.068, 1.462), (.062, 1.50)], L, 48), 'bodyc')
    low = [(0, 1.246), (.22, 1.232), (.52, 1.196), (.72, 1.182)]; side = [(.72, 1.182), (1.05, 1.222), (1.52, 1.262)]
    for s in (1, -1):
        bel = lambda a, y: tk(a * s, y, -.004); ch = lambda a, y: tk(a * s, y, .0060); ch2 = lambda a, y: tk(a * s, y, .0082)
        # breastplate in one great curve, its lower edge a shallow W under a strip of gold
        free(ch, [[(0, 1.402), (.28, 1.414), (.78, 1.434)], [(.78, 1.434), (1.04, 1.392), (1.20, 1.325), (1.52, 1.280)], [(1.52, 1.280), (1.52, 1.262)], side[::-1], low[::-1], [(0, 1.246), (0, 1.402)]], B, TA, step=.012, r=.0030, scale=(.19, 1.), open_=(5,), seed=30, th=.005)
        band(ch2, [(.05, 1.258), (.22, 1.249), (.50, 1.214), (.70, 1.199)], B, TA, .0065); band(ch2, [(.74, 1.200), (1.05, 1.238), (1.44, 1.272)], B, TA, .0042)
        for x, y in ((.24, 1.250), (.40, 1.232)): free(lambda a, y_: tk(a * s, y_, .0095), [[(x - .055, y + .010), (x + .045, y + .002)], [(x + .045, y + .002), (x + .05, y - .015)], [(x + .05, y - .015), (x - .05, y - .006)], [(x - .05, y - .006), (x - .055, y + .010)]], B, TA, step=.006, r=.0012, scale=(.19, 1.), mat=G, rimmat=GR, seed=int(x * 100))
        stud(ch2, [(.14, 1.254), (.32, 1.240), (.60, 1.207), (.92, 1.222), (1.22, 1.253)], B, TA, .0034, mat=GR)
        # panels let into it
        for pts in ([(.06, 1.290), (.30, 1.280), (.62, 1.236), (.78, 1.232), (1.12, 1.272), (1.40, 1.292)], [(.10, 1.375), (.34, 1.345), (.40, 1.310), (.30, 1.288)], [(.40, 1.350), (.72, 1.372), (1.02, 1.345)], [(.42, 1.318), (.78, 1.335), (1.10, 1.300)], [(.72, 1.420), (.76, 1.372), (.86, 1.300), (.80, 1.240)], [(.52, 1.330), (.55, 1.285), (.60, 1.245)], [(1.02, 1.335), (1.06, 1.290), (1.02, 1.250)]): eng(ch, pts, B, TA, .0014)
        stud(ch, [(.46, 1.300), (.70, 1.310), (.92, 1.320), (.92, 1.268), (.30, 1.398), (.60, 1.412), (.15, 1.300)], B, TA, .0033)
        # belly: lames that step down from under the breast, fanned plates in the middle
        for k in range(5):
            y0 = 1.236 - .046 * k; t = lambda a, y0=y0: y0 - .030 * np.minimum(np.abs(a - .15) / .6, 1) ** 1.4 + .055 * np.maximum(a - .75, 0); f = lambda u, v, y0=y0: (lambda a: tk(a * s, t(a) - .058 * v, -.0085 + .0068 * v))(.26 + 1.30 * u); pl(f, 49, 8, B, TA, .0022, mat=B1 if k % 2 else B2, edges=('v1', 'u0')); stud(f, [(.93, .55), (.10, .60)], B, TA, .0030)
            for u in (.30, .52, .74): eng(f, [(u, .15), (u + .015, .55), (u + .06, .93)], B, TA, .0011)
        # gold clasps at the neck
        g = lambda a, y: tk((pi - a) * s, y, .003)
        for a, y in ((.52, 1.404), (.98, 1.350)): P = ch2(np.array([a]), np.array([y]))[0]; N = kn.normal_at(ch2, np.array([[a, y]]), TA)[0]; buckle(P + N * .003, N, (0, 1, 0), .013, .010, B)
        # back
        free(g, [[(0, 1.432), (.45, 1.435), (.80, 1.425)], [(.80, 1.425), (1.00, 1.36), (1.12, 1.30), (1.62, 1.268)], [(1.62, 1.268), (1.62, 1.170)], [(1.62, 1.170), (.8, 1.175), (0, 1.140)], [(0, 1.140), (0, 1.432)]], B, TA, step=.015, r=.0028, scale=(.18, 1.), open_=(4,), seed=33)
        for pts in ([(.06, 1.40), (.35, 1.31), (.95, 1.26), (1.5, 1.25)], [(.06, 1.30), (.35, 1.21), (.9, 1.19)], [(.5, 1.42), (.62, 1.34), (.70, 1.27)]): eng(g, pts, B, TA, .0018)
    for k in range(4): c = lambda a, k=k: 1.180 - .046 * k - .030 * np.abs(a - pi) ** 2; pl(lambda u, v, c=c: (lambda a: tk(a, c(a) - .060 * v, lerp(-.006, .0015, v)))(pi - 1.62 + 3.24 * u), 81, 8, B, TA, .0024, edges=('v1',), mat=B2 if k % 2 else B1)
    # fan of ribs under the great stone, a shield plate below it
    mid = lambda a, y: tk(a, y, .0030); free(mid, [[(-.10, 1.236), (.10, 1.236)], [(.10, 1.236), (.36, 1.186), (.40, 1.140)], [(.40, 1.140), (.22, 1.110), (0, 1.092)], [(0, 1.092), (-.22, 1.110), (-.40, 1.140)], [(-.40, 1.140), (-.36, 1.186), (-.10, 1.236)]], B, TA, step=.009, r=.0026, scale=(.17, 1.), seed=37, mat=B1)
    for d in np.linspace(-62, 62, 11): a, t = rad(d), ls(14); q = np.stack([np.sin(a) * (.05 + .30 * t), 1.108 + np.cos(a) * (.010 + .100 * t) * (1.15 - .30 * abs(d) / 62) + .012 * t * abs(d) / 62], 1); p = kn.at(mid, q); add(shift(tube(p + kn.normal_at(mid, q, TA) * .0012, .0030 * np.sin(np.linspace(.2, 2.9, 14)) ** .6, B1, 8, r2=.0050 * (.35 + .65 * t), up=kn.normal_at(mid, q, TA))), B)
    f = lambda a, y: tk(a, y, .0045); free(f, [[(-.30, 1.108), (0, 1.086), (.30, 1.108)], [(.30, 1.108), (.42, 1.060), (.36, 1.012)], [(.36, 1.012), (0, .985), (-.36, 1.012)], [(-.36, 1.012), (-.42, 1.060), (-.30, 1.108)]], B, TA, step=.010, r=.0026, scale=(.17, 1.), seed=38, mat=B2)
    for s in (1, -1): eng(lambda a, y: f(a * s, y), [(.03, 1.075), (.22, 1.085), (.31, 1.055), (.24, 1.020)], B, TA, .0014); eng(lambda a, y: f(a * s, y), [(.02, 1.055), (.15, 1.062), (.18, 1.040)], B, TA, .0012)
    # the stone at the point of the gold strip, the winged skull above
    P = tk(np.array([0.]), np.array([1.252]), .0100)[0]; add(orient([shift(revolve(spline(np.c_[np.array([(.0285, -.004), (.0295, .003), (.0255, .0065), (.0205, .004), (0, .004)]), np.zeros(5)], 40)[:, :2], B2, 56))], P, (0, .10, 1)), B); jewel(P + V3(0, 0, .003), (0, .10, 1), .0190, B)
    f = lambda a, y: tk(a, y, .0085)
    for s in (1, -1):
        for i, (a1, y1, bend) in enumerate(((.62, 1.402, .012), (.60, 1.383, .008), (.52, 1.364, .003), (.42, 1.346, -.002), (.30, 1.330, -.006), (.17, 1.316, -.006))):
            t = ls(26); q = np.stack([(.045 + (a1 - .045) * t) * s, 1.366 - .004 * i + (y1 - 1.366 + .004 * i) * t ** 1.3 + bend * np.sin(t * pi)], 1); p = kn.at(f, q); N = kn.normal_at(f, q, TA); blade_(p + N * (.002 + .003 * np.sin(t * pi))[:, None], .0072 * np.sin(np.clip(t * .88 + .12, 0, 1) * pi) ** .7, B, G, .42, N)
    for s in (1, -1): p = spline([f(np.array([.03 * s]), np.array([1.350]))[0], f(np.array([.055 * s]), np.array([1.310]))[0], f(np.array([.004 * s]), np.array([1.272]))[0]], 24) + V3(0, 0, .002); blade_(p, .0045 * (1 - ls(24) * .7), B, G, .5, (0, 0, 1))
    P = f(np.array([0.]), np.array([1.372]))[0]; skull(P + V3(0, 0, .006), (0, .12, 1), .042, B); jewel(f(np.array([0.]), np.array([1.334]))[0] + V3(0, 0, .002), (0, .1, 1), .0052, B)
    # gorget: collar, and a high one open at the throat
    r = curve([1.395, 1.43, 1.46, 1.480], [.186, .152, .120, .112]); col = lambda a, y, o=0.: np.stack([np.sin(a) * (r(y) + o), y + 0 * a, np.cos(a) * (r(y) + o) * .88 + .004], -1); w = lambda u: u * 2 * pi; dip = lambda a: np.exp(-((np.minimum(a, 2 * pi - a)) / .5) ** 2)
    pl(lambda u, v: col(w(u), lerp(1.392 - .014 * dip(w(u)), 1.458, v)), 97, 12, B, (0, 1.38, 0), .0028, closed=True, edges=('v1',)); r2 = curve([1.445, 1.47, 1.505], [.122, .108, .112])
    for k in range(2): pl(lambda u, v, k=k: (lambda a, y: np.stack([np.sin(a) * (r2(y) + .004 * (1 - k)), y, np.cos(a) * (r2(y) + .004 * (1 - k)) * .94 + .002], -1))(w(u), 1.444 + .026 * k + .034 * v), 73, 7, B, (0, 1.44, 0), .0022, closed=True, mat=B2, edges=('v1',))
    stud(lambda a, y: col(a, y, .001), [(x, 1.436) for x in (.42, .75, -.42, -.75, 1.4, -1.4)], B, (0, 1.38, 0), .0046, mat=GR)
    # skull bosses at the front of the shoulders
    for s in (1, -1): medal(tk(np.array([.90 * s]), np.array([1.388]))[0] + V3(.006 * s, .004, .020), unit(V3(.34 * s, .14, 1)), .031, B)
    # waist: fauld, two belts, the big buckle, the round boss on the right hip
    pl(lambda u, v: tk(w(u), lerp(1.024, .958, v), lerp(-.010, .004, v ** 1.4)), 121, 12, B, TA, .0024, closed=True, mat=B2); a = np.linspace(0, 2 * pi, 121)
    for yf, o, hw in ((lambda a: 1.012 + .010 * np.cos(a * 2), .0055, .014), (lambda a: .966 + .010 * np.cos(a) - .012 * np.cos(a * 2) * 0, .0110, .017)):
        P = np.stack([tk(a, yf(a) + h, o + .0010 * (1 - (h / hw) ** 2)) for h in np.linspace(-hw, hw, 6)], 1); add(sheet(P, .0044, L, TA, closed=True), B); bf = lambda a, y, o=o: tk(a, y, o + .001)
        for h in (-hw * .82, hw * .82): p = tk(a, yf(a) + h, o + .0012); p[-1] = p[0]; add(tube(p, .0008, BR, 6, closed=True, caps=False), B)
        x = np.array([v for v in np.linspace(0, 2 * pi, 30)[1:-1] if min(v, 2 * pi - v) > .42]); stud(bf, np.stack([x, yf(x)], 1), B, TA, .0034)
        for x in (.62, -.62): P0 = bf(np.array([x]), np.array([yf(x)]))[0]; buckle(P0 + unit(P0 * [1, 0, 1]) * .003, unit(P0 * [1, 0, 1]), (0, 1, 0), .017, hw + .003, B)
    z0 = tk(np.array([0.]), np.array([.99]), .012)[0][2]; bk = lambda x, y: np.stack([x, .990 + y, z0 + .016 - 1.6 * x ** 2 - 1.1 * y ** 2], -1); BA = (0, .99, z0 - .08)
    out = [[(-.022, .050), (.022, .050)], [(.022, .050), (.052, .036), (.066, .004)], [(.066, .004), (.052, -.030), (.022, -.046)], [(.022, -.046), (-.022, -.046)], [(-.022, -.046), (-.052, -.030), (-.066, .004)], [(-.066, .004), (-.052, .036), (-.022, .050)]]
    free(bk, out, B, BA, step=.007, r=.0040, th=.007, scale=(1., 1.), seed=36, mat=B2); q = np.vstack([kn.seg2(s, 24)[:-1] for s in out]) * [.80, .78]; p = kn.at(bk, q) + V3(0, 0, .0012); add(tube(np.vstack([p, p[:1]]), .0017, GR, 8, closed=True, caps=False), B)
    for s in (1, -1):
        for i, (x1, y1) in enumerate(((.046, .012), (.042, -.004), (.032, -.018))): t = ls(16); x = (.008 + (x1 - .008) * t) * s; blade_(bk(x, .004 - .004 * i + (y1 - .004 + .004 * i) * t + .004 * np.sin(t * pi)) + V3(0, 0, .002), .0050 * (1 - t) ** .7 + .0003, B, G, .4, (0, 0, 1))
    blade_(bk(0 * ls(16), np.linspace(-.006, -.036, 16)) + V3(0, 0, .002), .0060 * (1 - ls(16)) ** .6 + .0003, B, G, .5, (0, 0, 1)); skull(bk(np.array([0.]), np.array([.008]))[0] + V3(0, 0, .006), (0, .05, 1), .038, B); jewel(bk(np.array([0.]), np.array([.036]))[0] + V3(0, 0, .001), (0, 0, 1), .0040, B)
    P = tk(np.array([-1.08]), np.array([.985]), .020)[0]; N = unit(P * [1, 0, 1]); p = spline(np.c_[np.array([(.043, -.012), (.045, .002), (.041, .010), (.034, .010), (.031, .005), (0, .007)]), np.zeros(6)], 50)[:, :2]; add(orient([shift(revolve(p, B2, 64)), xform(ringm(.0355, .0022, GR), t=(0, .0095, 0))], P, N), B)
    for i in range(12): e = i * pi / 6; t = ls(10); d = np.array([np.cos(e), 0, np.sin(e)]); wd = .0052 * np.sin(np.linspace(.35, pi, 10)) ** .7 + .0003; add(orient([shift(tube(d * (.008 + (.023 if i % 2 else .018) * t)[:, None] + np.stack([0 * t, .008 + .002 * np.sin(t * pi), 0 * t], 1), wd * .45, G, 8, r2=wd, up=(0, 1, 0)))], P, N), B)
    jewel(P + N * .009, N, .0085, B)

# ============================================================ HIPS
ZF = hip(np.array([0.]), np.array([.962]), -.012)[0][2]
def tabard():
    """rest shape of the long cloth in front, for the simple version; the game hangs its own"""
    f = lambda u, v: (lambda x: np.stack([x * (.092 + .012 * v), .930 - (.735 + .030 * (1 - np.abs(x)) - .030 * np.abs(x) ** 4) * v, ZF + .002 + .020 * v + .004 * np.sin(x * 5) * v], -1))(u * 2 - 1); P = surf(f, ls(21), ls(50)); add(sheet(P, .003, 'damask', (0, .6, 0)), 'tabard'); e = np.vstack([P[0], P[:, -1], P[-1][::-1]]); add(tube(e, .0022, GR, 8), 'tabard')
def skirt():
    ax = (0, .8, 0)
    for k, d in enumerate(PANELS): a = np.array([rad(d)]); BONES[f'kz{k}'] = hip(a, np.array([.962]), -.012)[0]
    # shield in front, engraved with a cross in a burst of rays
    sh = lambda x, y: np.stack([x * 1.18, y + 0 * x, ZF + .020 + .030 * np.clip((.95 - y) / .4, 0, 1) - 2.2 * np.maximum(np.abs(x) - .008, 0) ** 1.5 * .5], -1); SA = (0, .78, 0)
    free(sh, [[(-.034, .944), (0, .930), (.034, .944)], [(.034, .944), (.058, .905), (.078, .868)], [(.078, .868), (.072, .760), (.058, .690)], [(.058, .690), (.034, .630), (0, .585)], [(0, .585), (-.034, .630), (-.058, .690)], [(-.058, .690), (-.072, .760), (-.078, .868)], [(-.078, .868), (-.058, .905), (-.034, .944)]], 'kz0', SA, step=.008, r=.0036, th=.005, scale=(1., 1.), seed=40, mat=B2)
    for s in (1, -1):
        g = lambda x, y: sh(x * s, y); line(g, [(.004, .925), (.028, .930), (.066, .864), (.061, .762), (.048, .696), (.026, .640), (.002, .605)], 'kz0', SA, .0015, BR, .0004, 80)
        for d in (18, 36, 58, 90, 122, 144, 162): a = rad(d); l = (.062, .052, .042, .044, .050, .070, .095)[(18, 36, 58, 90, 122, 144, 162).index(d)]; kx, ky = np.sin(a), np.cos(a); eng(g, [(.014 * kx, .790 + .014 * ky), (.014 * kx + l * kx * .5, .790 + .014 * ky + l * ky * .5), (min((.014 + l) * kx, .058), .790 + (.014 + l) * ky)], 'kz0', SA, .0017)
    q = np.stack([0 * ls(40), np.linspace(.905, .640, 40)], 1); add(shift(tube(sh(q[:, 0], q[:, 1]) + V3(0, 0, .001), .0022, B1, 8, r2=.0050 * np.sin(np.linspace(.25, 3.0, 40)) ** .5, up=(0, 0, 1))), 'kz0'); x = np.linspace(-.040, .040, 24); add(shift(tube(sh(x, 0 * x + .826) + V3(0, 0, .001), .0020, B1, 8, r2=.0042 * np.sin(np.linspace(.25, 2.9, 24)) ** .5, up=(0, 0, 1))), 'kz0')
    # leather behind, hidden by the cape most of the time
    g = lambda u, v, o=0.: np.stack([(u - .5) * -2 * .098, .958 - .36 * v + 0 * u, -(-BONES['kz3'][2] + .010 + o + .022 * v - .030 * np.abs(2 * u - 1) ** 2)], -1); add(sheet(surf(g, ls(25), ls(30)), .003, L, ax), 'kz3'); [pl(lambda u, v, k=k: g(.06 + .88 * u, .08 + .30 * k + .27 * v, .004 + .003 * v), 25, 9, 'kz3', ax, .0022, mat=B1 if k % 2 else B2) for k in range(3)]
    for s, ks in ((1, (1, 2)), (-1, (5, 4))):
        b1, b2 = f'kz{ks[0]}', f'kz{ks[1]}'; f0 = lambda u, v: hip(rad(14 + 62 * u) * s, .958 - .075 * v, -.008 + .002 * np.sin(u * 12 + v * 6)); add(sheet(surf(f0, ls(33), ls(26)), .0025, L, ax), b1)
        # big contoured tasset with a gold inner edge, two more lap behind it
        f = lambda d, y: hip(rad(d) * s, y, .008 + .007 * np.sin(np.clip((d - 22) / 66, 0, 1) * pi)); seg = [[(30, .966), (52, .974), (82, .974)], [(82, .974), (90, .86), (86, .735)], [(86, .735), (72, .690), (56, .668)], [(56, .668), (46, .745), (44, .815), (34, .880), (24, .925)], [(24, .925), (30, .966)]]
        free(f, seg, b1, ax, step=.011, r=.0030, scale=(.0042, 1.), seed=41); band(f, [(56.5, .674), (47, .748), (45, .817), (35, .883), (26, .925)], b1, ax, .0036, .0024)
        eng(f, [(38, .952), (56, .930), (62, .84), (64, .720)], b1, ax, .0018); eng(f, [(46, .905), (56, .84), (57, .735)], b1, ax, .0015); eng(f, [(70, .960), (76, .86), (74, .725)], b1, ax, .0016); stud(f, [(40, .958), (60, .964), (78, .962), (70, .715), (84, .80), (52, .775), (40, .885)], b1, ax, .0036); stud(f, [(56, .950)], b1, ax, .0075, .0025, mat=B2)
        for i, (o, t0, l0, tip) in enumerate(((.004, .962, .800, .752), (.000, .800, .660, .615))):
            f = lambda d, y, o=o: hip(rad(d) * s, y, o); free(f, [[(80, t0), (102, t0 + .008), (120, t0)], [(120, t0), (121, l0)], [(121, l0), (103, tip), (82, l0 + .008)], [(82, l0 + .008), (80, t0)]], b1, ax, step=.012, r=.0028, scale=(.0042, 1.), seed=45 + i, mat=B1 if i else B2); band(f, [(120, l0 + .004), (103, tip + .005), (83, l0 + .012)], b1, ax, .0030, .0020); eng(f, [(88, l0 + .030), (103, tip + .040), (116, l0 + .026)], b1, ax, .0015); stud(f, [(88, t0 - .03), (115, t0 - .03)], b1, ax, .0038)
        for i, (o, y0, yb) in enumerate(((.010, .970, .840), (.002, .850, .715))): f = lambda d, y, o=o: hip(rad(d) * s, y, o); free(f, [[(112, y0), (136, y0 + .006), (164, y0)], [(164, y0), (163, yb)], [(163, yb), (138, yb - .020), (112, yb)], [(112, yb), (112, y0)]], b2, ax, step=.014, r=.0028, seed=51 + i, scale=(.0042, 1.), mat=B2 if i else B1); stud(f, [(117, y0 - .035), (158, y0 - .035)], b2, ax, .0038)

# ============================================================ ARMS (left)
def shoulder():
    B = 'sode'; ax = (.215, 1.34, -.01); Q = [-1, -.72, -.38, 0, .38, .72, 1]; z0 = SH[2]; c3 = lambda x, y, z: (curve(Q, x), curve(Q, y), curve(Q, z))
    inn = c3([.176, .160, .136, .122, .136, .160, .176], [1.322, 1.420, 1.520, 1.562, 1.524, 1.424, 1.318], [-.118, -.112, -.066, 0, .070, .122, .134]); out = c3([.392, .366, .372, .438, .372, .364, .396], [1.240, 1.318, 1.398, 1.452, 1.398, 1.316, 1.232], [-.110, -.108, -.062, 0, .066, .114, .120])
    def P_(q, s, o=0.):
        q = np.clip(q, -1, 1); a, b = np.stack([c(q) for c in inn], -1), np.stack([c(q) for c in out], -1); w = np.sin(pi * np.clip(s, 0, 1) ** .9); k = np.abs(q); p = a + (b - a) * np.asarray(s)[..., None]; p[..., 1] += w * (.034 * (1 - k ** 2) - .006 * k ** 2) - .030 * np.sin(np.clip(s / .32, 0, 1) * pi) * (1 - k) ** 1.5; p[..., 2] += z0 * 1. + np.sign(q) * w * .024 * k ** 1.2; p[..., 0] += .010 * w * k
        return p + o * unit(p - np.array(ax))
    f = lambda u, s: P_(u * 2 - 1, s); pl(f, 121, 50, B, ax, .0030, th=.0044)
    # broad gold along the neck, the front and the lower edge
    g = lambda q, s: P_(q, s, .001); u = np.linspace(-1, 1, 110); p = P_(u, 0 * u + .008); T = np.stack([P_(u, 0 * u + .030, .0008), P_(u, 0 * u + .004, .004)], 1); add(shift(tube(p, .0070, G, 12, r2=.0080)), B); add(tube(P_(u, 0 * u + .055, .0004), .0013, BR, 8), B)
    for q in (1, -1): s = np.linspace(0, 1, 60); add(shift(tube(P_(0 * s + q, s), .0050, G, 12)), B); add(tube(P_(0 * s + q * .90, .05 + .92 * s, .0004), .0013, BR, 8), B)
    p = P_(u, 0 * u + 1.); add(tube(p, .0034 + .0010 * np.abs(u), RM, 10), B)
    for q, r_ in ((0, .012), (1, .010), (-1, .010)): t = ls(12); c = P_(np.array([q * 1.]), np.array([1.]))[0]; b = P_(np.array([q * .999]), np.array([.90]))[0]; add(shift(tube(b + (c - b) * (t * 1.22)[:, None], r_ * .8 * (1 - t) ** .7 + .0004, G, 10)), B)
    # three ribs over the top with gold caps, running on as a seam down the front
    for s, l in ((.40, .56), (.60, .52), (.80, .46)):
        t = np.linspace(-l, l, 40); w = np.sin(np.linspace(.12, pi - .12, 40)) ** .5; add(shift(tube(P_(t, 0 * t + s, .004), .0085 * w, G, 14, r2=.0095 * w)), B)
        for sg in (1, -1): eng(g, [(sg * (l - .02), s), (sg * .78, s - .02), (sg * .97, s + .03)], B, ax, .0019, GR)
    for sg in (1, -1): eng(g, [(sg * .42, .16), (sg * .66, .42), (sg * .60, .94)], B, ax, .0016); eng(g, [(sg * .92, .22), (sg * .70, .60), (sg * .80, .96)], B, ax, .0016); stud(g, [(sg * .93, .14), (sg * .94, .50), (sg * .94, .82), (sg * .55, .12)], B, ax, .0042, mat=GR)
    # a second plate shows below the first
    pl(lambda u, s: P_(u * 2 - 1, .30 + .66 * s, -.012) + np.stack([0 * u, -.034 * np.abs(2 * u - 1) ** 1.5 - .004, 0 * u], -1), 81, 16, B, ax, .0026, mat=B2, rimmat=GR)
def arm():
    B = 'arm'; ax = (SH[0], 1.25, SH[2]); r = curve([1.08, 1.12, 1.18, 1.26, 1.34, 1.42, 1.45], [.046, .054, .060, .063, .065, .064, .046]); c = cyl(SH, r)
    add(grid(surf(lambda u, v: c(u * 2 * pi, 1.085 + .365 * v, .0022 * np.sin(u * 31 + v * 22)), ls(61), ls(50)), L), 'armc'); pl(lambda u, v: c(u * 2 * pi, 1.100 + .28 * v, .005), 73, 20, B, ax, .0024, closed=True, mat=B2)
    for k in range(5):     # broad lames, each drawn out to a point on the outside
        t = 1.316 - .034 * k; A = rad(112 - 7 * k); big = 1 - k * .17; f = lambda u, v, t=t, A=A, big=big: (lambda a: c(a + pi / 2, t - .046 * v - .020 * np.exp(-(a / .5) ** 2) * v + .012 * np.cos(a), .012 + .010 * big + .008 * v + (.026 * big * v + .006) * np.exp(-(np.abs(a) / .34) ** 1.3)))((u * 2 - 1) * A)
        pl(f, 73, 9, B, ax, .0026, mat=B1 if k % 2 == 0 else B2, edges=('v1', 'u0', 'u1'), rimmat=GR if k < 4 else RM); stud(f, [(.05, .55), (.95, .55), (.80, .55), (.20, .55)], B, ax, .0030); eng(f, [(.12, .35), (.36, .42), (.5, .50), (.64, .42), (.88, .35)], B, ax, .0012)
    a = np.linspace(rad(-120), rad(20), 40); P = np.stack([c(a, 1.232 + h, .0095) for h in np.linspace(-.011, .011, 4)], 1); add(sheet(P, .003, L, ax), B); p = c(np.array([rad(-22)]), np.array([1.232]), .0135)[0]; buckle(p, unit((p - SH) * [1, 0, 1]), (0, 1, 0), .012, .013, B)
def forearm():
    B = 'fore'; ax = (EL[0], 1.0, EL[2]); r = curve([.862, .885, .92, .98, 1.05, 1.10, 1.135, 1.165], [.034, .034, .038, .045, .051, .053, .054, .040]); c = cyl(EL, r)
    add(grid(surf(lambda u, v: c(u * 2 * pi, .862 + .305 * v, .0016 * np.sin(u * 38 + v * 25)), ls(61), ls(48)), L), 'forec'); P0 = rad(75); w = lambda u: P0 - pi + u * 2 * pi
    rv = curve([.862, .92, .98, 1.05, 1.09], [.0375, .042, .048, .054, .056]); v = lambda a, y, o=0.: np.stack([EL[0] + np.sin(a) * (rv(y) + .0065 + o), y + 0 * a, EL[2] + np.cos(a) * (rv(y) + .0065 + o)], -1); d = lambda a: np.abs((a - P0 + pi) % (2 * pi) - pi)
    pl(lambda u, t: v(w(u), lerp(.905, 1.066 + .012 * np.cos(w(u) - P0), t)), 97, 24, B, ax, .0026, closed=True, mat=B2)
    # outer guard: a long leaf with ridges, gold chevron in the middle
    o = lambda a, y: v(P0 + a, y, .0065 + .011 * np.exp(-(np.abs(a) / .55) ** 1.5)); free(o, [[(-.95, 1.028), (-.50, 1.075), (0, 1.098)], [(0, 1.098), (.50, 1.075), (.95, 1.028)], [(.95, 1.028), (1.00, .97), (.86, .918)], [(.86, .918), (0, .908), (-.86, .918)], [(-.86, .918), (-1.0, .97), (-.95, 1.028)]], B, ax, step=.007, r=.0028, scale=(.055, 1.), seed=61)
    for s in (1, -1): g = lambda a, y: o(a * s, y); eng(g, [(.06, 1.075), (.45, 1.052), (.78, 1.015), (.72, .930)], B, ax, .0016); eng(g, [(.10, .985), (.42, .965), (.55, .925)], B, ax, .0015); band(g, [(0, 1.002), (.22, .982), (.44, .966)], B, ax, .0034, .0018); eng(g, [(.16, 1.060), (.40, 1.02), (.24, .995)], B, ax, .0013); stud(g, [(.84, 1.012), (.84, .935), (.40, .925), (.12, 1.082)], B, ax, .0030)
    line(o, [(0, 1.088), (0, 1.01)], B, ax, .0020, BR); line(o, [(0, .995), (0, .915)], B, ax, .0018, BR); free(lambda a, y: o(a, y) + 0, [[(-.10, 1.082), (0, 1.092), (.10, 1.082)], [(.10, 1.082), (.07, 1.055), (0, 1.040)], [(0, 1.040), (-.07, 1.055), (-.10, 1.082)]], B, ax, step=.005, r=.0010, scale=(.055, 1.), seed=62, mat=G, rimmat=GR, lift=.0016)
    for y in (.918, .899): pl(lambda u, t, y=y: v(w(u), y - .018 * t, .0060 + .0030 * t), 73, 5, B, ax, .0024, closed=True, mat=B1 if y > .9 else B2); stud(lambda a, yy: v(P0 + a, yy, .0085), [(x, y - .010) for x in (-1.2, 1.2, 2.4, -2.4)], B, ax, .0034, mat=GR)
    # elbow: a cop with a hard ridge, horned to the outside and rear, on two lames
    K = V3(EL[0], 1.120, EL[2]); E0 = rad(140); cp = lambda a, y, o=0.: (lambda r_: np.stack([K[0] + np.sin(E0 + a) * r_, y + 0 * a, K[2] + np.cos(E0 + a) * r_], -1))(.0655 + o + .036 * np.exp(-(np.abs(a) / .34) ** 1.2) * np.maximum(1 - np.abs(y - 1.124) / .062, 0) ** 1.2 + .006 * np.maximum(1 - np.abs(np.abs(a) - .95) / .4, 0) - 4.0 * np.maximum(np.abs(y - 1.12) - .010, 0) ** 2)
    pl(lambda u, t: (lambda a: cp(a, 1.120 + (t * 2 - 1) * (.052 - .018 * np.minimum(np.abs(a) / 1.4, 1))))((u * 2 - 1) * 1.65), 85, 24, B, tuple(K), .0028, th=.004); line(cp, [(-1.5, 1.120), (-.7, 1.121), (0, 1.124), (.7, 1.121), (1.5, 1.120)], B, tuple(K), .0022, RM, .0004, 80)
    for s in (1, -1): eng(cp, [(.25 * s, 1.158), (.60 * s, 1.140), (1.25 * s, 1.143)], B, tuple(K), .0014); eng(cp, [(.25 * s, 1.086), (.60 * s, 1.101), (1.25 * s, 1.098)], B, tuple(K), .0014); stud(cp, [(1.42 * s, 1.132), (1.42 * s, 1.108), (.82 * s, 1.132)], B, tuple(K), .0034, mat=GR)
def hand():
    """the closed fist: black glove, layered plates with gold inlay and hard-edged finger lames"""
    def inlay(e, ax): [eng(lambda x, y: e(x, y), q, 'hand', ax, .0014, GR) for q in ([(.12, .10), (.5, .62), (.88, .10)], [(.12, .45), (.5, .97), (.88, .45)])]
    def make():
        sm.gauntlet(B1, B2, RM, GR, B1, L, inlay); C = WR
        for i, zz in enumerate(sm.FZ):       # a short claw on every knuckle
            t = ls(8); q = C + V3(.0195, -.0905, zz) + unit(V3(.80, -.55, 0)) * (.0085 * t)[:, None]; add(kn.flat(tube(q, .0062 * (1 - t) ** .8 + .0004, B1, 4, r2=.0050 * (1 - t) ** .8 + .0004, up=(0, 0, 1))), 'hand')
    sm.two_hands(make)

# ============================================================ LEGS (left)
def leg():
    B = 'leg'; ax = (HI[0], .7, 0); r = curve([.44, .48, .53, .62, .75, .88, .96, .99], [.050, .070, .078, .086, .092, .096, .088, .066]); c = cyl(HI, r); add(grid(surf(lambda u, v: c(u * 2 * pi, .445 + .54 * v, .0025 * np.sin(u * 25 + v * 30)), ls(73), ls(70)), L), 'legc'); f = lambda a, y: c(a, y, .009 + .012 * np.exp(-((a - .15) / .75) ** 2))
    pl(lambda u, v: (lambda a: f(a, lerp(.590 + .012 * np.cos(a), .838 + .020 * np.cos(a - .8), v)))((u * 2 - 1) * pi), 97, 34, B, ax, .0026, closed=True, mat=B2)
    # a second plate over the front of the thigh, shaped like a leaf
    g = lambda a, y: f(a, y) + .0055 * np.stack([np.sin(a), 0 * a, np.cos(a)], -1); free(g, [[(-.50, .845), (.1, .862), (.85, .850)], [(.85, .850), (1.02, .76), (.84, .660)], [(.84, .660), (.45, .622), (.05, .606)], [(.05, .606), (-.42, .650), (-.66, .74), (-.50, .845)]], B, ax, step=.010, r=.0030, scale=(.10, 1.), seed=70)
    for pts in ([(-.32, .835), (-.44, .74), (-.24, .665), (.06, .630)], [(.70, .838), (.84, .75), (.68, .672), (.20, .628)], [(.05, .85), (.30, .77), (.24, .69), (.05, .640)], [(-.18, .80), (.02, .74), (-.02, .67)]): eng(g, pts, B, ax, .0018)
    stud(g, [(-.40, .825), (.74, .828), (.86, .720), (-.48, .715), (.40, .645), (-.10, .645)], B, ax, .0040); eng(f, [(1.5, .84), (1.7, .72), (1.45, .60)], B, ax, .0016); eng(f, [(2.4, .83), (2.5, .72), (2.3, .60)], B, ax, .0016)
    for k, (y, o) in enumerate(((.558, .019), (.592, .0155))): pl(lambda u, v, y=y, o=o: (lambda a: c(a, y + .046 * v - .020 * np.exp(-(a / .40) ** 2) * (1 - v), o + .006 * (1 - v) + .012 * np.exp(-(a / .40) ** 2)))((u * 2 - 1) * 1.95), 61, 8, B, ax, .0024, mat=B2 if k else B1)
def shin():
    B = 'shin'; ax = (KN[0], .3, -.004); r = curve([.085, .11, .16, .25, .33, .40, .47, .53, .56], [.046, .043, .043, .053, .059, .057, .060, .064, .048]); c = cyl(KN, r); keel = lambda a: .017 * np.exp(-(np.abs(a) / .30) ** 1.5); wa = lambda u: (u * 2 - 1) * pi
    add(grid(surf(lambda u, v: c(u * 2 * pi, .085 + .475 * v, .002 * np.sin(u * 25 + v * 40)), ls(61), ls(60)), L), 'shinc'); f = lambda a, y: c(a, y, .0090 + keel(a) * smooth(.10, .20, y)); pl(lambda u, v: f(wa(u), lerp(.128, .415 - .022 * (1 - np.cos(wa(u))) / 2, v)), 109, 46, B, ax, .0028, closed=True, mat=B1)
    line(f, [(0, .135), (0, .27), (0, .41)], B, ax, .0026, RM, .0008)
    for s in (1, -1):
        for pts in ([(.10 * s, .390), (.55 * s, .330), (.62 * s, .23), (.26 * s, .150)], [(.28 * s, .37), (.40 * s, .30), (.34 * s, .22), (.10 * s, .170)], [(.92 * s, .395), (1.20 * s, .30), (1.05 * s, .20), (.75 * s, .134)], [(1.9 * s, .385), (2.0 * s, .27), (1.7 * s, .136)]): eng(f, pts, B, ax, .0016)
        # hinged strip at the side with gold rivets
        band(f, [(1.50 * s, .385), (1.55 * s, .27), (1.45 * s, .142)], B, ax, .0060, .0016, RM); stud(f, [(1.51 * s, .365), (1.54 * s, .28), (1.47 * s, .165)], B, ax, .0044, .0050, mat=GR)
    for k in range(3): pl(lambda u, v, k=k: c(wa(u), lerp(.166 - .022 * k, .134 - .022 * k - .010 * np.cos(wa(u)), v), .0135 + .0016 * k + .010 * v ** 1.6 + keel(wa(u)) * .55), 85, 7, B, ax, .0024, closed=True, mat=B2 if k % 2 else B1)
    # knee: layered cop, a lozenge of gold with a glowing stone
    K0 = V3(KN[0], .505, .004); KA = tuple(K0); tri = lambda x, w: np.maximum(1 - np.abs(x) / w, 0)
    def cop(a, y, o=0.): h = y - .500; r_ = .0750 + o + .024 * tri(a, .70) + .008 * tri(np.abs(a) - .80, .5) - .14 * np.maximum(np.abs(h) - .020, 0) - .5 * np.maximum(np.abs(h) - .055, 0); return K0 * [1, 0, 1] + np.stack([np.sin(a) * r_, y + 0 * a, np.cos(a) * r_], -1)
    up_ = lambda a: .592 - .034 * np.minimum(np.abs(a) / .62, 1) - .016 * np.maximum(np.abs(a) - .62, 0); dn = lambda a: .404 + .048 * np.minimum(np.abs(a) / .62, 1) + .012 * np.maximum(np.abs(a) - .62, 0)
    pl(lambda u, v: (lambda a: cop(a, lerp(dn(a), up_(a), v)))((u * 2 - 1) * 1.95), 105, 28, B, KA, .0030, th=.0044)
    o = lambda a, y: cop(a, y, .0045); free(o, [[(0, .574), (.40, .546), (.80, .520)], [(.80, .520), (.62, .488), (.36, .462)], [(.36, .462), (0, .430), (-.36, .462)], [(-.36, .462), (-.62, .488), (-.80, .520)], [(-.80, .520), (-.40, .546), (0, .574)]], B, KA, step=.008, r=.0026, scale=(.085, 1.), seed=72, mat=B2)
    for s in (1, -1): eng(lambda a, y: o(a * s, y), [(.10, .560), (.42, .532), (.66, .514)], B, KA, .0014); band(lambda a, y: o(a * s, y), [(.005, .527), (.20, .500), (.005, .467)], B, KA, .0032, .0022); stud(lambda a, y: cop(a * s, y), [(1.05, .535), (1.05, .470), (1.60, .520), (1.60, .488)], B, KA, .0042, mat=GR); eng(lambda a, y: cop(a * s, y), [(.95, .555), (1.25, .505), (.95, .452)], B, KA, .0015)
    P = o(np.array([0.]), np.array([.498]))[0]; jewel(P + V3(0, 0, .001), (0, 0, 1), .0088, B)
    pl(lambda u, v: (lambda a: c(a, lerp(.462, .366 - .034 * np.exp(-(a / .34) ** 2), v), lerp(.024, .0145, v) + keel(a) * 1.2))((u * 2 - 1) * 1.55), 61, 14, B, ax, .0028, mat=B2)
    # wing of the knee on the outside
    for s, k in ((1, 1.), (-1, .55)):
        wing = lambda x, y, s=s: K0 + np.stack([s * (.080 + .022 * np.sin(np.clip(x / .10 + .25, 0, 1.5)) + .06 * np.abs(y) * np.clip(x / .10, 0, 1)) + 0 * y, y + 0 * x, .010 - x + 0 * y], -1); WA = (KN[0], .505, .004); free(wing, [[(-.030, .022), (.018, .034), (.066 * k, .058 * k)], [(.066 * k, .058 * k), (.050 * k, .012), (.058 * k, -.052 * k)], [(.058 * k, -.052 * k), (.018, -.032), (-.030, -.020)], [(-.030, -.020), (-.030, .022)]], B, WA, step=.007, r=.0028, scale=(1., 1.), th=.004, seed=74); stud(wing, [(-.014, 0), (.018, .012), (.018, -.012)], B, WA, .0046, .0040, mat=GR)
def foot():
    B = 'foot'; x0 = AN[0]; n0 = len(armorlib.PARTS); sm.foot(); keep = [dict(m, mat=L) for m in armorlib.PARTS[n0:] if m['bone'] == 'footc' and m['mat'] == 'leather']; del armorlib.PARTS[n0:]; armorlib.PARTS.extend(keep); ax = (x0, .03, .03)
    top = curve([-.09, -.02, .02, .07, .125, .16, .20, .240], [.110, .130, .126, .100, .076, .062, .044, .013]); wd = curve([-.09, -.02, .07, .13, .16, .20, .240], [.037, .047, .048, .055, .051, .035, .0005]); H = pi / 2
    s = lambda a, z, o=0.: np.stack([x0 + .003 + np.sin(a) * (wd(z) + .006 + o), .012 + np.maximum(np.cos(a), 0) ** .85 * (top(z) - .012 + .008 + o) + .011 * np.exp(-(a / .20) ** 2), z + 0 * a], -1); pl(lambda u, v: (lambda a: s(a, lerp(.146 + .014 * np.cos(a), .2395, v), .0005))((u * 2 - 1) * H), 49, 20, B, ax, .0026); line(s, [(0, .160), (0, .20), (0, .236)], B, ax, .0024, RM)
    for q in (1, -1): eng(s, [(.10 * q, .168), (.55 * q, .188), (.70 * q, .215)], B, ax, .0016)
    for i in range(6):
        b = .170 - .027 * i; g = lambda u, v, b=b, i=i: (lambda a: s(a, lerp(b - .044, b + .022 * np.cos(a) ** 3, v), lerp(.002, .0065, v) + .0010 * i))((u * 2 - 1) * H); pl(g, 49, 9, B, ax, .0024, mat=B1 if i % 2 else B2, edges=('v1',), rimmat=GR if i in (0, 4) else RM); stud(lambda a, z, i=i: s(a, z, .0055 + .0010 * i), [(1.25, b - .010), (-1.25, b - .010)], B, ax, .0032, mat=GR)
    h = lambda u, v: (lambda a, y: np.stack([x0 + np.sin(a) * (.048 + .10 * np.maximum(y - .10, 0)), y, -.016 - np.cos(a) * (.066 - .16 * np.maximum(y - .05, 0))], -1))((u * 2 - 1) * 1.75, lerp(.014, .122 + .020 * np.cos((u * 2 - 1) * 1.75), v)); pl(h, 41, 16, B, ax, .0026)
    z = np.linspace(-.075, .236, 40); A, B_ = np.stack([x0 + .003 + wd(z) + .004, 0 * z + .008, z], 1), np.stack([x0 + .003 - wd(z) - .004, 0 * z + .008, z], 1)[::-1]; loop = np.vstack([A, B_, A[:1]]); add(tube(loop, .0065, B2, 8, r2=.004, up=(0, 1, 0)), B); c0 = loop.mean(0); P = np.stack([c0 + (loop - c0) * t for t in ls(5)], 1) * [1, 0, 1] + V3(0, .004, 0); add(grid(P, L), 'footc')

# ============================================================ THE SWORD: origin in the right fist, blade along +z
def sword():
    B = 'blacksword'; z0, z1, zp = .096, 1.120, 1.010; z = np.concatenate([np.linspace(z0, zp, 70), np.linspace(zp, z1, 26)[1:]]); n = len(z); w = np.interp(z, [z0, .20, .6, zp], [.0310, .0285, .0265, .0235]) * np.maximum(1 - np.maximum(z - zp, 0) / (z1 - zp), .012); th = np.interp(z, [z0, .7, zp, z1], [.0066, .0052, .0044, .0006]); P = lambda x, y: np.stack([x + 0 * z, y + 0 * z, z], 1)
    fw = np.interp(z, [z0, .30, .78, .86], [.0088, .0074, .0050, .0002]); deep = np.minimum(th * .55, fw * .5); rows = [(th - deep, 0 * z), (th - deep, fw * .55), (th, fw), (th * .82, w * .70), (th * .12, w * .985), (0 * z, w)]; loop = [P(x, y) for x, y in rows] + [P(-x, y) for x, y in rows[-2::-1]] + [P(-x, -y) for x, y in rows[1:]] + [P(x, -y) for x, y in rows[-2::-1]]; add(kn.flat(shift(grid(np.stack(loop, 1), B2))), B)
    for s in (1, -1):      # the fire in the fuller, uneven like a crack
        t = ls(90); zz = .108 + .560 * t; g = np.random.default_rng(5); jag = np.interp(t, ls(46), g.uniform(.65, 1.2, 46)); hw = .0052 * (1 - t) ** .55 * jag + .0002; x = np.interp(zz, z, th - deep) + .0006; add(tube(np.stack([s * x, .0006 * np.sin(t * 60) * (1 - t), zz], 1), .0009 * (1 - t) ** .4 + .0001, EM, 8, r2=hw, up=(s, 0, 0)), B)
        for y in (1, -1): add(tube(P(s * th, y * fw)[:62], .0007, RM, 6), B)
        # ornament over the root of the blade
        q = lambda y, zz: np.stack([s * (.0135 - .10 * np.maximum(zz - .10, 0)) + 0 * y, y, zz + 0 * y], -1); free(q, [[(-.020, .080), (.020, .080)], [(.020, .080), (.017, .108), (.0060, .135), (0, .178)], [(0, .178), (-.0060, .135), (-.017, .108), (-.020, .080)]], B, (0, 0, .11), step=.006, r=.0016, th=.004, scale=(1., 1.), seed=81, mat=B2, rimmat=GR); jewel(V3(s * .0140, 0, .098), (s, 0, 0), .0072, B, up=(0, 0, 1))
        for y in (1, -1): t = ls(18); blade_(spline([(s * .013, .006 * y, .108), (s * .012, .016 * y, .126), (s * .0095, .013 * y, .152)], 18), .0036 * (1 - t) ** .7 + .0003, B, G, .5, (s, 0, 0))
    for s in (1, -1):      # straight cross-guard, ribbed, flaring to gold ends
        t = ls(50); y = .012 + .102 * t; r_ = .0088 - .0030 * np.sin(np.clip(t * 1.15, 0, 1) * pi) ** .8; add(shift(tube(np.stack([0 * y, y * s, .080 + .010 * t ** 2], 1), r_, B2, 18, r2=r_ * 1.25, up=(1, 0, 0))), B)
        for k in (.10, .30, .62, .72): add(orient(ringm(.0082, .0018, GR, 28), V3(0, (.012 + .102 * k) * s, .080 + .010 * k * k), (0, s, 0), up=(0, 0, 1)), B)
        add(orient([shift(revolve(spline(np.c_[np.array([(.0062, 0), (.0070, .010), (.0110, .021), (.0118, .025), (.0085, .029), (0, .031)]), np.zeros(6)], 40)[:, :2], G, 32))], V3(0, .096 * s, .0868), unit(V3(0, s, .20)), up=(0, 0, 1)), B)
    add(shift(tube(np.stack([0 * ls(14), 0 * ls(14), np.linspace(.064, .100, 14)], 1), .0135, B2, 18, r2=.0190, up=(1, 0, 0))), B)
    # grip with fine wire, gold rings, crown pommel
    g = np.linspace(.066, -.170, 60); gr = .0122 + .0016 * np.sin(ls(60) * pi); add(shift(tube(np.stack([0 * g, 0 * g, g], 1), gr, L, 20, r2=gr * 1.15, up=(1, 0, 0))), B); t = ls(700); a = t * 2 * pi * 20; add(tube(np.stack([np.cos(a) * (.0128 + .0016 * np.sin(t * pi)), np.sin(a) * (.0144 + .0018 * np.sin(t * pi)), .064 - .232 * t], 1), .0009, BR, 6), B)
    for zz, R_ in ((.062, .0150), (-.070, .0152), (-.080, .0145), (-.150, .0148), (-.160, .0158), (-.170, .0150)): add(xform(torus(R_, .0034, GR, 40, 10), np.diag([.95, 1.08, 1.]), (0, 0, zz)), B)
    add(orient([shift(revolve(spline(np.c_[np.array([(.0120, 0), (.0100, .008), (.0125, .022), (.0190, .036), (.0205, .042), (.0150, .044), (0, .040)]), np.zeros(7)], 50)[:, :2], B2, 40))], V3(0, 0, -.170), (0, 0, -1), up=(1, 0, 0)), B); jewel(V3(0, 0, -.211), (0, 0, -1), .0085, B, up=(1, 0, 0))
    for i in range(8): e = i * pi / 4; d = np.array([np.cos(e), np.sin(e), 0]); t = ls(12); blade_(np.outer(.0165 + .0085 * t ** 1.2, d) + np.stack([0 * t, 0 * t, -.198 - .026 * t], 1), .0062 * (1 - t) ** .6 + .0003, B, B1 if i % 2 else B2, .5, d); add(orient(dome(.0022, .0024, 10, 4), np.array([0, 0, -.200]) + d * .0200, d, up=(0, 0, 1)), B, EM if i % 2 else GR)
def cape():
    """rest shape for the simple version; the game hangs its own cloth"""
    def f(u, v): w = lerp(.21, .54, v ** .8); fold = .022 * np.sin(u * 2 * pi * 4) * (.25 + v); return np.stack([(u - .5) * 2 * w, 1.425 - 1.39 * v + 0 * u, -.175 - .26 * v - .03 * np.sin(pi * u) + fold + .10 * np.maximum(v - .85, 0)], -1)
    add(sheet(surf(f, ls(49), ls(40)), .003, 'damask', (0, 1, 0)), 'cape')
def build():
    head(); torso(); skirt(); tabard(); shoulder(); arm(); forearm(); hand(); leg(); shin(); foot(); sword(); cape(); return armorlib.PARTS, BONES
if __name__ == '__main__':
    import pickle, time; t = time.time(); armorlib.PARTS.clear(); parts, bones = build(); tot = {}
    for m in parts: tot[m['bone']] = tot.get(m['bone'], 0) + len(m['F'])
    print(tot, 'quads', sum(tot.values()), f'{time.time() - t:.0f}s'); print('NaN in', [(m['bone'], m['mat']) for m in parts if not np.isfinite(m['V']).all()])
    merged = {}
    for m in parts: merged.setdefault((m['bone'], m['mat']), []).append(m)
    out = []
    for (b, mat), ms in merged.items(): N = np.concatenate([kn.flat_normals(m) if m.get('flat') else normals(m) for m in ms]); j = join(ms); out.append(dict(bone=b, mat=mat, V=j['V'].astype(np.float32), F=j['F'].astype(np.int32), UV=j['UV'].astype(np.float32), N=N.astype(np.float32)))
    pickle.dump(dict(parts=out, bones={k: list(map(float, v)) for k, v in bones.items()}), open(sys.argv[1], 'wb'))
