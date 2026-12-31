"""Tools for machinery: bevelled panels with grooves, recesses, vents and bolts, corrugated hoses, pistons, joint discs, printed marks. Surfaces are functions f(u, v) as in armorlib."""
import numpy as np
from armorlib import *
import armorlib, knight as kn
from samurai import orient
from scipy.spatial import Delaunay, cKDTree
ST, DK, BL, CH, AM, BR, RU, WH, GL = 'cybersteel', 'cyberdark', 'cyberblack', 'cychrome', 'cyamber', 'cybronze', 'cyrubber', 'cywhite', 'cyglow'
pi = np.pi; ls = lambda n: np.linspace(0, 1, n); _n = [0]
def shift(m):
    """every piece gets its own spot of the texture"""
    _n[0] += 1; g = np.random.default_rng(7000 + _n[0]); m = dict(m); m['UV'] = m['UV'] + g.uniform(0, 1, 2); return m
def area(p): x, y = p.T; return .5 * (x * np.roll(y, -1) - y * np.roll(x, -1)).sum()
def rnd(poly, r, ds):
    """closed outline with its corners rounded, no stretch longer than ds, counter-clockwise"""
    p = np.asarray(poly, float); p = p if area(p) > 0 else p[::-1]; c = []
    for i in range(len(p)):
        a, b, d = p[i - 1], p[i], p[(i + 1) % len(p)]; e, g = a - b, d - b; le, lg = np.linalg.norm(e), np.linalg.norm(g); e, g = e / le, g / lg; h = np.arccos(np.clip(e @ g, -1, 1)) / 2; t = min(r / max(np.tan(h), .05), .42 * le, .42 * lg)
        if h > 1.45: c.append(b); continue
        s = ls(5)[:, None]; c.extend((b + e * t) * (1 - s) ** 2 + 2 * b * s * (1 - s) + (b + g * t) * s ** 2)
    c = np.array(c); out = []
    for i in range(len(c)):
        a, b = c[i], c[(i + 1) % len(c)]; k = max(int(np.ceil(np.linalg.norm(b - a) / ds)), 1); out.extend(a + (b - a) * j / k for j in range(k))
    q = np.array(out); return q[np.linalg.norm(q - np.roll(q, 1, 0), axis=1) > 1e-5]
def dist(q, line, closed=True):
    """from every point to a polyline"""
    a = line if closed else line[:-1]; b = np.roll(line, -1, 0) if closed else line[1:]; d = b - a; L = np.maximum((d * d).sum(1), 1e-14); out = []
    for k in range(0, len(q), 2000): w = q[k:k + 2000, None] - a; s = np.clip((w * d).sum(-1) / L, 0, 1); out.append(np.sqrt(((w - d * s[..., None]) ** 2).sum(-1)).min(1))
    return np.concatenate(out) if out else np.zeros(0)
def inset(o, w):
    t = np.roll(o, -1, 0) - np.roll(o, 1, 0); t = t / np.maximum(np.linalg.norm(t, axis=1, keepdims=True), 1e-12); q = o + np.stack([-t[:, 1], t[:, 0]], 1) * w; k = dist(q, o) > w * .96; return q[k]
def slots(c, d, size, n, lean=0.):
    """n vents beside each other: c = first centre, d = step, size = (half width, half height), in surface units"""
    return [([(c[0] + d[0] * i - size[0] - lean, c[1] + d[1] * i - size[1]), (c[0] + d[0] * i + size[0] - lean, c[1] + d[1] * i - size[1]), (c[0] + d[0] * i + size[0] + lean, c[1] + d[1] * i + size[1]), (c[0] + d[0] * i - size[0] + lean, c[1] + d[1] * i + size[1])], .0035, 'void') for i in range(n)]
def scale_at(f, m):
    e = 1e-2 if abs(m[0]) > 1 or m[0] == 0 else 1e-3; g = lambda a, b: np.linalg.norm(f(np.array([m[0] + a]), np.array([m[1] + b])) - f(np.array([m[0] - a]), np.array([m[1] - b]))); return np.array([g(e, 0) / 2 / e, g(0, 1e-3) / 2e-3])
def panel(f, poly, bone, axis, mat=ST, h=.0060, bev=.0024, r=.005, sc=None, lines=(), holes=(), bolts=(), step=.0085, depth=.010, lift=0., ds=.0045, back=False, br=.0030):
    """a machined plate: chamfered edge, grooves (points, width, depth), recesses (outline, depth, material of the floor), bolts (u, v[, radius])"""
    poly = np.array(poly, float); sc = np.asarray(sc, float) if sc is not None else scale_at(f, poly.mean(0)); O = rnd(poly * sc, r, ds); I = inset(O, bev); P, H = [O, I], [np.zeros(len(O)), np.full(len(I), h)]; wells, cuts = [], []
    for pts, d, m in holes:
        q = np.array(pts, float) * sc; w = min(np.linalg.norm(q - np.roll(q, 1, 0), axis=1)); R = rnd(q, min(.0025, w * .45), min(ds, max(w, .003))); J = inset(R, min(.0011, w * .24)); P += [R, J]; H += [np.full(len(R), h), np.full(len(J), h - d)]; wells.append((R, m))
    for L in lines:
        pts, w, d = (tuple(L) + (.0016, .0014))[:3] if len(L) < 3 else L; q = np.array(pts, float) * sc; s = [q[:1]]
        for a, b in zip(q[:-1], q[1:]): k = max(int(np.ceil(np.linalg.norm(b - a) / ds)), 1); s.append(a + (b - a) * (np.arange(1, k + 1) / k)[:, None])
        q = np.vstack(s); t = np.gradient(q, axis=0); t = t / np.maximum(np.linalg.norm(t, axis=1, keepdims=True), 1e-12); n = np.stack([-t[:, 1], t[:, 0]], 1); ok0 = kn.inside(q, I) & (dist(q, I) > w * .5 + .0006)
        for R, _ in wells: ok0 &= ~kn.inside(q, R) & (dist(q, R) > w * .5 + .0006)
        for o, ow in cuts: ok0 &= dist(q, o, False) > (w + ow) * .5 + .0003
        for off, lv in ((.5, h), (.24, h - d), (-.24, h - d), (-.5, h)):
            x = q + n * w * off; ok = ok0 & (dist(x, q, False) > w * abs(off) * .93); P.append(x[ok]); H.append(np.full(ok.sum(), lv))
        cuts.append((q, w))
    F_ = np.vstack(P); lo, hi = O.min(0), O.max(0); g = np.array([(x, y) for j, y in enumerate(np.arange(lo[1] + step * .4, hi[1], step * .87)) for x in np.arange(lo[0] + step * (.3 + .5 * (j % 2)), hi[0], step)]).reshape(-1, 2)
    if len(g): g = g[kn.inside(g, I)]
    if len(g): g = g[cKDTree(F_).query(g)[0] > step * .42]
    gh = np.full(len(g), h)
    for (R, m), (_, d, _m) in zip(wells, holes):
        if len(g): gh[kn.inside(g, R)] = h - d
    q = np.vstack([F_, g]); lv = np.concatenate(H + [gh]); t = Delaunay(q).simplices; c = q[t].mean(1); ar = np.abs(np.cross(q[t[:, 1]] - q[t[:, 0]], q[t[:, 2]] - q[t[:, 0]])); t = t[kn.inside(c, O) & (ar > 1e-10)]; c = q[t].mean(1)
    uv = q / sc; N = kn.normal_at(f, uv, axis); B = kn.at(f, uv); V = B + N * (lift + lv)[:, None]; fn = np.cross(B[t[:, 1]] - B[t[:, 0]], B[t[:, 2]] - B[t[:, 0]]); fl = (fn * N[t].mean(1)).sum(1) < 0; t[fl] = t[fl][:, ::-1]; which = np.full(len(t), -1)
    for i, (R, _) in enumerate(wells): which[kn.inside(c, R)] = i
    off = np.random.default_rng(len(armorlib.PARTS)).uniform(0, 1, 2); out = []
    for i in range(-1, len(wells)):
        k = t[which == i]
        if len(k): u, inv = np.unique(k, return_inverse=True); k = inv.reshape(k.shape); out.append(mesh(V[u], np.c_[k, k[:, 2]], q[u] + off, mat if i < 0 else wells[i][1]))
    n = len(O); W = np.vstack([V[:n], B[:n] + N[:n] * (lift - depth)]); a = np.arange(n); b = (a + 1) % n; F = np.stack([a, b, b + n, a + n], 1); l = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(O, axis=0), axis=1))]); w = mesh(W, F, np.vstack([np.c_[l, 0 * l], np.c_[l, 0 * l + depth]]) + off, mat)
    nn = np.cross(W[b] - W[a], W[a + n] - W[a]); ctr = W[:n].mean(0)
    # the wall looks away from the plate, whatever way round the surface runs
    e = V[n:n + 1] if len(I) == n else None; T = np.roll(O, -1, 0) - O; outw = np.stack([T[:, 1], -T[:, 0]], 1); Q = kn.at(f, (O + outw / np.maximum(np.linalg.norm(outw, axis=1, keepdims=True), 1e-9) * .002) / sc) - B[:n]
    if (nn * Q).sum() < 0: w['F'] = F[:, ::-1]
    out.append(w)
    if back: k = Delaunay(np.vstack([O, g])).simplices if len(g) else Delaunay(O).simplices; qq = np.vstack([O, g]) if len(g) else O; k = k[kn.inside(qq[k].mean(1), O)]; ub = qq / sc; nb = kn.normal_at(f, ub, axis); pb = kn.at(f, ub); vb = pb + nb * (lift - depth); fb = np.cross(pb[k[:, 1]] - pb[k[:, 0]], pb[k[:, 2]] - pb[k[:, 0]]); fl = (fb * nb[k].mean(1)).sum(1) > 0; k[fl] = k[fl][:, ::-1]; out.append(mesh(vb, np.c_[k, k[:, 2]], qq + off, BL))
    for m in out: m['hard'] = True
    add(out, bone)
    for x in bolts: bolt(f, x[0], x[1], bone, axis, x[2] if len(x) > 2 else br, lift + h)
def bolt(f, u, v, bone, axis, r=.0030, lift=0., mat=CH):
    uv = np.array([[u, v]], float); P, N = kn.at(f, uv)[0], kn.normal_at(f, uv, axis)[0]; screw(P + N * lift, N, r, bone, mat)
def screw(P, N, r, bone, mat=CH):
    a = revolve([(r * 1.45, -.0004), (r * 1.40, .0006), (r * 1.12, .0007), (r * 1.05, -.0002), (r * .98, .0013), (r * .80, .0018), (r * .46, .0018)], mat, 20); b = revolve([(r * .46, .0018), (r * .42, .0004), (0, .0004)], BL, 6)
    for m in (a, b): m['hard'] = True
    add(orient([a, b], P, N), bone)
def lathe(P, N, prof, bone, mat, n=36):
    """turned part: prof = [(radius, height along N)]"""
    m = revolve(prof, mat, n); m['hard'] = True; add(orient([shift(m)], P, N), bone)
def joint(P, N, r, bone, a=ST, b=DK, t=.010, glow=False):
    """a pivot with its bearing: outer ring, dark groove, hub, socket screw"""
    lathe(P, N, [(r, -.004), (r, t * .55), (r * .93, t * .72), (r * .74, t * .72), (r * .70, t * .50)], bone, a); lathe(P, N, [(r * .70, t * .30), (r * .62, t * .30), (r * .58, t * .62), (r * .46, t * .70), (r * .42, t * .52)], bone, b); lathe(P, N, [(r * .42, t * .40), (r * .34, t * .84), (r * .20, t * .84), (r * .17, t * .5), (0, t * .5)], bone, AM if glow else CH)
    N = unit(V3(*N)); x = unit(np.cross(N, [.3, 1, .2])); y = np.cross(N, x)
    for i in range(6): w = i * pi / 3; screw(V3(*P) + N * t * .70 + (x * np.cos(w) + y * np.sin(w)) * r * .84, N, r * .055 + .0004, bone, BL)
def hose(p, R, bone, mat=BL, pitch=None, sides=16, ends=True):
    """corrugated hose with clamps"""
    pitch = pitch or R * .62; p = spline(p, 60); n = max(int(length(p) / pitch), 3) * 6; p = resample(p, n + 1); k = np.arange(n + 1) % 6; add(tube(p, R * np.array([.80, .93, 1., 1., .93, .80])[k], mat, sides), bone)
    if ends:
        for i, j in ((0, 3), (-1, -4)): t = unit(p[j] - p[i]); cuff(p[i] - t * R * .2, p[i] + t * R * 1.3, R * 1.16, bone)
def cuff(a, b, r, bone, mat=CH):
    a, b = V3(*a), V3(*b); t = unit(b - a); L = np.linalg.norm(b - a); lathe(a, t, [(0, 0), (r * .86, 0), (r, L * .15), (r, L * .38), (r * .90, L * .44), (r * .90, L * .56), (r, L * .62), (r, L * .85), (r * .86, L), (0, L)], bone, mat, 24)
def piston(a, b, r, bone, share=.55, mat=DK, eyes=True):
    """a hydraulic ram: sleeve, bright rod, an eye at each end"""
    a, b = V3(*a), V3(*b); t = unit(b - a); L = np.linalg.norm(b - a); m = L * share
    lathe(a, t, [(0, 0), (r * .8, 0), (r, r * .3), (r, m * .30), (r * .88, m * .32), (r * .88, m * .40), (r, m * .42), (r, m - r * .5), (r * .82, m), (r * .5, m)], bone, mat, 24); lathe(a, t, [(r * .50, m * .9), (r * .50, L)], bone, CH, 18); lathe(a, t, [(r * 1.08, m * .66), (r * 1.12, m * .68), (r * 1.12, m * .76), (r * 1.08, m * .78)], bone, CH, 24)
    if eyes: s = unit(np.cross(t, [0, 0, 1] if abs(t[2]) < .8 else [0, 1, 0])); [lathe(q - s * r * .7, s, [(0, 0), (r * 1.0, 0), (r * 1.15, r * .2), (r * 1.15, r * 1.2), (r * 1.0, r * 1.4), (r * .45, r * 1.4), (r * .4, r * 1.1), (0, r * 1.1)], bone, ST, 20) for q in (a, b)]
def rod(pts, r, bone, mat=CH, sides=10): add(tube(spline(pts, 40) if len(pts) > 2 else np.array(pts, float), r, mat, sides), bone)
def block(C, N, up, poly, t, bone, mat=ST, **k):
    """a loose machined piece: outline in metres on the plane through C, t thick"""
    C, N = V3(*C), unit(V3(*N)); up = V3(*up); up = unit(up - N * (up @ N)); X = np.cross(up, N); f = lambda u, v: C + np.multiply.outer(u, X) + np.multiply.outer(v, up); k.setdefault('bev', min(.0018, t * .5)); k.setdefault('r', .0025); k.setdefault('step', .012); panel(f, poly, bone, tuple(C - N), mat, h=k['bev'], lift=t - k['bev'], depth=k.pop('depth', t + .002), sc=(1., 1.), **k)
def rect(w, h, c=.0): """half sizes, corners cut by c"""; return [(-w + c, -h), (w - c, -h), (w, -h + c), (w, h - c), (w - c, h), (-w + c, h), (-w, h - c), (-w, -h + c)] if c else [(-w, -h), (w, -h), (w, h), (-w, h)]
def bellows(f, us, v0, v1, folds, bone, axis, amp=.0045, mat=RU, closed=False):
    v = np.linspace(v0, v1, folds * 6 + 1); o = amp * np.array([0, .62, .95, 1., .95, .62])[np.arange(len(v)) % 6]; U, V = np.meshgrid(us, v, indexing='ij'); P = f(U, V) + 0.; q = np.stack([U.ravel(), V.ravel()], 1); N = kn.normal_at(f, q, axis).reshape(P.shape); m = grid(P + N * o[None, :, None], mat); fn = np.cross(m['V'][m['F'][:, 2]] - m['V'][m['F'][:, 0]], m['V'][m['F'][:, 3]] - m['V'][m['F'][:, 1]])
    if (fn * N.reshape(-1, 3)[m['F'][:, 0]]).sum() < 0: m['F'] = m['F'][:, ::-1]
    add(m, bone)
FONT = {'H': '00-06 40-46 03-43', 'Y': '06-23-46 23-20', 'P': '00-06-46-43-03', 'E': '40-00-06-46 03-33', 'R': '00-06-46-43-03 23-40', 'A': '00-04-26-44-40 02-42', 'M': '00-06-23-46-40', 'O': '00-06-46-40-00', 'U': '06-00-40-46', 'N': '00-06-40-46', 'I': '20-26', 'T': '20-26 06-46', '0': '00-06-46-40-00', '8': '00-06-46-40-00 03-43', '1': '10-30 20-26-15', '7': '06-46-10', 'S': '00-40-43-03-06-46', 'X': '00-46 06-40', 'V': '06-20-46', '-': '13-33', 'K': '00-06 46-03-40', ' ': ''}
def text(f, uv, s, size, bone, axis, lift, du=(1, 0), mat=WH, w=.16):
    """printed letters: uv = lower left corner, size = height in metres, du = reading direction on the surface (u, v), flipped if need be"""
    sc = scale_at(f, uv); d = np.array(du, float); d = d / np.linalg.norm(d); e = np.array([-d[1], d[0]]); q0 = kn.at(f, np.array([uv, np.array(uv) + d / sc * .01, np.array(uv) + e / sc * .01], float)); n = kn.normal_at(f, np.array([uv], float), axis)[0]
    if np.cross(q0[1] - q0[0], q0[2] - q0[0]) @ n < 0: e = -e
    for i, ch in enumerate(s):
        for st in FONT[ch].split():
            p = np.array([(int(c[0]) + i * 6, int(c[1])) for c in st.split('-')], float) * size / 6; k = [p[:1]]
            for a, b in zip(p[:-1], p[1:]): m = max(int(np.linalg.norm(b - a) / .004), 1); k.append(a + (b - a) * (np.arange(1, m + 1) / m)[:, None])
            p = np.vstack(k); x = np.array(uv) + (p[:, :1] * d + p[:, 1:] * e) / sc; N = kn.normal_at(f, x, axis); add(tube(kn.at(f, x) + N * (lift + .0001), .00022, mat, 4, r2=size * w * .5, up=N, caps=False), bone)
def stack(f, uv, s, size, bone, axis, lift, mat=WH, down=1.35, w=.16):
    """letters below each other; made of symmetric ones only, they survive the mirroring of arms and legs"""
    assert set(s) <= set('HAMOUTVIXY08-1'), s; sc = scale_at(f, uv)
    for i, ch in enumerate(s): text(f, (uv[0] - size * .333 / sc[0], uv[1] - i * size * down / sc[1]), ch, size, bone, axis, lift, (1, 0), mat, w)
def hard_normals(m, deg=32.):
    """a corner is smooth only among faces that lean less than deg from its own"""
    V, F = m['V'], m['F']; a, b, c, d = (V[F[:, k]] for k in range(4)); tri = F[:, 2] == F[:, 3]; n = np.cross(c - a, d - b); n[tri] = np.cross(b[tri] - a[tri], c[tri] - a[tri]); fn = unit(n); key = np.unique(np.round(V / 2e-5).astype(np.int64), axis=0, return_inverse=True)[1].ravel()
    cf = np.repeat(np.arange(len(F)), 4); ck = key[F].ravel(); use = np.ones(len(cf), bool); use[3::4] = ~tri; cos = np.cos(np.radians(deg)); o = np.argsort(ck[use], kind='stable'); k_, f_ = ck[use][o], cf[use][o]; st = np.searchsorted(k_, ck); en = np.searchsorted(k_, ck, side='right'); acc = np.zeros((len(ck), 3))
    for j in range(int((en - st).max())): g = st + j; on = g < en; x = f_[np.minimum(g, len(f_) - 1)]; w = on & ((fn[x] * fn[cf]).sum(1) > cos); acc[w] += n[x[w]]
    bad = np.linalg.norm(acc, axis=1) < 1e-14; acc[bad] = fn[cf][bad]; return unit(acc).reshape(-1, 4, 3)
