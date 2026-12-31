"""Scrollwork in two dimensions: tendrils that curl up and throw acanthus leaves. Every stroke is (points (n,2), half width (n,)); used for the embroidery and, laid on plates, for the gold."""
import numpy as np
def curl(p, a, L, turn, pw=1.7, n=36):
    """a path that leaves p in direction a and winds up by 'turn' radians, tighter and tighter"""
    s = np.linspace(0, 1, n); h = a + turn * s ** pw; d = np.stack([np.cos(h), np.sin(h)], 1) * L / (n - 1); return np.asarray(p, float) + np.vstack([[0, 0], np.cumsum((d[1:] + d[:-1]) / 2, 0)]), h
def leafw(n, w, at=.38): s = np.linspace(0, 1, n); return w * np.minimum((s / at) ** .6, ((1 - s) / (1 - at)) ** .8) + w * .06
def leaf(p, a, L, bend, w, lobes=3):
    """an acanthus leaf: broad smooth blades that overlap in one body and part only near their tips, which curl outwards"""
    q, h = curl(p, a, L, bend, 1.4, 30); out = [(q, leafw(30, w * .85, .34))]
    for i in range(lobes):
        u = i / max(lobes, 1); t = .02 + .46 * u; k = int(29 * t); l = L * (.72 - .40 * u)
        for s in (1, -1): r, _ = curl(q[k], h[k] + s * (.24 - .03 * i), l, bend * .5 + s * (1.25 - .15 * i), 3., 24); out.append((r, leafw(24, w * (.72 - .10 * i), .42)))
    return out
def flame(pts, w, at=.35, n=44):
    """one long free-drawn blade through the given points"""
    from scipy.interpolate import splprep, splev
    t, _ = splprep(np.array(pts, float).T, s=0, k=min(3, len(pts) - 1)); return np.stack(splev(np.linspace(0, 1, n), t), 1), leafw(n, w, at)
def sprig(p, a, L, turn, w, leaves=((.25, 1), (.5, -1)), bulb=True, size=.36, pw=1.7):
    """a tendril with leaves at the given places (share of the length, side)"""
    n = 60; q, h = curl(p, a, L, turn, pw, n); s = np.linspace(0, 1, n); wd = w * (.55 + .45 * np.sin(np.clip(s * 1.25, 0, 1) * np.pi)) * (1 - .35 * s); out = [(q, wd)]
    if bulb: t = np.linspace(0, 1, 9)[:, None]; e = np.array([np.cos(h[-1]), np.sin(h[-1])]); out.append((q[-1] + e * w * 2.2 * (t - .2), w * 1.7 * np.sqrt(np.clip(1 - (2 * t[:, 0] - 1) ** 2, .02, 1))))
    for t, sd in leaves: k = int(t * (n - 1)); out += leaf(q[k], h[k] + sd * .45, L * size * (1 - .4 * t), sd * 1.5, w * 1.55, 2)
    return out
def flip(st, axis=0):
    m = np.array([-1., 1.]) if axis == 0 else np.array([1., -1.]); return [(q * m, w) for q, w in st]
def move(st, t=(0, 0), k=1., a=0.):
    c, s = np.cos(a), np.sin(a); R = np.array([[c, s], [-s, c]]); return [(q @ R * k + np.asarray(t, float), w * k) for q, w in st]
def candelabra(L, w, tiers=3):
    """a stem that climbs from the origin to (0, L), curls on both sides, a leafy point"""
    y = np.linspace(0, L, 60); out = [(np.stack([0 * y, y], 1), w * (.55 + .45 * np.abs(np.sin(y / L * np.pi * (tiers + .5)))) * (1 - .4 * y / L))]
    for i in range(tiers):
        t = (i + .15) / tiers * .86; l = L * .34 * (1 - .22 * i)
        for s in (1, -1): out += sprig((0, L * t), np.pi / 2 - s * .55, l, s * -4.6 * 1. if i % 2 == 0 else s * 4.6 * -1., w * .72, ((.30, s * 1),), size=.42)
    out += leaf((0, L * .84), np.pi / 2, L * .20, 0., w * 1.6, 2); return out
def raster(strokes, W, H, scale, off=(0, 0), ss=2, wrap=False):
    """strokes in metres to a 0..1 picture, scale = pixels a metre, x right, y down"""
    import cv2
    a = np.zeros((H * ss, W * ss), np.uint8); k = scale * ss
    for q, w in strokes:
        p = (q + np.asarray(off)) * k; n = max(int(np.linalg.norm(np.diff(p, axis=0), axis=1).sum() / 1.2), 2); s = np.linspace(0, len(p) - 1, n); i = np.arange(len(p)); x, y, r = np.interp(s, i, p[:, 0]), np.interp(s, i, p[:, 1]), np.interp(s, i, w) * k
        for o in ((-H * ss, 0, H * ss) if wrap else (0,)):
            for u, v, t in zip(x, y, r): cv2.circle(a, (int(u * 16), int((v + o) * 16)), max(int(t * 16), 8), 255, -1, cv2.LINE_AA, 4)
    return cv2.resize(a, (W, H), interpolation=cv2.INTER_AREA).astype(np.float32) / 255
