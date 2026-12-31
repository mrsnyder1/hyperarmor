"""Paints the armour's tileable textures. usage: bake_textures.py out_dir
name.png = colour (sRGB); name_pbr.png = slope x, slope y (OpenGL, 128 neutral), roughness, metalness."""
import numpy as np, cv2, sys, os
out = sys.argv[1]; os.makedirs(out, exist_ok=True); rng = np.random.default_rng(11)
def noise(n, lo, hi, seed, power=1.0, m=None):
    """tileable noise with wavelengths between n/hi and n/lo pixels, 0..1"""
    m = m or n; r = np.random.default_rng(seed); f = np.fft.fft2(r.normal(size=(m, n))); fy, fx = np.meshgrid(np.fft.fftfreq(m) * m, np.fft.fftfreq(n) * n, indexing='ij'); k = np.hypot(fx, fy)
    f *= np.where((k >= lo) & (k <= hi), 1 / np.maximum(k, 1) ** power, 0); a = np.real(np.fft.ifft2(f)); return np.argsort(np.argsort(a, axis=None)).reshape(a.shape) / a.size if False else np.clip(a / a.std() * .2 + .5, 0, 1)
S = lambda a, b, x: (lambda t: t * t * (3 - 2 * t))(np.clip((x - a) / (b - a), 0, 1))
blur = lambda a, s: cv2.GaussianBlur(np.tile(a, (3, 3)).astype(np.float32), (0, 0), s)[a.shape[0]:2 * a.shape[0], a.shape[1]:2 * a.shape[1]]
def save(name, col, rough, metal, h=None, scale=1.0):
    n0, n1 = rough.shape; col = np.broadcast_to(np.asarray(col, float), (n0, n1, 3)); srgb = np.where(col <= .0031308, col * 12.92, 1.055 * np.maximum(col, 1e-9) ** (1 / 2.4) - .055)
    d = rng.uniform(-.5, .5, (n0, n1, 1)); cv2.imwrite(f'{out}/{name}.png', np.clip(srgb * 255 + d + .5, 0, 255).astype(np.uint8)[..., ::-1])
    if h is None: sx = sy = np.zeros((n0, n1))
    else:
        dx = (np.roll(h, -1, 1) - np.roll(h, 1, 1)) / 2 * scale; dy = (np.roll(h, -1, 0) - np.roll(h, 1, 0)) / 2 * scale; l = np.sqrt(dx * dx + dy * dy + 1); sx, sy = -dx / l, dy / l
    q = lambda a: np.clip(np.round(a), 0, 255).astype(np.uint8)
    b = np.dstack([q(sx * 127 + 128), q(sy * 127 + 128), q(rough * 255), q(np.broadcast_to(metal, rough.shape) * 255)]); cv2.imwrite(f'{out}/{name}_pbr.png', b[..., [2, 1, 0, 3]])
rgb = lambda *c: np.array(c, float)
mixc = lambda a, b, t: a * (1 - t[..., None]) + b * t[..., None]

N = 1024
# --- lacquer (0.25 m per tile): deep gloss, faint brush waves, smudges, fine scratches, chips down to the iron
peel = noise(N, 6, 26, 1, 0) ; wave = noise(N, 1, 6, 2, 1); smudge = noise(N, 2, 40, 3, 1.1); fine = noise(N, 60, 400, 4, .2); big = noise(N, 2, 9, 5, 1)
scr = np.zeros((N, N), np.float32)
for i in range(150):
    p = rng.uniform(0, N, 2); a = rng.normal(.5, .7); L = rng.uniform(15, 130); q = p + L * np.array([np.cos(a), np.sin(a)]); lay = np.zeros_like(scr)
    for ox in (-N, 0, N):
        for oy in (-N, 0, N): cv2.line(lay, tuple(int((v + o) * 16) for v, o in zip(p, (ox, oy))), tuple(int((v + o) * 16) for v, o in zip(q, (ox, oy))), float(rng.uniform(.15, .8)), 1, cv2.LINE_AA, 4)
    scr = np.maximum(scr, lay)
chipn = noise(N, 25, 190, 6, .6); chips = S(.97, 1.03, chipn * .75 + big * .42); chips_red = S(.93, .98, chipn * .75 + big * .42)
def lacquer(name, base, edge, ch, r0=.055):
    col = np.broadcast_to(base, (N, N, 3)) * (1 + .5 * (smudge - .5))[..., None]; col = mixc(col, edge, ch * .9); col = mixc(col, np.asarray(base) * 2.2 + .012, scr * .35)
    rough = np.clip(r0 + .16 * S(.52, .95, smudge) + .05 * fine * S(.4, .9, big) + .3 * scr * .5 + ch * .3, .03, 1)
    save(name, col, rough, ch * .75, blur(peel, 2.5) * 1.1 + wave * 7 - blur(ch, .8) * 1.2 - scr * .25, 1.0)
lacquer('lacquer_black', rgb(.0070, .0070, .0080), rgb(.17, .165, .16), chips)
lacquer('lacquer_red', rgb(.30, .0045, .0055), rgb(.035, .004, .004), chips_red, .05)
# --- candy red metal for the crest horns, plain steel, gunmetal, gold
br = noise(N, 1, 3, 7, .5, N); streak = cv2.resize(noise(N, 40, 500, 8, 0, N), (N, N)); streak = blur(streak, 1); worn = noise(N, 3, 60, 9, 1)
save('candy_red', mixc(np.broadcast_to(rgb(.42, .004, .008), (N, N, 3)), rgb(.10, .002, .004), S(.5, .9, worn)), .10 + .16 * S(.45, .9, worn) + .1 * scr, .92 - chips * .2, blur(peel, 2) * 1.2 + wave * 4)
def metal(name, col, dark, r0, r1, m=1.0, amt=.6): save(name, mixc(np.broadcast_to(col, (N, N, 3)), dark, S(.5, .95, worn) * amt), r0 + (r1 - r0) * S(.3, .9, worn) + .12 * scr, m - .25 * S(.75, 1, worn), blur(fine, 1) * .9 + wave * 5 - scr * .4)
metal('steel', rgb(.60, .60, .62), rgb(.30, .28, .26), .10, .38); metal('gunmetal', rgb(.085, .087, .095), rgb(.045, .04, .038), .16, .42); metal('gold', rgb(.86, .56, .23), rgb(.33, .19, .08), .14, .42)

# --- karakusa: scrolling vines with leaves and blossoms, 1024 tile, as a relief
def vines(n, seed, count, width, leaf=1.0, flowers=0):
    r = np.random.default_rng(seed); a = np.zeros((n, n), np.float32)
    def put(fn):
        for ox in (-n, 0, n):
            for oy in (-n, 0, n): fn(ox, oy)
    pts = []
    g = int(np.ceil(np.sqrt(count)))
    for i in range(g):
        for j in range(g): pts.append(((i + .5 + (j % 2) * .5 + r.uniform(-.12, .12)) * n / g, (j + .5 + r.uniform(-.12, .12)) * n / g))
    for k, (cx, cy) in enumerate(pts):
        sg = 1 if k % 2 else -1; ph = r.uniform(0, 6.28); R = n / g * r.uniform(.50, .60); T = np.linspace(0, 1, 90); rad = R * (1 - T) ** .85 + 3; w = ph + sg * T * 9.4
        q = np.stack([cx + np.cos(w) * rad, cy + np.sin(w) * rad], 1)
        def draw(ox, oy):
            for i in range(len(q) - 1): cv2.line(a, tuple(int((v + o) * 16) for v, o in zip(q[i], (ox, oy))), tuple(int((v + o) * 16) for v, o in zip(q[i + 1], (ox, oy))), 1., max(int(width * (1.25 - .6 * T[i])), 1), cv2.LINE_AA, 4)
            cv2.circle(a, (int(q[-1][0] + ox), int(q[-1][1] + oy)), int(width * 1.3), 1., -1, cv2.LINE_AA)
            for i in range(6, 76, 9):
                t = q[i + 1] - q[i]; t = t / np.linalg.norm(t); o_ = np.array([-t[1], t[0]]) * (-sg); ll = R * .26 * leaf * (1 - T[i] * .6)
                for sd, da in ((1, .9), (-.65, .8)):
                    d = t * np.cos(da) + o_ * np.sin(da) * np.sign(sd); e = q[i] + d * ll * abs(sd); nn = np.array([-d[1], d[0]]) * ll * .24
                    m1 = q[i] + d * ll * .45 * abs(sd); poly = np.array([q[i], m1 + nn, e + nn * .1, m1 - nn]) + [ox, oy]
                    cv2.fillPoly(a, [cv2.approxPolyDP((poly * 16).astype(np.int32), 0, True)], 1., cv2.LINE_AA, 4)
        put(draw)
        if k < flowers:
            fx, fy = cx + R * .1, cy
            def fl(ox, oy):
                cv2.circle(a, (int(fx + ox), int(fy + oy)), int(R * .50), 0., -1, cv2.LINE_AA)
                for p in range(16):
                    w0 = p * 2 * np.pi / 16; c = np.array([fx + ox + np.cos(w0) * R * .28, fy + oy + np.sin(w0) * R * .28]); cv2.ellipse(a, (int(c[0]), int(c[1])), (int(R * .17), int(R * .043)), np.degrees(w0), 0, 360, 1., -1, cv2.LINE_AA)
                cv2.circle(a, (int(fx + ox), int(fy + oy)), int(R * .085), 1., -1, cv2.LINE_AA)
            put(fl)
    return np.clip(a, 0, 1)
v = vines(N, 21, 36, 7, 2.3); inside = cv2.distanceTransform((np.tile(v, (3, 3)) > .5).astype(np.uint8), cv2.DIST_L2, 5)[N:2 * N, N:2 * N]; relief = blur(np.minimum(inside, 9) ** .6, 1.2); ground = noise(N, 150, 420, 31, 0)
mask = blur(v, .8); crev = blur(v, 5) * (1 - mask)
save('engraved_gold', mixc(mixc(np.broadcast_to(rgb(.12, .072, .03), (N, N, 3)), rgb(.90, .60, .26), mask), rgb(.02, .012, .008), np.clip(crev * 1.1, 0, .85)), .5 - .33 * mask + .1 * worn, np.clip(.65 + .35 * mask, 0, 1), relief * 1.7 + ground * 1.4 * (1 - mask))
save('engraved_silver', mixc(mixc(np.broadcast_to(rgb(.05, .05, .052), (N, N, 3)), rgb(.62, .58, .52), mask), rgb(.008, .008, .009), np.clip(crev * 1.2, 0, .9)), .5 - .32 * mask + .1 * worn, np.clip(.6 + .4 * mask, 0, 1), relief * 1.7 + ground * 1.2 * (1 - mask))
save('engraved_black', mixc(np.broadcast_to(rgb(.006, .006, .007), (N, N, 3)), rgb(.40, .006, .009), mask * .0 + S(.35, .8, crev) * .9), .34 - .24 * mask, .15 * mask, relief * 1.9 + ground * .8 * (1 - mask))
# --- brocade (0.22 m per tile): satin-weave ground with red woven vines and chrysanthemums
v2 = vines(N, 5, 16, 6, 2.2, 7); m2 = blur(v2, .9); y, x = np.mgrid[0:N, 0:N]; warp = .5 + .5 * np.sin(x * 2 * np.pi / 4); weft = .5 + .5 * np.sin(y * 2 * np.pi / 4 + np.floor(x / 4) * np.pi); tw = .5 + .5 * np.sin((x + y) * 2 * np.pi / 8)
fold = noise(N, 1, 5, 41, 1)
col = mixc(rgb(.013, .012, .014) * (.6 + .8 * warp)[..., None], rgb(.36, .010, .012) * (.55 + .8 * tw)[..., None], m2); gold = blur(np.abs(np.gradient(blur(v2, 1.5))[0]) + np.abs(np.gradient(blur(v2, 1.5))[1]), .6); col = mixc(col, rgb(.42, .24, .08), np.clip(gold * 1.6, 0, .55))
save('brocade', col, .72 - .22 * m2 + .1 * fine, 0., weft * .35 * (1 - m2) + tw * .5 * m2 + m2 * 1.6 + fold * 4)
save('cloth_black', rgb(.010, .010, .012) * (.6 + .8 * tw)[..., None] * (.8 + .4 * smudge)[..., None], .80 + .1 * fine, 0., tw * .8 + weft * .3 + fold * 6)
# --- cord fibre (tubes: x along, y around; 0.02 m)
M = 256; y, x = np.mgrid[0:M, 0:M]; fib = .5 + .5 * np.sin((x * 1 + y * 2) * 2 * np.pi / 16); fz = noise(M, 20, 120, 51, 0)
for nme, c in (('cord_red', rgb(.40, .012, .011)), ('cord_black', rgb(.014, .014, .015)), ('cord_wine', rgb(.13, .010, .013))): save(nme, c * (.45 + .75 * fib + .35 * (fz - .5))[..., None], .62 + .2 * fz, 0., fib * 2.2 + fz * 1.2)
# --- leather (0.12 m)
r = np.random.default_rng(61); pts = r.uniform(0, 512, (2600, 2)); from scipy.spatial import cKDTree
y, x = np.mgrid[0:512, 0:512]; d, _ = cKDTree(np.vstack([pts + [a, b] for a in (-512, 0, 512) for b in (-512, 0, 512)])).query(np.stack([x.ravel(), y.ravel()], 1), k=2); cell = S(0, 3.2, (d[:, 1] - d[:, 0]).reshape(512, 512)); w5 = noise(512, 2, 20, 62, 1)
save('leather', rgb(.013, .0115, .011) * (.5 + .6 * cell + .5 * (w5 - .5))[..., None], .36 + .26 * (1 - cell) + .16 * w5, 0., blur(cell, .7) * 1.8 + w5 * 5)
# --- ray skin for the hilt
pts = []; r = np.random.default_rng(63)
for i in range(4000):
    p = r.uniform(0, 256, 2)
    if all(np.hypot(*(np.abs(p - q) - 256 * (np.abs(p - q) > 128))) > 7.5 for q in pts): pts.append(p)
y, x = np.mgrid[0:256, 0:256]; d, _ = cKDTree(np.vstack([np.array(pts) + [a, b] for a in (-256, 0, 256) for b in (-256, 0, 256)])).query(np.stack([x.ravel(), y.ravel()], 1)); b_ = np.sqrt(np.maximum(1 - (d.reshape(256, 256) / 4.6) ** 2, 0)); save('rayskin', rgb(.30, .012, .012) * (.25 + .85 * b_)[..., None], .5 - .25 * b_, 0., b_ * 3.2)
# --- mitsudomoe crest, 512, not tiled: gold tomoe on black lacquer inside a gold ring
K = 512; y, x = (np.mgrid[0:K, 0:K] + .5) / K * 2 - 1; r_ = np.hypot(x, y); a_ = np.arctan2(y, x); tom = np.zeros((K, K))
for k in range(3):
    w = a_ - k * 2 * np.pi / 3; hx, hy = .37, 0.; u, vv = x * np.cos(k * 2 * np.pi / 3) + y * np.sin(k * 2 * np.pi / 3), -x * np.sin(k * 2 * np.pi / 3) + y * np.cos(k * 2 * np.pi / 3)
    head = np.hypot(u - hx, vv) < .225
    ang = (np.arctan2(vv, u)) % (2 * np.pi); t = ang / 3.6; outer = .595 + .10 * np.clip(t, 0, 1); inner = lambda t: .33 + .345 * np.clip(t, 0, 1) ** .55
    tom = np.maximum(tom, head | ((t < 1) & (r_ < outer * .985) & (r_ > inner(t))))
ring = (r_ > .80) & (r_ < .93); g = blur(np.maximum(tom, ring).astype(float), 1.1); dist = cv2.distanceTransform((np.maximum(tom, ring) > .5).astype(np.uint8), cv2.DIST_L2, 5); w6 = noise(K, 3, 60, 71, 1)
for nme, c0, c1 in (('mon_gold', rgb(.007, .007, .008), rgb(.80, .48, .19)), ('mon_steel', rgb(.02, .02, .022), rgb(.66, .63, .58))): save(nme, mixc(np.broadcast_to(c0, (K, K, 3)), c1 * (.55 + .6 * w6)[..., None], g), .10 + g * (.10 + .3 * w6), g, blur(np.minimum(dist, 8) ** .7, 1.) * 1.6)
# --- blade: x along the blade (0..1), y from the edge (0) to the back (1). Choji hamon, polished flat, matt temper
W, H = 4096, 256; y, x = np.mgrid[0:H, 0:W]; yy = y / H; xx = x / W; r = np.random.default_rng(81); wob = sum(A * np.sin(2 * np.pi * (f * xx + r.uniform())) for f, A in ((9, .03), (23, .035), (41, .03), (67, .02), (110, .012))); line = .27 + wob; nz = noise(1024, 20, 200, 82, .3, 256); nz = np.tile(nz, (1, 4)); ham = 1 - S(-.035, .05, yy - line + (nz - .5) * .09); nie = np.exp(-((yy - line) / .03) ** 2); grain = np.tile(cv2.resize(noise(1024, 6, 120, 83, .8, 256)[:64], (1024, 256)), (1, 4)); shin = S(.60, .62, yy)
c = mixc(np.broadcast_to(rgb(.30, .31, .33), (H, W, 3)) * (.75 + .5 * grain)[..., None], rgb(.83, .85, .88), ham); c = mixc(c, rgb(.95, .96, .98), np.clip(nie * .7, 0, 1)); c = mixc(c, rgb(.42, .43, .45), shin * .8)
save('blade', c, .085 + .20 * ham + .05 * grain - .03 * shin, np.ones((H, W)), None)
# --- crushed crystal in the greatsword's fuller (0.16 m) and the king's cape: dark metal foil, crumpled (0.45 m)
def crumple(n, seed, count):
    """sharp creases: height = distance pattern of tilted facets, tileable"""
    r = np.random.default_rng(seed); p = r.uniform(0, n, (count, 2)); g = r.normal(size=(count, 2)); y, x = np.mgrid[0:n, 0:n]; q = np.stack([x.ravel(), y.ravel()], 1).astype(float); q += (np.stack([noise(n, 2, 14, seed + k, .8).ravel() for k in (1, 2)], 1) - .5) * n * .10
    off = np.array([[a, b] for a in (-n, 0, n) for b in (-n, 0, n)]); d, i = cKDTree(np.vstack([p + o for o in off])).query(q, k=2); h = d[:, 1] - d[:, 0]; c = np.tile(np.vstack([p]), (9, 1)) + np.repeat(off, count, 0); G = np.tile(g, (9, 1))
    return h.reshape(n, n), ((q - c[i[:, 0]]) * G[i[:, 0]]).sum(1).reshape(n, n)
h1, t1 = crumple(1024, 201, 420); h2, t2 = crumple(1024, 211, 1700)
save('crinkle', rgb(.86, .88, .92) * (.75 + .35 * noise(1024, 8, 90, 221, .5))[..., None], .05 + .10 * noise(1024, 8, 90, 222, .5), np.ones((1024, 1024)), blur(t1 * .34 + t2 * .26 + np.minimum(h1, 9) * .25, 1.2), 1.)
h1, t1 = crumple(2048, 231, 260); h2, t2 = crumple(2048, 241, 1500); w = noise(2048, 2, 12, 251, 1.); f_ = noise(2048, 60, 700, 252, .2); spk = f_ > .93
save('foil', mixc(np.broadcast_to(rgb(.10, .102, .11), (2048, 2048, 3)), rgb(.16, .155, .155), S(.35, .85, w)), .13 + .22 * S(.3, .8, noise(2048, 3, 40, 253, .8)), np.ones((2048, 2048)), blur(t1 * .20 + t2 * .26 + np.minimum(h1, 14) * .24, 1.4), 1.)
print(len(os.listdir(out)), 'textures')
