"""How deep arms sink into cuirass and helmet, for every guard and stroke at several look angles, measured on the mesh. usage: clip.py [worst n]"""
import os, sys, subprocess, collections, runpy, numpy as np
os.environ['ONLY_LOAD'] = '1'
looks = [(p, y) for p in (-60, -30, 0, 30, 60) for y in (-45, 0, 45)]; st = ('CHUDAN', 'JODAN', 'KASUMI', 'WAKI')
shots = []
SK = {'knight': (('ROOF', 'TAIL'), (('WRATH', 'ROOF'), ('ATHWART', 'ROOF'), ('CRUSHER', 'ROOF'), ('SWEEP', 'TAIL'), ('SWEEP_BACK', 'TAIL'), ('WHIRL', 'TAIL'), ('SHATTER', 'ROOF'))),
      'gold': (('FALCON', 'LONG_POINT'), (('FALLING', 'FALCON'), ('RETURNING', 'FALCON'), ('LUNGE', 'LONG_POINT'), ('THRUST', 'LONG_POINT'), ('ANSWER', 'BLOCK'), ('PLUNGE', 'FALCON'), ('JUDGEMENT', 'FALCON'))),
      'black': (('HEADSMAN', 'REAVER'), (('REAP', 'HEADSMAN'), ('BACKHAND', 'HEADSMAN'), ('DOOM', 'HEADSMAN'), ('DRAG', 'REAVER'), ('DRAG_BACK', 'REAVER'), ('CARVE', 'REAVER'), ('EXECUTION', 'HEADSMAN'))),
      'emerald': (('RAMPART', 'VANGUARD'), (('HEW', 'RAMPART'), ('JAB', 'RAMPART'), ('BOSS', 'RAMPART'), ('FLANK', 'VANGUARD'), ('PIERCE', 'VANGUARD'), ('OVER_RIM', 'BLOCK'), ('BASTION', 'RAMPART'))),
      'quartz': (('FACET', 'LATTICE'), (('ETCH', 'FACET'), ('NEEDLE', 'FACET'), ('SUNDER', 'FACET'), ('GLANCE', 'LATTICE'), ('GLANCE_BACK', 'LATTICE'), ('SCATTER', 'LATTICE'), ('RESONANCE', 'FACET'))),
      'cyborg': (('SINGLE', 'SWARM'), (('SWIFT', 'SINGLE'), ('CROSS', 'SINGLE'), ('UNSHEATHE', 'SINGLE'), ('ARC', 'SWARM'), ('ARC_BACK', 'SWARM'), ('SEVER', 'SWARM'), ('ZERO_HOUR', 'SINGLE'))),
      'magma': (('BASALT', 'FLOW'), (('QUARRY', 'BASALT'), ('HAMMER', 'BASALT'), ('RIFT', 'BASALT'), ('LICK', 'FLOW'), ('LICK_BACK', 'FLOW'), ('TORRENT', 'FLOW'), ('ERUPTION', 'BASALT')))}
U = os.environ.get('SUIT', 'samurai'); K = U != 'samurai'; W = {'knight': 'greatsword', 'gold': 'longsword', 'black': 'blacksword', 'emerald': 'emsword', 'quartz': 'qsword', 'magma': 'magmasword', 'cyborg': 'cykatana', 'golem': '-'}.get(U, 'katana')
for p, y in looks:
    if U == 'golem': shots += [f'look:{p}:{y}', 'rest', 'walk:5.6:0:6', 'walk:4.3:0:6', 'walk:1.4:0:4', 'walk:4.3:90:4', 'punch:0:9', 'punch:1:9', 'jump', 'block', 'throw:13', 'stance:MOUNTAIN', 'stance:AVALANCHE'] + [f'cut:{c}:{s}:13' for c, s in (('JOLT', 'MOUNTAIN'), ('JOLT_BACK', 'MOUNTAIN'), ('POUND', 'MOUNTAIN'), ('HOOK', 'AVALANCHE'), ('HOOK_BACK', 'AVALANCHE'), ('CLAP', 'AVALANCHE'), ('QUAKE', 'MOUNTAIN'))]; continue
    if U == 'cyborg': shots += [f'look:{p}:{y}', 'rest', 'swing:0:9', 'swing:1:9', 'swing:2:9', 'walk:5.6:0:4', 'walk:1.4:0:4', 'swalk:5.6:0:4', 'swalk:1.4:0:4', 'swalk:5.6:0:4:SWARM', 'block', 'ram'] + [f'stance:{s}' for s in SK[U][0]] + [f'cut:{c}:{s}:13' for c, s in SK[U][1]]; continue
    if U == 'magma': shots += [f'look:{p}:{y}', 'rest', 'swing:0:9', 'swing:1:9', 'swing:2:9', 'swalk:5.6:0:4', 'swalk:1.4:0:4', 'walk:5.6:0:4', 'block', 'rush'] + [f'stance:{s}' for s in SK[U][0]] + [f'cut:{c}:{s}:13' for c, s in SK[U][1]]; continue
    if U == 'quartz': shots += [f'look:{p}:{y}', 'rest', 'swing:0:9', 'swing:1:9', 'swing:2:9', 'swalk:5.6:0:4', 'swalk:1.4:0:4', 'walk:5.6:0:4', 'block'] + [f'stance:{s}' for s in SK[U][0]] + [f'cut:{c}:{s}:13' for c, s in SK[U][1]]; continue
    if U == 'black': shots += [f'look:{p}:{y}', 'rest', 'swing:0:9', 'swing:1:9', 'swing:2:9', 'swalk:5.6:0:4', 'swalk:1.4:0:4', 'swalk:5.6:0:4:REAVER', 'swalk:1.4:0:4:REAVER', 'walk:5.6:0:2', 'block', 'grasp:6'] + [f'stance:{s}' for s in SK[U][0]] + [f'cut:{c}:{s}:13' for c, s in SK[U][1]]; continue
    if U == 'emerald': shots += [f'look:{p}:{y}', 'rest', 'swing:0:9', 'swing:1:9', 'swing:2:9', 'swalk:5.6:0:4', 'swalk:1.4:0:4', 'walk:5.6:0:4', 'shield', 'block', 'rush'] + [f'stance:{s}' for s in SK[U][0]] + [f'cut:{c}:{s}:13' for c, s in SK[U][1]]; continue
    if K: shots += [f'look:{p}:{y}', 'rest', 'carry', 'swing:0:9', 'swing:1:9', 'swing:2:9', 'swalk:5.6:0:2', 'swalk:1.4:0:2', 'walk:5.6:0:2', 'block', 'ram' if U == 'knight' else 'leap'] + [f'stance:{s}' for s in SK[U][0]] + [f'cut:{c}:{s}:13' for c, s in SK[U][1]]; continue
    shots += [f'look:{p}:{y}'] + [f'stance:{s}' for s in st] + ['block'] + [f'cut:{c}:{s}:13' for c, s in (('KESA', 'CHUDAN'), ('GYAKU_KESA', 'CHUDAN'), ('TSUKI', 'KASUMI'), ('SHOMEN', 'JODAN'), ('YOKO', 'WAKI'), ('YOKO_BACK', 'WAKI'), ('KIRIAGE', 'WAKI'), ('IAI', 'CHUDAN'), ('RIPOSTE', 'BLOCK'))] + ['swalk:5.6:0:2', 'swalk:4.3:0:2:KASUMI', 'swalk:4.3:0:2:WAKI']
if K: shots += [f'look:{p}:{y}' for p, y in ((0, 0),)] + ['duck', 'duck:x:1.2']
sys.argv = ['poses.py', '-', '1', 'q', *shots]; g = runpy.run_path(os.path.dirname(os.path.abspath(__file__)) + '/poses.py'); mesh, frames = g['mesh'], g['frames']
def solid(v, lo, hi):      # widest radius by height and direction
    v = v[(v[:, 1] > lo) & (v[:, 1] < hi)]; R = np.zeros((int((hi - lo) / .03) + 1, 24)); np.maximum.at(R, (((v[:, 1] - lo) / .03).astype(int), ((np.arctan2(v[:, 0], v[:, 2]) / 2 / np.pi) % 1 * 24).astype(int) % 24), np.hypot(v[:, 0], v[:, 2])); return R, lo, hi
mb = mesh['body'][0]
if U == 'quartz':      # the plates themselves, without the discs before the armpits and the points down the spine
    x, y, z = mb[:, 0], mb[:, 1], mb[:, 2]; mb = mb[~((abs(x) > .085) & (abs(x) < .235) & (z > .150) & (y > 1.24) & (y < 1.40)) & ~((abs(x) < .06) & (z < -.205))]
S = {'body': solid(mb, .97, 1.42), 'head': solid(mesh['head'][0], 1.50, 1.80)}
def depth(part, M, v):
    R, lo, hi = S[part]; w = np.linalg.inv(M) @ np.vstack([v.T, np.ones(len(v))]); w = w[:3].T; w = w[(w[:, 1] > lo) & (w[:, 1] < hi)]
    if not len(w): return 0
    return max(0, (R[((w[:, 1] - lo) / .03).astype(int), ((np.arctan2(w[:, 0], w[:, 2]) / 2 / np.pi) % 1 * 24).astype(int) % 24] - np.hypot(w[:, 0], w[:, 2])).max())
blade = []; res = []; k = -1; look = None; per = len(frames) // 2 // len(looks)
for name, b, gap in frames:
    if name[0] == 'E': continue
    k += 1; row = []
    for part in ('body', 'head'):
        for a in ('fore', 'hand', 'arm'):
            for r in ('', '_r'):
                v = mesh[a + r][0]; v = v[v[:, 1] < 1.22] if a == 'arm' else v; row.append((depth(part, b[part], (np.c_[v, np.ones(len(v))] @ b[a + r].T)[:, :3]), a + r + '>' + part))
    if W in b:
        v = mesh[W][0]; v = (np.c_[v, np.ones(len(v))] @ b[W].T)[:, :3]; row += [(depth(q, b[q], v), 'sword>' + q) for q in ('body', 'head')]; blade.append((*max(row[-2:]), name[2:], looks[min(k // per, len(looks) - 1)]))
    d, w = max(row); res.append((d, w, name[2:], looks[min(k // per, len(looks) - 1)], max(gap or [0])))
by = collections.defaultdict(list)
for d, w, n, l, _ in res: by[n.split(' ')[0]].append((d, w, n, l))
for n, v in by.items(): m = max(v); print('%-24s worst %4.1f cm  mean %4.1f  %s at look %s %s' % (n, m[0] * 100, 100 * np.mean([x[0] for x in v]), m[1], m[3], m[2]))
print('frames deeper than 2 cm: %d of %d' % (sum(r[0] > .02 for r in res), len(res)), '| off hilt:', sum(r[4] > .01 and 'IAI' not in r[2] for r in res))
print('blade:', [('%.1f cm' % (x[0] * 100), *x[1:]) for x in sorted(blade, reverse=True)[:6]], 'frames touching:', sum(x[0] > .01 for x in blade))
