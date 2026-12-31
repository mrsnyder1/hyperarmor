"""build/gait_*.npz (see gait.py) -> client/GaitData.java: body as Fourier series over the stride (0 = left heel strikes), feet as tables over a warped stride (0-.5 on the ground, .5-1 in the air)."""
import numpy as np, os
R = os.path.dirname(os.path.abspath(__file__)) + '/..'; N = 64; H = 5; K = 32
SETS = [('walk', ['35_01', '08_04', '02_01'], .615), ('jog', ['35_17', '16_35', '02_03'], .33), ('run', ['09_01'], .28)]
def per(x, at): return np.interp(np.mod(at, N), np.arange(N + 1), np.r_[x, x[:1]])
def smooth(x, s):
    k = np.minimum(np.arange(len(x)), len(x) - np.arange(len(x))); g = np.exp(-.5 * (k / s) ** 2); return np.real(np.fft.ifft(np.fft.fft(x) * np.fft.fft(g / g.sum())))
out = {}; rows = []; feet = []
for name, clips, duty in SETS:
    ms = [np.load(f'{R}/build/gait_{c}.npz') for c in clips]; B = []; Z = []; L = []; P = []
    for m in ms:
        # where the foot stops running ahead: strike and toe-off from the foot's own path
        z = smooth(m['foot'][:, 2], 1); lift = m['foot'][:, 1]; hi = int(m['strike']); lo = hi + max(m['duty'], duty) * N if name != 'walk' else hi + m['duty'] * N
        ph = hi + np.arange(N); cols = [m['pel'][:, 0], m['pel'][:, 1] - m['pel'][:, 1].mean(), m['pel'][:, 2] - m['pel'][:, 2].mean(), *m['prot'].T, *(m['chest'] - [0, m['chest'][:, 1].mean(), 0]).T, *m['wr'].T, *m['el'].T]
        B.append([per(c, ph) for c in cols])
        u = np.arange(K) / K; at = np.where(u < .5, hi + u * 2 * (lo - hi), lo + (u - .5) * 2 * (hi + N - lo)); zz = per(z, at); half = (per(z, hi) - per(z, lo)) / 2; mid = (per(z, hi) + per(z, lo)) / 2; zn = (zz - mid) / half
        Z.append(zn); L.append(per(lift, at)); P.append(per(m['pit'][:, 0], at)); out.setdefault(name, []).append((round(float(mid), 3), round(float(half), 3)))
    B = np.mean(B, 0); f = np.fft.rfft(B, axis=1) / N; rows.append([[x.real[0] if 0 else f[j].real[0], *[q for h in range(1, H + 1) for q in (2 * f[j].real[h], -2 * f[j].imag[h])]] for j, x in enumerate(f)])
    L = np.mean(L, 0); P = np.mean(P, 0); Z = np.mean(Z, 0); L = np.maximum(smooth(L, .8), 0); g = np.arange(K) / K
    L *= np.where(g < .5, 0, 1) if name != 'walk' else np.where(g < .5, 0, 1)
    P = smooth(P, .8); s = (g > .04) & (g < .28); P = np.where(s, P * .2, P); P = smooth(P, .6)
    q = np.arange(K // 2) / (K // 2); L[K // 2:] = np.maximum(L[K // 2:] - L[K // 2] * (1 - q) ** 2, 0)      # leaves the ground from the ground
    feet.append((Z[K // 2:], L[K // 2:], P)); print(name, out[name], 'arc', Z[K // 2:].round(2), 'lift', L[K // 2:].round(3), 'pitch', P.round(2), sep='\n  ')
j = lambda v: ', '.join(('%.4f' % x).rstrip('0').rstrip('.') + 'f' if abs(x) > 5e-5 else '0' for x in v)
mid = [np.mean([a for a, b in out[n]]) for n, _, _ in SETS]
t = '''package dev.hyperarmor.client;

/** Made by scripts/gait_java.py from recorded walks and runs. The data used in this project was obtained from mocap.cs.cmu.edu. The database was created with funding from NSF EIA-0196217. */
final class GaitData {
    private GaitData() {}
    /** Walk, jog, run; then hips x y z, hips yaw pitch roll, chest yaw pitch roll, left wrist x y z and elbow x y z from the shoulder: mean, then cosine and sine of each harmonic. */
    static final float[][][] BODY = {
%s
    };
    /** How far ahead of the hips the middle of the contact lies, metres. */
    static final float[] MIDDLE = {%s};
    /** While a foot is in the air: its way from toe-off (-1) to heel strike (1), and its height. Then its pitch over the whole warped stride. */
    static final float[][] ARC = {%s}, LIFT = {%s}, PITCH = {%s};
}
''' % (',\n'.join('        {' + ',\n         '.join('{' + j(r) + '}' for r in g) + '}' for g in rows), j(mid), *(',\n        '.join('{' + j(f[k]) + '}' for f in feet) for k in range(3)))
open(R + '/mod/src/main/java/dev/hyperarmor/client/GaitData.java', 'w', encoding='utf8', newline='\n').write(t); print(len(t))
