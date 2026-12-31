"""The samurai suit, modelled from code. usage: samurai.py out.npz   (then preview.py or export_armor.py)
Bones and their pivots are in BONES; only the left side is built, the right one is a mirror image (made at load time)."""
import sys, json
from armorlib import *
rng = np.random.default_rng(5)
S = 'lacquer_black'; R = 'cord_red'; K = 'cord_black'; G = 'gold'
SH, EL, WR = V3(.222, 1.405, -.01), V3(.222, 1.125, -.01), V3(.222, .872, -.01)
HI, KN, AN = V3(.098, .93, 0), V3(.098, .50, 0), V3(.098, .095, -.012)
BONES = dict(bodyc=V3(0, .97, 0), armc=SH, forec=EL, handc=WR, legc=HI, shinc=KN, footc=AN, oxhorns=V3(0, 1.475, -.005), head=V3(0, 1.475, -.005), body=V3(0, .97, 0), sode=SH, arm=SH, fore=EL, hand=WR, leg=HI, shin=KN, foot=AN, katana=V3(0, 0, 0), saya=V3(0, .97, 0))
rad = np.radians
def rim(P, r, mat, edges='all'):
    """a cord or bead along the edge of a sheet: edges = all | v0 | v1 | sides+v1"""
    e = dict(v0=P[:, 0], v1=P[:, -1], u0=P[0], u1=P[-1])
    if edges == 'all': p = np.vstack([P[:, 0], P[-1, 1:], P[::-1, -1][1:], P[0, ::-1][1:]]); return tube(p, r, mat, 8, caps=False, closed=True)
    if edges == 'open_top': p = np.vstack([P[0], P[1:, -1], P[-1, ::-1][1:]]); return tube(p, r, mat, 8)
    return tube(e[edges], r, mat, 8)
def rosette(r, mat, petals=16, h=.004):
    return [revolve([(r, 0), (r, h * .4), (r * .93, h * .75), (r * .5, h * .8), (r * .36, h * .5)], mat, petals * 6, 'y', lambda w, y: 1 + .06 * np.abs(np.cos(w * petals / 2)) - .03), revolve([(r * .38, h * .4), (r * .36, h * 1.3), (r * .22, h * 1.7), (0, h * 1.8)], mat, 24)]
def orient(m, P, N, up=(0, 1, 0)):
    """places something built around +y so that +y becomes N"""
    N = unit(np.asarray(N, float)); u = np.asarray(up, float); X = unit(np.cross(u, N)); Z = np.cross(X, N); M = np.stack([X, N, Z], 1)
    return [xform(k, M, P) for k in (m if isinstance(m, list) else [m])]
def ring(P, N, r, t, mat, up=(0, 1, 0)): return orient(xform(torus(r, t, mat, 28, 8), np.array([[1, 0, 0], [0, 0, 1], [0, -1, 0]])), P, N, up)
def tassel(top, L, r, mat, down=(0, -1, 0), n=54, cap=G):
    d = unit(np.asarray(down, float)); out = []; g = np.random.default_rng(int(abs(top[0]) * 1e5 + L * 1e6) % 9999); a = np.eye(3)[np.argmin(np.abs(d))]; x = unit(a - a @ d * d); y = np.cross(d, x)
    for i in range(n):
        w = i * 2.39996; q = np.sqrt((i + .5) / n); o = x * np.cos(w) + y * np.sin(w); t = np.linspace(0, 1, 6)[:, None]
        p = top + d * (L * (1 + g.uniform(-.05, .03))) * t + o * r * q * (.55 + .45 * smooth(0, .25, t) + .25 * t ** 2) + o * g.normal(0, .0012) * t; out.append(tube(p, r * .105, mat, 5))
    m = [join(out)]; m += [tube(np.array([top - d * r * .9, top - d * r * .2, top + d * r * .7]), [r * .75, r * 1.02, r * .8], cap, 16)]
    m.append(tube(resample(np.array([top + d * r * (.9 + .09 * k) + (x * np.cos(k * 1.05) + y * np.sin(k * 1.05)) * r * .86 for k in range(19)]), 60), r * .11, mat, 6)); return m
def bow(P, N, s, mat, r=None, hang=.075, tassels=True, up=(0, 1, 0), spread=1.0):
    """butterfly knot with two loops and two hanging ends"""
    N = unit(np.asarray(N, float)); U = unit(np.asarray(up, float) - np.asarray(up, float) @ N * N); X = np.cross(U, N); r = r or s * .085; q = lambda x, y, z: P + X * x * s + U * y * s + N * z * s; out = []
    for g in (1, -1):
        out.append(rope(spline([q(0, 0, .06), q(.45 * g, .26, .16), q(.95 * g * spread, .22, .10), q(1.12 * g * spread, -.04, .04), q(.85 * g * spread, -.24, .06), q(.4 * g, -.12, .14), q(0, 0, .05)], 60), r, mat))
        e = [q(0, 0, .04), q(.12 * g, -.18, .13), q(.26 * g, -.5, .10)]; end = P + X * .30 * g * s + U * -(hang) + N * s * .06; out.append(rope(spline(e + [end + U * hang * .3, end], 50), r, mat))
        if tassels: out += tassel(end, .034 + r * 3, r * 2.1, mat, -U)
    for k, w in enumerate((-.1, 0., .1)): out.append(tube(spline([q(w - .06, .17, .02), q(w - .02, .13, .20), q(w + .02, -.02, .26), q(w + .04, -.15, .18), q(w + .05, -.18, .02)], 20), r * .85, mat, 8))
    return out
_ring = None
def mail(f, nu, nv, axis, mat='gunmetal', keep=None, size=.0043):
    """rows of interlocked rings lying on a surface"""
    global _ring
    if _ring is None: _ring = torus(1., .17, 'gunmetal', 11, 5)
    u, v = np.meshgrid((np.arange(nu) + .5) / nu, (np.arange(nv) + .5) / nv, indexing='ij'); u = u + (np.arange(nv) % 2) * .5 / nu; u, v = u.ravel(), v.ravel()
    if keep is not None: k = keep(u, v); u, v = u[k], v[k]
    P, X, Y, N = frame_at(f, u, v, axis); row = np.round(v * nv - .5).astype(int); s = np.where(row % 2, 1, -1)[:, None] * .42; Y = np.cross(N, X); A_ = X * np.cos(s) + N * np.sin(s); Z = N * np.cos(s) - X * np.sin(s)
    m = xform(_ring, np.eye(3) * size); return scatter(m, P + N * size * .35, A_, Y, Z, mat)
def lamerow(f, axis, n, kinds, mat=R, gap=.0105, **k):
    """the pattern of the references: a line of crosses over double bars"""
    out = []; us = (np.arange(n) + .5) / n
    for kind, v in kinds:
        if kind == 'x': out.append(cross(f, us, v, axis, mat, **k))
        elif kind == '||': out.append(lace(f, us, v, axis, mat, L=.0135, w=.0036, h=.002, gap=.0072))
        elif kind == '#': m = n * 3; out.append(lace(f, (np.arange(m) + .5) / m, v, axis, mat, L=.0105, w=.0062, h=.0027))
        elif kind == '-':
            m = n * 5; out.append(lace(f, (np.arange(m) + .5) / m, v, axis, mat, L=.0095, w=.0044, h=.0022, tilt=28))
    return out

# ============================================================ HEAD
HC = V3(0, 1.672, .004)
def around(a, y, rx, rz, cz=.004): return np.stack([np.sin(a) * rx, np.broadcast_to(y, a.shape) + 0., np.cos(a) * rz + cz], -1)
def helmet():
    B = 'head'; n = 32; loc = np.array([0, .03, .055, .085, .13, .16, .19, .30, .5, .72, .9]); add_ = np.array([0, .0007, .0030, .0036, .0036, .0030, .0008, .0010, .0013, .0011, .0005])
    a = np.concatenate([(k + loc) for k in range(n)] + [[n]]) * 2 * np.pi / n; o = np.concatenate([np.tile(add_, n), [0]]); ph = np.linspace(0, rad(86), 34)
    fade = 1 - smooth(rad(66), rad(84), ph); rx, rz, h = .119, .139, .131; bulge = 1 + .035 * np.sin(2 * ph)
    P = np.stack([np.sin(a)[:, None] * (np.cos(ph) * rx * bulge + o[:, None] * fade), np.sin(ph) * h * bulge + 1.676 + 0 * a[:, None], np.cos(a)[:, None] * (np.cos(ph) * rz * bulge + o[:, None] * fade) + .004], -1)
    add(sheet(P, .0025, S, HC, closed=True), B)
    ridge = lambda u, v: (lambda p: np.stack([np.sin(u) * (np.cos(p) * rx * (1 + .035 * np.sin(2 * p)) + .0036), np.sin(p) * h * (1 + .035 * np.sin(2 * p)) + 1.676, np.cos(u) * (np.cos(p) * rz * (1 + .035 * np.sin(2 * p)) + .0036) + .004], -1))(v)
    ra = (np.arange(n) + .108) * 2 * np.pi / n
    for j, p in enumerate(np.linspace(.14, 1.08, 7)): add(studs(ridge, ra, p, HC, 'steel', r=.0033 - .00022 * j, h=.0046 - .0003 * j, n=9), B)
    # crown fitting
    for r, y, h_, m, pt in ((.030, 1.8035, .003, 'gunmetal', 16), (.024, 1.8068, .0035, G, 16), (.016, 1.8100, .0045, G, 8)): add([xform(k, t=(0, y, .004)) for k in rosette(r, m, pt, h_)], B)
    add(xform(revolve([(.009, 0), (.010, .003), (.0075, .007), (.0085, .009), (.006, .0115), (.0048, .0115), (.0048, .002)], G, 32), t=(0, 1.8165, .004)), B)
    # brow band with rivets
    band = lambda u, v: around(u * 2 * np.pi, 1.672 + .021 * v, .1215 - .0005 * v, .1415 - .0005 * v); add(sheet(surf(band, np.linspace(0, 1, 129), np.linspace(0, 1, 5)), .003, S, HC, closed=True), B)
    add(studs(band, (np.arange(40) + .5) / 40, .55, HC, G, .0027, .0022), B); add(tube(surf(band, np.linspace(0, 1, 129), np.array([1.])).reshape(-1, 3), .0013, G, 6, closed=True, caps=False), B)
    # peak
    def peak(u, v, o=0.):
        a = (u - .5) * rad(164); w = .054 * np.cos(a * .93) ** .55 + .002; k = v ** .9; return np.stack([np.sin(a) * (.1225 + w * k * .82), 1.681 + o - .019 * k ** 1.25 * np.cos(a) ** .5 - .004 * k + .006 * np.sin(np.pi * v), np.cos(a) * (.1425 + w * k) + .004], -1)
    P = surf(peak, np.linspace(0, 1, 81), np.linspace(0, 1, 16)); add(sheet(P, .0028, S, (0, 1.60, 0)), B)
    ins = lambda u, v: peak(.06 + .88 * u, .16 + .66 * v, .0012); add(sheet(surf(ins, np.linspace(0, 1, 71), np.linspace(0, 1, 10)), .0012, 'engraved_silver', (0, 1.60, 0)), B)
    add(rim(P, .0024, 'lacquer_red', 'v1'), B); add(studs(lambda u, v: peak(u, v), np.linspace(.05, .95, 17), .09, (0, 1.6, 0), G, .0024, .0022), B)
    # crest mount
    dai = lambda u, v: (lambda a: around(a, 1.679 + (.019 + .011 * np.cos(a * 2.2) ** 2) * v, .125 + .003 * v, .1455 + .004 * v))((u - .5) * rad(88)); P = surf(dai, np.linspace(0, 1, 41), np.linspace(0, 1, 9))
    add(sheet(P, .0032, 'engraved_gold', HC), B); add(rim(P, .0014, G), B); add(studs(dai, [.06, .2, .35, .5, .65, .8, .94], .45, HC, 'steel', .0028, .003), B)
    horn = spline([(.024, 1.690, .1515), (.050, 1.713, .163), (.078, 1.752, .171), (.098, 1.806, .171), (.110, 1.866, .164), (.119, 1.925, .151)], 90); t = np.linspace(0, 1, 90); fr = np.array([.12, .22, 1.]); tn, nn, bb = frames(horn, up=fr)
    side = np.where((bb @ V3(-1, 0, 0))[:, None] > 0, bb, -bb)     # towards the middle
    inner = curve([0, .1, .35, .70, .775, .80, .825, .86, .885, .93, 1.], [.011, .0135, .015, .0195, .0225, .0215, .0085, .0095, .017, .0165, -.012]); outer = curve([0, .1, .4, .75, .9, 1.], [.011, .0125, .0135, .0165, .0195, .0225])
    s = np.linspace(0, 1, 13); w = -outer(t)[:, None] + (inner(t) + outer(t))[:, None] * s; dm = .0022 * (1 - (2 * s - 1) ** 2); P = horn[:, None] + side[:, None] * w[..., None] + nn[:, None] * dm[None, :, None]
    # the lower third is overlaid with chased black lacquer, as on the first and second reference
    hornm = sheet(P, .0036, 'candy_red', horn.mean(0) - V3(0, 0, .5)); add(both(hornm), B); add(both(rim(P, .0011, 'gunmetal')), B)
    i = slice(1, 30); w2 = -outer(t[i])[:, None] * .78 + (inner(t[i]) + outer(t[i]))[:, None] * .78 * s; Q = horn[i][:, None] + side[i][:, None] * w2[..., None] + nn[i][:, None] * (dm[None, :, None] + .0011); add(both(sheet(Q, .001, 'engraved_black', horn.mean(0) - V3(0, 0, .5))), B)
    add(both(orient(dome(.0036, .003, 14, 4, .3), horn[8] + nn[8] * .003, nn[8])), B, 'steel')
    # sun ring with the crest in it
    c, nr = V3(0, 1.741, .1665), unit(V3(0, .20, 1.)); add(ring(c, nr, .0275, .0034, G), B); add(orient(revolve([(0, .002), (.0245, .002), (.0262, .001), (.0262, -.002), (0, -.002)], 'x', 64), c, nr), B, 'gunmetal')
    disc = grid(surf(lambda u, v: np.stack([np.sin(u * 2 * np.pi) * v * .0245, .0021 + .0016 * (1 - v ** 2), np.cos(u * 2 * np.pi) * v * .0245], -1), np.linspace(0, 1, 65), np.linspace(0, 1, 8)), 'mon_gold'); disc['UV'] = np.stack([disc['V'][:, 0], -disc['V'][:, 2]], 1) / .0245 * .5 * .95 + .5
    add(orient(disc, c, nr), B); add(tube([V3(0, 1.692, .1545), V3(0, 1.714, .161)], [.007, .005], G, 14, r2=[.003, .003], up=(1, 0, 0)), B)
    # neck guard: five flaring lames
    for k in range(5):
        g = lambda u, v, k=k: (lambda a, q: around(a, 1.684 - .0235 * k - .034 * v + .010 * np.cos(a) * (k * .25) - .004 * np.sin(np.pi * v), .1235 + q, .1415 + q * .92))(rad(61) + u * rad(238), .0175 * k * (1 + .05 * k) + .0245 * v ** 1.2 + .001 * k)
        P = surf(g, np.linspace(0, 1, 121), np.linspace(0, 1, 9)); ax = (0, 1.75, 0); add(sheet(P, .0024, S, ax), B); add(rim(P, .0013, 'lacquer_red' if k < 4 else G, 'open_top'), B); n = 17 + 2 * k
        add(lamerow(g, ax, n, [('#', .50), ('#', .82)] if k in (1, 2, 3) else [('x', .42), ('#', .82)]), B)
    # turned-back wings
    pc = spline([(.1105, 0, .070), (.124, 0, .090), (.146, 0, .099), (.171, 0, .092), (.194, 0, .070), (.207, 0, .040)], 40)
    def wing(u, v):
        x, z = np.interp(u, np.linspace(0, 1, 40), pc[:, 0]), np.interp(u, np.linspace(0, 1, 40), pc[:, 2]); lo, hi = 1.654 - .014 * u, 1.688 + .038 * smooth(0, .75, u) - .010 * smooth(.75, 1, u); return np.stack([x + .010 * (v - .5) * u, lo + (hi - lo) * v, z - .006 * (v - .5)], -1)
    P = surf(wing, np.linspace(0, 1, 41), np.linspace(0, 1, 13)); ax = (.13, 1.68, -.05); add(both(sheet(P, .0030, S, ax)), B); add(both(rim(P, .0020, 'lacquer_red')), B)
    ins = lambda u, v: (lambda p: p)(wing(.30 + .62 * u, .50 + .40 * v)); q, X, Y, N = frame_at(wing, [.56], [.60], ax); add(both(orient([xform(disc, np.eye(3) * .62)] + [revolve([(.0165, .000), (.0178, .0022), (.0165, .0036), (.0150, .0028)], G, 48)], q[0] + N[0] * .0004, N[0])), B)
    add(both(lamerow(wing, ax, 9, [('x', .20)])), B); add(both(studs(wing, [.12, .3, .85], .80, ax, G, .0022, .002)), B)
    # chin cords, running to a bow under the chin
    add(both(rope(spline([(.114, 1.668, .052), (.104, 1.630, .066), (.088, 1.585, .078), (.058, 1.538, .098), (.022, 1.516, .121), (0, 1.512, .126)], 90), .0046, R)), B)
    add(both(rope(spline([(.112, 1.668, .036), (.101, 1.628, .050), (.086, 1.580, .063), (.060, 1.528, .084), (.026, 1.507, .112), (0, 1.505, .121)], 90), .0040, R)), B)
    add(bow(V3(0, 1.509, .131), (0, -.10, 1), .050, R, .0040, .098), B); add(both(ring(V3(.115, 1.670, .046), (1, 0, .3), .0055, .0012, G)), B)
def ox_horns():
    """the great horns of the third reference, a separate part"""
    p = spline([(.108, 1.722, .030), (.150, 1.732, .034), (.196, 1.752, .034), (.226, 1.802, .026), (.229, 1.868, .016), (.212, 1.935, .012), (.196, 1.992, .020), (.190, 2.035, .036)], 150); t = np.linspace(0, 1, 150)
    r = .0255 * (1 - t) ** .72 + .0008; r = r * (1 + .012 * np.sin(t * 95) * smooth(.02, .15, t) * (1 - smooth(.45, .75, t))); add(both(tube(p, r, 'horn', 40)), 'oxhorns')
    q = resample(p[:24], 24); rr = r[:24]; col = lambda i0, i1, ex, m: tube(p[i0:i1], r[i0:i1] + ex, m, 40)
    add(both([col(0, 20, .0022, 'engraved_gold')]), 'oxhorns')
    for i, w in ((2, .0030), (18, .0032), (21, .0022)): add(both(xform(tube(p[i] + np.stack([np.zeros(49)] * 3, 1) + (np.cos(np.linspace(0, 2 * np.pi, 49))[:, None] * frames(p)[1][i] + np.sin(np.linspace(0, 2 * np.pi, 49))[:, None] * frames(p)[2][i]) * (r[i] + .002), w, G, 10, closed=True, caps=False))), 'oxhorns')
def mask():
    B = 'head'
    def face(X, Y, Z):
        x = np.abs(X); d = smin(sd_ellipsoid(x, Y, Z, (0, 1.642, 0), (.080, .120, .097)), sd_ellipsoid(x, Y, Z, (0, 1.574, .026), (.060, .064, .066)), .030)
        d = smin(d, sd_ellipsoid(x, Y, Z, (0, 1.538, .076), (.021, .017, .021)), .014); d = smin(d, sd_ellipsoid(x, Y, Z, (.047, 1.613, .066), (.025, .015, .022)), .014)
        d = smin(d, sd_chain(x, Y, Z, [(.006, 1.6475, .100), (.020, 1.657, .1010), (.040, 1.671, .092), (.062, 1.672, .070)], [.0070, .0088, .0082, .005]), .006)
        d = smin(d, sd_chain(x, Y, Z, [(0, 1.655, .098), (0, 1.625, .114), (0, 1.603, .126)], [.0065, .0085, .0115]), .008); d = smin(d, sd_ellipsoid(x, Y, Z, (.0135, 1.5985, .112), (.0085, .0080, .0125)), .005)
        d = smin(d, sd_chain(x, Y, Z, [(.018, 1.609, .106), (.034, 1.597, .098), (.045, 1.574, .082), (.042, 1.552, .078)], [.0045, .0062, .0056, .0035]), .006)
        d = smin(d, sd_chain(x, Y, Z, [(.012, 1.634, .103), (.030, 1.6245, .0925), (.050, 1.630, .080)], [.002, .0032, .002], ), .005)     # lower lid
        rho = np.hypot(x - .012, (Y - 1.566) * 1.05); d = d - .0013 * np.sin((rho - .040) * 2 * np.pi / .0085) * smooth(.041, .046, rho) * (1 - smooth(.062, .068, rho)) * smooth(.030, .045, x)
        d = d - .0014 * np.cos((Y - 1.6545) * 2 * np.pi / .0072) * np.exp(-(x / .011) ** 2) * smooth(1.640, 1.648, Y) * (1 - smooth(1.676, 1.684, Y))
        chinr = np.hypot(x, Y - 1.538); d = d - .0011 * np.sin(chinr * 2 * np.pi / .0075) * smooth(.012, .018, chinr) * (1 - smooth(.024, .030, chinr)) * (1 - smooth(1.548, 1.553, Y))
        lip = [(0, 1.5735, .101), (.013, 1.5745, .099), (.026, 1.568, .091), (.034, 1.5555, .081)]; low = [(0, 1.5565, .098), (.014, 1.5545, .095), (.027, 1.5505, .087), (.034, 1.5535, .081)]
        d = smin(d, sd_chain(x, Y, Z, [(a, b + .0045, c) for a, b, c in lip], .0046), .0045); d = smin(d, sd_chain(x, Y, Z, [(a, b - .0045, c) for a, b, c in low], .0044), .0045); solid = d
        # openings run straight back
        top = np.interp(x, [0, .013, .026, .034, .037], [1.5735, 1.5745, 1.568, 1.5575, 1.550]); bot = np.interp(x, [0, .014, .027, .034, .037], [1.5565, 1.5545, 1.5505, 1.5515, 1.5545]); mouth = np.maximum(np.maximum(Y - top, bot - Y), .045 - Z); mouth = np.maximum(mouth, x - .0355)
        ca, sa = np.cos(rad(17)), np.sin(rad(17)); ex, ey = x - .0345, Y - 1.6425; q1, q2 = ex * ca + ey * sa, -ex * sa + ey * ca; eye = np.maximum((np.sqrt((q1 / .0185) ** 2 + (q2 / .0066) ** 2) - 1) * .0066, .04 - Z)
        nost = sd_ellipsoid(x, Y, Z, (.0080, 1.5925, .119), (.0042, .0036, .0075)); shell = np.maximum(solid, -(solid + .0036)); shell = smax(shell, -mouth, .0012); shell = smax(shell, -eye, .0014); shell = smax(shell, -nost, .001)
        shell = smax(shell, .012 + .35 * np.maximum(1.60 - Y, 0) - Z, .002); return smax(shell, np.maximum(1.5235 - Y, Y - 1.688), .002)
    add(sdf_mesh(face, (-.088, 1.515, -.005), (.088, 1.692, .145), .0010, 'mask'), B)
    # teeth, with fangs
    T = lambda x: (np.interp(abs(x), [0, .013, .026, .034], [1.5755, 1.5765, 1.570, 1.5595]), np.interp(abs(x), [0, .014, .027, .034], [1.5545, 1.5525, 1.5485, 1.5495]), np.interp(abs(x), [0, .013, .026, .034], [.0955, .093, .084, .073])); el = dome(1, 1, 14, 6)
    for x in np.arange(-3.5, 4) * .0078:
        a, b, z = T(x); L = .0165 if abs(abs(x) - .0195) < .001 else .0088; Lb = .0068 if L > .01 else .0072
        add(xform(tube([V3(0, 0, 0), V3(0, -L * .55, .0008), V3(0, -L, 0)], [.0040, .0038, .0012 if L > .01 else .0030], G, 14, r2=[.0030, .0028, .001 if L > .01 else .0022], up=(1, 0, 0)), t=(x, a, z)), B); add(xform(tube([V3(0, 0, 0), V3(0, Lb * .6, .0006), V3(0, Lb, 0)], [.0036, .0035, .0027], G, 14, r2=[.0027, .0026, .0020], up=(1, 0, 0)), t=(x * .97, b, z - .0015)), B)
    # hood and the eyes behind the mask
    n = grid(surf(lambda u, v: np.stack([np.sin(u * 2 * np.pi) * np.sin(v * np.pi) * .072, 1.638 + np.cos(v * np.pi) * .110, np.cos(u * 2 * np.pi) * np.sin(v * np.pi) * .076], -1), np.linspace(0, 1, 49), np.linspace(0, 1, 25)), 'cloth_black'); add(n, B)
    add(revolve([(.066, 1.44), (.058, 1.47), (.054, 1.50), (.058, 1.54), (.060, 1.57)], 'cloth_black', 40), B)
    for g in (1, -1):
        c = V3(.0335 * g, 1.6415, .0700); add(xform(revolve([(0, .0135), (.0045, .0127), (.0085, .0104), (.0117, .0067), (.0134, .001), (.0135, 0)][::-1], 'eye_white', 32, 'z'), np.diag([1, 1, 1]), c), B); add(xform(revolve([(.0062, .0121), (.0045, .0132), (.0022, .0140), (0, .0142)], 'eye_iris', 32, 'z'), np.eye(3), c), B)
        add(xform(revolve([(.0026, .01405), (.0012, .01435), (0, .01445)], 'eye_pupil', 24, 'z'), np.eye(3), c), B)
    # cheek knobs and throat lames
    add(both(orient(rosette(.0075, G, 8, .003), V3(.066, 1.585, .056), (.8, -.1, .55))), B)
    for k in range(4):
        g = lambda u, v, k=k: around((u - .5) * rad(178 - 8 * k), 1.5285 - .0205 * k - .029 * v, .0700 + .0110 * k + .013 * v, .0790 + .0125 * k + .015 * v, .012); P = surf(g, np.linspace(0, 1, 73), np.linspace(0, 1, 8)); ax = (0, 1.6, 0); add(sheet(P, .0022, S, ax), B); add(rim(P, .0011, G if k == 3 else 'lacquer_red', 'open_top'), B)
        add(lamerow(g, ax, 11 + k, [('#', .72)] if k % 2 else [('#', .74)]), B)

# ============================================================ TORSO
_rx = curve([.94, .97, 1.02, 1.10, 1.20, 1.30, 1.38, 1.44, 1.48], [.180, .176, .168, .169, .184, .197, .192, .165, .11]); _rz = curve([.94, .97, 1.02, 1.10, 1.20, 1.30, 1.38, 1.44, 1.48], [.142, .138, .132, .135, .149, .158, .150, .122, .085])
def tor(a, y, o=0., e=2.35):
    c, s = np.cos(a), np.sin(a); rx, rz = _rx(y) + o, _rz(y) + o; q = (np.abs(s / rx) ** e + np.abs(c / rz) ** e) ** (-1 / e); return np.stack([s * q, np.broadcast_to(y, np.shape(q)) + 0., c * q], -1)
AX = lambda y: (0, y, 0)
def cuirass():
    B = 'body'; crest_y, crest_r = 1.118, .060
    add(sheet(surf(lambda u, v: tor(u * 2 * np.pi, .95 + .50 * v, -.008), np.linspace(0, 1, 97), np.linspace(0, 1, 40)), .003, 'brocade', AX(1.2), closed=True), 'bodyc')
    for k in range(5):
        y1 = 1.252 - .0530 * k; g = lambda u, v, y1=y1, k=k: (lambda t: tor(u * 2 * np.pi, y1 - .0600 * v, .0035 + .0050 * smooth(0, 1, v) + .0022 * smooth(.80, .93, v) - .0008 * smooth(.95, 1, v)))(0)
        P = surf(g, np.linspace(0, 1, 161), np.array([0, .15, .35, .55, .7, .78, .84, .9, .95, 1.])); add(sheet(P, .0030, S, AX(1.1), closed=True), B)
        n = 46; us = (np.arange(n) + (.5 if k % 2 else 0)) / n; p = g(us, np.full(n, .50)); us = us[~((p[:, 2] > 0) & (np.hypot(p[:, 0], p[:, 1] - crest_y) < crest_r + .007))]
        add(studs(g, us, .50, AX(1.1), 'lacquer_red', .0056, .0022, 14, 3, .10), B); add(studs(g, us, .50, AX(1.1), 'steel', .0033, .0050, 12, 4), B)
    c = lambda u, v, o=.0: (lambda x, y: (lambda a: tor(a, y, .0125 + o + .003 * (1 - v ** 2)))(np.arctan2(x, _rz(y) * (1 - .35 * (x / _rx(y)) ** 2))))(np.sin(u * 2 * np.pi) * v * crest_r, crest_y + np.cos(u * 2 * np.pi) * v * crest_r)
    m = grid(surf(c, np.linspace(0, 1, 97), np.linspace(0, 1, 14)), 'mon_gold'); U, W = np.meshgrid(np.linspace(0, 1, 97), np.linspace(0, 1, 14), indexing='ij'); m['UV'] = np.stack([np.sin(U * 2 * np.pi) * W, -np.cos(U * 2 * np.pi) * W], -1).reshape(-1, 2) * .5 * .95 + .5; add(m, B)
    add(tube(surf(c, np.linspace(0, 1, 97), np.array([1.])).reshape(-1, 3), .0030, G, 10, closed=True, caps=False), B); add(studs(lambda u, v: c(u, v), (np.arange(24) + .5) / 24, 1.0, (0, 1.118, 0), G, .0022, .0045, 8), B)
    # breast and back plates
    hf = curve([1.236, 1.26, 1.30, 1.345, 1.385, 1.420], [94, 84, 63, 47, 41, 40]); hb = curve([1.236, 1.26, 1.30, 1.345, 1.385, 1.432], [87, 84, 72, 60, 54, 50])
    for front in (True, False):
        top = 1.418 if front else 1.430; h = hf if front else hb
        def g(u, v, o=0., y0=1.236, y1=top): y = y0 + (y1 - y0) * v; return tor((u - .5) * 2 * rad(h(y)) + (0 if front else np.pi), y, .0070 + .003 * (1 - v) + o)
        P = surf(g, np.linspace(0, 1, 81), np.linspace(0, 1, 44)); add(sheet(P, .0034, S, AX(1.2)), B); add(rim(P, .0032, 'lacquer_red'), B); add(tube(surf(lambda u, v: g(u, v, .0008), np.array([.035]), np.linspace(.06, .95, 50)).reshape(-1, 3), .0011, G, 6), B); add(tube(surf(lambda u, v: g(u, v, .0008), np.array([.965]), np.linspace(.06, .95, 50)).reshape(-1, 3), .0011, G, 6), B)
        def band(ya, yb, m, o=.0022, inset=.05, th=.002):
            f = lambda u, v: g(inset + (1 - 2 * inset) * u, v, o, ya, yb); Q = surf(f, np.linspace(0, 1, 61), np.linspace(0, 1, 6)); add(sheet(Q, th, m, AX(1.2)), B); return f
        f = band(1.385, 1.409, 'engraved_gold'); add(rim(surf(f, np.linspace(0, 1, 61), np.linspace(0, 1, 6)), .0011, G), B); add(studs(f, np.linspace(.04, .96, 9), .5, AX(1.2), 'steel', .0038, .0035, 14, 4, .3), B)
        for ya in (1.3655, 1.3530):                       # close-laced bands
            f = lambda u, v, ya=ya: g(.055 + .89 * u, v, .0015, ya, ya + .0135); n = 52 if front else 62; add(lace(f, (np.arange(n) + .5) / n, .5, AX(1.2), R, L=.0135, w=.0050, h=.0034), B)
        w = lambda u, v: g(.04 + .92 * u, v, .0030, 1.342, 1.350); add(rope(surf(w, np.linspace(0, 1, 90), np.array([.35])).reshape(-1, 3), .0036, R), B)
        for ya, m in ((1.315, 'x'), (1.296, '||'), (1.271, 'x'), (1.252, '||')):
            f = lambda u, v, ya=ya: g(.05 + .90 * u, v, .0, ya, ya + .01); add(lamerow(f, AX(1.2), 11 if ya > 1.29 else 15, [(m, .5)]), B)
        for ya in (1.3275, 1.2830): f = band(ya, ya + .0032, S, .0016, .02, .0022)
    # shoulder straps
    for g_ in (1,):
        p = spline([(.092, 1.402, .146), (.100, 1.436, .120), (.112, 1.470, .066), (.116, 1.480, .0), (.112, 1.470, -.066), (.100, 1.436, -.116), (.092, 1.408, -.140)], 60); t = frames(p)[0]; X = V3(1, -.20, 0) + 0 * p; X = unit(X - (X * t).sum(1, keepdims=True) * t); N = np.cross(t, X); N = np.where((N[:, 1:2] + N[:, 2:3] * np.sign(p[:, 2:3])) > 0, N, -N)
        s = np.linspace(-1, 1, 13); w = .030 + .004 * np.cos(np.linspace(-np.pi, np.pi, 60)); P = p[:, None] + X[:, None] * (s * w[:, None])[..., None] + N[:, None] * (.003 * (1 - s ** 2))[None, :, None]; add(both(sheet(P, .0036, S, (.1, 1.40, 0))), B); add(both(rim(P, .0024, 'lacquer_red')), B)
        Q = p[8:-8, None] + X[8:-8, None] * (s * w[8:-8, None] * .68)[..., None] + N[8:-8, None] * (.003 * (1 - s ** 2) + .0022)[None, :, None]; add(both(sheet(Q, .0014, 'engraved_silver', (.1, 1.40, 0))), B)
        add(both(ring(p[7] + N[7] * .006, N[7], .0085, .0018, G)), B); add(both(orient(rosette(.0095, G, 8, .004), p[20] + N[20] * .003, N[20])), B)
    # toggle cords holding the straps, and the leaf plates under them
    for y in (0, .013): add(both(rope(spline([(.080 + y, 1.418, .150), (.078 + y, 1.400, .1685), (.082 + y, 1.378, .1745), (.080 + y, 1.366, .172)], 30), .0040, R)), B)
    add(both(tube([V3(.066, 1.392, .172), V3(.084, 1.391, .1755), V3(.108, 1.389, .170)], [.0040, .0066, .0040], 'gold', 16)), B)
    # tasselled bows on the breast, the large one on the back
    P, X, Y, N = frame_at(lambda a, y: tor(a, y, .012), [rad(33)], [1.300], AX(1.2)); add(both(ring(P[0] + N[0] * .004 + V3(0, .012, 0), N[0], .0075, .0018, G)), B); add(both(orient(rosette(.0095, G, 8, .004), P[0] + V3(0, .022, 0), N[0])), B); add(both(bow(P[0] + N[0] * .006, N[0], .026, R, .0030, .066)), B)
    P, X, Y, N = frame_at(lambda a, y: tor(a, y, .014), [np.pi], [1.335], AX(1.2)); add(ring(P[0] + N[0] * .003 + V3(0, .02, 0), N[0], .013, .0026, G), B); add(bow(P[0] + N[0] * .008, N[0], .062, R, .0058, .17), B)
    # cloth collar and shoulders
    add(sheet(surf(lambda u, v: np.stack([np.sin(u * 2 * np.pi) * lerp(.105, .070, v ** .7), 1.432 + .052 * v + .010 * v * -np.cos(u * 2 * np.pi), np.cos(u * 2 * np.pi) * lerp(.092, .066, v ** .7) - .002], -1), np.linspace(0, 1, 65), np.linspace(0, 1, 12)), .003, 'brocade', AX(1.4), closed=True), 'bodyc')
    fold = lambda u, v: 1 + .035 * np.sin(u * 2 * np.pi * 7 + v * 5) * np.sin(np.pi * v)
    add(both(grid(surf(lambda u, v: SH + V3(-.030, -.006, 0) + np.stack([np.cos(v * np.pi) * .078, np.sin(v * np.pi) * np.cos(u * 2 * np.pi) * .066, np.sin(v * np.pi) * np.sin(u * 2 * np.pi) * .072], -1) * fold(u, v)[..., None], np.linspace(0, 1, 49), np.linspace(.02, .98, 24)), 'brocade')), 'bodyc')
    # waist ropes with a heavy knot
    w = np.linspace(0, 2 * np.pi, 160)
    for y, o, r, m in ((1.010, .0200, .0074, K), (.9965, .0225, .0078, K), (.9825, .0220, .0078, K), (.9705, .0190, .0070, K), (1.0215, .0165, .0042, 'cord_wine')): p = tor(w, y + .004 * np.sin(w * 2 + y * 90), o); p[-1] = p[0]; add(rope(p, r, m, closed=True), B)
    c = tor(rad(-20), 0.993, .034); n = unit(c * [1, 0, 1]); add(bow(c, n, .068, K, .0074, .20, False, spread=.8), B)
    for g in (1, -1): e = c + unit(np.cross((0, 1, 0), n)) * .30 * -g * .068 + V3(0, -.20, 0) + n * .068 * .06; add(tassel(e, .055, .0125, K, cap='cord_wine'), B)
def skirts():
    """seven hanging panels, each its own bone"""
    for i in range(7):
        a0 = i * 2 * np.pi / 7; B = f'kz{i}'; p0 = tor(a0, .972, .014); BONES[B] = p0; hw = rad(25.5)
        def g(u, v): t = v; a = a0 + (u - .5) * 2 * hw * (1 - .02 * t); return tor(a, np.full(np.shape(t), .966), .010 + .062 * t ** .9) * [1, 0, 1] + np.stack([0 * t, .966 - .335 * t + .004 * np.cos((u - .5) * 6), 0 * t], -1)
        for k in range(5):
            f = lambda u, v, k=k: (lambda t: g(u, t) + unit(g(u, t) * [1, 0, 1]) * (.0065 * v + .0012 * k * 0)[..., None])((k + v * 1.13) / 5.13); P = surf(f, np.linspace(0, 1, 31), np.linspace(0, 1, 10)); ax = (0, 1.3, 0); add(sheet(P, .0030, S, ax), B)
            add(rim(P, .0014, 'lacquer_red', 'open_top') if k < 4 else rim(P, .0026, 'lacquer_red', 'open_top'), B)
            add(lamerow(f, ax, 7, [('x', .40), ('||', .68)] if k < 4 else [('x', .26)]), B); 
            if k == 4: e = lambda u, v: f(.05 + .90 * u, .52 + .38 * v); add(sheet(surf(lambda u, v: e(u, v) + unit(e(u, v) * [1, 0, 1]) * .0014, np.linspace(0, 1, 31), np.linspace(0, 1, 6)), .0014, 'engraved_gold', ax), B); add(studs(f, np.linspace(.08, .92, 6), .42, ax, G, .0030, .003, 12, 3, .2), B)
        # lacing from the cuirass down to the panel
        h = lambda u, v: tor(a0 + (u - .5) * 2 * hw, .985 - .035 * v, .0100 + .002 * v); add(lace(h, (np.arange(14) + .5) / 14, .5, (0, 1, 0), R, L=.038, w=.0052, h=.003, gap=None), B)
def saya():
    """the long scabbard and the short sword through the belt"""
    B = 'saya'
    def sword(o, d, up, L, k, hilt):
        d = unit(np.asarray(d, float)); u = unit(np.asarray(up, float) - np.asarray(up, float) @ d * d); s = np.linspace(0, 1, 60); p = o + d * (s * L)[:, None] + u * (-.028 * k * 4 * s * (1 - s) * (L / .7))[:, None]
        add(tube(p, .0200 * k, S, 28, r2=.0118 * k, up=u), B)
        for a, b, m, e in ((0, .035, 'engraved_gold', .0013), (.16, .185, G, .0012), (.29, .305, G, .0012), (.93, 1., 'engraved_gold', .0014)): i = slice(int(a * 59), max(int(b * 59) + 1, int(a * 59) + 2)); add(tube(p[i], .0200 * k + e, m, 28, r2=.0118 * k + e, up=u), B)
        q = p[10] + np.cross(d, u) * .013 * k; w = np.linspace(0, 2 * np.pi * 4, 90); add(rope(p[13] + d * np.linspace(-.022, .022, 90)[:, None] + (u * (np.cos(w) * .0225 * k)[:, None] + np.cross(d, u) * (np.sin(w) * .0145 * k)[:, None]), .0036, R), B)
        if hilt: add(hilt_parts(lambda m: xform(m, np.stack([np.cross(u, d), u, d], 1), o - d * .004), k * .92, .15), B)
        return p, d, u
    p, d, u = sword(V3(.190, .995, .135), (.30, -.36, -.88), (0, 1, 0), .72, 1.0, False); add(bow(p[13] + np.cross(d, u) * .012 + V3(.01, -.012, 0), (1, 0, .1), .034, R, .0034, .12), B)
    sword(V3(.120, 1.030, .172), (.62, -.20, -.70), (0, 1, 0), .40, .80, True)

# ============================================================ ARMS (left)
def cyl(c, r, rz=None): return lambda a, y, o=0.: np.stack([c[0] + np.sin(a) * (r(y) + o), np.broadcast_to(y, np.shape(a)) + 0., c[2] + np.cos(a) * ((rz or r)(y) + o)], -1)
def arm():
    B = 'arm'; ax = (SH[0], 1.25, SH[2]); r = curve([1.08, 1.12, 1.18, 1.26, 1.34, 1.42, 1.45], [.046, .055, .060, .062, .065, .064, .046]); c = cyl(SH, r); fold = lambda a, y: .0028 * np.sin(a * 5 + y * 60) + .0022 * np.sin(a * 9 - y * 95)
    add(grid(surf(lambda u, v: (lambda a, y: c(a, y, fold(a, y) * smooth(1.1, 1.16, y)))(u * 2 * np.pi, 1.085 + .365 * v), np.linspace(0, 1, 73), np.linspace(0, 1, 64)), 'brocade'), 'armc')
    f = lambda u, v: c(rad(-75) + u * rad(250), 1.135 + .15 * v, .005); add(mail(f, 42, 24, ax), B)
    # plates riveted into the mail
    for j, y in enumerate((1.150, 1.186, 1.222)):
        for a in np.radians([-30, 15, 60, 105, 150]):
            g = lambda u, v: c(a + (u - .5) * .52, y + (v - .5) * .028, .0095 + .0025 * (1 - (2 * u - 1) ** 2)); add(sheet(surf(g, np.linspace(0, 1, 9), np.linspace(0, 1, 7)), .002, S, ax), B); add(studs(g, [.12, .88], .5, ax, G, .0016, .0014, 8), B)
    for y in (1.128, 1.292): w = np.linspace(0, 2 * np.pi, 80); p = c(w, y, .0075); p[-1] = p[0]; add(rope(p, .0048, 'cord_wine' if y < 1.2 else R, closed=True), B)
def shoulder():
    B = 'sode'; cx, cz = SH[0] - .020, SH[2]; ax = (cx, 1.3, cz)
    base = lambda u, v, o=0.: (lambda a, r: np.stack([cx + np.cos(a) * r, 1.462 - .285 * v + 0 * a, cz + np.sin(a) * r * 1.06], -1))((u - .5) * rad(136), .096 + .010 * np.sin(np.pi * v) + .024 * v + o)
    N = 7
    for k in range(N):
        f = lambda u, v, k=k: base(u, (k + v * 1.16) / (N + .16), .0065 * v); P = surf(f, np.linspace(0, 1, 49), np.linspace(0, 1, 9)); add(sheet(P, .0030, S, ax), B); add(rim(P, .0014 if k < N - 1 else .0024, 'lacquer_red', 'open_top'), B)
        add(lamerow(f, ax, 10, [('x', .38), ('||', .70)] if k < N - 1 else [('#', .28)]), B)
        if k == N - 1: e = lambda u, v: f(.04 + .92 * u, .42 + .46 * v); add(sheet(surf(lambda u, v: base(.04 + .92 * u, (N - 1 + (.42 + .46 * v) * 1.16) / (N + .16), .0065 * (.42 + .46 * v) + .0014), np.linspace(0, 1, 49), np.linspace(0, 1, 6)), .0014, 'engraved_gold', ax), B); add(studs(f, np.linspace(.06, .94, 9), .65, ax, 'steel', .0030, .0032, 12, 3, .25), B)
    # crown plate, rolling over the shoulder
    def crown(u, v): a = (u - .5) * rad(146); t = v * rad(84); r = .1025; return np.stack([cx + np.cos(a) * (r - .078 * (1 - np.cos(t))), 1.458 + .046 * np.sin(t) + .010 * np.sin(t) * np.cos(a * 1.2) + 0 * a, cz + np.sin(a) * (r - .030 * (1 - np.cos(t))) * 1.07], -1)
    P = surf(crown, np.linspace(0, 1, 57), np.linspace(0, 1, 15)); add(sheet(P, .0034, S, (cx - .05, 1.38, cz)), B); add(rim(P, .0026, 'lacquer_red'), B)
    e = lambda u, v: crown(.06 + .88 * u, .16 + .66 * v); q = surf(e, np.linspace(0, 1, 57), np.linspace(0, 1, 10)); n = grid_normals(q); n = n if ((q - V3(cx - .05, 1.38, cz)) * n).sum() > 0 else -n; add(sheet(q + n * .0014, .0014, 'engraved_silver', (cx - .05, 1.38, cz)), B); add(studs(crown, np.linspace(.05, .95, 11), .08, (cx, 1.4, cz), G, .0026, .0028, 10), B)
    # cords: rings on the crown, a plait along it with loose bows front and back
    for a, s in ((.16, 1), (.84, -1)):
        P0, X, Y, N0 = frame_at(crown, [a], [.62], (cx - .05, 1.38, cz)); add(ring(P0[0] + N0[0] * .005, N0[0], .0075, .0017, G), B); add(orient(rosette(.0090, G, 8, .0035), P0[0], N0[0]), B)
        f0 = frame_at(lambda u, v: base(u, v, .012), [a], [.20], ax); add(bow(f0[0][0] + f0[3][0] * .004, f0[3][0], .028, R, .0032, .092), B); add(rope(spline([P0[0] + N0[0] * .008, P0[0] * .5 + f0[0][0] * .5 + f0[3][0] * .012 + V3(0, .006, 0), f0[0][0] + f0[3][0] * .006], 30), .0034, R), B)
    for g in (-.018, .018): add(rope(spline([V3(.118, 1.489, g * .8 - .01), V3(.150, 1.503, g - .01), V3(cx - .004, 1.508, g * 1.3 - .01), V3(cx + .050, 1.500, g * 1.6 - .01)], 30), .0046, R), B)
    a = np.linspace(.16, .84, 60); p = crown(a, np.full(60, .62)) + V3(0, .0075, 0) + unit(crown(a, np.full(60, .62)) - V3(cx, 1.42, cz)) * .004; add(plait(p, .0062, R, (0, 1, 0)), B)
def forearm():
    B = 'fore'; ax = (EL[0], 1.0, EL[2]); r = curve([.862, .885, .92, .98, 1.05, 1.10, 1.135, 1.165], [.034, .034, .037, .043, .049, .052, .053, .040]); c = cyl(EL, r)
    add(grid(surf(lambda u, v: (lambda a, y: c(a, y, .0016 * np.sin(a * 6 + y * 80)))(u * 2 * np.pi, .862 + .305 * v), np.linspace(0, 1, 61), np.linspace(0, 1, 48)), 'brocade'), 'forec')
    f = lambda u, v: c(u * 2 * np.pi, .905 + .195 * v, .0035); add(mail(f, 46, 31, ax), B)
    for j, a in enumerate(np.radians([-28, 8, 44, 80, 116, 152, 188])):
        g = lambda u, v, o=0.: (lambda y: c(a + (u - .5) * 2 * .0118 / r(y) * (1 - .25 * np.abs(2 * v - 1) ** 6), y, .0075 + o + .0032 * (1 - np.abs(2 * u - 1) ** 1.6)))(.898 + .190 * v); P = surf(g, np.linspace(0, 1, 13), np.linspace(0, 1, 26)); add(sheet(P, .0024, S if j % 2 == 0 else 'gunmetal', ax), B); add(rim(P, .0009, 'lacquer_red'), B)
        add(studs(g, .5, [.05, .95], ax, G, .0026, .0024, 10), B); add(cross(g, [.5], [.30], ax, R, L=.009, w=.003), B); add(cross(g, [.5], [.70], ax, R, L=.009, w=.003), B)
    # elbow cop
    P0, _, _, N0 = frame_at(lambda a, y: c(a, y, .004), [np.pi], [1.118], ax); add(orient([revolve([(.036, -.006), (.0365, .000), (.034, .006), (.028, .012), (.018, .0165), (.0, .018)], S, 96, 'y', lambda w, y: 1 + .035 * np.abs(np.cos(w * 8)) * (y < .016))] + [xform(torus(.0365, .0016, 'lacquer_red', 64, 8), np.array([[1, 0, 0], [0, 0, 1], [0, -1, 0]]))] + [xform(k, t=(0, .0165, 0)) for k in rosette(.0095, G, 8, .003)], P0[0], N0[0]), B)
    # cuff, ties
    f = lambda u, v: c(u * 2 * np.pi, .872 + .026 * v, .0055 + .002 * (1 - v)); add(sheet(surf(f, np.linspace(0, 1, 65), np.linspace(0, 1, 7)), .0026, S, ax, closed=True), B); add(studs(f, (np.arange(12) + .5) / 12, .5, ax, G, .0024, .0024), B)
    for y, m in ((1.066, 'cord_wine'), (1.075, 'cord_wine'), (.930, 'cord_wine'), (.9385, 'cord_wine')): w = np.linspace(0, 2 * np.pi, 70); p = c(w, y + .003 * np.sin(w), .0145); p[-1] = p[0]; add(rope(p, .0045, m, closed=True), B)
    P0, _, _, N0 = frame_at(lambda a, y: c(a, y, .020), [rad(62)], [1.070], ax); add(bow(P0[0], N0[0], .024, 'cord_wine', .0036, .055, False), B)
GRIP = V3(-.030, -.083, .002)      # centre of the fist, from the wrist
FZ, FS = (.0315, .0105, -.0105, -.0300), (1.0, 1.05, 1.0, .88)      # the fingers' places along the hilt, and their lengths
OPEN = False        # the second mesh: an empty hand, fingers a little bent, the small one most
def loose(i):
    a = (.10, .16, .24, .34)[i]; q = [np.array([.0025, -.082])]
    for l, k in zip((.034, .027, .021, .012), (0, .30, .36, .22)): a = a + k * (1 + .12 * i); q.append(q[-1] + l * FS[i] * np.array([-np.sin(a), -np.cos(a)]))
    return np.array(q)
def finger(i): s = FS[i]; return loose(i) if OPEN else np.array([(.0025, -.082), (-.0155, -.1105 * s), (-.0440, -.1065 * s), (-.0540, -.0790), (-.0430, -.0610)])
THUMB = np.array([(-.014, -.022, .026), (-.030, -.041, .0455), (-.0530, -.0600, .0450), (-.0660, -.0800, .0310), (-.0655, -.0920, .0220)])
SLACK = np.array([(-.014, -.022, .026), (-.026, -.042, .0440), (-.0370, -.0680, .0500), (-.0440, -.0890, .0480), (-.0480, -.0995, .0455)])
def thumb(): return SLACK if OPEN else THUMB
def outward(a, b, zz):
    """away from the palm, for the stretch a-b of a finger"""
    d = b - a; return unit(V3(-d[1], d[0], 0)) if OPEN else (a + b) / 2 - V3(GRIP[0], GRIP[1], zz)
def two_hands(make):
    """runs make() for the fist and again for the empty hand, whose parts are the bones open and openc"""
    global OPEN
    make(); n0 = len(PARTS); OPEN = True; make(); OPEN = False
    for m in PARTS[n0:]: m['bone'] = m['bone'].replace('hand', 'open')
def fist_mesh(mat):
    """a gloved fist closed round a hilt: heel and ball of the thumb fill the palm, a thick wrist fills the cuff however it bends"""
    C = WR
    def f(X, Y, Z):
        x, y, z = X - C[0], Y - C[1], Z - C[2]; cap = lambda a, b, r, q: sd_capsule(x, y, z, a, b, r, q)
        d = sd_box(x, y, z, (-.003, -.050, .001), (.0165, .036, .0395), .015)
        d = smin(d, np.linalg.norm(np.stack([x / .034, (y - .004) / .040, z / .0385]), axis=0) * .0355 - .0355, .012)       # the wrist, a ball
        d = smin(d, cap((0, .045, 0), (0, .0, 0), .0350, .0345), .010)
        d = smin(d, cap((-.010, -.012, .017), (-.026, -.046, .031), .0200, .0165), .010); d = smin(d, cap((-.010, -.012, -.016), (-.020, -.056, -.024), .0190, .0150), .010); d = smin(d, cap((-.014, -.046, -.020), (-.014, -.046, .022), .0140, .0140), .010)
        d = smin(d, cap((-.002, -.058, .034), (-.028, -.045, .043), .0120, .0115), .008)       # the web between thumb and forefinger
        for i, zz in enumerate(FZ): q = finger(i); d = smin(d, sd_chain(x, y, z, [(a, b, zz) for a, b in q], np.array([.0122, .0112, .0106, .0100, .0092]) * (1 if i < 3 else .92), .003), .0028)
        d = smin(d, sd_chain(x, y, z, [tuple(t) for t in thumb()], [.0170, .0140, .0120, .0112, .0095], .005), .004)
        for y0 in (-.004, .010): d = d + .0010 * np.exp(-((y - y0 - .12 * x) / .0022) ** 2)       # folds of the leather over the joint
        return d if OPEN else np.maximum(d, -cap((GRIP[0], GRIP[1], -.1), (GRIP[0], GRIP[1], .1), .0135, .0135))
    return sdf_mesh(f, C + V3(-.092, -.195 if OPEN else -.140, -.054), C + V3(.042, .044, .072), .0014, mat)
def lame(P0, P1, N, r, a0=1.75, flare=.0016, n=17):
    """a short gutter of steel over one stretch of a finger: from P0 to P1, N away from the palm"""
    P0, P1, N = V3(*P0), V3(*P1), V3(*N); T = unit(P1 - P0); N = unit(N - T * (N @ T)); B = np.cross(T, N)
    return surf(lambda u, v: (lambda a: P0 + np.multiply.outer(v, P1 - P0) + (np.multiply.outer(np.cos(a), N) + np.multiply.outer(np.sin(a), B)) * (r + flare * v)[..., None])((u * 2 - 1) * a0), np.linspace(0, 1, n), np.linspace(0, 1, 5))
def gauntlet(plate, dark, rim_, stud_, tip, glove, engrave=None, bone='hand'):
    """steel over the fist from every side: a cuff ring, lames on the back, a knuckle bar, two lames for each joint of each finger, four on the thumb"""
    C = WR; ax = C + V3(-.020, -.05, 0); add(fist_mesh(glove), 'handc')
    def put(P, c, mat, r=.0011, th=.0016):
        add(sheet(P, th, mat, tuple(c)), bone); e = P[:, -1]; add(tube(e, r, rim_, 7), bone)
    # back of the hand: overlapping lames that wrap round both edges
    X = lambda a, y, o: C + np.stack([-.0035 + (.0265 + o + .0030 * np.sin(np.pi * np.clip((-y - .0) / .09, 0, 1))) * np.sign(np.cos(a)) * np.abs(np.cos(a)) ** .75, y + 0 * a, .001 + (.0440 + o) * np.sin(a)], -1)
    for k, (y0, y1) in enumerate(((.004, -.026), (-.020, -.048), (-.042, -.074))):
        P = surf(lambda u, v: (lambda a: X(a, y0 + (y1 - y0) * v - .006 * np.cos(a) ** 2 * v, .0052 - .0011 * k + .0014 * v))((u * 2 - 1) * (1.72 - .10 * k)), np.linspace(0, 1, 49), np.linspace(0, 1, 9)); put(P, ax, dark if k == 1 else plate, .0014, .0020)
        for s in (1, -1): p = X(np.array([1.12 * s]), np.array([y0 + (y1 - y0) * .55]), .0062 - .0011 * k)[0]; add(orient(dome(.0026, .0022, 12, 4), p, unit(p - (C + V3(-.004, p[1] - C[1], 0)))), bone, stud_)
    if engrave:
        e = lambda u, v: X((u * 2 - 1) * .62, -.026 - .040 * v, .0068); engrave(e, ax)
    # the cuff ring, closed all round, flaring over the hand
    w = np.linspace(0, 2 * np.pi, 73); R = lambda w, y, o: C + np.stack([np.sin(w) * (.0385 + o), y + 0 * w, np.cos(w) * (.0425 + o)], -1)
    for y0, y1, o, m in ((.022, .004, .0, dark), (.008, -.012, .0014, plate)):
        P = surf(lambda u, v: R(u * 2 * np.pi, y0 + (y1 - y0) * v, o + .0026 * v), np.linspace(0, 1, 73), np.linspace(0, 1, 5)); add(sheet(P, .0018, m, (C[0], C[1], C[2]), closed=True), bone); q = P[:, -1].copy(); q[-1] = q[0]; add(tube(q, .0014, rim_, 8, closed=True, caps=False), bone)
    # knuckles: one bar with a low swell over each finger
    def bar(u, v): z = (u - .5) * .086 + .0008; b = sum(np.exp(-((z - zz) / .0068) ** 2) for zz in FZ); a = -.15 + 1.25 * v; r_ = .0168 + .0042 * b * np.sin(np.pi * np.clip(v * .9 + .1, 0, 1)); return C + np.stack([.0015 + np.cos(a) * r_, -.0815 - np.sin(a) * r_, z], -1)
    put(surf(bar, np.linspace(0, 1, 57), np.linspace(0, 1, 11)), C + V3(-.03, -.083, 0), plate, .0013, .0018)
    G0 = V3(GRIP[0], GRIP[1], 0)
    for i, zz in enumerate(FZ):
        q = finger(i); sm_ = 1 if i < 3 else .92
        for j, r in ((0, .0126), (1, .0120), (2, .0114)):
            a, b = V3(*q[j], zz), V3(*q[j + 1], zz); L = b - a; t0 = .45 if j == 0 else .04
            for m, (s0, s1) in enumerate(((t0, (t0 + 1) / 2 + .06), ((t0 + 1) / 2 - .02, 1.02 if j < 2 else .92))):
                c = (a + b) / 2; n = outward(a, b, zz); put(lame(C + a + L * s0, C + a + L * s1, n, r * sm_ - .0006 * m, 1.30, .0012, 13), C + c - unit(n) * .02, dark if (m + j) % 2 else plate, .0007, .0011)
        o = 3 if OPEN else 2; a, b = V3(*q[o], zz), V3(*q[o + 1], zz); a = a + (b - a) * (.1 if OPEN else .86); n = unit(outward(a, b, zz)) if OPEN else unit(a - V3(GRIP[0], GRIP[1], zz)); T = unit(b - a); t = np.linspace(0, 1, 9); add(tube(C + a + T * .0135 * t[:, None] + n * (.0018 - .0050 * t ** 2)[:, None], (.0112 * sm_) * np.sqrt(np.clip(1 - (t * .97) ** 3, 0, 1)) + .0004, tip, 14), bone)
    for j, r in ((0, .0165), (1, .0142), (2, .0127), (3, .0117)):
        a, b = thumb()[j], thumb()[j + 1]; L = b - a; c = (a + b) / 2; n = V3(-.45, .25, 1.) if OPEN or not j else c - V3(-.024, -.080, .010)
        put(lame(C + a + L * (.25 if j == 0 else -.04), C + a + L * 1.04, n, r, 1.45, .0014, 17), C + c - unit(n) * .02, dark if j % 2 else plate, .0009, .0013)
    a, b = thumb()[3], thumb()[4]; T = unit(b - a); t = np.linspace(0, 1, 9); add(tube(C + a + (b - a) * .75 + T * .0130 * t[:, None], .0112 * np.sqrt(np.clip(1 - (t * .97) ** 3, 0, 1)) + .0004, tip, 14), bone)
def hand():
    """tekko: lacquered lames edged in red, an engraved silver plate on the back"""
    def plate(e, ax): add(sheet(surf(e, np.linspace(0, 1, 25), np.linspace(0, 1, 13)), .0014, 'engraved_silver', ax), 'hand'); add(rim(surf(lambda u, v: e(u, v), np.linspace(0, 1, 25), np.linspace(0, 1, 13)), .0010, G), 'hand')
    two_hands(lambda: gauntlet(S, 'gunmetal', 'lacquer_red', G, 'gunmetal', 'leather', plate))

# ============================================================ LEGS (left)
def leg():
    B = 'leg'; ax = (HI[0], .7, 0); r = curve([.44, .48, .53, .62, .75, .88, .96, .99], [.050, .074, .088, .098, .104, .104, .092, .066]); c = cyl(HI, r); fo = lambda a, y: (.0050 * np.sin(a * 4 + np.sin(y * 17) * 1.2) + .0032 * np.sin(a * 9 + y * 21)) * smooth(.97, .85, y) + .0045 * np.sin(y * 85 + a * 2) * (1 - smooth(.50, .62, y))
    add(grid(surf(lambda u, v: (lambda a, y: c(a, y, fo(a, y)))(u * 2 * np.pi, .445 + .54 * v), np.linspace(0, 1, 97), np.linspace(0, 1, 90)), 'brocade'), 'legc')
    # thigh guard: a mail apron with rows of small plates
    A0, A1 = rad(-52), rad(96); f = lambda u, v, o=0.: c(A0 + (A1 - A0) * u, .775 - .235 * v, .013 + o + .004 * v); P = surf(f, np.linspace(0, 1, 49), np.linspace(0, 1, 40)); add(sheet(P, .0030, 'cloth_black', ax), B); add(rim(P, .0034, 'cord_wine'), B); add(mail(lambda u, v: f(.03 + .94 * u, .03 + .94 * v), 40, 34, ax), B)
    for j in range(5):
        for i in range(7):
            u0, v0 = (i + .5) / 7, .115 + j * .19; g = lambda u, v: f(u0 + (u - .5) * .118, v0 + (v - .5) * .148, .0055 + .0022 * (1 - (2 * u - 1) ** 2)); add(sheet(surf(g, np.linspace(0, 1, 9), np.linspace(0, 1, 8)), .0022, S, ax), B)
            add(cross(g, [.5], .5, ax, R, L=.0115, w=.0038), B); add(studs(g, [.14, .86, .14, .86], [.12, .12, .88, .88], ax, G, .0017, .0016, 8), B)
def shin():
    B = 'shin'; ax = (KN[0], .3, 0); r = curve([.085, .11, .16, .25, .33, .40, .47, .53, .56], [.046, .043, .043, .053, .059, .057, .060, .066, .048]); c = cyl(KN, r); fo = lambda a, y: .0042 * np.sin(y * 105 + a * 2) * smooth(.40, .48, y) + .0014 * np.sin(a * 7 + y * 40)
    add(grid(surf(lambda u, v: (lambda a, y: c(a, y, fo(a, y)))(u * 2 * np.pi, .085 + .475 * v), np.linspace(0, 1, 73), np.linspace(0, 1, 70)), 'cloth_black'), 'shinc')
    f = lambda u, v: c(rad(-118) + u * rad(236), .125 + .275 * v, .0045); add(mail(f, 34, 42, ax), B)
    for j, d in enumerate((-96, -64, -32, 0, 32, 64, 96)):
        a = rad(d); wd = .0150 if d == 0 else .0128
        g = lambda u, v: (lambda y: c(a + (u - .5) * 2 * wd / r(y) * (1 - .22 * np.abs(2 * v - 1) ** 6), y, .0085 + (.0048 if d == 0 else .0034) * (1 - np.abs(2 * u - 1) ** (1.1 if d == 0 else 1.6))))(.118 + (.285 if abs(d) < 90 else .245) * v); P = surf(g, np.linspace(0, 1, 13), np.linspace(0, 1, 34)); add(sheet(P, .0026, S, ax), B); add(rim(P, .0010, 'lacquer_red'), B)
        add(studs(g, .5, [.04, .22, .78, .96], ax, G, .0027, .0026, 10), B); add(cross(g, [.5], [.38], ax, R, L=.0105, w=.0034), B); add(cross(g, [.5], [.62], ax, R, L=.0105, w=.0034), B)
    # knee plate
    def knee(u, v): a = (u - .5) * rad(168); y = .398 + (.158 - .052 * np.abs(2 * u - 1) ** 2.2) * v; q = .0125 + .013 * np.sin(np.pi * np.clip(v * 1.05, 0, 1)) + .004 * v; return np.stack([KN[0] + np.sin(a) * (.058 + q), y, np.cos(a) * (.058 + q * 1.15) + .002], -1)
    P = surf(knee, np.linspace(0, 1, 49), np.linspace(0, 1, 26)); add(sheet(P, .0032, S, ax), B); add(rim(P, .0026, 'lacquer_red'), B); e = lambda u, v: knee(.25 + .50 * u, .20 + .58 * v); q = surf(e, np.linspace(0, 1, 33), np.linspace(0, 1, 18)); add(rim(q + unit(q * [1, 0, 1] - V3(KN[0], 0, 0)) * .0016, .0014, G), B); add(sheet(q + unit(q * [1, 0, 1] - V3(KN[0], 0, 0)) * .0016, .0016, 'engraved_silver', ax), B)
    P0, _, _, N0 = frame_at(knee, [.5], [.50], ax); add(orient(rosette(.0135, G, 16, .0050), P0[0] + N0[0] * .0015, N0[0]), B); add(studs(knee, np.linspace(.06, .94, 9), .07, ax, G, .0026, .0026), B)
    for y in (.345, .3555, .150, .1605): w = np.linspace(0, 2 * np.pi, 80); p = c(w, y + .002 * np.sin(w * 2), .0165); p[-1] = p[0]; add(rope(p, .0050, R, closed=True), B)
    for y in (.350, .155): P0, _, _, N0 = frame_at(lambda a, yy: c(a, yy, .023), [rad(50)], [y], ax); add(bow(P0[0], N0[0], .028, R, .0040, .060), B)
def foot():
    B = 'foot'; x0 = AN[0]
    def shoe(X, Y, Z):
        x = X - x0; d = smin(sd_capsule(x, Y, Z, (0, .16, -.012), (0, .085, -.010), .042, .043), sd_ellipsoid(x, Y, Z, (0, .050, -.028), (.040, .052, .050)), .02); d = smin(d, sd_chain(x, Y, Z, [(0, .075, .012), (.002, .052, .070), (.004, .036, .125)], [.040, .036, .028]), .022); d = smin(d, sd_ellipsoid(x, Y, Z, (.004, .032, .135), (.044, .026, .040)), .015)
        split = np.maximum(np.abs(x + .016) - .0016, .118 - Z); d = smax(d, -split, .004); d = smax(d, Y - .165, .002); return smax(d, .013 - Y, .003)
    add(sdf_mesh(shoe, (x0 - .055, .008, -.085), (x0 + .058, .170, .185), .0018, 'leather'), 'footc'); ax = (x0, .02, .03)
    out = spline([(.0, 0, .184), (.030, 0, .172), (.049, 0, .130), (.045, 0, .060), (.036, 0, 0), (.036, 0, -.050), (.018, 0, -.080), (-.012, 0, -.080), (-.034, 0, -.052), (-.036, 0, .0), (-.040, 0, .060), (-.046, 0, .120), (-.034, 0, .168)], 90, closed=True) + V3(x0 + .002, 0, .0)
    c = out[:-1].mean(0); s = np.linspace(0, 1, 8); P = c + (out[:, None] - c) * s[None, :, None] + V3(0, .0125, 0); m = grid(P, 'straw'); add(m, 'footc'); add(xform(m, t=(0, -.0125, 0)), 'footc'); add(rope(out + V3(0, .0068, 0), .0068, 'straw', closed=True, pitch=.022), 'footc')
    # overlapping toe-to-ankle lames
    for k in range(6):
        z = .150 - .026 * k; top = np.interp(z, [.0, .02, .07, .125, .16], [.121, .114, .0895, .0655, .055]); w = np.interp(z, [0, .07, .13, .16], [.044, .042, .047, .040])
        g = lambda u, v: (lambda a, zz, h: np.stack([x0 + .003 + np.sin(a) * (w + .0055), .020 + np.cos(a) * (h - .020 + .006), zz + 0 * a], -1))((u - .5) * rad(172), z - .0175 + .035 * v, top + (.5 - v) * .013); P = surf(g, np.linspace(0, 1, 33), np.linspace(0, 1, 7)); add(sheet(P, .0026, S, ax), B); add(rim(P, .0011, 'lacquer_red', 'v1'), B); add(studs(g, [.08, .92], .5, ax, G, .0026, .0024), B); add(cross(g, [.36, .5, .64], .45, ax, R, L=.010, w=.0034), B)
    for g in (1,): add(rope(spline([(x0 - .012, .066, .118), (x0 + .020, .092, .080), (x0 + .049, .060, .030), (x0 + .044, .020, .010)], 50), .0042, 'straw'), 'footc'); add(rope(spline([(x0 - .012, .066, .118), (x0 - .032, .088, .078), (x0 - .043, .056, .030), (x0 - .038, .020, .010)], 50), .0042, 'straw'), 'footc')
    w = np.linspace(0, 2 * np.pi, 70); p = np.stack([x0 + np.sin(w) * .0475, .125 + .010 * np.cos(w), -.011 + np.cos(w) * .050], 1); p[-1] = p[0]; add(rope(p, .0046, 'straw', closed=True), 'footc')

# ============================================================ KATANA: origin in the middle of the right hand's grip, blade along +z, edge down
def hilt_parts(T, k=1., L=.25):
    """guard at z=0, hilt running back along -z"""
    out = []; z = np.linspace(0, -L, 40); w = lambda t: (.0148 - .0018 * np.sin(np.pi * t)) * k; t = np.linspace(0, 1, 40); p = np.stack([0 * z, .003 * np.sin(np.pi * t) * k, z], 1)
    out.append(tube(p, w(t) * .96, 'rayskin', 24, r2=w(t) * .70, up=(0, 1, 0)))
    n = max(int(L / .0165), 4); q = lambda a, s: np.stack([np.sin(a) * (w(s) * .70 + .0012), np.cos(a) * (w(s) + .0010) + .003 * np.sin(np.pi * s) * k, -s * L], -1)
    for g in (1, -1):
        for ph in (0, np.pi):
            s = np.linspace(.03, .97, n * 22); a = g * s * L / .0165 * np.pi / 2 * 1. + ph; c = q(a, s); nr = unit(np.stack([np.sin(a) * 1.3, np.cos(a), 0 * a], -1)); c = c + nr * (.0010 * np.cos(2 * a + (0 if g > 0 else np.pi)))[:, None]; out.append(tube(c, .0014, K, 8, r2=.0050 * k, up=nr))
    out.append(xform(revolve([(1.10, 0), (1.12, -.004), (1.06, -.011), (.99, -.013)], 'engraved_gold', 40, 'z'), np.diag([w(0) * .74, w(0), 1.]))); out.append(xform(revolve([(0, .010), (.55, .0095), (.95, .005), (1.10, -.002), (1.10, -.012)], 'engraved_gold', 40, 'z'), np.diag([w(1) * .76, w(1) * 1.02, -1.]), (0, 0, -L)))
    a = np.linspace(0, 2 * np.pi, 97); rr = .0385 * k * (1 + .035 * np.abs(np.cos(2 * a)) ** .6); s = np.array([.42, .5, .62, .76, .88, .94, .98, 1.]); hh = np.array([.0022, .0024, .0022, .0020, .0022, .0032, .0034, .0024]) * k; f = np.stack([np.sin(a)[:, None] * rr[:, None] * s * .94, np.cos(a)[:, None] * rr[:, None] * s, 0 * a[:, None] + hh], -1); tm = grid(f, 'engraved_silver')
    out += [xform(tm, t=(0, 0, .002)), xform(tm, np.diag([1, 1, -1.]), (0, 0, .002)), tube(np.stack([np.sin(a) * rr * .94, np.cos(a) * rr, 0 * a + .002], 1), .0036 * k, G, 12, closed=True, caps=False)]
    for zz, sc in ((.0050 * k, 1.), (-.001, 1.05)): out.append(xform(revolve([(1.5, -.0007), (1.52, .0002), (1.45, .0010), (.6, .0010)], G, 48, 'z', lambda a_, y: 1 + .03 * np.cos(a_ * 24)), np.diag([.0098 * k * sc, .0150 * k * sc, 1.]), (0, 0, zz)))
    return [T(m) for m in out]
def katana():
    B = 'katana'; g0 = V3(0, 0, .058); add(hilt_parts(lambda m: xform(m, t=g0)), B); L = .745; s = np.linspace(0, 1, 220); so = lambda z: .0205 * 4 * (z * (1 - z)) * -1 + .010 * z
    # cross-section from the edge over the shinogi to the back
    z = s * L; back = .0148 - .0040 * s; tip = 1 - smooth(.945, 1., s) ** 1.6; edge = -(.0150 - .0032 * s) ; yb = back + so(s); ye = edge + so(s); ye = np.where(s > .945, ye + (yb - ye) * ((s - .945) / .055) ** 1.9, ye); sh = ye + (yb - ye) * .66; th = (.0036 - .0012 * s) * np.clip((1 - s) / .035, .02, 1) ** .7
    for sg in (1, -1):
        prof = [(ye, 0 * s), ((ye * .5 + sh * .5), th * .60), (sh, th), (yb * .9 + sh * .1, th * .80), (yb, th * .55), (yb + .0009, 0 * s)]; vt = [0, .33, .62, .93, .97, 1.]
        rows = [np.stack([x * sg, y, z + .012 + .058], -1) for y, x in prof]; out = []
        for i in range(5):       # separate strips keep the ridge lines crisp
            P = np.stack([rows[i], rows[i] * .5 + rows[i + 1] * .5, rows[i + 1]], 1) + (np.arange(3) - 1)[None, :, None] * 2.2e-5 * 0; uv = np.stack([np.repeat(s[:, None], 3, 1) * .999, np.stack([np.full(220, vt[i]), np.full(220, (vt[i] + vt[i + 1]) / 2), np.full(220, vt[i + 1])], 1) * .996 + .002], -1); m = grid(P, 'blade', uv); m['flat_seams'] = True; add(m, B)
    a = np.linspace(0, 2 * np.pi, 41); add(tube(np.array([[0, .0002, .0585], [0, .0002, .074], [0, -.0002, .088]]), [.0168, .0166, .0158], G, 32, r2=[.0050, .0048, .0042], up=(0, 1, 0)), B)

def build():
    helmet(); ox_horns(); mask(); cuirass(); skirts(); saya(); arm(); shoulder(); forearm(); hand(); leg(); shin(); foot(); katana()
    return PARTS, BONES
if __name__ == '__main__':
    import pickle, time; t = time.time(); parts, bones = build(); tot = {}
    for m in parts: tot[m['bone']] = tot.get(m['bone'], 0) + len(m['F'])
    print({k: v for k, v in tot.items()}, 'quads', sum(tot.values()), f'{time.time() - t:.0f}s'); bad = [m['mat'] for m in parts if not np.isfinite(m['V']).all()]; print('NaN in', bad)
    merged = {}
    for m in parts: merged.setdefault((m['bone'], m['mat']), []).append(m)
    out = []
    for (b, mat), ms in merged.items():
        N = np.concatenate([normals(m) for m in ms]); j = join(ms); out.append(dict(bone=b, mat=mat, V=j['V'].astype(np.float32), F=j['F'].astype(np.int32), UV=j['UV'].astype(np.float32), N=N.astype(np.float32)))
    pickle.dump(dict(parts=out, bones={k: list(map(float, v)) for k, v in bones.items()}), open(sys.argv[1], 'wb'))
