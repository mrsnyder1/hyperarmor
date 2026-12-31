"""The emerald knight: polished green marble in rose-gold rims with raised acanthus scrolls, mail between the plates, embroidered tabard and cape, a sword of green stone and a great shield. usage: emerald.py out.pkl
Same joints and space as the other suits, whose surfaces and cutting tools it borrows."""
import sys, numpy as np
from armorlib import *
import armorlib, samurai as sm, knight as kn, black as bk, scrolls as sc
from samurai import SH, EL, WR, HI, KN, AN, tor, cyl, orient
from knight import tk, hip, PANELS
E, ED, EV, G, GR, L, ML, U = 'emerald', 'emerald_dark', 'emerald_vein', 'rosegold', 'rosegoldrim', 'umber', 'darkmail', 'void'; rad = np.radians; pi = np.pi
BONES = {k: v for k, v in kn.BONES.items() if k != 'greatsword'}; BONES.update(emsword=V3(0, 0, 0), emshield=V3(0, 0, 0), cape=V3(0, 1.425, -.165), tabard=V3(0, .93, .15))
ls = lambda n: np.linspace(0, 1, n); FLAT = bk.FLAT; shift = bk.shift
def pl(f, nu, nv, bone, axis, r=.0030, mat=E, th=.0038, closed=False, edges='all', rimmat=GR): bk.pl(f, nu, nv, bone, axis, r, mat, th, closed, edges, rimmat)
def free(f, segs, bone, axis, step=.011, r=.0032, mat=E, th=.0040, rimmat=GR, **k): bk.free(f, segs, bone, axis, step, r, mat, th, rimmat=rimmat, **k)
def rib(f, pts, bone, axis, r=.0028, mat=GR, lift=.0010, n=60, taper=False): kn.line(f, pts, bone, axis, r, mat, lift, n, taper)
def stud(f, uv, bone, axis, r=.0042, h=.0036): bk.stud(f, uv, bone, axis, r, h, GR)
def orn(f, strokes, bone, axis, scale, at=(0, 0), k=1., a=0., lift=.0006, th=.62, mirror_=False, mat=GR):
    """raised gold scrollwork: strokes in metres laid on surface f around the surface point 'at'; scale = metres per unit of u and of v"""
    out = []
    for st in ([strokes, sc.flip(strokes)] if mirror_ else [strokes]):
        for q, w in sc.move(st, k=k, a=a):
            uv = np.asarray(at, float) + q / np.asarray(scale, float); p = kn.at(f, uv); N = kn.normal_at(f, uv, axis); c = len(q); out.append(tube(p + N * (lift + np.minimum(w, .0030)[:, None] * .15), np.maximum(w * th, .0004), mat, 7, r2=np.maximum(w, .0005), up=N))
    add(out, bone)
def mailskin(f, nu, nv, bone, axis, keep=None, size=.0052): add(sm.mail(f, nu, nv, axis, ML, keep=keep, size=size), bone)
def buckle(P, N, up, w, h, bone): bk.buckle(P, N, up, w, h, bone); armorlib.PARTS[-1]['mat'] = armorlib.PARTS[-2]['mat'] = GR
def strap(p, N, w, bone, th=.0030):
    """a leather strap along p, N its outward side, with stitched edges"""
    B_ = unit(np.cross(unit(np.gradient(p, axis=0)), N)); P = np.stack([p + B_ * x * w + N * (.0008 * (1 - x * x)) for x in np.linspace(-1, 1, 5)], 1); m = sheet(P, th, L, None); q = sheet(P, -th, L, None); add(m if ((m['V'][:P.size // 3] - p.repeat(5, 0)) * N.repeat(5, 0)).sum() >= 0 else q, bone)
    for x in (-.82, .82): add(tube(p + B_ * x * w + N * .0012, .0007, 'thread', 5), bone)
def star(P, N, r, bone, up=(0, 1, 0)):
    """a square stone on its point, in a leaf-shaped setting"""
    a = np.arange(4) * pi / 2; V = np.vstack([np.stack([np.sin(a) * r, 0 * a, np.cos(a) * r], 1), np.stack([np.sin(a + pi / 4) * r * .52, 0 * a + r * .34, np.cos(a + pi / 4) * r * .52], 1), [[0, r * .62, 0]]]); F = []
    for i in range(4): j = (i + 1) % 4; F += [(i, j, 4 + i, 4 + i), (4 + i, j, 4 + j, 4 + j), (4 + i, 4 + j, 8, 8)]
    F = np.array(F); n = np.cross(V[F[:, 1]] - V[F[:, 0]], V[F[:, 2]] - V[F[:, 0]]); fl = (n * [0, 1, 0]).sum(1) < 0; F[fl] = F[fl][:, [1, 0, 2, 2]]; g = kn.flat(mesh(V, F, V[:, [0, 2]], 'emeraldgem')); b = np.vstack([V[:4], V[:1]]) * [1.12, 1, 1.12]; add(orient([g, tube(resample(b, 33), r * .13, GR, 8, closed=True, caps=False)], P, N, up), bone)
SPR = lambda L_, w=.0026, t=5.2, leaves=((.22, 1), (.45, -1)), size=.36: sc.sprig((0, 0), pi / 2, L_, t, w, leaves, size=size, pw=1.5)

# ============================================================ HEAD: rounded great helm, one long slit, breaths on both sides of a keel
HA = (0, 1.64, .0); qa = lambda a: np.abs((a + pi) % (2 * pi) - pi)
def kh(a, y, o=0.):
    q = qa(a); y = np.asarray(y, float); up = np.clip((y - 1.682) / .163, 0, 1); k = np.sqrt(np.maximum(1 - up ** 2.1, 0)); fl = .030 * np.maximum((1.515 - y) / .055, 0) ** 1.7
    rx = np.interp(y, [1.46, 1.55, 1.65, 1.70], [.108, .110, .114, .115]) * k + o + fl; rz = np.interp(y, [1.46, 1.55, 1.65, 1.70], [.128, .131, .132, .131]) * k + o + fl; s, c = np.sin(a), np.cos(a); e = 2.35
    m = (np.abs(s / np.maximum(rx, 1e-5)) ** e + np.abs(c / np.maximum(rz, 1e-5)) ** e) ** (-1 / e); m = m + .013 * np.exp(-(q / .26) ** 1.3) * (.30 + .70 * smooth(1.70, 1.60, y)) * k; return np.stack([s * m, y + 0 * m, c * m + .002], -1)
SLIT = 1.660
def head():
    B = 'head'; hs = (.128, 1.)
    add(sdf_mesh(lambda X, Y, Z: sd_ellipsoid(X, Y, Z, (0, 1.655, -.002), (.096, .130, .112)), (-.10, 1.52, -.12), (.10, 1.80, .12), .006, U), 'headc')
    # mail coif that spreads over the collar
    r = curve([1.425, 1.455, 1.49, 1.54], [.121, .102, .090, .092]); cf = lambda u, v, o=0.: np.stack([np.sin(u * 2 * pi) * (r(1.425 + .115 * v) + o), 1.425 + .115 * v, np.cos(u * 2 * pi) * (r(1.425 + .115 * v) + o) * 1.02], -1); add(sheet(surf(cf, ls(61), ls(16)), .002, U, (0, 1.45, 0), closed=True), 'headc'); mailskin(lambda u, v: cf(u, v, .002), 68, 16, 'headc', (0, 1.45, 0))
    lo = lambda a: 1.470 - .016 * np.exp(-(qa(a) / .34) ** 1.5) - .008 * np.cos(2 * a) * 0 + .006 * np.sin(np.clip(qa(a) / 1.5, 0, 1) * pi); slu = lambda q: SLIT + .0135 * np.sqrt(np.maximum(1 - (q / .80) ** 2.6, 0)) - .003 * np.exp(-(q / .12) ** 2); sld = lambda q: SLIT - .0105 * np.sqrt(np.maximum(1 - (q / .80) ** 2.6, 0)) - .010 * np.exp(-(q / .13) ** 1.5)
    # dome and back in one shell; the face is left open and closed by its own plates
    top = lambda a, t: (lambda b: kh(a, b + (1.8445 - b) * np.sin(np.minimum(t, .9985) * pi / 2)))(np.where(qa(a) < .92, SLIT + .0135, SLIT)); pl(lambda u, v: top((u * 2 - 1) * pi, v), 221, 50, B, HA, 0, closed=True)
    pl(lambda u, v: (lambda a: kh(a, lerp(lo(a), SLIT + .004, v), -.0002))(.92 + (2 * pi - 1.84) * u), 161, 26, B, HA, 0)
    for s in (1, -1):
        g = lambda a, y: kh(a * s, y); q = np.linspace(0, .80, 16); q2 = np.linspace(.80, .94, 5)
        free(g, [list(zip(q, sld(q))), [(.80, SLIT), (.94, SLIT + .004)], [(.94, SLIT + .004), (.95, 1.56), (.94, float(lo(np.array([.94]))[0]))], [(x, float(lo(np.array([x]))[0])) for x in np.linspace(.94, 0, 10)], [(0, float(lo(np.array([0.]))[0])), (0, float(sld(np.array([0.]))[0]))]], B, HA, step=.007, r=0, scale=hs, seed=3)
        free(g, [list(zip(q, slu(q))), [(.80, SLIT), (.94, SLIT)], [(.94, SLIT), (.94, SLIT + .016)], [(.94, SLIT + .016), (0, SLIT + .016)], [(0, SLIT + .016), (0, float(slu(np.array([0.]))[0]))]], B, HA, step=.007, r=0, scale=hs, seed=4)
        # slit border
        for h in (slu, sld): rib(g, list(zip(q, h(q))), B, HA, .0032, lift=.0008)
        orn(g, sc.leaf((0, 0), 0., .032, .0, .0042, 3), B, HA, hs, (.79, SLIT), 1., 0.); 
        # breaths: dark slots, longer towards the keel, each in a shallow gold-free groove
        for i in range(6):
            a = .125 + .092 * i; yt, yb = 1.632 - .0012 * i ** 1.5, 1.506 + .0105 * i; y = np.linspace(yb, yt, 26); p = kh(a * s + 0 * y, y, .0003); N = kn.normal_at(g, np.stack([a + 0 * y, y], 1), HA); add(tube(p - N * .0002, .0006, 'ink', 8, r2=.0031 * np.sin(np.clip(np.linspace(.0, 1, 26) * 1., .004, .996) * pi) ** .22, up=N), B)
            for d in (-.0040, .0040): add(shift(tube(p[1:-1] + unit(np.cross(N, [0, 1, 0]))[1:-1] * d, .0005, E, 8, r2=.0012, up=N[1:-1])), B)
        # cheek edge from the temple down, V of leaves beside the breaths, forehead ogive
        rib(g, [(.96, SLIT + .020), (.985, 1.60), (.955, 1.53), (1.00, 1.492)], B, HA, .0042); rib(g, [(.965, SLIT + .018), (.62, 1.710), (.32, 1.748), (.14, 1.790), (.03, 1.828)], B, HA, .0040)
        rib(g, [(.76, 1.612), (.66, 1.565), (.50, 1.505)], B, HA, .0018, lift=.0006); orn(g, SPR(.052, .0020, -5.0, ((.3, -1),)), B, HA, hs, (.50, 1.506), 1., -.25 - pi * .92); orn(g, sc.leaf((0, 0), pi / 2 - .5, .036, .3, .0034, 3), B, HA, hs, (.755, 1.608)); [orn(g, sc.leaf((0, 0), pi / 2 - .5, .015, .8, .0018, 1), B, HA, hs, (x, y)) for x, y in ((.70, 1.585), (.60, 1.538))]
        # lyre of scrolls on the forehead
        orn(g, sc.sprig((0, 0), .25, .085, 3.7, .0024, ((.30, -1), (.52, -1)), size=.26, pw=1.1), B, HA, hs, (.05, 1.690)); orn(g, SPR(.040, .0020, 5.6, ()), B, HA, hs, (.06, 1.700), 1., -pi * .86)
        orn(g, sc.leaf((0, 0), pi / 2, .026, -.6, .0030, 2), B, HA, hs, (.98, 1.500), 1., .8)
        P = kh(np.array([1.06 * s]), np.array([SLIT + .012]), .001)[0]; N = kn.normal_at(kh, np.array([[1.06 * s, SLIT + .012]]), HA)[0]; add(orient([shift(revolve([(.0125, -.002), (.0125, .003), (.010, .006), (.006, .0065), (0, .0085)], E, 28)), xform(bk.ringm(.0118, .0020, GR), t=(0, .003, 0))], P, N), B)
        orn(lambda a, y: kh(a * s, y), sc.candelabra(.12, .0030, 2), B, HA, (.125, 1.), (1.75, 1.505)); rib(g, [(1.35, 1.655), (1.42, 1.58), (1.36, 1.485)], B, HA, .0030); rib(g, [(1.0, SLIT + .018), (1.9, SLIT - .004), (pi, SLIT - .010)], B, HA, .0036)
    a = np.linspace(-pi, pi, 160); p = kh(a, lo(a), .0008); p[-1] = p[0]; add(tube(p, .0044, GR, 10, closed=True, caps=False), B); pin = surf(lambda u, v: kh((u * 2 - 1) * pi, lo((u * 2 - 1) * pi) + .030 * v, -.0052), ls(121), ls(8)); add(sheet(pin, .001, G, None), B)
    y = np.linspace(1.632, 1.462, 40); add(tube(kh(0 * y, y, .0006), .0030, GR, 8, r2=.0026), B); y = np.linspace(SLIT + .012, 1.838, 50); add(tube(kh(0 * y, y, .0006), .0024, GR, 8), B); orn(kh, sc.leaf((0, 0), -pi / 2, .034, 0., .0052, 3), B, HA, hs, (0, 1.648))
    orn(kh, sc.leaf((0, 0), pi / 2, .040, 0., .0050, 3), B, HA, hs, (0, 1.712)); orn(kh, sc.leaf((0, 0), pi / 2, .030, 0., .0044, 2), B, HA, hs, (0, 1.480))
    t = ls(16); add(shift(tube(np.stack([0 * t, 1.838 + .052 * t, .010 * (1 - t)], 1), .0092 * (1 - t) ** .75 + .0006, G, 14)), B); add(orient([shift(revolve(spline(np.c_[np.array([(.024, 0), (.022, .007), (.013, .010), (.010, .014)]), np.zeros(4)], 20)[:, :2], E, 36)), xform(bk.ringm(.0235, .0026, GR), t=(0, .001, 0))], (0, 1.836, .008), (0, 1, .10)), B)
    y = np.linspace(1.838, 1.480, 60); add(tube(kh(0 * y + pi, np.minimum(y, 1.838), .0008), .0034, GR, 8), B)

# ============================================================ TORSO
TA = (0, 1.2, 0); TS = (.19, 1.)
def torso():
    B = 'body'; add(sheet(surf(lambda u, v: tor(u * 2 * pi, .93 + .49 * v, -.004 - .035 * smooth(.86, 1, v)), ls(97), ls(50)), .003, U, TA, closed=True), 'bodyc'); add(revolve([(.120, 1.405), (.090, 1.430), (.075, 1.450), (.068, 1.50)], U, 48), 'bodyc'); arm_ = lambda u, v: (qa(u * 2 * pi) > .85) & (qa(u * 2 * pi) < 2.35)
    mailskin(lambda u, v: tor(u * 2 * pi, 1.16 + .27 * v, .006), 132, 33, 'bodyc', TA, arm_, .0056)
    neck = [(0, 1.392), (.30, 1.402), (.62, 1.428), (.86, 1.438)]; ch = lambda a, y: tk(a, y, .0070)
    mir = lambda q: [(-x, y) for x, y in q[::-1]]; side_ = [(.86, 1.438), (1.02, 1.385), (1.10, 1.32), (1.50, 1.262)]; low_ = [(1.54, 1.165), (1.1, 1.132), (.55, 1.142), (0, 1.172)]
    free(ch, [mir(neck)[:-1] + neck, side_, [(1.50, 1.262), (1.54, 1.165)], low_[:-1] + mir(low_), [(-1.54, 1.165), (-1.50, 1.262)], mir(side_)], B, TA, step=.012, r=.0036, scale=TS, seed=30, th=.005)
    f0 = lambda a, y: tk(a, y, .0045); t_ = [(0, 1.166), (.16, 1.128), (.40, 1.136), (.95, 1.124), (1.54, 1.146)]; free(f0, [mir(t_), t_, [(1.54, 1.146), (1.54, .985)], [(1.54, .985), (0, .985), (-1.54, .985)], [(-1.54, .985), (-1.54, 1.146)]], B, TA, step=.013, r=.0036, scale=TS, open_=(2, 3, 4), seed=31)
    for s in (1, -1):
        f = lambda a, y: f0(a * s, y); orn(f, SPR(.095, .0032, -5.2), B, TA, TS, (.055, 1.045)); orn(f, SPR(.12, .0034, 5.4, ((.2, 1), (.4, -1), (.6, 1))), B, TA, TS, (.52, 1.042), 1., 1.0); orn(f, SPR(.10, .0030, -5.4), B, TA, TS, (.62, 1.047), 1., 1.3)
        b = lambda a, y: tk((pi - a) * s, y, .005); free(b, [[(0, 1.425), (.45, 1.430), (.80, 1.422)], [(.80, 1.422), (1.02, 1.35), (1.16, 1.29), (1.62, 1.255)], [(1.62, 1.255), (1.62, .985)], [(1.62, .985), (0, .985)], [(0, .985), (0, 1.425)]], B, TA, step=.016, r=.0034, scale=(.18, 1.), open_=(4, 2), seed=33); orn(b, SPR(.17, .0042, 5.3, ((.18, 1), (.36, -1), (.55, 1))), B, TA, (.18, 1.), (.10, 1.21), 1., -.2); orn(b, SPR(.13, .0036, -5.3), B, TA, (.18, 1.), (.16, 1.20), 1., 2.6)
        rib(b, [(.05, 1.18), (.5, 1.13), (1.6, 1.12)], B, TA, .0034)
    # the great clasp left of the middle, from which bars run down to the left hip, tendrils between them
    for pts, r in (([(-.04, 1.330), (.12, 1.296), (.55, 1.225), (1.05, 1.150)], .0048), ([(-.05, 1.300), (.10, 1.262), (.42, 1.205), (.82, 1.146)], .0048), ([(.42, 1.404), (.52, 1.330), (.90, 1.240), (1.36, 1.160)], .0046), ([(.95, 1.352), (.98, 1.318), (1.14, 1.270), (1.42, 1.215)], .0036), ([(-.06, 1.330), (-.42, 1.290), (-.95, 1.180)], .0044), ([(-.07, 1.300), (-.30, 1.240), (-.55, 1.146)], .0040), ([(-.44, 1.405), (-.50, 1.33), (-.95, 1.25), (-1.38, 1.165)], .0042)): rib(ch, pts, B, TA, r, GR, .0014)
    for at_, L_, t, a, w in (((.02, 1.335), .105, 5.6, .75, .0040), ((.02, 1.335), .085, -5.4, -.35, .0036), ((-.02, 1.33), .095, -5.6, -.85, .0036), ((.24, 1.275), .080, -5.2, .9, .0030), ((.42, 1.250), .085, 5.4, .45, .0030), ((.60, 1.217), .075, -5.4, 1.2, .0028), ((.24, 1.232), .080, 5.4, 2.6, .0030), ((.45, 1.200), .070, -5.4, 2.9, .0028), ((.12, 1.255), .085, 5.2, 3.0, .0030), ((-.12, 1.290), .085, -5.4, -2.7, .0030), ((-.30, 1.310), .080, 5.4, -.7, .0030), ((-.48, 1.275), .085, -5.3, -1.0, .0030), ((-.60, 1.240), .075, 5.4, -2.5, .0028), ((-.36, 1.225), .070, 5.4, -2.3, .0026), ((.58, 1.318), .080, 5.4, .3, .0030), ((.66, 1.300), .070, -5.4, 1.5, .0028), ((.78, 1.262), .075, 5.4, 2.4, .0028), ((1.02, 1.215), .065, -5.4, 1.3, .0026), ((-.60, 1.325), .080, -5.4, -.4, .0030), ((-.80, 1.285), .070, 5.4, -1.9, .0028), ((-.02, 1.23), .070, 5.4, .2, .0026), ((-.05, 1.215), .060, 5.4, 3.4, .0024)):
        orn(ch, SPR(L_, w, t, ((.20, np.sign(t)), (.42, -np.sign(t)), (.6, np.sign(t)))), B, TA, TS, at_, 1., a)
    [orn(ch, sc.leaf((0, 0), pi / 2, l_, b_, w_, 3), B, TA, TS, (-.05, 1.312), 1., a_, lift=.0024, th=.8) for l_, b_, w_, a_ in ((.062, .5, .0095, .55), (.056, -.5, .0085, -.6), (.050, .3, .0085, 2.6), (.050, -.3, .0085, -2.5))]; P = ch(np.array([-.05]), np.array([1.312]))[0]; N = kn.normal_at(ch, np.array([[-.05, 1.312]]), TA)[0]; add(orient([shift(revolve([(.0125, -.002), (.0120, .006), (.0085, .0095), (0, .0115)], E, 32)), xform(bk.ringm(.0125, .0026, GR), t=(0, .004, 0))], P, N), B)
    # strap with a buckle on the left flank
    a = np.linspace(.92, 1.62, 24); f = lambda a, y: tk(a, y, .013); q = np.stack([a, 1.222 - .030 * (a - .92)], 1); p = kn.at(f, q); N = kn.normal_at(f, q, TA); strap(p, N, .0120, B); buckle(p[8] + N[8] * .003, N[8], (0, 1, 0), .011, .0155, B); stud(f, [(1.38, 1.208), (1.5, 1.204)], B, TA, .0034)
    # sash of cloth between breast and belly
    P = np.stack([tk(np.linspace(-1.5, 1.5, 81), 1.142 + h - .020 * np.cos(np.linspace(-1.5, 1.5, 81) * 1.2) * 0 + .018 * np.exp(-(np.linspace(-1.5, 1.5, 81) / .35) ** 2), .0020 + .0030 * (1 - (h / .024) ** 2)) for h in np.linspace(-.024, .024, 9)], 1); add(sheet(P, .002, 'greencloth', TA), B)
    # gorget
    r = curve([1.385, 1.42, 1.450, 1.470], [.192, .164, .143, .137]); w = lambda u: u * 2 * pi; dip = lambda a: np.exp(-(qa(a) / .6) ** 2); col = lambda a, y, o=0.: np.stack([np.sin(a) * (r(y) + o), y + 0 * a, np.cos(a) * (r(y) + o) * .90 + .004], -1); pl(lambda u, v: col(w(u), lerp(1.388 - .010 * dip(w(u)), 1.464 - .020 * dip(w(u)), v)), 97, 14, B, (0, 1.36, 0), .0036, closed=True)
    for x in (.42, 1.0, 1.7, 2.5): [orn(lambda a, y: col(a * s, y, .001), SPR(.050, .0022, 5.2, ((.3, 1),)), B, (0, 1.36, 0), (.15, 1.), (x, 1.402), 1., 1.1) for s in (1, -1)]
    # belts: one level, with a ring buckle in front; one slanting to the left hip with engraved plates
    a = np.linspace(-pi, pi, 161); yf = lambda a: 1.000 + 0 * a; o = .0165; P = np.stack([tk(a, yf(a) + h, o + .0012 * (1 - (h / .019) ** 2)) for h in np.linspace(-.019, .019, 6)], 1); add(sheet(P, .0042, L, TA, closed=True), B); bf = lambda a, y: tk(a, y, o + .0012)
    for h in (-.0165, .0165): p = tk(a, yf(a) + h, o + .0010); p[-1] = p[0]; add(tube(p, .0007, 'thread', 5, closed=True, caps=False), B)
    for x in (.42, 1.02, 1.75, -.45, -1.05, -1.75, 2.6, -2.6): free(lambda u, y: tk(x + u, y, o + .0030), [[(-.075, 1.022), (.075, 1.022)], [(.075, 1.022), (.065, 1.0), (.075, .978)], [(.075, .978), (-.075, .978)], [(-.075, .978), (-.065, 1.0), (-.075, 1.022)]], B, TA, step=.007, r=.0011, mat=L, rimmat=L, scale=TS, seed=36); stud(lambda u, y: tk(x + u, y, o + .0032), [(-.045, 1.010), (.045, 1.010), (-.045, .990), (.045, .990)], B, TA, .0022, .0020)
    for x in (.72, -.75, 1.4, -1.4): P0 = bf(np.array([x]), np.array([1.0]))[0]; star(P0 + unit(P0 * [1, 0, 1]) * .001, unit(P0 * [1, 0, 1]), .0145, B)
    P0 = bf(np.array([.03]), np.array([1.0]))[0]; add(orient([xform(bk.ringm(.0255, .0036, GR), t=(0, .004, 0)), tube(np.array([(-.024, .006, 0), (0, .009, 0), (.026, .007, 0)]), .0024, GR, 8)], P0, (0, 0, 1)), B); star(P0 + V3(0, 0, .004), (0, 0, 1), .0125, B)
    a = np.linspace(.07, 1.75, 70); yb = lambda a: .990 - .118 * np.clip(a / 1.35, 0, 1.4) ** 1.05; f = lambda a, y: hip(a, np.minimum(y, .958), .010 + .024 * smooth(.09, .30, a) + .010 * np.sin(np.clip(a / 1.7, 0, 1) * pi)) * [1, 0, 1] + np.stack([0 * a, y + 0 * a, 0 * a], -1); q = np.stack([a, yb(a)], 1); p = kn.at(f, q); N = unit(p * [1, 0, 1]); strap(p, N, .0165, B, .004)
    fr = lambda s_, w_: (lambda i: p[i] + N[i] * .0035)(int(s_ * 69))
    for s_ in (.12, .27): i = int(s_ * 69); star(p[i] + N[i] * .002, N[i], .0135, B, up=unit(p[i + 1] - p[i - 1]))
    for s_, l in ((.42, .036), (.56, .032)):
        i = int(s_ * 69); T = unit(p[i + 1] - p[i - 1]); H = np.cross(N[i], T); C = p[i] + N[i] * .0075; ff = lambda x, y: C + np.multiply.outer(x, T) + np.multiply.outer(y, H) + np.multiply.outer(-6 * x ** 2, N[i]); free(ff, [[(-l, 0), (-l * .8, .019), (l * .8, .021)], [(l * .8, .021), (l, 0)], [(l, 0), (l * .8, -.021), (-l * .8, -.019)], [(-l * .8, -.019), (-l, 0)]], B, C - N[i], step=.006, r=.0016, mat=G, scale=(1., 1.), seed=39)
        for m in (1, -1): [orn(lambda x, y: ff(x, y * m), SPR(l * 1.25, .0016, tt, ((.35, 1),)), B, C - N[i], (1., 1.), (x0, .001), 1., aa) for x0, tt, aa in ((-l * .7, 5., 1.2), (l * .1, 5., 1.2))]
    stud(f, [(x, float(yb(np.array([x]))[0])) for x in (1.22, 1.36, 1.50, 1.64)], B, TA, .0036)

# ============================================================ HIPS
ZF = bk.ZF
def tabard():
    f = lambda u, v: (lambda x: np.stack([x * (.094 + .010 * v), .930 - .80 * (1 - .085 * np.abs(x)) * v, ZF + .002 + .020 * v + .004 * np.sin(x * 5) * v], -1))(u * 2 - 1); P = surf(f, ls(33), ls(60)); m = sheet(P, .003, 'emtabard', (0, .6, 0)); x = np.clip((P[..., 0] / (.094 + .010 * ls(60)[None]) + 1) / 2, 0, 1); y = (.930 - P[..., 1]) / .80; uv = np.stack([x, y], -1).reshape(-1, 2); k = len(uv); m['UV'][:k] = uv; m['UV'][k:2 * k] = uv; m['UV'][2 * k:] = [.5, .3]; add(m, 'tabard')
def skirt():
    ax = (0, .8, 0)
    for k, d in enumerate(PANELS): a = np.array([rad(d)]); BONES[f'kz{k}'] = hip(a, np.array([.962]), -.012)[0]
    # small shield before the tabard
    sh = lambda x, y: np.stack([x, y + 0 * x, ZF + .022 + .030 * np.clip((.95 - y) / .4, 0, 1) - 3.2 * x ** 2], -1); SA = (0, .78, 0)
    free(sh, [[(-.050, .925), (-.030, .905), (0, .878)], [(0, .878), (.030, .905), (.050, .925)], [(.050, .925), (.066, .890), (.078, .858)], [(.078, .858), (.060, .770), (.045, .705)], [(.045, .705), (.022, .672), (0, .645)], [(0, .645), (-.022, .672), (-.045, .705)], [(-.045, .705), (-.060, .770), (-.078, .858)], [(-.078, .858), (-.066, .890), (-.050, .925)]], 'kz0', SA, step=.008, r=.0042, th=.005, scale=(1., 1.), seed=40)
    orn(sh, sc.candelabra(.165, .0044, 2), 'kz0', SA, (1., 1.), (0, .680)); g = lambda x, y: sh(x, np.minimum(y, .96)); free(lambda x, y: sh(x, y) - V3(0, 0, .004), [[(-.050, .965), (.050, .965)], [(.050, .965), (.044, .930), (0, .892)], [(0, .892), (-.044, .930), (-.050, .965)]], 'kz0', SA, step=.008, r=.0034, scale=(1., 1.), seed=48)
    # mail behind and on both sides, over dark cloth
    for k, w, y1 in ((3, .125, .50),):
        g = lambda u, v, o=0.: np.stack([(u - .5) * -2 * w, .958 - (.958 - y1) * v + 0 * u, BONES['kz3'][2] - .010 - o - .040 * v + .030 * np.abs(2 * u - 1) ** 2 - .004 * np.sin(u * 16) * v], -1); add(sheet(surf(g, ls(33), ls(30)), .002, U, ax), 'kz3'); mailskin(lambda u, v: g(u, v, .003), 27, 52, 'kz3', ax, size=.0064)
    for s, ks in ((1, (1, 2)), (-1, (5, 4))):
        b1, b2 = f'kz{ks[0]}', f'kz{ks[1]}'
        for b, d0, d1, y1 in ((b1, 25, 100, .52), (b2, 96, 168, .53)):
            g = lambda u, v, o=0.: hip(rad(d0 + (d1 - d0) * u) * s, .960 - (.960 - y1) * v + .05 * (1 - u) * v * (b == b1) * 0, -.006 + o + .004 * np.sin(u * 14 + v * 3) * v); add(sheet(surf(g, ls(41), ls(34)), .002, U, ax), b); mailskin(lambda u, v: g(u, v, .003), int((d1 - d0) * .37), 50, b, ax, size=.0064)
        # upper lame with hanging straps, then the great tasset, ridge down its middle
        f = lambda d, y: hip(rad(d) * s, y, .016); fs = (.0045, 1.); free(f, [[(16, .982), (60, .985), (112, .985)], [(112, .985), (110, .925)], [(110, .925), (66, .905), (30, .912)], [(30, .912), (20, .940), (16, .982)]], b1, ax, step=.012, scale=fs, seed=41); orn(f, SPR(.075, .0028, -5.3), b1, ax, fs, (34, .945), 1., 1.2); orn(f, SPR(.070, .0026, 5.3), b1, ax, fs, (58, .940), 1., 1.4)
        t = lambda d, y: hip(rad(d) * s, y, .012 + .012 * np.exp(-((d - 52) / 7) ** 2) * smooth(.92, .80, y) + .012 * np.sin(np.clip((d - 22) / 92, 0, 1) * pi))
        free(t, [[(30, .893), (62, .886), (108, .905)], [(108, .905), (112, .78), (104, .655)], [(104, .655), (78, .626), (54, .612)], [(54, .612), (46, .655), (30, .690)], [(30, .690), (24, .735), (31, .790)], [(31, .790), (24, .845), (30, .893)]], b1, ax, step=.011, r=.0042, th=.005, scale=fs, seed=42, mat=E); rib(t, [(51, .880), (50, .78), (50, .70), (53, .622)], b1, ax, .0036); rib(t, [(54, .74), (62, .68), (84, .645)], b1, ax, .0028, G)
        orn(t, sc.candelabra(.215, .0058, 3), b1, ax, fs, (82, .665)); orn(t, SPR(.120, .0044, -5.2, ((.2, -1), (.4, 1), (.6, -1))), b1, ax, fs, (58, .720), 1., .2); orn(t, SPR(.105, .0040, 5.3, ((.2, 1), (.4, -1))), b1, ax, fs, (46, .752), 1., -.9); orn(t, SPR(.110, .0040, 5.4, ((.2, 1), (.45, -1))), b1, ax, fs, (58, .835), 1., .9); orn(t, SPR(.090, .0036, -5.4), b1, ax, fs, (44, .800), 1., -.2); stud(t, [(40, .735), (39, .718), (62, .640), (100, .69), (36, .872), (102, .885)], b1, ax, .0048)
        for d in (44, 78):
            P = [f(np.array([float(d)]), np.array([y]))[0] + unit(f(np.array([float(d)]), np.array([y]))[0] * [1, 0, 1]) * e for y, e in ((.945, .004), (.915, .008), (.885, .014), (.862, .012))]; p = spline(P, 20); N = np.repeat(unit(P[1] * [1, 0, 1])[None], 20, 0); strap(p, N, .0080, b1); free(lambda x, y: P[0] + N[0] * .003 + np.multiply.outer(x, unit(np.cross([0, 1, 0], N[0]))) + np.multiply.outer(y, V3(0, 1, 0)), [[(-.017, .013), (.017, .013)], [(.017, .013), (.009, -.017)], [(.009, -.017), (-.009, -.017)], [(-.009, -.017), (-.017, .013)]], b1, P[0] - N[0], step=.006, r=.0014, mat=G, scale=(1., 1.), seed=44); add(orient([bk.ringm(.0105, .0020, GR)], P[1] + N[0] * .003, N[0]), b1); stud(f, [(d, .945)], b1, ax, .0)
        # rear tasset
        f = lambda d, y: hip(rad(d) * s, y, .011); free(f, [[(112, .975), (136, .980), (160, .975)], [(160, .975), (158, .80)], [(158, .80), (138, .735), (116, .775)], [(116, .775), (112, .975)]], b2, ax, step=.014, scale=fs, seed=51, mat=E); orn(f, sc.candelabra(.15, .0040, 2), b2, ax, fs, (136, .775)); stud(f, [(118, .955), (154, .955)], b2, ax)

# ============================================================ ARMS (left)
def shoulder():
    B = 'sode'; ax = (.205, 1.33, SH[2]); Q = [-1, -.6, -.25, 0, .25, .6, 1]; c3 = lambda x, y, z: (curve(Q, x), curve(Q, y), curve(Q, z)); inn = c3([.150, .128, .114, .108, .112, .118, .128], [1.330, 1.445, 1.490, 1.502, 1.492, 1.440, 1.345], [-.120, -.098, -.045, 0, .052, .108, .142]); out = c3([.325, .345, .366, .372, .362, .338, .285], [1.290, 1.385, 1.440, 1.452, 1.432, 1.366, 1.292], [-.095, -.082, -.040, 0, .044, .085, .112])
    def P_(q, s, o=0.):
        a, b = np.stack([c(q) for c in inn], -1), np.stack([c(q) for c in out], -1); w = np.sin(pi * np.clip(s, 0, 1) ** .85); p = a + (b - a) * np.asarray(s)[..., None]; p[..., 1] += w * .030 * (1 - .6 * np.abs(q)); p[..., 2] += z0 + np.sign(q) * w * .020 * np.abs(q) ** 1.3; p[..., 0] += .012 * w * np.abs(q); return p + o * unit(p - np.array(ax))
    z0 = SH[2]; g = lambda q, s: P_(q, s, .0008); ss = (.15, .23)
    pl(lambda u, s: P_(u * 2 - 1, s), 111, 46, B, ax, .0046, th=.0046)
    # a broad ridge of gold divides front and side, scrolls on both
    for q0 in (1, -1): rib(g, [(q0 * .02, .985), (q0 * .20, .72), (q0 * .52, .52), (q0 * .97, .40)], B, ax, .0046, lift=.0018)
    for q0 in (1, -1):
        h = lambda q, s: g(q * q0, s); orn(h, SPR(.120, .0044, 5.3, ((.18, 1), (.36, -1), (.55, 1))), B, ax, ss, (.12, .16), 1., 1.35); orn(h, SPR(.085, .0036, -5.3), B, ax, ss, (.30, .30), 1., 2.0); orn(h, sc.leaf((0, 0), pi / 2, .075, .5, .0105, 3), B, ax, ss, (.58, .66), 1., .4); orn(h, SPR(.110, .0050, 5.4, ((.2, 1), (.4, -1), (.6, 1))), B, ax, ss, (.55, .68), 1., -1.0); orn(h, SPR(.095, .0044, -5.4, ((.25, -1), (.5, 1))), B, ax, ss, (.60, .70), 1., 1.5)
    # standing neck guard (haute-piece)
    q = lambda u: -.80 + 1.52 * u; hp = lambda u, v: P_(q(u), 0 * u + .16, .001) + np.stack([-.020 * v + .012 * v ** 2, .066 * v * np.sin(np.clip(u * 1.04, 0, 1) * pi) ** .55, 0 * u], -1); pl(hp, 61, 12, B, (.40, 1.45, 0), .0042, th=.0040, mat=E)
    # side cap over the arm, drawn to a point below, two leaves of gold; then three pointed lames
    r = curve([1.10, 1.20, 1.30, 1.38, 1.44], [.080, .083, .088, .092, .070]); c = cyl(SH, r)
    for k in range(4):
        yt, yb = 1.405 - .050 * k, 1.330 - .050 * k; f = lambda u, v, k=k, yt=yt, yb=yb: (lambda a: c(a + pi / 2, lerp(yt, yb - .020 * np.exp(-(np.abs(a - .25) / .42) ** 1.4) + .014 * np.abs(a) / 1.5, v), .010 - .0050 * k + .007 * v))((u * 2 - 1) * rad(118 - 6 * k)); pl(f, 81, 12, B if k == 0 else 'arm', (SH[0], 1.25, SH[2]), .0038, edges=('v1', 'u0', 'u1'), mat=E if k % 2 == 0 else EV); stud(f, [(.06, .60), (.94, .60), (.30, .62)], B if k == 0 else 'arm', ax, .0050)
def arm():
    B = 'arm'; ax = (SH[0], 1.25, SH[2]); r = curve([1.08, 1.12, 1.18, 1.26, 1.34, 1.42, 1.45], [.050, .056, .061, .064, .065, .064, .046]); c = cyl(SH, r); add(grid(surf(lambda u, v: c(u * 2 * pi, 1.085 + .365 * v), ls(49), ls(30)), U), 'armc'); mailskin(lambda u, v: c(u * 2 * pi, 1.085 + .30 * v, .002), 46, 37, 'armc', ax, size=.0056)
def forearm():
    B = 'fore'; ax = (EL[0], 1.0, EL[2]); r = curve([.862, .885, .92, .98, 1.05, 1.10, 1.135, 1.165], [.034, .034, .038, .045, .051, .055, .056, .042]); c = cyl(EL, r); add(grid(surf(lambda u, v: c(u * 2 * pi, .862 + .305 * v), ls(49), ls(30)), U), 'forec'); mailskin(lambda u, v: c(u * 2 * pi, 1.055 + .105 * v, .002), 40, 14, 'forec', ax, size=.0056); P0 = rad(75)
    rv = curve([.862, .905, .98, 1.04, 1.085], [.0385, .042, .053, .061, .064]); v = lambda a, y, o=0.: np.stack([EL[0] + np.sin(a) * (rv(y) + .0050 + o), y + 0 * a, EL[2] + np.cos(a) * (rv(y) + .0050 + o)], -1); top = lambda a: 1.062 + .026 * np.cos(a - P0) ** 1; wa = lambda u: P0 - pi + u * 2 * pi
    pl(lambda u, t: v(wa(u), lerp(.905, top(wa(u)), t)), 97, 30, B, ax, .0036, closed=True)
    # raised outer half with long tapering lines
    o = lambda a, y: v(P0 + a, y, .0045 + .007 * np.exp(-(np.abs(a) / .75) ** 2)); free(o, [[(-1.05, 1.045), (0, 1.092), (1.05, 1.045)], [(1.05, 1.045), (1.10, .985), (.52, .930), (0, .912)], [(0, .912), (-.52, .930), (-1.10, .985), (-1.05, 1.045)]], B, ax, step=.008, r=.0032, scale=(.062, 1.), seed=61, mat=E)
    for s in (1, -1): g = lambda a, y: v(P0 + a * s, y, .0012); orn(g, SPR(.075, .0024, 5.3), B, ax, (.058, 1.), (1.35, 1.030), 1., -.5); rib(g, [(1.25, 1.040), (1.34, .985), (.75, .925)], B, ax, .0020, G); orn(g, sc.leaf((0, 0), -pi / 2, .03, .4, .0040, 2), B, ax, (.05, 1.), (.72, .930)); stud(g, [(1.7, 1.045), (1.7, .925)], B, ax, .0036)
    for y in (1.020, .950):   # straps on the inner side
        a = np.linspace(P0 + 1.75, P0 + 2 * pi - 1.75, 30); q = np.stack([a, 0 * a + y], 1); f = lambda a, y: v(a, y, .0035); p = kn.at(f, q); N = unit((p - EL) * [1, 0, 1]); strap(p, N, .0085, B, .0025); buckle(p[7] + N[7] * .003, N[7], (0, 1, 0), .008, .0105, B)
    for k in range(3): y = .918 - .014 * k; pl(lambda u, t, y=y, k=k: v(wa(u), y - .016 * t, .0035 + .0020 * k + .0022 * t), 73, 5, B, ax, .0028, closed=True, mat=E if k % 2 else ED)
    # elbow: two lames above, a cop with a rose of gold and a wing, one lame below
    K = V3(EL[0], 1.120, EL[2]); E0 = rad(118); KA = tuple(K); cp = lambda a, y, o=0.: (lambda r_: np.stack([K[0] + np.sin(E0 + a) * r_, y + 0 * a, K[2] + np.cos(E0 + a) * r_], -1))(.0695 + o + .020 * np.exp(-(np.abs(a) / .55) ** 1.6) * np.maximum(1 - np.abs(y - 1.122) / .070, 0) ** .8 - 3.2 * np.maximum(np.abs(y - 1.12) - .014, 0) ** 2)
    pl(lambda u, t: (lambda a: cp(a, 1.120 + (t * 2 - 1) * (.056 - .026 * np.minimum(np.abs(a) / 1.6, 1) ** 1.2)))((u * 2 - 1) * 1.95), 91, 24, B, KA, .0038, th=.0042); rib(cp, [(-1.8, 1.121), (-.8, 1.124), (0, 1.126), (.8, 1.124), (1.8, 1.121)], B, KA, .0050, G, .0010); stud(cp, [(-1.2, 1.121), (1.2, 1.121)], B, KA, .0040, .0060)
    P = cp(np.array([0.]), np.array([1.126]))[0]; N = unit((P - K) * [1, 0, 1]); add(orient([shift(revolve([(.013, -.002), (.012, .005), (.007, .007), (.005, .010), (0, .011)], G, 24, wobble=lambda w, y: 1 + .16 * np.cos(w * 6)))] , P, N), B)
    for s in (1, -1): add(orient([shift(tube(curve_, wd * .5, G, 8, r2=wd, up=(0, 1, 0))) for i in range(3) for curve_, wd in [(spline([(0, .004, 0), (np.sin(.5 + i * .55) * .016 * s, .008, np.cos(.5 + i * .55) * .016), (np.sin(.7 + i * .6) * .027 * s, .002, np.cos(.7 + i * .6) * .027)], 14), sc.leafw(14, .0055))]], P, N), B)
    wing = lambda x, y: K + np.stack([np.sin(E0 + 0 * x) * (.076 + .012 * x / .05) + np.cos(E0) * -x, y + 0 * x, np.cos(E0 + 0 * x) * (.076 + .012 * x / .05) + np.sin(E0) * x], -1); free(wing, [[(-.012, .030), (.024, .052), (.058, .060)], [(.058, .060), (.046, .006), (.056, -.050)], [(.056, -.050), (.022, -.044), (-.012, -.026)], [(-.012, -.026), (-.012, .030)]], B, KA, step=.007, r=.0034, scale=(1., 1.), seed=64)
def hand():
    def scroll(e, ax): f = lambda x, y: e(x, y); orn(f, sc.leaf((0, 0), -pi / 2, .026, 0., .0044, 2), 'hand', ax, (.050, .040), (.5, .15), lift=.0004); [orn(lambda x, y, s=s: f(.5 + s * (x - .5), y), SPR(.030, .0013, 5.0), 'hand', ax, (.050, .040), (.56, .25), 1., -1.1, lift=.0004) for s in (1, -1)]
    def make():
        n0 = len(armorlib.PARTS); sm.gauntlet(E, ED, GR, GR, GR, 'blackstrap', scroll)
        for m in armorlib.PARTS[n0:]:
            if m['mat'] in (E, ED): shift(m)
    sm.two_hands(make)

# ============================================================ LEGS (left)
def leg():
    B = 'leg'; ax = (HI[0], .7, 0); r = curve([.44, .48, .53, .62, .75, .88, .96, .99], [.050, .070, .078, .086, .092, .096, .088, .066]); c = cyl(HI, r); add(grid(surf(lambda u, v: c(u * 2 * pi, .445 + .54 * v), ls(49), ls(40)), U), 'legc'); mailskin(lambda u, v: c(u * 2 * pi, .455 + .14 * v, .002), 58, 16, 'legc', ax, size=.0060)
    f = lambda a, y: c(a, y, .009 + .010 * np.exp(-((a - .15) / .65) ** 2)); pl(lambda u, v: (lambda a: f(a, lerp(.575 + .016 * np.cos(a), .838 + .020 * np.cos(a - .8), v)))((u * 2 - 1) * pi), 97, 34, B, ax, .0036, closed=True)
    for s in (1, -1): g = lambda a, y: f(a * s + .12, y); rib(g, [(.02, .700), (.35, .745), (.95, .83)], B, ax, .0026); rib(g, [(.02, .655), (.45, .700), (1.15, .79)], B, ax, .0026); rib(g, [(.02, .612), (.55, .650), (1.3, .72)], B, ax, .0026)
    orn(lambda a, y: f(a + .12, y), sc.candelabra(.13, .0036, 2), B, ax, (.10, 1.), (0, .705))
def shin():
    B = 'shin'; ax = (KN[0], .3, -.004); r = curve([.085, .11, .16, .25, .33, .40, .47, .53, .56], [.046, .043, .043, .053, .059, .057, .060, .064, .048]); c = cyl(KN, r); keel = lambda a: .012 * np.exp(-(np.abs(a) / .26) ** 1.4); wa = lambda u: (u * 2 - 1) * pi; add(grid(surf(lambda u, v: c(u * 2 * pi, .085 + .475 * v), ls(49), ls(40)), U), 'shinc'); mailskin(lambda u, v: c(u * 2 * pi, .420 + .13 * v, .002), 44, 16, 'shinc', ax, size=.0060)
    f = lambda a, y: c(a, y, .0085 + keel(a) * smooth(.10, .20, y)); pl(lambda u, v: f(wa(u), lerp(.118, .425 - .022 * (1 - np.cos(wa(u))) / 2, v)), 109, 46, B, ax, .0036, closed=True); rib(f, [(0, .125), (0, .27), (0, .42)], B, ax, .0034)
    for s in (1, -1):
        g = lambda a, y: f(a * s, y); orn(g, SPR(.110, .0034, -5.4, ((.2, -1), (.4, 1), (.6, -1))), B, ax, (.062, 1.), (.20, .250), 1., .2); orn(g, SPR(.075, .0028, 5.4), B, ax, (.055, 1.), (.55, .185), 1., -.1); orn(g, SPR(.065, .0026, 5.6, ((.3, 1),)), B, ax, (.052, 1.), (.62, .215), 1., pi - .2); rib(g, [(.62, .415), (.88, .30), (.72, .135)], B, ax, .0024, G); rib(g, [(1.52, .405), (1.56, .27), (1.46, .125)], B, ax, .0032); stud(g, [(1.72, .37), (1.74, .28), (1.64, .17)], B, ax, .0044)
    # knee: cop with a broad gold spearhead, wing outside, pointed plates above and below
    K0 = V3(KN[0], .505, .004); KA = tuple(K0); tri = lambda x, w: np.maximum(1 - np.abs(x) / w, 0)
    def cop(a, y, o=0.): h = y - .500; r_ = .0770 + o + .020 * tri(a, .80) - .13 * np.maximum(np.abs(h) - .020, 0) - .5 * np.maximum(np.abs(h) - .055, 0); return K0 * [1, 0, 1] + np.stack([np.sin(a) * r_, y + 0 * a, np.cos(a) * r_], -1)
    up_ = lambda a: .600 - .040 * np.minimum(np.abs(a) / .62, 1) - .016 * np.maximum(np.abs(a) - .62, 0); dn = lambda a: .412 + .046 * np.minimum(np.abs(a) / .62, 1) + .012 * np.maximum(np.abs(a) - .62, 0); pl(lambda u, v: (lambda a: cop(a, lerp(dn(a), up_(a), v)))((u * 2 - 1) * 1.95), 105, 28, B, KA, .0040, th=.0046)
    o = lambda a, y: cop(a, y, .0010); y = np.linspace(.418, .578, 40); t = ls(40); w = np.interp(t, [0, .12, .45, .62, .74, .84, 1], [.0035, .0050, .0085, .0165, .0110, .0150, .0010]); p = o(0 * y, y); add(shift(tube(p + V3(0, 0, .002), .0050 * np.minimum(w / .012, 1), G, 12, r2=w, up=(0, 0, 1))), B); stud(lambda a, y: cop(a, y, .006), [(.07, .548), (-.07, .548)], B, KA, .0026)
    for s in (1, -1): g = lambda a, y: o(a * s, y); orn(g, SPR(.060, .0030, -5.5, ((.3, -1),)), B, KA, (.080, 1.), (.10, .470), 1., .3); rib(g, [(.03, .452), (.45, .478), (1.0, .492), (1.8, .496)], B, KA, .0034); orn(g, sc.leaf((0, 0), 0., .035, .4, .0040, 2), B, KA, (.080, 1.), (.75, .520))
    for k, (y0, y1, oo) in enumerate(((.455, .372, .022), (.425, .345, .0165))): pl(lambda u, v: (lambda a: c(a, lerp(y0, y1 - .030 * np.exp(-(a / .34) ** 2) + .010 * np.abs(a), v), lerp(oo + .003, oo - .004, v) + keel(a)))((u * 2 - 1) * (1.6 - .12 * k)), 61, 12, B, ax, .0036, mat=E if k else ED)
    pl(lambda u, v: (lambda a: c(a, .572 + .052 * v + .020 * np.exp(-(a / .4) ** 2) * v, .018 - .003 * v))((u * 2 - 1) * 1.7), 61, 8, B, ax, .0034, mat=E)
    wing = lambda x, y: K0 + np.stack([.080 + .020 * np.sin(np.clip(x / .10 + .25, 0, 1.5)) + .06 * np.abs(y) * np.clip(x / .10, 0, 1) + 0 * y, y + 0 * x, .010 - x + 0 * y], -1); free(wing, [[(-.030, .024), (.018, .040), (.064, .056)], [(.064, .056), (.046, .006), (.058, -.050)], [(.058, -.050), (.018, -.036), (-.030, -.022)], [(-.030, -.022), (-.030, .024)]], B, KA, step=.007, r=.0036, scale=(1., 1.), seed=74); orn(wing, SPR(.045, .0026, 5.4, ((.3, 1),)), B, KA, (1., 1.), (-.015, -.005), 1., 1.2)
def foot():
    B = 'foot'; x0 = AN[0]; n0 = len(armorlib.PARTS); sm.foot(); keep = [dict(m, mat='blackstrap') for m in armorlib.PARTS[n0:] if m['bone'] == 'footc' and m['mat'] == 'leather']; del armorlib.PARTS[n0:]; armorlib.PARTS.extend(keep); ax = (x0, .03, .03); H = pi / 2
    top = curve([-.09, -.02, .02, .07, .125, .16, .20, .258], [.110, .130, .126, .100, .074, .058, .040, .014]); wd = curve([-.09, -.02, .07, .13, .16, .20, .258], [.037, .046, .047, .053, .048, .033, .0008]); s = lambda a, z, o=0.: np.stack([x0 + .003 + np.sin(a) * (wd(z) + .006 + o), .012 + np.maximum(np.cos(a), 0) ** .85 * (top(z) - .012 + .008 + o) + .008 * np.exp(-(a / .22) ** 2), z + 0 * a], -1)
    pl(lambda u, v: (lambda a: s(a, lerp(.142 + .012 * np.cos(a), .2575, v), .0012))((u * 2 - 1) * H), 61, 26, B, ax, .0034, mat=G)
    orn(lambda a, z: s(a, z, .001), sc.leaf((0, 0), pi / 2, .040, 0., .0075, 3), B, ax, (.050, 1.), (0, .150)); add(shift(tube(spline([s(np.array([0.]), np.array([.158]))[0], s(np.array([0.]), np.array([.180]))[0] + V3(0, .010, 0), s(np.array([0.]), np.array([.196]))[0] + V3(0, .020, 0)], 16), .0046 * (1 - ls(16)) ** .7 + .0005, G, 8)), B)
    for i in range(5): b = .166 - .031 * i; g = lambda u, v, b=b, i=i: (lambda a: s(a, lerp(b - .050, b + .020 * np.cos(a) ** 3, v), lerp(.002, .0060, v) + .0010 * i))((u * 2 - 1) * H); pl(g, 49, 9, B, ax, .0032, mat=E if i % 2 else ED, edges=('v1',)); stud(lambda a, z, i=i: s(a, z, .0055 + .0010 * i), [(1.25, b - .010), (-1.25, b - .010)], B, ax, .0032, .0026)
    h = lambda u, v: (lambda a, y: np.stack([x0 + np.sin(a) * (.050 + .10 * np.maximum(y - .10, 0)), y, -.016 - np.cos(a) * (.068 - .16 * np.maximum(y - .05, 0))], -1))((u * 2 - 1) * 1.75, lerp(.014, .124 + .020 * np.cos((u * 2 - 1) * 1.75), v)); pl(h, 41, 16, B, ax, .0036)
    z = np.linspace(-.075, .252, 40); A, B_ = np.stack([x0 + .003 + wd(z) + .004, 0 * z + .008, z], 1), np.stack([x0 + .003 - wd(z) - .004, 0 * z + .008, z], 1)[::-1]; loop = np.vstack([A, B_, A[:1]]); add(tube(loop, .0065, G, 8, r2=.004, up=(0, 1, 0)), B); c0 = loop.mean(0); P = np.stack([c0 + (loop - c0) * t for t in ls(5)], 1) * [1, 0, 1] + V3(0, .004, 0); add(grid(P, 'blackstrap'), 'footc')

# ============================================================ SWORD: origin in the right fist, blade along +z
def leafy(p, w, bone, up, n=3):
    """a sculpted branch: a thick stem, leaves lapping along it"""
    add(shift(tube(p, w, G, 14)), bone); T = unit(np.gradient(p, axis=0)); up = np.broadcast_to(np.asarray(up, float), p.shape); S_ = unit(np.cross(T, up)); m = len(p)
    for i in range(n):
        k = int(m * (.10 + .62 * i / n)); l = int(m * .34); seg = p[k:min(k + l, m)]; j = len(seg); t = ls(j)
        for a in (0, pi / 2, pi, -pi / 2): d = up[k] * np.cos(a + .4 * i) + S_[k] * np.sin(a + .4 * i); q = seg + d * (w[k:k + j] * .96 + .0045 * t ** 3)[:, None]; add(shift(tube(q, .0022 * (1 - t) ** .5 + .0004, GR, 8, r2=sc.leafw(j, w[k] * .80) + .0004, up=d)), bone)
def sword():
    B = 'emsword'; z0, z1, zp = .096, 1.120, .985; z = np.concatenate([np.linspace(z0, zp, 170), np.linspace(zp, z1, 30)[1:]]); n = len(z); w = np.interp(z, [z0, .20, .6, zp], [.0330, .0315, .0290, .0265]) * np.maximum(1 - np.maximum(z - zp, 0) / (z1 - zp), .012) ** .85; th = np.interp(z, [z0, .7, zp, z1], [.0085, .0070, .0060, .0007]); P = lambda x, y: np.stack([x + 0 * z, y + 0 * z, z], 1)
    g = np.random.default_rng(4); rough = np.interp(z, np.linspace(z0, z1, 70), g.uniform(-1, 1, 70)); fw = w * .30; bevel = [P(th * .62, 0 * z), P(th * .62 + .0004 * rough, fw * .8), P(th, fw), P(th * .93, w * .66)]
    ring = lambda rows: rows
    # polished bevels, then the rough stone in the fuller, one facet strip for each side
    for s in (1, -1):
        for y in (1, -1): add(kn.flat(shift(grid(np.stack([P(s * th, y * fw), P(s * th * .92, y * w * .66)], 1)[:, ::s * y], 'jade'))), B); add(kn.flat(shift(grid(np.stack([P(s * th * .92, y * w * .66), P(0 * z, y * w)], 1)[:, ::s * y], 'jadeedge'))), B); add(tube(P(s * th, y * fw), .0006, 'jadeedge', 6), B)
        v = np.linspace(-1, 1, 8); R = np.stack([np.stack([s * (th * .60 + .0013 * g.uniform(-1, 1, n) * (abs(q) < .9)), fw * np.clip(q + .10 * g.uniform(-1, 1, n) * (abs(q) < .9), -1, 1), z + .003 * g.uniform(-1, 1, n) * (abs(q) < .9)], 1) for k, q in enumerate(v)], 1); add(kn.flat(shift(grid(R[:, ::s], 'emeraldgem'))), B)
        # carved stone and gold at the root of the blade
        q = lambda y, zz: np.stack([s * (.0165 - .10 * np.maximum(zz - .10, 0)) + 0 * y, y, zz + 0 * y], -1); free(q, [[(-.024, .080), (.024, .080)], [(.024, .080), (.030, .118), (.018, .150), (0, .205)], [(0, .205), (-.018, .150), (-.030, .118), (-.024, .080)]], B, (0, 0, .11), step=.006, r=.0020, th=.005, scale=(1., 1.), seed=81, mat='jade', rimmat='jadeedge')
        for m in (1, -1): orn(lambda y, zz: q(y * m, zz), SPR(.060, .0032, 5.4, ((.25, 1), (.5, -1))), B, (0, 0, .11), (1., 1.), (.006, .100), 1., .15); orn(lambda y, zz: q(y * m, zz), SPR(.050, .0030, -5.4, ((.3, -1),)), B, (0, 0, .11), (1., 1.), (.010, .128), 1., .5, mat='jadeedge')
        orn(q, sc.leaf((0, 0), pi / 2, .075, 0., .0085, 4), B, (0, 0, .11), (1., 1.), (0, .086), lift=.002)
    for s in (1, -1):      # guard arms: branches that bend towards the blade and end in a knot of leaves
        p = spline([(0, .004 * s, .078), (0, .040 * s, .084), (0, .085 * s, .104), (0, .128 * s, .128)], 44); w_ = np.interp(ls(44), [0, .25, .55, .85, 1], [.0150, .0118, .0082, .0074, .0090]); leafy(p, w_, B, (1, 0, 0)); d = unit(p[-1] - p[-4])
        add(orient([shift(revolve(spline(np.c_[np.array([(.0070, -.004), (.0125, .004), (.0095, .010), (.0135, .017), (.0085, .024), (0, .027)]), np.zeros(6)], 40)[:, :2], GR, 30, wobble=lambda w, y: 1 + .13 * np.cos(w * 6)))], p[-1], d, up=(1, 0, 0)), B)
        for i in range(6): a = i * pi / 3; e = V3(1, 0, 0) * np.cos(a) + np.cross(d, [1, 0, 0]) * np.sin(a); t = ls(12); add(shift(tube(p[-1] + d * (.004 + .013 * t)[:, None] + np.outer(.008 + .010 * t ** 1.6, e), .0012, G, 7, r2=sc.leafw(12, .0052), up=e)), B)
    add(shift(tube(np.stack([0 * ls(14), 0 * ls(14), np.linspace(.058, .104, 14)], 1), np.interp(ls(14), [0, .5, 1], [.0140, .0185, .0150]), G, 20, r2=np.interp(ls(14), [0, .5, 1], [.0160, .0250, .0210]), up=(1, 0, 0))), B)
    for s in (1, -1): star(V3(s * .0190, 0, .080), (s, 0, 0), .0120, B, up=(0, 0, 1))
    g_ = np.linspace(.062, -.160, 60); gr = .0124 + .0016 * np.sin(ls(60) * pi); add(shift(tube(np.stack([0 * g_, 0 * g_, g_], 1), gr, 'blackstrap', 20, r2=gr * 1.12, up=(1, 0, 0))), B); t = ls(500); a = t * 2 * pi * 11; add(tube(np.stack([np.cos(a) * (.0132 + .0016 * np.sin(t * pi)), np.sin(a) * (.0146 + .0018 * np.sin(t * pi)), .054 - .206 * t], 1), .0015, GR, 7), B)
    for zz in (.058, .050, -.152, -.160): add(xform(torus(.0152, .0032, GR, 40, 10), t=(0, 0, zz)), B)
    add(orient([shift(revolve(spline(np.c_[np.array([(.0130, 0), (.0110, .008), (.0200, .020), (.0225, .030), (.0170, .042), (0, .048)]), np.zeros(6)], 50)[:, :2], E, 40))], V3(0, 0, -.160), (0, 0, -1), up=(1, 0, 0)), B)
    for i in range(6): a = i * pi / 3; e = V3(np.cos(a), np.sin(a), 0); zz = np.linspace(-.166, -.200, 16); R_ = np.interp(-zz, [.166, .176, .186, .200], [.0125, .0205, .0232, .0190]); add(shift(tube(np.outer(R_, e) + np.stack([0 * zz, 0 * zz, zz], 1), .0016, G, 7, r2=sc.leafw(16, .0062), up=e)), B)

# ============================================================ SHIELD: origin in the left fist, which holds a bar behind it; face towards +z, up is +y
SW = curve([-.62, -.56, -.42, -.22, 0, .16, .26, .335], [.004, .052, .142, .218, .252, .260, .262, .270])
def shield():
    B = 'emshield'; Z = .060; f = lambda x, y: np.stack([x, y + 0 * x, Z + .030 - 1.05 * x ** 2 - .10 * (y - .0) ** 2 * (y < 0) + .010 * np.exp(-(x / .035) ** 2) * 1.], -1); AX = (0, -.05, -.6); yy = np.linspace(-.62, .335, 30); tp = lambda x: .335 - .060 * np.sin(np.clip(np.abs(x) / .27, 0, 1) * pi) ** 1.0 * 1. + .028 * (1 - np.abs(x) / .27) ** 2
    x = np.linspace(-.27, .27, 25); top_ = list(zip(x, tp(x))); right = [(float(SW(y)), y) for y in yy[::-1]]; left = [(-float(SW(y)), y) for y in yy]; right[0] = top_[-1]; left[-1] = top_[0]; left[0] = right[-1] = (0., -.628)
    free(f, [top_, right, left], B, AX, step=.017, r=0, th=.0080, scale=(1., 1.), seed=90, mat=EV)
    # broad gold border: flat band with a rounded edge and rivets
    o = np.vstack([kn.seg2(s, 80)[:-1] for s in (top_, right, left)]); o = np.roll(o, -40, 0); o = np.vstack([o, o[:1]]); c = V3(0, -.05, 0)[:2]; d = np.gradient(o, axis=0); nrm = unit(np.stack([d[:, 1], -d[:, 0]], 1)); nrm *= np.sign(((o - c) * nrm).sum(1))[:, None]; m_ = unit(nrm); B_in = o - m_ * .021
    P = np.stack([kn.at(f, o + (B_in - o) * t) + V3(0, 0, h) for t, h in ((-.12, -.002), (0, .0045), (.30, .0068), (.75, .0062), (1, .0030), (1.02, -.001))], 1); add(shift(grid(P if np.cross(P[3, 0] - P[2, 0], P[2, 1] - P[2, 0])[2] > 0 else P[:, ::-1], G)), B); p = kn.at(f, o) + V3(0, 0, -.003); add(shift(tube(p, .0070, G, 12, closed=True, caps=False)), B); p = kn.at(f, B_in) + V3(0, 0, .0022); add(tube(p, .0022, GR, 8, closed=True, caps=False), B)
    k = np.linspace(0, len(o) - 1, 27)[:-1].astype(int); stud(lambda x, y: f(x, y) + V3(0, 0, .006), [tuple(v) for v in (o - m_ * .0110)[k]], B, AX, .0050, .0042)
    # domed boss in a gold ring
    C = f(np.array([0.]), np.array([.130]))[0]; dome_ = revolve(spline(np.c_[np.array([(.086, .002), (.080, .020), (.060, .040), (.032, .052), (0, .056)]), np.zeros(5)], 50)[:, :2], E, 72); dome_['UV'] = dome_['V'][:, [0, 2]] + .37; add(orient([dome_, shift(revolve(spline(np.c_[np.array([(.106, -.012), (.106, .006), (.100, .014), (.092, .013), (.086, .008), (.082, .012)]), np.zeros(6)], 40)[:, :2], G, 72)), xform(bk.ringm(.0835, .0026, GR, 72), t=(0, .0145, 0))], C, (0, 0, 1)), B)
    # flames of acanthus that rise and fall around it, joined below in a long stem
    for s in (1, -1):
        g = lambda x, y: f(x * s, y); q = lambda st, at, a=0., k=1.: orn(g, st, B, AX, (1., 1.), at, k, a, lift=.0015, th=.8)
        F = sc.flame; q([F([(.128, .188), (.152, .198), (.176, .178), (.180, .135), (.163, .080), (.136, .028), (.100, -.018), (.062, -.062), (.040, -.118), (.040, -.190), (.054, -.250)], .0072, .3, 90)], (0, 0))      # the stem
        q([F(a, w) for a, w in (([(.172, .190), (.150, .226), (.112, .246), (.060, .276)], .0082), ([(.176, .184), (.166, .226), (.136, .246), (.098, .262)], .0074), ([(.180, .176), (.184, .216), (.164, .240), (.134, .256)], .0066), ([(.182, .160), (.200, .196), (.196, .226), (.176, .246)], .0056))], (0, 0))
        q([F(a, w) for a, w in (([(.150, .055), (.164, .010), (.160, -.040), (.138, -.078)], .0070), ([(.126, .012), (.142, -.040), (.134, -.098), (.106, -.140)], .0078), ([(.092, -.026), (.110, -.088), (.106, -.160), (.076, -.216)], .0084), ([(.058, -.068), (.080, -.140), (.080, -.232), (.046, -.306)], .0086), ([(.040, -.130), (.050, -.220), (.044, -.310), (.014, -.390)], .0076), ([(.084, -.034), (.058, -.030), (.040, -.008), (.046, .010)], .0044), ([(.042, -.112), (.022, -.140), (.014, -.180), (.022, -.206)], .0046))], (0, 0))
        q(SPR(.080, .0050, -5.6), (.134, .190), pi - .9, .8)
    orn(f, sc.leaf((0, 0), pi / 2, .085, 0., .0105, 2), B, AX, (1., 1.), (0, -.080), lift=.003, th=.8); orn(f, [sc.flame([(0, -.075), (0, -.16), (0, -.27), (0, -.40)], .0062, .2)], B, AX, (1., 1.), lift=.002, th=.8); orn(f, sc.leaf((0, 0), pi / 2, .070, 0., .0095, 2), B, AX, (1., 1.), (0, .240), lift=.002)
    stud(lambda x, y: f(x, y) + V3(0, 0, .001), [(.215, .255), (-.215, .255), (.050, -.500), (-.050, -.500), (.195, -.120), (-.195, -.120)], B, AX, .0060, .0050)
    # behind: leather, the bar in the fist and a strap for the forearm
    m = lambda x, y: f(x, y) - V3(0, 0, .0105); inn = o - m_ * .012; P = np.stack([kn.at(m, V3(0, -.05, 0)[:2] + (inn - V3(0, -.05, 0)[:2]) * t) for t in np.linspace(.001, 1, 14)], 1); gg = grid(P, L); gg = gg if gg['F'].size and np.cross(P[4, 5] - P[3, 5], P[3, 6] - P[3, 5])[2] < 0 else dict(gg, F=gg['F'][:, ::-1]); add(gg, B)
    x = np.linspace(-.085, .085, 30); p = np.stack([0 * x, x, .004 + 24. * np.maximum(np.abs(x) - .040, 0) ** 2 * .9 + .0 * x], 1); p[:, 2] = np.minimum(p[:, 2], .075); add(shift(tube(p, .0095, 'blackstrap', 14)), B)
    for s in (1, -1): add(orient([shift(revolve([(.016, 0), (.015, .004), (.008, .006), (0, .0065)], G, 24))], (0, .088 * s, .070), (0, 0, -1)), B)
    for m in armorlib.PARTS:
        if m['bone'] == B: m['V'] = m['V'] * .9      # hangs clear of the ground
def cape():
    w = lambda v: .225 + (.56 - .225) * v ** .8
    def f(u, v): fold = .022 * np.sin(u * 2 * pi * 4) * (.25 + v); return np.stack([(u - .5) * 2 * w(v), 1.425 - 1.39 * v + 0 * u, -.175 - .26 * v - .03 * np.sin(pi * u) + fold + .10 * np.maximum(v - .85, 0)], -1)
    P = surf(f, ls(49), ls(40)); m = sheet(P, .003, 'emcape', (0, 1, 0)); uv = np.stack(np.meshgrid(ls(49), ls(40), indexing='ij'), -1).reshape(-1, 2); k = len(uv); m['UV'][:k] = uv; m['UV'][k:2 * k] = uv; m['UV'][2 * k:] = [.5, .5]; add(m, 'cape')
def build():
    head(); torso(); skirt(); tabard(); shoulder(); arm(); forearm(); hand(); leg(); shin(); foot(); sword(); shield(); cape(); return armorlib.PARTS, BONES
if __name__ == '__main__':
    import pickle, time; t = time.time(); armorlib.PARTS.clear(); parts, bones = build(); tot = {}
    for m in parts: tot[m['bone']] = tot.get(m['bone'], 0) + len(m['F'])
    print(tot, 'quads', sum(tot.values()), f'{time.time() - t:.0f}s'); print('NaN in', [(m['bone'], m['mat']) for m in parts if not np.isfinite(m['V']).all()])
    merged = {}
    for m in parts: merged.setdefault((m['bone'], m['mat']), []).append(m)
    out = []
    for (b, mat), ms in merged.items(): N = np.concatenate([kn.flat_normals(m) if m.get('flat') else normals(m) for m in ms]); j = join(ms); out.append(dict(bone=b, mat=mat, V=j['V'].astype(np.float32), F=j['F'].astype(np.int32), UV=j['UV'].astype(np.float32), N=N.astype(np.float32)))
    pickle.dump(dict(parts=out, bones={k: list(map(float, v)) for k, v in bones.items()}), open(sys.argv[1], 'wb'))
