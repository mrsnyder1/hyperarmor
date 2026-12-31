"""The quartz knight: thick bevelled plates of clear, clouded rock crystal over mail and leather, crystal points growing out of shoulder, forearms and legs, gold chains, a tabard of smoky glass, a notched dark sword with a bronze hilt. usage: quartz.py out.pkl
Same joints and space as the other suits, whose surfaces and cutting tools it borrows."""
import sys, numpy as np
from armorlib import *
import armorlib, samurai as sm, knight as kn, black as bk
from samurai import SH, EL, WR, HI, KN, AN, tor, cyl, orient
from knight import tk, hip, PANELS
Q, QC, QD, QR, G, GR, BZ, L, LP, ML, U, ST, STD = 'quartz', 'quartzclear', 'quartzsmoke', 'quartzrim', 'oldgold', 'agold', 'qbronze', 'strap', 'paleleather', 'greymail', 'void', 'glassteel', 'glassteel_dark'; rad = np.radians; pi = np.pi
BONES = {k: v for k, v in kn.BONES.items() if k != 'greatsword'}; BONES.update(qsword=V3(0, 0, 0), sodex=SH, tabard=V3(0, .93, .15))
ls = lambda n: np.linspace(0, 1, n); shift = bk.shift; qa = lambda a: np.abs((a + pi) % (2 * pi) - pi); mir = lambda q: [(-x, y) for x, y in q[::-1]]

# ============================================================ tools
def ribbon(rows, N, mat, bone, closed=True):
    """strips between neighbouring rows of points, each flat across and smooth along, turned the way N says for the widest one"""
    k = int(np.argmax([np.linalg.norm(b - a, axis=1).mean() * abs((unit(np.cross(np.roll(a, -1, 0) - a, b - a)) * N).sum(1).mean()) for a, b in zip(rows, rows[1:])])); a, b = rows[k], rows[k + 1]; flip = (np.cross(np.roll(a, -1, 0) - a, b - a) * N).sum() < 0
    for a, b in zip(rows, rows[1:]): P = np.stack([b, a] if flip else [a, b], 1); add(grid(P, mat), bone)
def bevel(f, o, bone, axis, scale, bw, bh, th, mat=QR):
    """the ground border of a thick plate: a wall, a slope, a flat band and a step down to the field"""
    scale = np.asarray(scale, float); m = o * scale; d = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(np.vstack([m, m[:1]]), axis=0), axis=1))]); n = max(int(d[-1] / .0045), 24); x = np.linspace(0, d[-1], n + 1); mm = np.vstack([m, m[:1]]); q = np.stack([np.interp(x, d, mm[:, k]) for k in (0, 1)], 1); w = q[:-1]
    t = unit(np.roll(w, -1, 0) - np.roll(w, 1, 0)); nr = np.stack([t[:, 1], -t[:, 0]], 1); area = (w[:, 0] * np.roll(w[:, 1], -1) - np.roll(w[:, 0], -1) * w[:, 1]).sum(); nr *= np.sign(area); rows = []
    for a, h in ((0, -th), (0, 0.), (bw * .32, bh), (bw * .80, bh), (bw, bh * .15), (bw * 1.25, -.0004)):
        uv = (w - nr * a) / scale; p = kn.at(f, uv) + kn.normal_at(f, uv, axis) * h; rows.append(np.vstack([p, p[:1]]))
    N = kn.normal_at(f, w / scale, axis); ribbon(rows, np.vstack([N, N[:1]]), mat, bone)
def qp(f, segs, bone, axis, scale, mat=Q, bw=.0085, bh=.0032, th=.0060, step=.012, seed=1, facet=0, rimmat=QR):
    """a plate of rock crystal: any outline, smooth or cut in facets, with a ground border"""
    out = kn.cut(f, segs, None, axis, step=facet or step, th=th, rim=0, mat=mat, seed=seed, bstep=.012 if facet else .007, scale=scale); m = out[0]; m['flat'] = bool(facet); add([m], bone)
    if bw: bevel(f, np.vstack([kn.seg2(s, 60)[:-1] for s in segs]), bone, axis, scale, bw, bh, th, rimmat)
def ring(f, lo, hi, bone, axis, nu=81, nv=10, mat=Q, bw=.0075, bh=.0028, th=.0050, ends=(1, 1)):
    """a plate all the way round a limb between two heights that may vary with the angle"""
    lo_, hi_ = (h if callable(h) else (lambda a, h=h: h + 0 * a) for h in (lo, hi)); a = np.linspace(0, 2 * pi, nu); P = np.stack([f(a, lerp(lo_(a), hi_(a), t)) for t in ls(nv)], 1); add(sheet(P, th, mat, axis, closed=True), bone)
    for e, s, on in ((lo_, 1, ends[0]), (hi_, -1, ends[1])):
        if not on: continue
        rows = []
        for d, h in ((0, -th), (0, 0.), (bw * .32, bh), (bw * .80, bh), (bw, bh * .15), (bw * 1.25, -.0004)): uv = np.stack([a, e(a) + s * d], 1); p = kn.at(f, uv) + kn.normal_at(f, uv, axis) * h; p[-1] = p[0]; rows.append(p)
        ribbon(rows, kn.normal_at(f, np.stack([a, e(a)], 1), axis), QR, bone)
def slab(P0, ex, ey, outline, bone, th=.010, mat=Q, bw=.007, bh=.0025, facet=0, seed=1, bend=0.):
    """a free-standing thick piece seen from both sides; outline as control point lists in metres along ex and ey"""
    P0, ex, ey = V3(*P0), unit(V3(*ex)), V3(*ey); ey = unit(ey - ex * (ex @ ey)); N = np.cross(ex, ey)
    for s in (1, -1): f = lambda x, y, s=s: P0 + np.multiply.outer(x, ex) + np.multiply.outer(y, ey) + np.multiply.outer(0 * x + s * th / 2 + bend * x ** 2, N); qp(f, outline, bone, tuple(P0 - N * s * 5), (1., 1.), mat, bw, bh, th / 2, seed=seed, facet=facet)
def poly(*p): return [[p[i], p[(i + 1) % len(p)]] for i in range(len(p))]
def xt(P, D, L, r, bone, seed=0, sides=6, mat=Q, tip=.26, edge=.0009, flat_=.85):
    """a grown crystal point: a six-sided prism, one side broader, its roof of uneven faces"""
    g = np.random.default_rng(seed); D = unit(V3(*D)); a = unit(np.cross(D, [.31, .2, .93])); b = np.cross(D, a); w = np.arange(sides) * 2 * pi / sides + g.uniform(0, 1); e = (np.outer(np.cos(w), a) + np.outer(np.sin(w) * flat_, b)) * (1 + g.uniform(-.10, .10, sides))[:, None]; P = V3(*P)
    R0, R1, R2 = P + e * r * .86, P + e * r + D * L * .30, P + e * r * .93 + D * (L * (1 - tip * (1 + g.uniform(-.45, .35, sides))))[:, None]; T = P + D * L + (a * g.uniform(-.35, .35) + b * g.uniform(-.35, .35)) * r; V = np.stack([R0, R1, R2, np.repeat(T[None], sides, 0) + e * r * .02], 0); V = np.concatenate([V, V[:, :1]], 1)
    m = grid(V.transpose(1, 0, 2), mat); c = m['V'][m['F']].mean(1) - (P + D * L * .5); n = np.cross(m['V'][m['F'][:, 1]] - m['V'][m['F'][:, 0]], m['V'][m['F'][:, 2]] - m['V'][m['F'][:, 0]])
    if ((c - np.outer(c @ D, D)) * n).sum() < 0: m['F'] = m['F'][:, ::-1]
    add(kn.flat(m), bone)
    if edge: add([tube(V[:, i], np.full(4, edge * min(r / .012, 1.6)), QR, 5) for i in range(sides)] + [tube(V[2], np.full(sides + 1, edge * .8), QR, 5)], bone)
def grow(base, N, items, bone, seed=0, sink=.012):
    """a cluster: items = (x, y, lean x, lean y, length, radius) on the plane through base"""
    N = unit(V3(*N)); a = unit(np.cross([0, 1, 0], N) if abs(N[1]) < .9 else V3(1, 0, 0) - N * N[0]); b = np.cross(N, a)
    for i, (x, y, lx, ly, l, r) in enumerate(items): D = unit(N + a * lx + b * ly); xt(V3(*base) + a * x + b * y - D * sink, D, l + sink, r, bone, seed * 40 + i)
def mailskin(f, nu, nv, bone, axis, keep=None, size=.0060): add(sm.mail(f, nu, nv, axis, ML, keep=keep, size=size), bone)
def strap(p, N, w, bone, th=.0028, mat=L):
    B_ = unit(np.cross(unit(np.gradient(p, axis=0)), N)); P = np.stack([p + B_ * x * w + N * (.0008 * (1 - x * x)) for x in np.linspace(-1, 1, 5)], 1); m = sheet(P, th, mat, None); q = sheet(P, -th, mat, None); add(m if ((m['V'][:P.size // 3] - p.repeat(5, 0)) * N.repeat(5, 0)).sum() >= 0 else q, bone)
    for x in (-.82, .82): add(tube(p + B_ * x * w + N * .0012, .0006, 'thread', 5), bone)
buckle = bk.buckle
def stud(f, uv, bone, axis, r=.0042, h=.0034): bk.stud(f, uv, bone, axis, r, h, GR, .0012)
def limbstrap(c, y, w, o, bone, a0=.6, tilt=.006, mat=L):
    """a strap round a limb with its buckle at angle a0"""
    a = np.linspace(a0 - pi, a0 + pi, 61); q = lambda a: c(a, y + tilt * np.sin(a), o); p = q(a); p[-1] = p[0]; ctr = p[:-1].mean(0); N = unit((p - ctr) * [1, 0, 1]); strap(p, N, w, bone, mat=mat); i = 30; buckle(p[i] + N[i] * .0035, N[i], (0, 1, 0), w * .95, w * 1.15, bone); add(shift(tube(np.stack([p[i + k] + N[i + k] * .0030 for k in range(2, 7)]), .0009, mat, 6, r2=w * .85, up=N[i + 3])), bone)
def chain(p, bone, link=.0125, w=.0042, r=.00125, mat=GR):
    """real links, every other one turned on its side"""
    n = max(int(length(p) / (link * .74)), 2); q = resample(np.asarray(p, float), n + 1); a = np.linspace(0, 2 * pi, 17); out = []
    for i in range(n):
        c, T = (q[i] + q[i + 1]) / 2, unit(q[i + 1] - q[i]); s = unit(np.cross(T, [.13, .2, 1.])); s = s if i % 2 else np.cross(T, s); x = np.cos(a); P = c + np.outer(np.sign(x) * np.abs(x) ** .7 * link / 2, T) + np.outer(np.sin(a) * w, s); P[-1] = P[0]; out.append(tube(P, r, mat, 6, closed=True, caps=False))
    add(out, bone)
def rib(f, pts, bone, axis, r=.0024, mat=QR, lift=.0004, n=50, taper=False): kn.line(f, pts, bone, axis, r, mat, lift, n, taper)

# ============================================================ HEAD
HA = (0, 1.64, 0); hs = (.128, 1.)
def hh(a, y, o=0.):
    q = qa(a); y = np.asarray(y, float); up = np.clip((y - 1.690) / .150, 0, 1); k = np.sqrt(np.maximum(1 - up ** 2.2, 0)); Y = [1.43, 1.50, 1.58, 1.65, 1.70]; rx, rz = np.interp(y, Y, [.070, .088, .103, .110, .111]) * k + o, np.interp(y, Y, [.112, .122, .129, .131, .130]) * k + o; s, c = np.sin(a), np.cos(a); e = 2.15
    m = (np.abs(s / np.maximum(rx, 1e-5)) ** e + np.abs(c / np.maximum(rz, 1e-5)) ** e) ** (-1 / e); m = m + .017 * np.exp(-(q / .30) ** 1.3) * (.40 + .60 * smooth(1.74, 1.62, y)) * k; return np.stack([s * m, y + 0 * m, c * m + .002], -1)
def head():
    B = 'head'; add(sdf_mesh(lambda X, Y, Z: sd_ellipsoid(X, Y, Z, (0, 1.655, -.002), (.090, .128, .108)), (-.10, 1.52, -.12), (.10, 1.80, .12), .006, U), 'headc')
    r = curve([1.425, 1.455, 1.49, 1.54], [.118, .100, .086, .084]); cf = lambda u, v, o=0.: np.stack([np.sin(u * 2 * pi) * (r(1.425 + .115 * v) + o), 1.425 + .115 * v, np.cos(u * 2 * pi) * (r(1.425 + .115 * v) + o) * 1.02], -1); add(sheet(surf(cf, ls(61), ls(16)), .002, U, (0, 1.45, 0), closed=True), 'headc'); mailskin(lambda u, v: cf(u, v, .002), 68, 16, 'headc', (0, 1.45, 0), size=.0054)
    S = lambda q: 1.650 + .030 * (np.asarray(q, float) / .85) ** 1.2; up_ = lambda q: S(q) + .0105 * (1 - .75 * np.asarray(q) / .86); dn = lambda q: S(q) - .0090 * (1 - .55 * np.asarray(q) / .86); lo = lambda q: 1.452 + .050 * np.minimum(np.asarray(q, float) / .95, 1) ** .9
    # inner dark shell so the slits stay black, then the smooth steel-clear skull
    add(sheet(surf(lambda u, v: hh((u * 2 - 1) * pi, 1.462 + .33 * v, -.007), ls(97), ls(40)), .001, 'ink', HA, closed=True), B)
    for s in (1, -1):
        g = lambda a, y: hh(a * s, y); x = np.linspace(0, .88, 14)
        qp(g, [[(0, 1.838), (.4, 1.835), (.95, 1.832)], [(.95, 1.832), (.98, 1.76), (1.0, 1.690)], [(1.0, 1.690), (.88, float(up_(.88)))], [(a, float(up_(a))) for a in x[::-1]], [(0, float(up_(0))), (0, 1.838)]], B, HA, hs, ST, bw=0, step=.008, seed=2)
        # half of the face with its share of the long upright slit
        qp(g, [[(.030, float(dn(.03)))] + [(a, float(dn(a))) for a in x[1:]], [(.88, float(dn(.88))), (1.0, 1.655), (.99, 1.56), (.95, float(lo(.95)))], [(a, float(lo(a))) for a in np.linspace(.95, 0, 9)], [(0, float(lo(0))), (0, 1.502)], [(0, 1.502), (.030, 1.522)], [(.030, 1.522), (.030, float(dn(.03)))]], B, HA, hs, ST, bw=.0042, bh=.0016, th=.004, step=.008, seed=3, rimmat=ST)
        # brow over the eyes, thick and drawn down to the nose
        a = np.linspace(0, .93, 40); p = kn.at(g, np.stack([a, up_(a) + .0035], 1)); N = kn.normal_at(g, np.stack([a, up_(a)], 1), HA); add(shift(tube(p + N * .0012, .0042 * (1 - .35 * a), ST, 10, r2=.0062 * (1 - .35 * a), up=N)), B)
        # breaths: upright slots between raised bars
        for i in range(4):
            c = .20 + .125 * i; y = np.linspace(1.515 + .012 * i, 1.622 + .003 * i, 24); q = np.stack([c + 0 * y, y], 1); p = kn.at(g, q); N = kn.normal_at(g, q, HA); add(tube(p, .0005, 'ink', 8, r2=.0021, up=N), B)
            for d in (-.034, .034): q2 = q + [d, 0]; add(shift(tube(kn.at(g, q2) + N * .0004, .0013, ST, 8, r2=.0021, up=N)), B)
        rib(g, [(.06, 1.830), (.10, 1.76), (.13, 1.69), (.12, float(up_(.12)) + .010)], B, HA, .0022, ST); rib(g, [(.62, 1.820), (.72, 1.75), (.80, 1.695)], B, HA, .0022, ST)
        # crystal over cheek, temple and crown
        c = lambda a, y: hh(a * s, y, .0075); qp(c, [[(1.0, 1.705), (1.25, 1.735), (1.55, 1.715)], [(1.55, 1.715), (1.60, 1.60), (1.50, 1.500)], [(1.50, 1.500), (1.15, 1.475), (.86, 1.468)], [(.86, 1.468), (.98, 1.56), (.93, 1.640)], [(.93, 1.640), (1.0, 1.705)]], B, HA, hs, Q, bw=.0065, step=.009, seed=5)
        c = lambda a, y: hh(a * s, y, .0060); qp(c, [[(.34, 1.835), (.50, 1.800), (.66, 1.765)], [(.66, 1.765), (1.0, 1.750), (1.35, 1.758)], [(1.35, 1.758), (2.0, 1.750), (2.6, 1.742)], [(2.6, 1.742), (pi, 1.740)], [(pi, 1.740), (pi, 1.836)], [(pi, 1.836), (1.5, 1.837), (.34, 1.835)]], B, HA, hs, QC, bw=.0055, step=.009, seed=6)
        c = lambda a, y: hh(a * s, y, .0045 + .045 * smooth(1.55, 1.46, y)); qp(c, [[(1.52, 1.735), (2.4, 1.735), (pi, 1.735)], [(pi, 1.735), (pi, 1.500)], [(pi, 1.500), (2.3, 1.492), (1.62, 1.520)], [(1.62, 1.520), (1.52, 1.735)]], B, HA, hs, Q, bw=.0065, step=.010, seed=7)
        c = lambda a, y: hh(a * s, y, .018 + .075 * smooth(1.53, 1.43, y)); qp(c, [[(1.80, 1.540), (2.5, 1.548), (pi, 1.550)], [(pi, 1.550), (pi, 1.440)], [(pi, 1.440), (2.6, 1.462), (2.2, 1.452)], [(2.2, 1.452), (1.80, 1.485)], [(1.80, 1.485), (1.80, 1.540)]], B, HA, hs, Q, bw=.0065, step=.010, seed=8)
        # pivot
        P = hh(np.array([1.36 * s]), np.array([1.672]), .009)[0]; N = kn.normal_at(hh, np.array([[1.36 * s, 1.672]]), HA)[0]; add(orient([kn.flat(revolve([(.0215, -.004), (.0215, .0035), (.0180, .0065), (.0125, .0065), (.0115, .0040), (0, .0040)], QR, 12)), shift(revolve([(.0085, .003), (.0080, .0085), (.0045, .0115), (0, .012)], Q, 24))], P, N), B)
        # shards behind the temple and at the nape
        P = hh(np.array([2.05 * s]), np.array([1.690]), .004)[0]; grow(P, (.62 * s, .18, -.78), [(0, 0, 0, .55, .105, .0155), (.014 * s, -.020, .25 * s, .25, .070, .012), (-.014 * s, .012, -.2 * s, .75, .064, .011), (.010 * s, -.045, .15 * s, -.15, .052, .010), (-.004, -.062, 0, -.35, .040, .008)], B, 11 if s > 0 else 12)
    add(sheet(surf(lambda u, v: (lambda a: hh(a, lerp(1.62, 1.8395, np.sin(v * pi / 2)), .0015))(.90 + (2 * pi - 1.80) * u), ls(121), ls(26)), .003, QC, HA), B); add(sheet(surf(lambda u, v: np.stack([(2 * u - 1) * .06, 1.8392 + 0 * u, (2 * v - 1) * .06], -1) * (1, 1, 1), ls(3), ls(3)), .002, QC, HA), B) if 0 else None
    y = np.linspace(1.500, 1.455, 14); add(shift(tube(hh(0 * y, y, .0008), .0030, ST, 8)), B); y = np.linspace(1.664, 1.836, 40); add(shift(tube(hh(0 * y, y, .0006), .0034, ST, 8, r2=.0050, up=(1, 0, 0))), B)
    # the crest: an arched blade that springs from the nape and ends before the brow like an axe
    out_ = [(-.140, 1.600), (-.176, 1.690), (-.176, 1.775), (-.146, 1.848), (-.094, 1.902), (-.030, 1.936), (.036, 1.950)]; in_ = [(.050, 1.893), (.018, 1.886), (-.018, 1.866), (-.050, 1.832), (-.080, 1.780), (-.096, 1.710), (-.100, 1.610)]
    slab((0, 0, 0), (0, 0, 1), (0, 1, 0), [out_, [(.036, 1.950), (.118, 1.962)], [(.118, 1.962), (.080, 1.872)], [(.080, 1.872), (.050, 1.893)], in_, [(-.100, 1.610), (-.140, 1.600)]], B, th=.030, bw=.0125, bh=.0040, mat=QC)
    slab((0, 0, 0), (0, 0, 1), (0, 1, 0), [[(-.150, 1.690), (-.150, 1.765), (-.124, 1.828), (-.078, 1.876), (-.020, 1.908)], [(-.020, 1.908), (-.016, 1.894)], [(-.016, 1.894), (-.066, 1.862), (-.108, 1.816), (-.134, 1.76), (-.134, 1.690)], [(-.134, 1.690), (-.150, 1.690)]], B, th=.044, bw=.003, bh=.001, mat=Q)
    for t, (z, y) in enumerate(((-.150, 1.818), (-.110, 1.872), (-.052, 1.914))): add(orient(dome(.0030, .0024, 12, 4) | {'mat': GR}, (.0190, y - .012, z + .006), (1, 0, 0)), B)

# ============================================================ TORSO
TA = (0, 1.2, 0); TS = (.19, 1.)
def torso():
    B = 'body'; add(sheet(surf(lambda u, v: tor(u * 2 * pi, .93 + .49 * v, -.004 - .035 * smooth(.86, 1, v)), ls(97), ls(50)), .003, U, TA, closed=True), 'bodyc'); add(revolve([(.120, 1.405), (.090, 1.430), (.075, 1.450), (.068, 1.50)], U, 48), 'bodyc'); arm_ = lambda u, v: (qa(u * 2 * pi) > .85) & (qa(u * 2 * pi) < 2.35)
    mailskin(lambda u, v: tor(u * 2 * pi, 1.16 + .27 * v, .006), 132, 33, 'bodyc', TA, arm_)
    # clear dark belly, one smooth shell with the keel of the breast running on
    add(sheet(surf(lambda u, v: tk(u * 2 * pi, .960 + .27 * v, -.002), ls(141), ls(30)), .003, QD, TA, closed=True), B)
    neck = [(0, 1.392), (.30, 1.402), (.62, 1.428), (.86, 1.438)]
    for s in (1, -1):
        slim = lambda a: 1 - .85 * smooth(.85, 1.35, qa(a)); f = lambda a, y: tk(a * s, y, .0085 * slim(a) - .004 * smooth(1.0, 1.4, qa(a)))
        # breast in three stones: collar, great plate, and the broken edge under it
        qp(f, [[(.004, 1.385), (.30, 1.400), (.62, 1.426), (.86, 1.436)], [(.86, 1.436), (1.0, 1.385), (1.08, 1.33), (1.44, 1.268)], [(1.44, 1.268), (1.50, 1.215)], [(1.50, 1.215), (1.05, 1.188)], [(1.05, 1.188), (.62, 1.212)], [(.62, 1.212), (.30, 1.168)], [(.30, 1.168), (.004, 1.205)], [(.004, 1.205), (.004, 1.385)]], B, TA, TS, Q, bw=.0095, bh=.0036, step=.011, seed=20)
        g = lambda a, y: tk(a * s, y, .0130 - .006 * smooth(.80, 1.02, a)); qp(g, [[(.10, 1.330), (.34, 1.352)], [(.34, 1.352), (.80, 1.330)], [(.80, 1.330), (1.02, 1.268)], [(1.02, 1.268), (.70, 1.240)], [(.70, 1.240), (.30, 1.225)], [(.30, 1.225), (.10, 1.262)], [(.10, 1.262), (.10, 1.330)]], B, TA, TS, Q, bw=.0065, bh=.0022, th=.0065, step=.011, seed=21)
        rib(f, [(.36, 1.405), (.42, 1.36), (.84, 1.345), (1.06, 1.30)], B, TA, .0020); rib(f, [(.30, 1.170), (.34, 1.222)], B, TA, .0016); rib(f, [(1.05, 1.190), (1.02, 1.265)], B, TA, .0016)
        # belly: clear lames that fall to a point at the keel, rise, and fall again to the flank
        for k in range(3):
            y = 1.120 - .046 * k; h = lambda a, yy, k=k: tk(a * s, yy, .0055 - .0014 * k); top_ = [(.004, y + .002), (.52, y + .044), (1.10, y + .026), (1.58, y + .012)]; qp(h, [top_, [(1.58, y + .012), (1.58, y - .030)], [(1.58, y - .030), (1.10, y - .014), (.52, y + .008), (.004, y - .044)], [(.004, y - .044), (.004, y + .002)]], B, TA, TS, QC, bw=.0060, bh=.0022, th=.0045, step=.012, seed=25 + k)
        # back: shoulder blade plate, two lames below
        b = lambda a, y: tk((pi - a) * s, y, .0070 * slim(a) - .004 * smooth(1.0, 1.4, qa(a))); bs = (.18, 1.); qp(b, [[(.004, 1.420), (.45, 1.428), (.80, 1.420)], [(.80, 1.420), (1.02, 1.35), (1.16, 1.29), (1.58, 1.258)], [(1.58, 1.258), (1.52, 1.185)], [(1.52, 1.185), (.90, 1.205)], [(.90, 1.205), (.45, 1.160)], [(.45, 1.160), (.004, 1.120)], [(.004, 1.120), (.004, 1.420)]], B, TA, bs, Q, bw=.0095, step=.013, seed=30); b2 = lambda a, y: tk((pi - a) * s, y, .0140); qp(b2, [[(.12, 1.385), (.62, 1.385)], [(.62, 1.385), (.90, 1.300)], [(.90, 1.300), (.55, 1.225)], [(.55, 1.225), (.12, 1.180)], [(.12, 1.180), (.12, 1.385)]], B, TA, bs, Q, bw=.0070, step=.013, seed=31)
        for k in range(3): y = 1.120 - .050 * k; h = lambda a, yy, k=k: tk((pi - a) * s, yy, .0050 - .0012 * k); qp(h, [[(.004, y + .020), (.7, y + .062), (1.58, y + .030)], [(1.58, y + .030), (1.58, y - .014)], [(1.58, y - .014), (.7, y + .018), (.004, y - .030)], [(.004, y - .030), (.004, y + .020)]], B, TA, bs, QC if k else Q, bw=.0060, bh=.0022, th=.0045, step=.013, seed=34 + k)
        # crossed leather on the flank under the arm
        a = np.linspace(.62, 1.70, 30); fl = lambda a, y: tk(a * s, y, .0110 - .0070 * smooth(1.0, 1.4, a)); q = np.stack([a, 1.205 - .085 * (a - .62)], 1); p = kn.at(fl, q); N = kn.normal_at(fl, q, TA); strap(p, N, .0085, B); buckle(p[20] + N[20] * .003, N[20], (0, 1, 0), .0085, .0110, B)
        a = np.linspace(.56, .72, 16); y = np.linspace(1.432, 1.330, 16); fl = lambda a, y: tk(a * s, y, .0125 + .006 * smooth(1.36, 1.33, y)); q = np.stack([.90 + .05 * np.sin(ls(16) * 3), y], 1); p = kn.at(fl, q); N = kn.normal_at(fl, q, TA); strap(p, N, .0080, B); buckle(p[5] + N[5] * .003, N[5], unit(p[6] - p[4]), .0080, .0095, B)
        stud(f, [(.90, 1.225), (.52, 1.408), (1.36, 1.245)], B, TA, .0040)
        # hexagonal disc before the armpit
        c = V3(.158 * s, 1.316, .166); N = unit(V3(.42 * s, -.02, 1)); hexa = [(.064, -.006), (.066, .004), (.060, .0095), (.052, .0095), (.049, .0060), (.042, .0060), (.039, .0100), (.031, .0100), (.028, .0070), (.017, .0070), (.013, .0125), (0, .0135)]; parts = []
        for (r0, y0), (r1, y1) in zip(hexa, hexa[1:]): parts.append(kn.flat(revolve([(r0, y0), (r1, y1)], QR if (r0, y0) in ((.066, .004), (.060, .0095), (.039, .0100)) else Q, 6)))
        parts.append(kn.flat(revolve([(0, -.006), (.064, -.006)], Q, 6))); w = rad(30); R = np.array([[np.cos(w), 0, np.sin(w)], [0, 1, 0], [-np.sin(w), 0, np.cos(w)]]); add(orient([xform(m, R) for m in parts], c, N), B); p = spline([c - N * .004 + V3(0, .058, 0), (.166 * s, 1.392, .128), (.150 * s, 1.430, .070)], 14); strap(p, unit(np.stack([0 * p[:, 0] + .2 * s, .3 + ls(14), 1 - .6 * ls(14)], 1)), .0070, B)
    # gorget of two rings
    r = curve([1.385, 1.42, 1.450, 1.478], [.188, .160, .138, .132]); col = lambda a, y: np.stack([np.sin(a) * r(y), y + 0 * a, np.cos(a) * r(y) * .92 + .004], -1); dip = lambda a: np.exp(-(qa(a) / .6) ** 2); ring(col, lambda a: 1.392 - .012 * dip(a), lambda a: 1.470 - .026 * dip(a), B, (0, 1.36, 0), 97, 12, Q, bw=.0070)
    # necklace and cross
    a = np.linspace(-.80, .72, 60); t = (a + .80) / 1.52; q = np.stack([a, 1.418 - .062 * np.sin(pi * t) ** .8 - .004 * t], 1); p = tk(a, q[:, 1], .0175); chain(p, B); P = tk(np.array([-.03]), np.array([1.338]), .0190)[0]; chain(np.stack([P + V3(0, .018, 0), P + V3(0, 0, .001)]), B, .010, .0034, .0011)
    c = P + V3(0, -.028, .001)
    for d, l in (((0, 1, 0), .022), ((0, -1, 0), .034), ((1, 0, 0), .019), ((-1, 0, 0), .019)): d = V3(*d); t = ls(8); add(kn.flat(shift(tube(c + np.outer(t * l, d), np.interp(t, [0, .6, .85, 1], [.0030, .0030, .0042, .0036]), G, 4, r2=np.interp(t, [0, .55, .80, 1], [.0042, .0038, .0080, .0066]), up=(0, 0, 1), phase=pi / 4))), B)
    add(orient([shift(revolve([(.0070, 0), (.0062, .0045), (.0030, .0062), (0, .0066)], G, 20))], c, (0, 0, 1)), B)
    # shards along the spine
    for y, l, r_, sd in ((1.375, .085, .013, 1), (1.315, .070, .012, 2), (1.255, .055, .010, 3)): P = tk(np.array([pi]), np.array([y]), .004)[0]; grow(P, (0, .55, -1), [(0, 0, 0, .1, l, r_), (.018, -.008, .35, 0, l * .6, r_ * .75), (-.018, -.006, -.35, 0, l * .66, r_ * .78)], B, 20 + sd)
    # belts of pale leather with their buckles
    a = np.linspace(-pi, pi, 161); f = lambda a, y: tk(a, y, .0135)
    for y0, tilt in ((.996, 0.), (.984, .016)):
        y = lambda a: y0 + tilt * np.cos(a + 1.9) - .010 * (tilt > 0); o = .0135 + .0040 * (tilt > 0); P = np.stack([tk(a, y(a) + h, o + .0012 * (1 - (h / .016) ** 2)) for h in np.linspace(-.0155, .0155, 6)], 1); add(sheet(P, .0042, LP, TA, closed=True), B)
        for h in (-.0130, .0130): p = tk(a, y(a) + h, o + .0012); p[-1] = p[0]; add(tube(p, .0007, 'thread', 5, closed=True, caps=False), B)
        for x in ((.62, -.95) if tilt else (.95,)): i = int((x + pi) / 2 / pi * 160); p = tk(a, y(a), o + .003); N = unit(p[i] * [1, 0, 1]); buckle(p[i] + N * .002, N, (0, 1, 0), .0150, .0135, B)
        g = lambda a, yy: tk(a, yy, o + .0008); stud(g, [(x, float(y(np.array(x)))) for x in (.80, 1.2, 1.32, -.35, -1.25, -1.4)], B, TA, .0026, .0018)

# ============================================================ HIPS
ZF = bk.ZF
HEM = [(-1, .86), (-.90, 1.0), (-.74, .90), (-.60, .72), (-.46, .84), (-.16, .955), (-.02, .80), (.14, .90), (.34, .97), (.56, .78), (.70, .92), (.88, .985), (1, .84)]      # also in Cape.java
def tabard():
    hem = lambda u: np.interp(u, *zip(*HEM)); f = lambda u, v: (lambda x, w: np.stack([x * (.096 + .012 * w), .930 - .78 * w, ZF + .002 + .020 * w + .004 * np.sin(x * 5) * w], -1))(u * 2 - 1, v * hem(u * 2 - 1)); us = np.unique(np.concatenate([(np.array([h[0] for h in HEM]) + 1) / 2, ls(43)])); P = surf(f, us, ls(60)); m = sheet(P, .003, 'smokeglass', (0, .6, 0)); w = ls(60)[None] * hem(us * 2 - 1)[:, None]; uv = np.stack([np.broadcast_to(us[:, None], w.shape), w], -1).reshape(-1, 2); k = len(uv); m['UV'][:k] = uv; m['UV'][k:2 * k] = uv; m['UV'][2 * k:] = [.5, .3]; add(m, 'tabard')
    e = np.vstack([P[0], P[1:, -1], P[-1, ::-1][1:]]); add(tube(resample(e, 260), .0026, QR, 8), 'tabard')
def skirt():
    ax = (0, .8, 0)
    for k, d in enumerate(PANELS): a = np.array([rad(d)]); BONES[f'kz{k}'] = hip(a, np.array([.962]), -.012)[0]
    # pointed lames one over the other before the tabard, the lowest the longest
    SA = (0, .78, 0)
    for k in range(4):
        y = .952 - .052 * k; w = .092 - .014 * k; sh = lambda x, yy, k=k: np.stack([x, yy + 0 * x, ZF + .036 - .0045 * k + .030 * np.clip((.95 - yy) / .4, 0, 1) - .34 * np.abs(x) - 1.4 * x ** 2], -1); tip = y - (.105, .108, .115, .185)[k]
        qp(sh, [[(-w, y + .012), (0, y - .012), (w, y + .012)], [(w, y + .012), (w * .92, y - .040)], [(w * .92, y - .040), (w * .40, y - .068)], [(w * .40, y - .068), (0, tip)], [(0, tip), (-w * .40, y - .068)], [(-w * .40, y - .068), (-w * .92, y - .040)], [(-w * .92, y - .040), (-w, y + .012)]], 'kz0', SA, (1., 1.), Q if k % 2 == 0 else QC, bw=.0075, bh=.0028, th=.0055, step=.010, seed=40 + k)
        rib(sh, [(0, y - .010), (0, tip + .010)], 'kz0', SA, .0030)
    # behind: mail and ragged strips of clear stone
    g = lambda u, v, o=0.: np.stack([(u - .5) * -2 * .125, .958 - .458 * v + 0 * u, BONES['kz3'][2] - .010 - o - .040 * v + .030 * np.abs(2 * u - 1) ** 2 - .004 * np.sin(u * 16) * v], -1); add(sheet(surf(g, ls(33), ls(30)), .002, U, ax), 'kz3'); mailskin(lambda u, v: g(u, v, .003), 27, 52, 'kz3', ax, size=.0064)
    for i, (x, w, y1, o) in enumerate(((-.085, .034, .30, .022), (.080, .036, .25, .022), (-.010, .044, .34, .016), (-.046, .026, .40, .030), (.036, .026, .37, .030))):
        z = lambda y, o=o: BONES['kz3'][2] - .008 - o - .16 * np.maximum(.95 - y, 0) + .10 * np.maximum(.95 - y, 0) ** 2; sh = lambda a, y, x=x: np.stack([x + a, y + 0 * a, z(y) + 1.2 * (x + a) ** 2 + .004 * np.sin(y * 21 + x * 40)], -1); g_ = np.random.default_rng(60 + i); j = lambda: g_.uniform(-.008, .008); qp(sh, [[(-w, .955), (w, .955)], [(w, .955), (w * 1.05 + j(), .70), (w * .95, y1 + .10)], [(w * .95, y1 + .10), (w * .45 + j(), y1 + .055)], [(w * .45, y1 + .055), (w * .1 + j(), y1)], [(w * .1, y1), (-w * .35, y1 + .075)], [(-w * .35, y1 + .075), (-w * .8 + j(), y1 + .035)], [(-w * .8, y1 + .035), (-w * 1.05, y1 + .14), (-w, .955)]], 'kz3', (0, .7, .6), (1., 1.), QC if i % 2 else QD, bw=.0045, bh=.0012, th=.0035, step=.013, seed=61 + i)
    for s, ks in ((1, (1, 2)), (-1, (5, 4))):
        b1, b2 = f'kz{ks[0]}', f'kz{ks[1]}'
        for b, d0, d1, y1 in ((b1, 25, 100, .635), (b2, 96, 168, .62)):
            g = lambda u, v, o=0.: hip(rad(d0 + (d1 - d0) * u) * s, .960 - (.960 - y1) * v, -.006 + o + .004 * np.sin(u * 14 + v * 3) * v); add(sheet(surf(g, ls(41), ls(34)), .002, U, ax), b); mailskin(lambda u, v: g(u, v, .003), int((d1 - d0) * .37), 39, b, ax, size=.0064)
        fs = (.0045, 1.); f = lambda d, y: hip(rad(d) * s, y, .016); qp(f, [[(14, .978), (60, .984), (112, .982)], [(112, .982), (110, .915)], [(110, .915), (66, .895), (30, .905)], [(30, .905), (14, .978)]], b1, ax, fs, QC, seed=41, bw=.0065)
        # the great tasset in planes, a second one from under it
        t2 = lambda d, y: hip(rad(d) * s, y, .010 + .008 * np.sin(np.clip((d - 22) / 92, 0, 1) * pi)); qp(t2, [[(30, .79), (104, .79)], [(104, .79), (108, .72)], [(108, .72), (92, .670)], [(92, .670), (66, .612)], [(66, .612), (46, .672)], [(46, .672), (28, .74)], [(28, .74), (30, .79)]], b1, ax, fs, QC, seed=43, bw=.0080, step=.012)
        t = lambda d, y: hip(rad(d) * s, y, .017 + .014 * np.sin(np.clip((d - 22) / 92, 0, 1) * pi)); qp(t, [[(30, .900), (62, .888), (108, .905)], [(108, .905), (116, .82)], [(116, .82), (108, .755)], [(108, .755), (78, .704)], [(78, .704), (58, .688)], [(58, .688), (34, .736)], [(34, .736), (20, .815)], [(20, .815), (30, .900)]], b1, ax, fs, Q, seed=42, bw=.0095, bh=.0036, facet=.055, th=.007); stud(t, [(40, .772), (88, .738), (100, .872)], b1, ax, .0052, .0046); rib(t2, [(66, .690), (66, .628)], b1, ax, .0022)
        f = lambda d, y: hip(rad(d) * s, y, .013); qp(f, [[(112, .975), (136, .980), (160, .975)], [(160, .975), (162, .82)], [(162, .82), (150, .745)], [(150, .745), (134, .705)], [(134, .705), (114, .765)], [(114, .765), (112, .975)]], b2, ax, fs, Q, seed=51, facet=.055, bw=.0085); stud(f, [(120, .90), (152, .90)], b2, ax, .0048, .0040)
        # gold chain across the hip; a leather tongue on the other side
        P = [hip(np.array([rad(d) * s]), np.array([y]), o)[0] for d, y, o in ((24, .955, .030), (40, .905, .040), (62, .872, .046), (86, .872, .046), (106, .905, .036))]; p = spline(P, 60)
        if s > 0: chain(p, b1); N = unit(P[-1] * [1, 0, 1]); buckle(P[-1] + N * .002, N, (0, 1, 0), .013, .016, b1); q = np.stack([P[-1] + V3(0, e, 0) - N * .001 for e in np.linspace(-.024, .030, 8)]); strap(q, np.repeat(N[None], 8, 0), .0125, b1)
        else:
            chain(p[:34], b1)
            for d, l in ((26, .135), (36, .105)): e = ls(14); q = np.stack([hip(np.array([rad(d) * s]), np.array([.965 - l * x]), .030 + .012 * np.sin(x * pi))[0] for x in e]); N = unit(q * [1, 0, 1]); strap(q, N, .0095, b1, mat=LP if d == 26 else L); add(orient(dome(.0045, .0030, 14, 4) | {'mat': GR}, q[-2] + N[-2] * .003, N[-2]), b1)

# ============================================================ ARMS (left)
c0 = SH + V3(-.012, -.010, 0)
def dm(p, t, o=0.): p, t = rad(p), rad(t); return c0 + np.stack([np.cos(t) * np.cos(p) * (.180 + o), np.sin(t) * np.cos(p) * (.166 + o), np.sin(p) * (.192 + o)], -1)
def shoulder():
    B = 'sode'; axis = tuple(c0); sc_ = (.0031, .0029)
    # broken lames under the dome
    for i in range(3):
        rr, y0, y1 = .160 - .010 * i, 1.385 - .048 * i, 1.300 - .052 * i; f = lambda a, y, rr=rr, y0=y0: c0 * [1, 0, 1] + np.stack([np.cos(a) * (rr + .16 * (y0 - y)), y + 0 * a, np.sin(a) * (rr + .16 * (y0 - y)) * 1.08], -1); A = rad(82 - 6 * i)
        qp(f, [[(-A, y0), (0, y0), (A, y0)], [(A, y0), (A * .98, y1 + .016)], [(A * .98, y1 + .016), (A * .45, y1 + .004)], [(A * .45, y1 + .004), (A * .22, y1 - .022)], [(A * .22, y1 - .022), (-A * .10, y1 + .002)], [(-A * .10, y1 + .002), (-A * .50, y1 - .014)], [(-A * .50, y1 - .014), (-A * .98, y1 + .016)], [(-A * .98, y1 + .016), (-A, y0)]], B, (c0[0] - .03, 1.33, 0), (.13, 1.), Q if i % 2 == 0 else QC, bw=.0085, bh=.0034, th=.0065, step=.014, seed=61 + i)
    # the dome in three overlapping stones
    qp(dm, [[(-74, -4), (-40, -10), (0, -20), (40, -10), (74, -6)], [(74, -6), (77, 40), (68, 90), (50, 118)], [(50, 118), (0, 128), (-50, 118)], [(-50, 118), (-68, 90), (-76, 40), (-74, -4)]], B, axis, sc_, Q, bw=.0105, bh=.0040, th=.007, step=.014, seed=66)
    d2 = lambda p, t: dm(p, t, .0105); qp(d2, [[(-58, 18), (-20, 14)], [(-20, 14), (24, 6)], [(24, 6), (60, 24)], [(60, 24), (64, 70), (46, 108)], [(46, 108), (0, 118), (-46, 108)], [(-46, 108), (-64, 70), (-58, 18)]], B, axis, sc_, Q, bw=.0095, bh=.0036, th=.008, step=.014, seed=67)
    d3 = lambda p, t: dm(p, t, .0200); qp(d3, [[(-34, 48), (0, 38)], [(0, 38), (38, 50)], [(38, 50), (44, 82), (28, 106)], [(28, 106), (0, 112), (-28, 106)], [(-28, 106), (-44, 82), (-34, 48)]], B, axis, sc_, QC, bw=.0080, bh=.0030, th=.008, step=.014, seed=68); rib(d2, [(0, 12), (0, 36)], B, axis, .0026); rib(d2, [(44, 20), (38, 48)], B, axis, .0020); rib(d2, [(-44, 22), (-36, 46)], B, axis, .0020); stud(dm, [(66, 6), (-66, 8), (68, 62), (-68, 62)], B, axis, .0050, .0042)
    # haute-piece beside the neck, high and thick
    def fin(p, h): b = dm(p, np.full(np.shape(p), 110.), .006); return b + np.stack([-.016 * h + .034 * h ** 2, .092 * h * np.cos(rad(p) * 1.05), .012 * np.sin(rad(p)) * h], -1)
    qp(fin, [[(-60, 0), (0, 0), (62, 0)], [(62, 0), (56, .55), (34, .96)], [(34, .96), (4, 1.06), (-26, .92)], [(-26, .92), (-52, .52), (-60, 0)]], B, (c0[0] + .5, 1.5, 0), (.0028, .088), Q, bw=.0105, bh=.0036, th=.009, step=.012, seed=70); rib(fin, [(-42, .16), (-22, .60), (4, .74), (28, .62), (46, .18)], B, (c0[0] + .5, 1.5, 0), .0020)
    # the crystals of the left shoulder alone, and three small ones on both
    P = dm(np.array([-26.]), np.array([50.]), .010)[0]; grow(P, (.52, .84, -.16), [(0, 0, .0, 0, .270, .034), (.052, -.012, .42, -.10, .190, .024), (-.048, .010, -.38, .10, .150, .022), (.020, -.050, .20, -.45, .165, .023), (-.030, -.044, -.25, -.40, .115, .019), (.064, -.052, .70, -.42, .120, .017), (-.066, -.026, -.75, -.10, .095, .016), (.030, .040, .30, .45, .110, .017), (-.012, .046, -.12, .55, .085, .015), (.085, .022, .85, .22, .080, .013), (.048, -.080, .45, -.85, .085, .014)], 'sodex', 31, .03)
    P = dm(np.array([-58.]), np.array([30.]), .006)[0]; grow(P, (.62, .45, -.64), [(0, 0, 0, 0, .085, .015), (.022, .010, .4, .2, .060, .011), (-.018, -.014, -.3, -.3, .055, .011)], B, 32)
def arm():
    B = 'arm'; ax = (SH[0], 1.25, SH[2]); r = curve([1.08, 1.12, 1.18, 1.26, 1.34, 1.42, 1.45], [.050, .057, .063, .066, .066, .064, .046]); c = cyl(SH, r); add(grid(surf(lambda u, v: c(u * 2 * pi, 1.085 + .365 * v), ls(49), ls(30)), U), 'armc'); mailskin(lambda u, v: c(u * 2 * pi, 1.085 + .30 * v, .002), 46, 37, 'armc', ax)
    limbstrap(c, 1.262, .0105, .0068, B, .55); limbstrap(c, 1.212, .0105, .0068, B, .75, -.006)
    f = lambda a, y: c(a, y, .0085 + .06 * np.maximum(y - 1.175, 0)); A = pi / 2 + .20; qp(lambda a, y: f(A + a, y), [[(-1.35, 1.182), (-.9, 1.200)], [(-.9, 1.200), (0, 1.235)], [(0, 1.235), (.9, 1.200)], [(.9, 1.200), (1.35, 1.182)], [(1.35, 1.182), (1.25, 1.145), (0, 1.140), (-1.25, 1.145), (-1.35, 1.182)]], B, ax, (.075, 1.), Q, bw=.0065, step=.011, seed=81)
def forearm():
    B = 'fore'; ax = (EL[0], 1.0, EL[2]); r = curve([.862, .885, .92, .98, 1.05, 1.10, 1.135, 1.165], [.034, .034, .038, .046, .053, .057, .057, .042]); c = cyl(EL, r); add(grid(surf(lambda u, v: c(u * 2 * pi, .862 + .305 * v), ls(49), ls(30)), U), 'forec'); mailskin(lambda u, v: c(u * 2 * pi, 1.035 + .125 * v, .002), 40, 17, 'forec', ax, size=.0056); P0 = rad(75)
    v = lambda a, y: c(a, y, .0075 + .010 * smooth(.915, .888, y)); ring(v, lambda a: .892 + .006 * np.cos(a - P0), lambda a: 1.030 + .018 * np.cos(a - P0), B, ax, 81, 14, Q); limbstrap(c, 1.046, .0085, .0060, B, P0 - 1.5); limbstrap(c, .985, .0085, .0125, B, P0 - 1.5)
    # thicker outer stone, a cuff broken into points
    o = lambda a, y: c(P0 + a, y, .0155 + .012 * np.exp(-(np.abs(a) / .7) ** 2)); qp(o, [[(-1.05, 1.040), (0, 1.078)], [(0, 1.078), (1.05, 1.040)], [(1.05, 1.040), (1.12, .985), (.70, .925)], [(.70, .925), (.25, .900)], [(.25, .900), (-.30, .912)], [(-.30, .912), (-.72, .930), (-1.12, .985), (-1.05, 1.040)]], B, ax, (.066, 1.), Q, bw=.0080, bh=.0030, step=.011, seed=84); rib(o, [(0, 1.066), (.05, .99), (-.03, .915)], B, ax, .0024)
    # points growing up and back along the outside
    P = o(np.array([-.05]), np.array([1.010]))[0]; D = V3(np.sin(P0 + .35), 0, np.cos(P0 + .35)); grow(P - D * .010, unit(D * .48 + V3(0, .88, -.20)), [(0, 0, 0, 0, .160, .0230), (-.030, -.006, -.18, .05, .125, .018), (.030, -.004, .24, .0, .112, .017), (.004, -.026, .02, -.42, .120, .016), (-.026, -.030, -.32, -.48, .090, .014), (.028, -.032, .36, -.52, .080, .013)], B, 41, .03); P = o(np.array([.15]), np.array([.930]))[0]; grow(P - D * .006, unit(D * .8 + V3(0, .55, 0)), [(0, 0, 0, 0, .070, .013), (-.024, .008, -.4, .1, .055, .011), (.024, .004, .4, 0, .050, .010), (.004, .024, .1, .4, .058, .011)], B, 42, .02)
    # elbow: two bands and a cop in planes with a wing
    K = V3(EL[0], 1.120, EL[2]); E0 = rad(118); KA = tuple(K); cp = lambda a, y, o=0.: (lambda r_: np.stack([K[0] + np.sin(E0 + a) * r_, y + 0 * a, K[2] + np.cos(E0 + a) * r_], -1))(.0725 + o + .022 * np.exp(-(np.abs(a) / .55) ** 1.6) * np.maximum(1 - np.abs(y - 1.122) / .080, 0) ** .8 - 2.6 * np.maximum(np.abs(y - 1.12) - .014, 0) ** 2)
    qp(cp, [[(-1.9, 1.140), (-.9, 1.158)], [(-.9, 1.158), (0, 1.192)], [(0, 1.192), (.9, 1.158)], [(.9, 1.158), (1.9, 1.140)], [(1.9, 1.140), (1.9, 1.104)], [(1.9, 1.104), (.9, 1.084)], [(.9, 1.084), (0, 1.058)], [(0, 1.058), (-.9, 1.084)], [(-.9, 1.084), (-1.9, 1.104)], [(-1.9, 1.104), (-1.9, 1.140)]], B, KA, (.080, 1.), Q, bw=.0075, facet=.036, seed=88); stud(cp, [(-1.3, 1.121), (1.3, 1.121)], B, KA, .0042, .0040)
    P = cp(np.array([.0]), np.array([1.124]))[0]; N = unit((P - K) * [1, 0, 1]); slab(P + N * .004, N * .9 + V3(0, .42, 0), (0, 1, 0), poly((-.030, -.034), (.020, -.026), (.062, .006), (.040, .020), (.056, .052), (.010, .040), (-.030, .036)), B, th=.011, seed=89, bw=.006)
def hand():
    def stones(e, ax):
        for i, (u, w, l, r) in enumerate(((.30, .25, .022, .0085), (.62, .30, .026, .0095), (.45, .62, .020, .0085), (.74, .66, .016, .007), (.22, .64, .015, .0068))):
            P = e(np.array([u]), np.array([w]))[0]; N = unit(P - V3(*ax) + V3(0, .02, 0)); xt(P - N * .009, N + V3(0, .45, (u - .5) * .9), l + .006, r, 'hand', 300 + i, edge=.0006)
    sm.two_hands(lambda: sm.gauntlet(Q, QC, QR, GR, Q, 'blackstrap', stones))

# ============================================================ LEGS (left)
def leg():
    B = 'leg'; ax = (HI[0], .7, 0); r = curve([.44, .48, .53, .62, .75, .88, .96, .99], [.052, .072, .080, .088, .094, .097, .088, .066]); c = cyl(HI, r); add(grid(surf(lambda u, v: c(u * 2 * pi, .445 + .54 * v), ls(49), ls(40)), U), 'legc'); mailskin(lambda u, v: c(u * 2 * pi, .455 + .47 * v, .002), 60, 56, 'legc', ax)
    f = lambda a, y: c(a + .20, y, .013 + .008 * np.exp(-(a / .5) ** 2) - .03 * np.maximum(y - .62, 0)); qp(f, [[(-1.5, .625), (-.6, .655)], [(-.6, .655), (0, .715)], [(0, .715), (.6, .655)], [(.6, .655), (1.5, .625)], [(1.5, .625), (1.45, .572), (0, .580), (-1.45, .572), (-1.5, .625)]], B, ax, (.10, 1.), Q, bw=.0080, facet=.05, seed=90); limbstrap(c, .738, .0110, .0068, B, .8)
def shin():
    B = 'shin'; ax = (KN[0], .3, -.004); r = curve([.085, .11, .16, .25, .33, .40, .47, .53, .56], [.046, .043, .043, .053, .059, .057, .060, .064, .048]); c = cyl(KN, r); keel = lambda a: .013 * np.exp(-(np.abs(a) / .26) ** 1.4); add(grid(surf(lambda u, v: c(u * 2 * pi, .085 + .475 * v), ls(49), ls(40)), U), 'shinc'); mailskin(lambda u, v: c(u * 2 * pi, .400 + .15 * v, .002), 44, 18, 'shinc', ax)
    f = lambda a, y: c(a, y, .0095 + keel(qa(a)) * smooth(.10, .20, y) + .012 * smooth(.165, .115, y)); ring(f, lambda a: .118 + .010 * np.cos(a), lambda a: .420 - .012 * (1 - np.cos(a)), B, ax, 97, 34, Q, bw=.0085)
    # a pointed second stone on the front, straps at calf and ankle
    g = lambda a, y: f(a, y) + unit(f(a, y) * [1, 0, 1] - V3(KN[0], 0, -.004)) * .0065; qp(g, [[(-.85, .395), (0, .405), (.85, .395)], [(.85, .395), (1.02, .33)], [(1.02, .33), (.72, .235)], [(.72, .235), (0, .165)], [(0, .165), (-.72, .235)], [(-.72, .235), (-1.02, .33)], [(-1.02, .33), (-.85, .395)]], B, ax, (.066, 1.), Q, bw=.0080, step=.011, seed=92); rib(g, [(0, .398), (0, .28), (0, .178)], B, ax, .0026); stud(g, [(.55, .262), (-.55, .262), (.78, .372)], B, ax, .0042, .0036); limbstrap(c, .150, .0100, .0170, B, 1.0, .004); limbstrap(c, .305, .0095, .0115, B, 2.3, .003)
    # little points up the outside
    for i, (a, y, l, r_) in enumerate(((1.65, .372, .070, .0125), (1.50, .345, .050, .010), (1.80, .335, .055, .0105), (1.62, .300, .046, .0095), (1.72, .262, .042, .009), (1.56, .232, .036, .008), (1.70, .200, .032, .0075), (1.60, .170, .028, .007))): P = f(np.array([a]), np.array([y]))[0]; N = unit((P - V3(KN[0], P[1], -.004))); xt(P - N * .008, N * .55 + V3(0, .85, 0) + V3(0, 0, (a - 1.65) * -1.2), l + .010, r_, B, 420 + i, edge=.0007)
    # knee: a great faceted cop, lames above and below, and a spray of points on the outside
    K0 = V3(KN[0], .505, .004); KA = tuple(K0); tri = lambda x, w: np.maximum(1 - np.abs(x) / w, 0)
    def cop(a, y, o=0.): h = y - .505; r_ = .0800 + o + .026 * tri(a, .95) - .10 * np.maximum(np.abs(h) - .026, 0) - .5 * np.maximum(np.abs(h) - .066, 0); return K0 * [1, 0, 1] + np.stack([np.sin(a) * r_, y + 0 * a, np.cos(a) * r_], -1)
    for k, (y0, y1, oo) in enumerate(((.455, .368, .024), (.425, .338, .018))): f2 = lambda a, y, oo=oo: c(a, y, oo + .02 * (y - y1) + keel(a)); qp(f2, [[(-1.55, y0 - .010), (0, y0), (1.55, y0 - .010)], [(1.55, y0 - .010), (1.40, y1 + .024)], [(1.40, y1 + .024), (.55, y1 + .012)], [(.55, y1 + .012), (0, y1 - .026)], [(0, y1 - .026), (-.55, y1 + .012)], [(-.55, y1 + .012), (-1.40, y1 + .024)], [(-1.40, y1 + .024), (-1.55, y0 - .010)]], B, ax, (.080, 1.), QC if k else Q, bw=.0070, step=.012, seed=94 + k)
    qp(cop, [[(-.52, .582), (.52, .582)], [(.52, .582), (1.45, .548)], [(1.45, .548), (1.75, .505)], [(1.75, .505), (1.40, .452)], [(1.40, .452), (.50, .416)], [(.50, .416), (-.50, .416)], [(-.50, .416), (-1.40, .452)], [(-1.40, .452), (-1.75, .505)], [(-1.75, .505), (-1.45, .548)], [(-1.45, .548), (-.52, .582)]], B, KA, (.092, 1.), Q, bw=.0100, bh=.0040, th=.008, facet=.060, seed=96); stud(cop, [(-.62, .548), (.62, .548), (-.60, .448), (.60, .448)], B, KA, .0055, .0050)
    u_ = lambda a, y: c(a, y, .020 - .04 * (y - .575)); qp(u_, [[(-1.6, .575), (0, .572), (1.6, .575)], [(1.6, .575), (1.35, .612)], [(1.35, .612), (.4, .622)], [(.4, .622), (0, .652)], [(0, .652), (-.4, .622)], [(-.4, .622), (-1.35, .612)], [(-1.35, .612), (-1.6, .575)]], B, ax, (.080, 1.), QC, bw=.0065, step=.011, seed=97)
    slab((KN[0] + .088, .505, -.008), (.42, .30, -.55), (0, 1, 0), poly((-.040, -.036), (.026, -.052), (.070, -.074), (.052, -.010), (.082, .030), (.040, .036), (.020, .070), (-.036, .036)), B, th=.012, seed=98, bw=.007); grow((KN[0] + .084, .515, -.012), (.80, .45, -.40), [(0, 0, 0, .2, .105, .0155), (-.020, .012, -.4, .4, .080, .013), (.020, .004, .5, .1, .078, .0125), (.004, -.022, .1, -.6, .060, .011), (-.022, -.018, -.6, -.5, .050, .010)], B, 44, .02)
def foot():
    B = 'foot'; x0 = AN[0]; n0 = len(armorlib.PARTS); sm.foot(); keep = [dict(m, mat='blackstrap') for m in armorlib.PARTS[n0:] if m['bone'] == 'footc' and m['mat'] == 'leather']; del armorlib.PARTS[n0:]; armorlib.PARTS.extend(keep); ax = (x0, .03, .03); fs = (.055, 1.)
    top = curve([-.09, -.02, .02, .07, .125, .16, .20, .272], [.110, .130, .126, .102, .080, .066, .048, .014]); wd = curve([-.09, -.02, .07, .13, .16, .20, .272], [.038, .048, .050, .056, .052, .038, .0010]); s = lambda a, z, o=0.: np.stack([x0 + .003 + np.sin(a) * (wd(z) + .006 + o), .012 + np.maximum(np.cos(a), 0) ** .85 * (top(z) - .012 + .008 + o) + .012 * np.exp(-(a / .26) ** 2), z + 0 * a], -1); H = 1.54
    qp(lambda a, z: s(a, z, .002), [[(-H, .140), (0, .158), (H, .140)], [(H, .140), (H, .2715)], [(H, .2715), (-H, .2715)], [(-H, .2715), (-H, .140)]], B, ax, fs, Q, bw=0, facet=.045, seed=101); a = np.linspace(-H, H, 40); g = lambda a, z: s(a, z, .002); rib(g, [(-H, .143), (0, .161), (H, .143)], B, ax, .0036); rib(g, [(0, .160), (0, .20), (0, .268)], B, ax, .0032)
    for i in range(4): b = .158 - .040 * i; f = lambda a, z, i=i, b=b: s(a, z, .0045 + .0016 * i + .06 * np.maximum(z - b + .03, 0)); qp(f, [[(-H, b - .055), (0, b - .050), (H, b - .055)], [(H, b - .055), (H, b - .004)], [(H, b - .004), (.5, b + .004)], [(.5, b + .004), (0, b + .024)], [(0, b + .024), (-.5, b + .004)], [(-.5, b + .004), (-H, b - .004)], [(-H, b - .004), (-H, b - .055)]], B, ax, fs, Q if i % 2 == 0 else QC, bw=.0060, bh=.0022, th=.004, step=.012, seed=103 + i); stud(f, [(1.25, b - .020), (-1.25, b - .020)], B, ax, .0036, .0030)
    h = lambda a, y: np.stack([x0 + np.sin(a) * (.053 + .10 * np.maximum(y - .10, 0)), y + 0 * a, -.016 - np.cos(a) * (.072 - .16 * np.maximum(y - .05, 0))], -1); qp(h, [[(-1.7, .118), (0, .156), (1.7, .118)], [(1.7, .118), (1.7, .014)], [(1.7, .014), (0, .014), (-1.7, .014)], [(-1.7, .014), (-1.7, .118)]], B, ax, (.060, 1.), Q, bw=.0070, step=.012, seed=110); grow((x0 + .056, .085, -.040), (.85, .45, -.35), [(0, 0, 0, .2, .058, .0105), (.016, -.012, .4, -.2, .040, .008), (-.016, -.004, -.4, 0, .042, .008)], B, 46, .012)
    z = np.linspace(-.075, .266, 40); A, B_ = np.stack([x0 + .003 + wd(z) + .004, 0 * z + .008, z], 1), np.stack([x0 + .003 - wd(z) - .004, 0 * z + .008, z], 1)[::-1]; loop = np.vstack([A, B_, A[:1]]); add(tube(loop, .0065, QR, 8, r2=.004, up=(0, 1, 0)), B); c_ = loop.mean(0); P = np.stack([c_ + (loop - c_) * t for t in ls(5)], 1) * [1, 0, 1] + V3(0, .004, 0); add(grid(P, 'blackstrap'), 'footc')

# ============================================================ SWORD: origin in the right fist, blade along +z
def sword():
    B = 'qsword'; g = np.random.default_rng(8)
    # two edges of their own: narrow and notched at the root, broadest past the middle, then a long slanting point
    E1 = [(.085, .021), (.200, .023), (.232, .022), (.240, .034), (.300, .036), (.330, .031), (.520, .035), (.700, .043), (.830, .045), (.930, .036), (1.030, .020), (1.105, .002)]; E2 = [(.085, .021), (.300, .024), (.420, .0245), (.428, .0325), (.600, .034), (.760, .037), (.880, .034), (.990, .021), (1.105, -.001)]
    z = np.unique(np.concatenate([np.linspace(.085, 1.105, 150), [p[0] for p in E1 + E2]])); y1, y2 = np.interp(z, *zip(*E1)), -np.interp(z, *zip(*E2)); th = np.interp(z, [.085, .5, .95, 1.105], [.0082, .0068, .0056, .0006]); mid = (y1 + y2) / 2; hw = (y1 - y2) / 2
    chip = lambda n: 1 - .05 * (np.interp(z, np.linspace(.085, 1.105, n), g.uniform(0, 1, n)) > .80); y1, y2 = mid + (y1 - mid) * chip(60), mid + (y2 - mid) * chip(50); P = lambda x, y: np.stack([x + 0 * z, y + 0 * z, z], 1)
    for s in (1, -1):
        rows = [(P(0, y1), 'chrome'), (P(s * th * .55, mid + hw * .76), 'qblade'), (P(s * th, mid + hw * .34), 'qblade_dark'), (P(s * th * .74, mid + hw * .24), 'qblade_dark'), (P(s * th * .74, mid - hw * .24), 'qblade_dark'), (P(s * th, mid - hw * .34), 'qblade'), (P(s * th * .55, mid - hw * .76), 'chrome'), (P(0, y2), '')]
        for (a, m), (b, _) in zip(rows, rows[1:]): R = np.stack([a, b] if s < 0 else [b, a], 1); add(kn.flat(shift(grid(R, m))), B)
        for y in (.34, -.34): add(tube(P(s * th, mid + hw * y)[:-3], .0005, 'chrome', 5), B)
    # hilt: a block over the root, one arm that sweeps up into a square head, one that runs down along the blade
    box = lambda p, w, h, mat=BZ, up=(1, 0, 0): add(kn.flat(shift(tube(np.asarray(p, float), np.asarray(w, float) * 1.414, mat, 4, r2=np.asarray(h, float) * 1.414, up=up, phase=pi / 4))), B)
    box([(0, 0, .056), (0, 0, .064), (0, 0, .092), (0, 0, .125), (0, 0, .150)], [.0125, .0160, .0170, .0145, .0110], [.020, .027, .030, .020, .010])
    p = spline([(0, .018, .074), (0, .058, .070), (0, .098, .084), (0, .128, .098)], 16); box(p, np.interp(ls(16), [0, 1], [.0140, .0115]), np.interp(ls(16), [0, 1], [.0165, .0115])); d = unit(p[-1] - p[-3]); q = p[-1]; box([q - d * .002, q + d * .003, q + d * .030, q + d * .034], [.0130, .0165, .0165, .0135], [.0140, .0185, .0185, .0150])
    p = spline([(0, -.018, .074), (0, -.052, .076), (0, -.082, .104), (0, -.092, .160), (0, -.086, .215)], 24); box(p, np.interp(ls(24), [0, .7, 1], [.0140, .0110, .0085]), np.interp(ls(24), [0, .5, .85, 1], [.0165, .0120, .0095, .0125])); d = unit(p[-1] - p[-3]); box([p[-1] - d * .002, p[-1] + d * .003, p[-1] + d * .014, p[-1] + d * .017], [.0095, .0120, .0120, .0095], [.0120, .0150, .0150, .0120])
    for s in (1, -1):      # chased triangles and lines on the bronze
        for y0, y1_, z0 in ((.034, .046, .071), (.056, .068, .0705), (.078, .090, .076)): add(tube(np.array([(s * .0152, y0, z0 + .007), (s * .0150, (y0 + y1_) / 2, z0 - .006), (s * .0146, y1_, z0 + .008)]), .0008, GR, 5), B)
        add(tube(np.array([(s * .0176, -.018, .070), (s * .0176, 0, .098), (s * .0176, .018, .070)]), .0011, GR, 6), B); add(tube(np.array([(s * .0172, -.013, .104), (s * .0158, 0, .128), (s * .0172, .013, .104)]), .0009, GR, 6), B)
        for sy in (.018, -.018): add(orient(dome(.0030, .0024, 12, 4) | {'mat': GR}, (s * .0166, sy, .084), (s, 0, 0)), B)
    # grip wound with pale cord, bronze pommel
    zz = np.linspace(.060, -.112, 60); gr = .0122 + .0018 * np.sin(ls(60) * pi); add(shift(tube(np.stack([0 * zz, 0 * zz, zz], 1), gr, LP, 20, r2=gr * 1.12, up=(1, 0, 0))), B); t = ls(900); a = t * 2 * pi * 21; add(tube(np.stack([np.cos(a) * (.0126 + .0018 * np.sin(t * pi)), np.sin(a) * (.0140 + .0020 * np.sin(t * pi)), .052 - .158 * t], 1), .0030, LP, 7, r2=.0016), B)
    for q in (.056, -.108): add(xform(torus(.0155, .0030, BZ, 36, 8), t=(0, 0, q)), B)
    box([(0, 0, -.108), (0, 0, -.116), (0, 0, -.142), (0, 0, -.152)], [.0120, .0185, .0185, .0110], [.0130, .0215, .0215, .0130])
def build():
    head(); torso(); skirt(); tabard(); shoulder(); arm(); forearm(); hand(); leg(); shin(); foot(); sword(); return armorlib.PARTS, BONES
if __name__ == '__main__':
    import pickle, time; t = time.time(); armorlib.PARTS.clear(); parts, bones = build(); tot = {}
    for m in parts: tot[m['bone']] = tot.get(m['bone'], 0) + len(m['F'])
    print(tot, 'quads', sum(tot.values()), f'{time.time() - t:.0f}s'); print('NaN in', [(m['bone'], m['mat']) for m in parts if not np.isfinite(m['V']).all()])
    merged = {}
    for m in parts: merged.setdefault((m['bone'], m['mat']), []).append(m)
    out = []
    for (b, mat), ms in merged.items(): N = np.concatenate([kn.flat_normals(m) if m.get('flat') else normals(m) for m in ms]); j = join(ms); out.append(dict(bone=b, mat=mat, V=j['V'].astype(np.float32), F=j['F'].astype(np.int32), UV=j['UV'].astype(np.float32), N=N.astype(np.float32)))
    pickle.dump(dict(parts=out, bones={k: list(map(float, v)) for k, v in bones.items()}), open(sys.argv[1], 'wb'))
