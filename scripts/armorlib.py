"""Geometry helpers for the armour models. Everything is numpy, in metres, in the mod's space: x to the wearer's left,
y up, z ahead. A mesh is a dict V (n,3), F (m,4; triangles repeat the last index), UV (n,2; metres), mat, bone."""
import numpy as np
from skimage import measure

PARTS = []          # everything added so far
unit = lambda v: v / np.maximum(np.linalg.norm(v, axis=-1, keepdims=True), 1e-12)
smooth = lambda a, b, x: (lambda t: t * t * (3 - 2 * t))(np.clip((np.asarray(x, float) - a) / (b - a), 0, 1))
lerp = lambda a, b, t: a + (b - a) * t
def V3(*a): return np.array(a, float)
def curve(xs, ys):
    """smooth interpolation through control points (monotone in x)"""
    from scipy.interpolate import PchipInterpolator
    f = PchipInterpolator(xs, ys, axis=0); lo, hi = xs[0], xs[-1]
    return lambda x: f(np.clip(x, lo, hi))
def spline(pts, n=60, closed=False):
    """n points, evenly spaced, on a Catmull-like spline"""
    from scipy.interpolate import CubicSpline
    p = np.array(pts, float)
    if closed: p = np.vstack([p, p[:1]])
    t = np.concatenate([[0], np.cumsum(np.maximum(np.linalg.norm(np.diff(p, axis=0), axis=1), 1e-6) ** .5)])
    c = CubicSpline(t, p, bc_type='periodic' if closed else 'natural'); q = c(np.linspace(0, t[-1], n * 8))
    return resample(q, n)
def resample(q, n):
    s = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(q, axis=0), axis=1))]); x = np.linspace(0, s[-1], n)
    return np.stack([np.interp(x, s, q[:, k]) for k in range(3)], 1)
def length(p): return np.linalg.norm(np.diff(p, axis=0), axis=1).sum()

def mesh(V, F, UV, mat): return dict(V=np.asarray(V, float), F=np.asarray(F, np.int64), UV=np.asarray(UV, float), mat=mat)
def add(m, bone, mat=None):
    if isinstance(m, (list, tuple)):
        for k in m: add(k, bone, mat)
        return
    if m is None or not len(m['F']): return
    m = dict(m); m['bone'] = bone
    if mat: m['mat'] = mat
    PARTS.append(m)
def join(ms):
    """meshes of one material -> one mesh"""
    o = 0; V, F, U = [], [], []
    for m in ms: V.append(m['V']); F.append(m['F'] + o); U.append(m['UV']); o += len(m['V'])
    return mesh(np.vstack(V), np.vstack(F), np.vstack(U), ms[0]['mat'])
def xform(m, R=np.eye(3), t=(0, 0, 0)):
    m = dict(m); m['V'] = m['V'] @ np.asarray(R).T + np.asarray(t, float); return m
def rot(axis, deg):
    a = unit(np.array(axis, float)); c, s = np.cos(np.radians(deg)), np.sin(np.radians(deg)); K = np.array([[0, -a[2], a[1]], [a[2], 0, -a[0]], [-a[1], a[0], 0]])
    return np.eye(3) + s * K + (1 - c) * K @ K
def about(m, R, c): c = np.asarray(c, float); return xform(xform(m, t=-c), R, c)
def mirror(m):
    if isinstance(m, (list, tuple)): return [mirror(k) for k in m]
    m = dict(m); m['V'] = m['V'] * [-1, 1, 1]; F = m['F']; m['F'] = np.where((F[:, 2] == F[:, 3])[:, None], F[:, [1, 0, 2, 2]], F[:, ::-1]); return m
def both(m): return (m if isinstance(m, list) else [m]) + (mirror(m) if isinstance(m, list) else [mirror(m)])

def grid_faces(nu, nv, o=0):
    i = np.arange((nu - 1) * nv).reshape(nu - 1, nv)[:, :-1].ravel() + o
    return np.stack([i, i + nv, i + nv + 1, i + 1], 1)
def grid_normals(P, closed=False):
    if closed:
        Q = np.concatenate([P[-2:-1], P, P[1:2]]); du = np.gradient(Q, axis=0)[1:-1]
    else: du = np.gradient(P, axis=0)
    n = unit(np.cross(du, np.gradient(P, axis=1)))
    return n
def surf(f, us, vs):
    U, W = np.meshgrid(us, vs, indexing='ij'); return f(U, W)
def grid(P, mat, uv=None):
    nu, nv = P.shape[:2]
    if uv is None:
        su = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(P, axis=0), axis=2).mean(1))]); sv = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(P, axis=1), axis=2).mean(0))])
        uv = np.stack(np.meshgrid(su, sv, indexing='ij'), -1)
    return mesh(P.reshape(-1, 3), grid_faces(nu, nv), uv.reshape(-1, 2), mat)

def sheet(P, th, mat, out=None, closed=False, seg=3, inner=None):
    """A plate: outer face P (nu,nv,3), th thick, with round edges. 'out' = a point the outer face looks away from."""
    nu, nv = P.shape[:2]; N = grid_normals(P, closed)
    if out is not None:
        c = np.asarray(out, float)
        d = P - c if c.shape == (3,) else P - (P * [0, 1, 0] + c * 1)
        if (N * d).sum() < 0: N = -N
    g = grid(P, mat); uv = g['UV'].reshape(nu, nv, 2); Q = P - N * th
    I = np.arange(nu * nv).reshape(nu, nv)
    if closed: loops = [(I[:, 0], P[:, 0] - P[:, 1]), (I[:, -1][::-1], (P[:, -1] - P[:, -2])[::-1])]
    else:
        T = np.zeros_like(P); T[0] += unit(P[0] - P[1]); T[-1] += unit(P[-1] - P[-2]); T[:, 0] += unit(P[:, 0] - P[:, 1]); T[:, -1] += unit(P[:, -1] - P[:, -2])
        idx = np.concatenate([I[:-1, 0], I[-1, :-1], I[1:, -1][::-1], I[0, 1:][::-1], I[:1, 0]])
        loops = [(idx, T.reshape(-1, 3)[idx])]
    V = [P.reshape(-1, 3), Q.reshape(-1, 3)]; F = [g['F'], g['F'][:, ::-1] + nu * nv]; U = [uv.reshape(-1, 2)] * 2; o = 2 * nu * nv
    for idx, T in loops:
        n = N.reshape(-1, 3)[idx]; T = unit(T - (T * n).sum(1, keepdims=True) * n); mid = P.reshape(-1, 3)[idx] - n * th / 2; k = len(idx)
        prev = idx
        for s in range(1, seg + 1):
            a = np.pi * s / (seg + 1); V.append(mid + n * np.cos(a) * th / 2 + T * np.sin(a) * th / 2); U.append(uv.reshape(-1, 2)[idx] + [0, th * s / seg])
            cur = np.arange(k) + o; F.append(np.stack([prev[1:], prev[:-1], cur[:-1], cur[1:]], 1)); prev = cur; o += k
        cur = idx + nu * nv; F.append(np.stack([prev[1:], prev[:-1], cur[:-1], cur[1:]], 1))
    return mesh(np.vstack(V), np.vstack(F), np.vstack(U), mat)

def frames(p, up=None, closed=False):
    """tangent, normal, binormal along a path, without twist (or leaning on 'up')"""
    t = unit(np.gradient(p, axis=0)); 
    if closed: t[0] = t[-1] = unit(p[1] - p[-2])
    if up is not None:
        u = np.broadcast_to(np.asarray(up, float), p.shape); n = unit(u - (u * t).sum(1, keepdims=True) * t)
    else:
        n = np.zeros_like(p); a = np.eye(3)[np.argmin(np.abs(t[0]))]; n[0] = unit(a - a @ t[0] * t[0])
        for i in range(1, len(p)): v = n[i - 1] - n[i - 1] @ t[i] * t[i]; n[i] = v / max(np.linalg.norm(v), 1e-9)
        if closed:
            ang = np.arctan2(np.cross(n[-1], n[0]) @ t[0], n[-1] @ n[0]); a = np.linspace(0, ang, len(p))[:, None]
            n = n * np.cos(a) + np.cross(t, n) * np.sin(a)
    return t, n, np.cross(t, n)
def tube(p, r, mat, sides=8, r2=None, up=None, caps=True, closed=False, phase=0.):
    """r along the normal, r2 along the binormal (flat ribbons and tapering horns)"""
    p = np.asarray(p, float); n = len(p); t, a, b = frames(p, up, closed); r = np.broadcast_to(np.asarray(r, float), (n,)); r2 = r if r2 is None else np.broadcast_to(np.asarray(r2, float), (n,))
    w = np.linspace(0, 2 * np.pi, sides + 1) + phase
    P = p[:, None] + a[:, None] * (np.cos(w)[None, :, None] * r[:, None, None]) + b[:, None] * (np.sin(w)[None, :, None] * r2[:, None, None])
    s = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(p, axis=0), axis=1))]); c = np.linspace(0, np.pi * (r.mean() + r2.mean()), sides + 1)
    m = grid(P, mat, np.stack(np.meshgrid(s, c, indexing='ij'), -1))
    if caps and not closed:
        V, F, U = [m['V']], [m['F']], [m['UV']]; o = len(m['V'])
        for e, sg in ((0, -1), (n - 1, 1)):
            ring = np.arange(sides + 1) + e * (sides + 1); rr = min(r[e], r2[e]); V.append((P[e] * .62 + p[e] * .38) + t[e] * sg * rr * .55); V.append(p[e:e + 1] + t[e] * sg * rr * .8)
            U.append(m['UV'][ring]); U.append(m['UV'][ring[:1]]); r1 = np.arange(sides + 1) + o; c0 = o + sides + 1
            fl = [0, 1, 2, 3] if e == 0 else [1, 0, 3, 2]
            F.append(np.stack([ring[:-1], ring[1:], r1[1:], r1[:-1]], 1)[:, fl]); F.append(np.stack([r1[:-1], r1[1:]][::-sg] + [np.full(sides, c0)] * 2, 1)); o += sides + 2
        m = mesh(np.vstack(V), np.vstack(F), np.vstack(U), mat)
    return m
def rope(p, R, mat, strands=3, pitch=None, step=9, sides=6, closed=False, up=None):
    """twisted cord as real strands"""
    pitch = pitch or R * 7; L = length(p); n = max(int(L / pitch * step), 8); p = resample(np.asarray(p, float), n)
    t, a, b = frames(p, up, closed); s = np.linspace(0, L, n); turns = max(round(L / pitch * strands) / strands, 1. / strands) if closed else L / pitch
    out = []
    for k in range(strands):
        w = 2 * np.pi * (s / L * turns + k / strands); q = p + (a * np.cos(w)[:, None] + b * np.sin(w)[:, None]) * R * .5
        out.append(tube(q, R * .56, mat, sides))
    return join(out)
def plait(p, R, mat, n_up=None, pitch=None, step=10, sides=6):
    """flat three-strand plait (the thick red cords)"""
    pitch = pitch or R * 5; L = length(p); n = max(int(L / pitch * step), 10); p = resample(np.asarray(p, float), n); t, a, b = frames(p, n_up); s = np.linspace(0, L, n); out = []
    for k in range(3):
        w = 2 * np.pi * (s / pitch + k / 3); q = p + b * (np.sin(w) * R * .75)[:, None] + a * (np.sin(2 * w) * R * .38)[:, None]
        out.append(tube(q, R * .46, mat, sides))
    return join(out)

def revolve(profile, mat, n=48, axis='y', wobble=None):
    """profile = [(radius, height), ...]"""
    q = np.asarray(profile, float); w = np.linspace(0, 2 * np.pi, n + 1); r = np.repeat(q[None, :, 0], n + 1, 0)
    if wobble is not None: r = r * wobble(w[:, None], q[None, :, 1])
    P = np.stack([np.sin(w)[:, None] * r, np.repeat(q[None, :, 1], n + 1, 0), np.cos(w)[:, None] * r], -1); m = grid(P, mat)
    if axis == 'z': m = xform(m, np.array([[1, 0, 0], [0, 0, -1], [0, 1, 0]]))
    return m
def dome(r, h, n=12, k=4, flare=0.):
    a = np.linspace(0, np.pi / 2, k + 1); prof = [(r * np.cos(x), h * np.sin(x)) for x in a]
    if flare: prof = [(r * (1 + flare), -h * .05), (r * (1 + flare), h * .12)] + prof
    return revolve(prof, '', n)
def torus(R, r, mat, n=32, k=10):
    w = np.linspace(0, 2 * np.pi, n + 1); return tube(np.stack([np.cos(w) * R, np.sin(w) * R, 0 * w], 1), r, mat, k, closed=True, caps=False)

def frame_at(f, u, v, axis=None, e=1e-3):
    """surface point, unit dP/du, dP/dv and outward normal at (u,v) arrays"""
    u, v = np.broadcast_arrays(np.atleast_1d(np.asarray(u, float)), np.atleast_1d(np.asarray(v, float)))
    P = f(u, v); du = unit(f(u + e, v) - f(u - e, v)); dv = unit(f(u, v + e) - f(u, v - e)); n = unit(np.cross(du, dv))
    if axis is not None:
        s = np.sign((n * (P - np.asarray(axis, float))).sum(-1, keepdims=True)); s[s == 0] = 1; n = n * s
    return P, du, dv, n
def scatter(t, P, X, Y, Z, mat=None):
    """copies template t with its x,y,z axes along X,Y,Z at every P"""
    n = len(P); k = len(t['V']); M = np.stack([X, Y, Z], -1); V = np.einsum('nij,kj->nki', M, t['V']) + P[:, None]
    return mesh(V.reshape(-1, 3), (t['F'][None] + (np.arange(n) * k)[:, None, None]).reshape(-1, 4), np.tile(t['UV'], (n, 1)) + np.repeat(np.random.default_rng(3).random((n, 2)), k, 0), mat or t['mat'])
def stitch(L, w, h, nl=9, nw=5, chev=.16):
    """one visible run of lacing braid lying in the xy plane, long axis y, bulging to +z"""
    s, t = np.meshgrid(np.linspace(-1, 1, nl), np.linspace(-1, 1, nw), indexing='ij'); body = np.sqrt(np.maximum(1 - t ** 2 * .96, 0)) * np.maximum(1 - np.abs(s) ** 6, 0) ** .5
    z = h * body * (1 + chev * np.sin((s * L / w * 2.2 + np.abs(t) * .9) * np.pi)) - h * .15; ww = w / 2 * (1 - .18 * np.abs(s) ** 8)
    return grid(np.stack([t * ww, s * L / 2, z], -1), '')
def lace(f, us, v, axis, mat, L=.011, w=.0052, h=.0022, gap=None, tilt=0., lift=0.):
    """a row of stitches on surface f at height v; 'gap' doubles each into a pair, tilt (deg) leans them"""
    us = np.asarray(us, float); P, X, Y, N = frame_at(f, us, v, axis); Y = unit(Y - (Y * X).sum(1, keepdims=True) * X); P = P + N * lift
    c, s = np.cos(np.radians(tilt)), np.sin(np.radians(tilt)); Xr, Yr = X * c + Y * s, Y * c - X * s; t = stitch(L, w, h)
    if gap is None: return scatter(t, P, Xr, Yr, N, mat)
    return join([scatter(t, P + X * g, Xr, Yr, N, mat) for g in (-gap / 2, gap / 2)])
def cross(f, us, v, axis, mat, L=.0125, w=.0042, h=.0022): return join([lace(f, us, v, axis, mat, L, w, h, tilt=38), lace(f, us, v, axis, mat, L, w, h * 1.25, tilt=-38, lift=h * .45)])
def studs(f, us, v, axis, mat, r=.004, h=.003, n=10, k=3, flare=0., lift=0.):
    P, X, Y, N = frame_at(f, us, v, axis); Y = np.cross(N, X); return scatter(dome(r, h, n, k, flare), P + N * lift, X, N, -Y, mat)

def sdf_mesh(fn, lo, hi, step, mat):
    lo, hi = np.array(lo, float), np.array(hi, float); n = np.ceil((hi - lo) / step).astype(int) + 1
    ax = [(lo[k] + np.arange(n[k]) * step).astype(np.float32) for k in range(3)]; X, Y, Z = np.meshgrid(*ax, indexing='ij'); d = fn(X, Y, Z)
    v, f, _, _ = measure.marching_cubes(np.asarray(d, np.float32), 0.0, spacing=(step,) * 3); v = v + lo; f = f[(f[:, 0] != f[:, 1]) & (f[:, 1] != f[:, 2]) & (f[:, 0] != f[:, 2])]; f = f[np.unique(np.sort(f, 1), axis=0, return_index=True)[1]]
    # vertices of the iso-surface make thin slivers; two rounds of tangential smoothing even them out
    from scipy.sparse import coo_matrix
    e = np.concatenate([f[:, [0, 1]], f[:, [1, 2]], f[:, [2, 0]]]); A = coo_matrix((np.ones(len(e)), (e[:, 0], e[:, 1])), shape=(len(v),) * 2).tocsr(); A = ((A + A.T) > 0).astype(float); deg = np.maximum(np.asarray(A.sum(1)), 1)
    for w in (.5, -.52, .5, -.52): v = v + w * (A @ v / deg - v)
    return mesh(v, pair(v, f), np.stack([np.arctan2(v[:, 0], np.abs(v[:, 2]) + .03) * .1, v[:, 1]], 1), mat)
def pair(v, f):
    """merges triangles that share their longest edge into quads, the rest keep the repeated last index"""
    for _ in range(3):
        if _ == 0: left = f; out = []
        E = np.stack([left[:, [0, 1]], left[:, [1, 2]], left[:, [2, 0]]], 1); L = np.linalg.norm(v[E[..., 0]] - v[E[..., 1]], axis=-1); key = np.sort(E, -1); code = key[..., 0] * len(v) + key[..., 1]
        u, inv, cnt = np.unique(code.ravel(), return_inverse=True, return_counts=True); L = np.where((cnt[inv.reshape(code.shape)] == 2), L, -1); k = L.argmax(1); mine = code[np.arange(len(left)), k]; o = np.argsort(mine, kind='stable'); m = (mine[o][1:] == mine[o][:-1]) & (L.max(1)[o][1:] > 0); i = np.flatnonzero(m); a, b = o[i], o[i + 1]
        if not len(a): break
        t = left[a]; r = np.arange(len(a)); ka, kb = k[a], k[b]; out.append(np.stack([t[r, (ka + 1) % 3], t[r, (ka + 2) % 3], t[r, ka], left[b][r, (kb + 2) % 3]], 1)); keep = np.ones(len(left), bool); keep[a] = keep[b] = False; left = left[keep]
    return np.vstack(out + [left[:, [0, 1, 2, 2]]])
def smin(a, b, k): h = np.clip(.5 + .5 * (b - a) / k, 0, 1); return b + (a - b) * h - k * h * (1 - h)
def smax(a, b, k): return -smin(-a, -b, k)
def sd_capsule(X, Y, Z, a, b, ra, rb=None):
    a, b = np.asarray(a, np.float32), np.asarray(b, np.float32); d = b - a; t = np.clip(((X - a[0]) * d[0] + (Y - a[1]) * d[1] + (Z - a[2]) * d[2]) / max(float(d @ d), 1e-12), 0, 1); rb = ra if rb is None else rb
    return np.sqrt((X - a[0] - d[0] * t) ** 2 + (Y - a[1] - d[1] * t) ** 2 + (Z - a[2] - d[2] * t) ** 2) - (ra + (rb - ra) * t)
def sd_chain(X, Y, Z, pts, rs, k=.004):
    rs = np.broadcast_to(np.asarray(rs, float), (len(pts),)); d = None
    for i in range(len(pts) - 1): c = sd_capsule(X, Y, Z, pts[i], pts[i + 1], rs[i], rs[i + 1]); d = c if d is None else smin(d, c, k)
    return d
def sd_ellipsoid(X, Y, Z, c, r):
    a, b, d = (X - c[0]) / r[0], (Y - c[1]) / r[1], (Z - c[2]) / r[2]; k0 = np.sqrt(a * a + b * b + d * d); k1 = np.sqrt((a / r[0]) ** 2 + (b / r[1]) ** 2 + (d / r[2]) ** 2); return k0 * (k0 - 1) / np.maximum(k1, 1e-6)
def sd_box(X, Y, Z, c, h, r):
    a, b, d = np.abs(X - c[0]) - h[0] + r, np.abs(Y - c[1]) - h[1] + r, np.abs(Z - c[2]) - h[2] + r
    return np.sqrt(np.maximum(a, 0) ** 2 + np.maximum(b, 0) ** 2 + np.maximum(d, 0) ** 2) + np.minimum(np.maximum(a, np.maximum(b, d)), 0) - r

def normals(m):
    """area-weighted vertex normals, split where the surface turns sharply"""
    V, F = m['V'], m['F']; a, b, c, d = (V[F[:, k]] for k in range(4)); n = np.cross(c - a, d - b); tri = F[:, 2] == F[:, 3]; n[tri] = np.cross(b[tri] - a[tri], c[tri] - a[tri])
    # weld coincident vertices, so seams and closed rings stay smooth
    key = np.unique(np.round(V / 2e-5).astype(np.int64), axis=0, return_inverse=True)[1].ravel(); acc = np.zeros((key.max() + 1, 3))
    for k in range(4):
        w = n if k < 3 else n * (~tri)[:, None]; np.add.at(acc, key[F[:, k]], w)
    vn = unit(acc)[key[F]]; fn = unit(n)[:, None]; sharp = (vn * fn).sum(-1) < .35
    return np.where(sharp[..., None], np.broadcast_to(fn, vn.shape), vn)
