"""Average stride of recorded walks and runs (mocap.cs.cmu.edu, free for any use) -> build/gait_<clip>.npz. usage: gait.py clip..."""
import sys, os, numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__))); from bvh import load
R = os.path.dirname(os.path.abspath(__file__)) + '/..'; N = 64; AY, AZ, BALL, HEEL = .095, -.012, .11, -.07
def euler(M):       # ours: x left, y up, z ahead; M = Ry(yaw) Rx(pitch) Rz(roll)
    return np.stack([np.arctan2(M[:, 0, 2], M[:, 2, 2]), np.arcsin(np.clip(-M[:, 1, 2], -1, 1)), np.arctan2(M[:, 1, 0], M[:, 1, 1])], 1)
def stride(clip, mirror=False):
    n, P, G = load(f'{R}/reference/mocap/bvh/{clip}.bvh'); I = n.index; T = G[0]; P, G = P[1:], G[1:]
    d = lambda a, b: np.linalg.norm(P[5, I(a)] - P[5, I(b)]); P = P * .835 / (d('LeftUpLeg', 'LeftLeg') + d('LeftLeg', 'LeftFoot'))
    h = P[:, 0]; w = h[-1] - h[0]; a = np.arctan2(w[0], w[2]); c, s = np.cos(a), np.sin(a); Q = np.array([[c, 0, -s], [0, 1, 0], [s, 0, c]])     # turns the way to +z; +x is then the left
    P = P @ Q.T; G = Q @ G
    if mirror:      # the other foot first
        o = [I(q.replace('Left', 'R_').replace('Right', 'Left').replace('R_', 'Right')) if q.startswith(('Left', 'Right')) else i for i, q in enumerate(n)]; X = np.diag([-1., 1, 1]); P = (P * [-1, 1, 1])[:, o]; G = (X @ G @ X)[:, o]; T = (X @ T @ X)[o]
    h = P[:, 0]
    ank = [P[:, I(k + 'Foot')] for k in ('Left', 'Right')]; toe = [P[:, I(k + 'ToeBase')] for k in ('Left', 'Right')]
    floor = min(np.percentile(x[:, 1], 3) for x in toe)
    f = ank[0][:, 2] - h[:, 2]; f = np.convolve(np.pad(f, 4, 'edge'), np.ones(9) / 9, 'valid')
    top = [i for i in range(3, len(f) - 3) if f[i] == f[max(i - 25, 0):i + 26].max()]
    if len(top) < 2:
        if mirror: raise SystemExit(clip + ': no whole stride')
        return stride(clip, True)
    out = {}; cyc = []
    for i, j in zip(top, top[1:]):
        k = np.linspace(i, j, N, endpoint=False); at = lambda x: np.stack([np.interp(k, np.arange(len(x)), x[:, m]) for m in range(x.shape[1])], 1)
        T0 = (j - i) / 120; v = (h[j, 2] - h[i, 2]) / T0; line = h[i, 2] + v * (k - i) / 120; base = np.stack([np.interp(k, [i, j], [h[i:j, 0].mean()] * 2), 0 * k, line], 1)
        r = {'pel': at(h) - base, 'prot': at(euler(G[:, 0] @ T[0].T)), 'chest': at(euler(G[:, I('Spine1')] @ T[I('Spine1')].T)), 'head': at(euler(G[:, I('Head')] @ T[I('Head')].T))}
        for m, S in enumerate(('Left', 'Right')):
            dirn = toe[m] - ank[m]; p0 = np.arctan2(-dirn[:, 1], np.hypot(dirn[:, 0], dirn[:, 2])); r['ank%d' % m] = at(ank[m]) - base - [0, floor - .02, 0]; r['pit%d' % m] = at(p0[:, None]); r['out%d' % m] = at(np.arctan2(dirn[:, 0], dirn[:, 2])[:, None])
            C = G[:, I('Spine1')] @ T[I('Spine1')].T; sh, el, wr = (P[:, I(S + q)] for q in ('Arm', 'ForeArm', 'Hand')); L = np.linalg.norm(el - sh, axis=1).mean() + np.linalg.norm(wr - el, axis=1).mean()
            r['wr%d' % m] = at(np.einsum('nji,nj->ni', C, wr - sh) / L * .533); r['el%d' % m] = at(np.einsum('nji,nj->ni', C, el - sh) / L * .533)
            r['knee%d' % m] = at(P[:, I(S + 'Leg')]) - base
        r['v'] = v; r['T'] = T0; cyc.append(r)
    m = {k: np.mean([c[k] for c in cyc], 0) for k in cyc[0]}
    # the right side half a stride later is the left one in a mirror: average both
    H = N // 2; flip = lambda x, sg: np.roll(x, -H, 0) * sg
    E = np.array([-1, 1, -1]); m['pel'] = (m['pel'] + flip(m['pel'], [-1, 1, 1])) / 2
    for k in ('prot', 'chest', 'head'): m[k] = (m[k] + flip(m[k], E)) / 2
    for k, sg in (('ank', [-1, 1, 1]), ('wr', [-1, 1, 1]), ('el', [-1, 1, 1]), ('knee', [-1, 1, 1]), ('pit', [1]), ('out', [-1])): m[k] = (m[k + '0'] + flip(m[k + '1'], sg)) / 2
    m['pit'] -= np.median(m['pit'][(m['ank'][:, 1] < m['ank'][:, 1].min() + .015)])
    # sole: contact point and its lift, as Rig puts the ankle
    p = m['pit'][:, 0]; piv = np.where(p >= 0, BALL, HEEL); y, z = AY, AZ - piv
    m['foot'] = np.stack([m['ank'][:, 0], m['ank'][:, 1] - (y * np.cos(p) - z * np.sin(p)), m['ank'][:, 2] - piv - (y * np.sin(p) + z * np.cos(p))], 1); m['foot'][:, 1] -= np.percentile(m['foot'][:, 1], 12)
    vz = np.gradient(np.r_[m['foot'][-2:, 2], m['foot'][:, 2], m['foot'][:2, 2]])[2:-2] * N / m['T']
    on = (np.abs(vz + m['v']) < .35 * m['v'] + .15) & (m['foot'][:, 1] < .045)
    st = [i for i in range(N) if on[i] and not on[i - 1]]; runs = [(next((q for q in range(1, N) if not on[(i + q) % N]), N), i) for i in st]; ln, i0 = max(runs); m['strike'] = i0; m['duty'] = ln / N
    np.savez(f'{R}/build/gait_{clip}.npz', **m); r = np.degrees; pp = lambda x: '/'.join('%.0f' % q for q in r(np.ptp(x, 0)))
    print(f"{clip}: {len(cyc)} strides, {m['v']:.2f} m/s, {m['v']*m['T']:.2f} m, {m['T']:.2f} s, strike {i0}, contact {m['duty']:.2f} | hips rise {np.ptp(m['pel'][:,1])*100:.1f} cm mean {m['pel'][:,1].mean():.3f}, sway {np.ptp(m['pel'][:,0])*100:.1f}, surge {np.ptp(m['pel'][:,2])*100:.1f} | hips yaw/pitch/roll {pp(m['prot'])}, chest {pp(m['chest'])} mean pitch {r(m['chest'][:,1].mean()):.0f}, head {pp(m['head'])} | foot lift {m['foot'][:,1].max()*100:.0f} cm pitch {r(p.min()):.0f}..{r(p.max()):.0f} | wrist x {m['wr'][:,0].min():.2f}..{m['wr'][:,0].max():.2f} y {m['wr'][:,1].min():.2f}..{m['wr'][:,1].max():.2f} z {m['wr'][:,2].min():.2f}..{m['wr'][:,2].max():.2f}")
if __name__ == '__main__':
    for c in sys.argv[1:]: stride(c)
