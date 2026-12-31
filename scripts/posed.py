"""A suit's full mesh in a pose of the game, for preview.py (POSED=1). usage: SUIT=.. posed.py out.pkl shot [bones,...]   (shots as in poses.py; compiled classes needed)"""
import os, sys, pickle, runpy, numpy as np, elbow
out, shot, *only = sys.argv[1:]; only = only[0].split(',') if only else None; U = os.environ['SUIT']; os.environ['ONLY_LOAD'] = os.environ['NOBUILD'] = '1'; here = os.path.dirname(os.path.abspath(__file__)); sys.argv = ['poses.py', '-', '1', 'q', *shot.split('+')]
fr = [f for f in runpy.run_path(here + '/poses.py')['frames'] if f[0][0] == os.environ.get('EYE', 'B')][-1][1]; d = elbow.split(pickle.load(open(f'{here}/../build/{U}.pkl', 'rb'))); P = []
for p in d['parts']:
    for r in ('', '_r'):
        b = p['bone'] + r
        if b not in fr or only and b not in only or b.replace('hand', 'open') != b and b.replace('hand', 'open') in fr: continue
        V, N, F = p['V'].astype(float), p['N'].astype(float), p['F']; t = F[:, 2] == F[:, 3]
        if r: V = V * [-1, 1, 1]; N = np.where(t[:, None, None], N[:, [1, 0, 2, 2]], N[:, ::-1]) * [-1, 1, 1]; F = np.where(t[:, None], F[:, [1, 0, 2, 2]], F[:, ::-1])
        M = fr[b]; P.append(dict(p, bone=b, V=V @ M[:3, :3].T + M[:3, 3], N=N @ M[:3, :3].T, F=F))
pickle.dump(dict(parts=P, bones=d['bones']), open(out, 'wb')); print(U, shot, 'right fist at', (fr['hand_r'] @ [-.192, .789, -.008, 1])[:3].round(3), 'left', (fr['hand'] @ [.192, .789, -.008, 1])[:3].round(3))
