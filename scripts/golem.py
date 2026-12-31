"""The stone golem: hewn boulders over a body of bronze and black machinery, grown over with real moss, grass and small flowers. usage: golem.py out.pkl
Same joints and space as the other suits. Every boulder is the hull of a few points, chipped and cracked; stones are kept as distance functions, so that what lies inside a neighbour is left out and plants only grow in the open."""
import sys, numpy as np
from scipy.spatial import ConvexHull, cKDTree
from scipy.ndimage import map_coordinates
from armorlib import *
import armorlib, mech, samurai as sm, knight as kn, cyborg as cy
from samurai import SH, EL, WR, HI, KN, AN
from mech import *
rad = np.radians; ST, DK, BL, CH, BR, RU = 'cybersteel', 'cyberdark', 'cyberblack', 'cychrome', 'cybronze', 'cyrubber'
BONES = {k: v for k, v in kn.BONES.items() if k not in ('greatsword', 'cape') and not k.startswith('kz')}; BONES.update(hips=V3(0, .97, 0), **{b + 'x': c for b, c in dict(sode=SH, arm=SH, fore=EL, leg=HI, shin=KN, foot=AN).items()}, **{b + 'y': c * [-1, 1, 1] for b, c in dict(sode=SH, arm=SH, fore=EL, leg=HI, shin=KN, foot=AN).items()})
BONES.update({b: V3(0, 0, 0) for b in ('boulder', 'crag', 'cragb', 'cragc')})
LAT = np.random.default_rng(5).random((48, 48, 48)).astype(np.float32)
def noise(p, f):
    """value noise, 0..1, f = lumps in a metre"""
    q = (np.asarray(p, np.float32) * f + 17.3).reshape(-1, 3); i = np.floor(q); u = q - i; q = i + u * u * (3 - 2 * u); return map_coordinates(LAT, q.T, order=1, mode='grid-wrap').reshape(np.shape(p)[:-1])
fbm = lambda p, f, n=3: sum(noise(p, f * 2.03 ** k) * .5 ** k for k in range(n)) / sum(.5 ** k for k in range(n))
def fib(n): i = np.arange(n) + .5; z = 1 - 2 * i / n; a = np.pi * (1 + 5 ** .5) * i; r = np.sqrt(1 - z * z); return np.stack([np.cos(a) * r, z, np.sin(a) * r], 1)

STONES = []
class Stone:
    def __init__(s, bone, c, h, seed, turn=(0, 0, 0), n=15, e=4.6, jit=.12, shape=None, pts=None, step=.0030, chip=1., cracks=2, split=(), ochre=0., green=0., floor=None, cut=None):
        s.bone, s.c, s.seed, s.step, s.chip, s.ochre, s.green, s.floor, s.cut = bone, np.array(c, float), seed, step, chip, ochre, green, floor, cut; r = np.random.default_rng(seed); s.R = rot((0, 1, 0), turn[1]) @ rot((1, 0, 0), turn[0]) @ rot((0, 0, 1), turn[2]); h = np.array(h, float)
        if pts is None:
            d = fib(n) @ np.linalg.qr(r.normal(size=(3, 3)))[0]; d = d / (np.abs(d) ** e).sum(1, keepdims=True) ** (1 / e); p = d * (1 + r.uniform(-jit, jit, (n, 1)))
            p = p / np.abs(p).max(0) * 1.10
            if shape: p = shape(p)
            p = p * h
        else: p = np.array(pts, float) * h
        q = ConvexHull(p).equations; s.eq = q[np.unique(np.round(q, 4), axis=0, return_index=True)[1]]; s.lo, s.hi = p.min(0), p.max(0); s.size = float(h.mean()); V = r.uniform(s.lo - .02, s.hi + .02, (max(int(np.prod(s.hi - s.lo + .04) / .034 ** 3), 5), 3)); W = r.uniform(s.lo - .01, s.hi + .01, (max(int(np.prod(s.hi - s.lo + .02) / .015 ** 3), 5), 3))
        s.cells = [(cKDTree(V), V, r.normal(0, .055, V.shape), r.uniform(-.0009, .0009, len(V)) * (r.random(len(V)) < .5)), (cKDTree(W), W, r.normal(0, .035, W.shape), 0 * W[:, 0])]
        s.cracks = [(unit(np.array(n, float)), o, 0.) for n, o in split] + [(unit(r.normal(size=3)), r.uniform(-.4, .4) * s.size, r.uniform(.6, 1.)) for _ in range(cracks)]
    def local(s, P): return (np.asarray(P, float) - s.c) @ s.R
    def hull(s, q): d = q @ s.eq[:, :3].T + s.eq[:, 3]; i = d.argmax(-1); m = d.max(-1); w = np.maximum(np.linalg.norm(s.eq[:, None, :3] - s.eq[None, :, :3], axis=-1), 1e-3); gap = (m[..., None] - d) / w[i]; gap[w[i] < .28] = 9.; return m, gap.min(-1)
    def dist(s, P, fine=True):
        """distance (roughly) and nearness to an edge of the stone"""
        q = s.local(P); d, e = s.hull(q)
        if not fine: return d, e
        w = np.asarray(P, float); k = min(s.size / .06, 1.) * s.chip; n_ = noise(w, 34); d = d + (.0009 + .0085 * smooth(.62, .92, n_) + .0012 * noise(w, 120)) * min(s.size / .06, 1.) * np.exp(-e / (.0032 + .0040 * n_))
        for tree, V, T, o in s.cells: i = tree.query(q)[1]; d = d + ((q - V[i]) * T[i]).sum(-1) * k + o[i] * k
        d = d + ((fbm(w, 30, 3) - .5) * .0038 + (noise(w, 210) - .5) * .0007) * k
        for n, o, a in s.cracks: x = np.abs(q @ n - o + (fbm(w, 26, 3) - .5) * (.050 if a else .016)) - .0010; d = d + .0050 * (a or .9) * k * np.exp(-(np.maximum(x, 0) / .0016) ** 1.4) * (smooth(.40, .56, noise(w, 14 + 3 * a)) if a else 1.3)
        if s.cut is not None: d = np.maximum(d, s.cut(w))
        if s.floor is not None: d = np.maximum(d, s.floor - w[..., 1])
        return d, e
    def build(s):
        B = np.array([[x, y, z] for x in (s.lo[0], s.hi[0]) for y in (s.lo[1], s.hi[1]) for z in (s.lo[2], s.hi[2])]) @ s.R.T + s.c; lo, hi = B.min(0) - .010, B.max(0) + .010
        def f(X, Y, Z):
            P = np.stack([X, Y, Z], -1).reshape(-1, 3); q = (P - s.c) @ s.R; d = np.full(len(P), -9.); 
            for k in range(0, len(P), 400000): d[k:k + 400000] = (q[k:k + 400000] @ s.eq[:, :3].T + s.eq[:, 3]).max(1)
            near = np.abs(d) < .016; d[near] = s.dist(P[near])[0]; return d.reshape(X.shape)
        return sdf_mesh(f, lo, hi, s.step, 'golemrock')
def stone(*a, **k): STONES.append(Stone(*a, **k)); return STONES[-1]
def both_(bone, c, h, seed, **k):
    """the same place on either side of the body, another stone"""
    for s in (1, -1): stone(bone, V3(*c) * [s, 1, 1], h, seed + (0 if s > 0 else 500), **{**k, 'turn': (lambda t: (t[0], t[1] * s, t[2] * s))(k.get('turn', (0, 0, 0)))})

# ============================================================ the boulders. x to the wearer's left, y up, z ahead
def boulders():
    # chest: one great slab, broken low on one side; shelves of the ribs under it; a paved belly
    stone('body', (.012, 1.312, .092), (.205, .118, .088), 11, turn=(-9, 0, -3), n=19, e=3.6, jit=.07, cracks=4, shape=lambda p: p * np.stack([1 - .16 * smooth(0, -1, p[:, 1]), 1 + 0 * p[:, 0], 1 + 0 * p[:, 0]], 1)); stone('body', (-.150, 1.325, .070), (.066, .092, .075), 12, turn=(-6, -14, 10), n=13, green=.10)
    both_('body', (.088, 1.196, .108), (.092, .044, .060), 21, turn=(8, 12, 14), n=13); both_('body', (.054, 1.136, .122), (.064, .042, .050), 31, turn=(4, 8, 6), n=12, green=.04); both_('body', (.052, 1.066, .118), (.062, .042, .050), 41, turn=(0, 6, -4), n=12, green=.05)
    stone('body', (.122, 1.108, .080), (.050, .062, .052), 45, turn=(0, 30, 10), n=11); both_('body', (.166, 1.200, .012), (.054, .074, .098), 51, turn=(0, 0, 8), n=13); stone('body', (.150, 1.092, -.018), (.050, .066, .084), 55, turn=(0, 0, 12), n=12)
    both_('body', (.082, 1.424, .062), (.084, .044, .062), 61, turn=(16, 10, -14), n=12, green=.12); both_('body', (.112, 1.436, -.045), (.068, .044, .066), 71, turn=(-14, 0, -16), n=13, green=.16); stone('body', (0, 1.436, -.100), (.070, .046, .050), 75, turn=(-20, 0, 4), n=12, green=.15)
    stone('body', (0, 1.330, -.118), (.196, .098, .070), 81, turn=(7, 0, 2), n=18, e=3.4, jit=.07, cracks=4, green=.06); both_('body', (.080, 1.205, -.115), (.086, .054, .050), 85, turn=(4, -8, -10), n=13); stone('body', (0, 1.108, -.110), (.096, .076, .054), 91, n=13); both_('body', (.104, 1.088, -.086), (.062, .064, .056), 95, turn=(0, -24, 0), n=12)
    # hips
    drop = lambda p: p * np.stack([1 - .42 * smooth(.2, -1, p[:, 1]), 1 + 0 * p[:, 0], 1 - .2 * smooth(.2, -1, p[:, 1])], 1)
    stone('hips', (0, .928, .108), (.074, .104, .056), 101, turn=(7, 0, 0), n=14, shape=drop, green=.05); both_('hips', (.104, .990, .080), (.084, .060, .066), 111, turn=(6, 22, -20), n=12, green=.08); both_('hips', (.168, .992, -.020), (.056, .062, .092), 121, turn=(0, 0, -8), n=12); both_('hips', (.084, .955, -.104), (.096, .086, .062), 131, turn=(-6, -12, 6), n=14); stone('hips', (0, 1.022, -.112), (.060, .036, .042), 141, n=11, green=.1)
    # shoulder: a cap like a tortoise shell, a second course under it
    cap = lambda p: p * np.stack([1 - .20 * smooth(.1, 1, p[:, 1]), 1 + 0 * p[:, 0], 1 - .22 * smooth(.1, 1, p[:, 1])], 1)
    stone('sode', (.272, 1.436, -.010), (.140, .112, .138), 201, turn=(0, 6, -20), n=20, e=2.7, jit=.07, cracks=3, shape=cap); stone('sode', (.318, 1.344, .034), (.066, .040, .076), 211, turn=(0, 10, -8), n=12); stone('sode', (.312, 1.346, -.068), (.066, .040, .058), 221, turn=(0, -16, -6), n=12)
    # arms: two blocks round the upper arm, one great boulder on the forearm that ends in a flared skirt over the hand
    stone('arm', (.240, 1.262, .048), (.066, .064, .052), 231, turn=(0, 14, 0), n=13); stone('arm', (.264, 1.262, -.042), (.060, .068, .056), 241, turn=(0, -10, 4), n=13); stone('arm', (.192, 1.272, -.014), (.034, .048, .048), 246, n=11)
    skirt = lambda p: p * np.stack([1 + .16 * smooth(.2, -1, p[:, 1]), 1 + 0 * p[:, 0], 1 + .13 * smooth(.2, -1, p[:, 1])], 1)
    stone('fore', (.250, 1.012, .000), (.096, .104, .106), 251, turn=(0, 8, 3), n=18, e=3.2, jit=.08, cracks=3, green=.04); stone('fore', (.254, .926, -.002), (.094, .062, .102), 261, turn=(0, -6, 2), n=15, shape=skirt, cracks=3, ochre=.05, green=.05); stone('fore', (.232, 1.124, -.060), (.050, .048, .038), 271, turn=(-12, 0, 0), n=12); stone('fore', (.284, 1.120, .010), (.026, .040, .046), 275, turn=(0, 0, 8), n=11, green=.1)
    # legs
    stone('leg', (.128, .772, .030), (.106, .150, .112), 301, turn=(-4, 10, 5), n=19, e=3.0, jit=.08, cracks=4); stone('leg', (.150, .800, -.060), (.092, .132, .076), 311, turn=(4, -8, 6), n=15, green=.03); stone('leg', (.116, .638, .040), (.092, .068, .084), 321, turn=(6, 6, -4), n=14, ochre=.05); stone('leg', (.122, .634, -.050), (.086, .080, .062), 326, turn=(-4, -6, 0), n=13)
    stone('leg', (.066, .752, -.012), (.056, .128, .092), 331, turn=(0, 0, -3), n=14); stone('shin', (.058, .350, -.014), (.040, .110, .074), 451, turn=(0, 0, 3), n=13, ochre=.06)
    point = lambda p: p * np.stack([1 - .52 * smooth(-.1, 1, p[:, 1]), 1 + 0 * p[:, 0], 1 - .25 * smooth(.0, 1, p[:, 1])], 1)
    stone('shin', (.108, .505, .080), (.090, .112, .060), 401, turn=(-10, 4, 7), n=12, shape=point, cracks=3, ochre=.12); stone('shin', (.114, .325, .026), (.094, .140, .090), 411, turn=(4, 14, 3), n=14, shape=lambda p: p * np.stack([1 - .22 * smooth(.2, -1, p[:, 1]), 1 + 0 * p[:, 0], 1 - .18 * smooth(.2, -1, p[:, 1])], 1), cracks=3, ochre=.05); stone('shin', (.120, .345, -.062), (.086, .140, .062), 421, turn=(5, -6, 4), n=14); stone('shin', (.106, .190, .042), (.088, .070, .080), 431, turn=(-5, -10, -6), n=12, shape=skirt, ochre=.18); stone('shin', (.114, .186, -.046), (.082, .070, .060), 441, turn=(4, 6, 0), n=12, shape=skirt, ochre=.08); stone('shin', (.158, .300, -.010), (.030, .064, .050), 446, turn=(0, 0, -5), n=11, ochre=.06)
    foot = dict(floor=.003, ochre=.16, green=.05)
    stone('foot', (.106, .092, .040), (.074, .064, .088), 501, turn=(16, 0, 0), n=15, **foot); stone('foot', (.106, .056, -.064), (.068, .062, .056), 511, n=13, **foot)
    for k, (x, z, w, l) in enumerate(((.053, .152, .031, .054), (.105, .168, .033, .058), (.156, .146, .030, .052))): stone('foot', (x, .036, z), (w, .036, l), 521 + 7 * k, turn=(7, (x - .1) * 170, 0), n=12, step=.0026, **foot)
    # loose rock for his fighting, each about its own origin: one to throw, three that break out of the ground (which is at 0)
    stone('boulder', (0, 0, 0), (.290, .255, .280), 801, n=20, e=2.8, jit=.09, cracks=4, step=.0056, green=.05)
    spike = lambda p: p * np.stack([1 - .52 * smooth(-.5, 1.1, p[:, 1]) + .16 * np.sin(5 * p[:, 1] + 9 * p[:, 2]), 1 + .30 * p[:, 0] * (p[:, 1] > 0), 1 - .60 * smooth(-.6, 1, p[:, 1]) + .14 * np.sin(7 * p[:, 1] + 6 * p[:, 0])], 1)
    for k, (b, h) in enumerate((('crag', (.200, .43, .150)), ('cragb', (.275, .34, .165)), ('cragc', (.150, .46, .215)))): stone(b, (0, .25, 0), h, 811 + 10 * k, turn=(9 - 8 * k, 0, 12 * k - 11), n=17 + k, e=6., jit=.20, shape=spike, cracks=4, step=.0068, green=.03)
    # head: a boulder with a heavy brow over a split mask; the eyes sit in the gap
    slit = lambda P: .0098 - np.abs(P[..., 1] - (1.6010 + .20 * np.minimum(np.abs(P[..., 0]), .062))) if False else -1 + 0 * P[..., 0]
    stone('head', (0, 0, 0), (1, 1, 1), 601, pts=[(x * s, y, z) for s in (1, -1) for x, y, z in ((.030, 1.756, .010), (.062, 1.728, -.052), (.074, 1.700, .036), (.036, 1.706, .092), (.098, 1.640, -.030), (.094, 1.622, .050), (.060, 1.622, .106), (.020, 1.606, .124), (.030, 1.690, -.118), (.080, 1.600, -.100), (.060, 1.560, -.105))], step=.0025, cracks=4, chip=.7, green=.06)
    stone('head', (0, 0, 0), (1, 1, 1), 611, pts=[(x * s, y, z) for s in (1, -1) for x, y, z in ((.018, 1.584, .118), (.070, 1.592, .076), (.092, 1.606, .010), (.026, 1.496, .112), (.052, 1.500, .080), (.074, 1.520, .000), (.030, 1.500, .000))], step=.0025, cracks=0, chip=.6, split=(((1, 0, .06), .026), ((-1, 0, .06), .030), ((1, 0, 0), .001)))
    for s in (1, -1): stone('head', (.086 * s, 1.585, -.045), (.024, .062, .052), 621 + s, turn=(0, 0, 6 * s), n=12, step=.0025, green=.05)
SLOTS = [(.0, .0)]

# ============================================================ hands: a stone for every joint of every finger
def hands():
    for bone, k, at in (('hand', 1.22, WR + sm.GRIP), ('open', 1.26, WR + V3(-.006, .012, 0))):
        sm.OPEN = bone == 'open'; T = lambda p: at + (np.asarray(p, float) + WR - at) * k; n0 = len(armorlib.PARTS); add(sm.fist_mesh(BL), bone + 'c')
        for m in armorlib.PARTS[n0:]: m['V'] = at + (m['V'] - at) * k
        S = lambda a, b, N, w, t, seed, lift=.004, **q: (lambda a, b, N: (lambda y, z, x: STONES.append(axes(bone, (a + b) / 2 + z * lift, (w, np.linalg.norm(b - a) / 2, t), seed, np.stack([x, y, z], 1), **q)))(*(lambda y: (lambda z: (y, z, np.cross(y, z)))(unit(N - y * (N @ y))))(unit(a - b))))(T(a), T(b), unit(np.asarray(N, float)))
        S((.004, -.004, .001), (.004, -.076, .001), (1, 0, 0), .060, .027, 701, .017, n=15, cracks=2); S((-.012, -.012, .030), (-.016, -.052, .040), (-.3, .1, 1), .027, .021, 705, .006)
        for i, zz in enumerate(sm.FZ):
            q = sm.finger(i)
            for j in range(3 + sm.OPEN):
                a, b = V3(*q[j], zz), V3(*q[j + 1], zz); L = b - a; a, b = a + L * (.20 if j == 0 else .06), b - L * (.02 if j < 2 else -.25); S(a, b, sm.outward(a, b, zz), .0172, .0172, 711 + 10 * i + j, .0062, n=11, cracks=0)
        q = sm.thumb()
        for j in range(1, 4): a, b = q[j], q[j + 1]; L = b - a; N = V3(-.45, .25, 1.) if sm.OPEN else (a + b) / 2 - V3(-.024, -.080, .010); S(a + L * .04, b + L * (.10 if j == 3 else .0) if j < 3 else b + L * .5, N, .0215 - .0012 * j, .0195, 761 + j, .005, n=11, cracks=0)
        if bone == 'hand': STONES.append(axes('hand', at + V3(.002, 0, 0), (.030, .030, .047), 791, np.eye(3), n=13, cracks=1))      # nothing to hold: the fist is solid
        for i, zz in enumerate(sm.FZ):       # bronze pins through the joints
            q = sm.finger(i)
            for j in (1, 2): c = V3(*q[j], zz); add(tube(np.array([T(c - V3(0, 0, .0098)), T(c + V3(0, 0, .0098))]), .0075, BR, 12), bone)
    sm.OPEN = False
def axes(bone, c, h, seed, R, **k): s = Stone(bone, c, h, seed, **{**dict(step=.0020, chip=.9, jit=.10), **k}); s.R = R; return s

# ============================================================ what the stones hang on
def core():
    skin = cy.skin; ls = np.linspace
    skin(lambda a, y: cy.tt(a, y, -.014), 0, 360, .95, 1.41, 121, 60, 'bodyc', BL); skin(lambda a, t: cy.co(a, t, -.012), 0, 360, 0, 1, 97, 14, 'bodyc', BL)
    for k in range(9): y = 1.032 + .021 * k; p = cy.tt(ls(0, 360, 121), np.full(121, y), -.013); p[-1] = p[0]; add(tube(p, .0072, BR if k % 3 else DK, 10, r2=.0052, closed=True, caps=False), 'body')
    F = lambda a, y, o=.004: cy.tt(np.array([a * 1.]), np.array([y]), o)[0]
    for s in (1, -1):
        hose([F(40 * s, 1.215, .004), F(60 * s, 1.150, .014), F(52 * s, 1.060, .010)], .0095, 'body'); hose([F(56 * s, 1.215, .004), F(76 * s, 1.140, .012), F(66 * s, 1.040, .010)], .0085, 'body', DK); piston(F(24 * s, 1.215, .010), F(48 * s, 1.105, .018), .0105, 'body', .55, DK); piston(F(118 * s, 1.170, .004), F(108 * s, 1.030, .010), .0100, 'body', .6); piston(F(84 * s, 1.190, .002), F(92 * s, 1.035, .010), .0080, 'body', .5, BR)
        hose([V3(.036 * s, 1.527, .040), V3(.046 * s, 1.492, .054), V3(.036 * s, 1.448, .066), V3(.024 * s, 1.420, .076)], .0105, 'headc'); hose([V3(.056 * s, 1.545, .010), V3(.064 * s, 1.500, .020), V3(.070 * s, 1.450, .024)], .0080, 'headc', DK); piston(V3(.050 * s, 1.440, -.040), V3(.052 * s, 1.550, -.034), .0095, 'headc'); hose([V3(.026 * s, 1.545, -.060), V3(.034 * s, 1.500, -.066), V3(.032 * s, 1.440, -.076)], .009, 'headc')
        # shoulder sockets of bronze, copper windings between chest and arm
        c = V3(.188 * s, 1.372, .0); joint(c + V3(.004 * s, 0, .066), (s * .35, 0, 1), .036, 'body', BR, DK, .012)
        for k in range(6): a = rad(-70 + 28 * k); add(tube(spline([V3(.150 * s, 1.372 + .062 * np.sin(a), .062 * np.cos(a)), V3(.185 * s, 1.372 + .070 * np.sin(a), .070 * np.cos(a)), V3(.222 * s, 1.372 + .060 * np.sin(a), .060 * np.cos(a))], 20), .0085, BR if k % 2 else DK, 10), 'body')
    skin(lambda a, y: np.stack([np.sin(rad(a)) * .062, y + 0 * a, np.cos(rad(a)) * .060 - .010], -1), 0, 360, 1.40, 1.60, 49, 40, 'headc', BL); add(sdf_mesh(lambda X, Y, Z: sd_ellipsoid(X, Y, Z, (0, 1.625, -.005), (.074, .098, .094)), (-.10, 1.50, -.12), (.10, 1.76, .12), .006, 'void'), 'headc')
    W = lambda a, y, o=0.: sm.tor(rad(a), np.maximum(y, .93), .005 + o - .30 * np.maximum(.945 - y, 0) - 2.2 * np.maximum(.945 - y, 0) ** 2) * [1, 0, 1] + np.stack([0 * a, y + 0 * a, 0 * a], -1)
    skin(lambda a, y: W(a, y, -.012), 0, 360, .845, 1.030, 97, 24, 'hips', BL)
    for y in (.985, 1.012): p = W(ls(0, 360, 121), np.full(121, y), -.004); p[-1] = p[0]; add(tube(p, .0085, BR, 10, closed=True, caps=False), 'hips')
    # arms: a black sleeve, a bronze plate over the elbow's hinge
    skin(lambda a, y: cy.ua(a, y, -.004), 0, 360, 1.085, 1.45, 61, 40, 'armc', BL); bellows(lambda a, y: cy.ua(a, y, -.002), ls(0, 360, 61), 1.095, 1.200, 8, 'arm', cy.AX, .0050, RU); skin(lambda a, y: cy.fa(a, y, -.002), 0, 360, .862, 1.167, 49, 34, 'forec', BL); bellows(lambda a, y: cy.fa(a, y, .001), ls(0, 360, 61), 1.090, 1.158, 6, 'fore', (EL[0], 1.125, EL[2]), .0036, RU)
    E = V3(EL[0], 1.125, EL[2]); p = lambda a, y, o=.004: cy.ua(np.array([a * 1.]), np.array([y]), o)[0]
    for s in (1, -1): joint(E + V3(.050 * s, 0, .004), (s, 0, 0), .0290, 'fore', BR, DK, .014)
    for a in (20, 70, 200, 300): piston(p(a, 1.225, .004), p(a, 1.105, .006), .0078, 'arm', .5, BR if a in (20, 200) else DK, False)
    P = lambda poly, m, **k: panel(cy.ua, poly, 'arm', cy.AX, m, **{**dict(sc=(.00105, 1.), h=.0140, bev=.0040, r=.010, depth=.010), **k}); P([(56, 1.216), (128, 1.222), (140, 1.176), (116, 1.140), (70, 1.142), (46, 1.176)], BR, lines=[([(58, 1.190), (132, 1.192)], .0016, .0014)], bolts=[(76, 1.204, .0034), (112, 1.160, .0034)])
    # legs
    skin(lambda a, y: cy.th(a, y, -.002), 0, 360, .445, .975, 73, 60, 'legc', BL); skin(lambda a, y: cy.sn(a, y, -.002), 0, 360, .085, .56, 61, 54, 'shinc', BL); bellows(lambda a, y: cy.sn(a, y, .002), ls(0, 360, 61), .448, .555, 8, 'shin', (KN[0], .5, .002), .0045, RU)
    q = lambda f, a, y, o=.004: f(np.array([a * 1.]), np.array([y]), o)[0]
    for a in (150, 210, 60, -60): piston(q(cy.th, a, .640, .004), q(cy.th, a, .520, .012), .0100, 'leg', .5, DK if a > 100 else BR, False)
    for y in (.888, .905, .600, .585): p = cy.th(ls(0, 360, 91), np.full(91, y), .004); p[-1] = p[0]; add(tube(p, .0075, BR if y > .7 else DK, 10, closed=True, caps=False), 'leg')
    for s in (1, -1): joint(V3(KN[0] + .062 * s, .500, -.004), (s, 0, 0), .0400, 'shin', BR, DK, .018); lathe(V3(KN[0] + .080 * s, .500, -.004), (s, 0, 0), [(.0260, 0), (.0260, .0040), (.0225, .0056), (.0140, .0056), (.0120, .0040), (0, .0040)], 'shin', BR, 40)
    for y in (.290, .150, .135): p = cy.sn(ls(0, 360, 91), np.full(91, y), .004); p[-1] = p[0]; add(tube(p, .0080, BR if y > .2 else DK, 10, closed=True, caps=False), 'shin')
    x0 = AN[0]; add(sdf_mesh(lambda X, Y, Z: np.maximum(sd_box(X, Y, Z, (x0 + .003, .040, .045), (.052, .036, .125), .028), .006 - Y), (x0 - .07, -.004, -.10), (x0 + .075, .10, .19), .005, BL), 'footc'); add(tube(np.array([[x0 - .046, .090, -.010], [x0 + .052, .090, -.010]]), .026, BR, 24), 'foot')
    # pins driven into the rock, as on the forearm and the shin of the picture
    for b, c, n, r in (('fore', (.262, .952, .086), (.1, .1, 1), .0095), ('shin', (.150, .262, .062), (.6, .1, .8), .0130), ('shin', (.052, .248, .070), (-.5, .1, .85), .0090), ('leg', (.196, .700, .050), (.9, 0, .4), .0100)): lathe(V3(*c), unit(V3(*n)), [(r * 1.3, -.014), (r * 1.3, .002), (r * 1.15, .0042), (r * .95, .0046), (r * .90, .0028), (r * .70, .0028), (r * .55, .0050), (0, .0058)], b, BR, 36)
def eyes():
    for s in (1, -1):
        p = V3(.036 * s, 1.6015, .092); up = unit(V3(-.30 * s, 1, .1)); n = unit(V3(.32 * s, -.05, 1)); X = unit(np.cross(up, n)); m = sdf_mesh(lambda X, Y, Z: sd_ellipsoid(X, Y, Z, (0, 0, 0), (.0190, .0042, .0085)), (-.027, -.012, -.014), (.027, .012, .014), .0011, 'golemeye'); add(xform(m, np.stack([X, np.cross(n, X), n], 1), p), 'head')
        m = sdf_mesh(lambda X, Y, Z: sd_ellipsoid(X, Y, Z, (0, 0, 0), (.0040, .0034, .0030)), (-.007, -.007, -.006), (.007, .007, .006), .0007, 'golempupil'); add(xform(m, np.stack([X, np.cross(n, X), n], 1), p + n * .0072 - X * .003 * s), 'head')

# ============================================================ what grows on them: (bone, x, y, z, radius, grass 0-1, flowers 0-1)
SIDED = ('sode', 'arm', 'fore', 'leg', 'shin', 'foot')
MOSS = [('body', -.120, 1.390, .160, .075, .8, .3), ('body', -.095, 1.325, .185, .042, .3, .5), ('body', .165, 1.395, .120, .050, .1, .4), ('body', .150, 1.462, -.020, .060, .6, .2), ('body', -.140, 1.462, -.030, .075, .6, .2), ('body', 0, 1.475, -.110, .060, .5, .1), ('body', -.190, 1.250, .080, .040, 0, 0), ('body', .120, 1.390, -.180, .070, .4, .2), ('body', -.070, 1.250, -.185, .048, .2, .2), ('body', -.090, 1.160, .165, .024, 0, 0), ('body', .010, 1.100, .165, .022, 0, 0),
    ('hips', -.110, 1.035, .115, .060, .5, .5), ('hips', .050, .990, .150, .030, .4, .2), ('hips', .090, 1.020, -.150, .045, .3, .2), ('hips', -.130, .960, -.150, .050, 0, .3),
    ('sodex', .230, 1.540, -.030, .062, .5, .3), ('sodex', .310, 1.500, .080, .040, .1, .5), ('sodey', .200, 1.525, .080, .055, .7, .1), ('sodey', .310, 1.345, .115, .034, 0, .2),
    ('forex', .270, 1.095, .080, .050, .3, .2), ('forex', .330, 1.030, -.050, .045, 0, .2), ('forey', .290, 1.090, .070, .060, .5, .2), ('forey', .330, 1.060, .030, .048, .2, .1), ('forey', .270, .985, .110, .038, .3, .4), ('forey', .262, .940, .110, .024, 0, .3),
    ('legx', .185, .870, .090, .050, .5, .1), ('legx', .085, .690, .125, .034, .1, .3), ('legx', .170, .860, -.130, .050, .3, .2), ('legy', .180, .860, .110, .064, .8, .3), ('legy', .220, .780, .080, .052, .2, .4), ('legy', .110, .672, .140, .064, .2, .9), ('legy', .075, .820, .140, .028, 1., 0), ('legy', .180, .660, .080, .045, .1, .7), ('legy', .150, .700, -.130, .050, 0, .3),
    ('shinx', .150, .425, .070, .034, .3, .1), ('shinx', .070, .260, .110, .030, 0, .3), ('shinx', .130, .420, -.120, .045, .3, .2), ('shiny', .085, .405, .118, .034, .1, .5), ('shiny', .070, .345, .118, .034, .1, .5), ('shiny', .095, .285, .110, .036, .1, .4), ('shiny', .150, .310, .080, .030, 0, .2), ('shiny', .130, .260, -.100, .040, 0, .2),
    ('footx', .150, .100, .100, .032, 0, .1), ('footx', .105, .080, .180, .022, 0, 0), ('footy', .070, .125, .090, .048, .2, 0), ('footy', .110, .090, .150, .026, 0, .1), ('footy', .105, .100, -.105, .030, .2, .1), ('head', -.070, 1.660, -.038, .034, .2, 0), ('head', .095, 1.520, -.058, .030, .3, 0), ('head', -.095, 1.515, -.048, .036, .4, 0), ('boulder', .02, .24, .05, .13, .5, .3), ('boulder', -.20, .10, -.15, .08, .1, 0), ('cragb', .03, .52, .02, .05, .4, 0)]
SPRIGS = [('body', -.150, 1.475, -.030, .085), ('body', -.110, 1.478, -.055, .060), ('body', .150, 1.478, -.050, .075), ('body', .060, 1.482, -.110, .055), ('sodex', .330, 1.505, -.020, .060), ('sodex', .355, 1.470, -.050, .038), ('sodey', .260, 1.530, -.070, .050), ('forey', .335, 1.075, -.020, .060), ('forey', .335, 1.040, -.050, .045), ('forey', .345, .950, .000, .042), ('forex', .310, 1.085, -.060, .050), ('hips', -.160, 1.045, .040, .038), ('legy', .230, .860, -.030, .045), ('footx', .180, .060, .020, .050), ('footy', .040, .060, -.080, .040)]
def leaf(L, w, cup=.25, n=3):
    """a round leaf from the origin along +y, facing +z"""
    t = np.linspace(0, 1, n + 1); W = w * np.sin(np.pi * np.clip(t * .86 + .10, 0, 1)) ** .7; W[-1] *= .4; P = np.stack([np.stack([np.linspace(-1, 1, 3) * W[i], np.full(3, t[i] * L), np.array([1, 0, 1]) * W[i] * cup - (t[i] - .4) ** 2 * L * .35], -1) for i in range(n + 1)]); return grid(P, '')
def blade(L, w, bend, k=4): t = np.linspace(0, 1, k + 1); P = np.stack([np.stack([x * w * (1 - t ** 1.6) + 0 * t, L * (t - .25 * bend * t ** 2), L * bend * t ** 1.8], -1) for x in (-.5, .5)], 1); return grid(P, '')
def flower(R):
    out = []
    for k in range(5): a = 2 * np.pi * k / 5; m = leaf(R, R * .42, .18, 2); out.append(xform(xform(m, rot((1, 0, 0), 22)), rot((0, 0, 1), np.degrees(a)), (0, 0, R * .1)))
    return join(out), xform(dome(R * .30, R * .22, 8, 2), np.array([[1, 0, 0], [0, 0, -1], [0, 1, 0]]), (0, 0, R * .10))
def frames_on(N, r, tilt):
    """for every normal a turn whose z leans away from it by up to tilt (radians), x and y at random"""
    n = len(N); v = unit(r.normal(size=(n, 3))); v = unit(v - (v * N).sum(1, keepdims=True) * N); a = tilt * np.sqrt(r.random(n))[:, None]; Z = N * np.cos(a) + v * np.sin(a); u = unit(r.normal(size=(n, 3))); X = unit(np.cross(u, Z)); return X, np.cross(Z, X), Z
def put(t, P, X, Y, Z, s, mat):
    if len(P): return scatter(t, P, X * s[:, None], Y * s[:, None], Z * s[:, None], mat)
def plants(bone, surf_, blocked, r):
    """surf_ = points, normals, areas of the open stone of this bone"""
    P, N, A = surf_
    w = np.zeros(len(P)); g = np.zeros(len(P)); fl = np.zeros(len(P)); lump = fbm(P, 60, 2)
    for b, x, y, z, R, gr, f in MOSS:
        if b != bone: continue
        d = np.linalg.norm(P - V3(x, y, z), axis=1) / R; k = smooth(1.12, .72, d + (lump - .5) * 1.3 - .10 * N[:, 1]); w = np.maximum(w, k); g = np.maximum(g, k * gr); fl = np.maximum(fl, k * f)
    # a little in every sheltered place that looks up
    if bone not in ('hand', 'open'): w = np.maximum(w, .75 * smooth(.66, .74, fbm(P + 3.1 + (bone[-1] == 'y') * 2.7, 30, 2)) * smooth(.25, .75, N[:, 1]))
    def pick(weight, per):
        p = weight * A; n = r.poisson(p.sum() * per)
        if not n: return np.zeros(0, int)
        return r.choice(len(P), n, p=p / p.sum())
    # cushions: small leaves in three greens, the upper ones lighter
    i = pick(w, 1 / .0032 ** 2); h = r.random(len(i)) ** 1.3 * (.0015 + .0065 * w[i] * (.5 + lump[i])); X, Y, Z = frames_on(N[i], r, 1.0); q = P[i] + N[i] * h[:, None] + r.normal(0, .0016, (len(i), 3)); s = r.uniform(.70, 1.35, len(i)); tone = h / .007 + r.normal(0, .28, len(i)); T = leaf(.0050, .0021, .35, 2)
    for m, a, b in (('mossdark', -9, .30), ('mossmid', .30, .72), ('mosslight', .72, 9)): k = (tone >= a) & (tone < b); add(put(T, q[k], X[k], Y[k], Z[k], s[k], m), bone)
    i = pick(np.clip(g - .15, 0, 1) ** 2 * smooth(.35, .65, fbm(P + 5, 45, 2)), 1 / .0085 ** 2)
    for j, v in enumerate((.35, .62, .95)):      # tufts: a dozen blades fan out of one spot
        c = i[j::3]
        if not len(c): continue
        c = np.repeat(c, 11); up = unit(N[c] * .75 + V3(0, .75, 0) + r.normal(0, .30, (len(c), 3))); out = unit(r.normal(size=(len(c), 3))); out = unit(out - (out * up).sum(1, keepdims=True) * up); add(put(blade(.021, .0012, v), P[c] + r.normal(0, .0016, (len(c), 3)), np.cross(up, out), up, out, r.uniform(.55, 1.35, len(c)), ('grassdark', 'grass', 'grasslight')[j]), bone)
    i = pick(fl * smooth(-.2, .4, N[:, 1] + N[:, 2] * .5), 1 / .024 ** 2)
    if len(i): X, Y, Z = frames_on(N[i], r, .5); s = r.uniform(.75, 1.15, len(i)); a, b = flower(.0056); q = P[i] + N[i] * .0080; add([put(a, q, X, Y, Z, s, 'petal'), put(b, q, X, Y, Z, s, 'pollen')], bone)
    for b, x, y, z, L in SPRIGS:
        if b != bone: continue
        k = np.argmin(np.linalg.norm(P - V3(x, y, z), axis=1)); o = P[k] - N[k] * .002; side = unit(r.normal(size=3) * [1, .2, 1] + N[k]); st = spline([o, o + V3(0, L * .45, 0) + side * L * .12, o + V3(0, L * .85, 0) + side * L * .40, o + V3(0, L, 0) + side * L * .62], 24); add(tube(st, np.linspace(.0010, .0004, 24), 'stem', 6), bone); t = unit(np.gradient(st, axis=0))
        for n, e in enumerate(np.linspace(6, 23, 7 + int(L * 60)).astype(int)):
            way = unit(np.cross(t[e], unit(r.normal(size=3)))) * (1 if n % 2 else -1); y_ = unit(way + t[e] * .6 + V3(0, .25, 0)); z_ = unit(V3(0, 1, 0) + r.normal(0, .3, 3) - y_ * y_[1]); z_ = unit(z_ - y_ * (z_ @ y_)); s = (L / .055) ** .5 * (1.25 - .55 * e / 23) * r.uniform(.8, 1.2); add(put(leaf(.0125, .0042, .22, 4), st[e:e + 1], np.cross(y_, z_)[None], y_[None], z_[None], np.array([s]), 'sprigleaf' if r.random() < .7 else 'mosslight'), bone)

LOW = V3(0, -.040, .012)       # the head sits low between the shoulders and a little ahead
def lower(o):
    if isinstance(o, Stone): o.c = o.c + LOW
    else: o['V'] = o['V'] + LOW
def corners(V, F):
    """how far a vertex stands out from its surroundings, in standard deviations"""
    from scipy.sparse import coo_matrix
    e = np.concatenate([F[:, [0, 1]], F[:, [1, 2]], F[:, [2, 3]], F[:, [3, 0]]]); e = e[e[:, 0] != e[:, 1]]; A = coo_matrix((np.ones(len(e)), (e[:, 0], e[:, 1])), shape=(len(V),) * 2).tocsr(); A = A + A.T; d = np.maximum(np.asarray(A.sum(1)), 1); Q = V
    for _ in range(3): Q = A @ Q / d
    a, b, c, q = (V[F[:, k]] for k in range(4)); n = np.cross(c - a, q - b); t = F[:, 2] == F[:, 3]; n[t] = np.cross(b[t] - a[t], c[t] - a[t]); N = np.zeros_like(V)
    for k in range(4): np.add.at(N, F[:, k], n)
    h = ((V - Q) * unit(N)).sum(1); h = h * np.sign(np.einsum('ij,ij->', V - V.mean(0), N)); return h / max(h.std(), 1e-9)
def finish(only=None):
    """stones to meshes: without what is buried in a neighbour, coats by place, mapped from three sides"""
    r = np.random.default_rng(9); todo = [s for s in STONES if not only or s.bone in only]
    made = [s.build() for s in todo]
    open_ = {}
    for s, m in zip(todo, made):
        V, F = m['V'], m['F']; c = V[F].mean(1); deep = np.full(len(F), 9.)
        for o in todo:
            if o is s or o.bone != s.bone : continue
            deep = np.minimum(deep, o.dist(c, False)[0])
        keep = deep > -.011; F, c, deep = F[keep], c[keep], deep[keep]; a, b, d, e = (V[F[:, k]] for k in range(4)); fn = np.cross(d - a, e - b); tri = F[:, 2] == F[:, 3]; fn[tri] = np.cross(b[tri] - a[tri], d[tri] - a[tri]); area = np.linalg.norm(fn, axis=1) / 2; fn = unit(fn); vol = (fn * (c - (s.c + (s.lo + s.hi) / 2 @ s.R.T))).sum()
        if vol < 0: F = np.where((F[:, 2] == F[:, 3])[:, None], F[:, [1, 0, 2, 2]], F[:, ::-1]); fn = -fn
        fresh = r.random(len(c)); worn = corners(V, m['F'])[F].mean(1) + (noise(c, 90) - .5) * .9; rag = noise(c, 330) * .5 + noise(c, 140) * .5; up = fn[:, 1]; wet = fbm(c, 13, 3); moss = 0 * up
        for b_, x, y, z, R, *_ in MOSS:
            if b_ == s.bone or b_[-1] == 'x' and b_[:-1] == s.bone: moss = np.maximum(moss, smooth(1.6, .8, np.linalg.norm(c - V3(x, y, z), axis=1) / R))
        gr = wet + .13 * up + .22 * moss + s.green + (rag - .5) * .28; oc = fbm(c + 9.7, 17, 3) + s.ochre + (rag - .5) * .30 - .05 * np.abs(up); pale = (worn > 1.75) & (fbm(c + 4.2, 38, 2) > .46) & (s.size > .03)
        mat = np.zeros(len(F), int); mat[gr > .665] = 1; mat[(oc > .690) & (gr < .72)] = 2; mat[pale & (moss < .4)] = 3
        ax = np.abs(unit(noise(c, 60)[:, None] * .0 + fn)).argmax(1); org = V3(*np.random.default_rng(s.seed).random(3)) * 3
        for k, name in enumerate(('golemrock', 'golemgreen', 'golemochre', 'golempale')):
            for q in range(3):
                f = F[(mat == k) & (ax == q)]
                if not len(f): continue
                u, i = np.unique(f, return_inverse=True); X = V[u] + org; add(mesh(V[u], i.reshape(-1, 4), X[:, [(1, 2)[q == 1] if q != 0 else 2, 0 if q == 1 else 1]] if q != 2 else X[:, [0, 1]], name), s.bone); armorlib.PARTS[-1]['stone'] = (id(s), V, F)
        free = (deep > .001) & (c[:, 1] > .012); open_.setdefault(s.bone, []).append((c[free], fn[free], area[free]))
    for b in sorted({m[0] for m in MOSS} | {m[0] for m in SPRIGS}):
        src = b[:-1] if b[-1] in 'xy' and b[:-1] in SIDED else b
        if src not in open_: continue
        P, N, A = (np.concatenate(x) for x in zip(*open_[src]))
        n0 = len(armorlib.PARTS); plants(b, (P, N, A), None, r)
        if b[-1] == 'y' and src != b: armorlib.PARTS[n0:] = [mirror(m) for m in armorlib.PARTS[n0:]]
def stone_normals(m):
    """from the whole stone, so that the seams between coats and sides of the mapping do not show"""
    key, V, F = m['stone']; k = (key, len(V))
    if k not in CACHE:
        a, b, c, d = (V[F[:, j]] for j in range(4)); n = np.cross(c - a, d - b); tri = F[:, 2] == F[:, 3]; n[tri] = np.cross(b[tri] - a[tri], c[tri] - a[tri]); acc = np.zeros_like(V)
        for j in range(4): np.add.at(acc, F[:, j], n if j < 3 else n * (~tri)[:, None])
        CACHE[k] = cKDTree(V), unit(acc)
    t, vn = CACHE[k]; N = vn[t.query(m['V'])[1]][m['F']]; V, F = m['V'], m['F']; fn = unit(np.cross(V[F[:, 2]] - V[F[:, 0]], np.where((F[:, 2] == F[:, 3])[:, None], V[F[:, 2]] - V[F[:, 1]], V[F[:, 3]] - V[F[:, 1]])))[:, None]; tri = F[:, 2] == F[:, 3]; return N
CACHE = {}
def merge(parts):
    merged = {}
    for m in parts: merged.setdefault((m['bone'], m['mat']), []).append(m)
    out = []
    for (b, mat), ms in merged.items(): N = np.concatenate([stone_normals(m) if 'stone' in m else hard_normals(m) if m.get('hard') else normals(m) for m in ms]); j = join(ms); out.append(dict(bone=b, mat=mat, V=j['V'].astype(np.float32), F=j['F'].astype(np.int32), UV=j['UV'].astype(np.float32), N=N.astype(np.float32)))
    return out
def work(bone):
    """one part of the body, in a process of its own; None = everything that is not stone"""
    import time; t = time.time(); armorlib.PARTS.clear(); STONES.clear(); boulders(); hands(); [lower(o) for o in STONES if o.bone == 'head']
    if bone is None: core(); eyes(); [lower(m) for m in armorlib.PARTS if m['bone'] == 'head' or m['mat'] == 'void' and m['bone'] == 'headc']
    else: armorlib.PARTS.clear(); finish([bone])
    return bone, time.time() - t, merge(armorlib.PARTS)
if __name__ == '__main__':
    import pickle, time; from concurrent.futures import ProcessPoolExecutor; t = time.time(); boulders(); hands(); bones = sorted({s.bone for s in STONES}, key=lambda b: -sum(np.prod(s.hi - s.lo) ** .67 for s in STONES if s.bone == b)); parts = []; tot = {}; by = {}
    with ProcessPoolExecutor(6) as ex:
        for b, d, p in ex.map(work, bones + [None]): parts += p; print(b, f'{d:.0f}s', end='  ')
    merged = {}
    for p in parts: merged.setdefault((p['bone'], p['mat']), []).append(p)
    parts = []
    for (b, mat), ps in merged.items():
        o = np.cumsum([0] + [len(p['V']) for p in ps]); parts.append(dict(bone=b, mat=mat, V=np.concatenate([p['V'] for p in ps]), F=np.concatenate([p['F'] + k for p, k in zip(ps, o)]).astype(np.int32), UV=np.concatenate([p['UV'] for p in ps]), N=np.concatenate([p['N'] for p in ps])))
    for m in parts: tot[m['bone']] = tot.get(m['bone'], 0) + len(m['F']); by[m['mat']] = by.get(m['mat'], 0) + len(m['F'])
    print(); print(tot, 'quads', sum(tot.values())); print(by); print('NaN in', [(m['bone'], m['mat']) for m in parts if not np.isfinite(m['V']).all()])
    pickle.dump(dict(parts=parts, bones={k: list(map(float, v)) for k, v in BONES.items()}), open(sys.argv[1], 'wb')); print(f'{time.time() - t:.0f}s')
